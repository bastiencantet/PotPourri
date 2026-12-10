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
    private static final ByteArrayOutputStream bytes = new ByteArrayOutputStream();

    public void createToolWindowContent(Project project, ToolWindow window) {
        var root = new DefaultMutableTreeNode("Root");
        root.add(new DefaultMutableTreeNode("Child"));
        tree = new com.intellij.ui.treeStructure.Tree(root);
        tree.collapseRow(0);
        list = new com.intellij.ui.components.JBList<>("first", "second");
        list.setCellRenderer((source, value, index, selected, focus) -> new JLabel("Item " + value));
        var panel = new JPanel();
        panel.add(new JScrollPane(tree));
        panel.add(list);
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
        });
    }
}
