import com.intellij.openapi.actionSystem.*;
import com.intellij.openapi.application.ApplicationManager;

public final class DeferredEdits extends AnAction {
    @Override public void actionPerformed(AnActionEvent event) {
        var document = event.getRequiredData(CommonDataKeys.EDITOR).getDocument();
        boolean fail = document.getText().equals("fail");
        var app = ApplicationManager.getApplication();
        app.invokeLater(() -> {
            if (!app.isDispatchThread()) throw new AssertionError("Wrong callback thread");
            document.insertString(document.getTextLength(), "B");
            app.invokeLater(() -> {
                document.insertString(document.getTextLength(), "D");
                if (fail) throw new IllegalStateException("Deferred action failed");
            });
        });
        app.invokeLater(() -> document.insertString(document.getTextLength(), "C"));
        document.setText("A");
        event.getRequiredData(CommonDataKeys.EDITOR).getCaretModel().moveToOffset(1);
    }
}
