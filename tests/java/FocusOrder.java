import com.intellij.openapi.actionSystem.*;
import com.intellij.openapi.util.TextRange;
import com.intellij.ui.components.JBTextField;
import com.intellij.ui.components.labels.LinkLabel;
import com.intellij.util.ui.EDT;
import com.intellij.util.ui.table.ComponentsListFocusTraversalPolicy;
import java.awt.Component;
import java.util.List;
import javax.swing.JPanel;

public final class FocusOrder extends AnAction {
    @Override public void actionPerformed(AnActionEvent event) {
        EDT.assertIsEdt();
        var editor = event.getRequiredData(CommonDataKeys.EDITOR);
        if (editor.isOneLineMode()) throw new AssertionError("Unexpected editor mode");
        var root = new JPanel();
        var group = new JPanel();
        var field = new JBTextField("one", 4);
        var link = new LinkLabel<String>("Change", null, (source, value) -> field.setText(value), "two");
        var other = new JBTextField(6);
        root.add(field);
        root.add(group);
        group.add(link);
        root.add(other);
        var policy = new ComponentsListFocusTraversalPolicy() {
            @Override protected List<Component> getOrderedComponents() { return List.of(field, link, other); }
        };
        if (policy.getDefaultComponent(root) != field || policy.getComponentBefore(root, field) != other
                || policy.getComponentAfter(root, other) != field || policy.getComponentAfter(root, field) != link)
            throw new AssertionError("Invalid focus order");
        group.setVisible(false);
        if (policy.getComponentAfter(root, field) != other) throw new AssertionError("Hidden target");
        group.setVisible(true);
        link.setEnabled(false);
        link.doClick();
        if (policy.getComponentBefore(root, other) != field || !field.getText().equals("one"))
            throw new AssertionError("Disabled link was activated");
        link.setEnabled(true);
        link.getActionMap().get("activate").actionPerformed(null);
        var range = TextRange.create(0, 3);
        if (!range.contains(TextRange.from(1, 2)) || range.isEmpty()) throw new AssertionError("Bad range");
        editor.getDocument().replaceString(range.getStartOffset(), range.getEndOffset(), field.getText());
    }
}
