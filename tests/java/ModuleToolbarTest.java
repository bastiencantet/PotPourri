import com.intellij.openapi.actionSystem.*;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;

public final class ModuleToolbarTest {
    public static final class Item extends AnAction {
        @Override public void actionPerformed(AnActionEvent event) {}
    }

    public static void main(String[] args) {
        var resources = Map.of(
            "META-INF/plugin.xml", """
                <idea-plugin><id>example</id>
                  <content><module name="local"/><module name="frontend"/>
                    <module name="embedded"><![CDATA[<idea-plugin><actions>
                      <group id="Embedded"/></actions></idea-plugin>]]></module>
                  </content>
                  <actions><group id="Main" text="Original"/></actions>
                </idea-plugin>""",
            "messages/Example.properties", "action.Inspect.text=Inspect service\naction.Inspect.description=View details",
            "local.xml", """
                <idea-plugin><resource-bundle>messages.Example</resource-bundle><actions>
                  <group id="Main" text="Duplicate"/>
                  <group id="Toolbar" class="com.intellij.ide.actions.NonTrivialActionGroup">
                    <separator/><reference ref="Inspect"/>
                  </group>
                  <action id="Inspect" class="ModuleToolbarTest$Item"/>
                </actions></idea-plugin>""",
            "frontend.xml", """
                <idea-plugin><dependencies><module name="intellij.platform.frontend"/></dependencies>
                  <actions><group id="Excluded"/></actions></idea-plugin>""");
        var manager = new ActionManager() {};
        manager.attachWindowLoader(new ClassLoader(ModuleToolbarTest.class.getClassLoader()) {
            @Override public InputStream getResourceAsStream(String name) {
                String value = resources.get(name);
                return value == null ? null : new ByteArrayInputStream(value.getBytes(StandardCharsets.UTF_8));
            }
        });
        assert manager.getAction("Excluded") == null;
        assert manager.getAction("Embedded") != null;
        assert manager.getAction("Main").getTemplatePresentation().getText().equals("Original");
        var group = (DefaultActionGroup)manager.getAction("Toolbar");
        assert manager.getAction("Inspect").getTemplatePresentation().getText().equals("Inspect service");
        assert manager.getAction("Inspect").getTemplatePresentation().getDescription().equals("View details");
        var event = new AnActionEvent(DataContext.EMPTY_CONTEXT);
        group.update(event);
        assert event.getPresentation().isEnabledAndVisible();
        group.remove(manager.getAction("Inspect"));
        group.update(event);
        assert !event.getPresentation().isVisible();
    }
}
