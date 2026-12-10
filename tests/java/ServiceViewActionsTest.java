import com.intellij.execution.services.ServiceViewActionUtils;
import com.intellij.execution.services.ServiceViewContributor;
import com.intellij.execution.services.ServiceViewDescriptor;
import com.intellij.execution.services.ServiceViewOptions;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.actionSystem.DataContext;
import com.intellij.openapi.actionSystem.DataKey;
import com.intellij.openapi.actionSystem.PlatformCoreDataKeys;
import com.intellij.openapi.project.Project;
import java.util.List;
import java.util.Set;

public final class ServiceViewActionsTest {
    private record Service(String name) {}

    public static void main(String[] args) {
        checkKey(ServiceViewActionUtils.CONTRIBUTORS_KEY, "serviceViewContributors");
        checkKey(ServiceViewActionUtils.OPTIONS_KEY, "ServiceViewTreeOptions");
        checkKey(ServiceViewActionUtils.IS_FROM_TREE_KEY, "IsFromTreeSource");

        var first = new Service("first");
        var second = new Service("second");
        var contributor = new ServiceViewContributor<Service>() {
            public ServiceViewDescriptor getViewDescriptor(Project project) { return null; }
            public List<Service> getServices(Project project) { return List.of(first, second); }
            public ServiceViewDescriptor getServiceDescriptor(Project project, Service service) { return null; }
        };
        ServiceViewOptions options = () -> true;
        var single = new AnActionEvent(name -> switch (name) {
            case "selectedItems" -> new Object[]{first};
            case "selectedItem" -> second;
            case "serviceViewContributors" -> Set.of(contributor);
            case "ServiceViewTreeOptions" -> options;
            case "IsFromTreeSource" -> true;
            default -> null;
        });
        check(single.getData(ServiceViewActionUtils.CONTRIBUTORS_KEY).equals(Set.of(contributor)),
                "The contributor key should expose the root contributors");
        check(single.getData(ServiceViewActionUtils.OPTIONS_KEY).isGroupByContributor(), "The options key should expose grouping");
        check(Boolean.TRUE.equals(single.getData(ServiceViewActionUtils.IS_FROM_TREE_KEY)), "The tree key should expose the source");
        check(ServiceViewActionUtils.getTarget(single, Service.class) == first, "The single target should come from selectedItems");
        check(ServiceViewActionUtils.getTarget(single, Object.class) == first, "A supertype should also match");
        check(ServiceViewActionUtils.getTarget(single, String.class) == null, "An incompatible target should return null");
        check(ServiceViewActionUtils.getTargets(single, Service.class).equals(List.of(first)), "Single-item list should match");

        var multiple = selection(second, first, second);
        check(ServiceViewActionUtils.getTarget(multiple, Service.class) == null, "A single target requires exactly one item");
        check(ServiceViewActionUtils.getTargets(multiple, Service.class).equals(List.of(second, first, second)),
                "Multiple targets should retain order and repeated values");
        check(ServiceViewActionUtils.getTargets(selection(first, "foreign"), Service.class).isEmpty(),
                "An incompatible item should invalidate the whole selection");
        check(ServiceViewActionUtils.getTargets(selection(first, null), Service.class).isEmpty(),
                "A null item should invalidate the whole selection");
        check(ServiceViewActionUtils.getTarget(selection((Object)null), Service.class) == null, "A null item should never be a target");
        check(ServiceViewActionUtils.getTarget(selection(), Service.class) == null, "An empty selection should have no target");
        check(ServiceViewActionUtils.getTargets(selection(), Service.class).isEmpty(), "An empty selection should return an empty list");

        var missing = new AnActionEvent(DataContext.EMPTY_CONTEXT);
        check(ServiceViewActionUtils.getTarget(missing, Service.class) == null, "An absent selection should have no target");
        check(ServiceViewActionUtils.getTargets(missing, Service.class).isEmpty(), "An absent selection should return an empty list");
    }

    private static AnActionEvent selection(Object... items) {
        return new AnActionEvent(name -> PlatformCoreDataKeys.SELECTED_ITEMS.is(name) ? items : null);
    }

    private static void checkKey(DataKey<?> key, String name) {
        check(key == DataKey.create(name) && key.is(name), "Incorrect service data key: " + name);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
