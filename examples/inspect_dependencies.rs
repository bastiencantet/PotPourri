//! Inspect window dependencies without running any plugin code.
use anyhow::{Context, Result};
use potpourri::{bridge::windows::WindowDependencies, contributions::inspect};
use std::path::PathBuf;

fn main() -> Result<()> {
    let mut args = std::env::args_os().skip(1).map(PathBuf::from);
    let first = args.next().context("Expected a root archive")?;
    let describe = first == std::path::Path::new("--describe");
    let path = if describe {
        args.next().context("Expected a root archive")?
    } else {
        first
    };
    let root = inspect(&path)?;
    if describe {
        let mut required: Vec<_> = root.requires.iter().collect();
        required.sort_unstable();
        for requirement in required {
            println!("required	{requirement}");
        }
        for module in &root.optional_modules {
            println!("optional-content	{module}");
            for requirement in &root.optional_module_requirements[module] {
                println!("optional-content-requires	{module}	{requirement}");
            }
        }
        for dependency in &root.optional_dependencies {
            println!(
                "optional	{}	{}",
                dependency.requirement,
                dependency.config_file.as_deref().unwrap_or("")
            );
        }
    }
    let dependencies = WindowDependencies::resolve(&root, args.collect())?;
    for path in dependencies.paths() {
        println!("{}", path.display());
    }
    Ok(())
}
