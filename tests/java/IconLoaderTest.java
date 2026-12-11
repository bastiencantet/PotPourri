import com.intellij.openapi.util.IconLoader;
import java.awt.image.BufferedImage;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import javax.swing.Icon;

public final class IconLoaderTest {
    private static int pixel(Icon icon, int x, int y) {
        var image = new BufferedImage(icon.getIconWidth(), icon.getIconHeight(), BufferedImage.TYPE_INT_ARGB);
        var graphics = image.createGraphics();
        try { icon.paintIcon(null, graphics, 0, 0); }
        finally { graphics.dispose(); }
        return image.getRGB(x, y);
    }

    public static void main(String[] args) throws Exception {
        var directory = Files.createDirectory(Path.of(args[0]).resolve("icon-fixture"));
        var picture = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
        picture.setRGB(0, 0, 0xff00ff00);
        var external = directory.resolve("external.png");
        ImageIO.write(picture, "png", external.toFile());
        Files.writeString(directory.resolve("verified.svg"), """
                <svg xmlns="http://www.w3.org/2000/svg" width="12" height="8">
                  <rect x="1" y="1" width="4" height="4" fill="#ff0000" />
                  <image x="6" y="1" width="4" height="4" href="%s" />
                </svg>
                """.formatted(external.toUri()));
        Files.writeString(directory.resolve("oversized.svg"), """
                <svg xmlns="http://www.w3.org/2000/svg" width="513" height="1" />
                """);
        try (var loader = new URLClassLoader(new URL[] {directory.toUri().toURL()}, null)) {
            var png = IconLoader.getIcon("/external.png", loader);
            assert pixel(png, 0, 0) == 0xff00ff00;
            var svg = IconLoader.getIcon("/verified.svg", loader);
            assert svg.getIconWidth() == 12 && svg.getIconHeight() == 8;
            assert pixel(svg, 3, 3) == 0xffff0000;
            assert pixel(svg, 8, 3) == 0;
            assert IconLoader.findIcon("/oversized.svg", loader) == null;
        }
        System.out.println("SVG icon pixels, resource isolation and size limit checked");
    }
}
