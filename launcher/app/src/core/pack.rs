//! Моди й налаштування збірки: спершу все завантажуємо, потім швидко міняємо. Обрив не ламає стару збірку.
use super::channel::{Channel, PackFile};
use super::extras::{self, Presence};
use super::net::{self, Progress, Task};
use super::paths::{self, Dirs};
use super::{Res, file_error};
use serde::{Deserialize, Serialize};
use std::collections::{BTreeMap, HashSet};
use std::fs;
use std::path::Path;

#[derive(Serialize, Deserialize, Clone, Debug, PartialEq)]
struct Have {
    sha256: String,
    size: u64,
    time: u64,
}

/// Що лаунчер поставив минулого разу.
#[derive(Serialize, Deserialize, Default)]
#[serde(default)]
pub struct State {
    pub pack: String,
    files: BTreeMap<String, Have>,
    /// Моди гравця, скопійовані в mods.
    extras: Vec<String>,
}

fn time(meta: &fs::Metadata) -> u64 {
    meta.modified().ok().and_then(|t| t.duration_since(std::time::UNIX_EPOCH).ok()).map_or(0, |d| d.as_millis() as u64)
}

impl State {
    pub fn load(dirs: &Dirs) -> State {
        fs::read(dirs.root.join("state.json")).ok().and_then(|raw| serde_json::from_slice(&raw).ok()).unwrap_or_default()
    }
    fn save(&self, dirs: &Dirs) -> Res<()> {
        paths::write(&dirs.root.join("state.json"), &serde_json::to_vec(self).unwrap_or_default())
    }
}

/// Файли каналу для цього гравця: без тих, що потребують не доданого мода.
fn wanted<'a>(dirs: &Dirs, channel: &'a Channel) -> Vec<&'a PackFile> {
    let have: HashSet<&str> = channel.manual.iter().filter(|m| extras::has(dirs, &m.id, &m.sha256) != Presence::Missing).map(|m| m.id.as_str()).collect();
    channel.files.iter().filter(|f| f.needs.as_deref().is_none_or(|n| have.contains(n))).collect()
}

fn in_place(dirs: &Dirs, state: &State, file: &PackFile, thorough: bool) -> bool {
    let path = dirs.game().join(&file.path);
    let Ok(meta) = fs::metadata(&path) else { return false };
    let Some(have) = state.files.get(&file.path) else { return false };
    if have.sha256 != file.remote.sha256 {
        return false;
    }
    // Налаштування гра й гравець переписують самі: це не привід ставити їх наново.
    let own = file.keep || !thorough && !file.path.ends_with(".jar");
    own || if thorough { net::matches(&path, &net::Sum::Sha256(file.remote.sha256.clone())) } else { have.size == meta.len() && have.time == time(&meta) }
}

/// Чи треба щось міняти. Дешево: без читання самих файлів.
pub fn current(dirs: &Dirs, channel: &Channel) -> bool {
    let state = State::load(dirs);
    state.pack == channel.id() && wanted(dirs, channel).iter().all(|f| in_place(dirs, &state, f, false))
}

pub fn plan(dirs: &Dirs, channel: &Channel, thorough: bool) -> Vec<Task> {
    let state = State::load(dirs);
    let mut seen = HashSet::new();
    wanted(dirs, channel)
        .into_iter()
        .filter(|f| !in_place(dirs, &state, f, thorough) && seen.insert(f.remote.sha256.clone()))
        .map(|f| f.remote.task(dirs.cache().join(&f.remote.sha256)))
        .filter(|t| !t.ready(true))
        .collect()
}

fn copy(from: &Path, to: &Path) -> Res<()> {
    let step = || -> std::io::Result<()> {
        if let Some(parent) = to.parent() {
            fs::create_dir_all(parent)?;
        }
        let part = to.with_extension("new");
        fs::copy(from, &part)?;
        fs::rename(&part, to)
    };
    step().map_err(|e| file_error("замінити файл", to, &e))
}

/// Ставить завантажене на місце, прибирає старі версії й розкладає моди гравця.
pub fn apply(dirs: &Dirs, channel: &Channel, progress: &Progress, thorough: bool) -> Res<()> {
    progress.stage("Розкладаю моди");
    let game = dirs.game();
    let mods = game.join("mods");
    fs::create_dir_all(&mods).map_err(|e| file_error("створити папку", &mods, &e))?;
    let mut state = State::load(dirs);
    let wanted = wanted(dirs, channel);
    let names: HashSet<&str> = wanted.iter().map(|f| f.path.as_str()).collect();

    // Файли, які гравець поклав просто в mods: переносимо до «Моїх модів», а не видаляємо.
    for entry in fs::read_dir(&mods).into_iter().flatten().flatten() {
        let name = entry.file_name().to_string_lossy().into_owned();
        let known = state.files.contains_key(&format!("mods/{name}")) || state.extras.contains(&name) || names.contains(format!("mods/{name}").as_str());
        if name.ends_with(".jar") && !known {
            let target = dirs.extras().join(&name);
            if !target.exists() {
                copy(&entry.path(), &target)?;
            }
            fs::remove_file(entry.path()).map_err(|e| file_error("перенести мод", &entry.path(), &e))?;
        }
    }
    let gone: Vec<String> = state.files.keys().filter(|p| !names.contains(p.as_str())).cloned().collect();
    for path in gone {
        let target = game.join(&path);
        if target.exists() {
            fs::remove_file(&target).map_err(|e| file_error("прибрати старий файл", &target, &e))?;
        }
        state.files.remove(&path);
    }
    for file in &wanted {
        if in_place(dirs, &state, file, thorough) {
            continue;
        }
        let target = game.join(&file.path);
        copy(&dirs.cache().join(&file.remote.sha256), &target)?;
        let meta = fs::metadata(&target).map_err(|e| file_error("прочитати файл", &target, &e))?;
        state.files.insert(file.path.clone(), Have { sha256: file.remote.sha256.clone(), size: meta.len(), time: time(&meta) });
    }

    for old in std::mem::take(&mut state.extras) {
        if !names.contains(format!("mods/{old}").as_str()) {
            let _ = fs::remove_file(mods.join(&old));
        }
    }
    for extra in extras::list(dirs).into_iter().filter(|e| e.on && !names.contains(format!("mods/{}", e.file).as_str())) {
        copy(&dirs.extras().join(&extra.file), &mods.join(&extra.file))?;
        state.extras.push(extra.file);
    }
    state.pack = channel.id();
    state.save(dirs)?;
    for entry in fs::read_dir(dirs.cache()).into_iter().flatten().flatten() {
        if entry.file_name().len() >= 64 {
            let _ = fs::remove_file(entry.path());
        }
    }
    Ok(())
}

/// Повне коло: рушій і моди. Нічого не бракує: повертається за мить.
pub fn sync(dirs: &Dirs, channel: &Channel, progress: &Progress, thorough: bool) -> Res<()> {
    progress.reset();
    let engine = thorough || !super::runtime::installed(dirs, channel);
    let mut tasks = if engine { super::runtime::plan(dirs, channel, progress, thorough)? } else { Vec::new() };
    if thorough {
        progress.stage("Перевіряю кожен файл");
    }
    tasks.extend(plan(dirs, channel, thorough));
    let total: u64 = tasks.iter().map(|t| t.size).sum();
    if let Some(free) = free_space(&dirs.root) && free < total + total / 4 + 700_000_000 * u64::from(engine) {
        return Err(format!(
            "Замало місця на диску: треба ще {}, а вільно {}. Звільніть місце або оберіть іншу папку в налаштуваннях.",
            size(total + total / 4 + 700_000_000 * u64::from(engine)),
            size(free)
        ));
    }
    if !tasks.is_empty() {
        progress.total.store(total, std::sync::atomic::Ordering::Relaxed);
        progress.stage(if engine { "Завантажую гру й моди" } else { "Завантажую оновлення" });
        net::download(&tasks, progress)?;
    }
    progress.reset();
    if engine && (thorough || !super::runtime::installed(dirs, channel)) {
        super::runtime::install_neoforge(dirs, channel, progress)?;
    }
    apply(dirs, channel, progress, thorough)
}

pub fn free_space(path: &Path) -> Option<u64> {
    let path = path.ancestors().find(|p| p.exists())?;
    let disks = sysinfo::Disks::new_with_refreshed_list().ok()?;
    disks.iter().filter(|d| path.starts_with(d.mount_point())).max_by_key(|d| d.mount_point().as_os_str().len()).map(|d| d.available_space())
}

pub fn size(bytes: u64) -> String {
    if bytes >= 1_000_000_000 { format!("{:.1} ГБ", bytes as f64 / 1e9).replace('.', ",") } else { format!("{} МБ", bytes.div_ceil(1_000_000)) }
}

#[cfg(test)]
mod tests {
    use super::super::channel::{Manual, Remote};
    use super::*;

    fn jar(path: &Path, id: &str) {
        fs::create_dir_all(path.parent().unwrap()).unwrap();
        let mut zip = zip::ZipWriter::new(fs::File::create(path).unwrap());
        zip.start_file("META-INF/neoforge.mods.toml", zip::write::SimpleFileOptions::default()).unwrap();
        std::io::Write::write_all(&mut zip, format!("modLoader=\"javafml\"\n[[mods]]\nmodId=\"{id}\"\n[[dependencies.{id}]]\nmodId=\"minecraft\"\n").as_bytes()).unwrap();
        zip.finish().unwrap();
    }

    struct World(Dirs);
    impl World {
        fn new(name: &str) -> World {
            let root = std::env::temp_dir().join(format!("empirecraft-test-{name}-{}", std::process::id()));
            let _ = fs::remove_dir_all(&root);
            World(Dirs { root })
        }
        /// Кладе вміст у кеш так, ніби його щойно завантажено.
        fn file(&self, path: &str, data: &str, keep: bool) -> PackFile {
            let sha256 = net::sha256_bytes(data.as_bytes());
            fs::create_dir_all(self.0.cache()).unwrap();
            fs::write(self.0.cache().join(&sha256), data).unwrap();
            PackFile { path: path.into(), remote: Remote { size: data.len() as u64, sha256, urls: vec![] }, keep, needs: None }
        }
        fn text(&self, path: &str) -> Option<String> {
            fs::read_to_string(self.0.game().join(path)).ok()
        }
        fn apply(&self, files: Vec<PackFile>, manual: Vec<Manual>) {
            let channel = channel(files, manual);
            apply(&self.0, &channel, &Progress::default(), false).unwrap();
            assert!(current(&self.0, &channel));
        }
    }
    impl Drop for World {
        fn drop(&mut self) {
            let _ = fs::remove_dir_all(&self.0.root);
        }
    }
    fn channel(files: Vec<PackFile>, manual: Vec<Manual>) -> Channel {
        let installer = Remote { size: 0, sha256: String::new(), urls: vec![] };
        Channel { schema: 2, sequence: 1, commit: String::new(), minecraft: "1.21.1".into(), neoforge: "1".into(), installer, server: Default::default(), news: vec![], manual, files, launcher: None }
    }

    #[test]
    fn update_replaces_mods_and_keeps_player_things() {
        let w = World::new("update");
        w.apply(vec![w.file("mods/a-1.jar", "a1", false), w.file("config/x.toml", "x1", true)], vec![]);
        fs::write(w.0.game().join("options.txt"), "мої клавіші").unwrap();
        fs::write(w.0.game().join("config/x.toml"), "моє").unwrap();
        // той самий файл налаштувань у збірці: правку гравця лишаємо
        w.apply(vec![w.file("mods/a-2.jar", "a2", false), w.file("config/x.toml", "x1", true)], vec![]);
        assert_eq!(w.text("mods/a-1.jar"), None);
        assert_eq!(w.text("mods/a-2.jar").unwrap(), "a2");
        assert_eq!(w.text("config/x.toml").unwrap(), "моє");
        assert_eq!(w.text("options.txt").unwrap(), "мої клавіші");
        // збірка змінила налаштування: діє нове
        w.apply(vec![w.file("mods/a-2.jar", "a2", false), w.file("config/x.toml", "x2", true)], vec![]);
        assert_eq!(w.text("config/x.toml").unwrap(), "x2");
    }

    #[test]
    fn damaged_mod_is_noticed() {
        let w = World::new("damage");
        let files = vec![w.file("mods/a.jar", "good", false)];
        w.apply(files.clone(), vec![]);
        fs::write(w.0.game().join("mods/a.jar"), "bad!").unwrap();
        let channel = channel(files, vec![]);
        assert_eq!(plan(&w.0, &channel, true).len(), 1);
        fs::remove_file(w.0.game().join("mods/a.jar")).unwrap();
        assert!(!current(&w.0, &channel));
    }

    #[test]
    fn own_mods_survive_updates_and_can_be_switched_off() {
        let w = World::new("extras");
        w.apply(vec![w.file("mods/a.jar", "a", false)], vec![]);
        jar(&w.0.game().join("mods/dropped.jar"), "dropped");
        w.apply(vec![w.file("mods/a.jar", "a", false)], vec![]);
        assert!(w.0.extras().join("dropped.jar").is_file() && w.0.game().join("mods/dropped.jar").is_file());
        extras::toggle(&w.0, &extras::list(&w.0)[0]).unwrap();
        w.apply(vec![w.file("mods/a.jar", "a", false)], vec![]);
        assert!(!w.0.game().join("mods/dropped.jar").exists());
        assert!(!extras::list(&w.0)[0].on);
    }

    #[test]
    fn second_copy_of_a_pack_mod_is_refused() {
        let w = World::new("twice");
        jar(&w.0.root.join("in/a-1.jar"), "same");
        let data = fs::read(w.0.root.join("in/a-1.jar")).unwrap();
        let sha256 = net::sha256_bytes(&data);
        fs::create_dir_all(w.0.cache()).unwrap();
        fs::write(w.0.cache().join(&sha256), &data).unwrap();
        w.apply(vec![PackFile { path: "mods/a-1.jar".into(), remote: Remote { size: data.len() as u64, sha256, urls: vec![] }, keep: false, needs: None }], vec![]);
        jar(&w.0.root.join("in/a-9.jar"), "same");
        assert!(extras::add(&w.0, &w.0.root.join("in/a-9.jar")).is_err());
        fs::write(w.0.root.join("in/not.jar"), "x").unwrap();
        assert!(extras::add(&w.0, &w.0.root.join("in/not.jar")).is_err());
    }

    #[test]
    fn addon_waits_for_the_mod_the_player_adds() {
        let w = World::new("manual");
        jar(&w.0.root.join("in/base.jar"), "base");
        let manual = vec![Manual { id: "base".into(), name: String::new(), note: String::new(), file: "base.jar".into(), sha256: net::sha256(&w.0.root.join("in/base.jar")).unwrap() }];
        let addon = || PackFile { needs: Some("base".into()), ..w.file("mods/addon.jar", "addon", false) };
        w.apply(vec![w.file("mods/a.jar", "a", false), addon()], manual.clone());
        assert!(!w.0.game().join("mods/addon.jar").exists());
        extras::add(&w.0, &w.0.root.join("in/base.jar")).unwrap();
        assert_eq!(extras::has(&w.0, "base", &manual[0].sha256), Presence::Right);
        w.apply(vec![w.file("mods/a.jar", "a", false), addon()], manual);
        assert!(w.0.game().join("mods/addon.jar").exists() && w.0.game().join("mods/base.jar").exists());
    }
}
