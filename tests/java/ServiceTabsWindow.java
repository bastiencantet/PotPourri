import com.intellij.execution.services.ServiceViewUIUtils;
import com.intellij.openapi.util.Disposer;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.wm.ToolWindow;
import com.intellij.openapi.wm.ToolWindowFactory;
import com.intellij.ui.content.ContentManagerEvent;
import com.intellij.ui.content.ContentManagerListener;
import com.intellij.ui.content.impl.ContentManagerImpl;
import javax.swing.JLabel;
import javax.swing.JPanel;

public final class ServiceTabsWindow implements ToolWindowFactory {
    public void createToolWindowContent(Project project, ToolWindow window) {
        var owner = window.getContentManager();
        var tabs = new ContentManagerImpl(ServiceViewUIUtils.getServicesAlignedTabbedPaneContentUI(), true, project);
        Disposer.register(owner, tabs);
        var summary = tabs.getFactory().createContent(new JLabel("Summary body"), "Summary", false);
        var details = tabs.getFactory().createContent(new JLabel("Waiting for selection"), "Details", false);
        summary.setCloseable(false);
        var events = new JLabel();
        Disposer.register(details, () -> events.setText(events.getText() + " / disposed"));
        tabs.addContentManagerListener(new ContentManagerListener() {
            @Override
            public void selectionChanged(ContentManagerEvent event) {
                if (event.getOperation() == ContentManagerEvent.ContentOperation.add
                        && event.getContent() == details) {
                    if (event.getIndex() != 1 || !tabs.isSelected(details)) {
                        throw new AssertionError("Invalid details selection event");
                    }
                    details.setComponent(new JLabel("Loaded details"));
                }
            }

            @Override
            public void contentRemoved(ContentManagerEvent event) {
                events.setText("Removed " + event.getContent().getDisplayName() + " at " + event.getIndex());
            }
        });
        tabs.addContent(summary);
        tabs.addContent(details, 1);
        var panel = new JPanel();
        panel.add(events);
        panel.add(tabs.getComponent());
        owner.addContent(owner.getFactory().createContent(panel, "Services fixture", false));
    }
}
