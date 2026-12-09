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
    Ok(())
}
