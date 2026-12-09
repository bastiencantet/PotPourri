import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.extensions.ExtensionPointName;
import com.intellij.platform.rpc.RemoteApiProviderService;
import com.intellij.platform.rpc.backend.RemoteApiProvider;
import fleet.rpc.RemoteApi;
import fleet.rpc.RemoteApiDescriptor;

public final class RpcTest {
    private static final class Backend implements RemoteApi<Void> {}
    private static final RemoteApiDescriptor<Backend> KEY = new RemoteApiDescriptor<>() {};
    private static int created;

    public static final class Provider implements RemoteApiProvider {
        public void remoteApis(Sink sink) {
            sink.remoteApi(KEY, () -> {
                created++;
                return new Backend();
            });
        }
    }

    public static void main(String[] args) {
        ClassLoader loader = RpcTest.class.getClassLoader();
        ClassLoader previous = new ClassLoader(loader) {};
        Thread.currentThread().setContextClassLoader(previous);
        ExtensionPointName.declare(loader, "com.intellij.platform.rpc.backend.remoteApiProvider", Provider.class.getName());
        var rpc = RemoteApiProviderService.Companion;
        try {
            rpc.resolve(new RemoteApiDescriptor<Backend>() {}, null);
            throw new AssertionError("Undeclared descriptor was resolved");
        } catch (IllegalStateException expected) {
            if (!expected.getMessage().contains("No local backend")) throw expected;
        }
        if (created != 0) throw new AssertionError("Eager backend creation");
        Object backend = rpc.resolve(KEY, null);
        if (!(backend instanceof Backend) || rpc.resolve(KEY, null) != backend || created != 1)
            throw new AssertionError("Backend must be reused");
        if (Thread.currentThread().getContextClassLoader() != previous) throw new AssertionError("Loader leaked");
        ApplicationManager.release(loader);
        ExtensionPointName.release(loader);
        try {
            rpc.resolve(KEY, null);
            throw new AssertionError("Backend survived session disposal");
        } catch (IllegalStateException expected) {
            if (!expected.getMessage().contains("No local backend")) throw expected;
        }
    }
}
