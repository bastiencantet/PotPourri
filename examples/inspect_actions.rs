//! Check action discovery without starting Java or running plugin code.
use potpourri::bridge::Plugin;
use std::path::PathBuf;

fn main() {
    for argument in std::env::args_os().skip(1) {
        let path = PathBuf::from(argument);
        match Plugin::load(Some(&path)) {
            Ok(plugin) => println!(
                "{}: {} candidate actions, {} native (execution unverified)",
                path.display(),
                plugin.actions.len(),
                plugin.native.iter().flatten().count()
            ),
            Err(error) => println!("{}: {error:#}", path.display()),
        }
    }
}
