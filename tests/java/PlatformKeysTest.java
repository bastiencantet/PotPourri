package potpourri;

import com.intellij.ide.DataManager;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.actionSystem.CommonDataKeys;
import com.intellij.openapi.actionSystem.DataKey;
import com.intellij.openapi.actionSystem.DataSink;
import com.intellij.openapi.actionSystem.PlatformCoreDataKeys;
import com.intellij.openapi.actionSystem.PlatformDataKeys;
import com.intellij.openapi.actionSystem.UiDataProvider;
import com.intellij.openapi.project.Project;
import java.awt.Point;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

public final class PlatformKeysTest {
    public static void main(String[] args) throws Exception {
        check(DataKey.Companion.<java.awt.Component>create("contextComponent") == PlatformCoreDataKeys.CONTEXT_COMPONENT,
                "Kotlin and Java callers must share the same data key");
        check(PlatformDataKeys.class.getSuperclass() == PlatformCoreDataKeys.class, "Platform key hierarchy");
        check(PlatformCoreDataKeys.class.getSuperclass() == CommonDataKeys.class, "Core key hierarchy");
        key(PlatformCoreDataKeys.PROJECT_FILE_DIRECTORY, "context.ProjectFileDirectory");
        key(PlatformCoreDataKeys.PROJECT_CONTEXT, "context.Project");
        key(PlatformCoreDataKeys.FILE_EDITOR, "fileEditor");
        key(PlatformCoreDataKeys.CONTEXT_COMPONENT, "contextComponent");
        key(PlatformCoreDataKeys.IS_MODAL_CONTEXT, "isModalContext");
        key(PlatformCoreDataKeys.SELECTED_ITEM, "selectedItem");
        key(PlatformCoreDataKeys.SELECTED_ITEMS, "selectedItems");
        key(PlatformCoreDataKeys.PSI_ELEMENT_ARRAY, "psi.Element.array");
        key(PlatformDataKeys.COPY_PROVIDER, "copyProvider");
        key(PlatformDataKeys.DELETE_ELEMENT_PROVIDER, "deleteElementProvider");
        key(PlatformDataKeys.CONTENT_MANAGER, "contentManager");
        key(PlatformDataKeys.TOOL_WINDOW, "TOOL_WINDOW");
        key(PlatformDataKeys.TOOL_WINDOW_ID, "TOOL_WINDOW_ID");
        key(PlatformDataKeys.LAST_ACTIVE_FILE_EDITOR, "LAST_ACTIVE_FILE_EDITOR");
        key(PlatformDataKeys.MODALITY_STATE, "ModalityState");
        key(PlatformDataKeys.CONTEXT_MENU_POINT, "contextMenuPoint");

        Project project = () -> "Fixture";
        var file = new Snapshot("demo.txt", "alpha");
        var editor = new EditorSnapshot(file, project, "/example/demo.txt", new int[]{0}, new int[]{1}, 0, true);
        var action = new AnAction() {
            @Override
            public void actionPerformed(AnActionEvent event) {}
        };
        var event = AnActionEvent.createFromAnAction(action, null, "JzediActionPicker", editor);
        check(event.getData(PlatformDataKeys.EDITOR) == editor, "Editor should be available through inherited key");
        check(event.getData(PlatformCoreDataKeys.HOST_EDITOR) == editor, "Host editor should be available");
        check(event.getData(PlatformDataKeys.EDITOR_EVEN_IF_INACTIVE) == editor, "Inactive editor should be available");
        check(event.getData(PlatformDataKeys.PROJECT) == project, "Project should be available");
        check(event.getData(PlatformDataKeys.PSI_FILE) == file, "PSI file should be available");
        check(event.getData(PlatformDataKeys.CARET) == editor.getCaretModel().getPrimaryCaret(), "Caret should be available");
        check(event.getData(PlatformDataKeys.VIRTUAL_FILE) == editor.getVirtualFile(), "Virtual file should be available");
        check(event.getData(PlatformDataKeys.VIRTUAL_FILE_ARRAY)[0] == editor.getVirtualFile(), "Virtual file array should be available");
        check(event.getData(PlatformCoreDataKeys.FILE_EDITOR) == null, "An editor snapshot has no file editor UI");
        check(event.getData(PlatformDataKeys.CONTEXT_COMPONENT) == null, "An editor snapshot has no focused component");
        check(event.getData(PlatformDataKeys.SELECTED_ITEMS) == null, "An editor snapshot has no UI item selection");

        SwingUtilities.invokeAndWait(() -> {
            var panel = new Target();
            var context = DataManager.getInstance().getDataContext(panel);
            check(context.getData(PlatformCoreDataKeys.CONTEXT_COMPONENT) == panel, "UI provider should supply its component");
            check(new Point(3, 5).equals(context.getData(PlatformDataKeys.CONTEXT_MENU_POINT)), "UI provider should supply its menu point");
        });
    }

    private static final class Target extends JPanel implements UiDataProvider {
        @Override
        public void uiDataSnapshot(DataSink sink) {
            sink.set(PlatformDataKeys.CONTEXT_COMPONENT, this);
            sink.set(PlatformDataKeys.CONTEXT_MENU_POINT, new Point(3, 5));
        }
    }

    private static void key(DataKey<?> key, String name) {
        check(key.is(name) && key == DataKey.create(name), "Incorrect or noncanonical key: " + name);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
