package potpourri;

import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.VerticalFlowLayout;
import com.intellij.openapi.wm.ToolWindow;
import com.intellij.openapi.wm.ToolWindowFactory;
import com.intellij.ui.ColoredListCellRenderer;
import com.intellij.ui.CheckboxTree;
import com.intellij.ui.CheckboxTreeBase;
import com.intellij.ui.CheckboxTreeListener;
import com.intellij.ui.CheckedTreeNode;
import com.intellij.ui.components.JBOptionButton;
import com.intellij.openapi.observable.properties.AtomicBooleanProperty;
import com.intellij.ui.FilteringTree;
import com.intellij.ui.SimpleTextAttributes;
import com.intellij.ui.dsl.builder.Align;
import com.intellij.ui.dsl.builder.BuilderKt;
import com.intellij.ui.dsl.builder.Panel;
import com.intellij.ui.dsl.gridLayout.UnscaledGaps;
import com.intellij.ui.dsl.gridLayout.UnscaledGapsKt;
import java.awt.Dimension;
import java.awt.GridBagLayout;
import java.awt.Rectangle;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;
import kotlin.Unit;

public final class WindowLayoutTest implements ToolWindowFactory {
    private static final ByteArrayOutputStream bytes = new ByteArrayOutputStream();

    @Override
    public void createToolWindowContent(Project project, ToolWindow window) {
        var label = new JLabel("Ready");
        var list = new JList<>(new String[]{"first", "second"});
        list.setCellRenderer(new ColoredListCellRenderer<String>() {
            @Override
            protected void customizeCellRenderer(JList<? extends String> source, String value, int index,
                                                 boolean selected, boolean hasFocus) {
                append("Row ", SimpleTextAttributes.REGULAR_ATTRIBUTES);
                append(value, SimpleTextAttributes.REGULAR_BOLD_ATTRIBUTES);
            }
        });
        var composite = new JList<>(new Object[]{new Object()});
        composite.setCellRenderer((source, value, index, selected, focused) -> {
            var panel = new JPanel();
            panel.add(new JLabel("Composite name"));
            var nested = new JPanel();
            var text = new com.intellij.ui.SimpleColoredComponent();
            text.append("rendered value");
            nested.add(text);
            panel.add(nested);
            var hidden = new JLabel("hidden text");
            hidden.setVisible(false);
            panel.add(hidden);
            return panel;
        });
        var model = new com.intellij.util.ui.ListTableModel<>(new com.intellij.util.ui.ColumnInfo<String, String>("Name") {
            @Override public String valueOf(String item) { return item; }
        });
        model.addRow("table payload");
        var table = new com.intellij.ui.table.TableView<>(model);
        var form = BuilderKt.panel(panel -> {
            Panel.row$default(panel, null, row -> {
                row.cell(label);
                row.button("Run", event -> {
                    label.setText("Ran");
                    return Unit.INSTANCE;
                });
                return Unit.INSTANCE;
            }, 1, null);
            panel.row("Results", row -> {
                row.cell(new JScrollPane(list)).align(Align.FILL).resizableColumn()
                    .customize(UnscaledGapsKt.UnscaledGaps(2, 4, 6, 8));
                row.resizableRow();
                return Unit.INSTANCE;
            });
            Panel.row$default(panel, null, row -> { row.cell(composite); return Unit.INSTANCE; }, 1, null);
            Panel.row$default(panel, null, row -> { row.cell(new JScrollPane(table)); return Unit.INSTANCE; }, 1, null);
            return Unit.INSTANCE;
        });
        var results = (JPanel) form.getComponent(1);
        var rowLayout = (GridBagLayout) results.getLayout();
        var constraints = rowLayout.getConstraints(results.getComponent(1));
        assert constraints.insets.left == 4 && constraints.insets.bottom == 6;
        assert constraints.weightx == 1;
        var manager = window.getContentManager();
        manager.addContent(manager.getFactory().createContent(form, "Layout", false));
    }

    private static List<String> render(WindowHost host, int event) {
        bytes.reset();
        host.frame(event, WindowLayoutTest.class.getName());
        var input = new DataInputStream(new ByteArrayInputStream(bytes.toByteArray()));
        var labels = new ArrayList<String>();
        try {
            while (input.readUnsignedByte() != 255) labels.add(Bridge.string(input));
            return labels;
        } catch (IOException error) {
            throw new AssertionError(error);
        }
    }

    private static void optionButton() {
        var changes = new ArrayList<String>();
        var main = new AbstractAction("Primary") {
            @Override public void actionPerformed(java.awt.event.ActionEvent event) { changes.add("primary"); }
        };
        var extra = new AbstractAction("Alternative") {
            @Override public void actionPerformed(java.awt.event.ActionEvent event) { changes.add("extra"); }
        };
        var options = new JBOptionButton(main, new Action[]{extra});
        assert !options.areOptionsOpen();
        options.doClick(0);
        options.toggleOptions();
        assert options.areOptionsOpen();
        options.getOptionButtons().get(0).doClick(0);
        assert changes.equals(List.of("primary", "extra")) && !options.areOptionsOpen();

        var condition = new AtomicBooleanProperty(false);
        var label = new JLabel("Conditional");
        BuilderKt.panel(panel -> {
            panel.row("row", row -> { row.cell(label).visibleIf(condition); return Unit.INSTANCE; });
            return Unit.INSTANCE;
        });
        assert !label.isVisible();
        condition.set(true);
        assert label.isVisible();
    }

    private record Entry(String name, List<Entry> children) {}

    private static void checkboxTree() {
        var alpha = new Entry("Alpha", List.of());
        var beta = new Entry("Beta", List.of());
        var root = new CheckedTreeNode(new Entry("Root", List.of(alpha, beta)));
        var renderer = new CheckboxTree.CheckboxTreeCellRenderer() {
            @Override public void customizeRenderer(JTree tree, Object value, boolean selected,
                                                    boolean expanded, boolean leaf, int row, boolean focus) {
                getTextRenderer().append(((Entry) ((CheckedTreeNode) value).getUserObject()).name());
            }
        };
        var tree = new CheckboxTree(renderer, root, new CheckboxTreeBase.CheckPolicy(true, true, true, true));
        var filtering = new FilteringTree<CheckedTreeNode, Entry>(tree, root) {
            @Override protected String getText(Entry entry) { return entry.name(); }
            @Override protected Iterable<Entry> getChildren(Entry entry) { return entry.children(); }
            @Override protected CheckedTreeNode createNode(Entry entry) { return new CheckedTreeNode(entry); }
        };
        var first = (CheckedTreeNode) root.getChildAt(0);
        var second = (CheckedTreeNode) root.getChildAt(1);
        var changes = new ArrayList<CheckedTreeNode>();
        tree.addCheckboxTreeListener(new CheckboxTreeListener() {
            @Override public void nodeStateChanged(CheckedTreeNode node) { changes.add(node); }
        });
        tree.setNodeState(first, true);
        assert changes.contains(first) && first.isChecked() && !second.isChecked();
        var field = filtering.installSearchField().getTextEditor();
        field.setText("bet");
        assert tree.getModel().getChildCount(root) == 1 && tree.getModel().getChild(root, 0) == second;
        field.setText("");
        assert tree.getModel().getChildCount(root) == 2 && first.isChecked();
        assert field == filtering.installSearchField().getTextEditor();
    }

    private static void verticalFlow() {
        var layout = new VerticalFlowLayout(VerticalFlowLayout.BOTTOM, 2, 3, false, false);
        var parent = new JPanel(layout);
        var first = new JLabel("First");
        first.setPreferredSize(new Dimension(10, 10));
        var hidden = new JLabel("Hidden");
        hidden.setVisible(false);
        var second = new JLabel("Second");
        second.setPreferredSize(new Dimension(14, 12));
        var third = new JLabel("Third");
        third.setPreferredSize(new Dimension(8, 11));
        parent.add(first);
        parent.add(hidden);
        parent.add(second);
        parent.add(third);
        assert parent.getPreferredSize().equals(new Dimension(18, 45));
        parent.setSize(60, 33);
        parent.doLayout();
        assert first.getBounds().equals(new Rectangle(4, 5, 10, 10));
        assert second.getBounds().equals(new Rectangle(2, 18, 14, 12));
        assert third.getBounds().equals(new Rectangle(18, 19, 8, 11));

        layout.setHorizontalFill(true);
        layout.setVerticalFill(true);
        parent.setSize(60, 60);
        parent.doLayout();
        assert first.getBounds().equals(new Rectangle(2, 3, 56, 10));
        assert second.getBounds().equals(new Rectangle(2, 16, 56, 12));
        assert third.getBounds().equals(new Rectangle(2, 31, 56, 26));
    }

    public static void main(String[] args) throws Exception {
        assert UnscaledGapsKt.UnscaledGaps$default(9, 3, 5, 9, 9, null)
            .equals(new UnscaledGaps(0, 3, 5, 0));
        SwingUtilities.invokeAndWait(() -> {
            var host = new WindowHost("Fixture", () -> "Example", new DataOutputStream(bytes));
            assert render(host, -1).equals(List.of("Layout", "Ready", "Run", "Results", "Row first", "Row second", "Composite name rendered value", "Name", "table payload"));
            assert render(host, 0).equals(List.of("Layout", "Ran", "Run", "Results", "Row first", "Row second", "Composite name rendered value", "Name", "table payload"));
            assert render(host, 2).contains("✓ Row second");
            assert render(host, 4).contains("✓ table payload");
            assert com.intellij.ide.util.treeView.FileNameComparator.getInstance().compare("pod-2", "pod-10") < 0;
            checkboxTree();
            optionButton();
            verticalFlow();
        });
        System.out.println("Swing DSL and colored renderer checks passed");
    }
}
