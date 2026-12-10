import com.intellij.execution.services.ServiceViewAddActionContributor;
import com.intellij.execution.services.ServiceViewContributor;
import com.intellij.execution.services.ServiceViewDescriptor;
import com.intellij.execution.services.SimpleServiceViewDescriptor;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.actionSystem.ActionManager;
import com.intellij.openapi.actionSystem.DefaultActionGroup;
import com.intellij.openapi.project.DumbAwareAction;
import com.intellij.openapi.project.Project;
import com.intellij.remoteServer.util.ServerRuntimeException;
import java.io.IOException;
import java.util.List;

public class ServiceAddTest {
    public static void main(String[] args) {
        checkServerFailure();
        checkActionContributor();
        System.out.println("Service add compatibility checks passed");
    }

    private static void checkServerFailure() {
        check(ServerRuntimeException.class.getSuperclass() == Exception.class, "Server failures are checked exceptions");
        var messageOnly = new ServerRuntimeException("Sample operation failed");
        check(messageOnly.getMessage().equals("Sample operation failed"), "Message constructor retains the message");
        check(messageOnly.getCause() == null, "Message constructor has no cause");
        check(messageOnly.toString().equals(ServerRuntimeException.class.getName() + ": Sample operation failed"),
                "Exception string includes the public type and message");

        var cause = new IOException("Sample cause");
        var wrapped = new ServerRuntimeException(cause);
        check(wrapped.getCause() == cause, "Cause constructor preserves the underlying exception");
        check(wrapped.getMessage().equals(cause.toString()), "Cause constructor uses standard Exception message semantics");
        check(new ServerRuntimeException((Throwable) null).getMessage() == null, "Null cause");
        check(new ServerRuntimeException((String) null).getCause() == null, "Null message");
    }

    private static void checkActionContributor() {
        var add = new AddFixtureAction();
        var actions = new DefaultActionGroup(add);
        var children = actions.getChildren(ActionManager.getInstance());
        check(children.length == 1 && children[0] == add, "Add action remains a regular group child");
        ServiceViewAddActionContributor owner = (ServiceViewAddActionContributor) children[0];
        check(owner.getContributorClass() == FixtureContributor.class, "Add action advertises the owning contributor");
        check(ServiceViewContributor.class.isAssignableFrom(owner.getContributorClass()), "Owner implements the Services API");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static final class AddFixtureAction extends DumbAwareAction implements ServiceViewAddActionContributor {
        @Override
        public Class<?> getContributorClass() {
            return FixtureContributor.class;
        }

        @Override
        public void actionPerformed(AnActionEvent event) {
            throw new AssertionError("Owner lookup must not invoke the action");
        }
    }

    private static final class FixtureContributor implements ServiceViewContributor<String> {
        @Override
        public ServiceViewDescriptor getViewDescriptor(Project project) {
            return new SimpleServiceViewDescriptor("Fixture", null);
        }

        @Override
        public List<String> getServices(Project project) {
            return List.of();
        }

        @Override
        public ServiceViewDescriptor getServiceDescriptor(Project project, String service) {
            return new SimpleServiceViewDescriptor(service, null);
        }
    }
}
