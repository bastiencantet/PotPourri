import com.intellij.execution.configurations.GeneralCommandLine;
import com.intellij.execution.process.*;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.util.Key;
import com.intellij.platform.ide.progress.TasksKt;
import com.intellij.platform.util.progress.*;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import kotlin.coroutines.EmptyCoroutineContext;
import kotlin.jvm.functions.Function2;
import kotlinx.coroutines.*;

public class WindowCommands {
    static GeneralCommandLine fixture(String mode) {
        return new GeneralCommandLine(java.nio.file.Path.of(System.getProperty("java.home"), "bin", "java").toString(),
            "-cp", System.getProperty("java.class.path"), "WindowCommands", mode);
    }

    public static void main(String[] args) throws Exception {
        if (args.length > 0) {
            if (args[0].equals("wait")) Thread.sleep(30000);
            if (args[0].equals("ansi")) {
                System.out.print("one \u001b[");
                System.out.flush();
                Thread.sleep(100);
                System.err.print("two");
                System.out.print("32m😀\u001b[0m");
            } else {
                System.out.print("one 😀");
                System.err.print("two");
            }
            System.exit(7);
        }
        var result = BuildersKt.runBlocking(EmptyCoroutineContext.INSTANCE, (scope, continuation) -> {
            assert ContextKt.getProgressReporter(scope) == null;
            Function2<CoroutineScope, kotlin.coroutines.Continuation<Object>, Object> step = (nested, ignored) -> {
                assert ContextKt.getProgressReporter(nested).getTitle().equals("inner");
                return "finished";
            };
            Function2<CoroutineScope, kotlin.coroutines.Continuation<Object>, Object> task = (child, next) -> {
                assert ContextKt.getProgressReporter(child).getTitle().equals("outer");
                return StepsKt.indeterminateStep("inner", step, next);
            };
            return TasksKt.withBackgroundProgress(null, "outer", task, continuation);
        });
        assert result.equals("finished");
        var visited = new ArrayList<Integer>();
        BuildersKt.runBlocking(EmptyCoroutineContext.INSTANCE, (scope, continuation) -> {
            try (var handle = (SequentialProgressReporterHandle) ContextKt.internalCurrentStepAsSequential(100, continuation)) {
                var reporter = handle.getReporter();
                for (int end : new int[]{33, 66, 100}) {
                    Function2<CoroutineScope, kotlin.coroutines.Continuation<Object>, Object> step = (nested, ignored) -> {
                        assert ContextKt.getProgressReporter(nested).getTitle().equals("Step " + end);
                        visited.add(end);
                        return kotlin.Unit.INSTANCE;
                    };
                    assert reporter.nextStep(end, "Step " + end, step, continuation) == kotlin.Unit.INSTANCE;
                }
            }
            return kotlin.Unit.INSTANCE;
        });
        assert visited.equals(List.of(33, 66, 100));
        visited.clear();
        BuildersKt.runBlocking(EmptyCoroutineContext.INSTANCE, (scope, continuation) -> {
            Function2<Integer, kotlin.coroutines.Continuation<? super kotlin.Unit>, Object> collect = (value, next) -> {
                visited.add(value);
                return DelayKt.delay(5, next);
            };
            return StepsKt.forEachWithProgress(List.of(1, 2, 3), collect, continuation);
        });
        assert visited.equals(List.of(1, 2, 3));
        checkProcessOutput(new OSProcessHandler(fixture("output")));
        checkProcessOutput(new ColoredProcessHandler(fixture("ansi")));
        var application = ApplicationManager.getApplication();
        var caller = Thread.currentThread().getContextClassLoader();
        var marker = new AtomicInteger();
        application.executeOnPooledThread(() -> {
            assert Thread.currentThread().getContextClassLoader() == caller;
            assert !javax.swing.SwingUtilities.isEventDispatchThread();
            marker.incrementAndGet();
        }).get(5, TimeUnit.SECONDS);
        assert marker.get() == 1;
        var started = new CountDownLatch(2);
        var stop = new CountDownLatch(1);
        Callable<Void> hold = () -> {
            started.countDown();
            stop.await();
            return null;
        };
        application.executeOnPooledThread(hold);
        application.executeOnPooledThread(hold);
        assert started.await(5, TimeUnit.SECONDS);
        var queued = application.executeOnPooledThread(() -> { throw new AssertionError("Closed pool ran queued task"); });
        var waiting = fixture("wait").createProcess();
        try {
            ApplicationManager.release(WindowCommands.class.getClassLoader());
            assert queued.isCancelled();
            assert waiting.waitFor(4, TimeUnit.SECONDS);
        } finally { waiting.destroyForcibly(); }
        System.out.println("Progress and process checks passed");
    }

    private static void checkProcessOutput(ProcessHandler handler) throws Exception {
        var done = new CountDownLatch(1);
        var starts = new AtomicInteger();
        var out = new StringBuilder();
        var err = new StringBuilder();
        handler.addProcessListener(new ProcessListener() {
            public void startNotified(ProcessEvent event) { starts.incrementAndGet(); }
            public void onTextAvailable(ProcessEvent event, Key<?> key) {
                (key == ProcessOutputType.STDOUT ? out : err).append(event.getText());
            }
            public void processTerminated(ProcessEvent event) {
                assert event.getExitCode() == 7;
                done.countDown();
            }
        });
        handler.startNotify();
        handler.startNotify();
        assert done.await(8, TimeUnit.SECONDS);
        assert starts.get() == 1 && handler.isProcessTerminated();
        assert out.toString().equals("one 😀") && err.toString().equals("two");
    }
}
