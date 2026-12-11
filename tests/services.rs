use anyhow::Result;
use potpourri::{
    bridge::windows::{Control, ServiceRole, ServiceRow, Session},
    contributions::inspect,
};
use std::io::Write;

#[test]
#[ignore = "Runs the bundled Java demo"]
fn services_expand_select_and_refresh() -> Result<()> {
    let mut file = tempfile::Builder::new().suffix(".jar").tempfile()?;
    let bytes = include_bytes!(concat!(env!("OUT_DIR"), "/demo.jar"));
    let mut demo = zip::ZipArchive::new(std::io::Cursor::new(bytes))?;
    let mut writer = zip::ZipWriter::new(&mut file);
    for index in 0..demo.len() {
        let mut entry = demo.by_index(index)?;
        if entry.name() == "META-INF/plugin.xml" {
            writer.start_file(entry.name(), zip::write::FileOptions::default())?;
            let xml = std::io::read_to_string(&mut entry)?;
            writer.write_all(
                xml.replace(
                    "</extensions>",
                    r#"<serviceViewContributor implementation="missing.Provider"/></extensions>"#,
                )
                .as_bytes(),
            )?;
        } else {
            writer.raw_copy_file(entry)?;
        }
    }
    writer.finish()?;
    drop(writer);
    let spec = inspect(file.path())?
        .windows
        .into_iter()
        .find(|s| !s.services.is_empty())
        .unwrap();

    let mut session = Session::open(file.path(), &spec, "Test")?;
    let has = |s: &Session, role, text: &str| {
        s.controls.iter().any(
            |c| matches!(c, Control::Service(row) if row.role==role && row.label.contains(text)),
        )
    };
    assert!(has(&session, ServiceRole::ServerType, "Local engine"));
    assert!(has(&session, ServiceRole::Error, "missing.Provider"));
    assert!(session.service_action(0, true).is_err());
    session.click(1)?;
    assert!(session.controls.iter().any(|c| matches!(
        c,
        Control::Service(ServiceRow {
            role: ServiceRole::Branch,
            expanded: true,
            depth: 0,
            ..
        })
    )));
    session.service_action(2, false)?;
    assert!(session.controls.iter().any(|c| matches!(
        c,
        Control::Service(ServiceRow {
            role: ServiceRole::Item,
            selected: true,
            depth: 1,
            ..
        })
    )));
    session.service_action(2, true)?;
    assert!(
        session.controls.iter().any(|control| matches!(control,
        Control::Button { label, enabled: true, .. } if label == "Inventory action for Test")),
        "{:?}",
        session.controls
    );
    let selected = Control::Label("Selected local".into());
    assert!(
        session.controls.contains(&selected),
        "{:?}",
        session.controls
    );
    session.click(0)?;
    assert!(!session.controls.contains(&selected));
    let button = |session: &Session, role| {
        session
            .controls
            .iter()
            .find_map(|control| match control {
                Control::Service(row) if row.role == role => row.index,
                _ => None,
            })
            .expect("Server configuration button")
    };
    assert!(has(&session, ServiceRole::Item, "local"));
    session.click(button(&session, ServiceRole::Add))?;
    assert!(has(&session, ServiceRole::Item, "Local engine"));
    session.click(button(&session, ServiceRole::Remove))?;
    assert!(!has(&session, ServiceRole::Item, "Local engine"));
    assert!(has(&session, ServiceRole::Item, "local"));
    session.click(1)?;
    session.click(0)?;
    assert!(!has(&session, ServiceRole::Item, "local"));
    Ok(())
}

#[test]
#[ignore = "Requires JDK 17 or newer"]
fn rpc_resolves_only_registered_backends_in_the_current_session() -> Result<()> {
    use std::process::Command;
    let host = std::path::Path::new(concat!(env!("OUT_DIR"), "/java.jar"));
    let jar = zip::ZipArchive::new(std::fs::File::open(host)?)?;
    assert!(
        !jar.file_names()
            .any(|name| name.starts_with("kotlin/") || name.starts_with("kotlinx/"))
    );
    let dir = tempfile::tempdir()?;
    assert!(
        Command::new("javac")
            .args(["--release", "17", "-proc:none", "-cp"])
            .arg(host)
            .arg("-d")
            .arg(dir.path())
            .args([
                "java/kotlin/coroutines/Continuation.java",
                "java/kotlin/jvm/functions/Function0.java",
                "tests/java/RpcTest.java"
            ])
            .status()?
            .success()
    );
    assert!(
        Command::new("java")
            .arg("-cp")
            .arg(std::env::join_paths([host, dir.path()])?)
            .arg("RpcTest")
            .status()?
            .success()
    );
    Ok(())
}

#[test]
#[ignore = "Runs two independent service windows in one Java process"]
fn service_selection_stays_in_its_own_window() -> Result<()> {
    let mut file = tempfile::Builder::new().suffix(".jar").tempfile()?;
    file.write_all(include_bytes!(concat!(env!("OUT_DIR"), "/demo.jar")))?;
    let spec = inspect(file.path())?
        .windows
        .into_iter()
        .find(|s| !s.services.is_empty())
        .unwrap();
    let mut first = Session::open_shared(file.path(), &spec, "▸ Test · λ")?;
    let mut second = Session::open_shared(file.path(), &spec, "Other")?;
    assert_eq!(first.process_id(), second.process_id());
    first.click(1)?;
    first.service_action(2, false)?;
    assert!(
        first
            .controls
            .iter()
            .any(|c| matches!(c, Control::Service(r) if r.label == "▸ Test · λ" && r.expanded))
    );
    second.service_action(1, false)?;
    assert!(second.controls.iter().any(
        |c| matches!(c, Control::Service(r) if r.selected && !r.expanded && r.label == "Other")
    ));
    assert!(
        !second
            .controls
            .contains(&Control::Label("Selected local".into()))
    );
    first.click(1)?;
    assert!(
        !first
            .controls
            .contains(&Control::Label("Selected local".into()))
    );
    Ok(())
}
