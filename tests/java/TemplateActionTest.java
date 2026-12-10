import com.intellij.ide.IdeView;
import com.intellij.ide.actions.CreateFileFromTemplateAction;
import com.intellij.ide.actions.CreateFileFromTemplateDialog;
import com.intellij.ide.actions.NewFileActionWithCategory;
import com.intellij.openapi.actionSystem.ActionUpdateThread;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.actionSystem.CommonDataKeys;
import com.intellij.openapi.actionSystem.DataContext;
import com.intellij.openapi.actionSystem.LangDataKeys;
import com.intellij.openapi.project.Project;
import com.intellij.psi.PsiDirectory;
import com.intellij.psi.PsiElement;
import java.util.Map;

public final class TemplateActionTest {
    private static final Project PROJECT = () -> "Example";

    public static void main(String[] args) {
        check("IDEView".equals(LangDataKeys.IDE_VIEW.getName()), "The IDE view must use the platform data key");
        var action = new TemplateAction();
        check(action.getActionUpdateThread() == ActionUpdateThread.BGT, "Availability should use BGT");
        NewFileActionWithCategory categorized = action;
        check(categorized.getCategory().equals("Examples"), "The action should expose its category");
        check(!action.startInWriteAction(), "Template preparation should stay outside a write action");

        checkUnavailable(action, DataContext.EMPTY_CONTEXT);
        checkUnavailable(action, Map.of(CommonDataKeys.PROJECT.getName(), PROJECT)::get);
        checkUnavailable(action, Map.of(CommonDataKeys.PROJECT.getName(), PROJECT,
                LangDataKeys.IDE_VIEW.getName(), new EmptyView())::get);
        checkUnavailable(action, Map.of(LangDataKeys.IDE_VIEW.getName(), new EmptyView())::get);

        check(CreateFileFromTemplateAction.createFileFromTemplate("example.txt", null, null, null, false) == null,
                "Without a destination, no file should be returned");
        check(CreateFileFromTemplateAction.createFileFromTemplate("example.txt", null, null, null, false, Map.of()) == null,
                "The map overload should use the same destination guard");
        System.out.println("Template action compatibility checks passed");
    }

    private static void checkUnavailable(TemplateAction action, DataContext context) {
        var event = AnActionEvent.createFromAnAction(action, null, "TemplateActionTest", context);
        action.update(event);
        check(!event.getPresentation().isVisible() && !event.getPresentation().isEnabled(),
                "A selection without a directory should hide and disable the action");
        check(action.getTemplatePresentation().isEnabledAndVisible(), "Update should apply to the event only");
        action.actionPerformed(event);
    }

    private static final class EmptyView implements IdeView {
        @Override public PsiDirectory[] getDirectories() { return PsiDirectory.EMPTY_ARRAY; }
        @Override public PsiDirectory getOrChooseDirectory() { throw new AssertionError("Unexpected directory chooser"); }
        @Override public void selectElement(PsiElement element) { throw new AssertionError("Unexpected file selection"); }
    }

    private static final class TemplateAction extends CreateFileFromTemplateAction implements NewFileActionWithCategory {
        TemplateAction() { super(() -> "Template", () -> "Create file", null); }

        @Override public String getCategory() { return "Examples"; }
        @Override protected void buildDialog(Project project, PsiDirectory directory,
                                             CreateFileFromTemplateDialog.Builder builder) {
            throw new AssertionError("Unexpected template dialog");
        }
        @Override protected String getActionName(PsiDirectory directory, String newName, String templateName) {
            throw new AssertionError("Unexpected creation command");
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
