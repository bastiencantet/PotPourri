import com.intellij.openapi.editor.Document;
import com.intellij.openapi.fileEditor.FileDocumentManager;
import com.intellij.openapi.util.UserDataHolderBase;
import com.intellij.openapi.vfs.VirtualFile;
import java.io.InputStream;
import java.io.OutputStream;

public final class DocumentSaveTest {
    public static void main(String[] args) {
        var manager = FileDocumentManager.getInstance();
        var file = new MemoryFile();
        var document = new MemoryDocument("original");
        manager.saveAllDocuments();
        check(manager.getUnsavedDocuments().length == 0, "A worker without an editor has no unsaved documents");
        check(manager.getDocument(file) == null && manager.getFile(document) == null, "No document is attached yet");
        expectFailure(IllegalArgumentException.class, () -> manager.saveDocument(document));

        FileDocumentManager.attach(document, file);
        check(FileDocumentManager.getInstance() == manager, "The manager should remain available through attachment");
        check(manager.getCachedDocument(file) == document && manager.getDocument(file) == document,
                "The file should resolve to its attached document");
        check(manager.getFile(document) == file, "The document should resolve to its original file");
        check(manager.getDocument(new MemoryFile()) == null, "A separate file with the same path should not resolve");
        manager.saveAllDocuments();
        manager.saveDocument(document);
        manager.saveDocumentAsIs(document);

        document.setText("changed");
        check(manager.isDocumentUnsaved(document) && manager.isFileModified(file), "Edits should be tracked");
        var unsaved = manager.getUnsavedDocuments();
        check(unsaved.length == 1 && unsaved[0] == document, "The changed document should be reported as unsaved");
        unsaved[0] = null;
        check(manager.getUnsavedDocuments()[0] == document, "Callers should get a fresh array");
        expectFailure(UnsupportedOperationException.class, manager::saveAllDocuments);
        expectFailure(UnsupportedOperationException.class, () -> manager.saveDocument(document));
        expectFailure(UnsupportedOperationException.class, () -> manager.saveDocumentAsIs(document));
        check("changed".equals(document.getText()) && manager.isDocumentUnsaved(document),
                "Failed saves should leave both the contents and unsaved state intact");
        FileDocumentManager.attach(document, file);
        expectFailure(UnsupportedOperationException.class, manager::saveAllDocuments);

        document.setText("original");
        manager.saveAllDocuments();
        check(!manager.isDocumentUnsaved(document) && !manager.isFileModified(file), "Reverting should clear unsaved state");

        var untitled = new MemoryDocument("untitled");
        FileDocumentManager.attach(untitled, null);
        check(manager.getDocument(file) == null && manager.getDocument(null) == null && manager.getFile(untitled) == null,
                "An untitled snapshot should replace the previous mapping without exposing a file");
        expectFailure(IllegalArgumentException.class, () -> manager.saveDocumentAsIs(document));
        manager.saveDocument(untitled);
        untitled.setText("new text");
        check(manager.isDocumentUnsaved(untitled), "Edits to untitled snapshots should be tracked");
        expectFailure(UnsupportedOperationException.class, manager::saveAllDocuments);
    }

    private static final class MemoryFile extends VirtualFile {
        @Override public String getPath() { return "/fixture.txt"; }

        @Override public InputStream getInputStream() { throw new AssertionError("Unexpected file read"); }

        @Override public OutputStream getOutputStream(Object requestor, long stamp, long timestamp) {
            throw new AssertionError("Unexpected file write");
        }
    }

    private static final class MemoryDocument extends UserDataHolderBase implements Document {
        private String text;

        MemoryDocument(String text) { this.text = text; }
        @Override public String getText() { return text; }
        @Override public void setText(CharSequence text) { this.text = text.toString(); }
        @Override public boolean isWritable() { return true; }
        @Override public int getLineCount() { return 1; }
        @Override public int getLineNumber(int offset) { return 0; }
        @Override public int getLineStartOffset(int line) { return 0; }
        @Override public int getLineEndOffset(int line) { return text.length(); }
        @Override public int getLineSeparatorLength(int line) { return 0; }
    }

    private static void expectFailure(Class<? extends RuntimeException> type, Runnable save) {
        try {
            save.run();
        } catch (RuntimeException error) {
            if (type.isInstance(error)) return;
            throw error;
        }
        throw new AssertionError("Expected " + type.getSimpleName());
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
