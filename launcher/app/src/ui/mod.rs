//! Вікно лаунчера.
mod theme;
mod work;

use crate::core::channel::{Channel, Manual};
use crate::core::crash::{Advice, Crash};
use crate::core::extras::{self, Extra, Presence};
use crate::core::ping::Online;
use crate::core::settings::{self, Quality, Settings, address_ok, nick_problem};
use crate::core::{net, pack, paths, selfupdate};
use eframe::egui::{self, Align2, Color32, Id, Key, Painter, Pos2, Rect, Sense, Stroke, StrokeKind, TextureHandle, Ui, Vec2, ViewportCommand, pos2, vec2};
use std::sync::atomic::Ordering;
use std::time::Instant;
use theme::{CREAM, GLINT, GOLD, GREEN, Kind, LINE, MUTED, RED, STONE, body, bold, button, line, paragraph, title};
use work::{Msg, Status, Work};

pub const SIZE: Vec2 = vec2(1120.0, 680.0);

#[derive(Clone, Copy, PartialEq, Debug)]
enum Page {
    Play,
    Mods,
    Settings,
    Help,
}
const PAGES: [(Page, &str); 4] = [(Page::Play, "Грати"), (Page::Mods, "Моди"), (Page::Settings, "Налаштування"), (Page::Help, "Допомога")];

#[derive(Clone, Copy, PartialEq, Debug)]
enum Phase {
    Checking,
    Offline,
    Idle(Status),
    Working { play: bool },
    Updating,
    Playing,
}

/// Повідомлення поверх вікна.
struct Notice {
    title: String,
    text: String,
    action: Option<(&'static str, Action)>,
}

#[derive(Clone)]
enum Action {
    Remove(String),
    Repair,
    Page(Page),
    Report,
    Retry,
}

pub struct App {
    work: Work,
    settings: Settings,
    saved: Settings,
    channel: Option<Channel>,
    phase: Phase,
    online: Option<Online>,
    page: Page,
    notice: Option<Notice>,
    extras: Vec<Extra>,
    manual: Vec<(Manual, Presence)>,
    castle: TextureHandle,
    shield: TextureHandle,
    fitted: u8,
    minimized: bool,
    nick_touched: bool,
    speed: (Instant, u64, f64),
    scroll: f32,
}

fn texture(ctx: &egui::Context, name: &str, raw: &[u8]) -> TextureHandle {
    let image = image::load_from_memory(raw).expect("вбудований малюнок").to_rgba8();
    let size = [image.width() as usize, image.height() as usize];
    let options = egui::TextureOptions { mipmap_mode: Some(egui::TextureFilter::Linear), ..egui::TextureOptions::LINEAR };
    ctx.load_texture(name, egui::ColorImage::from_rgba_unmultiplied(size, &image), options)
}

impl App {
    pub fn new(ctx: &egui::Context) -> App {
        theme::fonts(ctx);
        selfupdate::clean();
        let settings = Settings::load();
        let work = Work::new(ctx);
        work.fetch();
        let mut app = App {
            castle: texture(ctx, "castle", include_bytes!("../../assets/castle.jpg")),
            shield: texture(ctx, "shield", include_bytes!("../../assets/icon.png")),
            work,
            saved: settings.clone(),
            settings,
            channel: None,
            phase: Phase::Checking,
            online: None,
            page: Page::Play,
            notice: None,
            extras: vec![],
            manual: vec![],
            fitted: 0,
            minimized: false,
            nick_touched: false,
            speed: (Instant::now(), 0, 0.0),
            scroll: 0.0,
        };
        app.reload_mods();
        app
    }

    fn address(&self) -> String {
        if !self.settings.address.is_empty() { self.settings.address.clone() } else { self.channel.as_ref().map(|c| c.server.address.clone()).unwrap_or_default() }
    }

    fn busy(&self) -> bool {
        matches!(self.phase, Phase::Working { .. } | Phase::Updating | Phase::Playing)
    }

    fn reload_mods(&mut self) {
        let dirs = self.settings.dirs();
        self.extras = extras::list(&dirs);
        self.manual = self.channel.iter().flat_map(|c| &c.manual).map(|m| (m.clone(), extras::has(&dirs, &m.id, &m.sha256))).collect();
    }

    fn refresh(&mut self) {
        self.reload_mods();
        if let Some(channel) = self.channel.clone().filter(|_| !self.busy()) {
            self.phase = Phase::Checking;
            self.work.status(self.settings.dirs(), channel);
        }
    }

    fn save(&mut self) {
        if self.settings != self.saved {
            let mut clean = self.settings.clone();
            if !address_ok(&clean.address) {
                clean.address.clear();
            }
            match clean.save() {
                Ok(()) => self.saved = self.settings.clone(),
                Err(e) => self.fail(&e),
            }
        }
        *self.work.address.lock().unwrap() = Some(self.address()).filter(|a| address_ok(a)).unwrap_or_default();
    }

    fn fail(&mut self, text: &str) {
        if text != net::CANCELLED {
            paths::log(text);
            self.notice = Some(Notice { title: "Не вийшло".into(), text: text.into(), action: None });
        }
    }

    fn crashed(&mut self, crash: Crash) {
        let action = match crash.advice {
            Advice::Memory => ("До налаштувань", Action::Page(Page::Settings)),
            Advice::Mods => ("До модів", Action::Page(Page::Mods)),
            Advice::Repair => ("Полагодити", Action::Repair),
            Advice::Report => ("Зібрати звіт", Action::Report),
        };
        self.notice = Some(Notice { title: crash.title, text: crash.text, action: Some(action) });
    }

    fn act(&mut self, action: Action) {
        match action {
            Action::Remove(file) => {
                if let Err(e) = extras::remove(&self.settings.dirs(), &file) {
                    self.fail(&e);
                }
                self.refresh();
            }
            Action::Repair => self.sync(false, true),
            Action::Page(page) => self.page = page,
            Action::Report => self.work.report(self.settings.dirs(), self.settings.clone()),
            Action::Retry => {
                self.phase = Phase::Checking;
                self.work.fetch();
            }
        }
    }

    fn sync(&mut self, play: bool, thorough: bool) {
        if let Some(channel) = self.channel.clone().filter(|_| !self.busy()) {
            self.speed = (Instant::now(), 0, 0.0);
            self.phase = Phase::Working { play };
            self.page = Page::Play;
            self.work.sync(self.settings.dirs(), channel, thorough);
        }
    }

    fn play(&mut self, ctx: &egui::Context) {
        self.nick_touched = true;
        if nick_problem(&self.settings.nick).is_some() {
            ctx.memory_mut(|m| m.request_focus(Id::unique("window").with("nick")));
            return;
        }
        self.save();
        self.sync(true, false);
    }

    fn receive(&mut self, ctx: &egui::Context) {
        while let Ok(msg) = self.work.inbox.try_recv() {
            match msg {
                Msg::Channel(Ok((channel, _))) => {
                    self.channel = Some(*channel);
                    self.save();
                    self.refresh();
                }
                Msg::Channel(Err(e)) => {
                    self.phase = Phase::Offline;
                    self.notice = Some(Notice { title: "Немає зв'язку".into(), text: e, action: Some(("Спробувати ще", Action::Retry)) });
                }
                Msg::Status(status) if self.phase == Phase::Checking => self.phase = Phase::Idle(status),
                Msg::Status(_) => {}
                Msg::Synced(result) => {
                    let play = self.phase == Phase::Working { play: true };
                    match (result, self.channel.clone()) {
                        (Ok(()), Some(channel)) if play => {
                            self.phase = Phase::Playing;
                            self.minimized = false;
                            self.work.play(self.settings.dirs(), channel, self.settings.clone(), self.address());
                        }
                        (Ok(()), _) => {
                            self.phase = Phase::Checking;
                            self.notice = Some(Notice { title: "Готово".into(), text: "Усі файли гри на місці й цілі. Можна грати.".into(), action: None });
                        }
                        (Err(e), _) => {
                            self.phase = Phase::Checking;
                            self.fail(&e);
                        }
                    }
                    if !play || self.phase != Phase::Playing {
                        self.refresh();
                    }
                }
                Msg::Started(settings) => {
                    self.settings.applied = settings.applied;
                    self.saved.applied = settings.applied;
                }
                Msg::Closed(result) => {
                    self.phase = Phase::Checking;
                    if self.minimized || matches!(result, Ok(Some(_)) | Err(_)) {
                        ctx.send_viewport_cmd(ViewportCommand::Minimized(false));
                        ctx.send_viewport_cmd(ViewportCommand::Focus);
                    }
                    match result {
                        Ok(Some(crash)) => self.crashed(crash),
                        Ok(None) => {}
                        Err(e) => self.fail(&e),
                    }
                    self.refresh();
                }
                Msg::Ping(online) => self.online = online,
                Msg::LauncherUpdated(Ok(())) => ctx.send_viewport_cmd(ViewportCommand::Close),
                Msg::LauncherUpdated(Err(e)) => {
                    self.phase = Phase::Checking;
                    self.fail(&e);
                    self.refresh();
                }
                Msg::Report(Ok(path)) => {
                    paths::open(path.parent().unwrap_or(&path));
                    self.notice = Some(Notice { title: "Звіт готовий".into(), text: "Відкрив папку з файлом zvit-EmpireCraft.zip. Надішліть його адміністрації в Discord і напишіть, що саме сталося.".into(), action: None });
                }
                Msg::Report(Err(e)) => self.fail(&e),
                Msg::Added(results) => {
                    let errors: Vec<String> = results.into_iter().filter_map(Result::err).collect();
                    if !errors.is_empty() {
                        self.fail(&errors.join("\n\n"));
                    }
                    self.refresh();
                }
                Msg::Folder(folder) => self.move_to(folder),
            }
        }
        if self.phase == Phase::Playing && self.settings.minimize && !self.minimized && self.work.ready.load(Ordering::Relaxed) {
            self.minimized = true;
            ctx.send_viewport_cmd(ViewportCommand::Minimized(true));
        }
    }

    fn move_to(&mut self, folder: std::path::PathBuf) {
        let folder = if folder == self.settings.dirs().root || folder.ends_with("EmpireCraft-1.21") { folder } else { folder.join("EmpireCraft-1.21") };
        if folder == self.settings.dirs().root {
            return;
        }
        if !folder.to_string_lossy().is_ascii() {
            self.fail("У шляху до папки є кирилиця, а Java її не любить. Оберіть папку з латинською назвою, наприклад D:\\Games.");
            return;
        }
        self.settings.folder = Some(folder);
        self.save();
        self.refresh();
    }

    /// Вікно має вміщатися й на малому екрані ноутбука.
    fn fit(&mut self, ctx: &egui::Context) {
        if self.fitted >= 3 {
            return;
        }
        let Some(monitor) = ctx.input(|i| i.viewport().monitor_size).filter(|m| m.x > 200.0) else { return };
        self.fitted += 1;
        let points = monitor * ctx.zoom_factor();
        let zoom = ((points.x - 20.0) / SIZE.x).min((points.y - 70.0) / SIZE.y).clamp(0.6, 1.0);
        if (zoom - ctx.zoom_factor()).abs() > 0.01 {
            ctx.set_zoom_factor(zoom);
        }
        ctx.send_viewport_cmd(ViewportCommand::InnerSize(SIZE));
    }
}

impl eframe::App for App {
    fn logic(&mut self, ctx: &egui::Context, _: &mut eframe::Frame) {
        self.receive(ctx);
        self.fit(ctx);
        let files: Vec<_> = ctx.input(|i| i.raw.dropped_files.iter().map(|f| f.path().to_path_buf()).collect());
        if !files.is_empty() && !self.busy() {
            self.page = Page::Mods;
            self.work.add(self.settings.dirs(), files);
        }
        let wait = match self.phase {
            Phase::Playing if self.work.ready.load(Ordering::Relaxed) => 1000,
            _ if ctx.input(|i| i.viewport().focused == Some(false)) && !self.busy() => 500,
            _ => 33,
        };
        ctx.request_repaint_after(std::time::Duration::from_millis(wait));
    }

    fn ui(&mut self, root: &mut Ui, _: &mut eframe::Frame) {
        let rect = root.max_rect();
        let mut child = root.new_child(egui::UiBuilder::new().scope_id(Id::unique("window")).max_rect(rect));
        let ui = &mut child;
        self.background(ui, rect);
        self.header(ui, rect);
        let blocked = self.notice.is_some();
        if blocked {
            ui.disable();
        }
        match self.page {
            Page::Play => self.page_play(ui),
            Page::Mods => self.page_mods(ui),
            Page::Settings => self.page_settings(ui),
            Page::Help => self.page_help(ui),
        }
        if self.page != Page::Settings || !ui.memory(|m| m.focused().is_some()) {
            self.save();
        }
        if ui.input(|i| !i.raw.hovered_files.is_empty()) && !self.busy() {
            let p = ui.painter();
            p.rect_filled(rect, 0, theme::faded(STONE, 0.86));
            p.rect_stroke(rect.shrink(26.0), 6, Stroke::new(2.0, GOLD), StrokeKind::Inside);
            p.text(rect.center(), Align2::CENTER_CENTER, "Відпустіть, щоб додати мод", title(40.0), GLINT);
        }
        if blocked {
            let mut top = root.new_child(egui::UiBuilder::new().scope_id(Id::unique("notice")).layer_id(egui::LayerId::new(egui::Order::Foreground, Id::unique("notice"))).max_rect(rect));
            self.notice(&mut top, rect);
        }
    }
}

impl App {
    fn background(&self, ui: &Ui, rect: Rect) {
        let p = ui.painter();
        let clock = ui.input(|i| i.time) as f32;
        let mouse = ui.input(|i| i.pointer.hover_pos()).unwrap_or(rect.center());
        let lean = (mouse - rect.center()) / rect.size();
        let ease = |name: &str, v: f32| ui.ctx().animate_value_with_time(Id::unique(name), v, 0.6);
        let shift = vec2(ease("lean-x", lean.x), ease("lean-y", lean.y)) * -10.0;
        let picture = self.castle.resolution_vec2();
        let scale = ((rect.width() + 24.0) / picture.x).max((rect.height() + 24.0) / picture.y);
        let place = Rect::from_center_size(rect.center() + shift + vec2(0.0, -14.0), picture * scale);
        p.image(self.castle.id(), place, Rect::from_min_max(Pos2::ZERO, pos2(1.0, 1.0)), Color32::WHITE);
        // порошинки у світлі з вікон
        for i in 0..38 {
            let seed = i as f32 * 12.9898;
            let (a, b) = ((seed.sin() * 43758.547).fract().abs(), ((seed * 1.7).sin() * 24634.63).fract().abs());
            let x = rect.left() + rect.width() * (0.35 + 0.65 * a) + (clock * 0.23 + seed).sin() * 26.0;
            let y = rect.bottom() - (clock * (5.0 + 9.0 * b) + b * 900.0) % (rect.height() + 40.0);
            let shine = 0.12 + 0.28 * (0.5 + 0.5 * (clock * 0.8 + seed).sin());
            p.circle_filled(pos2(x, y), 0.9 + 1.4 * b, theme::faded(GLINT, shine));
        }
        let dark = |a: u8| Color32::from_rgba_unmultiplied(0x10, 0x0a, 0x08, a);
        theme::gradient(p, Rect::from_min_size(rect.min, vec2(rect.width(), 130.0)), dark(225), dark(0));
        if self.page == Page::Play {
            theme::side_gradient(p, Rect::from_min_size(rect.min, vec2(rect.width() * 0.62, rect.height())), dark(170), dark(0));
            theme::gradient(p, Rect::from_min_max(pos2(rect.left(), rect.bottom() - 260.0), rect.max), dark(0), dark(215));
        } else {
            p.rect_filled(rect, 0, dark(150));
        }
    }

    fn header(&mut self, ui: &mut Ui, rect: Rect) {
        let bar = Rect::from_min_size(rect.min, vec2(rect.width(), 62.0));
        if ui.interact(bar, ui.scope_id().with("drag"), Sense::drag()).drag_started() {
            ui.ctx().send_viewport_cmd(ViewportCommand::StartDrag);
        }
        let p = ui.painter().clone();
        p.image(self.shield.id(), Rect::from_min_size(pos2(28.0, 12.0), vec2(40.0, 40.0)), Rect::from_min_max(Pos2::ZERO, pos2(1.0, 1.0)), Color32::WHITE);
        let mut x = 92.0;
        for (page, name) in PAGES {
            let width = p.layout_no_wrap(name.into(), bold(19.0), CREAM).size().x + 30.0;
            let tab = Rect::from_min_size(pos2(x, 12.0), vec2(width, 40.0));
            let response = ui.interact(tab, ui.scope_id().with(name), Sense::click()).on_hover_cursor(egui::CursorIcon::PointingHand);
            response.widget_info(|| egui::WidgetInfo::selected(egui::Role::Button, true, self.page == page, name));
            let chosen = ui.ctx().animate_bool(response.id.with("c"), self.page == page);
            let color = theme::mix(if response.hovered() || response.has_focus() { GLINT } else { MUTED }, GLINT, chosen);
            p.text(tab.center(), Align2::CENTER_CENTER, name, bold(19.0), color);
            let half = (width / 2.0 - 14.0) * chosen;
            if chosen > 0.01 {
                p.line_segment([tab.center_bottom() - vec2(half, 0.0), tab.center_bottom() + vec2(half, 0.0)], Stroke::new(2.0, GOLD));
                theme::diamond(&p, tab.center_bottom(), 4.0 * chosen, GOLD);
            }
            if page == Page::Mods && self.manual.iter().any(|(_, have)| *have != Presence::Right) {
                p.circle_filled(tab.right_top() + vec2(-8.0, 9.0), 4.5, RED);
            }
            if response.clicked() && self.notice.is_none() {
                self.page = page;
                self.scroll = 0.0;
                self.reload_mods();
            }
            x += width + 4.0;
        }
        for (i, name) in ["Закрити", "Згорнути"].into_iter().enumerate() {
            let spot = Rect::from_min_size(pos2(rect.right() - 52.0 - 44.0 * i as f32, 12.0), vec2(38.0, 38.0));
            let response = ui.interact(spot, ui.scope_id().with(name), Sense::click()).on_hover_text(name);
            response.widget_info(|| egui::WidgetInfo::labeled(egui::Role::Button, true, name));
            let color = if response.hovered() { GLINT } else { MUTED };
            if response.hovered() {
                p.rect_filled(spot, 4, if i == 0 { Color32::from_rgb(0x7c, 0x2c, 0x22) } else { theme::faded(GOLD, 0.18) });
            }
            let (c, r) = (spot.center(), 6.0);
            if i == 0 {
                p.line_segment([c - vec2(r, r), c + vec2(r, r)], Stroke::new(2.0, color));
                p.line_segment([c + vec2(r, -r), c + vec2(-r, r)], Stroke::new(2.0, color));
            } else {
                p.line_segment([c - vec2(r, 0.0), c + vec2(r, 0.0)], Stroke::new(2.0, color));
            }
            if response.clicked() {
                ui.ctx().send_viewport_cmd(if i == 0 { ViewportCommand::Close } else { ViewportCommand::Minimized(true) });
            }
        }
    }

    fn page_play(&mut self, ui: &mut Ui) {
        let p = ui.painter().clone();
        let clock = ui.input(|i| i.time) as f32;
        p.text(pos2(53.0, 153.0), Align2::LEFT_TOP, "EMPIRECRAFT", title(82.0), theme::faded(STONE, 0.8));
        p.text(pos2(50.0, 149.0), Align2::LEFT_TOP, "EMPIRECRAFT", title(82.0), GLINT);
        self.server_line(&p, pos2(56.0, 262.0), clock);
        self.news(&p);
        self.launcher_update(ui);

        let deck = Rect::from_min_max(pos2(40.0, 526.0), pos2(1080.0, 648.0));
        theme::panel(&p, deck);
        let left = deck.left() + 26.0;
        p.text(pos2(left, deck.top() + 17.0), Align2::LEFT_TOP, "Ваш нік у грі", bold(16.0), MUTED);
        let problem = nick_problem(&self.settings.nick);
        let show = problem.filter(|_| self.nick_touched || !self.settings.nick.is_empty());
        let spot = Rect::from_min_size(pos2(left, deck.top() + 41.0), vec2(256.0, 44.0));
        ui.add_enabled_ui(!self.busy(), |ui| {
            let mut inner = ui.new_child(egui::UiBuilder::new().scope_id(Id::unique("window")).max_rect(deck));
            let response = theme::field(&mut inner, spot, "nick", &mut self.settings.nick, "Наприклад, Bohdan_7", show.is_some(), 24);
            if response.lost_focus() && inner.input(|i| i.key_pressed(Key::Enter)) && matches!(self.phase, Phase::Idle(_)) {
                self.play(ui.ctx());
            }
        });
        if let Some(problem) = show {
            line(&p, pos2(left, deck.top() + 91.0), Align2::LEFT_TOP, 270.0, problem, body(15.0), RED);
        }

        let middle = Rect::from_min_max(pos2(left + 290.0, deck.top() + 14.0), pos2(deck.right() - 306.0, deck.bottom() - 14.0));
        self.middle(ui, &p, middle, clock);

        let big = Rect::from_min_size(pos2(deck.right() - 280.0, deck.top() + 22.0), vec2(254.0, 72.0));
        let enter = ui.input(|i| i.key_pressed(Key::Enter)) && ui.memory(|m| m.focused().is_none());
        match self.phase {
            Phase::Working { .. } => {
                if button(ui, big.shrink2(vec2(30.0, 12.0)), "main", "Зупинити", Kind::Plain, true).clicked() {
                    self.work.progress.cancel.store(true, Ordering::Relaxed);
                }
            }
            Phase::Idle(status) => {
                let name = match status {
                    Status::Missing => "Встановити",
                    Status::Outdated => "Оновити",
                    Status::Ready => "Грати",
                };
                if button(ui, big, "main", name, Kind::Main, true).clicked() || enter {
                    self.play(ui.ctx());
                }
            }
            Phase::Offline => {
                if button(ui, big, "main", "Ще раз", Kind::Main, true).clicked() || enter {
                    self.act(Action::Retry);
                }
            }
            Phase::Checking => {
                button(ui, big, "main", "Грати", Kind::Main, false);
            }
            Phase::Playing | Phase::Updating => {
                button(ui, big, "main", if self.phase == Phase::Playing { if self.work.ready.load(Ordering::Relaxed) { "У грі" } else { "Чекаємо" } } else { "Оновлення" }, Kind::Main, false);
            }
        }
    }

    fn middle(&mut self, ui: &mut Ui, p: &Painter, rect: Rect, clock: f32) {
        let (head, note) = match self.phase {
            Phase::Checking => ("Дивлюся, чи є нове".to_string(), "Це кілька секунд".to_string()),
            Phase::Offline => ("Немає зв'язку".into(), "Перевірте інтернет і натисніть «Ще раз»".into()),
            Phase::Idle(Status::Missing) => ("Перше встановлення".into(), "Близько 1,6 ГБ. Усе зроблю сам: Java, гру та моди, а тоді відкрию гру".into()),
            Phase::Idle(Status::Outdated) => ("Вийшло оновлення збірки".into(), "Завантажу лише змінене. Ваші світи й клавіші не зміняться".into()),
            Phase::Idle(Status::Ready) => ("Усе готово".into(), "Моди найсвіжіші. Гра відкривається кілька хвилин".into()),
            Phase::Playing if self.work.ready.load(Ordering::Relaxed) => ("Гра відкрита".into(), "Гарної гри! Лаунчер можна закрити, гра лишиться".into()),
            Phase::Playing => ("Гра відкривається".into(), "Модів багато, тож це кілька хвилин. Нічого не натискайте".into()),
            Phase::Working { .. } | Phase::Updating => (self.work.progress.stage.lock().unwrap_or_else(|e| e.into_inner()).clone(), String::new()),
        };
        let moving = matches!(self.phase, Phase::Working { .. } | Phase::Updating) || self.phase == Phase::Playing && !self.work.ready.load(Ordering::Relaxed);
        if !moving {
            let color = if self.phase == Phase::Idle(Status::Ready) { GREEN } else { CREAM };
            line(p, rect.min + vec2(0.0, 10.0), Align2::LEFT_TOP, rect.width(), &head, bold(21.0), color);
            paragraph(p, rect.min + vec2(0.0, 40.0), rect.width(), &note, body(16.5), MUTED);
        } else {
            line(p, rect.min + vec2(0.0, 4.0), Align2::LEFT_TOP, rect.width(), &head, bold(19.0), CREAM);
            let (done, total) = (self.work.progress.done.load(Ordering::Relaxed), self.work.progress.total.load(Ordering::Relaxed));
            let counting = total > 0 && self.phase != Phase::Playing;
            theme::bar(p, Rect::from_min_size(rect.min + vec2(0.0, 34.0), vec2(rect.width(), 18.0)), counting.then(|| done as f32 / total as f32), clock);
            let text = if counting { self.speed(done, total) } else { note };
            paragraph(p, rect.min + vec2(0.0, 58.0), rect.width(), &text, body(15.5), MUTED);
        }
        if matches!(self.phase, Phase::Idle(_)) && self.manual.iter().any(|(_, have)| *have != Presence::Right) {
            let name = format!("Немає файлу {}. Як додати", self.manual[0].0.name);
            let spot = Rect::from_min_size(pos2(56.0, 474.0), vec2(330.0, 38.0));
            if button(ui, spot, "manual", &name, Kind::Plain, true).clicked() {
                self.page = Page::Mods;
            }
        }
    }

    fn speed(&mut self, done: u64, total: u64) -> String {
        let (since, before, mut rate) = self.speed;
        let passed = since.elapsed().as_secs_f64();
        if passed > 1.0 {
            let now = done.saturating_sub(before) as f64 / passed;
            rate = if rate == 0.0 { now } else { rate * 0.7 + now * 0.3 };
            self.speed = (Instant::now(), done, rate);
        }
        let mut text = format!("{} з {}", pack::size(done), pack::size(total));
        if rate > 50_000.0 && done < total {
            let left = (total - done) as f64 / rate;
            let time = if left > 90.0 { format!("{} хв", (left / 60.0).ceil()) } else { format!("{} с", left.ceil()) };
            text += &format!(", {} МБ/с, лишилося {time}", format!("{:.1}", rate / 1e6).replace('.', ","));
        }
        text
    }

    fn server_line(&self, p: &Painter, at: Pos2, clock: f32) {
        let address = self.address();
        let (color, text) = match self.online {
            _ if !address_ok(&address) => (MUTED, "Сервер ще не відкрито, можна грати у своєму світі".to_string()),
            Some(o) => (GREEN, format!("Сервер працює, гравців {} з {}", o.players, o.max)),
            None => (RED, "Сервер зараз не відповідає".into()),
        };
        if color == GREEN {
            p.circle_filled(at + vec2(7.0, 12.0), 6.0 + 4.0 * (0.5 + 0.5 * (clock * 2.0).sin()), theme::faded(GREEN, 0.25));
        }
        p.circle_filled(at + vec2(7.0, 12.0), 5.5, color);
        p.text(at + vec2(24.0, 0.0), Align2::LEFT_TOP, text, bold(19.0), CREAM);
    }

    fn news(&self, p: &Painter) {
        let Some(channel) = self.channel.as_ref().filter(|c| !c.news.is_empty()) else { return };
        let width = 340.0;
        let items: Vec<_> = channel.news.iter().take(3).map(|n| (n, p.layout(n.text.clone(), body(16.0), MUTED, width - 44.0))).collect();
        let height = 60.0 + items.iter().map(|(_, g)| g.size().y + 46.0).sum::<f32>();
        let rect = Rect::from_min_size(pos2(740.0, 96.0), vec2(width, height.min(410.0)));
        theme::panel(p, rect);
        p.text(rect.min + vec2(22.0, 16.0), Align2::LEFT_TOP, "Новини", title(25.0), GOLD);
        let mut y = rect.top() + 62.0;
        for (item, text) in items {
            let end = text.size().y + 26.0;
            if y + end > rect.bottom() - 8.0 {
                break;
            }
            line(p, pos2(rect.left() + 22.0, y), Align2::LEFT_TOP, width - 130.0, &item.title, bold(18.0), CREAM);
            p.text(pos2(rect.right() - 22.0, y + 2.0), Align2::RIGHT_TOP, &item.date, body(14.0), theme::faded(MUTED, 0.8));
            p.galley(pos2(rect.left() + 22.0, y + 24.0), text, MUTED);
            y += end + 20.0;
        }
    }

    fn launcher_update(&mut self, ui: &mut Ui) {
        let Some(file) = self.channel.as_ref().and_then(|c| c.launcher.clone()).filter(|f| selfupdate::newer(f)) else { return };
        if !self.busy() && button(ui, Rect::from_min_size(pos2(56.0, 306.0), vec2(330.0, 42.0)), "self", &format!("Оновити лаунчер до {}", file.version), Kind::Plain, true).clicked() {
            self.phase = Phase::Updating;
            self.work.update_launcher(file);
        }
    }

    fn page_mods(&mut self, ui: &mut Ui) {
        let p = ui.painter().clone();
        let free = !self.busy();
        let left = Rect::from_min_max(pos2(40.0, 88.0), pos2(656.0, 648.0));
        theme::panel(&p, left);
        p.text(left.min + vec2(26.0, 18.0), Align2::LEFT_TOP, "Мої моди", title(30.0), GOLD);
        paragraph(&p, left.min + vec2(26.0, 62.0), 380.0, "Додаткові моди для вас. Перетягніть файл .jar у вікно або натисніть «Додати».", body(16.0), MUTED);
        if button(ui, Rect::from_min_size(pos2(left.right() - 176.0, left.top() + 26.0), vec2(150.0, 46.0)), "add", "Додати", Kind::Main, free).clicked() {
            self.work.choose_mods(self.settings.dirs());
        }
        let list = Rect::from_min_max(left.min + vec2(18.0, 122.0), left.max - vec2(18.0, 18.0));
        theme::divider(&p, list.min + vec2(8.0, -4.0), list.width() - 16.0);
        if self.extras.is_empty() {
            let c = list.center();
            p.text(c - vec2(0.0, 16.0), Align2::CENTER_CENTER, "Тут поки порожньо", bold(20.0), CREAM);
            p.text(c + vec2(0.0, 12.0), Align2::CENTER_CENTER, "Для гри на сервері більше нічого не потрібно, крім того, що праворуч", body(16.0), MUTED);
        }
        let row = 58.0;
        let hidden = (self.extras.len() as f32 * row - list.height()).max(0.0);
        if ui.rect_contains_pointer(list) {
            self.scroll -= ui.input(|i| i.smooth_scroll_delta.y);
        }
        self.scroll = self.scroll.clamp(0.0, hidden);
        let mut inner = ui.new_child(egui::UiBuilder::new().id_salt("mods").max_rect(list));
        inner.set_clip_rect(list);
        let (mut toggled, mut removed) = (None, None);
        for (i, extra) in self.extras.iter().enumerate() {
            let spot = Rect::from_min_size(list.min + vec2(8.0, 4.0 + i as f32 * row - self.scroll), vec2(list.width() - 16.0, row - 4.0));
            if !list.intersects(spot) {
                continue;
            }
            let name = Rect::from_min_max(spot.min, pos2(spot.right() - 130.0, spot.bottom()));
            if theme::switch(&inner, name, &extra.file, extra.on, &extra.file, if extra.on { "Увімкнено" } else { "Вимкнено, гра його не бачить" }) && free {
                toggled = Some(extra.clone());
            }
            let cut = Rect::from_center_size(pos2(spot.right() - 56.0, spot.center().y), vec2(104.0, 34.0));
            if button(&inner, cut, &format!("cut {}", extra.file), "Прибрати", Kind::Plain, free).clicked() {
                removed = Some(extra.file.clone());
            }
        }
        if hidden > 0.0 {
            let share = list.height() / (list.height() + hidden);
            let top = list.top() + (list.height() * (1.0 - share)) * self.scroll / hidden;
            p.rect_filled(Rect::from_min_size(pos2(list.right() - 2.0, top), vec2(4.0, list.height() * share)), 2, LINE);
        }
        let dirs = self.settings.dirs();
        if let Some(file) = removed {
            self.notice = Some(Notice { title: "Прибрати мод?".into(), text: format!("Файл {file} буде видалено. Якщо він ще знадобиться, краще вимкніть його перемикачем."), action: Some(("Прибрати", Action::Remove(file))) });
        }
        if let Some(result) = toggled.map(|e| extras::toggle(&dirs, &e)) {
            if let Err(e) = result {
                self.fail(&e);
            }
            self.refresh();
        }

        let right = Rect::from_min_max(pos2(676.0, 88.0), pos2(1080.0, 648.0));
        theme::panel(&p, right);
        let (x, width) = (right.left() + 26.0, right.width() - 52.0);
        p.text(pos2(x, right.top() + 18.0), Align2::LEFT_TOP, "Збірка сервера", title(30.0), GOLD);
        let mods = self.channel.as_ref().map_or(0, |c| c.files.iter().filter(|f| f.path.starts_with("mods/")).count());
        let text = if mods > 0 { format!("{mods} модів ставляться й оновлюються самі. Робити нічого не треба.") } else { "Список з'явиться, коли буде зв'язок з інтернетом.".into() };
        let mut y = paragraph(&p, pos2(x, right.top() + 64.0), width, &text, body(16.5), MUTED) + 24.0;
        for (item, have) in self.manual.clone() {
            theme::divider(&p, pos2(x, y), width);
            y += 18.0;
            p.text(pos2(x, y), Align2::LEFT_TOP, &item.name, title(24.0), CREAM);
            let (color, state) = match have {
                Presence::Right => (GREEN, "Додано"),
                Presence::Other => (RED, "Інша версія"),
                Presence::Missing => (RED, "Немає"),
            };
            p.text(pos2(x + width, y + 6.0), Align2::RIGHT_TOP, state, bold(17.0), color);
            y = paragraph(&p, pos2(x, y + 36.0), width, &item.note, body(16.0), MUTED) + 10.0;
            y = paragraph(&p, pos2(x, y), width, &format!("Потрібен файл {}", item.file), body(15.0), theme::faded(CREAM, 0.85)) + 14.0;
            if have != Presence::Right {
                y = paragraph(&p, pos2(x, y), width, "Без нього своя гра працює, а сервер може не впустити.", body(16.0), CREAM) + 16.0;
                if button(ui, Rect::from_min_size(pos2(x, y), vec2(200.0, 44.0)), "add-manual", "Обрати файл", Kind::Main, free).clicked() {
                    self.work.choose_mods(self.settings.dirs());
                }
                y += 66.0;
            }
        }
        if !free {
            p.text(pos2(x, right.bottom() - 40.0), Align2::LEFT_TOP, "Поки гра працює, моди не змінити.", body(16.0), MUTED);
        }
    }

    fn page_settings(&mut self, ui: &mut Ui) {
        let p = ui.painter().clone();
        let all = Rect::from_min_max(pos2(40.0, 88.0), pos2(1080.0, 648.0));
        theme::panel(&p, all);
        let x = all.left() + 28.0;
        let width = all.width() - 56.0;
        p.text(pos2(x, all.top() + 18.0), Align2::LEFT_TOP, "Якість графіки", title(26.0), GOLD);
        line(&p, pos2(all.right() - 28.0, all.top() + 27.0), Align2::RIGHT_TOP, 560.0, "Міняє налаштування гри один раз. Далі можна підправити в самій грі", body(16.0), MUTED);
        let advised = Settings::default().quality;
        let cards = [
            (Quality::Low, "Слабкий комп'ютер", "Найбільше кадрів. Видно на 6 чанків, без тіней і хмар"),
            (Quality::Medium, "Звичайний", "Гарно й плавно. Видно на 10 чанків"),
            (Quality::High, "Потужний", "Найкраща картинка. Видно на 16 чанків"),
        ];
        let card = (width - 32.0) / 3.0;
        for (i, (quality, name, note)) in cards.into_iter().enumerate() {
            let rect = Rect::from_min_size(pos2(x + i as f32 * (card + 16.0), all.top() + 66.0), vec2(card, 112.0));
            let response = ui.interact(rect, ui.scope_id().with(name), Sense::click()).on_hover_cursor(egui::CursorIcon::PointingHand);
            let chosen = self.settings.quality == quality;
            response.widget_info(|| egui::WidgetInfo::selected(egui::Role::RadioButton, true, chosen, name));
            let glow = ui.ctx().animate_bool(response.id.with("g"), chosen);
            p.rect_filled(rect, 4, theme::mix(Color32::from_rgb(0x26, 0x1b, 0x13), Color32::from_rgb(0x4d, 0x37, 0x1d), glow.max(if response.hovered() { 0.4 } else { 0.0 })));
            p.rect_stroke(rect, 4, Stroke::new(1.0 + glow, theme::mix(LINE, GOLD, glow.max(if response.has_focus() { 1.0 } else { 0.0 }))), StrokeKind::Inside);
            p.circle_stroke(rect.min + vec2(24.0, 24.0), 8.0, Stroke::new(1.5, theme::mix(LINE, GOLD, glow)));
            p.circle_filled(rect.min + vec2(24.0, 24.0), 4.5 * glow, GLINT);
            p.text(rect.min + vec2(42.0, 14.0), Align2::LEFT_TOP, name, bold(19.0), CREAM);
            if quality == advised {
                p.text(rect.right_top() + vec2(-14.0, 17.0), Align2::RIGHT_TOP, "радимо вам", bold(14.0), GREEN);
            }
            paragraph(&p, rect.min + vec2(18.0, 48.0), card - 36.0, note, body(16.0), MUTED);
            if response.clicked() {
                self.settings.quality = quality;
            }
        }

        let half = (width - 48.0) / 2.0;
        let (a, b) = (x, x + half + 48.0);
        let y = all.top() + 216.0;
        theme::divider(&p, pos2(x, y - 12.0), width);
        let total = settings::total_memory();
        let (advised, most) = (settings::recommended(total), settings::largest(total));
        p.text(pos2(a, y + 8.0), Align2::LEFT_TOP, "Пам'ять для гри", title(24.0), GOLD);
        p.text(pos2(a + half, y + 11.0), Align2::RIGHT_TOP, gigabytes(self.settings.memory), bold(21.0), CREAM);
        theme::slider(ui, Rect::from_min_size(pos2(a, y + 44.0), vec2(half, 40.0)), "Пам'ять для гри", &mut self.settings.memory, 2048, most, 512, advised);
        let low = self.settings.memory < 4096;
        let note = if low { "Замало для цієї збірки: гра може закритися сама".to_string() } else { format!("У комп'ютері {}. Радимо {}, зелена позначка", gigabytes(total), gigabytes(advised)) };
        line(&p, pos2(a, y + 90.0), Align2::LEFT_TOP, half, &note, body(16.0), if low { RED } else { MUTED });

        p.text(pos2(b, y + 8.0), Align2::LEFT_TOP, "Адреса сервера", title(24.0), GOLD);
        let bad = !self.settings.address.is_empty() && !address_ok(&self.settings.address);
        let official = self.channel.as_ref().map(|c| c.server.address.clone()).unwrap_or_default();
        let hint = if official.is_empty() { "Наприклад, play.example.com:25565" } else { official.as_str() };
        theme::field(ui, Rect::from_min_size(pos2(b, y + 44.0), vec2(half, 42.0)), "address", &mut self.settings.address, hint, bad, 120);
        self.settings.address = self.settings.address.trim().to_string();
        let note = if bad { "Адреса пишеться так: ім'я або цифри, двокрапка, порт" } else if official.is_empty() { "Впишіть адресу сервера друга або свого" } else { "Порожньо: офіційний сервер" };
        line(&p, pos2(b, y + 92.0), Align2::LEFT_TOP, half, note, body(16.0), if bad { RED } else { MUTED });

        let y = y + 146.0;
        theme::divider(&p, pos2(x, y), width);
        let row = |x: f32, i: f32| Rect::from_min_size(pos2(x, y + 22.0 + i * 78.0), vec2(half, 54.0));
        if theme::switch(ui, row(a, 0.0), "fullscreen", self.settings.fullscreen, "На весь екран", "Гра одразу займе весь екран") {
            self.settings.fullscreen ^= true;
        }
        if theme::switch(ui, row(a, 1.0), "minimize", self.settings.minimize, "Згортати лаунчер", "Коли гра відкриється, вікно не заважатиме") {
            self.settings.minimize ^= true;
        }
        if theme::switch(ui, row(b, 0.0), "join", self.settings.join, "Одразу на сервер", "Без головного меню. Потрібна адреса сервера") {
            self.settings.join ^= true;
        }
        let folder = row(b, 1.0);
        let root = self.settings.dirs().root;
        p.text(folder.min + vec2(0.0, 2.0), Align2::LEFT_TOP, "Папка гри", bold(17.0), CREAM);
        line(&p, folder.min + vec2(0.0, 24.0), Align2::LEFT_TOP, half - 230.0, &root.display().to_string(), body(15.0), MUTED);
        if button(ui, Rect::from_min_size(pos2(folder.right() - 216.0, folder.top() + 5.0), vec2(104.0, 36.0)), "open", "Відкрити", Kind::Plain, true).clicked() {
            let _ = std::fs::create_dir_all(&root);
            paths::open(&root);
        }
        if button(ui, Rect::from_min_size(pos2(folder.right() - 104.0, folder.top() + 5.0), vec2(104.0, 36.0)), "change", "Змінити", Kind::Plain, !self.busy()).clicked() {
            self.work.choose_folder(root);
        }
    }

    fn page_help(&mut self, ui: &mut Ui) {
        let p = ui.painter().clone();
        let left = Rect::from_min_max(pos2(40.0, 88.0), pos2(640.0, 648.0));
        theme::panel(&p, left);
        p.text(left.min + vec2(26.0, 18.0), Align2::LEFT_TOP, "Щось не працює?", title(30.0), GOLD);
        let rows = [
            ("Перевірити й полагодити", "Гра не відкривається або зникли моди. Перевірю кожен файл і заміню погані. Світи лишаться.", "Полагодити"),
            ("Зібрати звіт", "Складу журнали гри в один файл, щоб надіслати його адміністрації в Discord.", "Зібрати"),
            ("Скріншоти", "Знімки екрана, зроблені в грі клавішею F2.", "Відкрити"),
            ("Папка гри", "Світи, моди й налаштування.", "Відкрити"),
        ];
        let dirs = self.settings.dirs();
        for (i, (name, note, action)) in rows.into_iter().enumerate() {
            let y = left.top() + 78.0 + i as f32 * 118.0;
            theme::divider(&p, pos2(left.left() + 26.0, y), left.width() - 52.0);
            p.text(pos2(left.left() + 26.0, y + 20.0), Align2::LEFT_TOP, name, bold(20.0), CREAM);
            paragraph(&p, pos2(left.left() + 26.0, y + 47.0), 370.0, note, body(16.0), MUTED);
            let enabled = i > 0 || !self.busy() && self.channel.is_some();
            if button(ui, Rect::from_min_size(pos2(left.right() - 166.0, y + 38.0), vec2(140.0, 42.0)), name, action, Kind::Plain, enabled).clicked() {
                match i {
                    0 => self.act(Action::Repair),
                    1 => self.act(Action::Report),
                    _ => {
                        let folder = if i == 2 { dirs.game().join("screenshots") } else { dirs.game() };
                        let _ = std::fs::create_dir_all(&folder);
                        paths::open(&folder);
                    }
                }
            }
        }
        let right = Rect::from_min_max(pos2(660.0, 88.0), pos2(1080.0, 648.0));
        theme::panel(&p, right);
        let (x, width) = (right.left() + 26.0, right.width() - 52.0);
        p.text(pos2(x, right.top() + 18.0), Align2::LEFT_TOP, "Часті питання", title(30.0), GOLD);
        let answers = [
            ("Чому гра відкривається так довго?", "У збірці понад 180 модів. Перший запуск триває до п'яти хвилин, далі швидше."),
            ("Де пароль?", "Лаунчер пароля не питає. Якщо сервер його просить, вводьте його вже в грі."),
            ("Гра смикається", "Оберіть «Слабкий комп'ютер» у налаштуваннях і закрийте браузер."),
            ("Чи можна грати без інтернету?", "Так, у своєму світі, коли гру вже встановлено."),
        ];
        let mut y = right.top() + 72.0;
        for (question, answer) in answers {
            y = paragraph(&p, pos2(x, y), width, question, bold(18.0), CREAM) + 3.0;
            y = paragraph(&p, pos2(x, y), width, answer, body(16.0), MUTED) + 20.0;
        }
        p.text(pos2(x, right.bottom() - 24.0), Align2::LEFT_BOTTOM, format!("Лаунчер {}, збірка {}", env!("CARGO_PKG_VERSION"), self.channel.as_ref().map_or("невідома", |c| c.commit.get(..7).unwrap_or(""))), body(15.0), theme::faded(MUTED, 0.8));
    }

    fn notice(&mut self, ui: &mut Ui, rect: Rect) {
        let Some(notice) = &self.notice else { return };
        let p = ui.painter().clone();
        ui.interact(rect.with_min_y(62.0), ui.scope_id().with("cover"), Sense::click());
        p.rect_filled(rect, 0, theme::faded(STONE, 0.72));
        let width = 560.0;
        let text = p.layout(notice.text.clone(), body(18.5), CREAM, width - 68.0);
        let card = Rect::from_center_size(rect.center(), vec2(width, text.size().y + 172.0));
        p.rect_filled(card, 3, STONE);
        theme::panel(&p, card);
        line(&p, card.min + vec2(34.0, 24.0), Align2::LEFT_TOP, width - 68.0, &notice.title, title(30.0), GOLD);
        p.galley(card.min + vec2(34.0, 72.0), text, CREAM);
        let action = notice.action.clone();
        let mut right = card.right() - 34.0;
        let mut chosen = None;
        let y = card.bottom() - 70.0;
        if let Some((name, action)) = action.clone() {
            let wide = p.layout_no_wrap(name.into(), title(20.0), CREAM).size().x + 44.0;
            if button(ui, Rect::from_min_size(pos2(right - wide, y), vec2(wide, 44.0)), "act", name, Kind::Main, true).clicked() || ui.input(|i| i.key_pressed(Key::Enter)) {
                chosen = Some(Some(action));
            }
            right -= wide + 14.0;
        }
        let kind = if action.is_some() { Kind::Plain } else { Kind::Main };
        let close = button(ui, Rect::from_min_size(pos2(right - 130.0, y), vec2(130.0, 44.0)), "close", if action.is_some() { "Закрити" } else { "Добре" }, kind, true);
        if close.clicked() || ui.input(|i| i.key_pressed(Key::Escape) || action.is_none() && i.key_pressed(Key::Enter)) {
            chosen = Some(None);
        }
        if let Some(action) = chosen {
            self.notice = None;
            ui.input_mut(|i| i.consume_key(egui::Modifiers::NONE, Key::Enter));
            if let Some(action) = action {
                self.act(action);
            }
        }
    }
}

fn gigabytes(megabytes: u64) -> String {
    let value = (megabytes as f64 / 1024.0 * 2.0).round() / 2.0;
    if value.fract() == 0.0 { format!("{value:.0} ГБ") } else { format!("{value:.1} ГБ").replace('.', ",") }
}

/// Для запуску: значок вікна.
pub fn icon() -> egui::IconData {
    let image = image::load_from_memory(include_bytes!("../../assets/icon.png")).expect("вбудований значок").to_rgba8();
    egui::IconData { width: image.width(), height: image.height(), rgba: image.into_raw() }
}
