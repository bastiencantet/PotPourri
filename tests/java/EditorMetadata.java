import com.intellij.lang.*;
import com.intellij.openapi.actionSystem.*;
import com.intellij.openapi.editor.markup.*;
import com.intellij.openapi.project.DumbService;
import com.intellij.openapi.ui.Messages;
import com.intellij.psi.util.PsiUtilBase;
import com.intellij.ui.ColoredSideBorder;
import java.awt.Color;
import java.awt.Insets;
import java.awt.image.BufferedImage;

public final class EditorMetadata extends AnAction {
    @Override public void actionPerformed(AnActionEvent event) {
        var editor = event.getRequiredData(CommonDataKeys.EDITOR);
        var project = editor.getProject();
        var language = PsiUtilBase.getLanguageInEditor(editor, project);
        if (language != Language.findLanguageByID("TypeScript")
                || event.getRequiredData(CommonDataKeys.PSI_FILE).getLanguage() != language
                || PsiUtilBase.getLanguageInEditor(editor, () -> project.getName()) != null)
            throw new AssertionError("Unexpected language scope");
        var comments = (Commenter)LanguageCommenters.INSTANCE.forLanguage(language);
        if (!"//".equals(comments.getLineCommentPrefix())
                || LanguageCommenters.INSTANCE.forLanguage(Language.forFileName("data.json")) != null
                || !Language.forFileName("file.unknown").getID().equals("TEXT"))
            throw new AssertionError("Unexpected comment prefix");
        var attributes = new TextAttributes(Color.BLACK, Color.WHITE, Color.RED, EffectType.BOXED, 1);
        var copy = attributes.clone();
        copy.setBackgroundColor(Color.BLUE);
        if (attributes.getBackgroundColor() != Color.WHITE || copy.getEffectType() != EffectType.BOXED)
            throw new AssertionError("Shared text attributes");
        var border = new ColoredSideBorder(Color.RED, null, Color.GREEN, Color.BLUE, 2);
        var pixels = new BufferedImage(12, 12, BufferedImage.TYPE_INT_ARGB);
        var graphics = pixels.createGraphics();
        try { border.paintBorder(null, graphics, 1, 1, 10, 10); }
        finally { graphics.dispose(); }
        if (!border.getBorderInsets(null).equals(new Insets(2, 0, 2, 2))
                || pixels.getRGB(5, 1) != Color.RED.getRGB() || pixels.getRGB(10, 5) != Color.BLUE.getRGB()
                || pixels.getRGB(1, 5) != 0 || pixels.getRGB(5, 10) != Color.GREEN.getRGB())
            throw new AssertionError("Incorrect border geometry");
        if (DumbService.isDumb(project)) throw new AssertionError("Unexpected indexing");
        DumbService.getInstance(project).runWhenSmart(() -> Messages.showInfoMessage(language.getID(), "Metadata"));
    }
}
