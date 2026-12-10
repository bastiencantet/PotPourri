import com.intellij.openapi.actionSystem.*;
import com.intellij.openapi.ui.DialogWrapper;
import javax.swing.*;

public final class ConfirmSettings extends AnAction {
    @Override public void actionPerformed(AnActionEvent event) {
        var document = event.getRequiredData(CommonDataKeys.EDITOR).getDocument();
        document.insertString(0, "staged ");
        var dialog = new DialogWrapper(event.getProject()) {
            { setTitle("Options"); init(); }
            @Override protected JComponent createCenterPanel() {
                var panel = new JPanel();
                panel.add(new JCheckBox("Trim", true));
                panel.add(new JComboBox<>(new String[]{"UTF-8", "UTF-16"}));
                var toolbar = new JToolBar();
                var adjust = new JButton(com.intellij.ui.CommonActionsPanel.Buttons.UP.getIcon());
                adjust.setToolTipText("Adjust");
                adjust.addActionListener(event -> { throw new AssertionError("Preview executed an action"); });
                toolbar.add(adjust);
                panel.add(toolbar);
                return panel;
            }
            @Override protected void doOKAction() {
                super.doOKAction();
                document.setText("confirmed");
            }
        };
        if (!dialog.showAndGet()) document.setText("must not escape cancellation");
    }
}
