import com.intellij.openapi.actionSystem.*;
import com.intellij.openapi.editor.*;
import com.intellij.openapi.editor.actionSystem.*;

public final class ReadOnlyEditor extends EditorAction {
    public ReadOnlyEditor() {
        super(new EditorWriteActionHandler() {
            public void executeWriteAction(Editor editor, Caret caret, DataContext context) {
                throw new AssertionError("The bridge dispatched a write");
            }
        });
    }
}
