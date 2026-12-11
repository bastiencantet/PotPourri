import com.intellij.execution.configurations.GeneralCommandLine;
import com.intellij.execution.process.ProcessNotCreatedException;
import com.intellij.ide.util.PropertiesComponent;
import com.intellij.openapi.application.*;
import com.intellij.openapi.extensions.ExtensionPointName;
import com.intellij.openapi.file.exclude.OverrideFileTypeManager;
import com.intellij.openapi.fileTypes.*;
import com.intellij.openapi.options.advanced.AdvancedSettings;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.registry.RegistryManager;
import com.intellij.openapi.vfs.*;
import com.intellij.openapi.vfs.newvfs.RefreshQueue;
import com.intellij.project.ProjectKt;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import kotlinx.coroutines.CoroutineScope;

public class WindowPlatform {
    public static final class Extension {
        final CoroutineScope scope;
        private Extension(CoroutineScope scope) { this.scope = scope; }
    }

    public static void main(String[] args) throws Exception {
        var loader = Thread.currentThread().getContextClassLoader();
        var app = ApplicationManager.getApplication();
        Project first = () -> "Example";
        Project second = () -> "Example";
        assert ProjectKt.getStateStore(first) == ProjectKt.getStateStore(first);
        assert !ProjectKt.getStateStore(first).getProjectWorkspaceId().equals(ProjectKt.getStateStore(second).getProjectWorkspaceId());
        PropertiesComponent.getInstance(first).setValue("name", "one");
        assert PropertiesComponent.getInstance(second).getValue("name") == null;
        var scopes = com.intellij.psi.search.scope.packageSet.NamedScopeManager.getInstance(first);
        var otherScopes = com.intellij.psi.search.scope.packageSet.NamedScopeManager.getInstance(second);
        var dependencyScopes = com.intellij.packageDependencies.DependencyValidationManager.getInstance(first);
        assert scopes == com.intellij.psi.search.scope.packageSet.NamedScopeManager.getInstance(first);
        assert scopes != otherScopes && dependencyScopes.getScope("All") != null;
        var localScope = new com.intellij.psi.search.scope.packageSet.NamedScope("Local", (file, holder) -> false);
        var listener = com.intellij.openapi.util.Disposer.newDisposable();
        var changes = new java.util.concurrent.atomic.AtomicInteger();
        scopes.addScopeListener(changes::incrementAndGet, listener);
        scopes.setScopes(new com.intellij.psi.search.scope.packageSet.NamedScope[]{localScope});
        assert scopes.getScope("Local") == localScope && otherScopes.getScope("Local") == null;
        assert changes.get() == 1;
        com.intellij.openapi.util.Disposer.dispose(listener);
        scopes.setScopes(new com.intellij.psi.search.scope.packageSet.NamedScope[0]);
        assert scopes.getScope("Local") == null && changes.get() == 1;
        assert ReadAction.computeBlocking(app::isReadAccessAllowed);
        ReadAction.runBlocking(() -> { assert app.isReadAccessAllowed(); });
        var checked = new java.io.IOException("Read fixture error");
        try {
            ReadAction.runBlocking(() -> { throw checked; });
            throw new AssertionError("A checked read failure must propagate");
        } catch (java.io.IOException failure) {
            assert failure == checked;
        }
        assert !app.isReadAccessAllowed();
        ApplicationManager.bindService(loader, "@advancedSetting:width", "23");
        ApplicationManager.bindService(loader, "@registryKey:count", "7");
        assert AdvancedSettings.Companion.getInt("width") == 23;
        assert RegistryManager.getInstance().intValue("count", 1) == 7;
        assert RegistryManager.getInstance().intValue("missing", 3) == 3;
        ExtensionPointName.declare(loader, "sample", Extension.class.getName());
        var point = ExtensionPointName.<Extension>create("sample");
        var extension = point.getExtensionList().get(0);
        assert point.getExtensionList().get(0) == extension;
        assert kotlinx.coroutines.CoroutineScopeKt.isActive(extension.scope);
        var path = Files.createTempFile("service test", ".txt");
        try {
            var manager = VirtualFileManager.getInstance();
            var file = manager.findFileByNioPath(path);
            var local = LocalFileSystem.getInstance();
            assert local.findFileByPath(path.toString()) == file;
            assert local.findFileByIoFile(path.toFile()) == file;
            assert local.exists(file);
            assert !local.exists(new com.intellij.testFramework.LightVirtualFile("memory.txt"));
            assert local.findFileByPath(path.resolve("missing").toString()) == null;
            assert file == manager.findFileByNioPath(path.resolveSibling(".").resolve(path.getFileName()));
            assert manager.findFileByUrl(file.getUrl()) == file;
            assert manager.findFileByUrl(path.toUri().toString()) == file;
            assert manager.findFileByUrl("file://remote" + path) == null;
            assert file.isValid() && !file.isWritable();
            Files.writeString(path, "example");
            try (var stream = file.getInputStream()) {
                assert new String(stream.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).equals("example");
            }
            var type = new LanguageFileType(com.intellij.lang.Language.ANY) {
                public String getName() { return "Test"; }
                public String getDefaultExtension() { return "txt"; }
                public String getDescription() { return "Test"; }
                public javax.swing.Icon getIcon() { return null; }
            };
            var result = CoroutinesKt.<Boolean>constrainedReadAndWriteAction(
                new ReadConstraint[]{ReadConstraint.Companion.withDocumentsCommitted(first)}, scope -> {
                    assert app.isReadAccessAllowed() && !app.isWriteAccessAllowed();
                    return scope.writeAction(() -> {
                        assert app.isWriteAccessAllowed() && app.isReadAccessAllowed();
                        return OverrideFileTypeManager.getInstance().addFile(file, type);
                    });
                }, null);
            assert Boolean.TRUE.equals(result) && file.getFileType() == type;
            assert !app.isReadAccessAllowed() && !app.isWriteAccessAllowed();
            assert OverrideFileTypeManager.getInstance().removeFile(file);
            assert file.getFileType() == UnknownFileType.INSTANCE;
            Files.delete(path);
            assert !local.exists(file);
            var done = new CountDownLatch(1);
            RefreshQueue.getInstance().refresh(true, false, () -> {
                assert Thread.currentThread().getContextClassLoader() == loader;
                assert !file.isValid() && manager.findFileByNioPath(path) == null;
                done.countDown();
            }, ModalityState.nonModal(), List.of(file));
            assert done.await(3, TimeUnit.SECONDS);
        } finally { Files.deleteIfExists(path); }
        var values = List.of("tool", "", "two words", "a'b", "$HOME");
        var command = new GeneralCommandLine(values).withEnvironment(Map.of("EXAMPLE", "private"));
        assert command.getCommandLineList(null).equals(values);
        assert !command.getPreparedCommandLine().contains("private");
        try {
            command.createProcess();
            throw new AssertionError("Unexpected process execution");
        } catch (ProcessNotCreatedException expected) {}
        var executor = com.intellij.util.concurrency.AppExecutorUtil.getAppExecutorService();
        assert executor.submit(() -> Thread.currentThread().getContextClassLoader()).get(3, TimeUnit.SECONDS) == loader;
        var callback = new CountDownLatch(1);
        executor.execute(() -> app.invokeLater(() -> {
            assert app.isDispatchThread();
            assert Thread.currentThread().getContextClassLoader() == loader;
            callback.countDown();
        }, ModalityState.any()));
        assert callback.await(3, TimeUnit.SECONDS);
        var content = com.intellij.ui.content.ContentFactory.getInstance()
                .createContent(new javax.swing.JPanel(), "Default title", false);
        assert content.getTabName().equals("Default title");
        content.setTabName("Renamed tab");
        assert content.getTabName().equals("Renamed tab") && content.getDisplayName().equals("Default title");
        content.setTabName(null);
        assert content.getTabName().equals("Default title");
        var cleanups = new java.util.concurrent.atomic.AtomicInteger();
        content.setDisposer(cleanups::incrementAndGet);
        com.intellij.openapi.util.Disposer.dispose(content);
        com.intellij.openapi.util.Disposer.dispose(content);
        assert cleanups.get() == 1;
        ApplicationManager.release(loader);
        ExtensionPointName.release(loader);
        assert executor.isShutdown();
        assert !kotlinx.coroutines.CoroutineScopeKt.isActive(extension.scope);
        System.out.println("Window platform checks passed");
    }
}
