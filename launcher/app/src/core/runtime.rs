//! Java, Minecraft і NeoForge з офіційних джерел.
use super::channel::Channel;
use super::net::{self, Progress, Sum, Task};
use super::paths::{self, Dirs};
use super::{Res, file_error};
use serde_json::Value;
use std::path::{Path, PathBuf};
use std::process::{Command, Stdio};

const JAVA: &str = "https://piston-meta.mojang.com/v1/products/java-runtime/2ec0cc96c44e5a76b9c8b7c39df7210883d12871/all.json";
const VERSIONS: &str = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json";
const OS: &str = if cfg!(windows) { "windows" } else { "linux" };

fn odd(what: &str) -> String {
    format!("Сервер Mojang надіслав незрозумілу відповідь ({what}). Спробуйте за кілька хвилин.")
}

fn json(url: &str) -> Res<Value> {
    serde_json::from_slice(&net::read(url, 64 * 1024 * 1024)?).map_err(|_| odd("json"))
}

fn text<'a>(value: &'a Value, pointer: &str) -> Res<&'a str> {
    value.pointer(pointer).and_then(Value::as_str).ok_or_else(|| odd(pointer))
}

/// Шлях із чужого списку: лише всередині папки.
fn inside(root: &Path, path: &str) -> Res<PathBuf> {
    if path.is_empty() || path.contains(['\\', ':']) || path.split('/').any(|p| p.is_empty() || p == "." || p == "..") {
        return Err(odd("шлях"));
    }
    Ok(root.join(path))
}

fn task(download: &Value, path: PathBuf) -> Res<Task> {
    let url = text(download, "/url")?;
    let known = ["https://piston-data.mojang.com/", "https://piston-meta.mojang.com/", "https://libraries.minecraft.net/", "https://maven.neoforged.net/", "https://launcher.mojang.com/"];
    if !known.iter().any(|k| url.starts_with(k)) {
        return Err(odd("адреса"));
    }
    Ok(Task {
        urls: vec![url.into()],
        path,
        size: download["size"].as_u64().ok_or_else(|| odd("розмір"))?,
        sum: Sum::Sha1(text(download, "/sha1")?.into()),
        executable: false,
    })
}

/// Файл метаданих: із диска, якщо сума сходиться, інакше з мережі.
fn cached(url: &str, sha1: &str, path: &Path) -> Res<Value> {
    if !net::matches(path, &Sum::Sha1(sha1.into())) {
        let raw = net::read(url, 64 * 1024 * 1024)?;
        paths::write(path, &raw)?;
        if !net::matches(path, &Sum::Sha1(sha1.into())) {
            return Err(odd("сума"));
        }
    }
    load(path)
}

fn load(path: &Path) -> Res<Value> {
    let raw = std::fs::read(path).map_err(|e| file_error("прочитати файл", path, &e))?;
    serde_json::from_slice(&raw).map_err(|_| format!("Файл пошкоджено: {}. Натисніть «Перевірити й полагодити».", path.display()))
}

pub fn allowed(rules: Option<&Value>) -> bool {
    let Some(rules) = rules.and_then(Value::as_array) else { return true };
    let mut allow = false;
    for rule in rules {
        let system = rule.pointer("/os/name").and_then(Value::as_str).is_none_or(|n| n == OS)
            && rule.pointer("/os/arch").and_then(Value::as_str).is_none_or(|a| a == std::env::consts::ARCH);
        if system && rule.get("features").is_none() {
            allow = rule["action"] == "allow";
        }
    }
    allow
}

fn libraries(version: &Value, root: &Path) -> Res<Vec<Task>> {
    let mut tasks = Vec::new();
    for library in version["libraries"].as_array().ok_or_else(|| odd("libraries"))? {
        let Some(artifact) = library.pointer("/downloads/artifact") else { continue };
        if allowed(library.get("rules")) && artifact["url"].as_str().is_some_and(|u| !u.is_empty()) {
            tasks.push(task(artifact, inside(&root.join("libraries"), text(artifact, "/path")?)?)?);
        }
    }
    Ok(tasks)
}

fn java_tasks(dirs: &Dirs) -> Res<Vec<Task>> {
    let all = json(JAVA)?;
    let platform = if cfg!(windows) { "windows-x64" } else { "linux" };
    let manifest = text(&all, &format!("/{platform}/java-runtime-delta/0/manifest/url"))?;
    let sha1 = text(&all, &format!("/{platform}/java-runtime-delta/0/manifest/sha1"))?;
    let files = cached(manifest, sha1, &dirs.runtime().join("java.json"))?;
    let mut tasks = Vec::new();
    for (name, file) in files["files"].as_object().ok_or_else(|| odd("java"))? {
        if file["type"] == "file" {
            let mut item = task(&file["downloads"]["raw"], inside(&dirs.java(), name)?)?;
            item.executable = file["executable"] == true;
            tasks.push(item);
        }
    }
    Ok(tasks)
}

pub fn java_exe(dirs: &Dirs, window: bool) -> PathBuf {
    dirs.java().join("bin").join(match (cfg!(windows), window) {
        (true, true) => "javaw.exe",
        (true, false) => "java.exe",
        _ => "java",
    })
}

fn mark(channel: &Channel) -> String {
    format!("{} {}", channel.minecraft, channel.neoforge)
}

pub fn version_file(dirs: &Dirs, id: &str) -> PathBuf {
    dirs.runtime().join("versions").join(id).join(format!("{id}.json"))
}

pub fn installed(dirs: &Dirs, channel: &Channel) -> bool {
    std::fs::read_to_string(dirs.runtime().join("ready.txt")).is_ok_and(|t| t == mark(channel))
        && java_exe(dirs, true).is_file()
        && version_file(dirs, &channel.version_id()).is_file()
}

/// Скільки приблизно важить перше встановлення, крім модів (Java, гра, звуки, NeoForge).

/// Збирає список того, чого бракує.
pub fn plan(dirs: &Dirs, channel: &Channel, progress: &Progress, thorough: bool) -> Res<Vec<Task>> {
    progress.stage("Дивлюся, що треба завантажити");
    let root = dirs.runtime();
    let versions = json(VERSIONS)?;
    let entry = versions["versions"].as_array().and_then(|v| v.iter().find(|v| v["id"] == channel.minecraft.as_str())).ok_or_else(|| odd("версія"))?;
    let vanilla = cached(text(entry, "/url")?, text(entry, "/sha1")?, &version_file(dirs, &channel.minecraft))?;
    let mut tasks = java_tasks(dirs)?;
    tasks.push(task(&vanilla["downloads"]["client"], root.join("versions").join(&channel.minecraft).join(format!("{}.jar", channel.minecraft)))?);
    tasks.extend(libraries(&vanilla, &root)?);

    let index = &vanilla["assetIndex"];
    let index_path = inside(&root.join("assets/indexes"), &format!("{}.json", text(index, "/id")?))?;
    let objects = cached(text(index, "/url")?, text(index, "/sha1")?, &index_path)?;
    for object in objects["objects"].as_object().ok_or_else(|| odd("assets"))?.values() {
        let hash = text(object, "/hash")?;
        if hash.len() != 40 || !hash.bytes().all(|b| b.is_ascii_hexdigit()) {
            return Err(odd("assets"));
        }
        tasks.push(Task {
            urls: vec![format!("https://resources.download.minecraft.net/{}/{hash}", &hash[..2])],
            path: root.join("assets/objects").join(&hash[..2]).join(hash),
            size: object["size"].as_u64().ok_or_else(|| odd("assets"))?,
            sum: Sum::Sha1(hash.into()),
            executable: false,
        });
    }

    let installer = channel.installer.task(dirs.cache().join("neoforge-installer.jar"));
    if !installer.ready(true) {
        net::download(std::slice::from_ref(&installer), progress)?;
        progress.reset();
    }
    for name in ["version.json", "install_profile.json"] {
        tasks.extend(libraries(&from_zip(&installer.path, name)?, &root)?);
    }
    Ok(net::missing(tasks, thorough))
}

fn from_zip(jar: &Path, name: &str) -> Res<Value> {
    let broken = || "Інсталятор NeoForge пошкоджено. Натисніть ще раз.".to_string();
    let file = std::fs::File::open(jar).map_err(|e| file_error("прочитати файл", jar, &e))?;
    let mut zip = zip::ZipArchive::new(file).map_err(|_| broken())?;
    let entry = zip.by_name(name).map_err(|_| broken())?;
    serde_json::from_reader(entry).map_err(|_| broken())
}

/// Ховає чорне вікно консолі у Windows.
pub fn quiet(command: &mut Command) -> &mut Command {
    #[cfg(windows)]
    {
        use std::os::windows::process::CommandExt;
        command.creation_flags(0x0800_0000);
    }
    command
}

/// Запускає офіційний інсталятор NeoForge: він складає клієнт на цьому комп'ютері.
pub fn install_neoforge(dirs: &Dirs, channel: &Channel, progress: &Progress) -> Res<()> {
    progress.stage("Складаю NeoForge, це до двох хвилин");
    let root = dirs.runtime();
    paths::write(&root.join("launcher_profiles.json"), b"{\"profiles\":{}}")?;
    let log_path = root.join("neoforge-install.log");
    for native_certificates in [false, true] {
        let log = std::fs::File::create(&log_path).map_err(|e| file_error("записати файл", &log_path, &e))?;
        let copy = log.try_clone().map_err(|e| file_error("записати файл", &log_path, &e))?;
        let mut command = Command::new(java_exe(dirs, false));
        if native_certificates && cfg!(windows) {
            command.arg("-Djavax.net.ssl.trustStoreType=WINDOWS-ROOT");
        }
        command.arg("-jar").arg(dirs.cache().join("neoforge-installer.jar")).arg("--install-client").arg(&root);
        command.current_dir(&root).stdin(Stdio::null()).stdout(log).stderr(copy);
        let mut child = quiet(&mut command).spawn().map_err(|e| file_error("запустити Java", &java_exe(dirs, false), &e))?;
        let status = loop {
            if progress.check().is_err() {
                let _ = child.kill();
                let _ = child.wait();
                return Err(net::CANCELLED.into());
            }
            match child.try_wait() {
                Ok(Some(status)) => break status,
                Ok(None) => std::thread::sleep(std::time::Duration::from_millis(200)),
                Err(e) => return Err(file_error("запустити Java", &log_path, &e)),
            }
        };
        if status.success() && version_file(dirs, &channel.version_id()).is_file() {
            return paths::write(&root.join("ready.txt"), mark(channel).as_bytes());
        }
        paths::log(&format!("NeoForge: {status}"));
    }
    Err("NeoForge не встановився. Найчастіше заважає антивірус або брак місця. Натисніть ще раз, а якщо не допоможе, зберіть звіт на вкладці «Допомога».".into())
}

/// Обидва описи версії: NeoForge і Minecraft під ним.
pub fn versions(dirs: &Dirs, channel: &Channel) -> Res<[Value; 2]> {
    Ok([load(&version_file(dirs, &channel.version_id()))?, load(&version_file(dirs, &channel.minecraft))?])
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn rules_pick_this_system() {
        assert!(allowed(None));
        assert!(allowed(Some(&serde_json::json!([{"action": "allow", "os": {"name": OS}}]))));
        assert!(!allowed(Some(&serde_json::json!([{"action": "allow", "os": {"name": "osx"}}]))));
        assert!(!allowed(Some(&serde_json::json!([{"action": "allow", "features": {"is_demo_user": true}}]))));
        assert!(!allowed(Some(&serde_json::json!([{"action": "allow"}, {"action": "disallow", "os": {"name": OS}}]))));
    }

    #[test]
    fn foreign_lists_stay_inside() {
        assert!(inside(Path::new("r"), "a/b.jar").is_ok());
        for bad in ["../a", "a/../../b", "/etc/passwd", "C:/a", "a\\b", ""] {
            assert!(inside(Path::new("r"), bad).is_err(), "{bad}");
        }
    }
}
