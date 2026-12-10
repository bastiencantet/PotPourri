import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.util.registry.Registry;
import com.intellij.openapi.util.registry.RegistryManager;
import com.intellij.openapi.util.registry.RegistryValue;
import java.util.MissingResourceException;

public final class RegistryCompatibilityTest {
    public static void main(String[] args) {
        var thread = Thread.currentThread();
        var originalLoader = thread.getContextClassLoader();
        var firstLoader = new ClassLoader(originalLoader) {};
        var secondLoader = new ClassLoader(originalLoader) {};
        ApplicationManager.bindService(firstLoader, "@registryKey:enabled", "true");
        ApplicationManager.bindService(secondLoader, "@registryKey:enabled", "false");
        ApplicationManager.bindService(firstLoader, "@registryKey:count", "7");
        ApplicationManager.bindService(firstLoader, "@registryKey:invalid", "invalid");
        ApplicationManager.bindService(firstLoader, "@registryKey:label", " local value ");
        ApplicationManager.bindService(firstLoader, "@registryKey:empty", "");
        try {
            thread.setContextClassLoader(firstLoader);
            var manager = RegistryManager.Companion.getInstance();
            check(RegistryManager.Companion.getInstanceAsync(null) == manager,
                    "The coroutine entry point returns the available manager");
            check(Registry.is("enabled") && Registry.Companion.is("enabled")
                    && manager.is("enabled"), "Single-argument boolean entry points read declarations");
            RegistryValue value = Registry.Companion.get("enabled");
            check(value.asBoolean() && manager.get("enabled").asBoolean() && Registry.get("enabled").asBoolean(),
                    "Typed registry values expose the declared flag");
            check(" local value ".equals(Registry.Companion.stringValue("label"))
                    && Registry.stringValue("empty").isEmpty(), "Strings preserve the declared value");
            check(manager.intValue("count") == 7 && manager.intValue("count", 1) == 7,
                    "Integer entry points read declarations");
            check(manager.intValue("invalid", 3) == 3 && manager.intValue("missing", 3) == 3,
                    "Integer fallback handles absent or malformed values");
            check(!Registry.is("missing") && !Registry.Companion.get("missing").asBoolean(),
                    "Undeclared boolean flags default to disabled");
            check(Registry.is("missing", true) && Registry.Companion.is("invalid", true),
                    "Explicit boolean fallback is respected");
            expectMissing(() -> Registry.Companion.stringValue("missing"));
            expectMissing(() -> manager.intValue("missing"));

            thread.setContextClassLoader(secondLoader);
            check(!Registry.Companion.is("enabled", true) && !manager.get("enabled").asBoolean(),
                    "A declaration in the current loader takes precedence over fallback");
            check(manager.intValue("count", 5) == 5, "Registry declarations stay in their loader");
        } finally {
            thread.setContextClassLoader(originalLoader);
            ApplicationManager.release(firstLoader);
            ApplicationManager.release(secondLoader);
        }
    }

    private static void expectMissing(Runnable operation) {
        try {
            operation.run();
        } catch (MissingResourceException missing) {
            check("missing".equals(missing.getKey()), "Missing error identifies the key");
            return;
        }
        throw new AssertionError("Expected a missing registry key");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
