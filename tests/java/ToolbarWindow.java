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

    @Override public void createToolWindowContent(Project project, ToolWindow window) {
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
        window.getContentManager().addContent(ContentFactory.getInstance().createContent(panel, "Tools", false));
    }
}
