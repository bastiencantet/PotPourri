package potpourri;

import com.intellij.execution.services.*;
import com.intellij.openapi.actionSystem.*;
import com.intellij.openapi.project.Project;
import java.awt.Container;
import java.io.*;
import java.util.List;
import javax.swing.*;

public final class ServiceToolbarTest {
    private static String last;
    private static int calls;
    private static final Project PROJECT = () -> "Example";

    public static final class Provider implements ServiceViewContributor<String> {
        public ServiceViewDescriptor getViewDescriptor(Project project) {
            return new SimpleServiceViewDescriptor("Root", null);
        }
        public List<String> getServices(Project project) { return List.of("A", "B", "Broken"); }
        public ServiceViewDescriptor getServiceDescriptor(Project project, String value) {
            return new SimpleServiceViewDescriptor(value, null) {
                public DataProvider getDataProvider() {
                    return name -> name.equals("fixture.extra") ? value : null;
                }
                public JComponent getContentComponent() { return new JLabel("Details " + value); }
                public ActionGroup getToolbarActions() {
                    if (value.equals("Broken")) {
                        return new ActionGroup() {
                            public AnAction[] getChildren(AnActionEvent event) {
                                throw new NoClassDefFoundError("fixture.missing.Toolbar");
                            }
                        };
                    }
                    return new DefaultActionGroup(new AnAction("Inspect") {
                        public void actionPerformed(AnActionEvent event) {
                            assert event.isFromActionToolbar() && !event.isFromContextMenu();
                            assert event.getProject() == PROJECT;
                            assert event.getData(PlatformDataKeys.TOOL_WINDOW_ID).equals("Services");
                            assert event.getData(PlatformDataKeys.SELECTED_ITEMS).length == 1;
                            assert event.getRequiredData(ServiceViewActionUtils.CONTRIBUTORS_KEY).contains(Provider.this);
                            assert value.equals(ServiceViewActionUtils.getTarget(event, String.class));
                            assert ServiceViewActionUtils.getTargets(event, String.class).equals(List.of(value));
                            assert event.getData(PlatformDataKeys.SELECTED_ITEM).equals(value);
                            assert event.getDataContext().getData("fixture.extra").equals(value);
                            last = value;
                            calls++;
                        }
                    });
                }
            };
        }
    }

    private static JButton find(Container parent, String label) {
        for (var child : parent.getComponents()) {
            if (child instanceof JButton button && label.equals(button.getText())) return button;
            if (child instanceof Container nested) {
                var found = find(nested, label);
                if (found != null) return found;
            }
        }
        return null;
    }

    public static void main(String[] args) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var bytes = new ByteArrayOutputStream();
            var host = new WindowHost("Services", PROJECT, new DataOutputStream(bytes));
            host.services = new String[]{Provider.class.getName()};
            host.frame(-1, ServicesWindow.class.getName());
            host.frame(1, null);
            host.frame(512 + 2, null);
            var first = find(host.getComponent(), "Inspect");
            assert first != null && calls == 0;
            host.frame(5, null);
            assert calls == 1 && "A".equals(last);
            first = find(host.getComponent(), "Inspect");
            host.frame(512 + 3, null);
            first.doClick(0);
            assert calls == 1;
            var second = find(host.getComponent(), "Inspect");
            host.frame(5, null);
            assert calls == 2 && "B".equals(last);
            second = find(host.getComponent(), "Inspect");
            host.frame(0, null);
            second.doClick(0);
            assert calls == 2 && find(host.getComponent(), "Inspect") == null;
            bytes.reset();
            host.frame(512 + 4, null);
            var text = bytes.toString(java.nio.charset.StandardCharsets.UTF_8);
            assert text.contains("fixture.missing.Toolbar") && text.contains("Details Broken");
            host.frame(512 + 2, null);
            assert find(host.getComponent(), "Inspect") != null && calls == 2;
            var picker = new AnActionEvent(DataContext.EMPTY_CONTEXT);
            assert !picker.isFromContextMenu() && !picker.isFromActionToolbar();
        });
    }
}
