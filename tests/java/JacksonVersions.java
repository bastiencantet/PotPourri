import java.net.*;
import java.nio.file.*;

public final class JacksonVersions {
    private static URLClassLoader open(String file) throws Exception {
        return new URLClassLoader(new URL[]{Path.of(file).toUri().toURL()}, ClassLoader.getPlatformClassLoader());
    }
    private static String check(ClassLoader loader, String expected) throws Exception {
        var type = loader.loadClass("com.fasterxml.jackson.core.JsonFactory");
        if (type.getClassLoader() != loader) throw new AssertionError("Wrong supplying loader");
        Object factory = type.getConstructor().newInstance();
        String actual = type.getMethod("version").invoke(factory).toString();
        if (!expected.equals(actual)) throw new AssertionError(actual);
        try (AutoCloseable parser = (AutoCloseable) type.getMethod("createParser", String.class)
                .invoke(factory, "{\"x\":42}")) {
            Class<?> parserType = loader.loadClass("com.fasterxml.jackson.core.JsonParser");
            var next = parserType.getMethod("nextToken");
            for (String token : new String[]{"START_OBJECT", "FIELD_NAME", "VALUE_NUMBER_INT"}) {
                if (!token.equals(next.invoke(parser).toString())) throw new AssertionError(token);
            }
            if (!Integer.valueOf(42).equals(parserType.getMethod("getIntValue").invoke(parser)))
                throw new AssertionError("Wrong JSON value");
        }
        return actual;
    }
    public static void main(String[] args) throws Exception {
        try (var first = open(args[0]); var second = open(args[1])) {
            System.out.println(check(first, "2.16.0") + " and " + check(second, "2.23.0"));
            if (first.loadClass("com.fasterxml.jackson.core.JsonFactory")
                    == second.loadClass("com.fasterxml.jackson.core.JsonFactory"))
                throw new AssertionError("Shared class identity");
            first.close();
            check(second, "2.23.0");
        }
    }
}
