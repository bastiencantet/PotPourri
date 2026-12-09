use potpourri::contributions::{Item, inspect};
use std::io::{Cursor, Write};
use zip::{ZipWriter, write::FileOptions};

fn archive(entries: &[(&str, &[u8])]) -> Vec<u8> {
    let mut z = ZipWriter::new(Cursor::new(Vec::new()));
    for (name, data) in entries {
        z.start_file(*name, FileOptions::default()).unwrap();
        z.write_all(data).unwrap();
    }
    z.finish().unwrap().into_inner()
}
#[test]
fn unrecognized_plugin_follows_module_references_and_translations() {
    let root=archive(&[("META-INF/plugin.xml",br#"<idea-plugin><id>example.random</id><content><module name="sample.core"/></content></idea-plugin>"#)]);
    let actions=archive(&[("sample.core.xml",br#"<idea-plugin><actions>
        <group id="Demo" popup="true"><add-to-group group-id="ToolsMenu.Services"/><reference ref="Click"/></group>
        <action id="Click" class="demo.Click"/>
        </actions></idea-plugin>"#),("messages/ExampleBundle.properties",br"group.Demo.text=My Service
action.Click.text=Show\u2026")]);
    let bundle = archive(&[
        ("sample/lib/main.jar", &root),
        ("sample/lib/modules/sample.jar", &actions),
    ]);
    let mut file = tempfile::NamedTempFile::new().unwrap();
    file.write_all(&bundle).unwrap();
    let result = inspect(file.path()).unwrap();
    let Item::Group(name, items) = &result.menus["ToolsMenu.Services"][0] else {
        panic!()
    };
    assert_eq!(name, "My Service");
    assert!(
        matches!(&items[0],Item::Action{label,class,..} if label=="Show…" && class=="demo.Click")
    );
}
#[test]
fn rejects_multiple_plugin_roots() {
    let root = archive(&[("META-INF/plugin.xml", b"<idea-plugin/>")]);
    let mut file = tempfile::NamedTempFile::new().unwrap();
    file.write_all(&archive(&[("lib/a.jar", &root), ("lib/b.jar", &root)]))
        .unwrap();
    assert!(inspect(file.path()).is_err());
}
