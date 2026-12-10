import com.intellij.find.*;
import com.intellij.openapi.actionSystem.*;
import com.intellij.openapi.editor.*;
import com.intellij.openapi.editor.actions.IncrementalFindAction;
import java.util.List;

public final class FindOccurrences extends AnAction {
    @Override public void actionPerformed(AnActionEvent event) {
        Editor editor = event.getRequiredData(CommonDataKeys.EDITOR);
        var manager = FindManager.getInstance(editor.getProject());
        var model = new FindModel();
        var text = editor.getDocument().getCharsSequence();
        model.setStringToFind("test");
        model.setWholeWordsOnly(true);
        var first = manager.findString(text, 0, model);
        if (!first.isStringFound() || first.getStartOffset() != 0 || first.getEndOffset() != 4)
            throw new AssertionError("Wrong first match");
        model.setCaseSensitive(true);
        if (manager.findString(text, 0, model).getStartOffset() != 13)
            throw new AssertionError("Case or whole word mismatch");
        model.setForward(false);
        if (manager.findString(text, 13, model).isStringFound())
            throw new AssertionError("Unexpected reverse match");
        model.setWholeWordsOnly(false);
        if (manager.findString(text, 13, model).getStartOffset() != 5)
            throw new AssertionError("Wrong reverse match");
        model.setStringToFind("");
        if (manager.findString(text, 4, model).isStringFound())
            throw new AssertionError("Empty search did not terminate");
        if (IncrementalFindAction.SEARCH_DISABLED.get(editor, false))
            throw new AssertionError("Unexpected search state");
        var start = editor.offsetToLogicalPosition(0);
        var end = editor.offsetToLogicalPosition(4);
        var last = editor.offsetToLogicalPosition(17);
        editor.getCaretModel().setCaretsAndSelections(List.of(
            new CaretState(end, start, end),
            new CaretState(last, editor.offsetToLogicalPosition(13), last),
            new CaretState(start, start, end)));
    }
}
