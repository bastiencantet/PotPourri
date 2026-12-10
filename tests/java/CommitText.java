import com.intellij.openapi.actionSystem.*;
import com.intellij.openapi.util.TextRange;
import com.intellij.psi.*;
import com.intellij.psi.codeStyle.CodeStyleManager;

public final class CommitText extends AnAction {
    @Override public void actionPerformed(AnActionEvent event) {
        var before = event.getRequiredData(CommonDataKeys.PSI_FILE);
        var editor = event.getRequiredData(CommonDataKeys.EDITOR);
        var document = editor.getDocument();
        var manager = PsiDocumentManager.getInstance(editor.getProject());
        manager.commitDocument(document);
        if (manager.getPsiFile(document) != before) throw new AssertionError("Unexpected refresh");
        document.insertString(0, "😃");
        if (manager.isCommitted(document) || manager.getUncommittedDocuments()[0] != document)
            throw new AssertionError("Missing pending document");
        manager.commitDocument(document);
        var after = event.getRequiredData(CommonDataKeys.PSI_FILE);
        if (before.isValid() || manager.getDocument(before) != null || manager.getPsiFile(document) != after
                || manager.getDocument(after) != document || after.getProject() != editor.getProject()
                || after.getVirtualFile() != before.getVirtualFile() || !after.getText().equals("😃abc")
                || manager.hasUncommitedDocuments()) throw new AssertionError("Stale file mapping");
        var style = CodeStyleManager.getInstance(editor.getProject());
        style.adjustLineIndent(after, new TextRange(0, 5));
        try {
            style.adjustLineIndent(before, new TextRange(0, 1));
            throw new AssertionError("Accepted a stale range");
        } catch (IllegalArgumentException expected) {}
        document.insertString(5, "!");
        manager.commitAllDocuments();
        if (after.isValid() || !manager.getPsiFile(document).getText().equals("😃abc!"))
            throw new AssertionError("Second commit did not refresh text");
    }
}
