package potpourri;

import com.intellij.lang.Language;
import com.intellij.openapi.project.Project;
import com.intellij.psi.PsiDocumentManager;
import com.intellij.psi.PsiManager;
import java.io.*;
import java.nio.charset.StandardCharsets;
import javax.swing.SwingUtilities;
import org.jetbrains.yaml.YAMLFileType;
import org.jetbrains.yaml.YAMLLanguage;
import org.jetbrains.yaml.psi.YAMLFile;

public final class YamlPsiTest {
    public static void main(String[] args) throws Exception {
        var yaml = YAMLLanguage.INSTANCE;
        assert yaml == Language.findLanguageByID("yaml") && Language.getRegisteredLanguages().contains(yaml);
        assert yaml == Language.forFileName("config.YML") && yaml == Language.forFileName("config.yaml");
        assert !("yaml".equals(Language.forFileName("config.yaml.bak").getID()));
        SwingUtilities.invokeAndWait(YamlPsiTest::check);
        System.out.println("YAML snapshot checks passed");
    }

    private static void check() {
        Project project = () -> "Example";
        String text = "key: 😄\n---\n!custom value";
        int split = text.indexOf("---"), tag = text.indexOf("!custom");
        Snapshot source = read("config.yml", text, new Object[][] {
                {0, 0, split, "document"}, {1, 0, split - 1, "block_node"},
                {0, split, text.length(), "document"}, {3, split, split + 3, "---"},
                {3, tag, text.length(), "flow_node"}, {5, tag, tag + 7, "tag"}});
        var editor = attach(source, project);
        var manager = PsiManager.getInstance(project);
        var documents = PsiDocumentManager.getInstance(project);
        var file = editor.getVirtualFile();
        assert file.getFileType() == YAMLFileType.YML;
        assert source == manager.findFile(file) && documents.getPsiFile(editor.getDocument()) == source;
        assert source.getViewProvider().getPsi(YAMLLanguage.INSTANCE) == source;
        assert source.getViewProvider().getPsi(Language.ANY) == null;
        assert PsiManager.getInstance(() -> "Example").findFile(file) == null;
        YAMLFile typed = (YAMLFile) source;
        var docs = typed.getDocuments();
        assert docs.size() == 2 && docs.get(0) == typed.getDocuments().get(0);
        assert docs.get(0).getTopLevelValue().getText().equals("key: 😄");
        assert docs.get(1).getTextOffset() == split && docs.get(1).getContainingFile() == source;
        assert docs.get(1).getTopLevelValue().getTag() == source.findElementAt(tag);
        assert docs.get(1).getTopLevelValue().getTag().getText().equals("!custom");
        editor.getDocument().setText("key: changed");
        assert !docs.get(0).isValid() && manager.findFile(file) == null;
        try {
            typed.getDocuments();
            throw new AssertionError("Stale YAML is unreadable");
        } catch (IllegalStateException expected) {}

        var plain = read("plain.txt", text, new Object[0][]);
        assert !(plain instanceof YAMLFile) && plain.getViewProvider().getPsi(YAMLLanguage.INSTANCE) == null;
        var unparsed = read("sample.YAML", text, new Object[0][]);
        var next = attach(unparsed, project);
        try {
            ((YAMLFile) unparsed).getDocuments();
            throw new AssertionError("A text snapshot does not contain a syntax tree");
        } catch (UnsupportedOperationException expected) {}
        next.getDocument().setText("new: text");
        documents = PsiDocumentManager.getInstance(project);
        documents.commitDocument(next.getDocument());
        var committed = documents.getPsiFile(next.getDocument());
        assert committed instanceof YAMLFile && committed != unparsed && !unparsed.isValid();
        assert committed == manager.findFile(next.getVirtualFile()) && committed.getText().equals("new: text");
    }

    private static EditorSnapshot attach(Snapshot source, Project project) {
        return new EditorSnapshot(source, project, "/snapshot/" + source.getName(), new int[]{0}, new int[]{0}, 0, true);
    }

    private static Snapshot read(String name, String source, Object[][] nodes) {
        try {
            var bytes = new ByteArrayOutputStream();
            var out = new DataOutputStream(bytes);
            string(out, name);
            string(out, source);
            out.writeInt(nodes.length);
            for (var node : nodes) {
                for (int i = 0; i < 3; i++) out.writeInt((int) node[i]);
                string(out, (String) node[3]);
            }
            return Snapshot.read(new DataInputStream(new ByteArrayInputStream(bytes.toByteArray())));
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }

    private static void string(DataOutputStream out, String text) throws IOException {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        out.writeInt(bytes.length);
        out.write(bytes);
    }
}
