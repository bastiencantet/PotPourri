import com.intellij.diff.DiffDialogHints;
import com.intellij.diff.DiffManager;
import com.intellij.diff.DiffRequestFactory;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.wm.ToolWindow;
import com.intellij.openapi.wm.ToolWindowFactory;
import com.intellij.testFramework.LightVirtualFile;
import javax.swing.JButton;
import javax.swing.JPanel;

public final class WindowComparison implements ToolWindowFactory {
    @Override public void createToolWindowContent(Project project, ToolWindow window) {
        var local = new LightVirtualFile("local.yaml", "state: draft\n");
        var cluster = new LightVirtualFile("cluster.yaml", "state: deployed\n");
        var panel = new JPanel();
        var compare = new JButton("Compare snapshots");
        compare.addActionListener(event -> {
            var request = DiffRequestFactory.getInstance().createFromFiles(project, local, cluster);
            DiffManager.getInstance().showDiff(project, request, DiffDialogHints.NON_MODAL);
        });
        panel.add(compare);
        var manager = window.getContentManager();
        manager.addContent(manager.getFactory().createContent(panel, "Fixture", false));
    }
}
