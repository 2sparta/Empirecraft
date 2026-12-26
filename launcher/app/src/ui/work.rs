//! Довга робота в окремих потоках: вікно ніколи не «зависає».
use crate::core::channel::{self, Channel, LauncherFile};
use crate::core::crash::{self, Crash};
use crate::core::net::Progress;
use crate::core::paths::Dirs;
use crate::core::ping::{self, Online};
use crate::core::settings::Settings;
use crate::core::{Res, extras, game, pack, runtime, selfupdate};
use eframe::egui::Context;
use std::path::PathBuf;
use std::sync::atomic::{AtomicBool, Ordering};
use std::sync::mpsc::{Receiver, Sender, channel as pipe};
use std::sync::{Arc, Mutex};

pub enum Msg {
    Channel(Res<(Box<Channel>, bool)>),
    Status(Status),
    Synced(Res<()>),
    Started(Box<Settings>),
    Closed(Res<Option<Crash>>),
    Ping(Option<Online>),
    LauncherUpdated(Res<()>),
    Report(Res<PathBuf>),
    Added(Vec<Res<String>>),
    Folder(PathBuf),
}

#[derive(Clone, Copy, PartialEq, Debug)]
pub enum Status {
    Missing,
    Outdated,
    Ready,
}

pub struct Work {
    pub progress: Arc<Progress>,
    pub ready: Arc<AtomicBool>,
    pub inbox: Receiver<Msg>,
    out: Sender<Msg>,
    ctx: Context,
    /// Адреса, яку опитує фоновий потік.
    pub address: Arc<Mutex<String>>,
}

impl Work {
    pub fn new(ctx: &Context) -> Work {
        let (out, inbox) = pipe();
        let work = Work { progress: Default::default(), ready: Default::default(), inbox, out, ctx: ctx.clone(), address: Default::default() };
        let (address, out, ctx) = (work.address.clone(), work.out.clone(), work.ctx.clone());
        std::thread::spawn(move || {
            let mut last = String::new();
            let mut wait = 0;
            loop {
                let now = address.lock().unwrap().clone();
                if now != last || wait == 0 {
                    wait = 30;
                    let _ = out.send(Msg::Ping(if now.is_empty() { None } else { ping::ping(&now) }));
                    ctx.request_repaint();
                    last = now;
                }
                wait -= 1;
                std::thread::sleep(std::time::Duration::from_secs(1));
            }
        });
        work
    }

    fn spawn(&self, job: impl FnOnce() -> Msg + Send + 'static) {
        let (out, ctx) = (self.out.clone(), self.ctx.clone());
        std::thread::spawn(move || {
            let msg = std::panic::catch_unwind(std::panic::AssertUnwindSafe(job)).unwrap_or_else(|_| Msg::Synced(Err("Лаунчер спіткнувся. Закрийте його й відкрийте знову.".into())));
            let _ = out.send(msg);
            ctx.request_repaint();
        });
    }

    pub fn fetch(&self) {
        self.spawn(|| Msg::Channel(channel::fetch().map(|(c, online)| (Box::new(c), online))));
    }

    pub fn status(&self, dirs: Dirs, channel: Channel) {
        self.spawn(move || {
            Msg::Status(if !runtime::installed(&dirs, &channel) {
                Status::Missing
            } else if pack::current(&dirs, &channel) {
                Status::Ready
            } else {
                Status::Outdated
            })
        });
    }

    pub fn sync(&self, dirs: Dirs, channel: Channel, thorough: bool) {
        self.progress.cancel.store(false, Ordering::Relaxed);
        let progress = self.progress.clone();
        self.spawn(move || Msg::Synced(pack::sync(&dirs, &channel, &progress, thorough)));
    }

    pub fn play(&self, dirs: Dirs, channel: Channel, mut settings: Settings, address: String) {
        self.ready.store(false, Ordering::Relaxed);
        let (ready, out) = (self.ready.clone(), self.out.clone());
        self.spawn(move || {
            let join = settings.join && !address.is_empty();
            let start = || -> Res<Option<Crash>> {
                game::configure(&dirs, &mut settings, &address)?;
                let command = game::command(&dirs, &channel, &settings, join.then_some(address.as_str()))?;
                let _ = out.send(Msg::Started(Box::new(settings)));
                game::run(&dirs, command, &ready)
            };
            Msg::Closed(start())
        });
    }

    pub fn update_launcher(&self, file: LauncherFile) {
        self.progress.cancel.store(false, Ordering::Relaxed);
        let progress = self.progress.clone();
        self.spawn(move || Msg::LauncherUpdated(selfupdate::install(&file, &progress)));
    }

    pub fn report(&self, dirs: Dirs, settings: Settings) {
        self.spawn(move || Msg::Report(crash::report(&dirs, &settings)));
    }

    pub fn add(&self, dirs: Dirs, files: Vec<PathBuf>) {
        self.spawn(move || Msg::Added(files.iter().map(|f| extras::add(&dirs, f)).collect()));
    }

    pub fn choose_mods(&self, dirs: Dirs) {
        self.spawn(move || {
            let files = rfd::FileDialog::new().set_title("Оберіть файли модів").add_filter("Моди (.jar)", &["jar"]).pick_files().unwrap_or_default();
            Msg::Added(files.iter().map(|f| extras::add(&dirs, f)).collect())
        });
    }

    pub fn choose_folder(&self, now: PathBuf) {
        self.spawn(move || Msg::Folder(rfd::FileDialog::new().set_title("Де тримати гру").pick_folder().unwrap_or(now)));
    }
}
