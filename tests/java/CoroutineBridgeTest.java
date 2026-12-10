package com.intellij.openapi.application;

import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.Key;
import java.util.concurrent.*;
import javax.swing.SwingUtilities;
import kotlinx.coroutines.*;

public final class CoroutineBridgeTest {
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
            assert !((CoroutineDispatcher)edt).isDispatchNeeded(edt);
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
        Application app = BuildersKt.runBlocking(context, (scope, continuation) -> ApplicationManager.getApplication());
        assert !app.isDisposed();
        ApplicationManager.release(loader);
        assert app.isDisposed();
        System.out.println("Coroutine dispatch and project data checks passed");
    }
}
