import com.intellij.execution.impl.ConsoleViewImpl;
import com.intellij.execution.ui.ConsoleViewContentType;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.Disposer;
import com.intellij.openapi.wm.ToolWindow;
import com.intellij.openapi.wm.ToolWindowFactory;
import javax.swing.*;

public final class ConsoleWindow implements ToolWindowFactory {
    @Override public void createToolWindowContent(Project project, ToolWindow window) {
        var console = new ConsoleViewImpl(project, true);
        var panel = new JPanel();
        var print = new JButton("Print");
        print.addActionListener(ignored -> new Thread(() ->
            console.print("output from " + project.getName(), ConsoleViewContentType.NORMAL_OUTPUT)).start());
        var clear = new JButton("Clear");
        clear.addActionListener(ignored -> console.clear());
        panel.add(print);
        panel.add(clear);
        panel.add(console.getComponent());
        var manager = window.getContentManager();
        Disposer.register(manager, console);
        manager.addContent(manager.getFactory().createContent(panel, "Console", false));
    }
}
