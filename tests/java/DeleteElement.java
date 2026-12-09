import com.intellij.openapi.actionSystem.*;
import com.intellij.openapi.command.WriteCommandAction;
import com.intellij.openapi.project.DumbAwareAction;
import com.intellij.psi.PsiDocumentManager;

public final class DeleteElement extends DumbAwareAction {
    @Override public void update(AnActionEvent event) {
        if (event.getPlace().isEmpty() || event.getInputEvent() != null || event.getModifiers() != 0)
            throw new AssertionError("Unexpected action context");
        event.getPresentation().setText("Delete element", false);
    }

    @Override public void actionPerformed(AnActionEvent event) {
        if (!"Delete element".equals(event.getPresentation().getText()))
            throw new AssertionError("Presentation was lost");
        var file = event.getRequiredData(CommonDataKeys.PSI_FILE);
        var leaf = event.getRequiredData(CommonDataKeys.PSI_ELEMENT);
        var project = getEventProject(event);
        var manager = PsiDocumentManager.getInstance(project);
        var editor = event.getRequiredData(CommonDataKeys.EDITOR);
        var doc = editor.getDocument();
        if (editor.isColumnMode() || manager.getDocument(file) != doc || manager.getPsiFile(doc) != file
                || leaf.getProject() != project || !manager.isCommitted(doc))
            throw new AssertionError("Inconsistent PSI context");
        WriteCommandAction.runWriteCommandAction(project, leaf::delete);
        if (leaf.isValid() || file.isValid() || manager.isCommitted(doc)
                || event.getData(CommonDataKeys.PSI_FILE) != null || manager.getCachedPsiFile(doc) != null)
            throw new AssertionError("Expected stale PSI to be invalidated");
        try {
            leaf.delete();
            throw new AssertionError("A stale range was reused");
        } catch (IllegalStateException expected) {}
    }
}
