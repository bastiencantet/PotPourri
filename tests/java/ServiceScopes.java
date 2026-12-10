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
        ApplicationManager.bindService(loader, "@applicationService:" + Contract.class.getName(), Global.class.getName());
        ApplicationManager.bindService(loader, "@projectService:" + Contract.class.getName(), Local.class.getName());
        Project project = () -> "Example";
        Project other = () -> "Other";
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
        var bus = MessageBus.create();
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
        ApplicationManager.release(loader);
        System.out.println("Service lifecycle checks passed");
    }
}
