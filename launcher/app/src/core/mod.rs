//! Усе, що лаунчер робить без вікна: файли, мережа, встановлення, запуск.
pub mod channel;
pub mod crash;
pub mod extras;
pub mod game;
pub mod net;
pub mod pack;
pub mod paths;
pub mod ping;
pub mod runtime;
pub mod selfupdate;
pub mod settings;

/// Помилка, яку показують гравцеві: одразу людською мовою.
pub type Res<T> = Result<T, String>;

/// Пояснює системну помилку файлу, а не показує її код.
pub fn file_error(what: &str, path: &std::path::Path, error: &std::io::Error) -> String {
    use std::io::ErrorKind::*;
    match error.kind() {
        StorageFull => "На диску закінчилося місце. Звільніть кілька гігабайтів і натисніть ще раз.".into(),
        PermissionDenied => format!(
            "Windows не дає {what}: {}. Закрийте гру та програми, що тримають цей файл. Якщо не допомогло, перевірте антивірус.",
            path.display()
        ),
        _ => format!("Не вдалося {what}: {} ({error})", path.display()),
    }
}
