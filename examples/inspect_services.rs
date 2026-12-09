//! Read only the service modules used by native adapters. Never load plugin bytecode.
use anyhow::{Context, Result, ensure};
use roxmltree::Document;
use serde_json::json;
use sha2::{Digest, Sha256};
use std::{
    collections::BTreeSet,
    fs::File,
    io::{Cursor, Read, Seek},
};
use zip::ZipArchive;

fn read<R: Read + Seek>(zip: &mut ZipArchive<R>, name: &str, limit: u64) -> Result<Vec<u8>> {
    let mut bytes = Vec::new();
    zip.by_name(name)?.take(limit + 1).read_to_end(&mut bytes)?;
    ensure!(bytes.len() as u64 <= limit, "Oversized resource: {name}");
    Ok(bytes)
}
fn main() -> Result<()> {
    let mut reports = Vec::new();
    for path in std::env::args_os().skip(1) {
        let mut bytes = Vec::new();
        File::open(path)?
            .take(32 * 1024 * 1024 + 1)
            .read_to_end(&mut bytes)?;
        ensure!(bytes.len() <= 32 * 1024 * 1024, "Oversized archive");
        let digest = format!("{:x}", Sha256::digest(&bytes));
        let mut zip = ZipArchive::new(Cursor::new(bytes))?;
        let root = ["clouds-docker-impl", "clouds-kubernetes"]
            .into_iter()
            .find(|r| zip.file_names().any(|f| f == format!("{r}/lib/{r}.jar")))
            .context("Unknown service layout")?;
        let main = read(&mut zip, &format!("{root}/lib/{root}.jar"), 16 << 20)?;
        let mut jar = ZipArchive::new(Cursor::new(main))?;
        let xml = read(&mut jar, "META-INF/plugin.xml", 1 << 20)?;
        let doc = Document::parse(std::str::from_utf8(&xml)?)?;
        let field = |tag: &str| {
            doc.root_element()
                .children()
                .find(|n| n.has_tag_name(tag))
                .and_then(|n| n.text())
                .unwrap_or_default()
        };
        let id = field("id");
        let module = match id {
            "Docker" => "intellij.clouds.docker",
            "com.intellij.kubernetes" => "intellij.clouds.kubernetes.backend",
            _ => anyhow::bail!("Unrecognized plugin"),
        };
        let jar = read(
            &mut zip,
            &format!("{root}/lib/modules/{module}.jar"),
            16 << 20,
        )?;
        let mut jar = ZipArchive::new(Cursor::new(jar))?;
        let xml = read(&mut jar, &format!("{module}.xml"), 1 << 20)?;
        let actions = Document::parse(std::str::from_utf8(&xml)?)?;
        let ids = actions
            .descendants()
            .filter(|n| n.has_tag_name("action"))
            .filter_map(|n| n.attribute("id"))
            .collect::<BTreeSet<_>>();
        let deps = doc
            .descendants()
            .filter(|n| n.parent().is_some_and(|p| p.has_tag_name("dependencies")))
            .filter_map(|n| n.attribute("id").or_else(|| n.attribute("name")))
            .collect::<BTreeSet<_>>();
        reports.push(json!({"plugin":id,"version":field("version"),"sha256":digest,"dependencies":deps,"module":module,"actions":ids}));
    }
    ensure!(!reports.is_empty(), "Supply plugin archives");
    println!("{}", serde_json::to_string_pretty(&reports)?);
    Ok(())
}
