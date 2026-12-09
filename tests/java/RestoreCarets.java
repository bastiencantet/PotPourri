import com.intellij.openapi.actionSystem.*;
import com.intellij.openapi.editor.*;
import java.util.List;

public final class RestoreCarets extends AnAction {
    private static LogicalPosition at(int line, int column) { return new LogicalPosition(line, column); }
    @Override public void actionPerformed(AnActionEvent event) {
        var editor = event.getRequiredData(CommonDataKeys.EDITOR);
        var model = editor.getCaretModel();
        var original = model.getPrimaryCaret();
        var first = new CaretState(at(1, 0), at(1, 0), at(1, 4));
        var second = new CaretState(at(0, 2), at(0, 0), at(0, 2));
        model.setCaretsAndSelections(List.of(first, second), false);
        if (original.isValid() || model.getCaretCount() != 2 || model.getPrimaryCaret().getOffset() != 2)
            throw new AssertionError("Caret replacement failed");
        var states = model.getCaretsAndSelections();
        states.sort(java.util.Comparator.comparing(CaretState::getCaretPosition));
        model.setCaretsAndSelections(states);
        var active = model.getPrimaryCaret();
        try {
            model.setCaretsAndSelections(List.of(first, new CaretState(at(0, 1), null, null)));
            throw new AssertionError("Position splitting a surrogate pair accepted");
        } catch (IllegalArgumentException expected) {}
        if (model.getPrimaryCaret() != active || model.getCaretAt(new VisualPosition(0, 2)) != active)
            throw new AssertionError("Invalid replacement mutated the caret list");
        if (!"café".equals(model.getCaretAt(new VisualPosition(1, 0)).getSelectedText()))
            throw new AssertionError("Reversed range lost");
        if (!"😀".equals(active.getSelectedText())) throw new AssertionError("Wrong primary range");
    }
}
