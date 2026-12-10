import com.intellij.openapi.actionSystem.*;
import com.intellij.openapi.ui.DialogWrapper;
import com.intellij.ui.JBColor;
import com.intellij.uiDesigner.core.GridConstraints;
import com.intellij.uiDesigner.core.GridLayoutManager;
import com.intellij.uiDesigner.core.Spacer;
import java.awt.*;
import javax.swing.*;

public final class DesignerPreview extends AnAction {
    @Override public void actionPerformed(AnActionEvent event) {
        UIManager.put("Panel.background", Color.BLACK);
        UIManager.put("Fixture.color", new Color(20, 40, 60, 75));
        var accent = JBColor.namedColor("Fixture.color", 0x112233, 0x445566);
        if (accent.getAlpha() != 75 || accent.getGreen() != 40 || JBColor.isBright())
            throw new AssertionError("Named color missing");
        if (JBColor.namedColor("Fixture.absent", 1, 2).getBlue() != 2)
            throw new AssertionError("Dark fallback missing");
        UIManager.put("Panel.background", Color.WHITE);
        if (JBColor.namedColor("Fixture.absent", 1, 2).getBlue() != 1)
            throw new AssertionError("Light fallback missing");

        var layout = new GridLayoutManager(2, 2, new Insets(3, 5, 7, 9), 4, 6, false, false);
        var form = new JPanel(layout);
        var title = new JLabel("Options");
        title.setForeground(accent);
        form.add(title, new GridConstraints(0, 0, 1, 2, GridConstraints.ANCHOR_WEST,
            GridConstraints.FILL_HORIZONTAL, 3, 0, null, new Dimension(120, -1), null, 0, false));
        form.add(new Spacer(), new GridConstraints(1, 0, 1, 1, 0, 3, 4, 4, null, null, null));
        var detail = new JLabel("Details");
        form.add(detail, new GridConstraints(1, 1, 1, 1, 0, 0, 0, 0, null, null, null));
        form.setSize(300, 180);
        form.doLayout();
        if (title.getPreferredSize().width != 120 || title.getWidth() <= detail.getWidth()
                || title.getY() + title.getHeight() > detail.getY() || title.getX() < 5)
            throw new AssertionError("Unexpected grid bounds");
        try {
            layout.addLayoutComponent(new JLabel(), new GridConstraints(1, 1, 1, 2, 0, 0, 0, 0, null, null, null));
            throw new AssertionError("Out-of-grid component accepted");
        } catch (IllegalArgumentException expected) {}
        new DialogWrapper(event.getProject()) {
            { setTitle("Designer"); init(); }
            @Override protected JComponent createCenterPanel() { return form; }
        }.show();
    }
}
