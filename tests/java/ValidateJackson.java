import java.nio.file.*;
import java.net.*;
public class ValidateJackson {
    private static Class<?> roundtrip(URLClassLoader loader) throws Exception {
        var cls = loader.loadClass("com.fasterxml.jackson.databind.ObjectMapper");
        var mapper = cls.getConstructor().newInstance();
        String json = "{\"message\":\"hello\",\"size\":3}";
        Object tree = cls.getMethod("readTree",String.class).invoke(mapper,json);
        String output = (String)cls.getMethod("writeValueAsString",Object.class).invoke(mapper,tree);
        if (!output.equals(json) || cls.getClassLoader() != loader) throw new AssertionError();
        return cls;
    }
    public static void main(String[] args) throws Exception {
        URL[] urls = new URL[args.length];
        for (int i = 0; i < args.length; i++) urls[i] = Path.of(args[i]).toUri().toURL();
        try (var a = new URLClassLoader(urls); var b = new URLClassLoader(urls)) {
            if (roundtrip(a) == roundtrip(b)) throw new AssertionError();
        }
        System.out.println("Two independent Jackson loaders completed a JSON round trip.");
    }
}
