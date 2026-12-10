import com.intellij.openapi.fileTypes.FileType;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.vcs.AbstractVcs;
import com.intellij.openapi.vcs.FilePath;
import com.intellij.openapi.vcs.ProjectLevelVcsManager;
import com.intellij.openapi.vcs.VcsDirectoryMapping;
import com.intellij.openapi.vcs.VcsException;
import com.intellij.openapi.vcs.VcsKey;
import com.intellij.openapi.vcs.VcsType;
import com.intellij.openapi.vcs.history.VcsRevisionNumber;
import com.intellij.openapi.vfs.VirtualFile;
import java.io.File;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class VcsCompatibility {
    public static void main(String[] args) throws VcsException {
        var project = new SampleProject("first", "/virtual/project");
        var other = new SampleProject("second", "/virtual/other");
        var vcs = new SampleVcs(project, "sample", false);
        checkIdentity(vcs, project, other);
        checkLifecycle(vcs);
        checkMappings(vcs, project, other);
        checkRoots(vcs);
        checkRevisions(vcs);
        System.out.println("VCS compatibility checks passed");
    }

    private static void checkIdentity(SampleVcs vcs, Project project, Project other) {
        assert vcs.getProject() == project;
        assert vcs.getName().equals("sample");
        assert vcs.getShortName().equals("Sample VCS");
        assert vcs.getType() == VcsType.centralized;
        assert vcs.getKeyInstanceMethod() == vcs.getKeyInstanceMethod();
        assert vcs.getKeyInstanceMethod().equals(SampleVcs.key("sample"));
        var sameName = new SampleVcs(other, "sample", false);
        assert vcs.equals(sameName);
        assert vcs.hashCode() == sameName.hashCode();
        assert !vcs.equals(new SampleVcs(project, "other-vcs", false));
        assert !vcs.equals(new SampleVcs(project, "sample", false) {});
    }

    private static void checkLifecycle(SampleVcs vcs) throws VcsException {
        vcs.failStart = true;
        try {
            vcs.doStart();
            throw new AssertionError("Startup should fail");
        } catch (VcsException expected) {
            assert expected.getMessage().equals("Could not start");
        }
        vcs.failStart = false;
        vcs.doStart();
        vcs.doStart();
        vcs.doActivate();
        vcs.doActivate();
        vcs.doShutdown();
        vcs.doShutdown();
        assert vcs.events.equals(List.of("start", "start", "activate", "deactivate", "shutdown"));
    }

    private static void checkMappings(SampleVcs vcs, Project project, Project other) {
        var manager = ProjectLevelVcsManager.getInstance(project);
        assert manager == ProjectLevelVcsManager.Companion.getInstance(project);
        assert !manager.hasActiveVcss();
        vcs.enableIntegration();
        assert manager.getSingleVCS() == vcs;
        assert manager.findVcsByName("sample") == vcs;
        assert manager.getDirectoryMappings().equals(List.of(VcsDirectoryMapping.createDefault("sample")));
        assert ProjectLevelVcsManager.getInstance(other).getDirectoryMappings().isEmpty();

        var file = new SampleFile("/virtual/project/src/note.txt");
        assert manager.getVcsFor(file) == vcs;
        assert manager.getVcsRootFor(file).getPath().equals("/virtual/project");
        assert manager.getVcsFor(new SampleFile("/virtual/project-other/note.txt")) == null;
        assert manager.getVcsFor(new SampleFile("/virtual/project/src/../../outside")) == null;
        assert manager.getVcsFor(new SamplePath("/virtual/project/deleted.txt", false)) == vcs;
        assert manager.getVcsFor(new SamplePath("/virtual/project/remote.txt", true)) == null;

        manager.setDirectoryMapping("/virtual/project/src", null);
        assert manager.getVcsFor(file) == null;
        assert manager.getDirectoryMappingFor(new SamplePath(file.getPath(), false)).isNoneMapping();
        assert manager.getAllVersionedRoots().length == 1;
        manager.setDirectoryMapping("/virtual/project/./src/", "sample");
        assert manager.getVcsRootFor(file).getPath().equals("/virtual/project/src");
        assert manager.getRootsUnderVcsWithoutFiltering(vcs).size() == 2;
        assert manager.getRootsUnderVcs(vcs).length == 1;
        assert manager.getDirectoryMappings().size() == 2;
        manager.setDirectoryMapping("/virtual/project", null);
        assert manager.getVcsFor(new SampleFile("/virtual/project/entry")) == null;
        assert manager.getVcsFor(file) == vcs;

        var secondVcs = new SampleVcs(project, "second-vcs", true);
        secondVcs.enableIntegration(new SampleFile("/virtual/mapped"));
        assert manager.getSingleVCS() == secondVcs;
        assert !manager.checkVcsIsActive(vcs);
        assert manager.getVcsFor(file) == null;
        assert manager.getVcsFor(new SampleFile("/virtual/mapped/entry")) == secondVcs;
        manager.setDirectoryMapping("/virtual/project", "sample");
        assert manager.getSingleVCS() == null;
        assert manager.getAllActiveVcss().length == 2;

        manager.startBackgroundVcsOperation();
        manager.startBackgroundVcsOperation();
        manager.stopBackgroundVcsOperation();
        assert manager.isBackgroundVcsOperationRunning();
        manager.stopBackgroundVcsOperation();
        assert !manager.isBackgroundVcsOperationRunning();
    }

    @SuppressWarnings("deprecation")
    private static void checkRoots(SampleVcs vcs) {
        var paths = List.of("/a/child", "/a-b", "/a", "/a", "/a/child/grandchild");
        var roots = new ArrayList<>(paths);
        assert vcs.filterUniqueRoots(roots, SampleFile::new) == roots;
        assert roots.equals(List.of("/a", "/a-b"));

        var nested = new SampleVcs(vcs.getProject(), "nested", true);
        assert nested.filterUniqueRoots(paths, SampleFile::new) == paths;
    }

    private static void checkRevisions(SampleVcs vcs) throws VcsException {
        assert vcs.parseRevisionNumber("7", new SamplePath("/virtual/project/file", false)).asString().equals("7");
        assert vcs.parseRevisionNumber("7").compareTo(vcs.parseRevisionNumber("12")) < 0;
        var error = new VcsException(new IllegalArgumentException("Invalid revision"));
        var file = new SampleFile("/virtual/project/file");
        error.setVirtualFile(file);
        error.setIsWarning(true);
        assert error.getVirtualFile() == file && error.isWarning();
        var messages = error.getMessages();
        messages[0] = "changed";
        assert error.getMessages()[0].equals("Invalid revision");
        assert error.getCause() instanceof IllegalArgumentException;
    }

    private record SampleProject(String getName, String getBasePath) implements Project {}

    private static class SampleVcs extends AbstractVcs {
        private final boolean nested;
        private final List<String> events = new ArrayList<>();
        private boolean failStart;

        SampleVcs(Project project, String name, boolean nested) {
            super(project, name);
            this.nested = nested;
        }

        static VcsKey key(String name) { return createKey(name); }

        @Override public String getDisplayName() { return "Sample VCS"; }
        @Override public boolean allowsNestedRoots() { return nested; }

        @Override protected void start() throws VcsException {
            events.add("start");
            if (failStart) throw new VcsException("Could not start");
        }

        @Override protected void activate() { events.add("activate"); }
        @Override protected void deactivate() { events.add("deactivate"); }
        @Override protected void shutdown() { events.add("shutdown"); }

        @Override public VcsRevisionNumber parseRevisionNumber(String revision) throws VcsException {
            try {
                return new Revision(Integer.parseInt(revision));
            } catch (NumberFormatException error) {
                throw new VcsException(error);
            }
        }
    }

    private record Revision(int value) implements VcsRevisionNumber {
        @Override public String asString() { return Integer.toString(value); }
        @Override public int compareTo(VcsRevisionNumber other) {
            return Integer.compare(value, Integer.parseInt(other.asString()));
        }
    }

    private static final class SampleFile extends VirtualFile {
        private final String path;
        private SampleFile(String path) { this.path = path; }
        @Override public String getPath() { return path; }
    }

    private record SamplePath(String getPath, boolean isNonLocal) implements FilePath {
        @Override public VirtualFile getVirtualFile() { return null; }
        @Override public VirtualFile getVirtualFileParent() { return null; }
        @Override public File getIOFile() { return new File(getPath); }
        @Override public String getName() { return Path.of(getPath).getFileName().toString(); }
        @Override public String getPresentableUrl() { return getPath; }
        @Override public Charset getCharset() { return StandardCharsets.UTF_8; }
        @Override public Charset getCharset(Project project) { return getCharset(); }
        @Override public FileType getFileType() { return null; }
        @Override public boolean isDirectory() { return false; }
        @Override public boolean isUnder(FilePath parent, boolean strict) { throw new UnsupportedOperationException(); }
        @Override public FilePath getParentPath() { throw new UnsupportedOperationException(); }
    }
}
