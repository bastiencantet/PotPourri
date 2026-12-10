import com.intellij.diff.DiffDialogHints;
import com.intellij.diff.DiffManager;
import com.intellij.diff.DiffRequestFactory;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.actionSystem.CommonDataKeys;
import com.intellij.openapi.editor.ex.EditorEx;
import com.intellij.openapi.fileEditor.FileDocumentManager;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.wm.ToolWindow;
import com.intellij.openapi.wm.ToolWindowFactory;
import com.intellij.psi.PsiDocumentManager;
import com.intellij.testFramework.LightVirtualFile;
import javax.swing.JLabel;

public final class WindowEditor implements ToolWindowFactory {
    @Override public void createToolWindowContent(Project project, ToolWindow window) {
        var manager = window.getContentManager();
        manager.addContent(manager.getFactory().createContent(new JLabel(project.getName()), "Fixture", false));
    }

    public static final class Compare extends AnAction {
        @Override public void actionPerformed(AnActionEvent event) {
            var project = event.getRequiredData(CommonDataKeys.PROJECT);
            var editor = (EditorEx)event.getRequiredData(CommonDataKeys.EDITOR);
            var file = event.getRequiredData(CommonDataKeys.VIRTUAL_FILE);
            var psi = event.getRequiredData(CommonDataKeys.PSI_FILE);
            var document = editor.getDocument();
            if (document.isWritable() || editor.getProject() != project || psi.getProject() != project
                    || psi.getVirtualFile() != file
                    || FileDocumentManager.getInstance().getDocument(file) != document
                    || PsiDocumentManager.getInstance(project).getPsiFile(document) != psi)
                throw new AssertionError("Wrong or writable editor attachment");

            var remote = new LightVirtualFile("remote.yaml", "state: deployed\n");
            var request = DiffRequestFactory.getInstance().createFromFiles(project, file, remote);
            DiffManager.getInstance().showDiff(project, request, DiffDialogHints.NON_MODAL);
        }
    }
}
