import com.intellij.openapi.actionSystem.*;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.wm.*;
import com.intellij.ui.content.ContentFactory;
import com.intellij.ui.AnActionButton;
import com.intellij.openapi.Disposable;
import com.intellij.openapi.util.Disposer;
import com.intellij.openapi.util.Key;
import javax.swing.*;

public final class ToolbarWindow implements ToolWindowFactory {
    private static final DataKey<String> NAME = DataKey.create("fixture.name");

    private static final class Item extends AnAction {
        static int constructed;
        private Item() { constructed++; }
        @Override public void actionPerformed(AnActionEvent event) {}
    }

    private static final class Target extends JPanel implements UiDataProvider {
        @Override public void uiDataSnapshot(DataSink sink) { sink.set(NAME, "child"); }
    }

    @Override public void init(ToolWindow window) {
        var actions = ActionManager.getInstance();
        var owner = com.intellij.openapi.extensions.PluginId.getId("test.toolbar");
        if (actions.getPluginActions(owner).length != 8 || Item.constructed != 0)
            throw new AssertionError("Unexpected action construction during indexing");
        var group = (ActionGroup) actions.getAction("fixture.group");
        var items = group.getChildren(null);
        if (items.length != 7 || !(items[3] instanceof Separator) || !(items[4] instanceof ActionGroup)
                || Item.constructed != 5 || items[1] != actions.getAction("fixture.item")
                || !"fixture.leading".equals(actions.getId(items[0]))
                || !"fixture.after".equals(actions.getId(items[2]))
                || items[5].getTemplatePresentation().isEnabled()
                || !items[5].getTemplatePresentation().getText().contains("MissingClass")
                || !"fixture.final".equals(actions.getId(items[6]))
                || !"Declared".equals(items[1].getTemplatePresentation().getText())
                || !"Details".equals(items[1].getTemplatePresentation().getDescription()))
            throw new AssertionError("Invalid descriptor action group");
        var icon = items[1].getTemplatePresentation().getIcon();
        if (icon == null || icon.getIconWidth() != 1
                || com.intellij.openapi.util.IconLoader.findIcon("../icons/test.png", getClass()) != null
                || com.intellij.openapi.util.IconLoader.findIcon("/icons/missing.png", getClass()) != null)
            throw new AssertionError("Invalid local icon lookup");
        for (int attempt = 0; attempt < 2; attempt++) {
            try {
                actions.getAction("fixture.loop");
                throw new AssertionError("Unexpected cyclic group");
            } catch (IllegalStateException expected) {
                if (!expected.getMessage().contains("Recursive")) throw expected;
            }
        }
        actions.unregisterAction("fixture.item");
        if (actions.getAction("fixture.item") != null) throw new AssertionError("Action restored after removal");
        if (actions.getAction("fixture.optional.local") == null
                || actions.getAction("fixture.optional.external") != null)
            throw new AssertionError("Window actions differ from the resolved optional modules");
        var project = window.getProject();
        var manager = com.intellij.openapi.wm.ex.ToolWindowManagerEx.getInstanceEx(project);
        if (manager != ToolWindowManager.getInstance(project)
                || manager.getToolWindow(window.getId()) != window
                || manager.getToolWindowIds().length != 1
                || ToolWindowManager.getInstance(() -> project.getName()).getToolWindow(window.getId()) != null)
            throw new AssertionError("Wrong tool window scope");
        window.setAvailable(false);
        window.setShowStripeButton(false);
        if (window.isVisible() || window.isShowStripeButton()) throw new AssertionError("Unexpected visible window");
        window.setAvailable(true);
        window.activate(() -> window.setShowStripeButton(true));
        if (!window.isVisible() || !window.isShowStripeButton() || !window.getId().equals(manager.getActiveToolWindowId()))
            throw new AssertionError("Window activation failed");
    }

    @Override public void createToolWindowContent(Project project, ToolWindow window) {
        var cloneKey = Key.<String>create("fixture.presentation.clone");
        var template = new Presentation();
        template.setText("Original");
        template.setPerformGroup(true);
        template.putClientProperty(cloneKey, "value");
        var copy = template.clone();
        copy.setText("Copy");
        copy.putClientProperty(cloneKey, null);
        if (!"Original".equals(template.getText()) || !"value".equals(template.getClientProperty(cloneKey))
                || !copy.isPerformGroup() || copy.getClientProperty(cloneKey) != null)
            throw new AssertionError("Presentation clone changed the template");
        var stack = new JPanel(new org.jdesktop.swingx.VerticalLayout(3));
        var first = new JLabel("First");
        first.setPreferredSize(new java.awt.Dimension(25, 10));
        var hiddenChild = new JLabel("Hidden");
        hiddenChild.setVisible(false);
        var last = new JLabel("Last");
        last.setPreferredSize(new java.awt.Dimension(35, 20));
        stack.add(first);
        stack.add(hiddenChild);
        stack.add(last);
        stack.setSize(60, 75);
        stack.doLayout();
        if (last.getY() != 13 || first.getWidth() != 60 || !stack.getPreferredSize().equals(new java.awt.Dimension(35, 33)))
            throw new AssertionError("Incorrect vertical layout");
        var label = new JLabel("Ready");
        var panel = new Target();
        panel.add(label);
        panel.add(new com.intellij.uiDesigner.core.Spacer());
        var child = new AnActionButton("Template", null) {
            @Override public void updateButton(AnActionEvent event) {
                if (!"Template".equals(event.getPresentation().getText()))
                    throw new AssertionError("Presentation leaked across updates");
                event.getPresentation().setText("Run " + event.getRequiredData(NAME));
                event.getPresentation().setEnabled(label.getText().equals("Ready"));
            }
            @Override public void actionPerformed(AnActionEvent event) {
                label.setText(event.getPlace() + " " + event.getRequiredData(NAME));
            }
        };
        child.setContextComponent(label);
        if (!"child".equals(child.getDataContext().getData(NAME)))
            throw new AssertionError("Missing parent action context");
        child.addCustomUpdater(event -> "child".equals(event.getData(NAME)));
        child.addCustomUpdater(event -> !"Blocked".equals(label.getText()));
        var blocked = AnActionEvent.createFromAnAction(child, null, "Probe", child.getDataContext());
        label.setText("Blocked");
        child.update(blocked);
        if (blocked.getPresentation().isEnabled() || !"Template".equals(blocked.getPresentation().getText()))
            throw new AssertionError("Disabled updater did not suppress the button hook");
        label.setText("Ready");
        var hidden = new AnActionButton("Hidden") {
            @Override public void actionPerformed(AnActionEvent event) { throw new AssertionError("Hidden action"); }
        };
        Disposable lifetime = () -> {};
        int[] changes = {0, 0};
        hidden.addActionButtonListener(new AnActionButton.ActionButtonListener() {
            @Override public void isEnabledChanged(boolean value) { changes[0]++; }
            @Override public void isVisibleChanged(boolean value) { changes[1]++; }
        }, lifetime);
        hidden.setEnabled(false);
        hidden.setEnabled(false);
        hidden.setVisible(false);
        Disposer.dispose(lifetime);
        hidden.setEnabled(true);
        if (changes[0] != 1 || changes[1] != 1) throw new AssertionError("Unexpected listener lifetime");
        var group = new ActionGroup(() -> "More", true) {
            @Override public AnAction[] getChildren(AnActionEvent event) {
                return event.getData(NAME) == null ? EMPTY_ARRAY : new AnAction[]{hidden, child};
            }
        };
        var root = new DefaultActionGroup();
        root.addSeparator();
        root.addAction(group).setAsSecondary(true);
        if (root.isPrimary(group)) throw new AssertionError("Lost secondary action flag");
        root.setAsPrimary(group, true);
        root.add(new ActionGroup("Run group", true) {
            @Override public void update(AnActionEvent event) {
                event.getPresentation().setPerformGroup(true);
            }
            @Override public AnAction[] getChildren(AnActionEvent event) {
                throw new AssertionError("Performable group was expanded");
            }
            @Override public void actionPerformed(AnActionEvent event) {
                label.setText("Group ran");
            }
        });
        var toolbar = ActionManager.getInstance().createActionToolbar("Fixture", root, true);
        var impl = (com.intellij.openapi.actionSystem.impl.ActionToolbarImpl) toolbar;
        impl.setBorder(new com.intellij.util.ui.JBEmptyBorder(1, 2, 3, 4));
        if (impl.getInsets().left != 2) throw new AssertionError("Unexpected toolbar border");
        toolbar.setTargetComponent(panel);
        panel.add(toolbar.getComponent());
        var contents = window.getContentManager();
        var content = ContentFactory.getInstance().createContent(panel, "Tools", false);
        contents.addContent(content);
        contents.getContents()[0] = null;
        if (window.getContentManager() != contents || contents.getContentCount() != 1
                || contents.getContent(0) != content || contents.getSelectedContent() != content)
            throw new AssertionError("Unstable window content");
        contents.setSelectedContent(content);
    }
}
