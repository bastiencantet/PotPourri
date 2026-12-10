import com.intellij.openapi.actionSystem.*;
import com.intellij.openapi.editor.actionSystem.EditorAction;

public final class WordSelection extends AnAction {
    @Override public void actionPerformed(AnActionEvent event) {
        var manager = ActionManager.getInstance();
        var action = (EditorAction)manager.getAction("EditorSelectWord");
        var editor = event.getRequiredData(CommonDataKeys.EDITOR);
        if (!"EditorSelectWord".equals(manager.getId(action))) throw new AssertionError("Missing action ID");
        setInjectedContext(true);
        if (!isInInjectedContext()) throw new AssertionError("Missing context preference");
        editor.getSettings().setCamelWords(true);
        var carets = editor.getCaretModel().getAllCarets();
        action.getHandler().execute(editor, null, event.getDataContext());
        if (!"HTTP".equals(carets.get(0).getSelectedText()) || !"Value".equals(carets.get(1).getSelectedText()))
            throw new AssertionError("Wrong subword selection");
        action.getHandler().execute(editor, carets.get(0), event.getDataContext());
        if (!"myHTTPServer".equals(carets.get(0).getSelectedText())
                || !"Value".equals(carets.get(1).getSelectedText()))
            throw new AssertionError("Selection did not expand independently");
    }
}
