//! Нова версія самого лаунчера: качаємо, перевіряємо суму, міняємо файл і перезапускаємо.
use super::channel::LauncherFile;
use super::net::{self, Progress};
use super::{Res, file_error};
use std::fs;

fn numbers(version: &str) -> Vec<u32> {
    version.split('.').map(|p| p.parse().unwrap_or(0)).collect()
}

pub fn newer(file: &LauncherFile) -> bool {
    cfg!(windows) && numbers(&file.version) > numbers(env!("CARGO_PKG_VERSION"))
}

fn old() -> Option<std::path::PathBuf> {
    Some(std::env::current_exe().ok()?.with_extension("old"))
}

pub fn clean() {
    if let Some(path) = old().filter(|p| p.exists()) {
        let _ = fs::remove_file(path);
    }
}

pub fn install(file: &LauncherFile, progress: &Progress) -> Res<()> {
    progress.reset();
    progress.stage("Оновлюю лаунчер");
    let exe = std::env::current_exe().map_err(|e| e.to_string())?;
    let fresh = exe.with_extension("fresh");
    let task = file.remote.task(fresh.clone());
    progress.total.store(task.size, std::sync::atomic::Ordering::Relaxed);
    if !task.ready(true) {
        net::download(std::slice::from_ref(&task), progress)?;
    }
    let previous = old().ok_or("Не вдалося знайти файл лаунчера")?;
    let _ = fs::remove_file(&previous);
    fs::rename(&exe, &previous).map_err(|e| file_error("замінити лаунчер", &exe, &e))?;
    if let Err(e) = fs::rename(&fresh, &exe) {
        let _ = fs::rename(&previous, &exe);
        return Err(file_error("замінити лаунчер", &exe, &e));
    }
    std::process::Command::new(&exe).spawn().map(|_| ()).map_err(|e| file_error("запустити лаунчер", &exe, &e))
}

#[cfg(test)]
mod tests {
    #[test]
    fn versions_compare_as_numbers() {
        assert!(super::numbers("1.10.0") > super::numbers("1.9.3"));
        assert!(super::numbers("1.0.0") == super::numbers("1.0.0"));
    }
}
