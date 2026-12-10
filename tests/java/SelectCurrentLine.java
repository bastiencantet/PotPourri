import com.intellij.openapi.actionSystem.*;
import com.intellij.openapi.editor.*;

public final class SelectCurrentLine extends AnAction {
    @Override public void actionPerformed(AnActionEvent event) {
        var editor = event.getRequiredData(CommonDataKeys.EDITOR);
        var model = editor.getCaretModel();
        model.moveToVisualPosition(new VisualPosition(0, 1));
        editor.getSelectionModel().selectLineAtCaret();
        if (!"ab\n".equals(editor.getSelectionModel().getSelectedText()))
            throw new AssertionError("The line separator must be included");
        model.moveToLogicalPosition(new LogicalPosition(1, 2));
        model.getCurrentCaret().selectLineAtCaret();
    }
}
