import com.intellij.ide.plugins.PluginManager;
import com.intellij.ide.plugins.PluginManagerCore;
import com.intellij.ide.util.PropertiesComponent;
import com.intellij.openapi.extensions.PluginId;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;

public final class PluginRegistryTest {
    private static URL descriptor(Path root, String id) throws Exception {
        Files.createDirectories(root.resolve("META-INF"));
        Files.writeString(root.resolve("META-INF/plugin.xml"),
            "<idea-plugin><id>" + id + "</id><name>Example</name><version>1.2</version></idea-plugin>");
        return root.toUri().toURL();
    }

    public static void main(String[] args) throws Exception {
        Path root = Path.of(args[0]);
        URL a = descriptor(root.resolve("first"), "a");
        URL b = descriptor(root.resolve("second"), "b");
        var thread = Thread.currentThread();
        var original = thread.getContextClassLoader();
        var first = PluginId.getId("a");
        var second = PluginId.getId("b");
        try (var both = new URLClassLoader(new URL[]{a, b}, null);
             var alone = new URLClassLoader(new URL[]{a}, null)) {
            thread.setContextClassLoader(both);
            assert PluginManagerCore.getPlugins().length == 2;
            assert PluginManager.isPluginInstalled(second) && PluginManagerCore.isPluginInstalled(second);
            var plugin = PluginManagerCore.getPlugin(first);
            assert plugin.getPluginId() == first && plugin.isEnabled();
            assert plugin.getVersion().equals("1.2") && plugin.getName().equals("Example");
            thread.setContextClassLoader(alone);
            assert PluginManager.isPluginInstalled(first);
            assert !PluginManager.isPluginInstalled(second) && !PluginManagerCore.isPluginInstalled(second);
            assert PluginManagerCore.getPlugin(second) == null;
            var previous = PluginManagerCore.getPlugin(first);
            PluginManagerCore.release(alone);
            assert PluginManagerCore.getPlugin(first) != previous;
            PluginManagerCore.release(alone);
            PluginManagerCore.release(both);
        } finally { thread.setContextClassLoader(original); }
        var properties = PropertiesComponent.getInstance();
        assert !properties.isTrueValue("flag");
        properties.setValue("flag", true);
        assert properties.isTrueValue("flag");
        properties.setValue("flag", false);
        assert !properties.isTrueValue("flag");
    }
}
