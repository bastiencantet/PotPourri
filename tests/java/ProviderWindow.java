import com.intellij.openapi.project.Project;
import com.intellij.openapi.wm.ToolWindow;
import com.intellij.openapi.wm.ToolWindowFactory;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import javax.swing.JLabel;

public final class ProviderWindow implements ToolWindowFactory {
    @Override public void createToolWindowContent(Project project, ToolWindow window) {
        try (var data = getClass().getResourceAsStream("/fixture-provider-data.txt")) {
            String version = data == null ? "Provider not staged"
                    : new String(data.readAllBytes(), StandardCharsets.UTF_8);
            var contents = window.getContentManager();
            contents.addContent(contents.getFactory().createContent(new JLabel(version), "Provider", false));
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }
}
