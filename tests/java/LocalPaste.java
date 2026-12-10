import com.intellij.openapi.actionSystem.*;
import com.intellij.openapi.editor.*;
import com.intellij.openapi.ide.CopyPasteManager;
import java.awt.datatransfer.*;
import java.util.List;

public final class LocalPaste extends AnAction {
    protected LocalPaste() {}

    @Override public void actionPerformed(AnActionEvent event) {
        Editor editor = event.getData(CommonDataKeys.EDITOR);
        var clipboard = CopyPasteManager.getInstance();
        if (clipboard.getContents() != null) throw new AssertionError("Unexpected clipboard input");
        clipboard.setContents(new StringSelection("A😀\r\nB"));
        var source = EditorModificationUtil.getContentsToPasteToEditor(null);
        String text = EditorModificationUtil.getStringContent(source);
        if (!text.equals(clipboard.getContents(DataFlavor.stringFlavor))
                || !clipboard.areDataFlavorsAvailable(DataFlavor.stringFlavor)
                || clipboard.getContents(DataFlavor.imageFlavor) != null
                || EditorModificationUtil.getContentsToPasteToEditor(() -> null) != null)
            throw new AssertionError("Unexpected transfer flavor or source");
        var splitter = new ClipboardTextPerCaretSplitter();
        var offsets = new CaretStateTransferableData(new int[]{1, 5}, new int[]{3, 6});
        if (!splitter.split(text, offsets, 2).equals(List.of("😀", "B"))
                || !splitter.split(text, null, 3).equals(List.of(text, text, text))
                || !splitter.split(text, null, 1).equals(List.of(text)))
            throw new AssertionError("Unexpected clipboard split");
        var parts = splitter.split(text, null, editor.getCaretModel().getCaretCount()).iterator();
        editor.getCaretModel().runForEachCaret(caret -> {
            int end = EditorModificationUtil.insertStringAtCaret(editor, parts.next(), false, true);
            if (caret.hasSelection() || caret.getOffset() != end) throw new AssertionError("Wrong caret");
        });
    }
}
