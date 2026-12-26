#![cfg_attr(all(windows, not(test)), windows_subsystem = "windows")]
mod core;
mod headless;
mod ui;

use eframe::egui;

fn main() {
    let args: Vec<String> = std::env::args().skip(1).collect();
    if args.first().is_some_and(|a| ["--install", "--check", "--play"].contains(&a.as_str())) {
        if let Err(e) = headless::run(&args) {
            println!("ПОМИЛКА: {e}");
            core::paths::log(&e);
            std::process::exit(1);
        }
        return;
    }
    std::panic::set_hook(Box::new(|info| core::paths::log(&format!("Збій лаунчера: {info}"))));
    // Два лаунчери разом псували б одні й ті самі файли.
    let folder = core::paths::settings_dir();
    let _ = std::fs::create_dir_all(&folder);
    let lock = std::fs::File::create(folder.join("lock"));
    let taken = || lock.as_ref().is_ok_and(|f| matches!(f.try_lock(), Err(std::fs::TryLockError::WouldBlock)));
    // Після оновлення лаунчера стара копія ще мить закривається.
    if (0..20).all(|_| {
        let busy = taken();
        if busy {
            std::thread::sleep(std::time::Duration::from_millis(200));
        }
        busy
    }) {
        message("Лаунчер уже відкрито. Подивіться на панелі завдань.");
        return;
    }
    let options = eframe::NativeOptions {
        viewport: egui::ViewportBuilder::default()
            .with_title("EmpireCraft")
            .with_app_id("empirecraft")
            .with_inner_size(ui::SIZE)
            .with_resizable(false)
            .with_decorations(false)
            .with_drag_and_drop(true)
            .with_icon(ui::icon()),
        centered: true,
        persist_window: false,
        ..Default::default()
    };
    if let Err(e) = eframe::run_native("EmpireCraft", options, Box::new(|cc| Ok(Box::new(ui::App::new(&cc.egui_ctx))))) {
        core::paths::log(&format!("Вікно: {e}"));
        message("Вікно не відкрилося: відеокарта не підтримує OpenGL. Оновіть драйвер відеокарти, грі він теж потрібен.");
    }
}

fn message(text: &str) {
    rfd::MessageDialog::new().set_title("EmpireCraft").set_description(text).set_level(rfd::MessageLevel::Info).show();
}
