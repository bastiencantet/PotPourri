use anyhow::Result;
use potpourri::bridge::{Plugin, Row, Snapshot};
use std::path::Path;

// The action bridge permits a single worker per process.
static ACTION: std::sync::Mutex<()> = std::sync::Mutex::new(());

#[test]
fn rejects_invalid_context_before_starting_java() {
    let invalid = |ranges: &[(usize, usize)], primary| {
        Snapshot::with_editor("test", "f", None, "😀", ranges, primary).is_err()
    };
    assert!(invalid(&[], 0));
    assert!(invalid(&[(0, 0)], 1));
    assert!(invalid(&[(0, 1)], 0));
    assert!(invalid(&[(3, 0)], 0));
    assert!(invalid(&[(0, 0); 4097], 0));
    assert!(
        Snapshot::with_editor("test", "f", Some(Path::new("relative")), "", &[(0, 0)], 0).is_err()
    );
    assert!(Snapshot::with_editor("test", "f", None, "😀", &[(2, 0)], 0).is_ok());
}

fn inspect(snapshot: Snapshot) -> Result<String> {
    let plugin = Plugin::load(None)?;
    let index = plugin
        .actions
        .iter()
        .position(|name| name == "demo.InspectEditor")
        .unwrap();
    let panel = plugin.run(index, snapshot)?;
    assert_eq!(panel.title, "Inspect Editor");
    let [Row::Label(message)] = panel.rows.as_slice() else {
        panic!("Expected a single message")
    };
    Ok(message.clone())
}

#[test]
#[ignore = "Runs the bundled Java action"]
fn editor_context_round_trip() -> Result<()> {
    let _worker = ACTION.lock().unwrap();
    let path = std::env::temp_dir().join("unopened-é.ts");
    let snapshot = Snapshot::with_editor(
        "test",
        "unopened-é.ts",
        Some(&path),
        "😀x\r\ncafé\n",
        &[(9, 5), (0, 2)],
        0,
    )?;
    assert_eq!(
        inspect(snapshot)?,
        format!(
            "{}\nLine 2 of 3 · café\nCarets: 2\nAnchor: 9 · Caret: 5\nPrimary: café\nAll: 😀\ncafé",
            path.display()
        )
    );
    let untitled = Snapshot::with_editor("test", "Untitled", None, "é😀", &[(0, 3)], 0)?;
    assert_eq!(
        inspect(untitled)?,
        "Untitled\nLine 1 of 1 · é😀\nCarets: 1\nAnchor: 0 · Caret: 3\nPrimary: é😀\nAll: é😀"
    );
    let plugin = Plugin::load(None)?;
    let index = plugin
        .actions
        .iter()
        .position(|name| name == "demo.SelectionSummary")
        .unwrap();
    let snapshot = Snapshot::with_editor("test", "f", None, "abc def", &[(7, 4), (0, 3)], 0)?;
    let summary = plugin.run(index, snapshot)?;
    assert!(matches!(summary.rows.as_slice(), [Row::Label(s)] if s == "3: abc\n4: def"));
    let empty = Snapshot::new("test", "untitled", "", 0)?;
    let failure = inspect(empty).unwrap_err();
    assert!(
        failure
            .to_string()
            .contains("Action unavailable for the current editor selection"),
        "{failure}"
    );
    Ok(())
}

#[test]
#[ignore = "Checks deferred Swing content in the window worker"]
fn window_first_reply_contains_content_queued_by_the_factory() -> Result<()> {
    use potpourri::bridge::windows::{Control, Session};
    let plugin = fixture_with_descriptor(
        "DeferredWindow",
        r#"<idea-plugin><id>test.deferred</id><extensions defaultExtensionNs="com.intellij"><toolWindow id="Deferred" factoryClass="DeferredWindow"/></extensions></idea-plugin>"#,
    )?;
    let manifest = potpourri::contributions::inspect(plugin.path())?;
    let window = Session::open(plugin.path(), &manifest.windows[0], "Test project")?;
    assert!(
        window
            .controls
            .contains(&Control::Label("Deferred fixture".into()))
    );
    Ok(())
}

#[test]
#[ignore = "Checks file comparison in the shared Java window worker"]
fn window_file_comparison_keeps_both_snapshots_in_its_project() -> Result<()> {
    use potpourri::bridge::windows::{Control, Session};
    let plugin = fixture_with_descriptor(
        "WindowComparison",
        r#"<idea-plugin><id>test.comparison</id><extensions defaultExtensionNs="com.intellij"><toolWindow id="Comparison" factoryClass="WindowComparison"/></extensions></idea-plugin>"#,
    )?;
    let manifest = potpourri::contributions::inspect(plugin.path())?;
    let spec = &manifest.windows[0];
    let mut first = Session::open_shared(plugin.path(), spec, "First project")?;
    let mut second = Session::open_shared(plugin.path(), spec, "Second project")?;
    assert_eq!(first.process_id(), second.process_id());

    fn button(window: &Session, title: &str) -> usize {
        window
            .controls
            .iter()
            .find_map(|control| match control {
                Control::Button {
                    index,
                    label,
                    enabled: true,
                } if label == title => Some(*index),
                _ => None,
            })
            .expect("Comparison control")
    }

    first.click(button(&first, "Compare snapshots"))?;
    let tab = Control::Tab("Compare files".into());
    assert!(first.controls.contains(&tab));
    assert!(
        first
            .controls
            .contains(&Control::Label("state: draft\n".into()))
            && first
                .controls
                .contains(&Control::Label("state: deployed\n".into()))
    );
    second.snapshot()?;
    assert!(!second.controls.contains(&tab));
    first.click(button(&first, "Close comparison"))?;
    assert!(!first.controls.contains(&tab));
    Ok(())
}

#[test]
#[ignore = "Checks read-only editor context in the shared Java window worker"]
fn window_editor_actions_use_the_attached_snapshot_in_their_own_project() -> Result<()> {
    use potpourri::bridge::windows::{Control, Session, WindowDependencies, WindowMode};

    let plugin = fixture_with_descriptor(
        "WindowEditor",
        r#"<idea-plugin><id>test.window.editor</id><extensions defaultExtensionNs="com.intellij"><toolWindow id="Attached" factoryClass="WindowEditor"/></extensions><actions><action id="Test.Compare" class="WindowEditor$Compare" text="Compare attached file"><add-to-group group-id="EditorContextBarMenu"/></action></actions></idea-plugin>"#,
    )?;
    let manifest = potpourri::contributions::inspect(plugin.path())?;
    let root = tempfile::tempdir()?;
    let path = root.path().join("fixture.yaml");
    std::fs::write(&path, "state: on disk\n")?;
    let open = |project| {
        Session::open_with_project_root(
            plugin.path(),
            &manifest.windows[0],
            project,
            Some(root.path()),
            WindowMode::Shared,
            WindowDependencies::default(),
        )
    };
    let mut first = open("First project")?;
    let mut second = open("Second project")?;
    assert_eq!(first.process_id(), second.process_id());

    let snapshot = |text| {
        Snapshot::with_editor(
            "Ignored project name",
            "fixture.yaml",
            Some(&path),
            text,
            &[(0, 0)],
            0,
        )
    };
    first.attach_editor(&snapshot("state: first\n")?)?;
    second.attach_editor(&snapshot("state: second\n")?)?;

    fn button(window: &Session, title: &str) -> usize {
        window
            .controls
            .iter()
            .find_map(|control| match control {
                Control::Button {
                    index,
                    label,
                    enabled: true,
                } if label == title => Some(*index),
                _ => None,
            })
            .unwrap_or_else(|| panic!("Missing {title}: {:?}", window.controls))
    }
    let comparison = Control::Tab("Compare files".into());
    first.click(button(&first, "Compare attached file"))?;
    assert!(first.controls.contains(&comparison));
    assert!(
        first
            .controls
            .contains(&Control::Label("state: deployed\n".into()))
    );
    first.click(button(&first, "Close attached editor"))?;
    assert!(
        first
            .controls
            .contains(&Control::Label("state: first\n".into()))
    );
    assert!(
        !first
            .controls
            .contains(&Control::Tab("Editor · fixture.yaml".into()))
    );
    assert!(
        first
            .controls
            .iter()
            .all(|control| control != &Control::Label("state: on disk\n".into()))
    );

    second.snapshot()?;
    assert!(!second.controls.contains(&comparison));
    let outside = root.path().join("../outside.yaml");
    let invalid = Snapshot::with_editor(
        "Second project",
        "outside.yaml",
        Some(&outside),
        "",
        &[(0, 0)],
        0,
    )?;
    assert!(second.attach_editor(&invalid).is_err());
    second.click(button(&second, "Compare attached file"))?;
    second.click(button(&second, "Close attached editor"))?;
    assert!(
        second
            .controls
            .contains(&Control::Label("state: second\n".into()))
    );
    assert!(
        second
            .controls
            .contains(&Control::Label("state: deployed\n".into()))
    );

    first.attach_editor(&snapshot("state: before replacement\n")?)?;
    first.attach_editor(&snapshot("state: replacement\n")?)?;
    first.click(button(&first, "Compare attached file"))?;
    first.click(button(&first, "Close attached editor"))?;
    assert!(
        first
            .controls
            .contains(&Control::Label("state: replacement\n".into()))
    );
    Ok(())
}

fn fixture(class: &str) -> Result<tempfile::NamedTempFile> {
    fixture_with_descriptor(
        class,
        &format!(
            r#"<idea-plugin><id>test.write</id><actions><action id="Test.Write" class="{class}"/></actions></idea-plugin>"#
        ),
    )
}

fn fixture_with_descriptor(class: &str, descriptor: &str) -> Result<tempfile::NamedTempFile> {
    fixture_with_resources(class, descriptor, &[])
}

fn fixture_with_resources(
    class: &str,
    descriptor: &str,
    resources: &[(&str, &[u8])],
) -> Result<tempfile::NamedTempFile> {
    use std::{io::Write, process::Command};
    let temp = tempfile::tempdir()?;
    let host = Path::new(concat!(env!("OUT_DIR"), "/java.jar"));
    assert!(
        Command::new("javac")
            .args(["--release", "17", "-proc:none", "-cp"])
            .arg(host)
            .arg("-d")
            .arg(temp.path())
            .arg(format!("tests/java/{class}.java"))
            .status()?
            .success()
    );
    let mut archive = tempfile::NamedTempFile::new()?;
    let mut writer = zip::ZipWriter::new(&mut archive);
    let options = zip::write::FileOptions::default();
    writer.start_file("META-INF/plugin.xml", options)?;
    writer.write_all(descriptor.as_bytes())?;
    for (name, bytes) in resources {
        writer.start_file(*name, options)?;
        writer.write_all(bytes)?;
    }
    if descriptor.contains("/icons/test.png") {
        writer.start_file("icons/test.png", options)?;
        // One RGB pixel for testing classpath icon resolution.
        writer.write_all(&[
            137, 80, 78, 71, 13, 10, 26, 10, 0, 0, 0, 13, 73, 72, 68, 82, 0, 0, 0, 1, 0, 0, 0, 1,
            8, 2, 0, 0, 0, 144, 119, 83, 222, 0, 0, 0, 12, 73, 68, 65, 84, 120, 156, 99, 144, 48,
            9, 0, 0, 1, 4, 0, 157, 106, 236, 185, 53, 0, 0, 0, 0, 73, 69, 78, 68, 174, 66, 96, 130,
        ])?;
    }
    for entry in std::fs::read_dir(temp.path())? {
        let entry = entry?;
        writer.start_file(entry.file_name().to_string_lossy(), options)?;
        writer.write_all(&std::fs::read(entry.path())?)?;
    }
    writer.finish()?;
    drop(writer);
    Ok(archive)
}

#[test]
#[ignore = "Compiles a write-action fixture with JDK 17+"]
fn write_requires_consent_and_discards_failed_actions() -> Result<()> {
    let _worker = ACTION.lock().unwrap();
    let archive = fixture("ReadOnlyEditor")?;
    let failure = Plugin::load(Some(archive.path()))?
        .execute(0, Snapshot::new("test", "f", "", 0)?, true)
        .err()
        .expect("Failed actions must discard staged edits");
    assert!(
        failure.to_string().contains("Failure after insert"),
        "{failure}"
    );
    let plugin = Plugin::load(Some(archive.path()))?;
    let failure = plugin
        .run(0, Snapshot::new("test", "f", "", 0)?)
        .err()
        .expect("Writes must be rejected");
    assert!(
        failure
            .to_string()
            .contains("requires a writable editor document"),
        "{failure}"
    );
    Ok(())
}

#[test]
#[ignore = "Runs the bundled Java write action"]
fn staged_multicaret_writes() -> Result<()> {
    let _worker = ACTION.lock().unwrap();
    let plugin = Plugin::load(None)?;
    let index = plugin
        .actions
        .iter()
        .position(|name| name == "demo.WrapSelection")
        .unwrap();
    let snapshot = Snapshot::with_editor("test", "f", None, "😀 café", &[(0, 2), (7, 3)], 1)?;
    let result = plugin.execute(index, snapshot, true)?;
    assert!(result.panel.is_none());
    let edit = result.edit.unwrap();
    assert_eq!(edit.text, "[😀] [café]");
    assert_eq!(edit.selections, [(1, 5), (13, 8)]);
    assert_eq!(edit.primary, 1);
    Ok(())
}

#[test]
#[ignore = "Runs PSI editing through a compiled Java action"]
fn deletes_a_syntax_node_and_invalidates_old_ranges() -> Result<()> {
    let _worker = ACTION.lock().unwrap();
    let archive = fixture("DeleteElement")?;
    let run = |writable| {
        let mut input = Snapshot::new("test", "f", "a😀b", 1)?;
        input.push(0, 1, 3, "token")?;
        Plugin::load(Some(archive.path()))?.execute(0, input, writable)
    };
    assert!(run(false).err().unwrap().to_string().contains("read-only"));
    let edit = run(true)?.edit.unwrap();
    assert_eq!(edit.text, "ab");
    assert_eq!(edit.selections, [(1, 1)]);
    Ok(())
}

#[test]
#[ignore = "Runs a nested Services tab manager in a Java tool window"]
fn service_tabs_select_replace_and_dispose_content() -> Result<()> {
    use potpourri::bridge::windows::{Control, Session};
    let archive = fixture_with_descriptor(
        "ServiceTabsWindow",
        r#"<idea-plugin><id>test.tabs</id><extensions defaultExtensionNs="com.intellij">
        <toolWindow id="Tabs" factoryClass="ServiceTabsWindow"/>
        </extensions></idea-plugin>"#,
    )?;
    let spec = &potpourri::contributions::inspect(archive.path())?.windows[0];
    let mut session = Session::open(archive.path(), spec, "Example")?;
    let has_label =
        |session: &Session, text: &str| session.controls.contains(&Control::Label(text.into()));
    assert!(has_label(&session, "Summary body"));
    assert!(!has_label(&session, "Waiting for selection"));
    assert!(!has_label(&session, "Loaded details"));
    session.click(1)?;
    assert!(!has_label(&session, "Summary body"));
    assert!(has_label(&session, "Loaded details"));
    session.snapshot()?;
    assert!(has_label(&session, "Loaded details"));
    session.click(2)?;
    assert!(has_label(&session, "Removed Details at 1 / disposed"));
    assert!(has_label(&session, "Summary body"));
    assert!(!has_label(&session, "Loaded details"));
    assert!(session.click(1).is_err());
    Ok(())
}

#[test]
#[ignore = "Runs background service events in two pooled Java windows"]
fn service_events_preserve_selection_and_stay_in_their_window() -> Result<()> {
    use potpourri::bridge::windows::{Control, ServiceRole, Session};
    use std::time::{Duration, Instant};
    let archive = fixture_with_descriptor(
        "EventServiceProvider",
        r#"<idea-plugin><id>test.service.events</id><extensions defaultExtensionNs="com.intellij">
        <serviceViewContributor implementation="EventServiceProvider"/>
        </extensions></idea-plugin>"#,
    )?;
    let spec = &potpourri::contributions::inspect(archive.path())?.windows[0];
    let mut first = Session::open_shared(archive.path(), spec, "First project")?;
    let mut other = Session::open_shared(archive.path(), spec, "Other project")?;
    assert_eq!(first.process_id(), other.process_id());
    let visible = |session: &Session, label: &str| {
        session
            .controls
            .iter()
            .any(|control| matches!(control, Control::Service(row) if row.label == label))
    };
    let wait = |session: &mut Session, label: &str, present: bool| -> Result<()> {
        let watch = session.watcher();
        let deadline = Instant::now() + Duration::from_secs(3);
        while !watch.changes_pending()? {
            anyhow::ensure!(
                Instant::now() < deadline,
                "Missing service update for {label}"
            );
            std::thread::sleep(Duration::from_millis(20));
        }
        session.snapshot()?;
        assert_eq!(visible(session, label), present);
        assert!(!watch.changes_pending()?);
        Ok(())
    };
    first.click(1)?;
    other.click(1)?;
    first.service_action(2, false)?;
    first.click(3)?;
    wait(&mut first, "Second", true)?;
    assert!(first.controls.iter().any(|control| {
        matches!(control, Control::Service(row) if row.role == ServiceRole::Item && row.selected && row.label == "First")
    }));
    assert!(
        first
            .controls
            .contains(&Control::Label("Selections: 1".into()))
    );
    assert!(!other.watcher().changes_pending()?);
    other.snapshot()?;
    assert!(!visible(&other, "Second"));
    first.click(5)?;
    wait(&mut first, "First", false)?;
    assert!(visible(&first, "Second"));
    assert!(
        !first
            .controls
            .contains(&Control::Label("Selections: 1".into()))
    );
    assert!(visible(&other, "First"));
    let second_index = first
        .controls
        .iter()
        .find_map(|control| match control {
            Control::Service(row) if row.label == "Second" => row.index,
            _ => None,
        })
        .ok_or_else(|| anyhow::anyhow!("Missing second service row"))?;
    first.service_action(second_index, false)?;
    assert!(
        first
            .controls
            .contains(&Control::Label("Selected service: Second".into()))
    );
    Ok(())
}

#[test]
#[ignore = "Runs a dynamic action group in a Java tool window"]
fn toolbar_expands_and_dispatches_with_fresh_context() -> Result<()> {
    use potpourri::bridge::windows::{Control, Session};
    let _worker = ACTION.lock().unwrap();
    let archive = fixture_with_descriptor(
        "ToolbarWindow",
        r#"<idea-plugin><id>test.toolbar</id>
        <content>
            <module name="local" loading="optional"><![CDATA[<idea-plugin><depends>test.toolbar</depends>
                <actions><action id="fixture.optional.local" class="ToolbarWindow$Item"/></actions>
            </idea-plugin>]]></module>
            <module name="external" loading="optional"><![CDATA[<idea-plugin><depends>test.external</depends>
                <actions><action id="fixture.optional.external" class="ToolbarWindow$Item"/></actions>
            </idea-plugin>]]></module>
        </content>
        <actions>
            <group id="fixture.group" popup="true" text="Group">
                <reference ref="fixture.item"/>
                <separator/>
                <group text="Nested"><action class="ToolbarWindow$Item" text="Anonymous"/></group>
                <reference ref="fixture.unused"/>
            </group>
            <action id="fixture.item" class="ToolbarWindow$Item" icon="/icons/test.png" text="Declared" description="Details"/>
            <action id="fixture.after" class="ToolbarWindow$Item"><add-to-group group-id="fixture.group" anchor="after" relative-to-action="fixture.item"/></action>
            <action id="fixture.leading" class="ToolbarWindow$Item"><add-to-group group-id="fixture.group" anchor="first"/></action>
            <action id="fixture.final" class="ToolbarWindow$Item"><add-to-group group-id="fixture.group" anchor="last"/></action>
            <action id="fixture.unused" class="MissingClass"/>
            <group id="fixture.loop"><reference ref="fixture.loop"/></group>
        </actions><extensions defaultExtensionNs="com.intellij"><toolWindow id="Tools" factoryClass="ToolbarWindow"/></extensions></idea-plugin>"#,
    )?;
    let spec = potpourri::contributions::inspect(archive.path())?
        .windows
        .remove(0);
    let mut session = Session::open(archive.path(), &spec, "Test")?;
    let button = |index, name: &str, enabled| Control::Button {
        index,
        label: name.into(),
        enabled,
    };
    assert_eq!(
        session.controls,
        [
            Control::Tab("Tools".into()),
            Control::Label("Ready".into()),
            Control::Separator,
            button(0, "More", true),
            button(1, "Run group", true),
        ]
    );
    session.click(0)?;
    assert_eq!(session.controls.len(), 6);
    assert_eq!(session.controls[4], button(1, "Run child", true));
    session.click(1)?;
    assert_eq!(session.controls[1], Control::Label("Fixture child".into()));
    assert_eq!(session.controls[4], button(1, "Run child", false));
    assert!(session.click(1).is_err());
    session.click(0)?;
    assert_eq!(session.controls.len(), 5);
    session.click(1)?;
    assert_eq!(session.controls[1], Control::Label("Group ran".into()));
    Ok(())
}

#[test]
#[ignore = "Runs a legacy optional descriptor in a dedicated Java window"]
fn window_indexes_only_the_legacy_fragments_enabled_by_its_plan() -> Result<()> {
    use potpourri::bridge::windows::{Control, Session, WindowDependencies, WindowMode};
    use std::io::Write;
    let _worker = ACTION.lock().unwrap();
    let archive = fixture_with_resources(
        "LegacyFragmentWindow",
        r#"<idea-plugin><id>demo.root</id>
            <depends optional="true" config-file="feature.xml">demo.base</depends>
            <extensions defaultExtensionNs="com.intellij"><toolWindow id="Legacy" factoryClass="LegacyFragmentWindow"/></extensions>
        </idea-plugin>"#,
        &[("META-INF/feature.xml", br#"<idea-plugin><actions>
            <action id="demo.legacy" class="LegacyFragmentWindow$FragmentAction" text="Run fragment"/>
        </actions></idea-plugin>"#)],
    )?;
    let manifest = potpourri::contributions::inspect(archive.path())?;
    let mut provider = tempfile::NamedTempFile::new()?;
    {
        let mut writer = zip::ZipWriter::new(&mut provider);
        writer.start_file("META-INF/plugin.xml", zip::write::FileOptions::default())?;
        writer.write_all(b"<idea-plugin><id>demo.base</id></idea-plugin>")?;
        writer.finish()?;
    }
    let candidates = vec![provider.path().to_owned()];
    let default_plan = WindowDependencies::resolve(&manifest, candidates.clone())?;
    assert!(default_plan.paths().next().is_none());
    let original = Session::open_with_dependencies(
        archive.path(),
        &manifest.windows[0],
        "Base",
        WindowMode::Dedicated,
        default_plan,
    )?;
    assert_eq!(
        original.controls,
        [
            Control::Tab("Legacy".into()),
            Control::Label("Base window ready".into())
        ]
    );
    drop(original);

    let optional = WindowDependencies::available_optional_requirements(&manifest, &candidates);
    assert_eq!(optional, ["plugin:demo.base"]);
    let dependencies = WindowDependencies::resolve_with_optional(&manifest, candidates, &optional)?;
    let planned = dependencies.inspect(archive.path())?;
    let mut window = Session::open_with_dependencies(
        archive.path(),
        &planned.windows[0],
        "Planned",
        WindowMode::Dedicated,
        dependencies,
    )?;
    assert!(window.controls.contains(&Control::Button {
        index: 0,
        label: "Run fragment".into(),
        enabled: true
    }));
    window.click(0)?;
    assert!(
        window
            .controls
            .contains(&Control::Label("Legacy fragment executed".into()))
    );
    Ok(())
}

#[test]
#[ignore = "Runs a Java action against a staged dependency archive"]
fn standalone_action_can_read_an_explicitly_staged_provider() -> Result<()> {
    use potpourri::bridge::windows::WindowDependencies;
    use std::io::Write;
    let _worker = ACTION.lock().unwrap();
    let archive = fixture_with_resources(
        "CheckLoadedProvider",
        r#"<idea-plugin><id>demo.root</id>
            <actions><action id="fixture.base" class="CheckLoadedProvider" text="Base probe"/></actions>
            <depends optional="true" config-file="integration.xml">fixture.provider</depends>
            <content><module name="fixture.integration" loading="optional"><![CDATA[<idea-plugin>
                <depends>fixture.provider</depends>
                <actions><action id="fixture.optional" class="CheckLoadedProvider" text="Optional probe"/></actions>
            </idea-plugin>]]></module></content></idea-plugin>"#,
        &[(
            "META-INF/integration.xml",
            br#"<idea-plugin><depends>fixture.provider</depends><actions>
            <action id="fixture.legacy" class="CheckLoadedProvider" text="Legacy probe"/>
        </actions></idea-plugin>"#,
        )],
    )?;
    let manifest = potpourri::contributions::inspect(archive.path())?;
    let mut provider = tempfile::NamedTempFile::new()?;
    let mut zip = zip::ZipWriter::new(&mut provider);
    let options = zip::write::FileOptions::default();
    zip.start_file("META-INF/plugin.xml", options)?;
    zip.write_all(b"<idea-plugin><id>fixture.provider</id></idea-plugin>")?;
    zip.start_file("fixture-provider-data.txt", options)?;
    zip.write_all(b"Loaded from the staged provider")?;
    zip.finish()?;
    drop(zip);
    let base = Plugin::load(Some(archive.path()))?;
    assert_eq!(base.labels, ["Base probe"]);
    let candidates = vec![provider.path().to_owned()];
    let selected = vec!["plugin:fixture.provider".to_owned()];
    let plan = WindowDependencies::resolve_with_optional(&manifest, candidates, &selected)?;
    std::fs::write(provider.path(), b"Replaced the installed archive")?;
    let plugin = Plugin::load_with_dependencies(Some(archive.path()), &plan)?;
    assert_eq!(
        plugin.labels,
        ["Base probe", "Legacy probe", "Optional probe"]
    );
    assert!(
        plugin.action_bindings().iter().any(|(key, value)| {
            key == "@activeLegacyFragment:integration.xml" && value == "true"
        })
    );
    let panel = plugin.run(1, Snapshot::new("test", "fixture.txt", "", 0)?)?;
    assert_eq!(panel.title, "Provider");
    assert!(
        matches!(panel.rows.as_slice(), [Row::Label(text)] if text == "Loaded from the staged provider")
    );
    Ok(())
}

#[test]
#[ignore = "Runs three synthetic windows concurrently in the shared JVM"]
fn optional_provider_versions_stay_in_their_own_windows() -> Result<()> {
    use potpourri::bridge::windows::{Control, Session, WindowDependencies, WindowMode};
    use std::io::Write;

    let client = fixture_with_descriptor(
        "ProviderWindow",
        r#"<idea-plugin><id>fixture.client</id>
            <depends optional="true">fixture.provider</depends>
            <extensions defaultExtensionNs="com.intellij"><toolWindow id="Provider"
                factoryClass="ProviderWindow"/></extensions></idea-plugin>"#,
    )?;
    let make_provider = |version: &str| -> Result<_> {
        let mut archive = tempfile::NamedTempFile::new()?;
        let mut zip = zip::ZipWriter::new(archive.as_file_mut());
        let options = zip::write::FileOptions::default();
        zip.start_file("META-INF/plugin.xml", options)?;
        write!(
            zip,
            "<idea-plugin><id>fixture.provider</id><version>{version}</version></idea-plugin>"
        )?;
        zip.start_file("fixture-provider-data.txt", options)?;
        zip.write_all(version.as_bytes())?;
        zip.finish()?;
        drop(zip);
        Ok(archive)
    };
    let first_provider = make_provider("Version one")?;
    let second_provider = make_provider("Version two")?;
    let manifest = potpourri::contributions::inspect(client.path())?;
    let chosen = ["plugin:fixture.provider".to_owned()];
    let open = |project, provider: Option<&Path>| -> Result<Session> {
        let plan = if let Some(provider) = provider {
            WindowDependencies::resolve_with_optional(
                &manifest,
                vec![provider.to_owned()],
                &chosen,
            )?
        } else {
            WindowDependencies::resolve(&manifest, vec![])?
        };
        Session::open_with_dependencies(
            client.path(),
            &manifest.windows[0],
            project,
            WindowMode::Shared,
            plan,
        )
    };
    let first = open("First", Some(first_provider.path()))?;
    let mut second = open("Second", Some(second_provider.path()))?;
    let absent = open("Third", None)?;
    assert_eq!(first.process_id(), second.process_id());
    assert_eq!(first.process_id(), absent.process_id());
    for (window, expected) in [
        (&first, "Version one"),
        (&second, "Version two"),
        (&absent, "Provider not staged"),
    ] {
        let labels: Vec<_> = window
            .controls
            .iter()
            .filter_map(|control| match control {
                Control::Label(label) => Some(label.as_str()),
                _ => None,
            })
            .collect();
        assert_eq!(labels, [expected]);
    }
    drop(first);
    second.snapshot()?;
    assert!(
        second
            .controls
            .contains(&Control::Label("Version two".into()))
    );
    Ok(())
}

#[test]
#[ignore = "Runs an action changing only editor selections"]
fn restores_reversed_carets_without_editing_text() -> Result<()> {
    let _worker = ACTION.lock().unwrap();
    let archive = fixture("RestoreCarets")?;
    let text = "😀\ncafé";
    let input = Snapshot::new("test", "f", text, 0)?;
    let result = Plugin::load(Some(archive.path()))?.execute(0, input, true)?;
    let edit = result.edit.unwrap();
    assert_eq!(edit.text, text);
    assert_eq!(edit.selections, [(0, 4), (10, 5)]);
    assert_eq!(edit.primary, 0);
    Ok(())
}

#[test]
#[ignore = "Runs an IntelliJ form layout and checks the rendered rows"]
fn renders_designer_grid_with_named_colors() -> Result<()> {
    let _worker = ACTION.lock().unwrap();
    let archive = fixture("DesignerPreview")?;
    let panel = Plugin::load(Some(archive.path()))?.run(0, Snapshot::new("test", "f", "", 0)?)?;
    assert_eq!(panel.title, "Designer");
    assert!(
        matches!(panel.rows.as_slice(), [Row::Label(title),Row::Label(detail)] if title=="Options" && detail=="Details")
    );
    Ok(())
}

#[test]
#[ignore = "Checks the Java dialog protocol over live process pipes"]
fn dialog_requires_explicit_confirmation_and_discards_cancelled_writes() -> Result<()> {
    let _worker = ACTION.lock().unwrap();
    let archive = fixture("ConfirmSettings")?;
    let run = |choice| {
        let input = Snapshot::new("test", "f", "before", 0)?;
        let mut asked = 0;
        let result = Plugin::load(Some(archive.path()))?.execute_with_dialogs(
            0,
            input,
            true,
            |preview| {
                asked += 1;
                assert_eq!(preview, "Options\n[x] Trim\nUTF-8\n[Preview only] Adjust");
                Ok(choice)
            },
        )?;
        assert_eq!(asked, 1);
        Ok::<_, anyhow::Error>(result)
    };
    assert!(run(false)?.edit.is_none());
    assert_eq!(run(true)?.edit.unwrap().text, "confirmed");
    let input = Snapshot::new("test", "f", "before", 0)?;
    let error = Plugin::load(Some(archive.path()))?
        .execute(0, input, true)
        .err()
        .unwrap();
    assert!(error.to_string().contains("interactive dialog"), "{error}");
    Ok(())
}

#[test]
#[ignore = "Runs an action inserting text around adjacent selections"]
fn boundary_inserts_preserve_both_directions() -> Result<()> {
    let _worker = ACTION.lock().unwrap();
    let archive = fixture("BoundaryEdits")?;
    let input = Snapshot::with_editor("test", "f", None, "ab😀c", &[(0, 2), (5, 2)], 1)?;
    let result = Plugin::load(Some(archive.path()))?.execute(0, input, true)?;
    let edit = result.edit.unwrap();
    assert_eq!(edit.text, "<ab:😀.c>");
    assert_eq!(edit.selections, [(1, 3), (10, 4)]);
    assert_eq!(edit.primary, 1);
    Ok(())
}

#[test]
#[ignore = "Runs selection and movement on terminated and unterminated lines"]
fn selects_line_with_and_without_trailing_newline() -> Result<()> {
    let _worker = ACTION.lock().unwrap();
    let archive = fixture("SelectCurrentLine")?;
    for text in ["ab\n😀c", "ab\n😀c\n"] {
        let input = Snapshot::new("test", "f", text, 0)?;
        let result = Plugin::load(Some(archive.path()))?.execute(0, input, true)?;
        let edit = result.edit.unwrap();
        assert_eq!(edit.text, text);
        assert_eq!(edit.selections, [(3, text.len())]);
    }
    Ok(())
}

#[test]
#[ignore = "Runs an action saving and restoring Java settings"]
fn scalar_plugin_settings_round_trip() -> Result<()> {
    let _worker = ACTION.lock().unwrap();
    let archive = fixture("SettingsRoundTrip")?;
    let panel = Plugin::load(Some(archive.path()))?.run(0, Snapshot::new("test", "f", "", 0)?)?;
    assert_eq!(panel.title, "XML");
    assert!(matches!(panel.rows.as_slice(), [Row::Label(message)] if message=="Settings restored"));
    Ok(())
}

#[test]
#[ignore = "Checks nested application callbacks and failure rollback"]
fn waits_for_deferred_edits_in_dispatch_order() -> Result<()> {
    let _worker = ACTION.lock().unwrap();
    let archive = fixture("DeferredEdits")?;
    let run = |text: &str| {
        Plugin::load(Some(archive.path()))?.execute(0, Snapshot::new("test", "f", text, 0)?, true)
    };
    let edit = run("ok")?.edit.unwrap();
    assert_eq!(edit.text, "ABCD");
    assert_eq!(edit.selections, [(4, 4)]);
    let error = run("fail")
        .err()
        .expect("Failed callbacks must not emit edits");
    assert!(
        error.to_string().contains("Deferred action failed"),
        "{error}"
    );
    Ok(())
}

#[test]
#[ignore = "Checks service identity and nested command lifetimes through a Java editor action"]
fn text_component_action_scopes_services_and_commands() -> Result<()> {
    let _worker = ACTION.lock().unwrap();
    let archive = fixture("CommandContext")?;
    let run = |writable| {
        Plugin::load(Some(archive.path()))?.execute(
            0,
            Snapshot::new("test", "f", "text", 0)?,
            writable,
        )
    };
    assert!(
        run(false)
            .err()
            .unwrap()
            .to_string()
            .contains("requires a writable")
    );
    let edit = run(true)?.edit.unwrap();
    assert_eq!(edit.text, "outer nested text");
    assert_eq!(edit.selections, [(13, 13)]);
    Ok(())
}

#[test]
#[ignore = "Checks process-local transfers, protected action constructors and multiple cursors"]
fn paste_in_memory_replaces_selections_and_preserves_utf16_coordinates() -> Result<()> {
    let _worker = ACTION.lock().unwrap();
    let archive = fixture("LocalPaste")?;
    for _ in 0..2 {
        let plugin = Plugin::load(Some(archive.path()))?;
        let snapshot = Snapshot::with_editor("test", "f", None, "one two", &[(3, 0), (4, 7)], 0)?;
        let edit = plugin.execute(0, snapshot, true)?.edit.unwrap();
        assert_eq!(edit.text, "A😀 B");
        assert_eq!(edit.selections, [(5, 5), (7, 7)]);
    }
    Ok(())
}

#[test]
#[ignore = "Checks PSI commits with and without a syntax tree in the action JVM"]
fn commits_plain_text_without_reusing_stale_syntax() -> Result<()> {
    let _worker = ACTION.lock().unwrap();
    let archive = fixture("CommitText")?;
    let run = |parsed| {
        let mut input = Snapshot::with_editor(
            "test",
            "f",
            Some(Path::new("/example/f")),
            "abc",
            &[(1, 1)],
            0,
        )?;
        if parsed {
            input.push(0, 0, 3, "token")?;
        }
        Plugin::load(Some(archive.path()))?.execute(0, input, true)
    };
    assert!(
        run(true)
            .err()
            .unwrap()
            .to_string()
            .contains("Reparsing requires")
    );
    let edit = run(false)?.edit.unwrap();
    assert_eq!(edit.text, "😃abc!");
    assert_eq!(edit.selections, [(5, 5)]);
    Ok(())
}

#[test]
#[ignore = "Checks Swing focus traversal, link activation and text ranges in a Java action"]
fn dialog_controls_follow_dynamic_focus_order() -> Result<()> {
    let _worker = ACTION.lock().unwrap();
    let archive = fixture("FocusOrder")?;
    let result = Plugin::load(Some(archive.path()))?.execute(
        0,
        Snapshot::new("test", "f", "one", 0)?,
        true,
    )?;
    assert_eq!(result.edit.unwrap().text, "two");
    Ok(())
}

#[test]
#[ignore = "Checks detached Swing editor and viewer sharing without changing active PSI"]
fn preview_document_is_isolated_from_active_editor() -> Result<()> {
    let _worker = ACTION.lock().unwrap();
    let archive = fixture("DetachedPreview")?;
    let result = Plugin::load(Some(archive.path()))?.execute(
        0,
        Snapshot::new("test", "f", "original", 0)?,
        false,
    )?;
    assert!(
        matches!(result.panel.unwrap().rows.as_slice(), [Row::Label(text)] if text == "updated")
    );
    assert!(result.edit.is_none());
    Ok(())
}

#[test]
#[ignore = "Checks language metadata and Swing border geometry in the Java worker"]
fn language_and_markup_metadata_are_scoped_to_the_editor() -> Result<()> {
    let _worker = ACTION.lock().unwrap();
    let archive = fixture("EditorMetadata")?;
    let panel = Plugin::load(Some(archive.path()))?
        .run(0, Snapshot::new("test", "sample.TS", "abc", 0)?)?;
    assert!(matches!(panel.rows.as_slice(), [Row::Label(text)] if text == "TypeScript"));
    Ok(())
}

#[test]
#[ignore = "Checks lexical expansion with multiple carets and combining marks"]
fn select_word_expands_acronyms_and_keeps_unicode_offsets() -> Result<()> {
    let _worker = ACTION.lock().unwrap();
    let archive = fixture("WordSelection")?;
    let text = "myHTTPServer 😀cafe\u{301}Value";
    let value = text.find("Value").unwrap();
    let input = Snapshot::with_editor(
        "test",
        "f",
        None,
        text,
        &[(4, 4), (value + 1, value + 1)],
        1,
    )?;
    let edit = Plugin::load(Some(archive.path()))?
        .execute(0, input, true)?
        .edit
        .unwrap();
    assert_eq!(edit.text, text);
    assert_eq!(edit.selections, [(0, 12), (value, text.len())]);
    assert_eq!(edit.primary, 1);
    Ok(())
}

#[test]
#[ignore = "Checks literal search and merged duplicate selections in the Java worker"]
fn occurrence_search_preserves_primary_direction_when_merging() -> Result<()> {
    let _worker = ACTION.lock().unwrap();
    let archive = fixture("FindOccurrences")?;
    let text = "Test testing test";
    let edit = Plugin::load(Some(archive.path()))?
        .execute(0, Snapshot::new("test", "f", text, 0)?, true)?
        .edit
        .unwrap();
    assert_eq!(edit.text, text);
    assert_eq!(edit.selections, [(4, 0), (13, 17)]);
    assert_eq!(edit.primary, 0);
    Ok(())
}

#[test]
#[ignore = "Runs an action with a declared extension"]
fn action_loads_bindings_before_class_initialization() -> Result<()> {
    let _worker = ACTION.lock().unwrap();
    let archive = fixture_with_descriptor(
        "BoundAction",
        r#"<idea-plugin>
        <id>demo.bound</id>
        <extensionPoints><extensionPoint qualifiedName="demo.provider" interface="java.lang.Object"/></extensionPoints>
        <extensions defaultExtensionNs="demo"><provider implementation="BoundAction$Provider"/></extensions>
        <extensions defaultExtensionNs="com.intellij"><remoteServer.type implementation="BoundAction$Server"/></extensions>
        <actions><action id="demo.inspect" class="BoundAction"/></actions>
    </idea-plugin>"#,
    )?;
    let plugin = Plugin::load(Some(archive.path()))?;
    assert_eq!(plugin.action_bindings().len(), 2);
    let response = plugin.execute(0, Snapshot::new("Example", "test.txt", "abc", 0)?, true)?;
    assert!(response.edit.is_some());
    Ok(())
}

#[test]
#[ignore = "Runs an interactive dialog in the pooled Java worker"]
fn modal_waits_for_confirmation_without_blocking_another_window() -> Result<()> {
    use potpourri::bridge::windows::{Control, Session};
    let archive = fixture_with_descriptor(
        "ModalWindow",
        r#"<idea-plugin><id>test.window.modal</id><extensions defaultExtensionNs="com.intellij">
        <toolWindow id="Modal" factoryClass="ModalWindow"/></extensions></idea-plugin>"#,
    )?;
    let spec = &potpourri::contributions::inspect(archive.path())?.windows[0];
    let mut first = Session::open_shared(archive.path(), spec, "First project")?;
    let mut other = Session::open_shared(archive.path(), spec, "Other project")?;
    assert_eq!(first.process_id(), other.process_id());

    first.click(0)?;
    assert_eq!(first.controls[0], Control::Tab("Confirm fixture".into()));
    assert!(first.click(2).is_err());
    assert!(first.set_text(1, "invalid\ntext").is_err());
    assert!(first.set_text(0, "button").is_err());
    first.set_text(1, "café 🐳")?;
    assert!(first.controls.contains(&Control::TextField {
        index: 1,
        label: "Fixture value".into(),
        value: "café 🐳".into(),
        enabled: true,
    }));
    other.snapshot()?;
    assert_eq!(other.controls[1], Control::Label("Ready".into()));
    let nested = other.click(0);
    assert!(
        nested.is_err(),
        "Unexpected nested result {nested:?}: {:?}",
        other.controls
    );
    first.click(0)?;
    first.click(2)?;
    assert_eq!(first.controls[0], Control::Tab("Confirm fixture".into()));
    assert!(
        first
            .controls
            .contains(&Control::Label("Review the selection".into()))
    );
    first.click(2)?;
    assert_eq!(first.controls[1], Control::Label("Accepted".into()));
    assert_eq!(other.controls[1], Control::Label("Ready".into()));

    first.click(0)?;
    first.click(3)?;
    assert_eq!(first.controls[1], Control::Label("Cancelled".into()));
    first.click(0)?;
    drop(first);
    other.click(0)?;
    other.click(3)?;
    assert_eq!(other.controls[1], Control::Label("Cancelled".into()));
    Ok(())
}

#[test]
#[ignore = "Runs asynchronous confirmations in two pooled Java windows"]
fn asynchronous_confirmations_keep_their_owner_and_result() -> Result<()> {
    use potpourri::bridge::windows::{Control, Session};
    use std::time::{Duration, Instant};
    let _worker = ACTION.lock().unwrap();
    let archive = fixture_with_descriptor(
        "ConfirmationWindow",
        r#"<idea-plugin><id>test.window.confirmation</id><extensions defaultExtensionNs="com.intellij">
        <toolWindow id="Confirmation" factoryClass="ConfirmationWindow"/></extensions></idea-plugin>"#,
    )?;
    let spec = &potpourri::contributions::inspect(archive.path())?.windows[0];
    let mut first = Session::open_shared(archive.path(), spec, "First project")?;
    let mut other = Session::open_shared(archive.path(), spec, "Other project")?;

    fn wait(window: &mut Session, expected: Control) -> Result<()> {
        let deadline = Instant::now() + Duration::from_secs(5);
        while !window.controls.contains(&expected) {
            anyhow::ensure!(Instant::now() < deadline, "Missing control: {expected:?}");
            std::thread::sleep(Duration::from_millis(20));
            window.snapshot()?;
        }
        Ok(())
    }

    first.click(0)?;
    wait(&mut first, Control::Tab("Confirm later".into()))?;
    other.snapshot()?;
    assert_eq!(other.controls[1], Control::Label("Ready".into()));
    first.click(1)?;
    wait(&mut first, Control::Label("Declined".into()))?;

    first.click(1)?;
    wait(&mut first, Control::Tab("Confirm later".into()))?;
    other.snapshot()?;
    assert_eq!(other.controls[1], Control::Label("Ready".into()));
    first.click(0)?;
    wait(&mut first, Control::Label("Accepted".into()))?;

    first.click(1)?;
    wait(&mut first, Control::Tab("Confirm later".into()))?;
    drop(first);
    other.click(0)?;
    wait(&mut other, Control::Tab("Confirm later".into()))?;
    other.click(1)?;
    wait(&mut other, Control::Label("Declined".into()))?;
    Ok(())
}

#[test]
#[ignore = "Runs an asynchronous console in a pooled Java worker"]
fn console_streams_output_without_leaking_to_another_window() -> Result<()> {
    use potpourri::bridge::windows::{Control, Session};
    use std::time::{Duration, Instant};

    let archive = fixture_with_descriptor(
        "ConsoleWindow",
        r#"<idea-plugin><id>test.window.console</id><extensions defaultExtensionNs="com.intellij">
        <toolWindow id="Console" factoryClass="ConsoleWindow"/></extensions></idea-plugin>"#,
    )?;
    let spec = &potpourri::contributions::inspect(archive.path())?.windows[0];
    let mut first = Session::open_shared(archive.path(), spec, "First project")?;
    let mut other = Session::open_shared(archive.path(), spec, "Other project")?;
    let marker = Control::Label("output from First project".into());
    let watch = first.watcher();

    assert_eq!(first.process_id(), other.process_id());
    first.click(0)?;
    let deadline = Instant::now() + Duration::from_secs(3);
    while !first.controls.contains(&marker) {
        anyhow::ensure!(
            Instant::now() < deadline,
            "Console update was not delivered"
        );
        if watch.changes_pending()? {
            first.snapshot()?;
        } else {
            std::thread::sleep(Duration::from_millis(10));
        }
    }
    assert!(!other.watcher().changes_pending()?);
    other.snapshot()?;
    assert!(!other.controls.contains(&marker));
    let output_link = Control::Button {
        index: 2,
        label: "output".into(),
        enabled: true,
    };
    assert!(first.controls.contains(&output_link));
    assert!(!other.controls.contains(&output_link));
    first.click(2)?;
    let visited = Control::Label("output from First project\nHandled in First project".into());
    let deadline = Instant::now() + Duration::from_secs(3);
    while !first.controls.contains(&visited) {
        anyhow::ensure!(Instant::now() < deadline, "Console hyperlink callback did not run");
        if watch.changes_pending()? {
            first.snapshot()?;
        } else {
            std::thread::sleep(Duration::from_millis(10));
        }
    }


    first.click(1)?;
    let deadline = Instant::now() + Duration::from_secs(3);
    while first.controls.contains(&visited) || first.controls.contains(&output_link) {
        anyhow::ensure!(Instant::now() < deadline, "Console clear was not delivered");
        if watch.changes_pending()? {
            first.snapshot()?;
        } else {
            std::thread::sleep(Duration::from_millis(10));
        }
    }
    Ok(())
}
