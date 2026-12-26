//! Канал: список файлів збірки, який лежить на GitHub. Приймаємо лише відомі адреси й безпечні шляхи.
use super::{Res, net, paths};
use serde::{Deserialize, Serialize};

const SOURCES: [&str; 2] = [
    "https://raw.githubusercontent.com/2sparta/Empirecraft/launcher-channel/neoforge.json",
    "https://raw.githubusercontent.com/2sparta/Empirecraft/main/launcher/channel/neoforge.json",
];
const HOSTS: [&str; 3] = ["https://raw.githubusercontent.com/2sparta/Empirecraft/", "https://cdn.modrinth.com/data/", "https://maven.neoforged.net/releases/"];

#[derive(Serialize, Deserialize, Clone, Debug)]
pub struct Remote {
    pub size: u64,
    pub sha256: String,
    pub urls: Vec<String>,
}

#[derive(Serialize, Deserialize, Clone, Debug)]
pub struct PackFile {
    pub path: String,
    #[serde(flatten)]
    pub remote: Remote,
    /// Налаштування: після встановлення належать гравцеві, доки їх не змінить збірка.
    #[serde(default)]
    pub keep: bool,
    /// Ставиться лише разом із файлом, який гравець додав сам.
    #[serde(default)]
    pub needs: Option<String>,
}

#[derive(Serialize, Deserialize, Clone, Debug)]
pub struct Manual {
    pub id: String,
    pub name: String,
    pub note: String,
    pub file: String,
    pub sha256: String,
}

#[derive(Serialize, Deserialize, Clone, Debug, Default)]
pub struct Server {
    pub name: String,
    pub address: String,
}

#[derive(Serialize, Deserialize, Clone, Debug)]
pub struct News {
    pub date: String,
    pub title: String,
    pub text: String,
}

#[derive(Serialize, Deserialize, Clone, Debug)]
pub struct LauncherFile {
    pub version: String,
    #[serde(flatten)]
    pub remote: Remote,
}

#[derive(Serialize, Deserialize, Clone, Debug)]
pub struct Channel {
    pub schema: u32,
    pub sequence: u64,
    pub commit: String,
    pub minecraft: String,
    pub neoforge: String,
    pub installer: Remote,
    #[serde(default)]
    pub server: Server,
    #[serde(default)]
    pub news: Vec<News>,
    #[serde(default)]
    pub manual: Vec<Manual>,
    pub files: Vec<PackFile>,
    #[serde(default)]
    pub launcher: Option<LauncherFile>,
}

pub fn safe_path(path: &str) -> bool {
    let parts: Vec<&str> = path.split('/').collect();
    let reserved = |p: &str| {
        let stem = p.split('.').next().unwrap_or("").to_ascii_lowercase();
        ["con", "prn", "aux", "nul"].contains(&stem.as_str()) || (stem.len() == 4 && (stem.starts_with("com") || stem.starts_with("lpt")) && stem.ends_with(|c: char| c.is_ascii_digit()))
    };
    path.len() < 240
        && parts.len() >= 2
        && ["mods", "config", "kubejs", "tacz", "resourcepacks", "defaultconfigs"].contains(&parts[0])
        && (parts[0] != "mods" || parts.len() == 2 && path.ends_with(".jar"))
        && !path.contains(['\\', ':', '%', '*', '?', '"', '<', '>', '|'])
        && !path.chars().any(char::is_control)
        && parts.iter().all(|p| !p.is_empty() && *p != "." && *p != ".." && !p.ends_with(['.', ' ']) && !reserved(p))
}

impl Remote {
    fn valid(&self) -> bool {
        self.sha256.len() == 64
            && self.sha256.bytes().all(|b| b.is_ascii_digit() || (b'a'..=b'f').contains(&b))
            && self.size < 600 * 1024 * 1024
            && !self.urls.is_empty()
            && self.urls.iter().all(|u| HOSTS.iter().any(|h| u.starts_with(h)) && !u.contains("..") && !u.contains(['@', '\\', '#']))
    }

    pub fn task(&self, path: std::path::PathBuf) -> net::Task {
        net::Task { urls: self.urls.clone(), path, size: self.size, sum: net::Sum::Sha256(self.sha256.clone()), executable: false }
    }
}

impl Channel {
    pub fn parse(raw: &[u8]) -> Res<Channel> {
        let channel: Channel = serde_json::from_slice(raw).map_err(|e| format!("Список збірки пошкоджений ({e}). Спробуйте ще раз за кілька хвилин."))?;
        let version = |v: &str| !v.is_empty() && v.len() < 24 && v.chars().all(|c| c.is_ascii_alphanumeric() || c == '.' || c == '-');
        let mut seen = std::collections::HashSet::new();
        if channel.schema != 2 {
            return Err("Ця версія лаунчера застаріла. Завантажте новий лаунчер.".into());
        }
        if !version(&channel.minecraft)
            || !version(&channel.neoforge)
            || !channel.installer.valid()
            || channel.launcher.as_ref().is_some_and(|l| !l.remote.valid())
            || channel.files.is_empty()
            || !channel.files.iter().all(|f| safe_path(&f.path) && f.remote.valid() && seen.insert(f.path.to_lowercase()))
        {
            return Err("Список збірки має недозволені файли, тому лаунчер його не прийняв. Повідомте адміністрацію.".into());
        }
        Ok(channel)
    }

    /// Відбиток самої збірки: новий коміт без змін у файлах оновлення не вимагає.
    pub fn id(&self) -> String {
        let mut lines: Vec<String> = self.files.iter().map(|f| format!("{} {}", f.path, f.remote.sha256)).collect();
        lines.sort();
        lines.push(format!("{} {}", self.minecraft, self.neoforge));
        net::sha256_bytes(lines.join("\n").as_bytes())
    }

    pub fn version_id(&self) -> String {
        format!("neoforge-{}", self.neoforge)
    }
}

/// Свіжий канал або останній збережений. Друге значення: чи є зв'язок.
pub fn fetch() -> Res<(Channel, bool)> {
    let saved = paths::settings_dir().join("channel.json");
    let mut best: Option<(Channel, Vec<u8>)> = std::fs::read(&saved).ok().and_then(|raw| Channel::parse(&raw).ok().map(|c| (c, raw)));
    let (mut online, mut problem) = (false, net::NO_INTERNET.to_string());
    let local = std::env::var("EMPIRECRAFT_CHANNEL").ok();
    let read = |source: &str| match &local {
        Some(file) => std::fs::read(file).map_err(|e| e.to_string()),
        None => net::read(source, 8 * 1024 * 1024),
    };
    for source in SOURCES {
        match read(source).and_then(|raw| Channel::parse(&raw).map(|c| (c, raw))) {
            Ok((channel, raw)) => {
                online = true;
                if local.is_some() || best.as_ref().is_none_or(|(b, _)| channel.sequence >= b.sequence) {
                    let _ = paths::write(&saved, &raw);
                    best = Some((channel, raw));
                }
            }
            Err(e) => problem = e,
        }
    }
    best.map(|(channel, _)| (channel, online)).ok_or(problem)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn paths_cannot_leave_the_game_folder() {
        for good in ["mods/a.jar", "config/a/b.toml", "kubejs/startup_scripts/main.js", "tacz/pack.zip"] {
            assert!(safe_path(good), "{good}");
        }
        for bad in ["mods/../a.jar", "../mods/a.jar", "/mods/a.jar", "mods/a.exe", "mods/x/a.jar", "config/a:b", "config\\a", "saves/w", "config/con.txt", "config/a.", "mods", "config//a", "config/LPT1.toml"] {
            assert!(!safe_path(bad), "{bad}");
        }
    }

    #[test]
    fn the_shipped_channel_is_accepted() {
        let raw = include_bytes!("../../../channel/neoforge.json");
        let channel = Channel::parse(raw).unwrap();
        assert!(channel.files.iter().filter(|f| f.path.starts_with("mods/")).count() > 150);
        assert!(channel.files.iter().any(|f| f.path.contains("garmider-neoforge")), "без Garmider не працює garmider-throwing");
        assert!(!String::from_utf8_lossy(raw).contains("resourceful-config-web"));
    }

    #[test]
    fn strangers_are_refused() {
        let raw = include_str!("../../../channel/neoforge.json");
        assert!(Channel::parse(raw.replace("https://cdn.modrinth.com/data/", "https://evil.example/data/").as_bytes()).is_err());
        assert!(Channel::parse(raw.replace("raw.githubusercontent.com/2sparta/", "raw.githubusercontent.com/other/").as_bytes()).is_err());
        assert!(Channel::parse(raw.replace("\"schema\": 2", "\"schema\": 3").as_bytes()).is_err());
    }
}
