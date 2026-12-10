//! Inspect plugin window entry points and supported actions without loading Java code.
use potpourri::{bridge::Plugin, contributions::inspect};
use serde_json::json;
use std::path::PathBuf;

fn main() -> anyhow::Result<()> {
    for path in std::env::args_os().skip(1).map(PathBuf::from) {
        let manifest = inspect(&path)?;
        let mut bindings = Vec::new();
        let mut metadata = std::collections::BTreeMap::new();
        let (mut actions, load_error) = match Plugin::load(Some(&path)) {
            Ok(plugin) => {
                bindings = plugin.action_bindings().to_vec();
                for (index, class) in plugin.actions.iter().enumerate() {
                    let (id, owner) = plugin.action_metadata(index).expect("Action metadata");
                    metadata
                        .entry(class.clone())
                        .or_insert_with(|| json!([class, id, plugin.labels[index], owner]));
                }
                (plugin.actions, None)
            }
            Err(error) => (Vec::new(), Some(format!("{error:#}"))),
        };
        actions.sort();
        actions.dedup();
        let windows = manifest.windows.iter().filter(|w| !w.factory.is_empty()).map(|w| json!({
            "name":w.id, "factory":w.factory, "providers":w.services, "servers":w.servers, "extensions":w.extensions
        })).collect::<Vec<_>>();
        println!(
            "{}",
            json!({"file": path, "bindings":bindings, "metadata":metadata, "load_error":load_error, "actions":actions, "windows":windows})
        );
    }
    Ok(())
}
