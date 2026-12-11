import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.fileTypes.FileType;
import com.intellij.openapi.vfs.VirtualFileEvent;
import com.intellij.openapi.vfs.VirtualFileListener;
import com.intellij.openapi.vfs.VirtualFileManager;
import com.intellij.openapi.vfs.impl.BulkVirtualFileListenerAdapter;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.openapi.vfs.VirtualFileVisitor;
import com.intellij.openapi.vfs.VfsUtilCore;
import com.intellij.testFramework.LightVirtualFile;
import com.intellij.testFramework.LightVirtualFileBase;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class LightFileTest {
    public static void main(String[] args) throws Exception {
        checkMemoryFile();
        checkWrites();
        checkChangeNotifications();
        checkMetadataOnlyFile();
        checkJarFiles();
        checkTraversal();
        System.out.println("Light virtual file checks passed");
    }

    private static void checkTraversal() throws Exception {
        var fixture = java.nio.file.Files.createTempDirectory("vfs-visitor-");
        try {
            var rootPath = java.nio.file.Files.createDirectory(fixture.resolve("project"));
            var branchPath = java.nio.file.Files.createDirectory(rootPath.resolve("src"));
            var otherPath = java.nio.file.Files.createDirectory(fixture.resolve("other"));
            java.nio.file.Files.writeString(branchPath.resolve("Fixture.java"), "class Fixture {}");
            java.nio.file.Files.writeString(rootPath.resolve("readme.txt"), "fixture");
            java.nio.file.Files.writeString(otherPath.resolve("outside.txt"), "other project");
            java.nio.file.Files.createSymbolicLink(rootPath.resolve("other"), otherPath);
            var root = VirtualFileManager.getInstance().findFileByNioPath(rootPath);

            var visited = new ArrayList<String>();
            var finished = new ArrayList<String>();
            var visitor = new VirtualFileVisitor<String>() {
                @Override public boolean visitFile(VirtualFile file) {
                    visited.add(file.getName());
                    if (file == root) setValueForChildren("project");
                    if (file.getName().equals("src")) setValueForChildren("source");
                    if (file.getName().equals("Fixture.java")) check("source".equals(getCurrentValue()), "Nested value");
                    if (file.getName().equals("readme.txt")) check("project".equals(getCurrentValue()), "Sibling value");
                    return true;
                }
                @Override public void afterChildrenVisited(VirtualFile file) { finished.add(file.getName()); }
            };
            check(VfsUtilCore.visitChildrenRecursively(root, visitor) == VirtualFileVisitor.CONTINUE,
                  "Traversal completes normally");
            check(java.util.Set.copyOf(visited).equals(java.util.Set.of("project", "src", "Fixture.java", "readme.txt")),
                  "Visit the local files and exclude symlinks");
            check(finished.indexOf("Fixture.java") < finished.indexOf("src")
                  && finished.get(finished.size() - 1).equals("project"), "Child callbacks precede their parent's callback");
            check(visitor.getCurrentValue() == null, "Restore the visitor state");

            visited.clear();
            VfsUtilCore.visitChildrenRecursively(root, new VirtualFileVisitor<Void>(
                    VirtualFileVisitor.SKIP_ROOT, VirtualFileVisitor.ONE_LEVEL_DEEP) {
                @Override public boolean visitFile(VirtualFile file) {
                    visited.add(file.getName());
                    return true;
                }
            });
            check(java.util.Set.copyOf(visited).equals(java.util.Set.of("src", "readme.txt")), "Depth and root options");

            visited.clear();
            VfsUtilCore.visitChildrenRecursively(root, new VirtualFileVisitor<Void>() {
                @Override public boolean visitFile(VirtualFile file) {
                    visited.add(file.getName());
                    return !file.getName().equals("src");
                }
            });
            check(java.util.Set.copyOf(visited).equals(java.util.Set.of("project", "src", "readme.txt")), "Prune a subtree");

            try {
                VfsUtilCore.visitChildrenRecursively(root, new VirtualFileVisitor<Void>() {
                    @Override public Iterable<VirtualFile> getChildrenIterable(VirtualFile file) {
                        return List.of(file);
                    }
                });
                throw new AssertionError("Cyclic children must reach the traversal limit");
            } catch (IllegalStateException expected) {
                check(expected.getMessage().contains("exceeds"), "Traversal limit diagnostic");
            }
        } finally {
            try (var paths = java.nio.file.Files.walk(fixture)) {
                for (var path : paths.sorted(java.util.Comparator.reverseOrder()).toList())
                    java.nio.file.Files.delete(path);
            }
        }
    }

    private static void checkMemoryFile() throws Exception {
        check(new LightVirtualFile().getName().isEmpty(), "Default file name");
        check(new LightVirtualFile("empty.yml").getContent().isEmpty(), "Name-only file starts empty");

        var supplied = new StringBuilder("café\n雪");
        var light = new LightVirtualFile("template.yaml", supplied);
        VirtualFile file = light;
        supplied.append(" changed");
        check(light.getContent().toString().equals("café\n雪"), "The file owns a text snapshot");
        check(file.getName().equals("template.yaml") && file.getExtension().equals("yaml"), "File metadata uses the given name");
        check(file.getPath().equals("/template.yaml") && file.getUrl().equals("mock:///template.yaml"), "Memory file address");
        check(!file.isInLocalFileSystem() && !file.isDirectory() && file.isValid(), "Memory file flags");
        check(file.getParent() == null && file.getChildren() == VirtualFile.EMPTY_ARRAY, "Leaf file hierarchy");
        check(file.getCharset().equals(StandardCharsets.UTF_8), "Default charset is UTF-8");

        byte[] expected = "café\n雪".getBytes(StandardCharsets.UTF_8);
        check(file.getLength() == expected.length, "Length counts encoded bytes");
        byte[] firstRead = file.contentsToByteArray();
        check(Arrays.equals(firstRead, expected), "Content is readable through VirtualFile");
        firstRead[0] = 0;
        try (var input = file.getInputStream()) {
            check(Arrays.equals(input.readAllBytes(), expected), "Streams return independent content");
        }

        FileType type = new FileType() {
            public String getName() { return "YAML"; }
            public String getDescription() { return "YAML fixture"; }
            public String getDefaultExtension() { return "yaml"; }
            public javax.swing.Icon getIcon() { return null; }
            public boolean isBinary() { return false; }
        };
        var typed = new LightVirtualFile("config.yaml", type, "café");
        check(typed.getFileType() == type, "Explicit file type");
        typed.setCharset(StandardCharsets.ISO_8859_1);
        var copy = new LightVirtualFile(typed, "thé", 42);
        check(copy.getOriginalFile() == typed && copy.getFileType() == type && copy.getName().equals(typed.getName()), "Copy retains file metadata");
        check(copy.getCharset().equals(StandardCharsets.ISO_8859_1), "Copy retains the charset");
        check(copy.getModificationStamp() == 42 && copy.getLength() == 3, "Copy uses its stamp and encoding");
        copy.setCharset(null);
        check(copy.getLength() == 4, "Resetting charset restores UTF-8");
        check(new ChildFile(typed).getPath().equals("/config.yaml/child.yaml"), "Subclass parent participates in the path");
    }

    private static void checkWrites() throws Exception {
        var light = new LightVirtualFile("description.txt", null, "before", StandardCharsets.ISO_8859_1, 100);
        VirtualFile file = light;
        check(file.isWritable() && file.getModificationStamp() == 100, "Writable file with explicit initial stamp");
        light.setContent(null, "direct", true);
        check(file.getModificationStamp() != 100 && light.getContent().toString().equals("direct"), "Direct text edits update the stamp");
        var output = file.getOutputStream(null, 200, -1);
        output.write("été".getBytes(file.getCharset()));
        check(light.getContent().toString().equals("direct"), "Buffered output leaves the current content readable");
        output.close();
        check(light.getContent().toString().equals("été") && file.getModificationStamp() == 200, "Closing output commits text and stamp");
        light.setContent(null, "updated", false);
        output.close();
        check(light.getContent().toString().equals("updated"), "Closing an old stream again cannot overwrite new text");

        var pending = file.getOutputStream(null, 300, -1);
        pending.write('x');
        file.setWritable(false);
        check(!file.isWritable(), "Writability changes through VirtualFile");
        expectIOException(pending::close);
        expectIOException(() -> file.getOutputStream(null, 400, -1));
        try {
            light.setContent(null, "forbidden", false);
            throw new AssertionError("A read-only file accepted a direct edit");
        } catch (IllegalStateException expected) {
            check(light.getContent().toString().equals("updated"), "Rejected writes leave content unchanged");
        }
        file.setWritable(true);
        long oldStamp = file.getModificationStamp();
        try (var writable = file.getOutputStream(null, -1, -1)) {
            writable.write('y');
        }
        check(light.getContent().toString().equals("y") && file.getModificationStamp() != oldStamp,
                "Reopened file can commit a stream with an automatic stamp");
    }

    private static void checkChangeNotifications() {
        var file = new LightVirtualFile("description.txt", "before");
        var origin = new Object();
        var values = new ArrayList<String>();
        var subscriber = new VirtualFileListener() {
            @Override public void beforeContentsChange(VirtualFileEvent event) { record(event); }
            @Override public void contentsChanged(VirtualFileEvent event) { record(event); }

            private void record(VirtualFileEvent event) {
                check(event.getFile() == file && event.getRequestor() == origin, "The VFS event retains its source");
                values.add(file.getContent().toString());
            }
        };
        var connection = ApplicationManager.getApplication().getMessageBus().connect();
        connection.subscribe(VirtualFileManager.VFS_CHANGES, new BulkVirtualFileListenerAdapter(subscriber));
        try {
            file.setContent(origin, "after", true);
            file.setContent(origin, "after", true);
            file.setContent(origin, "silent", false);
            check(values.equals(List.of("before", "after")), "Only a requested text change publishes VFS events");
        } finally {
            connection.disconnect();
        }
        var owner = com.intellij.openapi.util.Disposer.newDisposable("fixture listener");
        var phases = new ArrayList<String>();
        VirtualFileManager.getInstance().addAsyncFileListener(events -> {
            check(events.size() == 1 && events.get(0).getFile() == file, "Async listener identifies its file");
            return new com.intellij.openapi.vfs.AsyncFileListener.ChangeApplier() {
                @Override public void beforeVfsChange() { phases.add(file.getContent().toString()); }
                @Override public void afterVfsChange() { phases.add(file.getContent().toString()); }
            };
        }, owner);
        file.setContent(origin, "published", true);
        com.intellij.openapi.util.Disposer.dispose(owner);
        file.setContent(origin, "disposed", true);
        check(phases.equals(List.of("silent", "published")), "Disposed listeners are disconnected");
    }

    private static void checkJarFiles() throws Exception {
        var directory = java.nio.file.Files.createTempDirectory("plugin jar fixture ");
        var archive = directory.resolve("definitions test.jar");
        try {
            try (var zip = new java.util.zip.ZipOutputStream(java.nio.file.Files.newOutputStream(archive))) {
                zip.putNextEntry(new java.util.zip.ZipEntry("definitions/schema.graphql"));
                zip.write("type Query { fixture: String }".getBytes(StandardCharsets.UTF_8));
                zip.closeEntry();
                zip.putNextEntry(new java.util.zip.ZipEntry("large.txt"));
                zip.write(new byte[2 * 1024 * 1024 + 1]);
                zip.closeEntry();
            }
            var resource = new java.net.URL("jar:" + archive.toUri() + "!/definitions/schema.graphql");
            String address = com.intellij.openapi.vfs.VfsUtilCore.convertFromUrl(resource);
            var file = VirtualFileManager.getInstance().findFileByUrl(address);
            check(file != null && !file.isWritable() && !file.isInLocalFileSystem(), "Read-only JAR resource");
            check(com.intellij.openapi.vfs.VfsUtilCore.loadText(file).contains("fixture"), "Read exact entry contents");
            var definitions = file.getParent();
            check(definitions.isDirectory() && definitions.getChildren().length == 1, "Implicit JAR directory");
            check(definitions.findChild("..") == null && definitions.findChild("/other") == null, "Reject path traversal");
            var large = definitions.getParent().findChild("large.txt");
            expectIOException(large::contentsToByteArray);
        } finally {
            java.nio.file.Files.deleteIfExists(archive);
            java.nio.file.Files.deleteIfExists(directory);
        }
    }

    private static void checkMetadataOnlyFile() throws Exception {
        VirtualFile local = new VirtualFile() {
            public String getPath() { return "/local/metadata.txt"; }
        };
        check(local.isInLocalFileSystem() && !local.isWritable(), "Local path snapshots stay read-only");
        expectIOException(local::contentsToByteArray);
        expectIOException(() -> local.setWritable(true));
    }

    private static void expectIOException(IoOperation operation) throws Exception {
        try {
            operation.run();
            throw new AssertionError("Expected IOException");
        } catch (IOException expected) {
            // Expected for a file or stream that does not support writes.
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    @FunctionalInterface
    private interface IoOperation {
        void run() throws IOException;
    }

    private static final class ChildFile extends LightVirtualFile {
        private final LightVirtualFileBase parent;

        private ChildFile(LightVirtualFileBase parent) {
            super("child.yaml", parent.getFileType(), "");
            this.parent = parent;
        }

        @Override
        public VirtualFile getParent() {
            return parent;
        }
    }
}
