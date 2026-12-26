//! Чому гра впала, словами, які зрозумілі без журналів, і звіт для адміністрації.
use super::paths::{self, Dirs};
use super::settings::{Settings, total_memory};
use super::{Res, file_error};
use std::fs;
use std::io::Write;
use std::path::PathBuf;
use std::time::SystemTime;

#[derive(Clone, Copy, PartialEq, Eq, Debug)]
pub enum Advice {
    Memory,
    Mods,
    Repair,
    Report,
}

#[derive(Clone, Debug)]
pub struct Crash {
    pub title: String,
    pub text: String,
    pub advice: Advice,
}

pub fn menu_open(log: &str) -> bool {
    log.contains("Empirecraft home screen ready") || log.contains("Connecting to ") || log.contains("Starting integrated minecraft server")
}

fn newest(dir: PathBuf, since: SystemTime, prefix: &str) -> Option<PathBuf> {
    fs::read_dir(dir)
        .ok()?
        .flatten()
        .filter(|e| e.file_name().to_string_lossy().starts_with(prefix))
        .filter_map(|e| Some((e.metadata().ok()?.modified().ok()?, e.path())))
        .filter(|(time, _)| *time >= since)
        .max()
        .map(|(_, path)| path)
}

fn read(path: PathBuf) -> String {
    fs::read(path).map(|raw| String::from_utf8_lossy(&raw).into_owned()).unwrap_or_default()
}

pub fn explain(dirs: &Dirs, since: SystemTime, status: &str) -> Crash {
    let mut text = read(dirs.logs().join("launcher-game.log"));
    if let Some(report) = newest(dirs.game().join("crash-reports"), since, "crash-") {
        text += &read(report);
    }
    judge(&text, newest(dirs.game(), since, "hs_err").is_some(), status)
}

fn judge(log: &str, native: bool, status: &str) -> Crash {
    let has = |words: &[&str]| words.iter().any(|w| log.contains(w));
    let make = |title: &str, text: String, advice| Crash { title: title.into(), text, advice };
    if has(&["java.lang.OutOfMemoryError", "Could not reserve enough space", "insufficient memory", "Failed to allocate memory"]) {
        make("Грі не вистачило пам'яті", "Закрийте браузер та інші програми. Якщо в комп'ютері пам'яті досить, додайте її грі в налаштуваннях.".into(), Advice::Memory)
    } else if has(&["GLFW error 65542", "GLFW error 65543", "does not appear to support OpenGL", "Pixel format not accelerated"]) {
        make("Відеокарта не готова до гри", "Оновіть драйвер відеокарти із сайту NVIDIA, AMD або Intel і перезавантажте комп'ютер.".into(), Advice::Report)
    } else if has(&["No space left on device", "There is not enough space on the disk", "Недостатньо місця"]) {
        make("Закінчилося місце на диску", "Звільніть кілька гігабайтів і запустіть гру ще раз.".into(), Advice::Report)
    } else if has(&["Missing or unsupported mandatory dependencies", "ModLoadingException", "Found duplicate mods", "Mod loading failures have occurred", "Mod loading has failed"]) {
        let mods: Vec<&str> = log.lines().filter_map(|l| l.split("Mod ID: '").nth(1)?.split('\'').next()).take(3).collect();
        let named = if mods.is_empty() { String::new() } else { format!(" Гра скаржиться на: {}.", mods.join(", ")) };
        make("Моди не подружилися", format!("Найчастіше причина в доданих власноруч модах.{named} Вимкніть їх на вкладці «Моди» й спробуйте ще раз."), Advice::Mods)
    } else if has(&["zip END header not found", "java.util.zip.ZipException", "NoClassDefFoundError: net/minecraft", "Could not find or load main class"]) {
        make("Якийсь файл гри пошкоджено", "Лаунчер перевірить усі файли й замінить погані. Ваші світи й налаштування залишаться.".into(), Advice::Repair)
    } else if native {
        make("Гра раптово закрилася", "Зазвичай винен драйвер відеокарти або запис екрана поверх гри. Оновіть драйвер і вимкніть такі програми.".into(), Advice::Report)
    } else {
        make("Гра закрилася з помилкою", format!("Спробуйте ще раз. Якщо повториться, зберіть звіт і надішліть його адміністрації ({status})."), Advice::Report)
    }
}

/// Архів із журналами. Ім'я користувача Windows зі шляхів прибираємо.
pub fn report(dirs: &Dirs, settings: &Settings) -> Res<PathBuf> {
    let path = dirs.root.join("zvit-EmpireCraft.zip");
    let home = std::env::var(if cfg!(windows) { "USERPROFILE" } else { "HOME" }).unwrap_or_default();
    let clean = |text: String| if home.len() > 3 { text.replace(&home, "~").replace(&home.replace('\\', "/"), "~") } else { text };
    let info = format!(
        "Лаунчер {}\nСистема: {} {}\nПам'ять: {} МБ, грі {} МБ\nЯкість: {:?}\nПапка: {}\nВільно: {}\nМої моди: {}\n",
        env!("CARGO_PKG_VERSION"),
        sysinfo::System::long_os_version().unwrap_or_default(),
        sysinfo::System::cpu_arch(),
        total_memory(),
        settings.memory,
        settings.quality,
        dirs.root.display(),
        super::pack::free_space(&dirs.root).map(super::pack::size).unwrap_or_default(),
        super::extras::list(dirs).iter().map(|e| format!("{}{}", e.file, if e.on { "" } else { " (вимкнено)" })).collect::<Vec<_>>().join(", ")
    );
    let long_ago = SystemTime::UNIX_EPOCH;
    let mut files = vec![
        ("launcher.log".to_string(), read(paths::settings_dir().join("launcher.log"))),
        ("latest.log".into(), read(dirs.logs().join("latest.log"))),
        ("launcher-game.log".into(), read(dirs.logs().join("launcher-game.log"))),
        ("neoforge-install.log".into(), read(dirs.runtime().join("neoforge-install.log"))),
        ("system.txt".into(), info),
    ];
    for found in [newest(dirs.game().join("crash-reports"), long_ago, "crash-"), newest(dirs.game(), long_ago, "hs_err")].into_iter().flatten() {
        files.push((found.file_name().unwrap_or_default().to_string_lossy().into_owned(), read(found)));
    }
    let write = || -> std::io::Result<()> {
        fs::create_dir_all(&dirs.root)?;
        let mut zip = zip::ZipWriter::new(fs::File::create(&path)?);
        for (name, text) in files.into_iter().filter(|(_, t)| !t.is_empty()) {
            zip.start_file(name, zip::write::SimpleFileOptions::default())?;
            zip.write_all(clean(text).as_bytes())?;
        }
        zip.finish()?;
        Ok(())
    };
    write().map_err(|e| file_error("записати звіт", &path, &e))?;
    Ok(path)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn known_failures_get_their_own_advice() {
        assert_eq!(judge("java.lang.OutOfMemoryError: Java heap space", false, "1").advice, Advice::Memory);
        assert_eq!(judge("zip END header not found", false, "1").advice, Advice::Repair);
        let mods = judge("Missing or unsupported mandatory dependencies:\n\tMod ID: 'garmider', Requested by: 'x'", false, "1");
        assert_eq!(mods.advice, Advice::Mods);
        assert!(mods.text.contains("garmider"));
        assert_eq!(judge("", false, "код 5").advice, Advice::Report);
    }
}
