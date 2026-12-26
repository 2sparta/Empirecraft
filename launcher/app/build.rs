fn main() {
    println!("cargo:rerun-if-changed=assets/icon.ico");
    #[cfg(windows)]
    windows();
    #[cfg(not(windows))]
    if std::env::var("CARGO_CFG_WINDOWS").is_ok() {
        windows();
    }
}

fn windows() {
    let mut resource = winresource::WindowsResource::new();
    resource.set_icon("assets/icon.ico").set("ProductName", "EmpireCraft").set("FileDescription", "Лаунчер EmpireCraft").set("LegalCopyright", "EmpireCraft");
    resource.set_manifest(include_str!("assets/app.manifest"));
    if std::env::var("CARGO_CFG_TARGET_ENV").as_deref() == Ok("gnu") && !cfg!(windows) {
        resource.set_windres_path("x86_64-w64-mingw32-windres").set_ar_path("x86_64-w64-mingw32-ar");
    }
    resource.compile().expect("значок і опис файлу");
}
