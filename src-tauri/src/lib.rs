#[cfg_attr(mobile, tauri::mobile_entry_point)]
pub fn run() {
    // The reader view only shows the bundled page; remote sites open in the separate native WebView.
    let reader_guard = tauri::plugin::Builder::<tauri::Wry, ()>::new("reader-guard")
        .on_navigation(|_, url| matches!(url.host_str(), Some("tauri.localhost" | "localhost")))
        .build();

    tauri::Builder::default()
        .plugin(reader_guard)
        .run(tauri::generate_context!())
        .expect("error while running Lettura Browser");
}
