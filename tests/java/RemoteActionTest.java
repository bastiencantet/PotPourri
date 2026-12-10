import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.actionSystem.DataContext;
import com.intellij.openapi.actionSystem.Presentation;
import com.intellij.openapi.actionSystem.remoting.ActionRemoteBehavior;
import com.intellij.openapi.actionSystem.remoting.ActionRemoteBehaviorSpecification;
import com.intellij.openapi.util.Key;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.ImageIcon;

public final class RemoteActionTest {
    public static void main(String[] args) {
        checkBehaviorMetadata();
        checkPresentationRestore();
        System.out.println("Remote action compatibility checks passed");
    }

    private static void checkBehaviorMetadata() {
        var action = new ConfiguredAction();
        ActionRemoteBehaviorSpecification specification = action;
        check(specification.getBehavior() == ActionRemoteBehavior.BackendOnly, "Default configuration should be backend");
        action.frontend = true;
        check(specification.getBehavior() == ActionRemoteBehavior.FrontendOnly, "Updated configuration should be frontend");
        check(action.invocations == 0, "Reading behavior metadata should leave the action untouched");

        ActionRemoteBehaviorSpecification fallback = new ActionRemoteBehaviorSpecification.FrontendOtherwiseBackend() {};
        check(fallback.getBehavior() == ActionRemoteBehavior.FrontendOtherwiseBackend,
                "The nested marker should supply its behavior");
        var presentation = new Presentation();
        presentation.putClientProperty(ActionRemoteBehavior.SKIP_FALLBACK_UPDATE, true);
        check(Boolean.TRUE.equals(presentation.getClientProperty(ActionRemoteBehavior.SKIP_FALLBACK_UPDATE)),
                "The fallback flag should be usable as presentation metadata");
    }

    private static void checkPresentationRestore() {
        var action = new ConfiguredAction();
        var template = action.getTemplatePresentation();
        var suppliedText = new AtomicReference<>("_Show resource");
        var reads = new AtomicInteger();
        template.setText(() -> {
            reads.incrementAndGet();
            return suppliedText.get();
        });
        template.setDescription("Template description");

        var event = AnActionEvent.createFromAnAction(action, null, "RemoteActionTest", DataContext.EMPTY_CONTEXT);
        var presentation = event.getPresentation();
        var icon = new ImageIcon();
        Key<Integer> marker = Key.create("fixture.remote.presentation");
        presentation.setText("Context-specific text");
        presentation.setDescription("Event description");
        presentation.setIcon(icon);
        presentation.setEnabled(false);
        presentation.setVisible(false);
        presentation.setPopupGroup(true);
        presentation.putClientProperty(marker, 42);

        int readsBeforeUpdate = reads.get();
        action.update(event);
        check(reads.get() == readsBeforeUpdate, "Restoring should leave the supplier unevaluated");
        check("_Show resource".equals(presentation.getTextWithMnemonic()), "Restore should preserve mnemonic text");
        suppliedText.set("Show _details");
        check("Show _details".equals(presentation.getTextWithMnemonic()), "Restored text should stay dynamic");
        template.setText("Replacement");
        check("Show _details".equals(presentation.getTextWithMnemonic()), "Restore should capture the current supplier");

        check("Event description".equals(presentation.getDescription()) && presentation.getIcon() == icon
                && !presentation.isEnabled() && !presentation.isVisible() && presentation.isPopupGroup()
                && Integer.valueOf(42).equals(presentation.getClientProperty(marker)),
                "Restore should preserve the event's other presentation state");

        presentation.restoreTextWithMnemonic(new Presentation());
        check(presentation.getTextWithMnemonic() == null, "An empty template should clear the text");
    }

    private static final class ConfiguredAction extends AnAction implements ActionRemoteBehaviorSpecification {
        boolean frontend;
        int invocations;

        @Override public ActionRemoteBehavior getBehavior() {
            return frontend ? ActionRemoteBehavior.FrontendOnly : ActionRemoteBehavior.BackendOnly;
        }

        @Override public void update(AnActionEvent event) {
            event.getPresentation().restoreTextWithMnemonic(getTemplatePresentation());
        }

        @Override public void actionPerformed(AnActionEvent event) {
            invocations++;
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
