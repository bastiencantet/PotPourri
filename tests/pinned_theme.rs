use std::path::PathBuf;

#[test]
#[ignore = "requires the digest-verified One Dark Theme 6.2.5 archive"]
fn local_plugin_one_dark_converts_all_declared_variants() -> anyhow::Result<()> {
    let path = PathBuf::from(
        std::env::var_os("POTPOURRI_ONE_DARK_ARCHIVE")
            .expect("Set POTPOURRI_ONE_DARK_ARCHIVE to the pinned 11938-1091393.zip"),
    );
    let imported = potpourri::import(&path)?;
    assert_eq!(
        imported.names,
        [
            "One Dark (IntelliJ)",
            "One Dark Islands (IntelliJ)",
            "One Dark Vivid (IntelliJ)",
            "One Dark Vivid Islands (IntelliJ)",
        ],
    );
    let theme: serde_json::Value = serde_json::from_str(&imported.json)?;
    let variants = theme["themes"].as_array().expect("themes array");
    assert_eq!(variants.len(), imported.names.len());
    for (name, variant) in imported.names.iter().zip(variants) {
        assert_eq!(variant["name"], name.as_str());
        assert_eq!(variant["appearance"], "dark");
        let style = variant["style"].as_object().expect("theme style");
        assert!(style["editor.background"].is_string());
        assert!(style["editor.foreground"].is_string());
        println!("{name}: {} style entries", style.len());
    }
    Ok(())
}
