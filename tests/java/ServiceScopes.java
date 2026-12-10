import com.intellij.openapi.project.DumbService;
import com.intellij.util.text.UniqueNameGenerator;
import com.intellij.execution.services.ServiceEventListener;
import com.intellij.execution.services.ServiceEventListener.*;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.components.SerializablePersistentStateComponent;
import com.intellij.platform.util.coroutines.CoroutineScopeKt;
import com.intellij.util.messages.*;
import kotlin.coroutines.EmptyCoroutineContext;
import kotlinx.coroutines.*;

public class ServiceScopes {
    public interface Ping { void hit(); }
    interface Contract {}
    public interface ProjectPing { void hit(); }
    public static final class ProjectListener implements ProjectPing {
        static int constructed;
        static int invoked;
        final Project project;
        public ProjectListener(Project project) {
            constructed++;
            this.project = project;
        }
        @Override public void hit() {
            invoked++;
            project.putUserData(PROJECT_PINGS, invoked);
        }
    }
    private static final com.intellij.openapi.util.Key<Integer> PROJECT_PINGS =
        com.intellij.openapi.util.Key.create("fixture.projectListener.pings");
    static class Global implements Contract {}
    static class Local implements Contract {
        final Project project;
        Local(Project project) { this.project = project; }
    }
    static class State extends SerializablePersistentStateComponent<String> {
        State() { super("initial"); }
    }
    public static void main(String[] args) {
        var loader = ServiceScopes.class.getClassLoader();
        var one = new com.intellij.openapi.util.Version(1, 2);
        var later = com.intellij.openapi.util.Version.parseVersion("1.2.3-beta");
        assert later.compareTo(one) > 0;
        assert com.intellij.openapi.util.Version.parseVersion("unversioned") == null;
        var empty = com.intellij.util.containers.FList.<String>emptyList();
        var tail = empty.prepend("second");
        var list = tail.prepend("first");
        assert list.getTail() == tail && empty.isEmpty();
        assert list.equals(java.util.List.of("first", "second"));
        assert com.intellij.openapi.application.ActionsKt.runReadActionBlocking(
            () -> ApplicationManager.getApplication().isReadAccessAllowed());
        assert com.intellij.openapi.application.ActionsKt.invokeAndWaitIfNeeded$default(
            null, javax.swing.SwingUtilities::isEventDispatchThread, 1, null);

        ApplicationManager.bindService(loader, "@applicationService:" + Contract.class.getName(), Global.class.getName());
        ApplicationManager.bindService(loader, "@projectService:" + Contract.class.getName(), Local.class.getName());
        Project project = () -> "Example";
        Project other = () -> "Other";
        ApplicationManager.bindService(loader, "@projectListener:" + ProjectPing.class.getName() + ":"
                                       + ProjectListener.class.getName(), ProjectListener.class.getName());
        var projectPublisher = project.getMessageBus().syncPublisher(new Topic<>(ProjectPing.class));
        assert ProjectListener.constructed == 0;
        projectPublisher.hit();
        projectPublisher.hit();
        assert ProjectListener.constructed == 1 && project.getUserData(PROJECT_PINGS) == 2;
        assert other.getUserData(PROJECT_PINGS) == null;
        other.getMessageBus().syncPublisher(new Topic<>(ProjectPing.class)).hit();
        assert ProjectListener.constructed == 2 && other.getUserData(PROJECT_PINGS) == 3;
        assert project.getUserData(PROJECT_PINGS) == 2;
        var service = (Local) project.getServiceAsync(Contract.class, null);
        assert service.project == project;
        assert project.getService(Contract.class) == service;
        assert other.getService(Contract.class) != service;
        assert ApplicationManager.getApplication().getService(Contract.class) instanceof Global;
        var state = new State();
        assert State.Companion.compareAndSet(state, "initial", "updated");
        assert !State.Companion.compareAndSet(state, "initial", "stale");
        assert state.getState().equals("updated") && state.getStateModificationCount() == 1;
        var parent = kotlinx.coroutines.CoroutineScopeKt.CoroutineScope(EmptyCoroutineContext.INSTANCE);
        var child = CoroutineScopeKt.childScope$default(parent, "worker", null, false, 6, null);
        var nested = CoroutineScopeKt.childScope(child, EmptyCoroutineContext.INSTANCE, false);
        assert child.getCoroutineContext().get(CoroutineName.Key).getName().equals("worker");
        try {
            CoroutineScopeKt.childScope(parent, child.getCoroutineContext(), true);
            throw new AssertionError("Accepted a replacement job");
        } catch (IllegalArgumentException expected) {}
        assert !DumbService.Companion.isDumb(project);
        assert DumbService.Companion.getInstance(project) == DumbService.getInstance(project);
        assert UniqueNameGenerator.generateUniqueName("server", name -> name.endsWith("3")).equals("server3");
        assert UniqueNameGenerator.generateUniqueName("app", "[", "]", java.util.List.of("[app]")).equals("[app2]");
        assert UniqueNameGenerator.generateUniqueName("app9", " ", " ", java.util.List.of("app9")).equals("app10");
        var bus = MessageBus.create();
        var events = new java.util.ArrayList<ServiceEvent>();
        var connection = bus.connect();
        connection.subscribe(ServiceEventListener.TOPIC, events::add);
        var publisher = bus.syncPublisher(ServiceEventListener.TOPIC);
        publisher.handle(ServiceEvent.createResetEvent(Local.class));
        publisher.handle(ServiceEvent.createServiceAddedEvent(project, Local.class, other));
        publisher.handle(ServiceEvent.createEvent(EventType.SERVICE_STRUCTURE_CHANGED, project, Local.class));
        connection.disconnect();
        publisher.handle(ServiceEvent.createEvent(EventType.SERVICE_REMOVED, project, Local.class));
        assert events.size() == 3;
        assert events.get(0).type == EventType.RESET;
        assert events.get(1).type == EventType.SERVICE_ADDED && events.get(1).parent == other;
        assert events.get(2).target == project && events.get(2).contributorClass == Local.class;
        assert events.get(2).type == EventType.SERVICE_STRUCTURE_CHANGED;
        var topic = Topic.create("Test", Ping.class);
        int[] calls = {0};
        var subscription = bus.connect(nested);
        subscription.subscribe(topic, () -> calls[0]++);
        bus.syncPublisher(topic).hit();
        assert calls[0] == 1;
        kotlinx.coroutines.CoroutineScopeKt.cancel(parent, (java.util.concurrent.CancellationException) null);
        assert !kotlinx.coroutines.CoroutineScopeKt.isActive(nested);
        subscription.subscribe(topic, () -> calls[0]++);
        bus.syncPublisher(topic).hit();
        assert calls[0] == 1;
        var ownedBus = project.getMessageBus();
        ApplicationManager.release(loader);
        assert ownedBus.isDisposed();
        projectPublisher.hit();
        assert ProjectListener.invoked == 3;
        System.out.println("Service lifecycle checks passed");
    }
}
