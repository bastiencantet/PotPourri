//! Invoke the same static readers as the Jzedi store, without launching a JVM.
use potpourri::{bridge::Plugin, contributions, import};
use serde_json::json;
use std::path::PathBuf;

fn main() -> anyhow::Result<()> {
    let path = PathBuf::from(
        std::env::args_os()
            .nth(1)
            .ok_or_else(|| anyhow::anyhow!("Expected package"))?,
    );
    if path == std::path::Path::new("--host-classes") {
        let bytes = include_bytes!(concat!(env!("OUT_DIR"), "/java.jar"));
        let jar = zip::ZipArchive::new(std::io::Cursor::new(bytes))?;
        let classes: Vec<_> = jar
            .file_names()
            .filter_map(|name| name.strip_suffix(".class"))
            .collect();
        println!("{}", json!(classes));
        return Ok(());
    }
    let mut result = json!({"themes":0,"actions":0,"windows":0,"providers":0,"candidates":0});
    if let Ok(theme) = import(&path) {
        result["themes"] = json!(theme.names.len());
    }
    match contributions::inspect(&path) {
        Ok(info) => {
            result["actions"] = json!(info.actions);
            result["windows"] = json!(info.windows.len());
            result["providers"] =
                json!(info.windows.iter().map(|w| w.services.len()).sum::<usize>());
        }
        Err(error) => result["reader_error"] = json!(error.to_string()),
    }
    if let Ok(plugin) = Plugin::load(Some(&path)) {
        result["candidates"] = json!(plugin.actions.len());
    }
    println!("{result}");
    Ok(())
}
