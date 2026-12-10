import com.intellij.ide.plugins.PluginManager;
import com.intellij.openapi.actionSystem.*;
import com.intellij.openapi.extensions.ExtensionPointName;
import com.intellij.openapi.extensions.PluginId;

public final class BoundAction extends AnAction {
    public static final class Provider {}
    public static final class Server extends com.intellij.remoteServer.ServerType<com.intellij.remoteServer.configuration.ServerConfiguration> {
        public Server() { super("example"); }
        public String getPresentableName() { return "Example"; }
        public com.intellij.remoteServer.configuration.ServerConfiguration createDefaultConfiguration() {
            throw new AssertionError("Server registration must not configure a connection");
        }
    }
    private static final Object PROVIDER = ExtensionPointName.create("demo.provider").getExtensionList().get(0);
    @Override public void actionPerformed(AnActionEvent event) {
        if (!(PROVIDER instanceof Provider) || !PluginManager.isPluginInstalled(PluginId.getId("demo.bound")))
            throw new AssertionError("Action did not receive plugin metadata");
        var servers = com.intellij.remoteServer.ServerType.EP_NAME.getExtensionList();
        if (servers.size() != 1 || !(servers.get(0) instanceof Server))
            throw new AssertionError("Missing server type");
        event.getRequiredData(CommonDataKeys.EDITOR).getSelectionModel().selectLineAtCaret();
    }
}
