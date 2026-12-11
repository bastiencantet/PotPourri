import com.intellij.ide.scratch.RootType;
import com.intellij.ide.scratch.ScratchFileService;
import com.intellij.openapi.command.CommandProcessor;
import com.intellij.openapi.editor.impl.PreviewDocument;
import com.intellij.openapi.fileEditor.*;
import com.intellij.openapi.fileEditor.ex.FileEditorManagerEx;
import com.intellij.openapi.fileEditor.impl.FileDocumentManagerImpl;
import com.intellij.openapi.fileEditor.impl.FileEditorOpenOptions;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.UserDataHolderBase;
import com.intellij.openapi.vfs.VfsUtil;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.testFramework.LightVirtualFile;
import java.beans.PropertyChangeListener;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JLabel;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;

public final class DetachedFileEditorsTest {
    private static class Editor extends UserDataHolderBase implements FileEditor {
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

    private static final class TextPreview extends Editor implements TextEditor {
        private final com.intellij.openapi.editor.Editor editor;

        TextPreview(Project project) {
            var factory = com.intellij.openapi.editor.EditorFactory.getInstance();
            editor = factory.createViewer(factory.createDocument("preview"), project);
        }

        @Override public com.intellij.openapi.editor.Editor getEditor() { return editor; }
        @Override public JComponent getComponent() { return editor.getComponent(); }
        @Override public void dispose() {
            com.intellij.openapi.editor.EditorFactory.getInstance().releaseEditor(editor);
            super.dispose();
        }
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
            public boolean accept(Project project, VirtualFile file) { return file instanceof LightVirtualFile && !(file instanceof ScratchFileService.ScratchFile); }
            public FileEditor createEditor(Project project, VirtualFile file) {
                return "txt".equals(file.getExtension()) ? new TextPreview(project) : new Editor();
            }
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
        assert first.getSelectedFiles().length == 1 && first.getSelectedFiles()[0] == file;
        assert first.getSelectedTextEditor() == null;
        assert first.openFile(file, null, options) == opened;
        assert second.getAllEditors().length == 0;
        assert second.getSelectedFiles().length == 0;
        assert FileDocumentManager.getInstance().getDocument(file) == document;
        assert FileDocumentManager.getInstance().getFile(document) == file;
        assert FileDocumentManager.getInstance().getUnsavedDocuments().length == 0;
        var documentEvents = new ArrayList<String>();
        var parent = com.intellij.openapi.util.Disposer.newDisposable("preview document listener");
        com.intellij.openapi.editor.EditorFactory.getInstance().getEventMulticaster()
                .addDocumentListener(new com.intellij.openapi.editor.event.DocumentListener() {
                    @Override public void beforeDocumentChange(com.intellij.openapi.editor.event.DocumentEvent event) {
                        assert event.getDocument() == document && event.getOffset() == 0;
                        assert event.getOldLength() == 7 && event.getNewLength() == 7;
                        assert event.getDocument().getText().equals("fixture output");
                        documentEvents.add(event.getOldFragment().toString());
                    }
                    @Override public void documentChanged(com.intellij.openapi.editor.event.DocumentEvent event) {
                        assert event.getDocument().getText().equals("updated output");
                        documentEvents.add(event.getNewFragment().toString());
                    }
                }, parent);
        document.replaceString(0, 7, "updated");
        assert documentEvents.equals(List.of("fixture", "updated"));
        com.intellij.openapi.util.Disposer.dispose(parent);
        document.setText("fixture output");
        assert documentEvents.equals(List.of("fixture", "updated"));
        var message = new java.util.concurrent.atomic.AtomicReference<>("initial notice");
        com.intellij.ui.EditorNotificationProvider notification = (project, candidate) -> {
            assert com.intellij.openapi.application.ApplicationManager.getApplication().isReadAccessAllowed();
            if (project != firstProject || candidate != file) return null;
            return selected -> selected.getFile() == candidate ? new JLabel(message.get()) : null;
        };
        com.intellij.ui.EditorNotificationProvider.EP_NAME.register(notification);
        var notices = com.intellij.ui.EditorNotifications.getInstance(firstProject);
        assert ((JLabel)notices.getPanels(editor).get(0)).getText().equals("initial notice");
        assert com.intellij.ui.EditorNotifications.getInstance(secondProject).getPanels(editor).isEmpty();
        message.set("revised notice");
        assert ((JLabel)notices.getPanels(editor).get(0)).getText().equals("initial notice");
        notices.updateAllNotifications();
        assert ((JLabel)notices.getPanels(editor).get(0)).getText().equals("revised notice");
        java.lang.ref.Reference.reachabilityFence(notification);
        var textFile = new LightVirtualFile("second.txt");
        var text = (TextEditor) first.openFile(textFile, null, options).getAllEditors().get(0);
        assert first.getSelectedTextEditor() == text.getEditor() && first.getSelectedFiles()[0] == textFile;
        assert second.getSelectedTextEditor() == null;
        first.closeFile(textFile);
        assert text.getEditor().isDisposed() && first.getSelectedEditor() == editor;
        first.dispose();
        assert first.getSelectedEditor() == null && !editor.isValid();
        assert first.getSelectedFiles().length == 0;
        assert FileDocumentManager.getInstance().getDocument(file) == null;
        assert FileDocumentManager.getInstance().getFile(document) == null;
        assert events.equals(List.of("open test.log", "open second.txt", "close second.txt", "close test.log"));
    }

    private static void scratchPreviews() {
        var root = new RootType("fixture", "Read-only scratch previews") {};
        Project first = () -> "Same display name";
        Project second = () -> "Same display name";
        var firstFile = createScratch(first, root, "nested/pod.yaml");
        var secondFile = createScratch(second, root, "nested/pod.yaml");
        assert firstFile != secondFile;
        assert firstFile == createScratch(first, root, "nested/pod.yaml");
        try {
            createScratch(first, root, "../outside.yaml");
            throw new AssertionError("A scratch name cannot escape its root");
        } catch (java.io.UncheckedIOException expected) {}

        var editors = new FileEditorManagerEx(first);
        var options = new FileEditorOpenOptions(true, true, false, false, false,
                -1, false, null, false, false, null, 0, null);
        var editor = editors.openFile(firstFile, null, options).getAllEditors().get(0);
        var text = (JTextArea) ((JScrollPane) editor.getComponent()).getViewport().getView();
        assert !text.isEditable() && text.getText().equals("kind: Pod\n");
        assert firstFile.getPath().equals("/scratch/fixture/nested/pod.yaml");
        editors.dispose();
    }

    private static VirtualFile createScratch(Project project, RootType root, String path) {
        var file = new java.util.concurrent.atomic.AtomicReference<VirtualFile>();
        CommandProcessor.getInstance().executeCommand(project, () -> {
            try {
                file.set(ScratchFileService.getInstance().findFile(root, path, ScratchFileService.Option.create_if_missing));
                VfsUtil.saveText(file.get(), "kind: Pod\n");
            } catch (IOException error) {
                throw new java.io.UncheckedIOException(error);
            }
        }, "Create test scratch preview", null);
        return file.get();
    }

    public static void main(String[] args) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            run();
            scratchPreviews();
        });
        System.out.println("Detached file editor checks passed");
    }
}
