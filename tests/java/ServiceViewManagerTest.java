package potpourri;

import com.intellij.execution.services.ServiceViewContributor;
import com.intellij.execution.services.ServiceViewDescriptor;
import com.intellij.execution.services.ServiceViewManager;
import com.intellij.openapi.project.Project;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.util.List;
import java.util.concurrent.TimeUnit;
import javax.swing.SwingUtilities;
import org.jetbrains.concurrency.AsyncPromise;
import org.jetbrains.concurrency.Promise;
import org.jetbrains.concurrency.Promises;

public final class ServiceViewManagerTest {
    private static final com.intellij.openapi.actionSystem.DataKey<String> DETAIL =
        com.intellij.openapi.actionSystem.DataKey.create("fixture.serviceDetail");
    private static String observedDetail;

    public static final class Provider implements ServiceViewContributor<String> {
        @Override public ServiceViewDescriptor getViewDescriptor(Project project) { return () -> () -> "Example"; }
        @Override public List<String> getServices(Project project) { return List.of("item"); }
        @Override public ServiceViewDescriptor getServiceDescriptor(Project project, String value) {
            return new ServiceViewDescriptor() {
                public com.intellij.navigation.ItemPresentation getPresentation() { return () -> value; }
                public void uiDataSnapshot(com.intellij.openapi.actionSystem.DataSink sink) {
                    sink.set(DETAIL, project.getName() + ":" + value);
                }
                public com.intellij.openapi.actionSystem.ActionGroup getToolbarActions() {
                    return new com.intellij.openapi.actionSystem.DefaultActionGroup(
                        new com.intellij.openapi.actionSystem.AnAction("Read detail") {
                            public void update(com.intellij.openapi.actionSystem.AnActionEvent event) {
                                observedDetail = event.getData(DETAIL);
                                assert event.getProject() == project;
                            }
                            public void actionPerformed(com.intellij.openapi.actionSystem.AnActionEvent event) {}
                        });
                }
            };
        }
    }

    private static WindowHost open(Project project) {
        var host = new WindowHost("Fixture", project, new DataOutputStream(new ByteArrayOutputStream()));
        host.services = new String[]{Provider.class.getName()};
        host.frame(-1, ServicesWindow.class.getName());
        return host;
    }

    public static void main(String[] args) throws Exception {
        Project project = () -> "One";
        Project other = () -> "Other";
        SwingUtilities.invokeAndWait(() -> {
            var host = open(project);
            var second = open(other);
            try {
                var manager = ServiceViewManager.getInstance(project);
                assert manager.getToolWindowId(Provider.class).equals("Fixture");
                assert manager.select("item", Provider.class, true, true).getState() == Promise.State.REJECTED;
                host.frame(1, null);
                assert manager.select("item", Provider.class, true, true).isSucceeded();
                assert host.isActive() && !second.isActive();
                host.frame(-3, null);
                assert "One:item".equals(observedDetail);
                var isolated = ServiceViewManager.getInstance(other);
                assert isolated.select("item", Provider.class, true, true).getState() == Promise.State.REJECTED;
            } finally {
                host.close();
                second.close();
            }
            assert ServiceViewManager.getInstance(project).getToolWindowId(Provider.class) == null;
        });
        var pending = new AsyncPromise<String>();
        var next = pending.thenAsync(value -> Promises.resolvedPromise(value.length()));
        assert next.getState() == Promise.State.PENDING;
        pending.setResult("fixture");
        assert next.blockingGet(20, TimeUnit.MILLISECONDS) == 7;
        assert !pending.setError("already succeeded");
        var rejected = new AsyncPromise<String>();
        var target = new AsyncPromise<String>();
        rejected.processed(target);
        rejected.cancel();
        assert target.getState() == Promise.State.REJECTED;
        System.out.println("Services manager and promise lifecycle checks passed");
    }
}
