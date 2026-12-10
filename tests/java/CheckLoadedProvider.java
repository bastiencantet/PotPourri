import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.ui.Messages;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

public final class CheckLoadedProvider extends AnAction {
    @Override public void actionPerformed(AnActionEvent event) {
        try (var input = getClass().getResourceAsStream("/fixture-provider-data.txt")) {
            if (input == null) throw new IllegalStateException("Fixture provider resource unavailable");
            Messages.showInfoMessage(new String(input.readAllBytes(), StandardCharsets.UTF_8), "Provider");
        } catch (IOException failure) {
            throw new java.io.UncheckedIOException(failure);
        }
    }
}
