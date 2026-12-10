import com.intellij.ide.DataManager;
import com.intellij.openapi.actionSystem.ActionGroup;
import com.intellij.openapi.actionSystem.impl.ActionToolbarImpl;
import com.intellij.openapi.ui.SimpleToolWindowPanel;
import com.intellij.ui.AnchorableComponent;
import com.intellij.ui.components.JBLabel;
import com.intellij.ui.switcher.QuickActionProvider;

import java.awt.Dimension;
import java.awt.image.BufferedImage;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.text.BadLocationException;

public class SwingCompatibility {
    public static void main(String[] args) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            checkLabel();
            checkToolWindow();
        });
        System.out.println("Swing compatibility checks passed");
    }

    private static void checkLabel() {
        var icon = new ImageIcon(new BufferedImage(12, 12, BufferedImage.TYPE_INT_ARGB));
        check(new JBLabel().getText().isEmpty(), "Default label text");
        check(new JBLabel("Status").getText().equals("Status"), "Text constructor");
        check(new JBLabel(icon).getIcon() == icon, "Icon constructor");
        check(new JBLabel("Status", JLabel.RIGHT).getHorizontalAlignment() == JLabel.RIGHT, "Text alignment");
        check(new JBLabel(icon, JLabel.LEFT).getHorizontalAlignment() == JLabel.LEFT, "Icon alignment");

        var label = new JBLabel("A < B & C", icon, JLabel.CENTER);
        check(label.getIcon() == icon && label.getHorizontalAlignment() == JLabel.CENTER, "Compound constructor");
        var border = BorderFactory.createEmptyBorder(1, 2, 3, 4);
        check(label.withBorder(border).andOpaque() == label && label.isOpaque(), "Fluent border and opacity");
        check(label.getBorder() == border && !label.andTransparent().isOpaque(), "Transparent label");

        AnchorableComponent anchored = label;
        var anchor = new JPanel();
        anchor.setPreferredSize(new Dimension(200, 30));
        anchor.setMinimumSize(new Dimension(100, 25));
        anchor.setMaximumSize(new Dimension(300, 40));
        anchored.setAnchor(anchor);
        check(anchored.getAnchor() == anchor, "Anchor identity");
        check(label.getPreferredSize().equals(anchor.getPreferredSize()), "Anchored preferred size");
        check(label.getMinimumSize().equals(anchor.getMinimumSize()), "Anchored minimum size");
        check(label.getMaximumSize().equals(anchor.getMaximumSize()), "Anchored maximum size");
        anchored.setAnchor(label);
        check(label.getPreferredSize().width > 0, "Self anchor uses normal label sizing");
        anchored.setAnchor(null);

        check(label.getEditorPane() == null && !label.isAllowAutoWrapping(), "Copyable mode defaults");
        check(label.setCopyable(true) == label, "Fluent copyable mode");
        var editor = label.getEditorPane();
        check(editor != null && !editor.isEditable(), "Selectable editor is read-only");
        check(editorText(label).equals("A < B & C"), "Plain label text survives HTML conversion");
        editor.selectAll();
        check(editor.getSelectedText().strip().equals("A < B & C"), "Copyable text selection");
        check(label.setCopyable(true).getEditorPane() == editor, "Repeated copyable call preserves the editor");
        label.setText("<html><b>Ready</b></html>");
        label.setToolTipText("Details");
        label.setEnabled(false);
        check(editorText(label).equals("Ready"), "HTML label text update");
        check(!editor.isEnabled() && editor.getToolTipText().equals("Details"), "Editor inherits Swing properties");
        check(label.setAllowAutoWrapping(true) == label && label.isAllowAutoWrapping(), "Wrapping option");
        check(editorText(label).equals("Ready"), "Wrapping preserves text");
        label.setText("A long line of text that can wrap when the label is narrow.");
        editor.setSize(90, 200);
        int wrappedHeight = editor.getPreferredSize().height;
        label.setAllowAutoWrapping(false);
        editor.setSize(90, 200);
        check(editor.getPreferredSize().height < wrappedHeight, "Wrapping changes line layout");
        label.setText(null);
        check(editorText(label).isEmpty(), "Null label text");
        label.setCopyable(false);
        check(label.getEditorPane() == null && label.getComponentCount() == 0, "Copyable children are removed");
    }

    private static void checkToolWindow() {
        var panel = new SimpleToolWindowPanel(true, true);
        var toolbar = new ActionToolbarImpl("SwingCompatibility", ActionGroup.EMPTY_GROUP, false);
        toolbar.setPreferredSize(new Dimension(26, 24));
        var scroll = new JScrollPane(new JLabel("Window content"));
        scroll.setBorder(BorderFactory.createLineBorder(java.awt.Color.RED));
        var content = new JPanel(new java.awt.BorderLayout());
        content.add(scroll);
        panel.setContent(content);
        panel.setToolbar(toolbar);
        panel.setSize(300, 180);
        panel.doLayout();

        check(panel.getComponent() == panel && panel.getContent() == content, "Window component and content");
        check(panel.getToolbar() == toolbar && panel.isToolbarVisible(), "Toolbar identity and visibility");
        check(panel.isVertical() && content.getY() > toolbar.getY(), "Vertical panel stacks toolbar above content");
        check(toolbar.getOrientation() == SwingConstants.HORIZONTAL, "Toolbar follows vertical panel layout");
        check(scroll.getBorder().getBorderInsets(scroll).top == 0, "Borderless mode removes nested scroll border");

        panel.setVertical(false);
        panel.doLayout();
        check(!panel.isVertical() && content.getX() > toolbar.getX(), "Horizontal panel places toolbar at left");
        check(toolbar.getOrientation() == SwingConstants.VERTICAL, "Toolbar orientation updated");
        check(panel.getComponentCount() == 2, "Orientation change keeps one toolbar and one content");

        check(panel.getActions(true).equals(List.of(ActionGroup.EMPTY_GROUP)), "Quick action groups come from the toolbar");
        var dataManager = DataManager.getInstance();
        check(QuickActionProvider.KEY.getData(dataManager.getDataContext(content)) == panel, "Quick action data context");
        check(panel.setProvideQuickActions(false) == panel, "Fluent quick action setting");
        check(QuickActionProvider.KEY.getData(dataManager.getDataContext(content)) == null, "Quick action opt-out");
        toolbar.setVisible(false);
        check(!panel.isToolbarVisible(), "Hidden toolbar");

        var replacement = new JPanel();
        panel.setToolbar(replacement);
        check(toolbar.getParent() == null && panel.getToolbar() == replacement, "Replacement detaches old toolbar");
        content.putClientProperty(SimpleToolWindowPanel.SCROLLED_STATE, true);
        var next = new JLabel("Next");
        panel.setContent(next);
        check(content.getParent() == null && panel.getContent() == next, "Replacement detaches old content");
        check(content.getClientProperty(SimpleToolWindowPanel.SCROLLED_STATE) == null, "Replacement clears scroll state");
        panel.setToolbar(null);
        panel.setContent(null);
        check(panel.getComponentCount() == 0 && !panel.isToolbarVisible(), "Clearing both slots");

        var bordered = new SimpleToolWindowPanel(false);
        var originalBorder = BorderFactory.createLineBorder(java.awt.Color.RED);
        scroll.setBorder(originalBorder);
        bordered.setContent(scroll);
        check(scroll.getBorder() == originalBorder, "Default mode preserves scroll border");
    }

    private static String editorText(JBLabel label) {
        try {
            var document = label.getEditorPane().getDocument();
            return document.getText(0, document.getLength()).strip();
        } catch (BadLocationException error) {
            throw new AssertionError(error);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
