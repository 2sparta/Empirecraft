use super::{Res, file_error};
use std::fs;
use std::path::{Path, PathBuf};

fn var(name: &str) -> Option<PathBuf> {
    std::env::var_os(name).filter(|v| !v.is_empty()).map(PathBuf::from)
}

/// Налаштування й журнал самого лаунчера.
pub fn settings_dir() -> PathBuf {
    if cfg!(windows) {
        var("APPDATA").unwrap_or_else(std::env::temp_dir).join("EmpireCraft Launcher")
    } else {
        var("XDG_CONFIG_HOME").or_else(|| var("HOME").map(|h| h.join(".config"))).unwrap_or_else(std::env::temp_dir).join("empirecraft-launcher")
    }
}

/// Java погано читає шляхи з кирилицею (C:\Users\Святослав), тому такі папки обходимо.
pub fn default_data_dir() -> PathBuf {
    if cfg!(windows) {
        let local = var("LOCALAPPDATA").unwrap_or_else(std::env::temp_dir);
        let base = if local.to_string_lossy().is_ascii() { local } else { var("ProgramData").unwrap_or_else(|| PathBuf::from("C:\\ProgramData")) };
        base.join("EmpireCraft-1.21")
    } else {
        var("XDG_DATA_HOME").or_else(|| var("HOME").map(|h| h.join(".local/share"))).unwrap_or_else(std::env::temp_dir).join("empirecraft-1.21")
    }
}

#[derive(Clone)]
pub struct Dirs {
    pub root: PathBuf,
}

impl Dirs {
    pub fn runtime(&self) -> PathBuf {
        self.root.join("runtime")
    }
    pub fn java(&self) -> PathBuf {
        self.root.join("runtime").join("java")
    }
    pub fn game(&self) -> PathBuf {
        self.root.join("game")
    }
    pub fn cache(&self) -> PathBuf {
        self.root.join("cache")
    }
    pub fn extras(&self) -> PathBuf {
        self.root.join("my-mods")
    }
    pub fn logs(&self) -> PathBuf {
        self.game().join("logs")
    }
}

/// Запис через тимчасовий файл: вимкнене світло не лишить половини налаштувань.
pub fn write(path: &Path, data: &[u8]) -> Res<()> {
    let step = || -> std::io::Result<()> {
        if let Some(parent) = path.parent() {
            fs::create_dir_all(parent)?;
        }
        let part = PathBuf::from(format!("{}.new", path.display()));
        fs::write(&part, data)?;
        fs::rename(&part, path)
    };
    step().map_err(|e| file_error("записати файл", path, &e))
}

/// Відкриває папку або файл у провіднику.
pub fn open(path: &Path) {
    let program = if cfg!(windows) { "explorer" } else { "xdg-open" };
    let _ = std::process::Command::new(program).arg(path).spawn();
}

pub fn log(line: &str) {
    use std::io::Write;
    let dir = settings_dir();
    let _ = fs::create_dir_all(&dir);
    let path = dir.join("launcher.log");
    if fs::metadata(&path).map(|m| m.len() > 512 * 1024).unwrap_or(false) {
        let _ = fs::rename(&path, dir.join("launcher.old.log"));
    }
    if let Ok(mut file) = fs::OpenOptions::new().create(true).append(true).open(path) {
        let seconds = std::time::SystemTime::now().duration_since(std::time::UNIX_EPOCH).map(|d| d.as_secs()).unwrap_or(0);
        let _ = writeln!(file, "[{:02}:{:02}:{:02} UTC] {line}", seconds / 3600 % 24, seconds / 60 % 60, seconds % 60);
    }
}
