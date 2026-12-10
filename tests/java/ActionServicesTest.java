import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.actionSystem.DataContext;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.components.ComponentManager;
import com.intellij.openapi.project.DumbAware;
import com.intellij.openapi.project.DumbAwareAction;
import com.intellij.openapi.project.Project;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import javax.swing.Icon;
import javax.swing.ImageIcon;

public final class ActionServicesTest {
    public static void main(String[] args) {
        checkConstructors();
        checkServiceLookup();
        System.out.println("Action and service compatibility checks passed");
    }

    private static void checkConstructors() {
        var label = new AtomicReference<>("Initial");
        var descriptionReads = new AtomicInteger();
        Supplier<String> description = () -> {
            descriptionReads.incrementAndGet();
            return label.get() + " description";
        };
        var icon = new ImageIcon();
        var textOnly = new FixtureAction(label::get);
        var textAndIcon = new FixtureAction(label::get, icon);
        var textAndDescription = new FixtureAction(label::get, description);
        var withIcon = new FixtureAction(label::get, description, icon);
        var event = AnActionEvent.createFromAnAction(withIcon, null, "ActionServicesTest", DataContext.EMPTY_CONTEXT);

        check(withIcon instanceof DumbAware, "Actions should retain the dumb-aware marker");
        check(descriptionReads.get() == 0, "Constructor and event creation should leave descriptions lazy");
        label.set("Updated");
        check("Updated".equals(textOnly.getTemplatePresentation().getText()), "Text should stay dynamic");
        check(textAndIcon.getTemplatePresentation().getIcon() == icon, "Icon constructor should retain the icon");
        check("Updated description".equals(textAndDescription.getTemplatePresentation().getDescription())
                && textAndDescription.getTemplatePresentation().getIcon() == null,
                "Description constructor should retain its supplier");
        check("Updated".equals(event.getPresentation().getText())
                && "Updated description".equals(event.getPresentation().getDescription())
                && event.getPresentation().getIcon() == icon, "Event should inherit the dynamic metadata and icon");
        label.set("Changed again");
        check("Changed again description".equals(event.getPresentation().getDescription()),
                "Event description should use the current value");
    }

    private static void checkServiceLookup() {
        var thread = Thread.currentThread();
        var previousLoader = thread.getContextClassLoader();
        var loader = new ClassLoader(previousLoader) {};
        thread.setContextClassLoader(loader);
        try {
            ApplicationManager.bindService(loader, "@applicationService:" + Contract.class.getName(),
                    GlobalService.class.getName());
            ApplicationManager.bindService(loader, "@projectService:" + Contract.class.getName(),
                    ProjectService.class.getName());
            ComponentManager app = ApplicationManager.getApplication();
            Project firstProject = () -> "Example";
            Project secondProject = () -> "Example";
            ComponentManager first = firstProject;
            ComponentManager second = secondProject;

            check(app.getServiceIfCreated(Contract.class) == null && first.getServiceIfCreated(Contract.class) == null,
                    "Registered but uninitialized services should be absent");
            check(first.getServiceIfCreated(ProjectService.class) == null
                    && app.getServiceIfCreated(GlobalService.class) == null,
                    "Looking up a concrete type should not create an implicit service");
            check(GlobalService.creations == 0 && ProjectService.creations == 0, "Lookup should not invoke constructors");
            check(first.getServiceIfCreated(Unregistered.class) == null
                    && app.getServiceIfCreated(Unregistered.class) == null, "An absent service should remain absent");

            Contract local = first.getService(Contract.class);
            check(local instanceof ProjectService projectService && projectService.project == firstProject
                    && projectService.observedDuringConstruction == null, "A lookup should not expose an in-progress service");
            check(first.getServiceIfCreated(Contract.class) == local, "Lookup should return the cached project service");
            check(second.getServiceIfCreated(Contract.class) == null && app.getServiceIfCreated(Contract.class) == null,
                    "Other scopes should remain uninitialized");

            Contract global = app.getService(Contract.class);
            check(global instanceof GlobalService && app.getServiceIfCreated(Contract.class) == global,
                    "Lookup should return the cached application service");
            check(second.getServiceIfCreated(Contract.class) == null, "Application service should stay in its own scope");
            check(GlobalService.creations == 1 && ProjectService.creations == 1, "Each requested service should be built once");

            ApplicationManager.release(loader);
            check(first.getServiceIfCreated(Contract.class) == null && app.getServiceIfCreated(Contract.class) == null,
                    "Release should clear the cached services");
        } finally {
            ApplicationManager.release(loader);
            thread.setContextClassLoader(previousLoader);
        }
    }

    private static final class FixtureAction extends DumbAwareAction {
        FixtureAction(Supplier<String> text) { super(text); }
        FixtureAction(Supplier<String> text, Icon icon) { super(text, icon); }
        FixtureAction(Supplier<String> text, Supplier<String> description) { super(text, description); }
        FixtureAction(Supplier<String> text, Supplier<String> description, Icon icon) { super(text, description, icon); }

        @Override public void actionPerformed(AnActionEvent event) {}
    }

    private interface Contract {}
    private interface Unregistered {}

    private static final class GlobalService implements Contract {
        static int creations;
        GlobalService() { creations++; }
    }

    private static final class ProjectService implements Contract {
        static int creations;
        final Project project;
        final Contract observedDuringConstruction;

        ProjectService(Project project) {
            creations++;
            this.project = project;
            observedDuringConstruction = project.getServiceIfCreated(Contract.class);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
