package potpourri;

import com.intellij.lang.Language;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.psi.PsiDocumentManager;
import com.intellij.psi.PsiManager;
import javax.swing.SwingUtilities;

public final class PsiManagerTest {
    public static void main(String[] args) throws Exception {
        SwingUtilities.invokeAndWait(PsiManagerTest::checkSnapshotLookup);
    }

    private static void checkSnapshotLookup() {
        Project project = () -> "Example";
        Project anotherProject = () -> "Example";
        var manager = PsiManager.getInstance(project);
        var untracked = new VirtualFile() {
            public String getPath() { throw new AssertionError("Lookup must not read the file path"); }
        };
        check(manager.findFile(untracked) == null, "An unattached file has no PSI");
        check(manager == PsiManager.getInstance(project), "The manager is a project service");

        String path = "/snapshot/config.yaml";
        var snapshot = new Snapshot("config.yaml", "kind: Demo");
        var editor = new EditorSnapshot(snapshot, project, path, new int[]{0}, new int[]{0}, 0, true);
        var file = editor.getVirtualFile();
        var document = editor.getDocument();
        var documentManager = PsiDocumentManager.getInstance(project);
        check(manager.findFile(file) == snapshot && documentManager.getPsiFile(document) == snapshot,
                "Both managers return the attached PSI");
        var samePath = new VirtualFile() {
            public String getPath() { return path; }
        };
        check(manager.findFile(samePath) == null && manager.findFile(untracked) == null
                && manager.findFile(null) == null, "Lookup uses the attached file identity");
        check(PsiManager.getInstance(anotherProject).findFile(file) == null,
                "Projects with the same name stay isolated");
        var provider = snapshot.getViewProvider();
        check(provider.getPsi(snapshot.getLanguage()) == snapshot
                && provider.getPsi(Language.ANY) == null, "The view exposes the attached PSI and its language");

        document.setText("kind: Changed");
        check(manager.findFile(file) == null && provider.getPsi(snapshot.getLanguage()) == null,
                "Invalidated PSI is unavailable");
        documentManager.commitDocument(document);
        var committed = manager.findFile(file);
        check(committed != null && committed != snapshot && "kind: Changed".equals(committed.getText())
                && committed == documentManager.getPsiFile(document), "Lookup follows the committed snapshot");

        new EditorSnapshot(new Snapshot("untitled", "unsaved"), project, "", new int[]{0}, new int[]{0}, 0, false);
        check(manager.findFile(file) == null && manager.findFile(null) == null,
                "A pathless snapshot does not match an earlier virtual file");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
