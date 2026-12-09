//! Run only with the bundled counter demo. This executes Java without a sandbox.
use anyhow::{Result, ensure};
use potpourri::{
    bridge::windows::{Control, Session},
    contributions::inspect,
};
use std::{
    collections::BTreeSet,
    path::PathBuf,
    process::Command,
    thread::sleep,
    time::{Duration, Instant},
};

fn rss(pid: u32) -> Option<u64> {
    let out = Command::new("ps")
        .args(["-p", &pid.to_string(), "-o", "rss="])
        .output()
        .ok()?;
    String::from_utf8_lossy(&out.stdout).trim().parse().ok()
}
fn main() -> Result<()> {
    let paths = std::env::args_os()
        .skip(1)
        .map(PathBuf::from)
        .collect::<Vec<_>>();
    ensure!(!paths.is_empty(), "Supply trusted counter demo JARs");
    let mut shared_pid = 0;
    for shared in [false, true] {
        let mut sessions = Vec::new();
        let mut pids = BTreeSet::new();
        for (index, path) in paths.iter().enumerate() {
            let spec = inspect(path)?.windows.remove(0);
            let name = format!("Workspace {index}");
            let start = Instant::now();
            let mut session = if shared {
                Session::open_shared(path, &spec, &name)?
            } else {
                Session::open(path, &spec, &name)?
            };
            let elapsed = start.elapsed().as_millis();
            for _ in 0..=index {
                session.click(0)?;
            }
            assert_eq!(
                session.controls[1],
                Control::Label(format!("Count {}", index + 1))
            );
            pids.insert(session.process_id());
            if shared {
                shared_pid = session.process_id();
            }
            sessions.push(session);
            ensure!(
                pids.len() == if shared { 1 } else { index + 1 },
                "Unexpected process count"
            );
            let memory = pids.iter().map(|pid| rss(*pid).unwrap()).sum::<u64>();
            println!(
                "shared={shared} windows={} JVMs={} RSS={:.1} MiB open={elapsed} ms",
                index + 1,
                pids.len(),
                memory as f64 / 1024.
            );
        }
        for (index, session) in sessions.iter_mut().enumerate() {
            session.click(0)?;
            assert_eq!(
                session.controls[1],
                Control::Label(format!("Count {}", index + 2))
            );
        }
        drop(sessions);
        if !shared {
            sleep(Duration::from_millis(600));
            ensure!(
                pids.iter().all(|pid| rss(*pid).is_none()),
                "Dedicated workers did not stop"
            );
        }
    }
    let start = Instant::now();
    sleep(Duration::from_secs(2));
    ensure!(rss(shared_pid).is_some(), "Worker closed too early");
    while rss(shared_pid).is_some() && start.elapsed() < Duration::from_secs(70) {
        sleep(Duration::from_millis(250));
    }
    println!(
        "Idle shutdown after {:.2} seconds",
        start.elapsed().as_secs_f64()
    );
    ensure!(
        start.elapsed().as_secs() >= 60 && rss(shared_pid).is_none(),
        "Idle timeout failed"
    );
    Ok(())
}
