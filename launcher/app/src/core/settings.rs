use super::{Res, paths};
use serde::{Deserialize, Serialize};
use std::path::PathBuf;

#[derive(Serialize, Deserialize, Clone, Copy, PartialEq, Eq, Debug, Default)]
#[serde(rename_all = "lowercase")]
pub enum Quality {
    Low,
    #[default]
    Medium,
    High,
}

#[derive(Serialize, Deserialize, Clone, PartialEq, Debug)]
#[serde(default)]
pub struct Settings {
    pub nick: String,
    pub quality: Quality,
    /// Якість, уже записана в options.txt: інакше затирали б те, що гравець змінив у грі.
    pub applied: Option<Quality>,
    pub memory: u64,
    pub folder: Option<PathBuf>,
    /// Своя адреса; порожньо: адреса зі збірки.
    pub address: String,
    pub join: bool,
    pub fullscreen: bool,
    pub minimize: bool,
}

impl Default for Settings {
    fn default() -> Self {
        let total = total_memory();
        Settings {
            nick: String::new(),
            quality: if total < 10_000 { Quality::Low } else if total < 20_000 { Quality::Medium } else { Quality::High },
            applied: None,
            memory: recommended(total),
            folder: None,
            address: String::new(),
            join: false,
            fullscreen: false,
            minimize: true,
        }
    }
}

/// Пам'ять комп'ютера, МБ.
pub fn total_memory() -> u64 {
    static TOTAL: std::sync::OnceLock<u64> = std::sync::OnceLock::new();
    *TOTAL.get_or_init(|| {
        let Ok(mut system) = sysinfo::System::new() else { return 8192 };
        system.refresh_memory();
        system.total_memory() / 1024 / 1024
    })
}

/// Скільки дати грі: збірці треба 4 ГБ і більше, але й Windows має чимось дихати.
pub fn recommended(total: u64) -> u64 {
    let wanted = match total {
        0..=9_999 => 4096,
        10_000..=13_999 => 5120,
        14_000..=19_999 => 6144,
        _ => 8192,
    };
    wanted.min(largest(total))
}

pub fn largest(total: u64) -> u64 {
    (total.saturating_sub(2560) / 512 * 512).clamp(2048, 16384)
}

impl Settings {
    pub fn load() -> Self {
        let mut settings: Settings = std::fs::read(paths::settings_dir().join("settings.json"))
            .ok()
            .and_then(|raw| serde_json::from_slice(&raw).ok())
            .unwrap_or_default();
        settings.memory = settings.memory.clamp(2048, largest(total_memory()));
        settings
    }

    pub fn save(&self) -> Res<()> {
        paths::write(&paths::settings_dir().join("settings.json"), &serde_json::to_vec_pretty(self).unwrap_or_default())
    }

    pub fn dirs(&self) -> paths::Dirs {
        paths::Dirs { root: self.folder.clone().unwrap_or_else(paths::default_data_dir) }
    }
}

/// Чому такий нік не підходить; None: усе гаразд.
pub fn nick_problem(nick: &str) -> Option<&'static str> {
    if nick.is_empty() {
        Some("Введіть нік: так вас побачать у грі")
    } else if !nick.chars().all(|c| c.is_ascii_alphanumeric() || c == '_') {
        Some("Лише латинські літери, цифри та _")
    } else if nick.len() < 3 {
        Some("Закоротко: треба від 3 літер")
    } else if nick.len() > 16 {
        Some("Задовго: не більше 16 літер")
    } else {
        None
    }
}

/// host або host:порт, без пробілів і зайвих знаків.
pub fn address_ok(address: &str) -> bool {
    let (host, port) = address.rsplit_once(':').unwrap_or((address, "25565"));
    !host.is_empty() && host.len() < 200 && host.chars().all(|c| c.is_ascii_alphanumeric() || c == '.' || c == '-') && port.parse::<u16>().is_ok_and(|p| p > 0)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn nicks() {
        assert!(nick_problem("Modzhakhed").is_none());
        assert!(nick_problem("ab").is_some());
        assert!(nick_problem("Святослав").is_some());
        assert!(nick_problem("a b c").is_some());
        assert!(nick_problem("abcdefghijklmnopq").is_some());
    }

    #[test]
    fn addresses() {
        assert!(address_ok("26.186.169.59:25565"));
        assert!(address_ok("p2.foxter.top"));
        assert!(!address_ok("host:0"));
        assert!(!address_ok("a b"));
        assert!(!address_ok("--fullscreen x"));
        assert!(!address_ok(""));
    }

    #[test]
    fn memory_leaves_room_for_windows() {
        for total in [4_000, 8_000, 12_000, 16_000, 32_000, 64_000] {
            assert!(recommended(total) <= largest(total));
            assert!(recommended(total) >= 2048 || total < 5_000);
        }
        assert_eq!(recommended(8_000), 4096);
        assert_eq!(recommended(32_000), 8192);
    }

    #[test]
    fn old_or_broken_settings_still_load() {
        let s: Settings = serde_json::from_str(r#"{"nick":"Abc","unknown":1}"#).unwrap();
        assert_eq!(s.nick, "Abc");
        assert!(s.minimize);
    }
}
