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
fn ordinary_windows_receive_declared_extensions() -> anyhow::Result<()> {
    let package = archive(&[(
        "META-INF/plugin.xml",
        br#"<idea-plugin><id>example.window</id>
          <extensionPoints><extensionPoint name="example"/></extensionPoints>
          <extensions defaultExtensionNs="example.window">
            <example implementation="example.Extension"/>
          </extensions>
          <extensions defaultExtensionNs="com.intellij">
            <fileEditorProvider implementation="example.Editor"/>
            <editorNotificationProvider implementation="example.Notification"/>
            <toolWindow id="Example" factoryClass="example.Factory"/>
          </extensions>
        </idea-plugin>"#,
    )]);
    let mut file = tempfile::NamedTempFile::new()?;
    file.write_all(&package)?;
    let spec = &inspect(file.path())?.windows[0];
    assert_eq!(spec.id, "Example");
    assert_eq!(
        spec.extensions,
        vec![
            ("example.window.example".into(), "example.Extension".into()),
            (
                "com.intellij.fileEditorProvider".into(),
                "example.Editor".into()
            ),
            (
                "com.intellij.editorNotificationProvider".into(),
                "example.Notification".into()
            ),
        ]
    );
    Ok(())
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

#[test]
fn optional_content_does_not_export_unavailable_modules_or_parent_requirements()
-> anyhow::Result<()> {
    let descriptor = br#"<idea-plugin><id>demo.root</id>
        <content>
            <module name="local" loading="optional"/>
            <module name="also-local" loading="optional"/>
            <module name="integration" loading="optional"/>
            <module name="missing" loading="optional"/>
        </content>
        <extensions defaultExtensionNs="com.intellij"><toolWindow id="Base" factoryClass="demo.Base"/></extensions>
    </idea-plugin>"#;
    let bytes = archive(&[
        ("META-INF/plugin.xml", descriptor),
        ("local.xml", br#"<idea-plugin><dependencies><module name="also-local"/></dependencies>
            <extensions defaultExtensionNs="com.intellij"><toolWindow id="Local" factoryClass="demo.Local"/></extensions>
            <actions><action id="Local" class="demo.Local" text="Local"/></actions>
        </idea-plugin>"#),
        ("also-local.xml", br#"<idea-plugin><depends>demo.root</depends></idea-plugin>"#),
        ("integration.xml", br#"<idea-plugin><dependencies><plugin id="demo.external"/></dependencies>
            <extensions defaultExtensionNs="com.intellij"><toolWindow id="External" factoryClass="demo.External"/></extensions>
            <actions><action id="External" class="demo.External" text="External"/></actions>
        </idea-plugin>"#),
        ("demo/Local.class", b""),
        ("demo/External.class", b""),
    ]);
    let mut file = tempfile::NamedTempFile::new()?;
    file.write_all(&bytes)?;
    let manifest = inspect(file.path())?;
    assert_eq!(manifest.optional_modules.len(), 4);
    assert_eq!(
        manifest.optional_module_requirements["integration"],
        ["plugin:demo.external".to_owned()].into()
    );
    assert!(manifest.requires.is_empty());
    assert!(manifest.provides.contains("module:local"));
    assert!(manifest.provides.contains("module:also-local"));
    assert!(!manifest.provides.contains("module:integration"));
    assert!(!manifest.provides.contains("module:missing"));
    assert_eq!(
        manifest
            .windows
            .iter()
            .map(|window| window.id.as_str())
            .collect::<Vec<_>>(),
        ["Base", "Local"]
    );
    for window in &manifest.windows {
        assert!(
            window
                .extensions
                .iter()
                .any(|(key, value)| key == "@activeContentModule:local" && value == "true")
        );
        assert!(
            !window
                .extensions
                .iter()
                .any(|(key, _)| key == "@activeContentModule:integration")
        );
    }
    let plugin = potpourri::bridge::Plugin::load(Some(file.path()))?;
    assert_eq!(plugin.actions, ["demo.Local"]);
    Ok(())
}

#[test]
fn optional_window_uses_only_providers_staged_in_its_dependency_plan() -> anyhow::Result<()> {
    use potpourri::bridge::windows::WindowDependencies;
    let directory = tempfile::tempdir()?;
    let package = |name, descriptor: &[u8]| -> anyhow::Result<_> {
        let path = directory.path().join(name);
        std::fs::write(&path, archive(&[("META-INF/plugin.xml", descriptor)]))?;
        Ok(path)
    };
    let root = package("root.zip", br#"<idea-plugin><id>demo.root</id><depends>demo.required</depends>
        <content>
            <module name="available" loading="optional"><![CDATA[<idea-plugin><depends>demo.required</depends>
                <extensions defaultExtensionNs="com.intellij"><toolWindow id="Available" factoryClass="demo.Available"/></extensions>
            </idea-plugin>]]></module>
            <module name="unavailable" loading="optional"><![CDATA[<idea-plugin><depends>demo.unrelated</depends>
                <extensions defaultExtensionNs="com.intellij"><toolWindow id="Unavailable" factoryClass="demo.Unavailable"/></extensions>
            </idea-plugin>]]></module>
        </content></idea-plugin>"#)?;
    let required = package(
        "required.zip",
        b"<idea-plugin><id>demo.required</id></idea-plugin>",
    )?;
    let unrelated = package(
        "unrelated.zip",
        b"<idea-plugin><id>demo.unrelated</id></idea-plugin>",
    )?;
    let manifest = inspect(&root)?;
    assert!(manifest.windows.is_empty());
    let candidates = vec![unrelated.clone(), required.clone()];
    let optional = WindowDependencies::available_optional_requirements(&manifest, &candidates);
    assert_eq!(optional, ["plugin:demo.unrelated"]);
    let plan = WindowDependencies::resolve(&manifest, candidates.clone())?;
    assert_eq!(plan.paths().collect::<Vec<_>>(), [required.as_path()]);
    let planned = plan.inspect(&root)?;
    assert_eq!(planned.windows.len(), 1);
    assert_eq!(planned.windows[0].id, "Available");
    assert_eq!(
        planned.provides,
        ["plugin:demo.root".to_owned(), "module:available".to_owned()].into()
    );
    let selected =
        WindowDependencies::resolve_with_optional(&manifest, candidates.clone(), &optional)?;
    assert!(selected.paths().any(|path| path == unrelated));
    assert!(
        selected
            .inspect(&root)?
            .windows
            .iter()
            .any(|window| window.id == "Unavailable")
    );
    assert!(
        WindowDependencies::resolve_with_optional(
            &manifest,
            candidates,
            &["plugin:unknown".into()]
        )
        .is_err()
    );
    let missing = WindowDependencies::resolve_with_optional(&manifest, vec![required], &optional)?;
    assert_eq!(missing.unmatched_requirements(), optional);
    assert_eq!(missing.inspect(&root)?.windows.len(), 1);
    Ok(())
}

#[test]
fn legacy_config_contributes_only_when_its_provider_and_requirements_are_staged()
-> anyhow::Result<()> {
    let directory = tempfile::tempdir()?;
    let root = directory.path().join("root.zip");
    let provider = directory.path().join("provider.zip");
    std::fs::write(
        &provider,
        archive(&[(
            "META-INF/plugin.xml",
            br#"<idea-plugin><id>demo.provider</id></idea-plugin>"#,
        )]),
    )?;
    std::fs::write(&root, archive(&[
        ("META-INF/plugin.xml", br#"<idea-plugin><id>demo.root</id>
            <depends>demo.provider</depends>
            <depends optional="true" config-file="feature.xml">demo.provider</depends>
            <depends optional="true" config-file="disabled.xml">demo.provider</depends>
            <depends optional="true" config-file="../outside.xml">demo.provider</depends>
        </idea-plugin>"#),
        ("META-INF/feature.xml", br#"<idea-plugin><depends>demo.provider</depends>
            <extensions defaultExtensionNs="com.intellij"><toolWindow id="Feature" factoryClass="demo.Feature"/></extensions>
        </idea-plugin>"#),
        ("META-INF/disabled.xml", br#"<idea-plugin><depends>demo.missing</depends>
            <extensions defaultExtensionNs="com.intellij"><toolWindow id="Disabled" factoryClass="demo.Disabled"/></extensions>
        </idea-plugin>"#),
        ("outside.xml", br#"<idea-plugin><extensions defaultExtensionNs="com.intellij">
            <toolWindow id="Outside" factoryClass="demo.Outside"/></extensions></idea-plugin>"#),
    ]))?;
    let base = inspect(&root)?;
    assert!(base.windows.is_empty());
    let resolved = potpourri::bridge::windows::WindowDependencies::resolve(&base, vec![provider])?
        .inspect(&root)?;
    assert_eq!(resolved.windows.len(), 1);
    assert_eq!(resolved.windows[0].id, "Feature");
    assert_eq!(
        resolved.windows[0].extensions,
        [("@activeLegacyFragment:feature.xml".into(), "true".into())]
    );
    assert!(!resolved.requires.contains("plugin:demo.missing"));
    Ok(())
}

#[test]
fn window_dependencies_are_transitive_and_ignore_unrelated_archives() -> anyhow::Result<()> {
    use potpourri::bridge::windows::WindowDependencies;
    let dir = tempfile::tempdir()?;
    let package = |name: &str, body: &str| -> anyhow::Result<_> {
        let path = dir.path().join(name);
        let xml = format!("<idea-plugin><id>{name}</id>{body}</idea-plugin>");
        std::fs::write(&path, archive(&[("META-INF/plugin.xml", xml.as_bytes())]))?;
        Ok(path)
    };
    let root = package(
        "root",
        r#"<content><module name="main"><![CDATA[<idea-plugin>
        <dependencies><module name="lang"/><module name="debugger" optional="true"/>
        <plugin id="test.optional" optional="true"/></dependencies></idea-plugin>]]></module>
        <module name="optional.feature" loading="optional"/></content>
        <depends optional="true" config-file="unused.xml">unused</depends>"#,
    )?;
    let language = package(
        "language",
        r#"<content><module name="lang"/></content><depends>common</depends>"#,
    )?;
    let common = package("common", "")?;
    let unused = package("unused", "")?;
    let manifest = inspect(&root)?;
    assert_eq!(
        manifest
            .optional_modules
            .iter()
            .map(String::as_str)
            .collect::<Vec<_>>(),
        ["optional.feature"]
    );
    let optional: Vec<_> = manifest
        .optional_dependencies
        .iter()
        .map(|dep| (dep.requirement.as_str(), dep.config_file.as_deref()))
        .collect();
    assert_eq!(
        optional,
        [
            ("module:debugger", None),
            ("plugin:test.optional", None),
            ("plugin:unused", Some("unused.xml")),
        ]
    );
    let candidates = vec![common.clone(), unused, root.clone(), language.clone()];
    let resolved = WindowDependencies::resolve(&manifest, candidates.clone())?;
    assert_eq!(
        resolved.paths().collect::<Vec<_>>(),
        [language.as_path(), common.as_path()]
    );
    assert!(resolved.unmatched_requirements().is_empty());
    let partial = WindowDependencies::resolve(&manifest, vec![language.clone()])?;
    assert_eq!(partial.paths().collect::<Vec<_>>(), [language.as_path()]);
    assert_eq!(partial.unmatched_requirements(), ["plugin:common"]);
    let mut ambiguous = candidates;
    ambiguous.push(package(
        "second",
        r#"<content><module name="lang"/></content>"#,
    )?);
    assert!(WindowDependencies::resolve(&manifest, ambiguous).is_err());
    let cycle = package("common", "<depends>root</depends>")?;
    let result = WindowDependencies::resolve(&manifest, vec![language, cycle]);
    let Err(error) = result else {
        panic!("Accepted a circular archive dependency")
    };
    assert!(
        error
            .to_string()
            .contains("Circular plugin archive dependencies")
    );
    Ok(())
}
