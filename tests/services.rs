use anyhow::Result;
use potpourri::{
    bridge::windows::{Control, Session},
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
    assert!(
        session
            .controls
            .contains(&Control::Label("Server type · Local engine (local)".into()))
    );
    assert!(
        session
            .controls
            .iter()
            .any(|c| matches!(c, Control::Label(s) if s.contains("missing.Provider")))
    );
    session.click(1)?;
    session.click(2)?;
    let selected = Control::Label("Selected local".into());
    assert!(
        session.controls.contains(&selected),
        "{:?}",
        session.controls
    );
    session.click(0)?;
    assert!(!session.controls.contains(&selected));
    let button = |session: &Session, prefix: &str| {
        session
            .controls
            .iter()
            .find_map(|control| match control {
                Control::Button {
                    index,
                    label,
                    enabled: true,
                } if label.starts_with(prefix) => Some(*index),
                _ => None,
            })
            .expect("Server configuration button")
    };
    session.click(button(&session, "Add default configuration"))?;
    session.click(1)?;
    assert!(
        session
            .controls
            .iter()
            .any(|c| matches!(c, Control::Button {label, ..} if label.trim() == "Local engine"))
    );
    session.click(button(&session, "Remove session configuration"))?;
    session.click(1)?;
    assert!(
        !session
            .controls
            .iter()
            .any(|c| matches!(c, Control::Button {label, ..} if label.trim() == "Local engine"))
    );
    Ok(())
}

#[test]
#[ignore = "Requires JDK 17 or newer"]
fn rpc_resolves_only_registered_backends_in_the_current_session() -> Result<()> {
    use std::process::Command;
    let host = std::path::Path::new(concat!(env!("OUT_DIR"), "/java.jar"));
    let jar = zip::ZipArchive::new(std::fs::File::open(host)?)?;
    assert!(!jar.file_names().any(|name| name.starts_with("kotlin/")));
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
