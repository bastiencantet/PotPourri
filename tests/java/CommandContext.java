import com.intellij.openapi.actionSystem.*;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.command.*;
import com.intellij.openapi.editor.*;
import com.intellij.openapi.editor.actionSystem.EditorWriteActionHandler;
import com.intellij.openapi.editor.actions.TextComponentEditorAction;
import com.intellij.openapi.project.Project;

public final class CommandContext extends TextComponentEditorAction {
    static final class State {
        private State() {}
    }

    static final class Bound {
        final Project owner;
        Bound(Project owner) { this.owner = owner; }
    }

    public CommandContext() {
        super(new EditorWriteActionHandler() {
            @Override public void executeWriteAction(Editor editor, Caret caret, DataContext context) {
                if (TextComponentEditorAction.getEditorFromContext(context) != editor)
                    throw new AssertionError("Wrong active editor");
                var project = editor.getProject();
                Project other = () -> project.getName();
                var app = ApplicationManager.getApplication();
                var state = project.getService(State.class);
                if (state == null || state != project.getService(State.class)
                        || state == other.getService(State.class) || state == app.getService(State.class))
                    throw new AssertionError("Inconsistent project service scope");
                if (project.getService(Bound.class).owner != project || other.getService(Bound.class).owner != other)
                    throw new AssertionError("Wrong project injected");

                var processor = CommandProcessor.getInstance();
                try {
                    processor.executeCommand(project, () -> { throw new IllegalArgumentException("Expected"); },
                        "Failed", null);
                    throw new AssertionError("Expected command failure");
                } catch (IllegalArgumentException expected) {}
                if (processor.isCommandInProgress()) throw new AssertionError("Failed command leaked");
                var group = new Object();
                processor.executeCommand(project, () -> {
                    var outer = processor.getCurrentCommand();
                    WriteCommandAction.runWriteCommandAction(project, "Nested", null, () -> {
                        if (outer == null || processor.getCurrentCommand() != outer
                                || processor.getCurrentCommandProject() != project
                                || processor.getCurrentCommandGroupId() != group
                                || !"Outer".equals(processor.getCurrentCommandName()))
                            throw new AssertionError("Nested command lost the outer scope");
                        editor.getDocument().insertString(0, "nested ");
                    });
                    editor.getDocument().insertString(0, "outer ");
                }, "Outer", group);
                if (processor.getCurrentCommand() != null) throw new AssertionError("Command leaked");
            }
        });
    }
}
