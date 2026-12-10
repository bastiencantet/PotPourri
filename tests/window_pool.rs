//! Exercise real class loaders in the shared JVM with the bundled demo only.
use anyhow::Result;
use potpourri::{
    bridge::windows::{Control, Session},
    contributions::inspect,
};
use std::io::Write;
use zip::{ZipWriter, write::FileOptions};

#[test]
#[ignore = "Checks project roots in the shared JVM with the bundled demo"]
fn project_roots_stay_with_their_own_windows() -> Result<()> {
    use potpourri::bridge::windows::{WindowDependencies, WindowMode};

    let mut archive = tempfile::NamedTempFile::new()?;
    archive.write_all(include_bytes!(concat!(env!("OUT_DIR"), "/demo.jar")))?;
    let spec = inspect(archive.path())?.windows.remove(0);
    let first_root = tempfile::tempdir()?;
    let second_root = tempfile::tempdir()?;
    let open = |root: &std::path::Path, marker: &[u8]| -> Result<Session> {
        std::fs::create_dir(root.join("config"))?;
        std::fs::write(root.join("config/scope.txt"), marker)?;
        Session::open_with_project_root(
            archive.path(),
            &spec,
            "Same project name",
            Some(root),
            WindowMode::Shared,
            WindowDependencies::default(),
        )
    };
    let first = open(first_root.path(), b"First project only")?;
    let mut second = open(second_root.path(), b"Second project only")?;
    assert_eq!(first.process_id(), second.process_id());
    let first_marker = Control::Label("First project only".into());
    let second_marker = Control::Label("Second project only".into());
    assert!(first.controls.contains(&first_marker));
    assert!(second.controls.contains(&second_marker));
    assert!(!first.controls.contains(&second_marker));
    assert!(!second.controls.contains(&first_marker));
    drop(first);
    second.snapshot()?;
    assert!(second.controls.contains(&second_marker));
    Ok(())
}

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

#[test]
#[ignore = "Runs two local plugin archives in a dedicated JVM"]
fn dependency_snapshot_survives_archive_replacement() -> Result<()> {
    use potpourri::bridge::windows::{WindowDependencies, WindowMode};
    let mut provider = tempfile::NamedTempFile::new()?;
    provider.write_all(include_bytes!(concat!(env!("OUT_DIR"), "/demo.jar")))?;
    let root = tempfile::NamedTempFile::new()?;
    let mut zip = ZipWriter::new(root.reopen()?);
    zip.start_file("META-INF/plugin.xml", FileOptions::default())?;
    zip.write_all(br#"<idea-plugin><id>demo.client</id><depends>dev.potpourri.outline</depends>
        <extensions defaultExtensionNs="com.intellij"><toolWindow id="Client" factoryClass="demo.CounterWindow"/></extensions></idea-plugin>"#)?;
    zip.finish()?;
    let manifest = inspect(root.path())?;
    let deps = WindowDependencies::resolve(&manifest, vec![provider.path().to_owned()])?;
    assert_eq!(deps.paths().collect::<Vec<_>>(), [provider.path()]);
    std::fs::write(provider.path(), b"replacement")?;
    let mut window = Session::open_with_dependencies(
        root.path(),
        &manifest.windows[0],
        "Test",
        WindowMode::Dedicated,
        deps,
    )?;
    window.click(0)?;
    assert_eq!(window.controls[1], Control::Label("Count 1".into()));
    Ok(())
}
