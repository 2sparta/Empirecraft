//! Запуск гри та її налаштування.
use super::channel::Channel;
use super::paths::{self, Dirs};
use super::runtime::{allowed, java_exe, quiet, versions};
use super::settings::{Quality, Settings, address_ok, nick_problem};
use super::{Res, crash, file_error};
use md5::Digest;
use serde_json::Value;
use std::collections::{HashMap, HashSet};
use std::fs;
use std::process::{Command, Stdio};
use std::sync::atomic::{AtomicBool, Ordering};
use std::time::{Duration, SystemTime};

/// Такий самий UUID дає гравцеві сервер без перевірки ліцензії, тож речі не губляться.
pub fn offline_uuid(nick: &str) -> String {
    let mut hash = md5::Md5::digest(format!("OfflinePlayer:{nick}").as_bytes());
    hash[6] = hash[6] & 0x0f | 0x30;
    hash[8] = hash[8] & 0x3f | 0x80;
    hash.iter().map(|b| format!("{b:02x}")).collect()
}

fn graphics(quality: Quality) -> [(&'static str, &'static str); 12] {
    match quality {
        Quality::Low => [("renderDistance", "6"), ("simulationDistance", "5"), ("graphicsMode", "0"), ("ao", "false"), ("maxFps", "60"), ("particles", "2"), ("mipmapLevels", "0"), ("biomeBlendRadius", "0"), ("entityShadows", "false"), ("entityDistanceScaling", "0.5"), ("renderClouds", "\"false\""), ("enableVsync", "false")],
        Quality::Medium => [("renderDistance", "10"), ("simulationDistance", "6"), ("graphicsMode", "1"), ("ao", "true"), ("maxFps", "120"), ("particles", "1"), ("mipmapLevels", "2"), ("biomeBlendRadius", "2"), ("entityShadows", "true"), ("entityDistanceScaling", "0.75"), ("renderClouds", "\"fast\""), ("enableVsync", "false")],
        Quality::High => [("renderDistance", "16"), ("simulationDistance", "8"), ("graphicsMode", "1"), ("ao", "true"), ("maxFps", "260"), ("particles", "0"), ("mipmapLevels", "4"), ("biomeBlendRadius", "4"), ("entityShadows", "true"), ("entityDistanceScaling", "1.0"), ("renderClouds", "\"true\""), ("enableVsync", "false")],
    }
}

/// Міняє лише названі рядки, решта лишається гравцеві.
fn options(old: &str, new: &[(&str, &str)]) -> String {
    let mut left: Vec<_> = new.to_vec();
    let mut lines: Vec<String> = Vec::new();
    for line in old.lines() {
        let key = line.split(':').next().unwrap_or("");
        match left.iter().position(|(k, _)| *k == key) {
            Some(i) => {
                let (k, v) = left.remove(i);
                lines.push(format!("{k}:{v}"));
            }
            None => lines.push(line.into()),
        }
    }
    lines.extend(left.iter().map(|(k, v)| format!("{k}:{v}")));
    lines.join("\n") + "\n"
}

/// Записує якість, коли її обрали, повний екран і адресу сервера.
pub fn configure(dirs: &Dirs, settings: &mut Settings, address: &str) -> Res<()> {
    let path = dirs.game().join("options.txt");
    let old = fs::read_to_string(&path).unwrap_or_default();
    let mut new: Vec<(&str, &str)> = vec![("fullscreen", if settings.fullscreen { "true" } else { "false" })];
    if old.is_empty() {
        // без версії гра вважає файл прадавнім і відкидає його весь
        new.extend([("version", "3955"), ("lang", "uk_ua"), ("onboardAccessibility", "false"), ("darkMojangStudiosBackground", "true"), ("skipMultiplayerWarning", "true"), ("joinedFirstServer", "true"), ("key_key.knockedback.carry", "key.keyboard.right.control")]);
    }
    if old.is_empty() || settings.applied != Some(settings.quality) {
        new.extend(graphics(settings.quality));
        let low = settings.quality == Quality::Low;
        let name = match settings.quality {
            Quality::Low => "potato",
            Quality::Medium => "balanced",
            Quality::High => "high",
        };
        let profile = serde_json::json!({"profile": name, "reducedEffects": low, "deathEffects": true});
        paths::write(&dirs.game().join("config/empirecraft-launcher-profile.json"), profile.to_string().as_bytes())?;
        settings.applied = Some(settings.quality);
    }
    paths::write(&path, options(&old, &new).as_bytes())?;
    if address_ok(address) {
        paths::write(&dirs.game().join("config/empirecraft-server.txt"), address.as_bytes())?;
    }
    settings.save()
}

fn arguments(list: &Value, out: &mut Vec<String>, values: &HashMap<&str, String>) {
    let mut push = |text: &str| {
        let mut text = text.to_string();
        for (key, value) in values {
            text = text.replace(&format!("${{{key}}}"), value);
        }
        out.push(text);
    };
    for item in list.as_array().into_iter().flatten() {
        match item {
            Value::String(text) => push(text),
            Value::Object(object) if allowed(object.get("rules")) => match &object["value"] {
                Value::String(text) => push(text),
                Value::Array(texts) => texts.iter().filter_map(Value::as_str).for_each(&mut push),
                _ => {}
            },
            _ => {}
        }
    }
}

pub fn command(dirs: &Dirs, channel: &Channel, settings: &Settings, join: Option<&str>) -> Res<Command> {
    if let Some(problem) = nick_problem(&settings.nick) {
        return Err(problem.into());
    }
    let [neo, vanilla] = versions(dirs, channel)?;
    let root = dirs.runtime();
    let libraries = root.join("libraries");
    let (mut classpath, mut seen) = (Vec::new(), HashSet::new());
    for library in [&neo, &vanilla].iter().flat_map(|v| v["libraries"].as_array().into_iter().flatten()) {
        let name: Vec<&str> = library["name"].as_str().unwrap_or("").split(':').collect();
        let key = (name.first().copied(), name.get(1).copied(), name.get(3).copied());
        if allowed(library.get("rules")) && seen.insert(key) && let Some(path) = library.pointer("/downloads/artifact/path").and_then(Value::as_str) {
            classpath.push(libraries.join(path).display().to_string());
        }
    }
    classpath.push(root.join("versions").join(&channel.minecraft).join(format!("{}.jar", channel.minecraft)).display().to_string());
    let separator = if cfg!(windows) { ";" } else { ":" };
    let natives = root.join("natives");
    fs::create_dir_all(&natives).map_err(|e| file_error("створити папку", &natives, &e))?;
    let values: HashMap<&str, String> = HashMap::from([
        ("library_directory", libraries.display().to_string()),
        ("classpath_separator", separator.into()),
        ("classpath", classpath.join(separator)),
        ("natives_directory", natives.display().to_string()),
        ("launcher_name", "EmpireCraft".into()),
        ("launcher_version", env!("CARGO_PKG_VERSION").into()),
        ("auth_player_name", settings.nick.clone()),
        ("auth_uuid", offline_uuid(&settings.nick)),
        ("auth_access_token", "0".into()),
        ("clientid", String::new()),
        ("auth_xuid", String::new()),
        ("user_type", "legacy".into()),
        ("version_type", "EmpireCraft".into()),
        ("game_directory", dirs.game().display().to_string()),
        ("assets_root", root.join("assets").display().to_string()),
        ("assets_index_name", vanilla.pointer("/assetIndex/id").and_then(Value::as_str).unwrap_or("17").into()),
    ]);
    let mut args: Vec<String> = [
        format!("-Xmx{}M", settings.memory).as_str(), "-Xms1024M", "-XX:+UseG1GC", "-XX:+ParallelRefProcEnabled", "-XX:MaxGCPauseMillis=50",
        "-XX:+UnlockExperimentalVMOptions", "-XX:G1NewSizePercent=20", "-XX:G1ReservePercent=20", "-XX:G1HeapRegionSize=16M", "-Dfile.encoding=UTF-8",
    ].map(String::from).to_vec();
    // У NeoForge ${version_name} означає jar самої гри, а не NeoForge.
    let mut jvm = values.clone();
    jvm.insert("version_name", channel.minecraft.clone());
    arguments(&neo["arguments"]["jvm"], &mut args, &jvm);
    arguments(&vanilla["arguments"]["jvm"], &mut args, &jvm);
    args.push(neo["mainClass"].as_str().ok_or("Файли NeoForge пошкоджено. Натисніть «Перевірити й полагодити».")?.into());
    let mut game = values;
    game.insert("version_name", channel.version_id());
    arguments(&vanilla["arguments"]["game"], &mut args, &game);
    arguments(&neo["arguments"]["game"], &mut args, &game);
    // Типове вікно гри замале: у головному меню кнопки налазять одна на одну.
    args.extend(["--width", "1280", "--height", "720"].map(String::from));
    if let Some(address) = join.filter(|a| address_ok(a)) {
        args.extend(["--quickPlayMultiplayer".into(), address.into()]);
    }
    let mut command = Command::new(java_exe(dirs, true));
    command.args(args).current_dir(dirs.game()).env_remove("JAVA_TOOL_OPTIONS").env_remove("_JAVA_OPTIONS").env_remove("JDK_JAVA_OPTIONS").env_remove("CLASSPATH");
    Ok(command)
}

/// Грає, доки гру не закриють. `ready` стає true, коли з'явилося головне меню.
pub fn run(dirs: &Dirs, mut command: Command, ready: &AtomicBool) -> Res<Option<crash::Crash>> {
    let logs = dirs.logs();
    fs::create_dir_all(&logs).map_err(|e| file_error("створити папку", &logs, &e))?;
    let path = logs.join("launcher-game.log");
    let out = fs::File::create(&path).map_err(|e| file_error("записати файл", &path, &e))?;
    let copy = out.try_clone().map_err(|e| file_error("записати файл", &path, &e))?;
    let started = SystemTime::now();
    let mut child = quiet(command.stdin(Stdio::null()).stdout(out).stderr(copy)).spawn().map_err(|e| file_error("запустити гру", &java_exe(dirs, true), &e))?;
    let status = loop {
        match child.try_wait() {
            Ok(Some(status)) => break status,
            Ok(None) => std::thread::sleep(Duration::from_millis(500)),
            Err(e) => return Err(file_error("стежити за грою", &path, &e)),
        }
        if !ready.load(Ordering::Relaxed) && fs::read(&path).is_ok_and(|raw| crash::menu_open(&String::from_utf8_lossy(&raw))) {
            ready.store(true, Ordering::Relaxed);
        }
    };
    paths::log(&format!("Гру закрито: {status}"));
    Ok(if status.success() { None } else { Some(crash::explain(dirs, started, &status.to_string())) })
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn uuid_matches_the_server() {
        // Значення Java: UUID.nameUUIDFromBytes("OfflinePlayer:Notch")
        assert_eq!(offline_uuid("Notch"), "b50ad385829d3141a2167e7d7539ba7f");
    }

    #[test]
    fn options_change_only_named_lines() {
        let new = options("lang:ru_ru\nmaxFps:30\nkey_key.jump:key.keyboard.x\n", &[("maxFps", "60"), ("ao", "true")]);
        assert_eq!(new, "lang:ru_ru\nmaxFps:60\nkey_key.jump:key.keyboard.x\nao:true\n");
    }
}
