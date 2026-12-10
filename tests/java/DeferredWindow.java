import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.wm.ToolWindow;
import com.intellij.openapi.wm.ToolWindowFactory;
import javax.swing.JLabel;

public final class DeferredWindow implements ToolWindowFactory {
    @Override public void createToolWindowContent(Project project, ToolWindow window) {
        ApplicationManager.getApplication().invokeLater(() -> {
            var manager = window.getContentManager();
            if (manager.isDisposed()) throw new AssertionError("The live content manager was disposed");
            manager.addContent(manager.getFactory().createContent(new JLabel("Deferred fixture"), "Fixture", false));
        });
    }
}
