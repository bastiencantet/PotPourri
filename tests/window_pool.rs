//! Exercise real class loaders in the shared JVM with the bundled demo only.
use anyhow::Result;
use potpourri::{
    bridge::windows::{Control, Session},
    contributions::inspect,
};
use std::io::Write;
use zip::{ZipWriter, write::FileOptions};

#[test]
#[ignore = "Runs the bundled Java fixture"]
fn missing_factory_leaves_the_existing_window_usable() -> Result<()> {
    let mut file = tempfile::NamedTempFile::new()?;
    file.write_all(include_bytes!(concat!(env!("OUT_DIR"), "/demo.jar")))?;
    let spec = inspect(file.path())?.windows.remove(0);
    let mut first = Session::open_shared(file.path(), &spec, "First")?;
    let missing = tempfile::NamedTempFile::new()?;
    let mut zip = ZipWriter::new(missing.reopen()?);
    zip.start_file("META-INF/plugin.xml", FileOptions::default())?;
    zip.write_all(br#"<idea-plugin><id>demo.missing</id><extensions defaultExtensionNs="com.intellij"><toolWindow id="Missing" factoryClass="demo.CounterWindow"/></extensions></idea-plugin>"#)?;
    zip.finish()?;
    let broken = inspect(missing.path())?.windows.remove(0);
    // The other plugin defines this class. Resolving it here would expose a loader leak.
    let Err(error) = Session::open_shared(missing.path(), &broken, "Second") else {
        panic!("A missing class was resolved from another plugin")
    };
    assert!(
        error.to_string().contains("ClassNotFoundException"),
        "{error:#}"
    );
    first.click(0)?;
    assert_eq!(first.controls[1], Control::Label("Count 1".into()));
    let mut second = Session::open_shared(file.path(), &spec, "Third")?;
    assert_eq!(first.process_id(), second.process_id());
    assert_eq!(second.controls[1], Control::Label("Count 0".into()));
    second.click(0)?;
    Ok(())
}
