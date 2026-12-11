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
        var iconOnly = new JButton(UIManager.getIcon("OptionPane.informationIcon"));
        com.intellij.ide.HelpTooltipKt.setToolTipText(iconOnly,
                com.intellij.openapi.util.text.HtmlChunk.text("Details & logs"));
        panel.add(iconOnly);
        var manager = window.getContentManager();
        manager.addContent(manager.getFactory().createContent(panel, "Widgets", false));
    }

    public static final class RichText implements ToolWindowFactory {
        private static JEditorPane editor;
        private static String target;

        @Override public void createToolWindowContent(Project project, ToolWindow window) {
            var form = com.intellij.ui.dsl.builder.BuilderKt.panel(panel -> panel.row("Text", row -> {
                editor = row.text("Documentation: <a href='helpInstance:fixture'>Help</a>", 70,
                        event -> target = event.getDescription()).getComponent();
                return null;
            }));
            var manager = window.getContentManager();
            manager.addContent(manager.getFactory().createContent(form, "Rich text", false));
        }
    }

    private static List<String> frame(WindowHost host, int event) {
        return frame(host, event, WindowWidgets.class);
    }

    private static List<String> frame(WindowHost host, int event, Class<?> factory) {
        bytes.reset();
        host.frame(event, factory.getName());
        var input = new DataInputStream(new ByteArrayInputStream(bytes.toByteArray()));
        var labels = new ArrayList<String>();
        try {
            while (input.readUnsignedByte() != 255)
                labels.add(new String(input.readNBytes(input.readInt()), StandardCharsets.UTF_8));
            return labels;
        } catch (IOException error) { throw new AssertionError(error); }
    }

    public static final class ProgressWidget implements ToolWindowFactory {
        private static JProgressBar bar;

        @Override public void createToolWindowContent(Project project, ToolWindow window) {
            bar = new JProgressBar(0, 100);
            bar.setIndeterminate(true);
            var contents = window.getContentManager();
            contents.addContent(contents.getFactory().createContent(bar, "Progress", false));
        }
    }

    private static void progressBarReportsReadOnlyState() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var host = new WindowHost("Fixture", () -> "Example", new DataOutputStream(bytes));
            var updates = new java.util.concurrent.atomic.AtomicInteger();
            host.requestUpdate = updates::incrementAndGet;
            assert frame(host, -1, ProgressWidget.class).contains("Working…");

            var bar = ProgressWidget.bar;
            int startingUpdates = updates.get();
            bar.setIndeterminate(false);
            bar.setValue(25);
            assert updates.get() > startingUpdates;
            assert frame(host, -3, ProgressWidget.class).contains("25%");

            bar.setStringPainted(true);
            bar.setString("Parsing module");
            assert frame(host, -3, ProgressWidget.class).contains("Parsing module");

            bar.setVisible(false);
            assert !frame(host, -3, ProgressWidget.class).contains("Parsing module");
            int hiddenUpdates = updates.get();
            bar.setValue(50);
            assert updates.get() == hiddenUpdates;

            bar.setVisible(true);
            frame(host, -3, ProgressWidget.class);
            host.close();
            int closedUpdates = updates.get();
            bar.setValue(75);
            assert updates.get() == closedUpdates;
        });
    }

    private static void tableSortingAndNavigation() {
        var items = new ArrayList<>(List.of("path-z"));
        var model = new com.intellij.util.ui.ListTableModel<String>(emptyColumns(), items, 0, SortOrder.ASCENDING);
        var column = new com.intellij.util.ui.ColumnInfo<String, String>("Path") {
            @Override public String valueOf(String item) { return item; }
        };
        assert model.setColumnInfos(columns(column));
        assert !model.setColumnInfos(columns(column));
        items.add("path-a");
        model.fireTableRowsInserted(1, 1);
        var grid = new com.intellij.ui.table.TableView<>(model);
        assert grid.getValueAt(0, 0).equals("path-a");
        grid.setSelection(List.of("path-a"));
        assert grid.getSelectedObject().equals("path-a");
        assert grid.getSelectedObjects().equals(List.of("path-a"));

        var visits = new java.util.concurrent.atomic.AtomicInteger();
        var lookups = new java.util.concurrent.atomic.AtomicInteger();
        class SourcePanel extends JPanel implements com.intellij.openapi.actionSystem.UiDataProvider {
            @Override public void uiDataSnapshot(com.intellij.openapi.actionSystem.DataSink sink) {
                sink.lazy(com.intellij.openapi.actionSystem.CommonDataKeys.NAVIGATABLE, () -> {
                    lookups.incrementAndGet();
                    return new com.intellij.pom.Navigatable() {
                        public boolean canNavigate() { return grid.getSelectedRow() >= 0; }
                        public boolean canNavigateToSource() { return canNavigate(); }
                        public void navigate(boolean requestFocus) { visits.incrementAndGet(); }
                    };
                });
            }
        }
        var parent = new SourcePanel();
        parent.add(grid);
        var context = com.intellij.ide.DataManager.getInstance().getDataContext(grid);
        var key = com.intellij.openapi.actionSystem.CommonDataKeys.NAVIGATABLE;
        assert lookups.get() == 0;
        assert key.getData(context) == key.getData(context) && lookups.get() == 1;
        var auto = new com.intellij.ui.AutoScrollToSourceHandler() {
            private boolean selected;
            @Override protected boolean isAutoScrollMode() { return selected; }
            @Override protected void setAutoScrollMode(boolean value) { selected = value; }
        };
        auto.install(grid);
        grid.setSelection(List.of("path-z"));
        assert visits.get() == 0;
        var toggle = auto.createToggleAction();
        toggle.setSelected(null, true);
        grid.setSelection(List.of("path-a"));
        assert visits.get() == 1;
        com.intellij.util.EditSourceOnEnterKeyHandler.install(grid);
        var open = com.intellij.util.EditSourceOnEnterKeyHandler.sourceAction(grid);
        assert open.isEnabled();
        open.actionPerformed(new java.awt.event.ActionEvent(grid, 0, "Enter"));
        assert visits.get() == 2;
    }

    @SuppressWarnings("unchecked")
    private static com.intellij.util.ui.ColumnInfo<? super String, ?>[] emptyColumns() {
        return (com.intellij.util.ui.ColumnInfo<? super String, ?>[]) com.intellij.util.ui.ColumnInfo.EMPTY_ARRAY;
    }

    @SafeVarargs
    private static com.intellij.util.ui.ColumnInfo<? super String, ?>[] columns(
            com.intellij.util.ui.ColumnInfo<? super String, ?>... values) {
        return values;
    }

    private static void notificationsStayInTheirProject() throws Exception {
        Project owner = () -> "Owner";
        Project other = () -> "Other";
        var type = com.intellij.notification.NotificationType.WARNING;
        var group = com.intellij.notification.NotificationGroupManager.getInstance().getNotificationGroup("Fixture");
        var notice = group.createNotification("Fixture warning", "Owner message", type);
        var invoked = new java.util.concurrent.atomic.AtomicBoolean();
        notice.addAction(com.intellij.notification.NotificationAction.createSimple("Acknowledge",
                () -> invoked.set(true)));
        var host = new WindowHost("Fixture", owner, new DataOutputStream(bytes));
        SwingUtilities.invokeAndWait(() -> {
            frame(host, -1, RichText.class);
            host.enqueueNotification(other, group.createNotification("Foreign message", type));
            host.enqueueNotification(owner, notice);
        });
        SwingUtilities.invokeAndWait(() -> {
            var labels = frame(host, -3, RichText.class);
            assert labels.containsAll(List.of("Warning: Fixture warning", "Owner message", "Acknowledge", "Dismiss notification"));
            assert !labels.contains("Foreign message");
            assert !invoked.get();
            frame(host, 1, RichText.class);
            assert invoked.get();
            notice.expire();
            assert !frame(host, -3, RichText.class).contains("Owner message");
            host.close();
        });
    }

    private static void backgroundProgressCanBeCancelled() throws Exception {
        Project owner = () -> "Worker project";
        var started = new java.util.concurrent.CountDownLatch(1);
        var finished = new java.util.concurrent.CountDownLatch(1);
        var cancelled = new java.util.concurrent.atomic.AtomicBoolean();
        var indicator = new com.intellij.openapi.progress.EmptyProgressIndicator();
        var task = new com.intellij.openapi.progress.Task.Backgroundable(owner, "Fixture task") {
            @Override public void run(com.intellij.openapi.progress.ProgressIndicator current) {
                assert !SwingUtilities.isEventDispatchThread();
                assert com.intellij.openapi.progress.ProgressManager.getInstance().getProgressIndicator() == current;
                current.setIndeterminate(false);
                current.setFraction(0.25);
                current.setText("Waiting for cancellation");
                started.countDown();
                while (!current.isCanceled()) java.util.concurrent.locks.LockSupport.parkNanos(10_000_000);
                current.checkCanceled();
            }
            @Override public void onCancel() {
                assert SwingUtilities.isEventDispatchThread();
                cancelled.set(true);
            }
            @Override public void onFinished() { finished.countDown(); }
        };
        var host = new WindowHost("Fixture", owner, new DataOutputStream(bytes));
        var detach = host.trackProgress(owner, task, indicator, () -> {});
        com.intellij.openapi.progress.ProgressManager.getInstance()
                .runProcessWithProgressAsynchronously(task, indicator);
        try {
            assert started.await(3, java.util.concurrent.TimeUnit.SECONDS);
            SwingUtilities.invokeAndWait(() -> {
                var labels = frame(host, -1, RichText.class);
                assert labels.containsAll(List.of("Fixture task · 25%", "Waiting for cancellation", "Cancel Fixture task"));
                frame(host, 1, RichText.class);
            });
            assert finished.await(3, java.util.concurrent.TimeUnit.SECONDS) && cancelled.get();
        } finally {
            indicator.cancel();
            detach.run();
            SwingUtilities.invokeAndWait(() -> {
                assert !frame(host, -3, RichText.class).contains("Cancel Fixture task");
                host.close();
            });
        }
    }

    private static void modalProgressWaitsAndProcessesCancellation() throws Exception {
        Project owner = () -> "Worker project";
        var view = new WindowHost("Fixture", owner, new DataOutputStream(bytes));
        var indicator = new com.intellij.openapi.progress.EmptyProgressIndicator();
        var result = new java.util.concurrent.CompletableFuture<Void>();
        var inspected = new java.util.concurrent.atomic.AtomicBoolean();
        var task = new com.intellij.openapi.progress.Task.Modal(owner, "Modal fixture", true) {
            @Override public void run(com.intellij.openapi.progress.ProgressIndicator current) {}
        };
        SwingUtilities.invokeAndWait(() -> {
            frame(view, -1, RichText.class);
            var detach = view.trackProgress(owner, task, indicator, () -> result.cancel(false));
            SwingUtilities.invokeLater(() -> {
                try {
                    var labels = frame(view, -3, RichText.class);
                    assert labels.equals(List.of("Progress", "Modal fixture", "Cancel Modal fixture"));
                    frame(view, 0, RichText.class);
                    assert indicator.isCanceled();
                    inspected.set(true);
                } finally {
                    detach.run();
                    result.complete(null);
                }
            });
            assert view.awaitModalProgress(owner, result, indicator) && inspected.get();
            view.close();
        });
        SwingUtilities.invokeAndWait(() -> {
            var completed = new java.util.concurrent.atomic.AtomicBoolean();
            new com.intellij.openapi.progress.Task.Modal(owner, "Wait for completion", false) {
                @Override public void run(com.intellij.openapi.progress.ProgressIndicator current) {
                    assert !SwingUtilities.isEventDispatchThread();
                    current.setText("Completing the fixture");
                }
                @Override public void onSuccess() {
                    assert SwingUtilities.isEventDispatchThread();
                    completed.set(true);
                }
            }.queue();
            assert completed.get();
        });
    }

    private static void closingAWindowCancelsItsProgress() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var owner = (com.intellij.openapi.project.Project) () -> "Example";
            var host = new WindowHost("Fixture", owner, new DataOutputStream(bytes));
            var indicator = new com.intellij.openapi.progress.EmptyProgressIndicator();
            var completion = new java.util.concurrent.CompletableFuture<Void>();
            var task = new com.intellij.openapi.progress.Task.Modal(owner, "Queued progress", true) {
                @Override public void run(com.intellij.openapi.progress.ProgressIndicator current) {}
            };
            host.trackProgress(owner, task, indicator, () -> completion.cancel(false));
            assert !host.isDisposed() && !completion.isDone();
            host.close();
            assert host.isDisposed() && indicator.isCanceled() && completion.isCancelled();
        });
    }

    public static void main(String[] args) throws Exception {
        progressBarReportsReadOnlyState();
        SwingUtilities.invokeAndWait(() -> {
            var host = new WindowHost("Fixture", () -> "Example", new DataOutputStream(bytes));
            var notifications = new java.util.concurrent.atomic.AtomicInteger();
            host.requestUpdate = notifications::incrementAndGet;
            assert frame(host, -1).equals(List.of("Widgets", "▸ Root", "Item first", "Item second", "Details & logs"));
            assert frame(host, 0).contains("  Child");
            assert frame(host, 1).contains("  ✓ Child");
            assert tree.getSelectionRows()[0] == 1;
            assert frame(host, 3).contains("✓ Item second");
            assert list.getSelectedIndex() == 1;
            assert frame(host, 0).size() == 5;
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

            var rich = new WindowHost("Fixture", () -> "Example", new DataOutputStream(bytes));
            assert frame(rich, -1, RichText.class).containsAll(List.of("Documentation: Help", "Help"));
            frame(rich, 0, RichText.class);
            assert RichText.target.equals("helpInstance:fixture");
            RichText.editor.setText("Replaced");
            RichText.target = null;
            try {
                frame(rich, 0, RichText.class);
                throw new AssertionError("Stale rich text link was accepted");
            } catch (IllegalStateException expected) {
                assert RichText.target == null;
            }
            rich.close();
            tableSortingAndNavigation();
            var owner = com.intellij.openapi.util.Disposer.newDisposable();
            var alarm = new com.intellij.util.Alarm(com.intellij.util.Alarm.ThreadToUse.SWING_THREAD, owner);
            alarm.addRequest(() -> { throw new AssertionError("Cancelled request ran"); }, 1000);
            assert alarm.cancelAllRequests() == 1 && alarm.cancelAllRequests() == 0;
            com.intellij.openapi.util.Disposer.dispose(owner);
        });
        notificationsStayInTheirProject();
        backgroundProgressCanBeCancelled();
        modalProgressWaitsAndProcessesCancellation();
        closingAWindowCancelsItsProgress();
    }
}
