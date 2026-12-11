import com.intellij.openapi.actionSystem.ActionManager;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.actionSystem.DefaultActionGroup;
import com.intellij.openapi.actionSystem.Presentation;
import com.intellij.openapi.actionSystem.ex.ComboBoxAction;
import com.intellij.openapi.actionSystem.ex.CustomComponentAction;
import com.intellij.ui.JBColor;
import com.intellij.ui.components.JBList;
import com.intellij.ui.components.JBTextArea;
import com.intellij.ui.treeStructure.Tree;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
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
            checkTreeSearch();
            checkRemoteTable();
            checkDoubleClick();
            checkCopyableLabel();
            checkIconBadges();
            checkSplitter();
            checkLoadingDecorator();
            checkToolbarComponents();
            checkAutoNavigation();
            checkIconLayers();
            checkLazyColor();
        });
        System.out.println("Swing widget checks passed");
    }

    private static void checkLazyColor() {
        var selected = new AtomicReference<Color>();
        JBColor color = JBColor.lazy(selected::get);
        selected.set(Color.RED);
        check(color.getRed() == 255 && color.getAlpha() == 255, "Lazy color resolves on use");
        Color transparent = new Color(0, 0, 255, 64);
        selected.set(transparent);
        check(color.getBlue() == 255 && color.getAlpha() == 64 && color.equals(transparent)
              && color.hashCode() == transparent.hashCode(), "Lazy color reflects palette changes");
    }

    private static void checkLoadingDecorator() {
        var parent = com.intellij.openapi.util.Disposer.newDisposable();
        var content = new javax.swing.JLabel("Original content");
        var icon = new com.intellij.util.ui.AsyncProcessIcon.Big("Loading");
        var decorator = new com.intellij.openapi.ui.LoadingDecorator(content, parent, 0, false, icon);
        check(content.isVisible() && !decorator.isLoading(), "Content starts visible");
        decorator.setLoadingText("Reading data");
        decorator.startLoading(false);
        check(!content.isVisible() && decorator.isLoading() && icon.isVisible(),
                "Loading switches to the status card");
        decorator.stopLoading();
        check(content.isVisible() && !icon.isVisible(), "Stopping restores the content");
        com.intellij.openapi.util.Disposer.dispose(parent);
        decorator.startLoading(false);
        check(icon.isDisposed() && !decorator.isLoading(), "Disposal prevents another loading cycle");
    }

    private static void checkToolbarComponents() {
        var invocations = new AtomicInteger();
        class Status extends AnAction implements CustomComponentAction {
            int created;
            int updated;

            @Override public void actionPerformed(AnActionEvent event) {
                throw new AssertionError("A custom component should not dispatch the enclosing action");
            }

            @Override public javax.swing.JComponent createCustomComponent(Presentation presentation, String place) {
                created++;
                return new javax.swing.JLabel();
            }

            @Override public void updateCustomComponent(javax.swing.JComponent component, Presentation presentation) {
                ((javax.swing.JLabel) component).setText("Status " + ++updated);
            }
        }
        var status = new Status();
        var choices = new ComboBoxAction() {
            @Override public void update(AnActionEvent event) { event.getPresentation().setText("Options"); }
            @Override protected DefaultActionGroup createPopupActionGroup(javax.swing.JComponent component) {
                return new DefaultActionGroup(new AnAction("Choose") {
                    @Override public void actionPerformed(AnActionEvent event) { invocations.incrementAndGet(); }
                });
            }
        };
        var actions = new DefaultActionGroup(status, choices);
        var toolbar = ActionManager.getInstance().createActionToolbar("Test", actions, true);
        toolbar.updateActionsImmediately();
        var panel = toolbar.getComponent();
        var label = (javax.swing.JLabel) panel.getComponent(0);
        toolbar.updateActionsImmediately();
        check(panel.getComponent(0) == label && status.created == 1 && label.getText().equals("Status 2"),
                "Custom component survives updates and receives fresh presentation");
        ((javax.swing.JButton) panel.getComponent(1)).doClick(0);
        var item = (javax.swing.JButton) panel.getComponent(2);
        check(item.getText().equals("Choose"), "Combo action opens its declared options");
        item.doClick(0);
        check(invocations.get() == 1, "Combo item dispatched the action once");
    }

    private static void checkAutoNavigation() {
        var opened = new AtomicInteger();
        class SourceTable extends javax.swing.JTable implements com.intellij.openapi.actionSystem.UiDataProvider {
            SourceTable() { super(2, 1); }
            @Override public void uiDataSnapshot(com.intellij.openapi.actionSystem.DataSink sink) {
                sink.set(com.intellij.openapi.actionSystem.CommonDataKeys.NAVIGATABLE, new com.intellij.pom.Navigatable() {
                    @Override public void navigate(boolean requestFocus) {
                        check(!requestFocus, "Table navigation retains the current focus");
                        opened.incrementAndGet();
                    }
                    @Override public boolean canNavigate() { return true; }
                    @Override public boolean canNavigateToSource() { return true; }
                });
            }
        }
        var table = new SourceTable();
        var navigation = new com.intellij.ui.AutoScrollToSourceHandler() {
            private boolean enabled;
            @Override protected boolean isAutoScrollMode() { return enabled; }
            @Override protected void setAutoScrollMode(boolean value) { enabled = value; }
        };
        navigation.install(table);
        table.setRowSelectionInterval(0, 0);
        check(opened.get() == 0, "Disabled navigation leaves the selection local");
        var toggle = navigation.createToggleAction();
        toggle.setSelected(null, true);
        table.setRowSelectionInterval(1, 1);
        check(opened.get() == 1, "Selecting a row opens its declared source once");
    }

    private static void checkIconLayers() {
        var layered = new com.intellij.ui.LayeredIcon(2);
        var base = new javax.swing.ImageIcon(new java.awt.image.BufferedImage(12, 14, java.awt.image.BufferedImage.TYPE_INT_ARGB));
        layered.setIcon(base, 0);
        var position = new java.awt.Point();
        layered.setIcon(new javax.swing.Icon() {
            @Override public int getIconWidth() { return 3; }
            @Override public int getIconHeight() { return 4; }
            @Override public void paintIcon(java.awt.Component c, java.awt.Graphics g, int x, int y) {
                position.setLocation(x, y);
            }
        }, 1, javax.swing.SwingConstants.SOUTH_EAST);
        var image = new java.awt.image.BufferedImage(30, 30, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        var graphics = image.createGraphics();
        try {
            layered.paintIcon(null, graphics, 1, 2);
            check(layered.getIconWidth() == 12 && layered.getIconHeight() == 14, "Layers preserve the larger bounds");
            check(position.equals(new java.awt.Point(10, 12)), "Overlay aligns with the lower right edge");
        } finally {
            graphics.dispose();
        }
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

    private static void checkTreeSearch() {
        var root = new DefaultMutableTreeNode("Root");
        var branch = new DefaultMutableTreeNode("Branch");
        var leaf = new DefaultMutableTreeNode("Hidden");
        root.add(branch);
        branch.add(leaf);
        var tree = new Tree(root);
        var path = new TreePath(branch.getPath());
        tree.collapsePath(path);
        var search = com.intellij.ui.TreeSpeedSearch.installOn(tree, true, value -> value.getLastPathComponent().toString());
        check(com.intellij.ui.TreeSpeedSearch.installOn(tree, true, Object::toString) == search, "Tree search installs once");
        var event = new java.awt.event.KeyEvent(tree, java.awt.event.KeyEvent.KEY_TYPED, 2000, 0,
                java.awt.event.KeyEvent.VK_UNDEFINED, 'i');
        for (var listener : tree.getKeyListeners()) listener.keyTyped(event);
        check(event.isConsumed() && tree.isExpanded(path) && tree.getLastSelectedPathComponent() == leaf,
                "Tree search selects a matching descendant in a collapsed branch");
    }

    private static void checkRemoteTable() {
        var table = new com.intellij.ui.table.JBTable();
        var name = new com.intellij.remoteServer.util.Column<String>("Name") {
            @Override public Object getColumnValue(String value) { return value; }
        };
        @SuppressWarnings("unchecked")
        var columns = (com.intellij.remoteServer.util.Column<String>[]) new com.intellij.remoteServer.util.Column<?>[]{name};
        var wrapper = new com.intellij.remoteServer.util.JTableWrapper<>(table, columns);
        var metadata = ((com.intellij.util.ui.SortableColumnModel) table.getModel()).getColumnInfos();
        check(metadata[0] == name, "The sortable model exposes its column metadata");
        metadata[0] = null;
        wrapper.setInputRows(List.of("original", "selected"));
        check(table.getRowCount() == 2 && table.getValueAt(1, 0).equals("selected"), "The table uses its input objects");
        check(!table.isCellEditable(1, 0), "The row is edited outside the table");
        wrapper.setInputRows(List.of("replacement"));
        check(table.getRowCount() == 1 && table.getValueAt(0, 0).equals("replacement"), "Replacing rows invalidates the model");
    }

    private static void checkDoubleClick() {
        var widget = new javax.swing.JPanel();
        var clicks = new AtomicInteger();
        var listener = new com.intellij.ui.DoubleClickListener() {
            @Override protected boolean onDoubleClick(java.awt.event.MouseEvent event) {
                clicks.incrementAndGet();
                return true;
            }
        };
        listener.installOn(widget);
        var click = new java.awt.event.MouseEvent(widget, java.awt.event.MouseEvent.MOUSE_CLICKED, 1, 0,
                2, 2, 1, false, java.awt.event.MouseEvent.BUTTON1);
        var doubleClick = new java.awt.event.MouseEvent(widget, java.awt.event.MouseEvent.MOUSE_CLICKED, 2, 0,
                2, 2, 2, false, java.awt.event.MouseEvent.BUTTON1);
        widget.dispatchEvent(click);
        widget.dispatchEvent(doubleClick);
        check(!click.isConsumed() && doubleClick.isConsumed() && clicks.get() == 1, "Only a double click calls the handler");
        listener.uninstall(widget);
        var afterRemoval = new java.awt.event.MouseEvent(widget, java.awt.event.MouseEvent.MOUSE_CLICKED, 3, 0,
                2, 2, 2, false, java.awt.event.MouseEvent.BUTTON1);
        widget.dispatchEvent(afterRemoval);
        check(!afterRemoval.isConsumed() && clicks.get() == 1, "Uninstall detaches the listener");
    }

    private static void checkIconBadges() {
        var baseImage = new java.awt.image.BufferedImage(16, 16, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        var base = new javax.swing.ImageIcon(baseImage);
        var badges = new com.intellij.ui.BadgeIconSupplier(base);
        var live = badges.getLiveIndicatorIcon();
        var warning = badges.getWarningIcon();
        check(live.getIconWidth() == 16 && live.getIconHeight() == 16, "Badge preserves size");
        var rendered = new java.awt.image.BufferedImage(16, 16, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        var graphics = rendered.createGraphics();
        try {
            live.paintIcon(null, graphics, 0, 0);
            int livePixel = rendered.getRGB(12, 12);
            check(livePixel != 0 && rendered.getRGB(3, 3) == 0, "Badge paints on the bottom right");
            warning.paintIcon(null, graphics, 0, 0);
            check(rendered.getRGB(12, 12) != livePixel, "Live and warning badges have distinct colors");
        } finally {
            graphics.dispose();
        }
    }

    private static void checkCopyableLabel() {
        var font = com.intellij.util.ui.StartupUiUtil.getLabelFont().deriveFont(java.awt.Font.BOLD, 13f);
        var css = com.intellij.util.ui.UIUtil.getCssFontDeclaration(font, java.awt.Color.BLUE, null, null);
        check(css.startsWith("<style>body {") && css.contains("13pt") && css.contains("font-weight: bold;")
                && css.contains("color: #0000ff;"), "The label style includes the actual font and color");
        var escaped = com.intellij.openapi.util.text.StringUtil.escapeXmlEntities("<test&value>\r\n\nnext");
        check(escaped.startsWith("&lt;test&amp;value&gt;"), "Markup in label content is escaped");
        check(Arrays.equals(com.intellij.openapi.util.text.StringUtil.splitByLines(escaped, false),
                new String[]{"&lt;test&amp;value&gt;", "", "next"}), "A blank line survives label formatting");
    }

    private static final class Leaf extends DefaultMutableTreeNode {
        Leaf(String label) {
            super(label, false);
        }
    }
}
