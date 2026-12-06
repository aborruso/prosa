use std::collections::HashMap;
use std::sync::OnceLock;

use adblock::lists::{FilterSet, ParseOptions, RuleTypes};
use adblock::request::Request;
use adblock::Engine;
use jni::objects::{JByteArray, JClass, JObjectArray, JString};
use jni::sys::{jboolean, jint, JNI_FALSE, JNI_TRUE};
use jni::JNIEnv;

// Blocking of trackers and ads (issue #191): two engines, built on the phone from the filter lists in assets/adblock.
static TRACKERS: OnceLock<Engine> = OnceLock::new();
static ADS: OnceLock<Engine> = OnceLock::new();

/// A list's text, with uBlock Origin's `!#include` lines replaced by the files they name, from the same folder.
fn list(files: &HashMap<String, String>, name: &str) -> String {
    let dir = name.rfind('/').map_or("", |i| &name[..=i]);
    files.get(name).map_or_else(String::new, |text| {
        text.lines()
            .map(|line| match line.strip_prefix("!#include ") {
                Some(included) => list(files, &format!("{dir}{}", included.trim())),
                None => line.to_owned(),
            })
            .collect::<Vec<_>>()
            .join("
")
    })
}

fn engine(texts: Vec<String>) -> Engine {
    let mut set = FilterSet::new(false);
    for text in texts {
        set.add_filter_list(text, ParseOptions { rule_types: RuleTypes::NetworkOnly, ..Default::default() });
    }
    Engine::new_with_filter_set(set)
}

/// Trackers: EasyPrivacy and uBO Privacy, with only the exceptions of uBO Unbreak. Ads: EasyList, uBO filters,
/// EasyList Italy and the whole of uBO Unbreak (issue #188).
fn engines(files: &HashMap<String, String>) -> (Engine, Engine) {
    let unbreak = list(files, "ubo/unbreak.txt");
    let exceptions = unbreak.lines().filter(|l| l.starts_with("@@") || l.contains("badfilter")).collect::<Vec<_>>().join("
");
    let trackers = engine(vec![list(files, "easyprivacy.txt"), list(files, "ubo/privacy.txt"), exceptions]);
    let ads = engine(vec![list(files, "easylist.txt"), list(files, "ubo/filters.txt"), list(files, "easylistitaly.txt"), unbreak]);
    (trackers, ads)
}

/// 1 when the trackers engine blocks the request, 2 when the ads engine does (only if `ads`), 0 otherwise.
fn verdict(trackers: &Engine, ads: Option<&Engine>, url: &str, source: &str, kind: &str) -> i32 {
    let Ok(request) = Request::new(url, source, kind, "GET") else { return 0 };
    if trackers.check_network_request(&request).should_block() {
        1
    } else if ads.is_some_and(|e| e.check_network_request(&request).should_block()) {
        2
    } else {
        0
    }
}

/// Builds both engines from the list files, given as paths under assets/adblock and their bytes.
#[unsafe(no_mangle)]
pub extern "system" fn Java_io_github_aborruso_prosa_Adblock_build<'l>(
    mut env: JNIEnv<'l>, _: JClass<'l>, names: JObjectArray<'l>, contents: JObjectArray<'l>,
) -> jboolean {
    let mut files = HashMap::new();
    let count = env.get_array_length(&names).unwrap_or(0);
    for i in 0..count {
        let (Ok(name), Ok(bytes)) = (env.get_object_array_element(&names, i), env.get_object_array_element(&contents, i)) else { return JNI_FALSE };
        let Ok(name) = env.get_string(&JString::from(name)).map(String::from) else { return JNI_FALSE };
        let Ok(bytes) = env.convert_byte_array(JByteArray::from(bytes)) else { return JNI_FALSE };
        files.insert(name, String::from_utf8_lossy(&bytes).into_owned());
    }
    let (trackers, ads) = engines(&files);
    drop(files);
    if TRACKERS.set(trackers).is_ok() && ADS.set(ads).is_ok() { JNI_TRUE } else { JNI_FALSE }
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_io_github_aborruso_prosa_Adblock_check<'l>(
    mut env: JNIEnv<'l>, _: JClass<'l>, url: JString<'l>, source: JString<'l>, kind: JString<'l>, ads: jboolean,
) -> jint {
    let mut string = |s: &JString| env.get_string(s).ok().map(String::from);
    let (Some(url), Some(source), Some(kind)) = (string(&url), string(&source), string(&kind)) else { return 0 };
    let Some(trackers) = TRACKERS.get() else { return 0 };
    verdict(trackers, ADS.get().filter(|_| ads != JNI_FALSE), &url, &source, &kind)
}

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

#[cfg(test)]
mod tests {
    use super::*;
    use std::path::Path;

    /// The committed lists, read as the app reads them from its assets.
    fn files() -> HashMap<String, String> {
        let root = Path::new(env!("CARGO_MANIFEST_DIR")).join("gen/android/app/src/main/assets/adblock");
        let mut files = HashMap::new();
        for dir in ["", "ubo/"] {
            for entry in std::fs::read_dir(root.join(dir)).unwrap() {
                let path = entry.unwrap().path();
                if path.extension().is_some_and(|e| e == "txt") {
                    let name = format!("{dir}{}", path.file_name().unwrap().to_str().unwrap());
                    files.insert(name, std::fs::read_to_string(&path).unwrap());
                }
            }
        }
        files
    }

    #[test]
    fn known_requests() {
        let (trackers, ads) = engines(&files());
        let check = |url, source, kind, with_ads: bool| verdict(&trackers, with_ads.then_some(&ads), url, source, kind);
        let page = "https://www.corriere.it/";
        // Trackers, blocked whether ads are allowed or not.
        assert_eq!(check("https://www.google-analytics.com/analytics.js", page, "script", true), 1);
        assert_eq!(check("https://www.googletagmanager.com/gtag/js?id=G-X", page, "script", false), 1);
        // Ads, blocked unless allowed.
        assert_eq!(check("https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js", page, "script", true), 2);
        assert_eq!(check("https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js", page, "script", false), 0);
        // The site's own files.
        assert_eq!(check("https://www.corriere.it/assets/main.css", page, "stylesheet", true), 0);
        assert_eq!(check("https://images2.corriereobjects.it/methode_image/foto.jpg", page, "image", true), 0);
        assert_eq!(check("https://upload.wikimedia.org/wikipedia/commons/a/a1/Faro.jpg", "https://it.wikipedia.org/wiki/Faro", "image", true), 0);
    }
}
