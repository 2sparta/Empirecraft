//! Те саме, що робить кнопка «Грати», але без вікна: для перевірок.
//! EmpireCraft --install | --check | --play НІК
use crate::core::{Res, channel, game, net::Progress, pack, settings::Settings};
use std::sync::Arc;
use std::sync::atomic::{AtomicBool, Ordering};

pub fn run(args: &[String]) -> Res<()> {
    let (channel, online) = channel::fetch()?;
    let mut settings = Settings::load();
    let dirs = settings.dirs();
    println!("Збірка {}, мережа {online}, папка {}", &channel.commit[..9.min(channel.commit.len())], dirs.root.display());
    let progress = Arc::new(Progress::default());
    let watch = progress.clone();
    std::thread::spawn(move || {
        loop {
            std::thread::sleep(std::time::Duration::from_secs(5));
            println!("{}: {} з {}", watch.stage.lock().unwrap(), pack::size(watch.done.load(Ordering::Relaxed)), pack::size(watch.total.load(Ordering::Relaxed)));
        }
    });
    pack::sync(&dirs, &channel, &progress, args[0] == "--check")?;
    println!("SYNC_PASS");
    if args[0] == "--play" {
        settings.nick = args.get(1).cloned().unwrap_or_default();
        let address = if settings.address.is_empty() { channel.server.address.clone() } else { settings.address.clone() };
        game::configure(&dirs, &mut settings, &address)?;
        let command = game::command(&dirs, &channel, &settings, settings.join.then_some(address.as_str()))?;
        let ready = AtomicBool::new(false);
        if let Some(crash) = game::run(&dirs, command, &ready)? {
            return Err(format!("{}: {}", crash.title, crash.text));
        }
        println!("GAME_CLOSED ready={}", ready.load(Ordering::Relaxed));
    }
    Ok(())
}
