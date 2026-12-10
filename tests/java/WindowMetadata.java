package potpourri;

import com.intellij.openapi.wm.ToolWindow;
import com.intellij.openapi.wm.ToolWindowAnchor;
import com.intellij.openapi.wm.ToolWindowType;
import java.util.concurrent.atomic.AtomicInteger;

public class WindowMetadata {
    public static void main(String[] args) {
        ToolWindow first = new WindowHost("First", () -> "Example", null);
        ToolWindow second = new WindowHost("Second", () -> "Example", null);
        assert first.getStripeTitle().equals("First");
        var changes = new AtomicInteger();
        first.setAnchor(ToolWindowAnchor.fromText("bottom"), () -> {
            assert first.getAnchor() == ToolWindowAnchor.get(javax.swing.SwingConstants.BOTTOM);
            changes.incrementAndGet();
        });
        assert changes.get() == 1;
        assert first.getAnchor().isHorizontal();
        assert second.getAnchor() == ToolWindowAnchor.LEFT;
        first.setType(ToolWindowType.DOCKED, changes::incrementAndGet);
        assert first.getType() == ToolWindowType.DOCKED && changes.get() == 2;
        try {
            first.setType(ToolWindowType.FLOATING, changes::incrementAndGet);
            throw new AssertionError("Detached windows are unavailable");
        } catch (UnsupportedOperationException expected) {
            assert first.getType() == ToolWindowType.DOCKED && changes.get() == 2;
        }
        first.setTitle("Details");
        assert first.getTitle().equals("Details");
        var root = first.getComponent();
        var manager = first.getContentManager();
        var a = manager.getFactory().createContent(new javax.swing.JPanel(), "A", false);
        var b = manager.getFactory().createContent(new javax.swing.JPanel(), "B", false);
        manager.addContent(a);
        manager.addContent(b);
        assert root.getComponent(0) == a.getComponent();
        manager.setSelectedContent(b);
        assert first.getComponent() == root;
        assert root.getComponentCount() == 1;
        assert root.getComponent(0) == b.getComponent();
        var calls = new AtomicInteger();
        first.setStripeTitleProvider(() -> "Count " + calls.incrementAndGet());
        first.setStripeShortTitleProvider(() -> "Short");
        first.setHelpId("example.help");
        assert calls.get() == 0;
        assert first.getStripeTitle().equals("Count 1");
        assert first.getStripeTitleProvider().get().equals("Count 2");
        assert first.getStripeShortTitleProvider().get().equals("Short");
        assert first.getHelpId().equals("example.help");
        first.setStripeTitle("Fixed");
        assert first.getStripeTitle().equals("Fixed");
        assert first.getId().equals("First");
        assert second.getStripeTitle().equals("Second");
        assert second.getStripeShortTitleProvider() == null;
        assert second.getHelpId() == null;
    }
}
