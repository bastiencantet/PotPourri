import com.intellij.openapi.editor.impl.PreviewDocument;
import com.intellij.openapi.fileEditor.*;
import com.intellij.openapi.fileEditor.ex.FileEditorManagerEx;
import com.intellij.openapi.fileEditor.impl.FileDocumentManagerImpl;
import com.intellij.openapi.fileEditor.impl.FileEditorOpenOptions;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.UserDataHolderBase;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.testFramework.LightVirtualFile;
import java.beans.PropertyChangeListener;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JLabel;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;

public final class DetachedFileEditorsTest {
    private static final class Editor extends UserDataHolderBase implements FileEditor {
        private final JLabel component = new JLabel("Detached preview");
        private boolean disposed;
        public JComponent getComponent() { return component; }
        public JComponent getPreferredFocusedComponent() { return component; }
        public String getName() { return component.getText(); }
        public boolean isModified() { return false; }
        public boolean isValid() { return !disposed; }
        public void addPropertyChangeListener(PropertyChangeListener listener) {}
        public void removePropertyChangeListener(PropertyChangeListener listener) {}
        public void dispose() { disposed = true; }
    }

    private static void run() {
        Project firstProject = () -> "Same display name";
        Project secondProject = () -> "Same display name";
        var first = new FileEditorManagerEx(firstProject);
        var second = new FileEditorManagerEx(secondProject);
        var events = new ArrayList<String>();
        firstProject.getMessageBus().connect().subscribe(FileEditorManagerListener.FILE_EDITOR_MANAGER,
                new FileEditorManagerListener() {
                    public void fileOpened(FileEditorManager source, VirtualFile file) {
                        assert source == first;
                        events.add("open " + file.getName());
                    }

                    public void fileClosed(FileEditorManager source, VirtualFile file) {
                        assert source == first;
                        events.add("close " + file.getName());
                    }
                });
        var provider = new FileEditorProvider() {
            public boolean accept(Project project, VirtualFile file) { return file instanceof LightVirtualFile; }
            public FileEditor createEditor(Project project, VirtualFile file) { return new Editor(); }
            public String getEditorTypeId() { return "test.preview"; }
            public FileEditorPolicy getPolicy() { return FileEditorPolicy.HIDE_DEFAULT_EDITOR; }
        };
        FileEditorProvider.EP_FILE_EDITOR_PROVIDER.register(provider);

        var file = new LightVirtualFile("test.log");
        var document = new PreviewDocument("fixture output");
        FileDocumentManagerImpl.registerDocument(document, file);
        var options = new FileEditorOpenOptions(false, true, false, false, false,
                -1, false, null, false, false, null, 2033, null);
        var opened = first.openFile(file, null, options);
        var editor = opened.getAllEditors().get(0);
        assert editor == first.getSelectedEditor() && editor.getFile() == file;
        assert first.openFile(file, null, options) == opened;
        assert second.getAllEditors().length == 0;
        assert FileDocumentManager.getInstance().getDocument(file) == document;
        assert FileDocumentManager.getInstance().getFile(document) == file;
        assert FileDocumentManager.getInstance().getUnsavedDocuments().length == 0;
        first.dispose();
        assert first.getSelectedEditor() == null && !editor.isValid();
        assert FileDocumentManager.getInstance().getDocument(file) == null;
        assert FileDocumentManager.getInstance().getFile(document) == null;
        assert events.equals(List.of("open test.log", "close test.log"));
    }

    public static void main(String[] args) throws Exception {
        SwingUtilities.invokeAndWait(DetachedFileEditorsTest::run);
        System.out.println("Detached file editor checks passed");
    }
}
