import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.DialogWrapper;
import com.intellij.openapi.wm.ToolWindow;
import com.intellij.openapi.wm.ToolWindowFactory;
import com.intellij.ui.content.ContentFactory;
import javax.swing.*;

public final class ModalWindow implements ToolWindowFactory {
    @Override public void createToolWindowContent(Project project, ToolWindow window) {
        JPanel panel = new JPanel();
        JLabel state = new JLabel("Ready");
        JButton open = new JButton("Open");
        open.addActionListener(event -> {
            ClassLoader original = Thread.currentThread().getContextClassLoader();
            if (original != ModalWindow.class.getClassLoader()) throw new AssertionError("Wrong action loader");
            var question = new DialogWrapper(project) {
                private final JLabel validation = new JLabel();
                private final JTextField text = new JTextField("Initial");
                private boolean checkedOnce;
                {
                    setTitle("Confirm fixture");
                    setOKButtonText("Use selection");
                    setOKActionEnabled(false);
                    init();
                }

                @Override protected JComponent createCenterPanel() {
                    JCheckBox check = new JCheckBox("Select fixture");
                    check.addActionListener(ignored -> setOKActionEnabled(check.isSelected()));
                    var form = new JPanel();
                    form.add(check);
                    text.getAccessibleContext().setAccessibleName("Fixture value");
                    form.add(text);
                    form.add(validation);
                    return form;
                }

                @Override protected void doOKAction() {
                    if (!checkedOnce) {
                        validation.setText("Review the selection");
                        checkedOnce = true;
                    } else {
                        if (!"café 🐳".equals(text.getText())) throw new AssertionError("Wrong text value");
                        super.doOKAction();
                    }
                }
            };
            state.setText(question.showAndGet() ? "Accepted" : "Cancelled");
            if (original != Thread.currentThread().getContextClassLoader())
                throw new AssertionError("Loader changed during the dialog");
        });
        panel.add(state);
        panel.add(open);
        window.getContentManager().addContent(ContentFactory.getInstance().createContent(panel, "Main", false));
    }
}
