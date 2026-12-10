import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.Messages;
import com.intellij.openapi.wm.ToolWindow;
import com.intellij.openapi.wm.ToolWindowFactory;
import com.intellij.ui.content.ContentFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;

public final class ConfirmationWindow implements ToolWindowFactory {
    @Override public void createToolWindowContent(Project project, ToolWindow window) {
        var application = ApplicationManager.getApplication();
        var state = new JLabel("Ready");
        Runnable ask = () -> {
            int choice = Messages.showYesNoDialog(project, "Proceed with the fixture?", "Confirm later", null);
            application.invokeLater(() -> state.setText(choice == Messages.YES ? "Accepted" : "Declined"));
        };
        var background = new JButton("Ask in a background task");
        background.addActionListener(event -> {
            var task = new Thread(ask, "Confirmation fixture");
            task.setDaemon(true);
            task.start();
        });
        var deferredEdt = new JButton("Ask later on Swing");
        deferredEdt.addActionListener(event -> application.invokeLater(ask));
        var panel = new JPanel();
        panel.add(state);
        panel.add(background);
        panel.add(deferredEdt);
        window.getContentManager().addContent(ContentFactory.getInstance().createContent(panel, "Main", false));
    }
}
