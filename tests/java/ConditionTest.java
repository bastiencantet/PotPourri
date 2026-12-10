import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.actionSystem.ex.TooltipDescriptionProvider;
import com.intellij.openapi.project.DumbAwareAction;
import com.intellij.openapi.util.Condition;
import java.util.List;
import java.util.function.Predicate;

public class ConditionTest {
    public static void main(String[] args) {
        checkPredicates();
        checkConstants();
        checkTooltipMarker();
        System.out.println("Condition and tooltip compatibility checks passed");
    }

    private static void checkPredicates() {
        Condition<String> hasText = text -> text != null && !text.isBlank();
        check(hasText.value("text") && !hasText.value(null), "Typed conditions implement value");
        Predicate<String> predicate = hasText;
        check(predicate.test("text") && !predicate.test(" ") && !predicate.test(null), "Predicate.test delegates to value");
        var filtered = List.of("", "small", "longer", " ").stream()
                .filter(predicate.and(text -> text.length() > 5))
                .toList();
        check(filtered.equals(List.of("longer")), "Conditions compose with standard predicates");
    }

    private static void checkConstants() {
        var object = new Object();
        check(Condition.NOT_NULL.value(object) && !Condition.NOT_NULL.test(null), "NOT_NULL handles null and non-null inputs");
        check(Condition.TRUE.value(object) && Condition.TRUE.test(null), "TRUE accepts null and non-null inputs");
        check(!Condition.FALSE.value(object) && !Condition.FALSE.test(null), "FALSE rejects null and non-null inputs");
        check(Condition.NOT_NULL.toString().equals("Condition.NOT_NULL"), "NOT_NULL has its platform name");
        check(Condition.TRUE.toString().equals("Condition.TRUE"), "TRUE has its platform name");
        check(Condition.FALSE.toString().equals("Condition.FALSE"), "FALSE has its platform name");
    }

    private static void checkTooltipMarker() {
        DumbAwareAction action = new TooltipAction();
        check(action instanceof TooltipDescriptionProvider, "A marker-bearing action can be recognized by its interface");
        check(TooltipDescriptionProvider.class.getDeclaredMethods().length == 0, "Tooltip interface adds no methods");
        check(action.getTemplatePresentation().getDescription().equals("Local action description"),
                "Action description is still carried by the presentation");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static final class TooltipAction extends DumbAwareAction implements TooltipDescriptionProvider {
        private TooltipAction() {
            super("Local action", "Local action description", null);
        }

        @Override
        public void actionPerformed(AnActionEvent event) {
            throw new AssertionError("Marker lookup must not invoke the action");
        }
    }
}
