import com.intellij.openapi.actionSystem.ActionManager;
import com.intellij.openapi.actionSystem.ActionPromoter;
import com.intellij.openapi.actionSystem.ActionUpdateThread;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.actionSystem.CommonDataKeys;
import com.intellij.openapi.actionSystem.CommonShortcuts;
import com.intellij.openapi.actionSystem.KeyboardShortcut;
import com.intellij.openapi.actionSystem.DataContext;
import com.intellij.openapi.actionSystem.DataKey;
import com.intellij.openapi.actionSystem.PlatformCoreDataKeys;
import com.intellij.openapi.actionSystem.PlatformDataKeys;
import com.intellij.openapi.actionSystem.Toggleable;
import com.intellij.openapi.actionSystem.ex.ActionUtil;
import com.intellij.openapi.extensions.ExtensionPointName;
import com.intellij.openapi.project.DumbAware;
import com.intellij.openapi.project.DumbAwareToggleAction;
import com.intellij.openapi.project.Project;
import java.awt.Component;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JPanel;

public final class ActionCompatibilityTest {
    private static final DataKey<State> STATE = DataKey.create("fixture.actions.state");
    private static final DataKey<Component> CONTEXT_COMPONENT = PlatformCoreDataKeys.CONTEXT_COMPONENT;
    private static final Project PROJECT = () -> "Action compatibility test";

    private static final class State {
        String label = "Initial";
        boolean selected;
        int writes;
    }

    public static void main(String[] args) throws Exception {
        check(CONTEXT_COMPONENT == PlatformDataKeys.CONTEXT_COMPONENT
                && CONTEXT_COMPONENT == DataKey.<Component>create("contextComponent"), "The platform key should be shared");
        var state = new State();
        var component = new JPanel();
        var context = context(state, component);
        var icon = new ImageIcon();
        var toggle = new ContextToggle(() -> state.label, () -> state.label + " description", icon);
        var secondary = new ContextToggle("Secondary", "Other toggle", icon);
        var candidates = List.of(secondary, toggle);

        checkPromoters(candidates, context, toggle, secondary);
        checkToggle(toggle, secondary, state, context, component, icon);
        javax.swing.SwingUtilities.invokeAndWait(() -> {
            checkWrappedAction();
            checkComponentShortcuts();
        });
        System.out.println("Action compatibility checks passed");
    }

    private static void checkComponentShortcuts() {
        var panel = new JPanel();
        var input = panel.getInputMap(javax.swing.JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT);
        var shortcut = CommonShortcuts.getNew();
        var key = ((KeyboardShortcut) shortcut.getShortcuts()[0]).getFirstKeyStroke();
        var calls = new java.util.ArrayList<String>();
        var first = new AnAction("First") {
            @Override public void actionPerformed(AnActionEvent event) { calls.add("First"); }
        };
        var second = new AnAction("Second") {
            @Override public void actionPerformed(AnActionEvent event) { calls.add("Second"); }
        };
        Object original = new Object();
        input.put(key, original);
        first.registerCustomShortcutSet(shortcut, panel);
        check(input.get(key) == first && first.getShortcutSet() == shortcut, "Registration installs the shortcut");
        second.registerCustomShortcutSet(shortcut, panel);
        first.unregisterCustomShortcutSet(panel);
        check(input.get(key) == second, "Removing a hidden shortcut preserves the active binding");
        panel.getActionMap().get(input.get(key)).actionPerformed(
                new java.awt.event.ActionEvent(panel, java.awt.event.ActionEvent.ACTION_PERFORMED, "key"));
        check(calls.equals(List.of("Second")), "The active shortcut dispatches its action");
        second.unregisterCustomShortcutSet(panel);
        check(input.get(key) == original && panel.getActionMap().get(second) == null,
                "Unregistering restores the previous Swing binding");
    }

    private static void checkWrappedAction() {
        var manager = ActionManager.getInstance();
        String id = "Fixture.WrappedAction";
        var wrapper = ActionUtil.wrap(id);
        var calls = new java.util.concurrent.atomic.AtomicInteger();
        var action = new AnAction("Wrapped fixture action") {
            @Override public ActionUpdateThread getActionUpdateThread() { return ActionUpdateThread.BGT; }
            @Override public void update(AnActionEvent event) {
                event.getPresentation().setEnabled(event.getProject() == PROJECT);
            }
            @Override public void actionPerformed(AnActionEvent event) { calls.incrementAndGet(); }
        };
        var accepted = new AnActionEvent(name -> CommonDataKeys.PROJECT.is(name) ? PROJECT : null);
        wrapper.update(accepted);
        check(!accepted.getPresentation().isVisible(), "An absent action is hidden");
        manager.registerAction(id, action);
        try {
            wrapper.update(accepted);
            check(accepted.getPresentation().isEnabledAndVisible() &&
                    "Wrapped fixture action".equals(accepted.getPresentation().getText()), "The delegate updates the presentation");
            check(wrapper.getActionUpdateThread() == ActionUpdateThread.BGT, "The delegate determines the update thread");
            wrapper.actionPerformed(accepted);
            var rejected = new AnActionEvent(DataContext.EMPTY_CONTEXT);
            wrapper.update(rejected);
            check(!rejected.getPresentation().isEnabled(), "A disabled delegate remains disabled");
            wrapper.actionPerformed(rejected);
            check(calls.get() == 1, "Only the enabled delegate receives the action");
        } finally {
            manager.unregisterAction(id);
        }
        wrapper.actionPerformed(accepted);
        check(calls.get() == 1, "Removing the delegate prevents later calls");
    }

    private static void checkPromoters(List<ContextToggle> candidates, DataContext context, AnAction primary,
                                       AnAction secondary) {
        var defaults = new ActionPromoter() {};
        check(defaults.promote(candidates, context) == null, "Default promotion should have no preference");
        check(defaults.suppress(candidates, context) == null, "Default suppression should keep all candidates");

        var point = ActionPromoter.EP_NAME;
        var thread = Thread.currentThread();
        var originalLoader = thread.getContextClassLoader();
        var firstLoader = new ClassLoader(originalLoader) {};
        var otherLoader = new ClassLoader(originalLoader) {};
        try {
            ExtensionPointName.declare(firstLoader, "com.intellij.actionPromoter", ContextPromoter.class.getName());
            thread.setContextClassLoader(firstLoader);
            List<ActionPromoter> extensions = point.getExtensionList();
            check(extensions.size() == 1, "The registered action promoter should be visible");
            var promoter = extensions.get(0);
            check(promoter.promote(candidates, context).equals(List.of(primary)), "The promoter should see project and component data");
            check(promoter.suppress(candidates, context).equals(List.of(secondary)), "The promoter should see fixture data");
            check(promoter.promote(candidates, DataContext.EMPTY_CONTEXT) == null, "Promotion should depend on context");
            check(promoter.suppress(candidates, DataContext.EMPTY_CONTEXT) == null, "Suppression should depend on context");
            check(candidates.equals(List.of(secondary, primary)), "The input candidate list should be preserved");

            thread.setContextClassLoader(otherLoader);
            check(point.getExtensionList().isEmpty(), "Promoters should be isolated by window class loader");
        } finally {
            thread.setContextClassLoader(originalLoader);
            ExtensionPointName.release(firstLoader);
            ExtensionPointName.release(otherLoader);
        }
    }

    private static void checkToggle(ContextToggle toggle, ContextToggle secondary, State state, DataContext context,
                                    Component component, Icon icon) {
        check(toggle instanceof DumbAware, "The toggle should carry the dumb-aware marker");
        check("Secondary".equals(secondary.getTemplatePresentation().getText())
                && "Other toggle".equals(secondary.getTemplatePresentation().getDescription())
                && secondary.getTemplatePresentation().getIcon() == icon, "Literal presentation should be inherited");
        var event = AnActionEvent.createFromAnAction(toggle, null, "ActionCompatibilityTest", context);
        var otherState = new State();
        otherState.selected = true;
        var otherEvent = AnActionEvent.createFromAnAction(toggle, null, "OtherFixture", context(otherState, new JPanel()));
        var presentation = event.getPresentation();

        state.label = "Updated";
        check(event.getProject() == PROJECT && event.getRequiredData(CONTEXT_COMPONENT) == component
                && "Updated".equals(presentation.getText())
                && "Updated description".equals(presentation.getDescription())
                && presentation.getIcon() == icon, "The event should retain context and dynamic presentation");

        toggle.update(event);
        check(!Toggleable.isSelected(presentation) && state.writes == 0, "Update should read the state");
        toggle.actionPerformed(event);
        check(state.selected && Toggleable.isSelected(presentation), "Execution should select the toggle");
        toggle.actionPerformed(event);
        check(!state.selected && !Toggleable.isSelected(presentation) && state.writes == 2,
                "The next execution should deselect the toggle");

        toggle.update(otherEvent);
        check(Toggleable.isSelected(otherEvent.getPresentation()) && otherState.writes == 0,
                "Each event should use its own context state");
    }

    private static DataContext context(State state, Component component) {
        Map<String, Object> values = Map.of(CommonDataKeys.PROJECT.getName(), PROJECT, STATE.getName(), state,
                CONTEXT_COMPONENT.getName(), component);
        return values::get;
    }

    public static final class ContextPromoter implements ActionPromoter {
        @Override public List<AnAction> promote(List<? extends AnAction> actions, DataContext context) {
            return CommonDataKeys.PROJECT.getData(context) == PROJECT && context.getData(CONTEXT_COMPONENT) instanceof JPanel
                    ? List.of(actions.get(1)) : null;
        }

        @Override public List<AnAction> suppress(List<? extends AnAction> actions, DataContext context) {
            return STATE.getData(context) != null ? List.of(actions.get(0)) : null;
        }
    }

    private static final class ContextToggle extends DumbAwareToggleAction {
        ContextToggle(String text, String description, Icon icon) {
            super(text, description, icon);
        }

        ContextToggle(Supplier<String> text, Supplier<String> description, Icon icon) {
            super(text, description, icon);
        }

        @Override public boolean isSelected(AnActionEvent event) {
            return event.getRequiredData(STATE).selected;
        }

        @Override public void setSelected(AnActionEvent event, boolean selected) {
            var state = event.getRequiredData(STATE);
            state.selected = selected;
            state.writes++;
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
