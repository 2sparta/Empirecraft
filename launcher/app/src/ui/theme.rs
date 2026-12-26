//! Кольори, шрифти й намальовані вручну частини вікна.
use eframe::egui::{self, Align2, Color32, CornerRadius, FontData, FontDefinitions, FontFamily, FontId, Painter, Pos2, Rect, Response, Sense, Stroke, StrokeKind, Ui, Vec2, pos2, vec2};
use std::sync::Arc;

pub const GOLD: Color32 = Color32::from_rgb(0xe2, 0xb5, 0x62);
pub const GLINT: Color32 = Color32::from_rgb(0xff, 0xe9, 0xb8);
pub const CREAM: Color32 = Color32::from_rgb(0xf4, 0xe7, 0xcb);
pub const MUTED: Color32 = Color32::from_rgb(0xc3, 0xb0, 0x92);
pub const INK: Color32 = Color32::from_rgb(0x2a, 0x1a, 0x10);
pub const STONE: Color32 = Color32::from_rgb(0x19, 0x12, 0x0f);
pub const GREEN: Color32 = Color32::from_rgb(0x8f, 0xc2, 0x6e);
pub const RED: Color32 = Color32::from_rgb(0xf0, 0x8a, 0x6c);
pub const LINE: Color32 = Color32::from_rgb(0x6f, 0x52, 0x2f);

pub fn fonts(ctx: &egui::Context) {
    let mut fonts = FontDefinitions::default();
    let files: [(&str, &'static [u8]); 3] = [
        ("title", include_bytes!("../../assets/Alegreya-ExtraBold.ttf")),
        ("body", include_bytes!("../../assets/AlegreyaSans-Medium.ttf")),
        ("bold", include_bytes!("../../assets/AlegreyaSans-Bold.ttf")),
    ];
    for (name, data) in files {
        fonts.font_data.insert(name.into(), Arc::new(FontData::from_static(data)));
        fonts.families.insert(FontFamily::Name(name.into()), vec![name.into()]);
    }
    fonts.families.insert(FontFamily::Proportional, vec!["body".into()]);
    ctx.set_fonts(fonts);
    ctx.all_styles_mut(|style| {
        style.visuals = egui::Visuals::dark();
        style.visuals.override_text_color = Some(CREAM);
        style.visuals.selection.bg_fill = Color32::from_rgb(0x7a, 0x55, 0x26);
        style.visuals.text_cursor.stroke = Stroke::new(2.0, GOLD);
    });
}

fn family(name: &str, size: f32) -> FontId {
    FontId::new(size, FontFamily::Name(name.into()))
}
pub fn title(size: f32) -> FontId {
    family("title", size)
}
pub fn body(size: f32) -> FontId {
    family("body", size)
}
pub fn bold(size: f32) -> FontId {
    family("bold", size)
}

pub fn faded(color: Color32, alpha: f32) -> Color32 {
    color.gamma_multiply(alpha.clamp(0.0, 1.0))
}

pub fn mix(a: Color32, b: Color32, t: f32) -> Color32 {
    let m = |x: u8, y: u8| (x as f32 + (y as f32 - x as f32) * t) as u8;
    Color32::from_rgb(m(a.r(), b.r()), m(a.g(), b.g()), m(a.b(), b.b()))
}

/// Абзац із переносом; повертає нижній край.
pub fn paragraph(p: &Painter, at: Pos2, width: f32, text: &str, font: FontId, color: Color32) -> f32 {
    let galley = p.layout(text.into(), font, color, width);
    let bottom = at.y + galley.size().y;
    p.galley(at, galley, color);
    bottom
}

/// Рядок, який не вилізе за ширину: зайве ховає трикрапка.
pub fn line(p: &Painter, at: Pos2, anchor: Align2, width: f32, text: &str, font: FontId, color: Color32) -> Rect {
    let fits = |t: &str| p.layout_no_wrap(t.into(), font.clone(), color).size().x <= width;
    let mut shown = text.to_string();
    if !fits(&shown) {
        let mut chars: Vec<char> = text.chars().collect();
        while !chars.is_empty() && !fits(&(chars.iter().collect::<String>() + "…")) {
            chars.pop();
        }
        shown = chars.into_iter().collect::<String>().trim_end().to_string() + "…";
    }
    p.text(at, anchor, shown, font, color)
}

/// Темна дошка з подвійною золотою рамкою, як аркуші в меню гри.
pub fn panel(p: &Painter, rect: Rect) {
    p.rect_filled(rect, 3, Color32::from_rgba_unmultiplied(0x1b, 0x13, 0x0e, 232));
    p.rect_stroke(rect, 3, Stroke::new(1.5, LINE), StrokeKind::Inside);
    p.rect_stroke(rect.shrink(5.0), 1, Stroke::new(1.0, faded(LINE, 0.45)), StrokeKind::Inside);
    for corner in [rect.left_top(), rect.right_top(), rect.left_bottom(), rect.right_bottom()] {
        let inward = (rect.center() - corner).normalized();
        diamond(p, corner + vec2(inward.x.signum(), inward.y.signum()) * 5.5, 4.0, GOLD);
    }
}

pub fn diamond(p: &Painter, at: Pos2, r: f32, color: Color32) {
    p.add(egui::Shape::convex_polygon(vec![at - vec2(0.0, r), at + vec2(r, 0.0), at + vec2(0.0, r), at - vec2(r, 0.0)], color, Stroke::NONE));
}

pub fn divider(p: &Painter, from: Pos2, width: f32) {
    let middle = from + vec2(width / 2.0, 0.0);
    p.line_segment([from, middle - vec2(9.0, 0.0)], Stroke::new(1.0, LINE));
    p.line_segment([middle + vec2(9.0, 0.0), from + vec2(width, 0.0)], Stroke::new(1.0, LINE));
    diamond(p, middle, 3.5, GOLD);
}

#[derive(Clone, Copy, PartialEq)]
pub enum Kind {
    Main,
    Plain,
}

fn focus_ring(ui: &Ui, response: &Response, rect: Rect) {
    if response.has_focus() {
        ui.painter().rect_stroke(rect.expand(3.0), 5, Stroke::new(1.5, GLINT), StrokeKind::Outside);
    }
}

/// Кнопка. `id` рядком, бо напис на головній кнопці змінюється.
pub fn button(ui: &Ui, rect: Rect, id: &str, text: &str, kind: Kind, enabled: bool) -> Response {
    let sense = if enabled { Sense::click() } else { Sense::hover() };
    let response = ui.interact(rect, ui.scope_id().with(id), sense);
    response.widget_info(|| egui::WidgetInfo::labeled(egui::Role::Button, enabled, text));
    let response = if enabled { response.on_hover_cursor(egui::CursorIcon::PointingHand) } else { response };
    let hover = ui.ctx().animate_bool(response.id.with("h"), enabled && response.hovered());
    let down = if response.is_pointer_button_down_on() { 2.0 } else { 0.0 };
    let p = ui.painter();
    let face = rect.translate(vec2(0.0, down));
    let (label, size) = match kind {
        Kind::Main => {
            p.rect_filled(rect.translate(vec2(0.0, 5.0)), 5, Color32::from_rgb(0x5d, 0x3b, 0x16));
            let top = if enabled { mix(Color32::from_rgb(0xec, 0xc0, 0x6a), Color32::from_rgb(0xff, 0xdb, 0x92), hover) } else { Color32::from_rgb(0x83, 0x6c, 0x48) };
            let low = if enabled { mix(Color32::from_rgb(0xc0, 0x85, 0x35), Color32::from_rgb(0xdb, 0x9f, 0x48), hover) } else { Color32::from_rgb(0x64, 0x50, 0x33) };
            p.rect_filled(face, 5, low);
            gradient(p, face.shrink(1.5), top, low);
            p.rect_stroke(face, 5, Stroke::new(1.5, if enabled { GLINT } else { LINE }), StrokeKind::Inside);
            p.rect_stroke(face.shrink(5.0), 3, Stroke::new(1.0, faded(INK, 0.35)), StrokeKind::Inside);
            (if enabled { INK } else { faded(INK, 0.75) }, title((rect.height() * 0.44).min(34.0)))
        }
        Kind::Plain => {
            p.rect_filled(face, 4, mix(Color32::from_rgb(0x2c, 0x20, 0x17), Color32::from_rgb(0x4b, 0x36, 0x20), hover));
            p.rect_stroke(face, 4, Stroke::new(1.0, mix(LINE, GOLD, hover)), StrokeKind::Inside);
            (if enabled { mix(CREAM, GLINT, hover) } else { faded(MUTED, 0.55) }, bold(17.0))
        }
    };
    line(p, face.center() + vec2(0.0, 1.5), Align2::CENTER_CENTER, rect.width() - 14.0, text, size, label);
    focus_ring(ui, &response, face);
    response
}

pub fn gradient(p: &Painter, rect: Rect, top: Color32, bottom: Color32) {
    let mut mesh = egui::Mesh::default();
    for (at, color) in [(rect.left_top(), top), (rect.right_top(), top), (rect.right_bottom(), bottom), (rect.left_bottom(), bottom)] {
        mesh.colored_vertex(at, color);
    }
    mesh.add_triangle(0, 1, 2);
    mesh.add_triangle(0, 2, 3);
    p.add(mesh);
}

pub fn side_gradient(p: &Painter, rect: Rect, left: Color32, right: Color32) {
    let mut mesh = egui::Mesh::default();
    for (at, color) in [(rect.left_top(), left), (rect.right_top(), right), (rect.right_bottom(), right), (rect.left_bottom(), left)] {
        mesh.colored_vertex(at, color);
    }
    mesh.add_triangle(0, 1, 2);
    mesh.add_triangle(0, 2, 3);
    p.add(mesh);
}

/// Перемикач із назвою й поясненням на весь рядок: влучити легко.
pub fn switch(ui: &Ui, rect: Rect, id: &str, on: bool, name: &str, note: &str) -> bool {
    let response = ui.interact(rect, ui.scope_id().with(id), Sense::click()).on_hover_cursor(egui::CursorIcon::PointingHand);
    response.widget_info(|| egui::WidgetInfo::selected(egui::Role::CheckBox, true, on, name));
    let p = ui.painter();
    if response.hovered() {
        p.rect_filled(rect.expand2(vec2(8.0, 0.0)), 4, faded(GOLD, 0.08));
    }
    let t = ui.ctx().animate_bool(response.id.with("t"), on);
    let track = Rect::from_min_size(pos2(rect.left(), rect.center().y - 13.0), vec2(48.0, 26.0));
    p.rect_filled(track, 13, mix(Color32::from_rgb(0x3a, 0x2b, 0x1e), Color32::from_rgb(0x6f, 0x8f, 0x45), t));
    p.rect_stroke(track, 13, Stroke::new(1.0, mix(LINE, GOLD, t)), StrokeKind::Inside);
    p.circle_filled(pos2(track.left() + 13.0 + 22.0 * t, track.center().y), 9.0, mix(MUTED, GLINT, t));
    let x = track.right() + 14.0;
    let width = rect.right() - x;
    if note.is_empty() {
        line(p, pos2(x, rect.center().y), Align2::LEFT_CENTER, width, name, bold(17.0), CREAM);
    } else {
        line(p, pos2(x, rect.center().y - 10.0), Align2::LEFT_CENTER, width, name, bold(17.0), CREAM);
        line(p, pos2(x, rect.center().y + 11.0), Align2::LEFT_CENTER, width, note, body(15.0), MUTED);
    }
    focus_ring(ui, &response, rect);
    response.clicked()
}

/// Повзунок із кроком. Стрілки на клавіатурі теж рухають.
pub fn slider(ui: &Ui, rect: Rect, id: &str, value: &mut u64, from: u64, to: u64, step: u64, mark: u64) -> bool {
    let response = ui.interact(rect, ui.scope_id().with(id), Sense::click_and_drag()).on_hover_cursor(egui::CursorIcon::PointingHand);
    let p = ui.painter();
    let track = Rect::from_min_max(pos2(rect.left() + 10.0, rect.center().y - 4.0), pos2(rect.right() - 10.0, rect.center().y + 4.0));
    let place = |v: u64| track.left() + track.width() * (v.clamp(from, to) - from) as f32 / (to - from).max(1) as f32;
    let before = *value;
    if let Some(at) = response.interact_pointer_pos() {
        let t = ((at.x - track.left()) / track.width()).clamp(0.0, 1.0);
        *value = from + ((to - from) as f32 * t / step as f32).round() as u64 * step;
    }
    if response.has_focus() {
        ui.input(|i| {
            if i.key_pressed(egui::Key::ArrowRight) {
                *value += step;
            }
            if i.key_pressed(egui::Key::ArrowLeft) {
                *value = value.saturating_sub(step);
            }
        });
    }
    *value = (*value).clamp(from, to);
    response.widget_info(|| egui::WidgetInfo::slider(true, *value as f64, id));
    p.rect_filled(track, 4, Color32::from_rgb(0x3a, 0x2b, 0x1e));
    p.rect_filled(Rect::from_min_max(track.min, pos2(place(*value), track.bottom())), 4, GOLD);
    diamond(p, pos2(place(mark), track.top() - 7.0), 4.0, GREEN);
    p.circle_filled(pos2(place(*value), track.center().y), if response.hovered() { 12.0 } else { 10.5 }, GLINT);
    p.circle_filled(pos2(place(*value), track.center().y), 5.0, Color32::from_rgb(0x8d, 0x5d, 0x21));
    focus_ring(ui, &response, rect);
    *value != before
}

pub fn bar(p: &Painter, rect: Rect, share: Option<f32>, clock: f32) {
    p.rect_filled(rect, 4, Color32::from_rgb(0x3a, 0x2b, 0x1e));
    let inner = rect.shrink(2.0);
    let fill = match share {
        Some(t) => Rect::from_min_size(inner.min, Vec2::new(inner.width() * t.clamp(0.0, 1.0), inner.height())),
        None => {
            let (width, t) = (inner.width() * 0.28, (clock * 0.55).fract());
            let left = inner.left() - width + (inner.width() + width) * t;
            Rect::from_min_max(pos2(left.max(inner.left()), inner.top()), pos2((left + width).min(inner.right()), inner.bottom()))
        }
    };
    if fill.width() > 1.0 {
        p.rect_filled(fill, CornerRadius::same(3), GOLD);
        gradient(p, fill.shrink(1.0), GLINT, GOLD);
    }
    p.rect_stroke(rect, 4, Stroke::new(1.0, LINE), StrokeKind::Inside);
}

/// Поле вводу у власній рамці. Повертає, чи змінився текст.
pub fn field(ui: &mut Ui, rect: Rect, id: &str, text: &mut String, hint: &str, bad: bool, limit: usize) -> Response {
    let key = ui.scope_id().with(id);
    let focused = ui.memory(|m| m.has_focus(key));
    ui.painter().rect_filled(rect, 4, Color32::from_rgb(0x12, 0x0c, 0x09));
    let color = if bad { RED } else if focused { GOLD } else { LINE };
    ui.painter().rect_stroke(rect, 4, Stroke::new(if focused || bad { 2.0 } else { 1.0 }, color), StrokeKind::Inside);
    let edit = egui::TextEdit::singleline(text)
        .id(key)
        .font(bold(20.0))
        .frame(egui::Frame::NONE)
        .char_limit(limit)
        .text_color(CREAM)
        .align(Align2::LEFT_CENTER)
        .hint_text(egui::RichText::new(hint).font(body(18.0)).color(faded(MUTED, 0.6)));
    ui.put(rect.shrink2(vec2(14.0, 4.0)), edit)
}
