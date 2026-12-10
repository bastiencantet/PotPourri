//! Inspect window dependencies without running any plugin code.
use anyhow::{Context, Result};
use potpourri::{bridge::windows::WindowDependencies, contributions::inspect};
use std::path::PathBuf;

fn main() -> Result<()> {
    let mut args = std::env::args_os().skip(1).map(PathBuf::from);
    let root = inspect(&args.next().context("Expected a root archive")?)?;
    let dependencies = WindowDependencies::resolve(&root, args.collect())?;
    for path in dependencies.paths() {
        println!("{}", path.display());
    }
    Ok(())
}
