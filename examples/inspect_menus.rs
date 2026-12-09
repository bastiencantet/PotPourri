fn main() -> anyhow::Result<()> {
    for file in std::env::args_os().skip(1) {
        let c = potpourri::contributions::inspect(std::path::Path::new(&file))?;
        println!(
            "{file:?}: {} actions; windows {:?}; groups {:?}",
            c.actions,
            c.windows,
            c.menus.keys()
        );
        for name in ["ToolsMenu.Services", "EditMenu"] {
            if let Some(items) = c.menus.get(name) {
                println!("{items:?}")
            }
        }
    }
    Ok(())
}
