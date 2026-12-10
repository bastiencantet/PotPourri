import com.intellij.execution.services.ServiceEventListener;
import com.intellij.execution.services.ServiceViewContributor;
import com.intellij.execution.services.ServiceViewDescriptor;
import com.intellij.navigation.ItemPresentation;
import com.intellij.openapi.project.Project;
import java.util.List;
import javax.swing.*;

public final class EventServiceProvider implements ServiceViewContributor<String> {
    private volatile List<String> services = List.of("First");
    private int selections;
    private String selectedValue;

    public ServiceViewDescriptor getViewDescriptor(Project project) {
        return () -> () -> "Events";
    }

    public List<String> getServices(Project project) { return services; }

    public ServiceViewDescriptor getServiceDescriptor(Project project, String service) {
        if (service.equals("Second")) {
            return new ServiceViewDescriptor() {
                @Override public ItemPresentation getPresentation() { return () -> service; }
                @Override public void onNodeSelected(List<?> selection) {
                    if (!selection.equals(List.of(service))) throw new IllegalStateException("Incorrect service selection");
                    selectedValue = service;
                }
                @Override public JComponent getContentComponent() { return new JLabel("Selected service: " + selectedValue); }
            };
        }
        return new ServiceViewDescriptor() {
            @Override
            public ItemPresentation getPresentation() { return () -> service; }

            @Override
            public void onNodeSelected() { selections++; }

            @Override
            public JComponent getContentComponent() {
                var panel = new JPanel();
                panel.add(new JLabel("Selections: " + selections));
                panel.add(button(project, "Add second", List.of("First", "Second")));
                panel.add(button(project, "Remove first", List.of("Second")));
                return panel;
            }
        };
    }

    private JButton button(Project project, String label, List<String> replacement) {
        var button = new JButton(label);
        var publisher = project.getMessageBus().syncPublisher(ServiceEventListener.TOPIC);
        button.addActionListener(event -> SwingUtilities.invokeLater(() -> new Thread(() -> {
            services = replacement;
            publisher.handle(ServiceEventListener.ServiceEvent.createResetEvent(EventServiceProvider.class));
        }).start()));
        return button;
    }
}
