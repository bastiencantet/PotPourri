import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.actionSystem.DataContext;
import com.intellij.openapi.actionSystem.DataKey;
import com.intellij.openapi.actionSystem.Presentation;
import com.intellij.openapi.actionSystem.ToggleAction;
import com.intellij.openapi.actionSystem.Toggleable;
import javax.swing.ImageIcon;

public final class ToggleActionTest {
    private static final DataKey<State> STATE = DataKey.create("fixture.toggle.state");

    private static final class State {
        boolean selected;
        int writes;
    }

    public static void main(String[] args) {
        var metadata = new String[]{"Initial"};
        var icon = new ImageIcon();
        var action = new ToggleAction(() -> metadata[0], () -> metadata[0] + " description", icon) {
            @Override
            public boolean isSelected(AnActionEvent event) {
                return event.getRequiredData(STATE).selected;
            }

            @Override
            public void setSelected(AnActionEvent event, boolean selected) {
                var state = event.getRequiredData(STATE);
                state.selected = selected;
                state.writes++;
            }
        };

        var state = new State();
        var otherState = new State();
        otherState.selected = true;
        var template = action.getTemplatePresentation();
        check(!Toggleable.isSelected(template), "An unset presentation should be unselected");
        Toggleable.setSelected(template, true);

        var event = AnActionEvent.createFromAnAction(action, null, "Test", context(state));
        var otherEvent = AnActionEvent.createFromAnAction(action, null, "Other", context(otherState));
        var presentation = event.getPresentation();
        check(Toggleable.isSelected(presentation), "The event should inherit template properties");
        metadata[0] = "Updated";
        check("Updated".equals(presentation.getText()) && "Updated description".equals(presentation.getDescription())
                && presentation.getIcon() == icon, "The event should inherit dynamic metadata and icon");

        presentation.setEnabledAndVisible(false);
        action.update(event);
        check(Boolean.FALSE.equals(presentation.getClientProperty(Toggleable.SELECTED_PROPERTY)) && state.writes == 0,
                "Update should publish the current state without changing the model");
        check(!presentation.isEnabled() && !presentation.isVisible(), "Update should preserve visibility and enablement");
        check(Toggleable.isSelected(template) && Toggleable.isSelected(otherEvent.getPresentation()),
                "Updating an event should leave other presentations unchanged");

        presentation.setEnabledAndVisible(true);
        Toggleable.setSelected(presentation, true);
        action.actionPerformed(event);
        check(state.selected && state.writes == 1 && Toggleable.isSelected(presentation),
                "Perform should flip the model even when the presentation is stale");
        action.actionPerformed(event);
        check(!state.selected && state.writes == 2 && !Toggleable.isSelected(presentation),
                "Perform should publish deselection immediately");
        check(otherState.selected && otherState.writes == 0, "Perform should use the current event context");

        presentation.copyFrom(new Presentation());
        check(presentation.getClientProperty(Toggleable.SELECTED_PROPERTY) == null,
                "Copying should clear client properties absent from the source");
    }

    private static DataContext context(State state) {
        return name -> STATE.getName().equals(name) ? state : null;
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
