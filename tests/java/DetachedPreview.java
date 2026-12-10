import com.intellij.openapi.actionSystem.*;
import com.intellij.openapi.editor.*;
import com.intellij.openapi.editor.ex.EditorEx;
import com.intellij.openapi.editor.colors.EditorColorsManager;
import com.intellij.application.options.colors.ColorAndFontOptions;
import com.intellij.psi.PsiDocumentManager;
import javax.swing.*;

public final class DetachedPreview extends AnAction {
    @Override public void actionPerformed(AnActionEvent event) {
        var active = event.getRequiredData(CommonDataKeys.EDITOR);
        var file = event.getRequiredData(CommonDataKeys.PSI_FILE);
        var factory = EditorFactory.getInstance();
        var document = factory.createDocument("one\r\n😀\r");
        var viewer = (EditorEx)factory.createViewer(document);
        var editor = factory.createEditor(document, active.getProject());
        try {
            var scheme = EditorColorsManager.getInstance().getGlobalScheme();
            var options = new ColorAndFontOptions();
            options.reset();
            viewer.setColorsScheme(options.selectScheme(scheme.getName()));
            viewer.getSettings().setLineNumbersShown(true);
            var view = (JTextArea)viewer.getContentComponent();
            var field = (JTextArea)editor.getContentComponent();
            field.setTabSize(3);
            if (com.intellij.openapi.editor.ex.util.EditorUtil.getTabSize(editor) != 3)
                throw new AssertionError("Wrong preview tab width");
            if (!viewer.isViewer() || view.isEditable() || !field.isEditable()
                    || viewer.getDocument() != document || editor.getSettings().isLineNumbersShown()
                    || !viewer.getSettings().isLineNumbersShown() || viewer.getColorsScheme() != scheme
                    || !view.getText().equals("one\n😀\n") || document.getLineCount() != 3
                    || document.getLineEndOffset(1) != 6 || document.getLineStartOffset(2) != 7
                    || document.getLineSeparatorLength(2) != 0)
                throw new AssertionError("Invalid preview state");
            editor.getSelectionModel().setSelection(6, 4);
            if (!"😀".equals(field.getSelectedText()) || field.getCaretPosition() != 4)
                throw new AssertionError("Expected reversed UTF-16 selection");
            field.replaceSelection("two");
            if (!document.getText().equals("one\ntwo\n") || !view.getText().equals(document.getText()))
                throw new AssertionError("Shared text is out of sync");
            viewer.getDocument().setText("updated");
            if (!field.getText().equals("updated") || !(viewer.getComponent() instanceof JPanel))
                throw new AssertionError("Detached view did not refresh");
            if (PsiDocumentManager.getInstance(active.getProject()).getPsiFile(active.getDocument()) != file
                    || !active.getDocument().getText().equals("original"))
                throw new AssertionError("Active document changed");
        } finally {
            factory.releaseEditor(viewer);
            factory.releaseEditor(editor);
        }
        if (!viewer.isDisposed() || !editor.isDisposed()) throw new AssertionError("Preview still active");
        com.intellij.openapi.ui.Messages.showInfoMessage(document.getText(), "Preview");
    }
}
