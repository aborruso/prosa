use std::sync::OnceLock;

use adblock::lists::{FilterSet, ParseOptions, RuleTypes};
use adblock::request::Request;
use adblock::Engine;
use jni::objects::{JClass, JString};
use jni::sys::{jboolean, jint, jlong, JNI_FALSE};
use jni::JNIEnv;

// Research build for issue #183: trackers and ads, each its own engine, built on the phone from the text lists.
static TRACKERS: OnceLock<Engine> = OnceLock::new();
static ADS: OnceLock<Engine> = OnceLock::new();

fn string(env: &mut JNIEnv, s: &JString) -> Option<String> {
    env.get_string(s).ok().map(Into::into)
}

/// Builds engine `which` (0 trackers, 1 ads) from the list text; returns the serialized size, or -1.
#[unsafe(no_mangle)]
pub extern "system" fn Java_io_github_aborruso_prosa_Adblock_build<'l>(
    mut env: JNIEnv<'l>, _: JClass<'l>, which: jint, text: JString<'l>,
) -> jlong {
    let Some(text) = string(&mut env, &text) else { return -1 };
    let mut set = FilterSet::new(false);
    set.add_filter_list(text, ParseOptions { rule_types: RuleTypes::NetworkOnly, ..Default::default() });
    let engine = Engine::new_with_filter_set(set);
    let size = engine.serialize().len() as jlong;
    let slot = if which == 0 { &TRACKERS } else { &ADS };
    if slot.set(engine).is_ok() { size } else { -1 }
}

/// 1 when a tracker rule blocks the request, 2 when an ad rule does (if `ads` is true), 0 otherwise.
#[unsafe(no_mangle)]
pub extern "system" fn Java_io_github_aborruso_prosa_Adblock_check<'l>(
    mut env: JNIEnv<'l>, _: JClass<'l>,
    url: JString<'l>, source: JString<'l>, kind: JString<'l>, ads: jboolean,
) -> jint {
    let (Some(url), Some(source), Some(kind)) =
        (string(&mut env, &url), string(&mut env, &source), string(&mut env, &kind)) else { return 0 };
    let Ok(request) = Request::new(&url, &source, &kind, "GET") else { return 0 };
    if TRACKERS.get().is_some_and(|e| e.check_network_request(&request).should_block()) { return 1 }
    if ads != JNI_FALSE && ADS.get().is_some_and(|e| e.check_network_request(&request).should_block()) { return 2 }
    0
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
