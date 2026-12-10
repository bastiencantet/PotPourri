import com.intellij.openapi.observable.properties.AtomicBooleanProperty;
import com.intellij.openapi.options.ConfigurationException;
import com.intellij.openapi.util.Disposer;
import com.intellij.ui.UserActivityWatcher;
import com.intellij.ui.dsl.builder.BuilderKt;
import com.intellij.ui.dsl.builder.ButtonKt;
import com.intellij.ui.dsl.builder.LabelPosition;
import java.util.concurrent.atomic.AtomicInteger;
import javax.swing.text.PlainDocument;
import com.intellij.openapi.options.ShowSettingsUtil;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.NamedConfigurable;
import java.awt.BorderLayout;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.*;

public class SettingsDialogTest {
    private static final Project PROJECT = () -> "Example";
    private static final ShowSettingsUtil SETTINGS = ShowSettingsUtil.getInstance();

    public static final class Page extends NamedConfigurable<String> {
        final JTextField field = new JTextField();
        String stored = "initial";
        String display = "Example settings";
        int reset, cancel, apply, dispose, created;

        public Page(Project project) {
            super(true, null);
            assert project == PROJECT;
        }

        public JComponent createOptionsPanel() { created++; return field; }
        public String getDisplayName() { return display; }
        public void setDisplayName(String value) { display = value; }
        public String getEditableObject() { return stored; }
        public String getBannerSlogan() { return "Test"; }
        public void reset() { reset++; field.setText(stored); }
        public void cancel() { cancel++; }
        public boolean isModified() { return isModified(field, stored); }
        public void apply() throws ConfigurationException {
            checkName(field.getText());
            apply++;
            stored = field.getText();
        }
        public void disposeUIResources() { dispose++; resetOptionsPanel(); }
    }

    public interface FeatureSettings extends com.intellij.openapi.options.Configurable {}

    public static final class BoundPage extends com.intellij.openapi.options.BoundConfigurable implements FeatureSettings {
        final JTextField field = new JTextField();
        String value = "original";

        public BoundPage(Project project) {
            super("Declared settings", null);
            assert project == PROJECT;
        }

        public com.intellij.openapi.ui.DialogPanel createPanel() {
            return com.intellij.ui.dsl.builder.BuilderKt.panel(panel -> {
                panel.group("Feature", true, group -> {
                    group.row("Value", row -> row.cell(field)
                            .onReset(() -> { field.setText(value); return null; })
                            .onApply(() -> { value = field.getText(); return null; })
                            .onIsModified(() -> !value.equals(field.getText())));
                    return null;
                });
                return null;
            });
        }
    }

    private static void declaredPage() throws Exception {
        var loader = Thread.currentThread().getContextClassLoader();
        com.intellij.openapi.application.ApplicationManager.bindService(loader,
                "@projectConfigurable:fixture.page", BoundPage.class.getName());
        var opened = new AtomicReference<BoundPage>();
        try (var host = ShowSettingsUtil.withHost((project, configurable, form) -> {
            assert project == PROJECT && configurable instanceof BoundPage;
            var page = (BoundPage) configurable;
            opened.set(page);
            assert page.field.getText().equals("original");
            page.field.setText("confirmed");
            assert page.isModified();
            return true;
        })) {
            SETTINGS.showSettingsDialog(PROJECT, FeatureSettings.class);
            assert opened.get().value.equals("confirmed");
            SETTINGS.showSettingsDialog(PROJECT, "fixture.page");
            assert opened.get().value.equals("confirmed");
        }
        try (var host = ShowSettingsUtil.withHost((project, configurable, form) -> {
            var page = (BoundPage) configurable;
            opened.set(page);
            page.field.setText("discarded");
            return false;
        })) {
            SETTINGS.showSettingsDialog(PROJECT, FeatureSettings.class);
            assert opened.get().value.equals("original");
        }
    }

    private static void masterDetails() throws Exception {
        var first = new Page(PROJECT);
        var second = new Page(PROJECT);
        first.display = "First";
        second.display = "Second";
        second.stored = "other";
        class Group extends com.intellij.openapi.ui.MasterDetailsComponent {
            @Override public String getDisplayName() { return "Group"; }
            @Override public void initUi() {
                addNode(new MyNode(first), myRoot);
                addNode(new MyNode(second), myRoot);
            }
            Object selected() { return getSelectedObject(); }
        }
        var group = new Group();
        try (var host = ShowSettingsUtil.withHost((project, configurable, form) -> {
            assert group.selected().equals("initial");
            assert first.created == 1 && second.created == 0;
            group.selectNodeInTree("Second");
            assert group.selected().equals("other") && second.created == 1;
            second.field.setText("discarded");
            return false;
        })) {
            assert !SETTINGS.editConfigurable(PROJECT, group);
        }
        assert second.stored.equals("other") && second.cancel == 1 && second.dispose == 1;
        try (var host = ShowSettingsUtil.withHost((project, configurable, form) -> {
            assert group.selected().equals("initial");
            group.selectNodeInTree("Second");
            assert second.field.getText().equals("other");
            second.field.setText("confirmed");
            group.selectNodeInTree("First");
            return true;
        })) {
            assert SETTINGS.editConfigurable(PROJECT, group);
        }
        assert first.apply == 0 && second.apply == 1 && second.stored.equals("confirmed");
    }

    private static void nestedEditor() throws Exception {
        class Editor extends com.intellij.openapi.options.SettingsEditor<StringBuilder> {
            final JTextField text = new JTextField();
            int disposed;

            @Override protected JComponent createEditor() { return text; }
            @Override protected void resetEditorFrom(StringBuilder settings) {
                text.setText(settings.toString());
                fireEditorStateChanged();
            }
            @Override protected void applyEditorTo(StringBuilder settings) {
                settings.replace(0, settings.length(), text.getText());
            }
            @Override protected void disposeEditor() { disposed++; }
            void change(String next) { text.setText(next); fireEditorStateChanged(); }
        }
        var editor = new Editor();
        var model = new StringBuilder("initial");
        var events = new java.util.concurrent.atomic.AtomicInteger();
        editor.addSettingsEditorListener(owner -> {
            assert owner == editor;
            events.incrementAndGet();
        });
        editor.resetFrom(model);
        assert events.get() == 0 && editor.getComponent() == editor.text;
        editor.change("accepted");
        assert events.get() == 1 && model.toString().equals("initial");
        editor.applyTo(model);
        editor.dispose();
        editor.dispose();
        assert editor.disposed == 1 && model.toString().equals("accepted");
    }

    private static void run() throws Exception {
        assert !com.intellij.openapi.options.Configurable.isFieldModified(new JTextField(" 12 "), 12);
        assert !com.intellij.openapi.options.Configurable.isFieldModified(new JTextField("invalid"), 12);
        assert com.intellij.openapi.options.Configurable.isFieldModified(new JTextField(" 14 "), 12);
        Page page = new Page(PROJECT);
        try (var host = ShowSettingsUtil.withHost((project, configurable, form) -> {
            assert project == PROJECT && configurable == page;
            assert page.field.getText().equals("edited");
            assert form == page.createComponent() && page.created == 1;
            return true;
        })) {
            assert SETTINGS.editConfigurable(PROJECT, page, () -> page.field.setText("edited"));
        }
        assert page.stored.equals("edited") && page.reset == 1 && page.apply == 1 && page.dispose == 1;
        try (var host = ShowSettingsUtil.withHost((project, configurable, form) -> false)) {
            assert !SETTINGS.editConfigurable(PROJECT, page, p -> p.field.setText("discarded"));
        }
        assert page.stored.equals("edited") && page.cancel == 1 && page.dispose == 2;
        try (var host = ShowSettingsUtil.withHost((project, configurable, form) -> true)) {
            assert SETTINGS.editConfigurable(PROJECT, page);
            assert page.apply == 1 && page.dispose == 3;
            SETTINGS.showSettingsDialog(PROJECT, Page.class, p -> {
                assert p.reset == 1;
                p.field.setText("selected");
            });
        }
        AtomicReference<ShowSettingsUtil.Session> window = new AtomicReference<>();
        try (var host = ShowSettingsUtil.withWindowHost(window::set)) {
            assert !SETTINGS.editConfigurable(PROJECT, page);
        }
        var session = window.get();
        assert session.title().equals(page.display) && !session.isClosed();
        var header = (JPanel)((BorderLayout)session.form().getLayout()).getLayoutComponent(BorderLayout.NORTH);
        var name = (JTextField)((BorderLayout)header.getLayout()).getLayoutComponent(BorderLayout.CENTER);
        name.setText("Updated");
        assert page.display.equals("Updated");
        page.setDisplayName("Replaced");
        page.updateName();
        assert name.getText().equals("Replaced");
        page.field.setText("");
        try {
            session.apply();
            throw new AssertionError("Invalid form was accepted");
        } catch (ConfigurationException expected) {
            assert !session.isClosed() && page.dispose == 3 && page.stored.equals("edited");
        }
        page.field.setText("accepted");
        session.apply();
        session.cancel();
        assert session.isClosed() && page.dispose == 4 && page.apply == 2 && page.stored.equals("accepted");
        try (var host = ShowSettingsUtil.withWindowHost(window::set)) {
            SETTINGS.showSettingsDialog(PROJECT, page);
        }
        page.field.setText("discarded");
        window.get().cancel();
        window.get().cancel();
        assert page.cancel == 2 && page.dispose == 5 && page.stored.equals("accepted");
        try {
            SETTINGS.editConfigurable(PROJECT, page);
            throw new AssertionError("Missing dialog host was accepted");
        } catch (IllegalStateException expected) {
            assert expected.getMessage().contains("Dialog unavailable");
            assert page.cancel == 3 && page.dispose == 6;
        }
    }

    private static void settingsControlActivity() throws Exception {
        var property = new AtomicBooleanProperty(false);
        var button = new JCheckBox();
        var changes = new AtomicInteger();
        var form = BuilderKt.panel(panel -> panel.panel(nested -> nested.row("Nested", row ->
                ButtonKt.bindSelected(row.cell(button).label("Enabled", LabelPosition.TOP)
                        .onChanged(control -> changes.incrementAndGet()), property))));
        assert !button.isSelected();
        button.doClick(0);
        assert button.isSelected() && property.get() && changes.get() == 1;
        property.set(false);
        assert !button.isSelected() && changes.get() == 2;
        var wrapper = button.getParent();
        assert wrapper.getLayout() instanceof BorderLayout;
        var label = (JLabel)((BorderLayout)wrapper.getLayout()).getLayoutComponent(BorderLayout.NORTH);
        assert label.getLabelFor() == button && label.getText().equals("Enabled");
        button.setVisible(false);
        assert !wrapper.isVisible();
        assert SwingUtilities.isDescendingFrom(button, form);

        var first = new JRadioButton("First", true);
        var second = new JRadioButton("Second");
        var independent = new JRadioButton("Other", true);
        BuilderKt.panel(panel -> {
            panel.buttonsGroup("Connection", true, group -> {
                group.row("Choice", row -> row.cell(first));
                group.indent(nested -> nested.row("Alternative", row -> row.cell(second)));
                return null;
            });
            panel.buttonsGroup(null, false, group -> group.row("Independent", row -> row.cell(independent)));
            return null;
        });
        second.doClick(0);
        assert !first.isSelected() && second.isSelected() && independent.isSelected();

        var choices = new com.intellij.ui.CollectionComboBoxModel<String>();
        var combo = new JComboBox<>(choices);
        choices.add("first option");
        assert combo.getItemCount() == 1 && choices.getSelected() == null;
        combo.setSelectedIndex(0);
        assert choices.getSelected().equals("first option");
        choices.removeAll();
        assert combo.getItemCount() == 0;

        var watcher = new UserActivityWatcher();
        var scope = Disposer.newDisposable();
        var container = new JPanel();
        var field = new JTextField();
        var notifications = new AtomicInteger();
        watcher.register(container);
        watcher.addUserActivityListener(notifications::incrementAndGet, scope);
        container.add(field);
        field.setText("changed");
        assert notifications.get() == 1;
        var oldDocument = field.getDocument();
        field.setDocument(new PlainDocument());
        int before = notifications.get();
        oldDocument.insertString(0, "discarded", null);
        assert notifications.get() == before;
        field.setText("new document");
        assert notifications.get() == before + 1;
        Disposer.dispose(scope);
        field.setText("after disposal");
        assert notifications.get() == before + 1;
    }

    public static void main(String[] args) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            try { run(); declaredPage(); masterDetails(); nestedEditor(); settingsControlActivity(); }
            catch (Exception failure) { throw new AssertionError(failure); }
        });
        System.out.println("Settings dialog lifecycle checks passed");
    }
}
