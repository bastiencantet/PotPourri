use potpourri::contributions::{Item, inspect};
use std::io::{Cursor, Write};
use zip::{ZipWriter, write::FileOptions};

fn archive(entries: &[(&str, &[u8])]) -> Vec<u8> {
    let mut z = ZipWriter::new(Cursor::new(Vec::new()));
    for (name, data) in entries {
        z.start_file(*name, FileOptions::default()).unwrap();
        z.write_all(data).unwrap();
    }
    z.finish().unwrap().into_inner()
}
#[test]
fn unrecognized_plugin_follows_module_references_and_translations() {
    let root=archive(&[("META-INF/plugin.xml",br#"<idea-plugin><id>example.random</id><content><module name="sample.core"/></content></idea-plugin>"#)]);
    let actions=archive(&[("sample.core.xml",br#"<idea-plugin><actions>
        <group id="Demo" popup="true"><add-to-group group-id="ToolsMenu.Services"/><reference ref="Click"/></group>
        <action id="Click" class="demo.Click"/>
        </actions></idea-plugin>"#),("messages/ExampleBundle.properties",br"group.Demo.text=My Service
action.Click.text=Show\u2026")]);
    let bundle = archive(&[
        ("sample/lib/main.jar", &root),
        ("sample/lib/modules/sample.jar", &actions),
    ]);
    let mut file = tempfile::NamedTempFile::new().unwrap();
    file.write_all(&bundle).unwrap();
    let result = inspect(file.path()).unwrap();
    let Item::Group(name, items) = &result.menus["ToolsMenu.Services"][0] else {
        panic!()
    };
    assert_eq!(name, "My Service");
    assert!(
        matches!(&items[0],Item::Action{label,class,..} if label=="Show…" && class=="demo.Click")
    );
}
#[test]
fn rejects_multiple_plugin_roots() {
    let root = archive(&[("META-INF/plugin.xml", b"<idea-plugin/>")]);
    let mut file = tempfile::NamedTempFile::new().unwrap();
    file.write_all(&archive(&[("lib/a.jar", &root), ("lib/b.jar", &root)]))
        .unwrap();
    assert!(inspect(file.path()).is_err());
}

#[test]
fn services_respect_namespaces_and_order_named_extensions() {
    let bundle = archive(&[(
        "META-INF/plugin.xml",
        br#"<idea-plugin>
      <id>org.sample.inventory</id><name>Inventory</name>
      <extensionPoints><extensionPoint qualifiedName="org.sample.item"/></extensionPoints>
      <extensions defaultExtensionNs="com.intellij">
        <remoteServer.type implementation="sample.Engine"/>
        <advancedSetting id="sample.width" default="12"/>
        <registryKey key="sample.visible" defaultValue="true"/>
        <applicationService serviceInterface="sample.EngineApi" serviceImplementation="sample.EngineImpl" testServiceImplementation="ignored.Test"/>
        <projectService serviceInterface="sample.EngineApi" serviceImplementation="sample.LocalImpl"/>
        <projectService serviceInterface="sample.EngineApi" serviceImplementation="sample.LocalImpl"/>
        <serviceViewContributor implementation="sample.List"/>
        <serviceViewContributor implementation="sample.List"/>
      </extensions>
      <extensions defaultExtensionNs="org.sample">
        <serviceViewContributor implementation="unrelated.Class"/>
        <applicationService serviceInterface="unrelated.Api" serviceImplementation="ignored.Type"/>
        <item implementation="sample.Second" order="last"/>
        <item implementation="sample.First" order="first"/>
      </extensions>
    </idea-plugin>"#,
    )]);
    let mut file = tempfile::NamedTempFile::new().unwrap();
    file.write_all(&bundle).unwrap();
    let result = inspect(file.path()).unwrap();
    assert_eq!(result.windows.len(), 1);
    let spec = &result.windows[0];
    assert_eq!(spec.id, "Services · Inventory");
    assert_eq!(spec.services, ["sample.List"]);
    assert_eq!(spec.servers, ["sample.Engine"]);
    assert_eq!(
        spec.extensions,
        vec![
            ("org.sample.item".into(), "sample.First".into()),
            ("org.sample.item".into(), "sample.Second".into()),
            ("@advancedSetting:sample.width".into(), "12".into()),
            (
                "@applicationService:sample.EngineApi".into(),
                "sample.EngineImpl".into()
            ),
            (
                "@projectService:sample.EngineApi".into(),
                "sample.LocalImpl".into()
            ),
            ("@registryKey:sample.visible".into(), "true".into()),
        ]
    );
}

#[test]
fn local_workers_ignore_remote_frontend_only_modules() {
    let root = archive(&[("META-INF/plugin.xml", br#"<idea-plugin>
        <content><module name="remote"/><module name="local"/></content>
        <extensions defaultExtensionNs="com.intellij"><serviceViewContributor implementation="sample.List"/></extensions>
        <extensionPoints><extensionPoint qualifiedName="sample.proxy"/></extensionPoints>
    </idea-plugin>"#)]);
    let modules = archive(&[
        ("remote.xml", br#"<idea-plugin><dependencies><module name="intellij.platform.frontend"/></dependencies>
        <extensions defaultExtensionNs="sample"><proxy order="first" implementation="remote.Proxy"/></extensions></idea-plugin>"#),
        ("local.xml", br#"<idea-plugin><dependencies><module name="intellij.platform.frontend" optional="true"/></dependencies>
        <extensions defaultExtensionNs="sample"><proxy implementation="local.Proxy"/></extensions></idea-plugin>"#)
    ]);
    let mut file = tempfile::NamedTempFile::new().unwrap();
    file.write_all(&archive(&[
        ("lib/main.jar", &root),
        ("lib/modules/extra.jar", &modules),
    ]))
    .unwrap();
    assert_eq!(
        inspect(file.path()).unwrap().windows[0].extensions,
        vec![("sample.proxy".into(), "local.Proxy".into())]
    );
}
