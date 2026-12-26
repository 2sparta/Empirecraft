//! Моди, які гравець додав сам. Лежать окремо, тому оновлення збірки їх не чіпає.
use super::paths::Dirs;
use super::{Res, file_error, net};
use std::fs;
use std::io::Read;
use std::path::Path;

#[derive(Clone, Debug, PartialEq)]
pub struct Extra {
    pub file: String,
    pub on: bool,
    pub ids: Vec<String>,
}

const OFF: &str = ".off";

/// Ідентифікатори модів усередині jar; порожньо, якщо це не мод NeoForge.
pub fn mod_ids(jar: &Path) -> Vec<String> {
    let read = || -> Option<String> {
        let mut zip = zip::ZipArchive::new(fs::File::open(jar).ok()?).ok()?;
        let mut text = String::new();
        zip.by_name("META-INF/neoforge.mods.toml").ok()?.take(1 << 20).read_to_string(&mut text).ok()?;
        Some(text)
    };
    let (mut ids, mut section) = (Vec::new(), String::new());
    for line in read().unwrap_or_default().lines().map(str::trim) {
        if line.starts_with('[') {
            section = line.split(']').next().unwrap_or("").trim_start_matches('[').to_string();
        } else if section == "mods" && let Some((key, value)) = line.split_once('=') && key.trim() == "modId" {
            ids.extend(value.split(['"', '\'']).nth(1).map(String::from));
        }
    }
    ids
}

pub fn list(dirs: &Dirs) -> Vec<Extra> {
    let mut found: Vec<Extra> = fs::read_dir(dirs.extras())
        .into_iter()
        .flatten()
        .flatten()
        .filter_map(|e| {
            let name = e.file_name().into_string().ok()?;
            let file = name.strip_suffix(OFF).unwrap_or(&name).to_string();
            file.ends_with(".jar").then(|| Extra { on: file == name, file, ids: mod_ids(&e.path()) })
        })
        .collect();
    found.sort_by_key(|e| e.file.to_lowercase());
    found
}

/// Додає файл. `pack`: імена модів збірки, щоб не покласти другу копію.
pub fn add(dirs: &Dirs, source: &Path) -> Res<String> {
    let name = source.file_name().and_then(|n| n.to_str()).unwrap_or("").to_string();
    if !name.to_lowercase().ends_with(".jar") {
        return Err("Мод має бути файлом .jar. Архів спершу розпакуйте.".into());
    }
    let ids = mod_ids(source);
    if ids.is_empty() {
        return Err(format!("{name}: це не мод для NeoForge 1.21.1. Такий файл гру зламає, тому я його не додав."));
    }
    if let Some(old) = list(dirs).into_iter().find(|e| e.file != name && e.ids.iter().any(|i| ids.contains(i))) {
        remove(dirs, &old.file)?;
    }
    for entry in fs::read_dir(dirs.game().join("mods")).into_iter().flatten().flatten() {
        let there = entry.file_name().to_string_lossy().into_owned();
        if there != name && !list(dirs).iter().any(|e| e.file == there) && mod_ids(&entry.path()).iter().any(|i| ids.contains(i)) {
            return Err(format!("{name}: такий мод уже є у збірці ({there}). Два однакові гра не запустить."));
        }
    }
    let (folder, target) = (dirs.extras(), dirs.extras().join(&name));
    fs::create_dir_all(&folder).map_err(|e| file_error("створити папку", &folder, &e))?;
    fs::copy(source, &target).map_err(|e| file_error("скопіювати мод", &target, &e))?;
    let _ = fs::remove_file(folder.join(format!("{name}{OFF}")));
    Ok(name)
}

pub fn toggle(dirs: &Dirs, extra: &Extra) -> Res<()> {
    let (plain, off) = (dirs.extras().join(&extra.file), dirs.extras().join(format!("{}{OFF}", extra.file)));
    let (from, to) = if extra.on { (plain, off) } else { (off, plain) };
    fs::rename(&from, &to).map_err(|e| file_error("перейменувати файл", &from, &e))
}

pub fn remove(dirs: &Dirs, file: &str) -> Res<()> {
    for path in [dirs.extras().join(file), dirs.extras().join(format!("{file}{OFF}"))] {
        if path.exists() {
            fs::remove_file(&path).map_err(|e| file_error("прибрати файл", &path, &e))?;
        }
    }
    Ok(())
}

/// Чи є увімкнений файл саме з такою сумою (версія, що стоїть на сервері).
pub fn has(dirs: &Dirs, id: &str, sha256: &str) -> Presence {
    let mut found = Presence::Missing;
    for extra in list(dirs).iter().filter(|e| e.ids.iter().any(|i| i == id)) {
        if !extra.on {
            continue;
        }
        if net::sha256(&dirs.extras().join(&extra.file)).is_ok_and(|s| s == sha256) {
            return Presence::Right;
        }
        found = Presence::Other;
    }
    found
}

#[derive(Clone, Copy, PartialEq, Eq, Debug)]
pub enum Presence {
    Right,
    Other,
    Missing,
}
