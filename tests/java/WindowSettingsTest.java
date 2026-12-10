package potpourri;

import com.intellij.openapi.options.*;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.wm.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;

public final class WindowSettingsTest implements ToolWindowFactory {
    private static final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    private static boolean saved, reject, unsupported;
    private static int disposed;

    public void createToolWindowContent(Project project, ToolWindow window) {
        JButton open = new JButton("Edit");
        open.addActionListener(event -> ShowSettingsUtil.getInstance().showSettingsDialog(project, new Configurable() {
            final JCheckBox option = new JCheckBox("Enabled");
            public String getDisplayName() { return "Preferences"; }
            public JComponent createComponent() {
                return unsupported ? new JPasswordField("private") : option;
            }
            public void reset() { option.setSelected(saved); }
            public boolean isModified() { return saved != option.isSelected(); }
            public void apply() throws ConfigurationException {
                if (reject) throw new ConfigurationException("Try again");
                saved = option.isSelected();
            }
            public void disposeUIResources() { disposed++; }
        }));
        var manager = window.getContentManager();
        manager.addContent(manager.getFactory().createContent(open, "Project", false));
    }

    private static List<String> click(WindowHost host, int index) {
        bytes.reset();
        host.frame(index, WindowSettingsTest.class.getName());
        var in = new DataInputStream(new ByteArrayInputStream(bytes.toByteArray()));
        var rows = new ArrayList<String>();
        try {
            for (int kind; (kind = in.readUnsignedByte()) != 255;)
                rows.add(kind + ":" + new String(in.readNBytes(in.readInt()), StandardCharsets.UTF_8));
            return rows;
        } catch (IOException error) { throw new AssertionError(error); }
    }

    public static void main(String[] args) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var host = new WindowHost("Fixture", () -> "Example", new DataOutputStream(bytes));
            assert click(host, -1).contains("5:Edit");
            assert click(host, 0).equals(List.of("0:Preferences", "5:☐ Enabled", "5:Apply", "5:Cancel"));
            assert click(host, 0).contains("5:☑ Enabled");
            assert click(host, 2).contains("5:Edit");
            assert !saved && disposed == 1;
            assert click(host, 0).contains("5:☐ Enabled");
            click(host, 0);
            reject = true;
            assert click(host, 1).contains("1:Try again");
            assert !saved && disposed == 1;
            reject = false;
            assert click(host, 1).contains("5:Edit");
            assert saved && disposed == 2;
            assert click(host, 0).contains("5:☑ Enabled");
            click(host, 2);
            unsupported = true;
            var rows = click(host, 0);
            assert rows.contains("6:Apply") && !rows.toString().contains("private");
            host.closeSettings();
            host.closeSettings();
            assert disposed == 4;
        });
        System.out.println("Window settings lifecycle checks passed");
    }
}
