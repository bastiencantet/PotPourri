import com.intellij.openapi.actionSystem.ActionManager;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.wm.ToolWindow;
import com.intellij.openapi.wm.ToolWindowFactory;
import com.intellij.ui.content.ContentFactory;
import java.util.List;
import javax.swing.JLabel;

public final class LegacyFragmentWindow implements ToolWindowFactory {
    private static JLabel state;

    public static final class FragmentAction extends AnAction {
        @Override public void actionPerformed(AnActionEvent event) {
            state.setText("Legacy fragment executed");
        }
    }

    @Override public void createToolWindowContent(Project project, ToolWindow window) {
        state = new JLabel("Base window ready");
        var action = ActionManager.getInstance().getAction("demo.legacy");
        if (action != null) window.setTitleActions(List.of(action));
        window.getContentManager().addContent(ContentFactory.getInstance().createContent(state, "Legacy", false));
    }
}
