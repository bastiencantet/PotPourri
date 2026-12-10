import com.intellij.openapi.actionSystem.*;
import com.intellij.openapi.ui.Messages;
import com.intellij.openapi.util.JDOMUtil;
import com.intellij.serialization.SerializationException;
import com.intellij.util.xmlb.*;
import org.jdom.*;

public final class SettingsRoundTrip extends AnAction {
    public enum Order { ASCENDING, DESCENDING }

    public static final class Settings {
        public int count = 7;
        public transient int scratch;
        public String optional = "initial";
        private boolean enabled;
        private Order order;
        private String pattern;
        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean enabled) { this.enabled = enabled; }
        public Order getOrder() { return order; }
        public void setOrder(Order order) { this.order = order; }
        public String getPattern() { return pattern; }
        public void setPattern(String pattern) { this.pattern = pattern; }
    }

    private static void check(Settings settings) {
        if (settings.count != 12 || !settings.isEnabled() || settings.getOrder() != Order.DESCENDING
                || !"a&b<\"😀>\r\n\t".equals(settings.getPattern()) || settings.optional != null
                || settings.scratch != 0) throw new AssertionError("Settings changed");
    }

    @Override public void actionPerformed(AnActionEvent event) {
        try {
            var original = new Settings();
            original.count = 12;
            original.scratch = 8;
            original.optional = null;
            original.setEnabled(true);
            original.setOrder(Order.DESCENDING);
            original.setPattern("a&b<\"😀>\r\n\t");
            var serialized = JDOMUtil.write(XmlSerializer.serialize(original));
            if (!serialized.contains("&amp;") || serialized.contains("scratch"))
                throw new AssertionError("Invalid serialization");
            var restored = XmlSerializer.deserialize(JDOMUtil.load(serialized), Settings.class);
            check(restored);
            var copy = new Settings();
            XmlSerializerUtil.copyBean(restored, copy);
            check(copy);
            var input = JDOMUtil.load("<Settings><option name='count' value='99'/><option name='order' value='UNKNOWN'/></Settings>");
            try {
                XmlSerializer.deserializeInto(copy, input);
                throw new AssertionError("Invalid enum accepted");
            } catch (SerializationException expected) { check(copy); }
            for (var invalid : new String[]{"<Settings>", "<Settings>unsupported text</Settings>",
                    "<!DOCTYPE Settings><Settings/>", "<x>".repeat(33) + "</x>".repeat(33)}) {
                try {
                    JDOMUtil.load(invalid);
                    throw new AssertionError("Malformed or unsupported input accepted");
                } catch (JDOMException expected) {}
            }
            Messages.showInfoMessage("Settings restored", "XML");
        } catch (JDOMException failure) {
            throw new IllegalStateException(failure);
        }
    }
}
