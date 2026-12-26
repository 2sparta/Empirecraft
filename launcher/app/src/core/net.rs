//! Завантаження: кілька потоків, докачування, перевірка суми, запасні адреси.
use super::{Res, file_error};
use sha1::Digest;
use std::fs;
use std::io::{Read, Write};
use std::path::{Path, PathBuf};
use std::sync::atomic::{AtomicBool, AtomicU64, AtomicUsize, Ordering};
use std::sync::{Mutex, OnceLock};
use std::time::Duration;

pub const NO_INTERNET: &str = "Немає зв'язку з інтернетом. Перевірте мережу й натисніть ще раз: завантажене не пропаде.";
pub const CANCELLED: &str = "Зупинено";

#[derive(Clone, Debug, PartialEq)]
pub enum Sum {
    Sha1(String),
    Sha256(String),
}

#[derive(Clone, Debug)]
pub struct Task {
    pub urls: Vec<String>,
    pub path: PathBuf,
    pub size: u64,
    pub sum: Sum,
    pub executable: bool,
}

/// Стан роботи, який читає вікно.
#[derive(Default)]
pub struct Progress {
    pub stage: Mutex<String>,
    pub done: AtomicU64,
    pub total: AtomicU64,
    pub cancel: AtomicBool,
}

impl Progress {
    pub fn stage(&self, text: &str) {
        *self.stage.lock().unwrap_or_else(|e| e.into_inner()) = text.into();
        super::paths::log(text);
    }
    pub fn check(&self) -> Res<()> {
        if self.cancel.load(Ordering::Relaxed) { Err(CANCELLED.into()) } else { Ok(()) }
    }
    pub fn reset(&self) {
        self.done.store(0, Ordering::Relaxed);
        self.total.store(0, Ordering::Relaxed);
    }
}

/// Чим перевіряти сертифікати сайтів.
fn agent(backup: bool) -> &'static ureq::Agent {
    use ureq::tls::{PemItem, RootCerts, TlsConfig, parse_pem};
    static AGENTS: [OnceLock<ureq::Agent>; 2] = [const { OnceLock::new() }; 2];
    AGENTS[backup as usize].get_or_init(|| {
        let own = || {
            let raw = fs::read(std::env::var_os("SSL_CERT_FILE")?).ok()?;
            let certs: Vec<_> = parse_pem(&raw).filter_map(|item| if let Ok(PemItem::Certificate(c)) = item { Some(c) } else { None }).collect();
            (!certs.is_empty()).then(|| RootCerts::from(certs))
        };
        let roots = if backup { own().unwrap_or(RootCerts::WebPki) } else { RootCerts::PlatformVerifier };
        ureq::Agent::config_builder()
            .tls_config(TlsConfig::builder().root_certs(roots).build())
            .https_only(true)
            .user_agent("EmpireCraft-Launcher")
            .timeout_connect(Some(Duration::from_secs(15)))
            .timeout_recv_response(Some(Duration::from_secs(30)))
            .timeout_recv_body(Some(Duration::from_secs(1200)))
            .build()
            .new_agent()
    })
}

/// Спершу сертифікати Windows: інакше антивірус із перевіркою HTTPS усе блокує.
/// Якщо у Windows бракує нового кореневого сертифіката, перевіряємо за вбудованим списком Mozilla.
fn get(url: &str, from: u64) -> Result<ureq::http::Response<ureq::Body>, ureq::Error> {
    static BACKUP: AtomicBool = AtomicBool::new(false);
    let call = |backup: bool| {
        let request = agent(backup).get(url);
        if from > 0 { request.header("Range", format!("bytes={from}-")) } else { request }.call()
    };
    let first = BACKUP.load(Ordering::Relaxed);
    match call(first) {
        Err(e) if e.to_string().contains("certificate") => {
            let second = call(!first);
            if second.is_ok() {
                BACKUP.store(!first, Ordering::Relaxed);
            }
            second
        }
        result => result,
    }
}

fn explain(error: &ureq::Error) -> String {
    match error {
        ureq::Error::StatusCode(code) => format!("Сервер завантаження відповів помилкою {code}. Спробуйте трохи пізніше."),
        _ => NO_INTERNET.into(),
    }
}

/// Невеликий файл цілком у пам'ять.
pub fn read(url: &str, limit: u64) -> Res<Vec<u8>> {
    let mut last = String::new();
    for attempt in 0..3 {
        match get(url, 0) {
            Ok(response) => {
                let mut data = Vec::new();
                match response.into_body().into_with_config().limit(limit).reader().read_to_end(&mut data) {
                    Ok(_) => return Ok(data),
                    Err(e) => last = format!("{NO_INTERNET} ({e})"),
                }
            }
            Err(e) => {
                super::paths::log(&format!("{url}: {e}"));
                last = explain(&e);
                if matches!(e, ureq::Error::StatusCode(404)) {
                    break;
                }
            }
        }
        std::thread::sleep(Duration::from_millis(400 << attempt));
    }
    Err(last)
}

fn hex(bytes: &[u8]) -> String {
    bytes.iter().map(|b| format!("{b:02x}")).collect()
}

fn digest_of(path: &Path, sha256: bool) -> std::io::Result<String> {
    let mut file = fs::File::open(path)?;
    let mut buffer = vec![0; 256 * 1024];
    let (mut one, mut two) = (sha1::Sha1::new(), sha2::Sha256::new());
    loop {
        let n = file.read(&mut buffer)?;
        if n == 0 {
            break;
        }
        if sha256 { two.update(&buffer[..n]) } else { one.update(&buffer[..n]) }
    }
    Ok(if sha256 { hex(&two.finalize()) } else { hex(&one.finalize()) })
}

pub fn sha256(path: &Path) -> std::io::Result<String> {
    digest_of(path, true)
}

pub fn sha256_bytes(data: &[u8]) -> String {
    hex(&sha2::Sha256::digest(data))
}

pub fn matches(path: &Path, sum: &Sum) -> bool {
    match sum {
        Sum::Sha1(want) => digest_of(path, false).is_ok_and(|have| have == *want),
        Sum::Sha256(want) => digest_of(path, true).is_ok_and(|have| have == *want),
    }
}

impl Task {
    /// Швидко: лише розмір. Під час «Перевірити й полагодити»: ще й сума.
    pub fn ready(&self, thorough: bool) -> bool {
        fs::metadata(&self.path).is_ok_and(|m| m.is_file() && m.len() == self.size) && (!thorough || matches(&self.path, &self.sum))
    }

    fn part(&self) -> PathBuf {
        PathBuf::from(format!("{}.part", self.path.display()))
    }

    fn attempt(&self, url: &str, progress: &Progress, counted: &mut u64) -> Res<()> {
        let part = self.part();
        let io = |e: std::io::Error| file_error("записати файл", &part, &e);
        let mut have = fs::metadata(&part).map(|m| m.len()).unwrap_or(0);
        if have >= self.size {
            let _ = fs::remove_file(&part);
            have = 0;
        }
        let response = get(url, have).map_err(|e| {
            super::paths::log(&format!("{url}: {e}"));
            explain(&e)
        })?;
        let resumed = have > 0 && response.status().as_u16() == 206;
        let mut file = fs::OpenOptions::new().create(true).write(true).append(resumed).truncate(!resumed).open(&part).map_err(io)?;
        let mut length = if resumed { have } else { 0 };
        progress.done.fetch_add(length, Ordering::Relaxed);
        *counted += length;
        let mut reader = response.into_body().into_reader();
        let mut buffer = vec![0; 64 * 1024];
        loop {
            progress.check()?;
            let n = reader.read(&mut buffer).map_err(|_| NO_INTERNET.to_string())?;
            if n == 0 {
                break;
            }
            length += n as u64;
            if length > self.size {
                break;
            }
            file.write_all(&buffer[..n]).map_err(io)?;
            progress.done.fetch_add(n as u64, Ordering::Relaxed);
            *counted += n as u64;
        }
        drop(file);
        if length < self.size {
            return Err(NO_INTERNET.into());
        }
        if length > self.size || !matches(&part, &self.sum) {
            let _ = fs::remove_file(&part);
            return Err(format!("Файл {} завантажився пошкодженим.", self.name()));
        }
        fs::rename(&part, &self.path).map_err(io)?;
        #[cfg(unix)]
        if self.executable {
            use std::os::unix::fs::PermissionsExt;
            let _ = fs::set_permissions(&self.path, fs::Permissions::from_mode(0o755));
        }
        Ok(())
    }

    fn name(&self) -> String {
        self.path.file_name().unwrap_or_default().to_string_lossy().into_owned()
    }

    fn run(&self, progress: &Progress) -> Res<()> {
        if let Some(parent) = self.path.parent() {
            fs::create_dir_all(parent).map_err(|e| file_error("створити папку", parent, &e))?;
        }
        let mut last = String::new();
        for attempt in 0..5 {
            progress.check()?;
            let mut counted = 0;
            match self.attempt(&self.urls[attempt % self.urls.len()], progress, &mut counted) {
                Ok(()) => return Ok(()),
                Err(e) => {
                    progress.done.fetch_sub(counted, Ordering::Relaxed);
                    progress.check()?;
                    last = e;
                }
            }
            std::thread::sleep(Duration::from_millis(500 << attempt));
        }
        super::paths::log(&format!("{}: {last}", self.name()));
        Err(last)
    }
}

/// Качає список у кілька потоків. Перша остаточна невдача зупиняє решту.
pub fn download(tasks: &[Task], progress: &Progress) -> Res<()> {
    let next = AtomicUsize::new(0);
    let failure: Mutex<Option<String>> = Mutex::new(None);
    std::thread::scope(|scope| {
        for _ in 0..tasks.len().min(12) {
            scope.spawn(|| {
                while failure.lock().unwrap().is_none() {
                    let Some(task) = tasks.get(next.fetch_add(1, Ordering::Relaxed)) else { break };
                    if let Err(e) = task.run(progress) {
                        failure.lock().unwrap().get_or_insert(e);
                    }
                }
            });
        }
    });
    failure.into_inner().unwrap().map_or(Ok(()), Err)
}

/// Паралельна перевірка: лишає тільки те, чого бракує. Однакові файли в списку качаємо один раз.
pub fn missing(tasks: Vec<Task>, thorough: bool) -> Vec<Task> {
    let mut seen = std::collections::HashSet::new();
    let tasks: Vec<Task> = tasks.into_iter().filter(|t| seen.insert(t.path.clone())).collect();
    let next = AtomicUsize::new(0);
    let lost = Mutex::new(Vec::new());
    std::thread::scope(|scope| {
        for _ in 0..4 {
            scope.spawn(|| {
                while let Some(task) = tasks.get(next.fetch_add(1, Ordering::Relaxed)) {
                    if !task.ready(thorough) {
                        lost.lock().unwrap().push(task.clone());
                    }
                }
            });
        }
    });
    lost.into_inner().unwrap()
}
