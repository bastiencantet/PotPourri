import com.intellij.openapi.actionSystem.*;
import com.intellij.openapi.editor.*;

public final class BoundaryEdits extends AnAction {
    @Override public void actionPerformed(AnActionEvent event) {
        var editor = event.getRequiredData(CommonDataKeys.EDITOR);
        var document = editor.getDocument();
        var model = editor.getCaretModel();
        var first = model.getAllCarets().get(0);
        var second = model.getAllCarets().get(1);
        document.insertString(2, ":");
        if (!"ab".equals(first.getSelectedText()) || !"😀c".equals(second.getSelectedText()))
            throw new AssertionError("Boundary insertion changed the selected text");
        document.insertString(5, ".");
        if (!"😀.c".equals(second.getSelectedText()) || second.getLeadSelectionOffset() <= second.getOffset())
            throw new AssertionError("Interior insertion lost a reversed selection");
        document.insertString(0, "<");
        document.insertString(document.getTextLength(), ">");
        editor.getScrollingModel().scrollToCaret(ScrollType.RELATIVE);
    }
}
