import com.intellij.ui.components.JBList;
import com.intellij.ui.components.JBTextArea;
import com.intellij.ui.treeStructure.Tree;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import javax.swing.DefaultListModel;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.text.BadLocationException;
import javax.swing.text.PlainDocument;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreePath;
import javax.swing.tree.TreeSelectionModel;

public class SwingWidgetsTest {
    public static void main(String[] args) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            checkList();
            checkTextArea();
            checkTree();
            checkSplitter();
        });
        System.out.println("Swing widget checks passed");
    }

    private static void checkList() {
        var empty = new JBList<String>();
        check(empty.isEmpty() && empty.getItemsCount() == 0, "Default list starts empty");

        String[] items = {"Alpha", null, "Omega"};
        var varargs = new JBList<>(items);
        items[0] = "Changed";
        check(varargs.getItemsCount() == 3 && varargs.getModel().getElementAt(1) == null, "Varargs preserve order and nulls");
        check(varargs.getModel().getElementAt(0).equals("Alpha"), "Varargs model owns a copy");
        check(varargs.getModel() instanceof DefaultListModel<?>, "Varargs produce a mutable Swing model");

        var collection = new ArrayList<>(List.of("One", "Two"));
        var fromCollection = new JBList<>(collection);
        collection.clear();
        check(fromCollection.getItemsCount() == 2, "Collection model owns a copy");
        check(JBList.createDefaultListModel(() -> List.of("Iterator").iterator()).get(0).equals("Iterator"),
                "Model factory accepts an iterable");

        var model = JBList.createDefaultListModel("First", "Second", "Third");
        var list = new JBList<>(model);
        check(list.getModel() == model, "Supplied list model is retained");
        list.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        var events = new AtomicInteger();
        list.addListSelectionListener(event -> events.incrementAndGet());
        list.setSelectedIndices(new int[]{0, 2});
        check(list.getSelectedValuesList().equals(List.of("First", "Third")), "Multiple list selection");
        check(events.get() > 0, "List selection fires a Swing event");
        model.removeElementAt(0);
        check(list.getSelectedValuesList().equals(List.of("Third")), "List selection follows model edits");
        list.setModel(new DefaultListModel<>());
        check(list.isEmpty() && list.isSelectionEmpty(), "Replacing the model clears the selection");
    }

    private static void checkTextArea() {
        check(new JBTextArea().getText().isEmpty(), "Default text area starts empty");
        check(new JBTextArea("Notes").getText().equals("Notes"), "Text constructor");
        var dimensions = new JBTextArea(3, 10);
        check(dimensions.getRows() == 3 && dimensions.getColumns() == 10, "Rows and columns constructor");

        var area = new JBTextArea("First\nSecond", 2, 12);
        check(area.getRows() == 2 && area.getColumns() == 12 && area.getLineCount() == 2, "Multiline text and dimensions");
        area.select(6, 12);
        check(area.getSelectedText().equals("Second"), "Multiline text selection");
        area.replaceSelection("Updated");
        check(area.getText().equals("First\nUpdated"), "Replacing selection edits the document");

        var document = new PlainDocument();
        var withDocument = new JBTextArea(document, "Seed", 4, 16);
        check(withDocument.getDocument() == document && withDocument.getText().equals("Seed"), "Supplied document is retained");
        check(withDocument.getRows() == 4 && withDocument.getColumns() == 16, "Document constructor dimensions");
        var sameDocument = new JBTextArea(document);
        try {
            document.insertString(document.getLength(), " value", null);
        } catch (BadLocationException error) {
            throw new AssertionError(error);
        }
        check(withDocument.getText().equals("Seed value") && sameDocument.getText().equals("Seed value"),
                "Both text areas reflect document edits");
    }

    private static void checkTree() {
        var empty = new Tree();
        var emptyRoot = (DefaultMutableTreeNode) empty.getModel().getRoot();
        check(emptyRoot.getChildCount() == 0 && emptyRoot.getUserObject() == null, "Default tree has a fresh empty root");

        var root = new DefaultMutableTreeNode("Root");
        var branch = new DefaultMutableTreeNode("Branch");
        var first = new Leaf("First");
        var second = new Leaf("Second");
        branch.add(first);
        branch.add(second);
        root.add(branch);
        check(new Tree(root).getModel().getRoot() == root, "Root constructor uses the supplied node");

        var model = new DefaultTreeModel(root);
        var tree = new Tree(model);
        check(tree.getModel() == model, "Supplied tree model is retained");
        var branchPath = new TreePath(branch.getPath());
        int collapsedRowCount = tree.getRowCount();
        tree.expandPath(branchPath);
        check(tree.isExpanded(branchPath) && tree.getRowCount() == collapsedRowCount + 2, "Expansion exposes branch children");

        tree.getSelectionModel().setSelectionMode(TreeSelectionModel.DISCONTIGUOUS_TREE_SELECTION);
        var events = new AtomicInteger();
        tree.addTreeSelectionListener(event -> events.incrementAndGet());
        tree.setSelectionPaths(new TreePath[]{new TreePath(first.getPath()), branchPath, new TreePath(second.getPath())});
        check(events.get() > 0 && tree.getSelectionCount() == 3, "Tree selection fires a Swing event");
        check(Arrays.equals(tree.getSelectedNodes(Leaf.class, null), new Leaf[]{first, second}), "Typed selection preserves order");
        check(Arrays.equals(tree.getSelectedNodes(Leaf.class, node -> node == second), new Leaf[]{second}),
                "Node filter narrows the typed selection");
        check(tree.getSelectedNodes(String.class, null).length == 0, "Incompatible types are ignored");

        model.removeNodeFromParent(first);
        check(Arrays.equals(tree.getSelectedNodes(Leaf.class, null), new Leaf[]{second}), "Tree selection follows model edits");
        tree.setModel(new DefaultTreeModel(new DefaultMutableTreeNode("Replacement")));
        Leaf[] emptySelection = tree.getSelectedNodes(Leaf.class, null);
        check(emptySelection.length == 0 && emptySelection.getClass() == Leaf[].class, "Empty selection has the requested array type");
    }

    private static void checkSplitter() {
        var splitter = new com.intellij.ui.JBSplitter(true, 0.6f);
        var first = new javax.swing.JLabel("First");
        var second = new javax.swing.JLabel("Second");
        splitter.setFirstComponent(first);
        splitter.setSecondComponent(second);
        check(splitter.getFirstComponent() == first && splitter.getSecondComponent() == second,
                "Splitter preserves both components");
        splitter.setHonorComponentsMinimumSize(false);
        var pane = (javax.swing.JSplitPane) splitter.getComponent(0);
        check(pane.getOrientation() == javax.swing.JSplitPane.VERTICAL_SPLIT, "Splitter respects vertical orientation");
        check(javax.swing.SwingUtilities.isDescendingFrom(first, pane.getLeftComponent())
                && javax.swing.SwingUtilities.isDescendingFrom(second, pane.getRightComponent()),
                "Both panes remain visible when minimum sizes are disabled");
        pane.setSize(300, 240);
        pane.setDividerLocation(80);
        check(splitter.getProportion() > 0.25 && splitter.getProportion() < 0.45,
                "Dragging the divider updates the proportion");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static final class Leaf extends DefaultMutableTreeNode {
        Leaf(String label) {
            super(label, false);
        }
    }
}
