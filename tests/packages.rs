use anyhow::Result;
use potpourri::bridge::{NativeAction, Plugin};
use std::io::{Cursor, Write};
use zip::{ZipWriter, write::FileOptions};

fn zip(entries: &[(&str, &[u8])]) -> Result<Vec<u8>> {
    let mut writer = ZipWriter::new(Cursor::new(Vec::new()));
    for (name, data) in entries {
        writer.start_file(*name, FileOptions::default())?;
        writer.write_all(data)?;
    }
    Ok(writer.finish()?.into_inner())
}

fn load(data: &[u8]) -> Result<Plugin> {
    let mut file = tempfile::NamedTempFile::new()?;
    file.write_all(data)?;
    Plugin::load(Some(file.path()))
}

#[test]
fn discovers_unicode_classes_across_libraries_and_maps_only_known_ids() -> Result<()> {
    let actions = (0..60)
        .map(|i| format!(r#"<action class="demo.Ç{i}" id="test{i}"/>"#))
        .collect::<String>();
    let xml = format!(
        r#"<idea-plugin><id>String Manipulation</id><actions>{actions}<action class="demo.Snake" id="StringManipulation.ToSnakeCase" text="Wrong label"/></actions></idea-plugin>"#
    );
    let main = zip(&[
        ("META-INF/plugin.xml", xml.as_bytes()),
        ("demo/Snake.class", b""),
    ])?;
    let names = (0..60)
        .map(|i| format!("demo/Ç{i}.class"))
        .collect::<Vec<_>>();
    let files = names
        .iter()
        .map(|name| (name.as_str(), b"".as_slice()))
        .collect::<Vec<_>>();
    let library = zip(&files)?;
    let plugin = load(&zip(&[
        ("Demo/lib/support.jar", &library),
        ("Demo/lib/main.jar", &main),
    ])?)?;
    assert_eq!(plugin.actions.len(), 61);
    assert_eq!(
        plugin.native.iter().flatten().collect::<Vec<_>>(),
        [&NativeAction::Snake]
    );
    assert_eq!(
        plugin.labels.first().map(String::as_str),
        Some("To snake_case")
    );
    let other = xml.replace("String Manipulation", "Unknown");
    let other = load(&zip(&[
        ("META-INF/plugin.xml", other.as_bytes()),
        ("demo/Snake.class", b""),
    ])?)?;
    assert_eq!(other.native, [None]);
    Ok(())
}

#[test]
fn rejects_ambiguous_packages_and_missing_classes() -> Result<()> {
    let jar = zip(&[(
        "META-INF/plugin.xml",
        br#"<idea-plugin><actions><action class="demo.Missing"/></actions></idea-plugin>"#,
    )])?;
    assert!(load(&jar).is_err());
    let package = zip(&[("lib/a.jar", &jar), ("lib/b.jar", &jar)])?;
    assert!(
        load(&package)
            .err()
            .is_some_and(|e| e.to_string().contains("Multiple plugin descriptors"))
    );
    Ok(())
}

#[test]
fn skips_dynamic_providers_without_losing_static_colors() -> Result<()> {
    let data=zip(&[("META-INF/plugin.xml",br#"<idea-plugin><name>Test</name><extensions><themeProvider path="empty.json"/><themeProvider path="dark.json"/></extensions></idea-plugin>"#),("empty.json",br#"{"name":"Custom"}"#),("dark.json",br##"{"name":"Dark","ui":{"Panel.background":"#112233"}}"##)])?;
    let mut file = tempfile::NamedTempFile::new()?;
    file.write_all(&data)?;
    assert_eq!(potpourri::import(file.path())?.names, ["Dark (IntelliJ)"]);
    Ok(())
}
