package potpourri;

import com.intellij.openapi.project.Project;
import com.intellij.openapi.wm.ToolWindow;
import com.intellij.openapi.wm.ToolWindowFactory;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javax.swing.JButton;
import kotlin.coroutines.CoroutineContext;
import kotlin.coroutines.EmptyCoroutineContext;
import kotlinx.coroutines.*;

public final class WindowAsyncErrorsTest implements ToolWindowFactory {
    private static final List<ClassLoader> loaders = new ArrayList<>();
    private static final List<ClassLoader> disposedLoaders = new ArrayList<>();
    private static final List<com.intellij.ide.passwordSafe.PasswordSafe> stores = new ArrayList<>();
    private static final com.intellij.credentialStore.CredentialAttributes CREDENTIAL =
            new com.intellij.credentialStore.CredentialAttributes("fixture-service", "fixture-user", null, true);

    public static final class UiService implements com.intellij.openapi.Disposable {
        @Override public void dispose() {
            assert javax.swing.SwingUtilities.isEventDispatchThread();
            disposedLoaders.add(Thread.currentThread().getContextClassLoader());
        }
    }

    @Override public void createToolWindowContent(Project project, ToolWindow window) {
        loaders.add(Thread.currentThread().getContextClassLoader());
        com.intellij.openapi.application.ApplicationManager.getApplication().getService(UiService.class);
        var store = com.intellij.ide.passwordSafe.PasswordSafe.Companion.getInstance();
        assert store.getPassword(CREDENTIAL) == null;
        store.setPassword(CREDENTIAL, "fixture-value-" + loaders.size());
        assert store.getPassword(CREDENTIAL).equals("fixture-value-" + loaders.size());
        stores.add(store);
        var manager = window.getContentManager();
        manager.addContent(manager.getFactory().createContent(new JButton("Refresh"), "Test", false));
    }

    private static void string(DataOutputStream out, String text) throws IOException {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        out.writeInt(bytes.length);
        out.write(bytes);
    }

    private static void open(WindowPool pool, long id) throws Exception {
        var bytes = new ByteArrayOutputStream();
        var out = new DataOutputStream(bytes);
        string(out, WindowAsyncErrorsTest.class.getName());
        string(out, "Project");
        string(out, "Window");
        out.writeInt(0);
        out.writeInt(0);
        out.writeInt(0);
        out.writeInt(1);
        string(out, ".");
        pool.handle(new DataInputStream(new ByteArrayInputStream(bytes.toByteArray())), id, -1);
    }

    private static String refresh(WindowPool pool, long id) throws Exception {
        var input = new DataInputStream(new ByteArrayInputStream(pool.handle(null, id, 0)));
        assert input.readUnsignedByte() == 0 && Bridge.string(input).equals("Test");
        assert input.readUnsignedByte() == 5 && Bridge.string(input).equals("Refresh");
        int kind = input.readUnsignedByte();
        if (kind == 255) return "";
        assert kind == 16;
        String error = Bridge.string(input);
        assert error.startsWith("\0\0Background task failed: ") || error.startsWith("\0\0Plugin error: ");
        assert input.readUnsignedByte() == 255 && input.available() == 0;
        return error;
    }

    private static void failOnThread(ClassLoader loader, String text) throws Exception {
        Thread thread = new Thread(() -> { throw new IllegalStateException(text); });
        thread.setContextClassLoader(loader);
        thread.start();
        thread.join();
    }

    public static void main(String[] args) throws Exception {
        var original = Thread.getDefaultUncaughtExceptionHandler();
        var reported = new CountDownLatch(1);
        Thread.UncaughtExceptionHandler observer = (thread, error) -> {
            if (error instanceof NoClassDefFoundError) reported.countDown();
        };
        Thread.setDefaultUncaughtExceptionHandler(observer);
        try {
            try (var pool = new WindowPool()) {
                open(pool, 1);
                open(pool, 2);
                var constructor = Class.forName("com.intellij.openapi.application.PluginLoaderContext")
                    .getDeclaredConstructor(ClassLoader.class);
                constructor.setAccessible(true);
                var context = (CoroutineContext)constructor.newInstance(loaders.get(0));
                var scope = CoroutineScopeKt.CoroutineScope(context);
                BuildersKt.launch(scope, EmptyCoroutineContext.INSTANCE, CoroutineStart.DEFAULT,
                    (worker, continuation) -> { throw new NoClassDefFoundError("missing/Library"); });
                assert reported.await(5, TimeUnit.SECONDS) : "Coroutine did not reach the prior handler";
                assert refresh(pool, 2).isEmpty();
                assert refresh(pool, 1).contains("missing/Library");
                assert refresh(pool, 1).isEmpty();
                failOnThread(loaders.get(1), "first" + "x".repeat(4096));
                failOnThread(loaders.get(1), "second");
                String error = refresh(pool, 2);
                assert error.length() < 1100 && error.contains("first") && !error.contains("second");
                Thread logged = new Thread(() -> com.intellij.openapi.diagnostic.Logger
                    .getInstance("fixture").error(new NoClassDefFoundError("missing/LoggedLibrary")));
                logged.setContextClassLoader(loaders.get(0));
                logged.start();
                logged.join();
                assert pool.handle(null, 1, -4)[0] == 1;
                assert pool.handle(null, 2, -4)[0] == 0;
                assert refresh(pool, 1).contains("missing/LoggedLibrary");
                assert pool.handle(null, 1, -4)[0] == 0;
                var thread = Thread.currentThread();
                var current = thread.getContextClassLoader();
                try {
                    thread.setContextClassLoader(loaders.get(0));
                    var application = com.intellij.openapi.application.ApplicationManager.getApplication();
                    var future = application.executeOnPooledThread((java.util.concurrent.Callable<Void>) () -> {
                        throw new NoSuchMethodError("missing/PooledMethod");
                    });
                    try {
                        future.get(5, TimeUnit.SECONDS);
                        throw new AssertionError("Pooled linkage failure did not reach its caller");
                    } catch (java.util.concurrent.ExecutionException failure) {
                        assert failure.getCause() instanceof NoSuchMethodError;
                    }
                } finally {
                    thread.setContextClassLoader(current);
                }
                assert refresh(pool, 2).isEmpty();
                assert refresh(pool, 1).contains("missing/PooledMethod");
                assert refresh(pool, 1).isEmpty();
                pool.handle(null, 1, -2);
                failOnThread(loaders.get(0), "late failure");
                open(pool, 1);
                assert refresh(pool, 1).isEmpty() && refresh(pool, 2).isEmpty();
            }
            assert Thread.getDefaultUncaughtExceptionHandler() == observer;
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(original);
        }
        assert disposedLoaders.size() == 3 && disposedLoaders.containsAll(loaders);
        assert stores.size() == 3 && stores.stream().allMatch(store -> store.getPassword(CREDENTIAL) == null);
        System.out.println("Asynchronous window error, EDT disposal and credential isolation checks passed");
    }
}
