import com.intellij.openapi.actionSystem.*;
import com.intellij.openapi.editor.*;
import com.intellij.openapi.editor.actionSystem.*;

public final class ReadOnlyEditor extends EditorAction {
    public ReadOnlyEditor() {
        super(new EditorWriteActionHandler() {
            public void executeWriteAction(Editor editor, Caret caret, DataContext context) {
                editor.getDocument().insertString(0, "discard");
                throw new IllegalStateException("Failure after insert");
            }
        });
    }
}
