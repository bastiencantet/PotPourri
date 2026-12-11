package potpourri;

import com.intellij.lang.Language;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.roots.OrderRootType;
import com.intellij.openapi.roots.ProjectRootManager;
import com.intellij.openapi.roots.libraries.LibraryTablesRegistrar;
import com.intellij.openapi.util.ModificationTracker;
import com.intellij.openapi.util.UserDataHolderBase;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.openapi.vfs.VirtualFileManager;
import com.intellij.psi.PsiDocumentManager;
import com.intellij.psi.PsiManager;
import com.intellij.psi.util.CachedValueProvider;
import com.intellij.psi.util.CachedValuesManager;
import java.nio.file.Files;
import java.nio.file.attribute.FileTime;
import java.util.concurrent.atomic.AtomicInteger;
import javax.swing.SwingUtilities;

public final class PsiManagerTest {
    public static void main(String[] args) throws Exception {
        SwingUtilities.invokeAndWait(PsiManagerTest::checkSnapshotLookup);
        checkCachedValues();
        checkProjectLibraries();
        checkProjectFileSearch();
    }

    private static void checkSnapshotLookup() {
        Project project = () -> "Example";
        Project anotherProject = () -> "Example";
        var manager = PsiManager.getInstance(project);
        var untracked = new VirtualFile() {
            public String getPath() { throw new AssertionError("Lookup must not read the file path"); }
        };
        check(manager.findFile(untracked) == null, "An unattached file has no PSI");
        check(manager == PsiManager.getInstance(project), "The manager is a project service");

        var parent = com.intellij.openapi.util.Disposer.newDisposable();
        var changes = new AtomicInteger();
        manager.addPsiTreeChangeListener(new com.intellij.psi.PsiTreeChangeAdapter() {
            @Override public void childrenChanged(com.intellij.psi.PsiTreeChangeEvent event) {
                check(event.getFile().getManager() == manager, "PSI changes reference their own project");
                changes.incrementAndGet();
            }
        }, parent);
        var tracker = manager.getModificationTracker().forLanguage(Language.ANY);
        long initial = tracker.getModificationCount();

        String path = "/snapshot/config.yaml";
        var snapshot = new Snapshot("config.yaml", "kind: Demo");
        var editor = new EditorSnapshot(snapshot, project, path, new int[]{0}, new int[]{0}, 0, true);
        var file = editor.getVirtualFile();
        var document = editor.getDocument();
        long revision = file.getModificationStamp();
        check(editor instanceof com.intellij.openapi.editor.ex.EditorEx
                && "kind: Demo".equals(snapshotText(file))
                && file.getFileSystem().getNioPath(file) == null, "The editor exposes memory content and retains path metadata");
        var documentManager = PsiDocumentManager.getInstance(project);
        check(manager.findFile(file) == snapshot && documentManager.getPsiFile(document) == snapshot,
                "Both managers return the attached PSI");
        var samePath = new VirtualFile() {
            public String getPath() { return path; }
        };
        check(manager.findFile(samePath) == null && manager.findFile(untracked) == null
                && manager.findFile(null) == null, "Lookup uses the attached file identity");
        check(PsiManager.getInstance(anotherProject).findFile(file) == null,
                "Projects with the same name stay isolated");
        var secondSnapshot = new Snapshot("config.yaml", "kind: Other");
        var otherEditor = new EditorSnapshot(secondSnapshot, anotherProject, path, new int[]{0}, new int[]{0}, 0, true);
        var otherManager = PsiManager.getInstance(anotherProject);
        var otherFile = otherEditor.getVirtualFile();
        check(manager.findFile(file) == snapshot && otherManager.findFile(otherFile) == secondSnapshot,
                "Both snapshots stay available when two projects have the same file path");
        check(manager.findFile(otherFile) == null && otherManager.findFile(file) == null
                && PsiDocumentManager.getInstance(anotherProject).getPsiFile(document) == null,
                "A project cannot see the other project's file or document identity");
        check(changes.get() == 1 && tracker.getModificationCount() == initial + 1,
                "Another project's attachment does not notify this project's listeners");
        var schemaMappings = com.jetbrains.jsonSchema.JsonSchemaMappingsProjectConfiguration.getInstance(project);
        var schema = new com.jetbrains.jsonSchema.UserDefinedJsonSchemaConfiguration("fixture.schema.json");
        schemaMappings.setMappingForFile(file, schema);
        check(schemaMappings.findMappingForFile(file) == schema
                && com.jetbrains.jsonSchema.JsonSchemaMappingsProjectConfiguration.getInstance(anotherProject)
                    .findMappingForFile(otherFile) == null, "Schema associations stay within their project");
        schemaMappings.setMappingForFile(file, null);
        check(schemaMappings.findMappingForFile(file) == null, "Removing a schema clears the association");
        var provider = snapshot.getViewProvider();
        check(provider.getPsi(snapshot.getLanguage()) == snapshot
                && provider.getPsi(Language.ANY) == null, "The view exposes the attached PSI and its language");

        var cacheCalls = new AtomicInteger();
        CachedValueProvider<Integer> providerForPsi = () ->
                CachedValueProvider.Result.create(cacheCalls.incrementAndGet(), snapshot);
        var psi = (com.intellij.psi.PsiElement) snapshot;
        check(CachedValuesManager.getCachedValue(psi, providerForPsi) == 1
                && CachedValuesManager.getCachedValue(psi, providerForPsi) == 1,
                "Two lookups reuse the live PSI value");

        document.setText("kind: Changed");
        check(file.getModificationStamp() > revision && "kind: Changed".equals(snapshotText(file)),
                "The virtual file reflects the snapshot edit and its modification stamp");
        check(manager.findFile(file) == null && provider.getPsi(snapshot.getLanguage()) == null,
                "Invalidated PSI is unavailable");
        check(CachedValuesManager.getCachedValue(psi, providerForPsi) == 2,
                "The old snapshot invalidates its cached value");
        documentManager.commitDocument(document);
        var committed = manager.findFile(file);
        check(committed != null && committed != snapshot && "kind: Changed".equals(committed.getText())
                && committed == documentManager.getPsiFile(document), "Lookup follows the committed snapshot");

        check(changes.get() == 2 && tracker.getModificationCount() == initial + 2,
                "A successful commit of PSI dispatches one notification");
        com.intellij.openapi.util.Disposer.dispose(parent);
        new EditorSnapshot(new Snapshot("untitled", "unsaved"), project, "", new int[]{0}, new int[]{0}, 0, false);
        check(manager.findFile(file) == null && manager.findFile(null) == null,
                "A pathless snapshot does not match an earlier virtual file");
        check(changes.get() == 2, "Disposing a listener stops further callbacks");
    }

    private static void checkCachedValues() throws Exception {
        Project first = () -> "Example";
        Project second = () -> "Example";
        var firstCache = CachedValuesManager.getManager(first);
        var secondCache = CachedValuesManager.getManager(second);
        check(firstCache != secondCache, "Each project owns its cache service");

        var holder = new UserDataHolderBase();
        var count = new AtomicInteger();
        var changes = new AtomicInteger();
        ModificationTracker tracker = changes::get;
        CachedValueProvider<Integer> provider = () -> CachedValueProvider.Result.create(count.incrementAndGet(), tracker);
        check(firstCache.getCachedValue(holder, provider) == 1, "The first access computes the value");
        check(firstCache.getCachedValue(holder, provider) == 1, "The same project and holder reuse the value");
        check(secondCache.getCachedValue(holder, provider) == 2, "A second project computes independently");
        changes.incrementAndGet();
        check(firstCache.getCachedValue(holder, provider) == 3, "The changed tracker invalidates the first value");

        var path = Files.createTempFile("pp-cache-fixture-", ".txt");
        try {
            var file = VirtualFileManager.getInstance().findFileByNioPath(path);
            var cached = firstCache.createCachedValue(
                    () -> CachedValueProvider.Result.create(count.incrementAndGet(), file), false);
            check(cached.getValue() == 4 && cached.hasUpToDateValue(), "A file dependency starts up to date");
            Files.setLastModifiedTime(path, FileTime.fromMillis(1000));
            check(!cached.hasUpToDateValue() && cached.getValue() == 5, "A changed file invalidates the cached value");
            Files.delete(path);
            check(!cached.hasUpToDateValue(), "A deleted file invalidates the cached value");
        } finally {
            Files.deleteIfExists(path);
        }
    }

    private static void checkProjectLibraries() throws Exception {
        Project first = () -> "Example";
        Project second = () -> "Example";
        var registrar = LibraryTablesRegistrar.getInstance();
        var table = registrar.getLibraryTable(first);
        var otherTable = registrar.getLibraryTable(second);
        var roots = ProjectRootManager.getInstance(first);
        var otherRoots = ProjectRootManager.getInstance(second);
        var initial = roots.getModificationCount();
        var otherInitial = otherRoots.getModificationCount();

        var path = Files.createTempDirectory("pp-library-fixture-");
        try {
            var directory = VirtualFileManager.getInstance().findFileByNioPath(path);
            var library = table.createLibrary("Project library");
            check(roots.getModificationCount() != initial, "A new library modifies project roots");
            var cache = CachedValuesManager.getManager(first).createCachedValue(
                    () -> CachedValueProvider.Result.create(library.getFiles(OrderRootType.CLASSES), roots),
                    false);
            var update = library.getModifiableModel();
            var stale = library.getModifiableModel();
            update.addRoot(directory, OrderRootType.CLASSES);
            check(cache.getValue().length == 0 && cache.hasUpToDateValue(), "Staged roots remain invisible");
            update.commit();
            check(!cache.hasUpToDateValue() && cache.getValue()[0] == directory, "Commit publishes and invalidates");
            stale.addRoot(directory, OrderRootType.SOURCES);
            try {
                stale.commit();
                throw new AssertionError("A stale library edit was accepted");
            } catch (IllegalStateException expected) {
                stale.dispose();
            }
            check(library.getUrls(OrderRootType.SOURCES).length == 0, "A failed edit changes no roots");
            check(otherTable.getLibraries().length == 0 && otherRoots.getModificationCount() == otherInitial,
                    "Project libraries and changes stay in their own project");
            otherTable.removeLibrary(library);
            check(table.getLibraryByName("Project library") == library, "Another project cannot remove the library");
            table.removeLibrary(library);
            check(table.getLibraries().length == 0 && !cache.hasUpToDateValue(), "Removing a library invalidates roots");
        } finally {
            Files.delete(path);
        }
    }

    private static String snapshotText(VirtualFile file) {
        try {
            return new String(file.contentsToByteArray(), java.nio.charset.StandardCharsets.UTF_8);
        } catch (java.io.IOException failure) {
            throw new java.io.UncheckedIOException(failure);
        }
    }

    private static void checkProjectFileSearch() throws Exception {
        var base = Files.createTempDirectory("pp-search-fixture-");
        try {
            var root = Files.createDirectory(base.resolve("approved"));
            var nested = Files.createDirectory(root.resolve("nested"));
            var target = Files.writeString(nested.resolve("sample.yaml"), "kind: Pod\nname: Fixture\n");
            var outside = Files.writeString(base.resolve("sample.yaml"), "kind: Pod\nname: Outside\n");
            var other = Files.writeString(root.resolve("other.txt"), "kind: pod\nname: Fixture\n");
            var alias = Files.createSymbolicLink(root.resolve("external.yaml"), outside);
            Project project = new Project() {
                @Override public String getName() { return "Search"; }
                @Override public String getBasePath() { return root.toString(); }
            };
            var scope = com.intellij.psi.search.GlobalSearchScope.projectScope(project);
            var results = com.intellij.psi.search.FilenameIndex.getVirtualFilesByName("sample.yaml", scope);
            check(results.size() == 1 && results.iterator().next().toNioPath().equals(target),
                    "A filename match stays in the approved project");
            check(com.intellij.psi.search.FilenameIndex.getVirtualFilesByName("external.yaml", scope).isEmpty(),
                    "The lookup does not follow a symlink outside the project");
            var yaml = com.intellij.psi.search.GlobalSearchScope.getScopeRestrictedByFileTypes(
                    scope, org.jetbrains.yaml.YAMLFileType.YML);
            var files = new java.util.ArrayList<java.nio.file.Path>();
            boolean complete = com.intellij.psi.impl.cache.CacheManager.getInstance(project)
                    .processVirtualFilesWithAllWords(java.util.List.of("pod", "fixture"), (short) 5, yaml, false, file -> {
                        files.add(file.toNioPath());
                        return false;
                    });
            check(!complete && files.equals(java.util.List.of(target)), "The candidate search respects file type and early exit");
            Files.delete(alias);
            Files.delete(target);
            Files.delete(other);
            Files.delete(outside);
            Files.delete(nested);
            Files.delete(root);
        } finally {
            try (var paths = Files.walk(base)) {
                for (var path : paths.sorted(java.util.Comparator.reverseOrder()).toList()) Files.deleteIfExists(path);
            }
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
