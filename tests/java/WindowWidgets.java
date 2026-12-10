package potpourri;

import com.intellij.openapi.project.Project;
import com.intellij.openapi.wm.ToolWindow;
import com.intellij.openapi.wm.ToolWindowFactory;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;
import javax.swing.tree.DefaultMutableTreeNode;

public class WindowWidgets implements ToolWindowFactory {
    private static JTree tree;
    private static JList<String> list;
    private static JTable table;
    private static final ByteArrayOutputStream bytes = new ByteArrayOutputStream();

    public void createToolWindowContent(Project project, ToolWindow window) {
        var root = new DefaultMutableTreeNode("Root");
        root.add(new DefaultMutableTreeNode("Child"));
        tree = new com.intellij.ui.treeStructure.Tree(root);
        tree.collapseRow(0);
        list = new com.intellij.ui.components.JBList<>("first", "second");
        list.setCellRenderer((source, value, index, selected, focus) -> new JLabel("Item " + value));
        table = new JTable(new javax.swing.table.DefaultTableModel(new Object[]{"Event"}, 0));
        var panel = new JPanel();
        panel.add(new JScrollPane(tree));
        panel.add(list);
        panel.add(table);
        var manager = window.getContentManager();
        manager.addContent(manager.getFactory().createContent(panel, "Widgets", false));
    }

    private static List<String> frame(WindowHost host, int event) {
        bytes.reset();
        host.frame(event, WindowWidgets.class.getName());
        var input = new DataInputStream(new ByteArrayInputStream(bytes.toByteArray()));
        var labels = new ArrayList<String>();
        try {
            while (input.readUnsignedByte() != 255)
                labels.add(new String(input.readNBytes(input.readInt()), StandardCharsets.UTF_8));
            return labels;
        } catch (IOException error) { throw new AssertionError(error); }
    }

    public static void main(String[] args) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var host = new WindowHost("Fixture", () -> "Example", new DataOutputStream(bytes));
            var notifications = new java.util.concurrent.atomic.AtomicInteger();
            host.requestUpdate = notifications::incrementAndGet;
            assert frame(host, -1).equals(List.of("Widgets", "▸ Root", "Item first", "Item second"));
            assert frame(host, 0).contains("  Child");
            assert frame(host, 1).contains("  ✓ Child");
            assert tree.getSelectionRows()[0] == 1;
            assert frame(host, 3).contains("✓ Item second");
            assert list.getSelectedIndex() == 1;
            assert frame(host, 0).size() == 4;
            list.setListData(new String[]{"replacement"});
            try {
                frame(host, 1);
                throw new AssertionError("Stale list index was accepted");
            } catch (IllegalStateException expected) {
                assert list.getSelectedIndex() == -1;
            }
            var original = (javax.swing.table.DefaultTableModel) table.getModel();
            original.addRow(new Object[]{"First event"});
            assert notifications.get() == 1 && frame(host, -3).contains("First event");
            var replacement = new javax.swing.table.DefaultTableModel(new Object[]{"Event"}, 0);
            table.setModel(replacement);
            original.addRow(new Object[]{"Retired table event"});
            replacement.addRow(new Object[]{"Second event"});
            assert notifications.get() == 3 && frame(host, -3).contains("Second event");
            table.setVisible(false);
            assert !frame(host, -3).contains("Second event");
            replacement.addRow(new Object[]{"Hidden table event"});
            assert notifications.get() == 3;
            table.setVisible(true);
            assert frame(host, -3).contains("Hidden table event");
            host.close();
            replacement.addRow(new Object[]{"Closed window event"});
            assert notifications.get() == 3;
        });
    }
}
