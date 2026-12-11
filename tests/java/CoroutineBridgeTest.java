package com.intellij.openapi.application;

import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.Key;
import java.util.concurrent.*;
import javax.swing.SwingUtilities;
import kotlinx.coroutines.*;

public final class CoroutineBridgeTest {
    public static final class ScopeProbe {
        final CoroutineScope scope;
        public ScopeProbe(CoroutineScope scope) { this.scope = scope; }
    }

    private static CoroutineScope verifyServiceScope(Project project) throws Exception {
        var probe = ApplicationManager.createExtension(ScopeProbe.class, project);
        var failure = new CompletableFuture<Throwable>();
        var context = CoroutineExceptionHandlerKt.CoroutineExceptionHandler((ignored, error) -> {
            failure.complete(error);
            return kotlin.Unit.INSTANCE;
        });
        BuildersKt.launch(probe.scope, context, CoroutineStart.DEFAULT, (scope, continuation) -> {
            throw new IllegalStateException("Test service failed");
        });
        assert failure.get(5, TimeUnit.SECONDS).getMessage().equals("Test service failed");
        assert CoroutineScopeKt.isActive(probe.scope);
        var resumed = new CompletableFuture<ClassLoader>();
        BuildersKt.launch(probe.scope, kotlin.coroutines.EmptyCoroutineContext.INSTANCE, CoroutineStart.DEFAULT,
                (scope, continuation) -> {
                    resumed.complete(Thread.currentThread().getContextClassLoader());
                    return kotlin.Unit.INSTANCE;
                });
        assert resumed.get(5, TimeUnit.SECONDS) == ScopeProbe.class.getClassLoader();
        return probe.scope;
    }

    public static void main(String[] args) throws Exception {
        var loader = new ClassLoader(CoroutineBridgeTest.class.getClassLoader()) {};
        var original = Thread.currentThread().getContextClassLoader();
        Project first = () -> "Example";
        Project other = () -> "Example";
        SwingUtilities.invokeAndWait(() -> {
            try {
                Object result = com.intellij.platform.ide.progress.TasksKt.runWithModalProgressBlocking(
                    first, "Progress", (scope, continuation) -> {
                        assert !SwingUtilities.isEventDispatchThread();
                        var answer = new CompletableFuture<String>();
                        SwingUtilities.invokeLater(() -> answer.complete("resumed"));
                        return com.intellij.util.io.CoroutinesKt.await(answer, continuation);
                    });
                assert result.equals("resumed");
                try {
                    com.intellij.platform.ide.progress.TasksKt.runWithModalProgressBlocking(
                        first, "Progress", (scope, continuation) -> { throw new IllegalArgumentException("fixture"); });
                    throw new AssertionError("Lost modal failure");
                } catch (IllegalArgumentException expected) {
                    assert "fixture".equals(expected.getMessage());
                }
            } catch (Throwable failure) { throw new AssertionError(failure); }
        });
        var key = Key.<String>create("fixture");
        var edt = CoroutinesKt.getEDT(Dispatchers.INSTANCE);
        assert ((CoroutineDispatcher)edt).isDispatchNeeded(edt);
        var context = edt.plus(new PluginLoaderContext(loader));
        String value = BuildersKt.runBlocking(context, (scope, continuation) -> {
            assert SwingUtilities.isEventDispatchThread();
            assert Thread.currentThread().getContextClassLoader() == loader;
            assert ((CoroutineDispatcher)edt).isDispatchNeeded(edt);
            var immediate = CoroutinesKt.getEdtImmediate(Dispatchers.INSTANCE);
            assert !((CoroutineDispatcher)immediate).isDispatchNeeded(immediate);
            first.putUserData(key, "first");
            assert other.getUserData(key) == null;
            var future = new CompletableFuture<String>();
            SwingUtilities.invokeLater(() -> future.complete("resumed"));
            return com.intellij.util.io.CoroutinesKt.await(future, continuation);
        });
        assert value.equals("resumed");
        String second = BuildersKt.runBlocking(context, (scope, continuation) -> {
            assert first.putUserDataIfAbsent(key, "other").equals("first");
            assert first.replace(key, "first", "next");
            assert first.getUserData(key).equals("next");
            first.putUserData(key, null);
            assert first.getUserData(key) == null;
            FutureTask<String> future = new FutureTask<>(() -> "done");
            SwingUtilities.invokeLater(future);
            return com.intellij.util.io.CoroutinesKt.await(future, continuation);
        });
        assert second.equals("done");
        String write = BuildersKt.runBlocking(new PluginLoaderContext(loader), (scope, continuation) ->
            CoroutinesKt.edtWriteAction(() -> {
                assert SwingUtilities.isEventDispatchThread();
                assert Thread.currentThread().getContextClassLoader() == loader;
                assert ApplicationManager.getApplication().isWriteAccessAllowed();
                return "updated";
            }, continuation));
        assert write.equals("updated");

        assert Thread.currentThread().getContextClassLoader() == original;
        SwingUtilities.invokeAndWait(() -> {
            assert Thread.currentThread().getContextClassLoader() != loader;
        });
        CoroutineScope serviceScope = BuildersKt.runBlocking(new PluginLoaderContext(loader), (scope, continuation) -> {
            try {
                return verifyServiceScope(first);
            } catch (Exception failure) {
                throw new AssertionError(failure);
            }
        });
        var extensionChanges = new java.util.concurrent.atomic.AtomicInteger();
        var vfsChanges = new java.util.concurrent.atomic.AtomicInteger();
        var file = new com.intellij.testFramework.LightVirtualFile("fixture", "old");
        BuildersKt.runBlocking(context, (scope, continuation) -> {
            var point = com.intellij.openapi.extensions.ExtensionPointName.create("fixture.scoped");
            point.addChangeListener(scope, extensionChanges::incrementAndGet);
            point.register(new Object());
            com.intellij.openapi.vfs.VirtualFileManager.getInstance().addAsyncFileListener(scope, events -> {
                assert events.size() == 1 && events.get(0).getFile() == file;
                assert file.getContent().toString().equals("old");
                return new com.intellij.openapi.vfs.AsyncFileListener.ChangeApplier() {
                    @Override public void afterVfsChange() {
                        assert file.getContent().toString().equals("new");
                        vfsChanges.incrementAndGet();
                    }
                };
            });
            file.setContent(null, "new", true);
            return kotlin.Unit.INSTANCE;
        });
        BuildersKt.runBlocking(context, (scope, continuation) -> {
            com.intellij.openapi.extensions.ExtensionPointName.create("fixture.scoped").register(new Object());
            file.setContent(null, "after", true);
            return kotlin.Unit.INSTANCE;
        });
        assert extensionChanges.get() == 1 && vfsChanges.get() == 1;

        Application app = BuildersKt.runBlocking(context, (scope, continuation) -> ApplicationManager.getApplication());
        assert !app.isDisposed();
        ApplicationManager.release(loader);
        assert app.isDisposed();
        assert !CoroutineScopeKt.isActive(serviceScope);
        System.out.println("Coroutine dispatch and project data checks passed");
    }
}
