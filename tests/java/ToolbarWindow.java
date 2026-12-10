import com.intellij.openapi.actionSystem.*;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.wm.*;
import com.intellij.ui.content.ContentFactory;
import javax.swing.*;

public final class ToolbarWindow implements ToolWindowFactory {
    private static final DataKey<String> NAME = DataKey.create("fixture.name");

    private static final class Target extends JPanel implements UiDataProvider {
        @Override public void uiDataSnapshot(DataSink sink) { sink.set(NAME, "child"); }
    }

    @Override public void init(ToolWindow window) {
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
        var child = new AnAction("Template") {
            @Override public void update(AnActionEvent event) {
                if (!"Template".equals(event.getPresentation().getText()))
                    throw new AssertionError("Presentation leaked across updates");
                event.getPresentation().setText("Run " + event.getRequiredData(NAME));
                event.getPresentation().setEnabled(label.getText().equals("Ready"));
            }
            @Override public void actionPerformed(AnActionEvent event) {
                label.setText(event.getPlace() + " " + event.getRequiredData(NAME));
            }
        };
        var hidden = new AnAction("Hidden") {
            @Override public void update(AnActionEvent event) { event.getPresentation().setVisible(false); }
            @Override public void actionPerformed(AnActionEvent event) { throw new AssertionError("Hidden action"); }
        };
        var group = new ActionGroup(() -> "More", true) {
            @Override public AnAction[] getChildren(AnActionEvent event) {
                return event.getData(NAME) == null ? EMPTY_ARRAY : new AnAction[]{hidden, child};
            }
        };
        var root = new DefaultActionGroup();
        root.addSeparator();
        root.add(group);
        var toolbar = ActionManager.getInstance().createActionToolbar("Fixture", root, true);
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
