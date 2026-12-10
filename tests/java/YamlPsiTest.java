package potpourri;

import com.intellij.lang.Language;
import com.intellij.openapi.project.Project;
import com.intellij.psi.PsiComment;
import com.intellij.psi.PsiDocumentManager;
import com.intellij.psi.PsiErrorElement;
import com.intellij.psi.PsiManager;
import java.io.*;
import java.nio.charset.StandardCharsets;
import javax.swing.SwingUtilities;
import org.jetbrains.yaml.YAMLFileType;
import org.jetbrains.yaml.YAMLLanguage;
import org.jetbrains.yaml.YAMLTokenTypes;
import org.jetbrains.yaml.psi.YAMLFile;
import org.jetbrains.yaml.psi.YAMLMapping;
import org.jetbrains.yaml.psi.YAMLSequence;
import org.jetbrains.yaml.psi.YAMLQuotedText;

public final class YamlPsiTest {
    public static void main(String[] args) throws Exception {
        var yaml = YAMLLanguage.INSTANCE;
        assert yaml == Language.findLanguageByID("yaml") && Language.getRegisteredLanguages().contains(yaml);
        assert yaml == Language.forFileName("config.YML") && yaml == Language.forFileName("config.yaml");
        assert !("yaml".equals(Language.forFileName("config.yaml.bak").getID()));
        SwingUtilities.invokeAndWait(() -> { check(); structuredValues(); commentsAndScalars(); });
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

    private static void structuredValues() {
        Project project = () -> "Structured YAML";
        String text = "a: [😄, {'name': demo}]";
        int sequence = text.indexOf('['), emoji = text.indexOf("😄");
        int mapping = text.indexOf('{'), nestedKey = text.indexOf("'name'");
        int nestedColon = text.indexOf(':', nestedKey), nestedValue = text.indexOf("demo");
        int mappingEnd = text.indexOf('}') + 1, end = text.length();
        var source = read("nested.yaml", text, new Object[][] {
            {0, 0, end, "document"},
            {1, 0, end, "block_node"},
            {2, 0, end, "block_mapping"},
            {3, 0, end, "block_mapping_pair"},
            {4, 0, 1, "flow_node"},
            {4, 1, 2, ":"},
            {4, sequence, end, "flow_node"},
            {7, sequence, end, "flow_sequence"},
            {8, emoji, emoji + 2, "flow_node"},
            {8, mapping, mappingEnd, "flow_node"},
            {10, mapping, mappingEnd, "flow_mapping"},
            {11, nestedKey, nestedValue + 4, "flow_pair"},
            {12, nestedKey, nestedKey + 6, "flow_node"},
            {12, nestedColon, nestedColon + 1, ":"},
            {12, nestedValue, nestedValue + 4, "flow_node"}
        });
        var editor = attach(source, project);
        var root = (YAMLMapping) ((YAMLFile) source).getDocuments().get(0).getTopLevelValue();
        var pair = root.getKeyValueByKey("a");
        assert pair.getParentMapping() == root && pair.getKey().getTextOffset() == 0;
        var list = (YAMLSequence) pair.getValue();
        assert list.getItems().size() == 2 && list.getItems().get(1).getItemIndex() == 1;
        var first = list.getItems().get(0).getValue();
        assert first.getTextOffset() == emoji && first.getTextLength() == 2;
        var entry = list.getItems().get(1).getKeysValues().iterator().next();
        assert entry.getKeyText().equals("name") && entry.getValueText().equals("demo");
        assert entry.getValue().getTextOffset() == nestedValue;

        var invalid = read("bad.yaml", "bad: ]", new Object[][] {{0, 5, 6, "ERROR"}, {0, 6, 6, "MISSING: scalar"}});
        var other = attach(invalid, project);
        assert ((PsiErrorElement) invalid.findElementAt(5)).getErrorDescription().equals("Invalid YAML syntax");
        assert ((PsiErrorElement) invalid.getLastChild()).getErrorDescription().equals("Missing scalar");
        entry.setValue(first);
        assert editor.getDocument().getText().equals(text.replace("demo", "😄"));
        assert !entry.isValid() && invalid.isValid() && other.getDocument().getText().equals("bad: ]");
        try {
            entry.getValue();
            throw new AssertionError("A replaced value must invalidate the previous snapshot");
        } catch (IllegalStateException expected) {}
    }

    private static void commentsAndScalars() {
        String text = "# heading\n'quote': 'two''s'";
        int start = text.indexOf('\n') + 1, colon = text.indexOf(':'), end = text.length();
        var source = read("config.yaml", text, new Object[][] {
                {0, 0, start - 1, "comment"},
                {0, start, end, "document"}, {2, start, end, "block_node"},
                {3, start, end, "block_mapping"}, {4, start, end, "block_mapping_pair"},
                {5, start, colon, "flow_node"}, {6, start, colon, "single_quote_scalar"},
                {5, colon, colon + 1, ":"},
                {5, colon + 2, end, "flow_node"}, {9, colon + 2, end, "single_quote_scalar"}});
        attach(source, () -> "Comment and scalar");
        var comments = new java.util.ArrayList<String>();
        assert !com.intellij.psi.util.PsiTreeUtil.processElements(source, PsiComment.class, comment -> {
            assert comment.getTokenType() == YAMLTokenTypes.COMMENT;
            assert com.intellij.psi.util.PsiUtilCore.getVirtualFile(comment) == source.getVirtualFile();
            comments.add(comment.getText());
            return false;
        });
        assert comments.equals(java.util.List.of("# heading"));
        var mapping = (YAMLMapping)((YAMLFile)source).getDocuments().get(0).getTopLevelValue();
        assert mapping.getKeyValueByKey("quote").getValue() instanceof YAMLQuotedText quoted
            && quoted.getTextValue().equals("two's");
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
