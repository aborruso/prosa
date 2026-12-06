---
type: Research
title: How adblock-rust would run inside Prosa on Android (aarch64)
description: Binding, size, memory, timings, request-type inference, blocked responses, cargo features and licence for brave/adblock-rust behind WebViewClient.shouldInterceptRequest
tags: [adblock, rust, jni, android, webview, research]
timestamp: 2026-12-06
issue: aborruso/prosa#181
---

# Short answer

- **Binding.** Put the JNI functions in Prosa's existing Rust library (`lettura_browser_lib`), which Tauri already loads. Use the `jni` crate directly, version 0.21.1, which is already in `src-tauri/Cargo.lock`. You need two `#[unsafe(no_mangle)] extern "system"` functions, `load(ByteArray)` and `shouldBlock(url, source, type, method)`, plus a Kotlin `object Adblock` with two `external fun`s. There is no need for UniFFI, which would add JNA, or for a second `.so`.
- **Threading is the decisive constraint.** adblock-rust's default `single-thread` feature makes `Engine` neither `Send` nor `Sync`, and WebView calls `shouldInterceptRequest` on many threads in parallel. Use `default-features = false, features = ["embedded-domain-resolver", "full-regex-handling"]` and keep the engine in a `static OnceLock<Engine>`.
  - Verified by compiling: the default features fail with `Rc<…> cannot be shared between threads safely`; the variant without `single-thread` builds.
  - On one thread the variant without `single-thread` was no slower: 5.0 µs against 5.0 µs per request (measured here).
- **Cost.**
  - **APK:** adding adblock-rust to an aarch64 `cdylib` with Prosa's release profile added about **2.5 MB** to the `.so`, about 1.0 MB once compressed. Measured here; this is an upper bound because some dependencies are already in Prosa.
  - **Engine file:** a serialized EasyList + EasyPrivacy engine is **6.0 MB**, 2.5 MB gzipped.
  - **Memory:** `deserialize` copies that file into the heap, so expect at least about 6 MB, plus a regex cache that grows with use. Brave's CI measured +3.4 MB over 1,000 requests on a bigger list.
  - **Time:** with EasyList + EasyPrivacy, loading took about 2 ms and one request about 5 µs on an x86_64 laptop. Brave's CI runner gives about 1.7 ms and about 6.5 µs, with Brave's larger main list. No Android or aarch64 figures are published.
- **Request type.** WebView does not give it. Infer it the way ABP, Edsuns and mlm-games do: headers first (`Accept` for images, CSS and HTML; ABP also uses `X-Requested-With`), then file extension, else `"other"`.
  - An unknown type becomes `RequestType::Other`. Untyped filters, which are most of them, still match; `$script` / `$image`-only filters and typed exceptions do not.
  - On 227k subresource requests from an older crawl, `"other"` changed 1.1 % of verdicts and extension inference 0.45 %. Some of those changes block requests that should load, some miss requests that should be blocked (measured here; indicative).
  - The page URL is not given either: use the `Referer` header, then a cached page URL.
- **Blocking.** Return `WebResourceResponse("text/plain", "utf-8", null)`. In current Chromium, a null stream with the 3-argument constructor becomes an **HTTP 404** for that resource (read in the source). Never block the main frame. The check must be fast, because it runs synchronously on a WebView thread-pool thread. Redirect targets, service-worker requests and (probably) WebSockets are not seen.
- **Licence.** MPL-2.0 is file-level copyleft. An MIT app may link it unmodified. You must tell recipients where the adblock-rust source is (MPL §3.2), and modifications to its files stay MPL. EasyList and EasyPrivacy have their own licence, which was not researched.

What each claim rests on is marked as **[source]** (read in code or docs), **[published]** (a number someone else measured, with where), **[measured here]** (run during this research), or **[unverified]**.

# Details

## 1. How Kotlin calls it

### What Prosa has today [source]

- `src-tauri/Cargo.toml` builds `lettura_browser_lib` as `["staticlib", "cdylib", "rlib"]`, with one dependency, `tauri = "2"`. The release profile is `lto = true`, `codegen-units = 1`, `opt-level = 3`, `panic = "abort"`, `strip = true`.
- Tauri's generated `Rust.kt` (in the git-ignored `generated/` folder) already does `System.loadLibrary("lettura_browser_lib")` and declares wry's own `external fun`s. Wry's `RustWebViewClient` calls `Rust.handleRequest(...)` from inside its own `shouldInterceptRequest`. So "Kotlin calls into this `.so` from `shouldInterceptRequest`" is already happening in Prosa, for the reader WebView.
- `src-tauri/Cargo.lock` already contains `jni 0.21.1` (Tauri's Android stack calls Java through JNI), so adding `jni = "0.21"` adds no new crate.
- The site WebView `site` uses `SiteClient`, which has no `shouldInterceptRequest` today. Adblocking would be a new override there; Tauri's reader WebView is not involved.
- Release builds run R8 (`optimization { enable = true }`). The generated `proguard-wry.pro`, which the `**/*.pro` fileTree picks up, already has `-keep class io.github.aborruso.prosa.* { native <methods>; }`. A Kotlin object in package `io.github.aborruso.prosa` keeps its native methods without a new rule.

### Options compared

| Option | What it adds | Verdict |
|---|---|---|
| JNI functions in `lettura_browser_lib` (jni crate) | ~0 new crates besides adblock; one `.so`, one build, LTO shares std/regex/serde with Tauri | **simplest** |
| Separate `cdylib` (as mlm-games does [30]) | second Rust build step in Gradle, second copy of std and shared crates, more for F-Droid to reproduce | more work, bigger |
| UniFFI | Kotlin bindings use **JNA** (`net.java.dev.jna:jna@aar`), i.e. another dependency with its own native lib [26] | overkill for 2 functions |

### Minimum code shape [measured here]

The code below compiled for `aarch64-linux-android`. It used Rust 1.100.1, NDK **29**.0.13846066 rather than the pinned 30, and Prosa's release profile. `llvm-readelf --dyn-syms` shows `Java_io_github_aborruso_prosa_Adblock_load` and `…_shouldBlock` exported after LTO and strip.

```toml
# src-tauri/Cargo.toml
jni = "0.21"
adblock = { version = "0.13.6", default-features = false, features = ["embedded-domain-resolver", "full-regex-handling"] }
```

```rust
// src-tauri/src/lib.rs
use std::sync::OnceLock;
use adblock::{Engine, request::Request};
use jni::JNIEnv;
use jni::objects::{JByteArray, JClass, JString};
use jni::sys::{JNI_FALSE, JNI_TRUE, jboolean};

static ENGINE: OnceLock<Engine> = OnceLock::new();

#[unsafe(no_mangle)]
pub extern "system" fn Java_io_github_aborruso_prosa_Adblock_load<'l>(
    env: JNIEnv<'l>, _: JClass<'l>, data: JByteArray<'l>,
) -> jboolean {
    let Ok(bytes) = env.convert_byte_array(&data) else { return JNI_FALSE };
    let mut engine = Engine::default();
    if engine.deserialize(&bytes).is_err() { return JNI_FALSE; }
    if ENGINE.set(engine).is_ok() { JNI_TRUE } else { JNI_FALSE }
}

fn string(env: &mut JNIEnv, s: &JString) -> Option<String> {
    env.get_string(s).ok().map(Into::into)
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_io_github_aborruso_prosa_Adblock_shouldBlock<'l>(
    mut env: JNIEnv<'l>, _: JClass<'l>,
    url: JString<'l>, source: JString<'l>, kind: JString<'l>, method: JString<'l>,
) -> jboolean {
    let Some(engine) = ENGINE.get() else { return JNI_FALSE };   // not loaded yet: allow
    let (Some(url), Some(source), Some(kind), Some(method)) = (
        string(&mut env, &url), string(&mut env, &source),
        string(&mut env, &kind), string(&mut env, &method),
    ) else { return JNI_FALSE };
    match Request::new(&url, &source, &kind, &method) {
        Ok(r) if engine.check_network_request(&r).should_block() => JNI_TRUE,
        _ => JNI_FALSE,
    }
}
```

```kotlin
// io/github/aborruso/prosa/Adblock.kt (not compiled or run here: sketch)
object Adblock {
    init { System.loadLibrary("lettura_browser_lib") } // idempotent; don't rely on Rust.kt having run first
    @JvmStatic external fun load(engine: ByteArray): Boolean
    @JvmStatic external fun shouldBlock(url: String, source: String, type: String, method: String): Boolean
}
```

Notes:

- **`panic = "abort"`.** Any panic in these functions kills the app, because nothing unwinds back to Java. The code above has no `unwrap`, and every failure means "allow". [source: Prosa Cargo.toml]
- **Loading the engine.** Read an APK asset (`assets.open(...).readBytes()`) on the existing `io` executor and call `Adblock.load`. Until it returns, `shouldBlock` allows everything.
  - Embedding the file with `include_bytes!` instead would add the full 6 MB to the `.so`. Native libs are stored uncompressed in Prosa's APK: the debug APK shows `lib/arm64-v8a/liblettura_browser_lib.so` as `Stored` [measured here]. An asset is deflated.
- **The serialized file must be built with the same adblock version that reads it.** The format "has a built-in version number"; there is "no guarantee that later versions of the format will be deserializable across minor versions"; and a same-version file skips FlatBuffer verification [5].
  - Generate it at build time, for example from a small Rust binary or `build.rs` that uses the version pinned by `Cargo.lock`.
  - **[measured here]** Two separate runs produced byte-identical files (sha256 `df7c0829…`). So did the `single-thread` and no-`single-thread` builds. Only one machine (Windows x86_64) was tested, so cross-machine determinism, which F-Droid needs, is **[unverified]**.
  - The lists change daily, so they must be vendored in the repo, not downloaded during the build, or two builds will differ.
  - Per `docs/fdroid.md`, adding a native dependency means re-running the `fdroid-trial` build.
  - adblock and its dependency tree have no C code: no `cc` or `-sys` crates other than `jni-sys`; `flatbuffers` has only a `rustc_version` build script [measured here, from the test crate's `Cargo.lock`].

### Threading [source + measured here]

- **Parallel calls.** Chromium's `AwContentsIoThreadClient::ShouldInterceptRequestAsync` posts each call to `base::ThreadPool` with `MayBlock()`, and marks it `ScopedBlockingCall(MAY_BLOCK)`: "This will ensure that the thread pool is expanded to avoid it being exhausted if all the threads end up waiting at the same time" [21][23]. Calls therefore run in parallel; wry's generated client says the same: "shouldInterceptRequest calls run in parallel". Android's docs only say the method "is called on a thread other than the UI thread" [15].
- **The default features do not fit.** With `single-thread`, which is on by default [2], `Engine` holds `Rc<FilterDataContext>` and `RefCell<RegexManager>` [6]. A `static OnceLock<Engine>` fails to compile; confirmed with the default features.
- **Without `single-thread`.** These become `Arc` and `Mutex`, and the crate statically asserts `Engine: Send + Sync` [5]. `check_network_request` takes `&self`, so threads share one engine. But `check_parameterised` takes the `RegexManager` lock at its start and holds it for the whole check (`borrow_regex_manager`, "Only one caller can borrow the regex manager at a time") [6]: **checks run one at a time across threads**. At ~5 µs per check (x86_64) that caps throughput near 200k checks/s, far above a page's request rate, but a slow regex check delays the others.
- **What `single-thread` costs to drop.** The README says `single-thread` "enables optimizations for rule matching speed and the amount of memory" [1]. On one thread I measured no difference: mean `Request::new` + check over 227k requests was 4.93–5.05 µs with it and 5.00–5.02 µs without [measured here, i7-1280P]. Contention between threads was not measured.
- **Other designs.** A `thread_local!` engine under `single-thread` would hold one copy, about 6 MB, per pool thread. A dedicated thread with a channel serialises all requests, like a mutex, and adds handoff latency. mlm-games' wrapper also drops `single-thread` and wraps the engine in a `Mutex`, with the comment "WebView request interception happens on multiple threads" [30].

## 2. Size, memory and time

### APK size [measured here; no published figure found]

Each variant is an aarch64 `cdylib` with Prosa's release profile, built with NDK 29 and Rust 1.100.1. The baseline exports one JNI function (`shouldBlock`); the adblock variants export `load` and `shouldBlock`.

| `.so` | bytes | gzip -9 |
|---|---|---|
| jni only (baseline) | 276,080 | 146,945 |
| jni + adblock, no `single-thread` | 2,759,408 | 1,129,645 |
| jni + adblock, default features (thread_local) | 2,758,032 | 1,129,592 |

- **The `.so` delta is about 2.48 MB raw and 0.98 MB compressed.** This is an upper bound for Prosa: `regex`, `idna`, `serde_json`, `memchr`, `percent-encoding`, `bitflags` and others are already in Prosa's `Cargo.lock`, though not necessarily all in the Android build. The rest is new, notably `addr` + `psl` (the embedded Public Suffix List) and `flatbuffers`.
- **Native libraries are stored uncompressed in Prosa's debug APK**, as above. If the release APK does the same (not checked), the APK, which F-Droid users download as-is, grows by the raw size.
- **Serialized engine asset [measured here]:**
  - EasyList + EasyPrivacy, both the 10 Nov 2026 copies in adblock-rust's `data/` folder: **5,977,373 B**, 2,477,859 B gzipped.
  - Brave's main list (about 197k lines): 8,586,565 B, 3,598,149 B gzipped.

### Memory

- **[source]** `deserialize` copies the bytes into its own aligned `Vec<u8>` (`VerifiedFlatbufferMemory::from_raw_unchecked`) [7]. The heap holds about the file size, roughly 6 MB for EasyList + EasyPrivacy, and the Kotlin `ByteArray` can be dropped afterwards.
- **[published, Brave CI, GitHub `ubuntu-latest-4-cores-public` x86_64, commit c4fb340, 24 Nov 2026]** Measured with a counting allocator [8][9], with the engine built **from list text** (not deserialized) for `brave-main-list` plus Brave's resources:
  - **9.68 MB** held after building (`memory-usage-final/brave-list-initial`);
  - **32.3 MB** peak while building from text, which a prebuilt serialized engine avoids;
  - **+3.44 MB** net held after 1,000 requests. The allocator counter is reset before the requests, so this is growth, not a total. What it consists of was not checked (the regex cache is a likely candidate).
- **[published, Brave, Jan 2026]** Moving the engine to FlatBuffers cut "memory consumption by 75%", "roughly 45 MB of memory savings … on every platform (Android, iOS and desktop)", with about 100,000 default filters. This was measured on the whole Brave browser process (screenshot of 1.79 against 1.85), not on a single engine [12]. It shows the direction, but it is not Prosa's number.

### Time

| What | Value | Where measured |
|---|---|---|
| Matching, EasyList+EasyPrivacy | 5.7 µs/request average (4.6 µs with "browser-focused API") | **[published]** Brave blog, 26 Jun 2019, adblock-rust **v0.1.21**, 2018 MacBook Pro i7 2.6 GHz, 242,945 requests from 500 sites [11] |
| Matching, brave-main-list (`rule-match-browserlike`) | 1.589 s per pass over the ~242,945-request corpus ≈ **6.5 µs/request**, using `Request::preparsed` (no URL/PSL parsing) | **[published]** Brave CI, x86_64 runner, 24 Nov 2026 [8][9] |
| First request on a fresh engine | 1.05 ms | **[published]** same CI (`rule-match-first-request`) |
| Deserialize, brave-main-list | **1.71 ms** | **[published]** same CI (`blocker_new/brave-list-deserialize`) |
| Build from list text, brave-main-list | 89 ms | **[published]** same CI |
| Deserialize, EasyList+EasyPrivacy | 1.7–1.9 ms median of 30 | **[measured here]** i7-1280P, Windows x86_64 |
| `Request::new` + check, EL+EP, 227k subresources | 4.9–5.3 µs mean | **[measured here]** same |
| Same, brave-main-list | 7.9 µs mean; deserialize 3.0 ms | **[measured here]** same |
| First request after deserialize | 0.1 ms (EL+EP), 1.6 ms (brave list), single samples | **[measured here]** same |

**No numbers on Android or aarch64 were found.** A phone core will be slower than these x86_64 figures, by an amount **[unverified]**. Even several times slower, matching stays in the tens of microseconds per request, and loading in the milliseconds to tens of milliseconds.

## 3. Giving it the request type

### What WebView provides [source]

- **`WebResourceRequest` has only** `getUrl`, `getMethod`, `getRequestHeaders`, `isForMainFrame`, `hasGesture` and `isRedirect` [17]. It has no resource type and no initiator or frame URL.
- **Chromium knows the destination internally but does not pass it on.** `AwWebResourceRequest` copies only the headers, `is_outermost_main_frame` and `has_user_gesture` [19b].
- **`Sec-Fetch-Dest` is set too late to be seen.** It is set in the network service's `URLLoader` (`SetFetchMetadataHeaders`) [22], which runs after WebView's proxying factory calls the app. From reading the code it is therefore **not** in `getRequestHeaders()`. Not tested on a device **[unverified on device]**.
- **The `X-Requested-With` that WebView adds is hidden from the app.** Chromium says the package-name header "should not be visible to shouldInterceptRequest" [19]. Only a page-set `X-Requested-With: XMLHttpRequest`, as jQuery sends, is visible.
- **The `Referer` header is visible.** WebView sets it into the headers it passes to the callback: "intentionally override if referrer header already exists" [19].

### What Chromium sends in `Accept` [published, MDN] [24]

| Resource | `Accept` |
|---|---|
| images | `image/avif,image/webp,image/apng,image/svg+xml,image/*,*/*;q=0.8` (155+: `image/jxl,…` first) |
| CSS | `text/css,*/*;q=0.1` |
| documents / iframes | `text/html,application/xhtml+xml,…` |
| scripts, audio, video | `*/*` |

`fetch` / XHR is not listed by MDN; it is normally `*/*` unless the page sets it. So `Accept` identifies images, CSS and frames, but **not** scripts, XHR or media; those need the file extension. These are desktop Chrome values; WebView sharing them is an inference **[unverified]**.

### What other Android projects do [source]

- **ABP `libadblockplus-android`** (GPLv3, archived 2021) [27] runs two detectors in order:
  - `HeadersContentTypeDetector`: `X-Requested-With: XMLHttpRequest` means XMLHTTPREQUEST, and `Accept` containing `text/html` means SUBDOCUMENT;
  - `UrlFileExtensionTypeDetector`: js, css, fonts, html, a long image list and a long media list.
  - Otherwise `ContentType.OTHER`. It never blocks main-frame requests ("never blocking main frame requests, just subrequests").
- **Edsuns/AdblockAndroid** (on brave/ad-block, C++) [28] does the same. It takes the first MIME type in `Accept` (`image/`, `/css`, `javascript`, `text/html`, `font/`, `audio/`/`video/`), then the extension, then `UNKNOWN`. It also skips the main frame.
- **mlm-games/adblock-rs-kt-wrapper** (adblock-rust over JNI, MPL-2.0, 2026) [30]: `RequestTypeMapper` maps `Accept` heuristics (css, javascript, image, font, video/audio, json/xml → xmlhttprequest, text/html → subdocument), then the extension (adds `.mjs`, `.m3u8`), else `"other"`.
- **Source URL.** ABP, Edsuns and DuckDuckGo [29] all get the page URL by switching to the main thread inside `runBlocking { withContext(Main) { webView.url } }` on **every** request. That blocks a pool thread on the UI thread per request.
  - For Prosa the cheaper choice is `request.requestHeaders["Referer"]`, falling back to a `@Volatile` page URL updated by `SiteClient`.
  - The `Referer` is the actual frame document, which is the right context for `$domain=` and third-party checks. Under the default `strict-origin-when-cross-origin` policy it is reduced to the origin, which is enough for host matching. It is absent under `no-referrer`.
  - This trade-off is reasoned from the sources, not measured.

### What adblock-rust does with an unknown type [source]

- **Unknown strings become `Other`.** `Request::new(url, source_url, request_type, method)` maps the type string with `cpt_match_type`. Unknown strings, including `""`, become `RequestType::Other` (`_ => RequestType::Other`). `ws:`/`wss:` URLs are forced to `Websocket` [3].
- **Untyped filters still match.** `Other` maps to `FROM_OTHER`. A filter with no type options gets `FROM_NETWORK_TYPES`, which includes `FROM_OTHER`, so untyped rules such as `||doubleclick.net^` still match [4].
- **Typed filters do not.** A filter limited to `$script`, `$image` and so on does not match `Other`, and neither do typed **exceptions** (`@@…$script`): mistyping can block things an exception should have allowed.
- **Negated types cause the opposite error.** A filter with a negated type (`$~script`) implicitly enables every network type, `Other` included, so a mistyped script gets blocked by it.
- **`document` only matches `$document` filters.** It matches only filters with an explicit `$document` (or exceptions) (`check_cpt_allowed`). Skipping the main frame, as ABP and Edsuns do, loses little.
- **Unsupported schemes never match.** Requests on schemes other than http, https, ws and wss get `is_supported = false` [3][6]. Prosa should still return `null` early for `data:` and similar URLs (the callback also fires for them [15]), to skip the JNI call.

**Quantified [measured here]:**

- Setup: EasyList + EasyPrivacy, `data/requests.json` from adblock-rust (242,945 requests with their true types; 227,054 subresources), true type against two alternatives.
- **Every request as `"other"`:** 2,604 verdicts differ (**1.15 %**). 1,025 are blocked that shouldn't be, and 1,579 are missed.
- **Extension, then `"other"`:** 1,015 differ (**0.45 %**). 230 are blocked that shouldn't be, and 785 are missed.
- `requests.json` has the same count (242,945) as the crawl in Brave's 2019 post [11], so it is probably that older crawl, matched here against Nov 2026 lists. Treat the percentages as indicative.
- The dataset has no headers, so the `Accept` step could not be simulated. It should reduce the image, CSS and frame errors further, but that is **[unverified]**.

## 4. Returning a blocked request

### Constructing the response [source]

- **ABP** uses `WebResourceResponse("text/plain", "UTF-8", null)` [27]. **DuckDuckGo and Edsuns** use `WebResourceResponse(null, null, null)` [29][28].
- **What Chromium does with a null stream** (current `main`): the intercepted response reaches `AndroidStreamReaderURLLoader::OnInputStreamOpened`. With `!input_stream`, the `InterceptResponseDelegate` returns "not restarted", and the loader sends **`HeadersComplete(net::HTTP_NOT_FOUND, "Not Found")`** [20][19].
- **The 6-argument constructor.** `ResponseDelegateImpl::AppendResponseHeaders` runs after that and replaces the status line with the response's own status, when it has one [20b]. So with null data and an explicit status, the page may see that status instead of 404; this is read in the source, not tested.
- **What the page sees.** The page gets a 404 for that resource. WebView adds `Client-Via: shouldInterceptRequest` to the response [19].
  - **[inferred]** `<script>`/`<img>` then fire `onerror`. A same-origin `fetch` resolves with `status 404`, while a cross-origin CORS `fetch` probably rejects, because the response has no `Access-Control-Allow-Origin`.
  - **[source]** `InterceptedRequest::OnReceiveResponse` posts `OnReceivedHttpError` for any status ≥ 400 [19], and intercepted responses pass through it. `onReceivedError` is not called, since this is not a network error.
  - Prosa's `SiteClient` overrides only `onReceivedError`, and ignores sub-resources there.
- **The alternative: a 200 with an empty body.** Use the 6-argument constructor with `ByteArrayInputStream(ByteArray(0))`; the page then sees success. That suits `$redirect`-style neutral replacements, which adblock-rust can supply through `BlockerResult.redirect` once `use_resources` has been called [6].
- **Constructor rules.** The status code must be in [100, 299] or [400, 599], 3xx is "not supported", and `reasonPhrase` "must be non-empty" [16]. ABP reuses one static null-data response for every block [27]. With a real body stream, create a new response each time, because `InputStream.close()` is called after use [16].

### Pitfalls

- **Never block the main frame.** An empty 404 for the page itself would replace the whole page. Return `null` when `isForMainFrame`, as ABP and Edsuns do.
- **It blocks a pool thread.** The callback is synchronous on a `ThreadPool` thread marked "may block". A slow check delays that resource, and Chromium expands the pool if many block [21]. Keep the check to the ~µs JNI call: no UI-thread hop, no I/O.
- **Coverage gaps [source].**
  - **Redirects:** "this is only called for the initial resource URL, not any subsequent redirect URLs" [15]; `ShouldNotInterceptRequest` returns true when `request_was_redirected_` [19].
  - **Schemes:** not called for `javascript:`, `blob:`, `file:///android_asset/` or `file:///android_res/` [15].
  - **Service workers:** requests made by service workers go to `ServiceWorkerClient.shouldInterceptRequest`, registered through `ServiceWorkerController`, not to `WebViewClient` [18].
  - **WebSockets:** **[unverified]** whether they reach `shouldInterceptRequest` at all. A Chromium WebView-list thread is cited for "shouldInterceptRequest never supported observing all traffic", but I could not read that statement itself.
- **CORS.** Blocking is meant to fail the request, so a missing `Access-Control-Allow-Origin` on the empty response does not matter. It would matter only for replacement bodies on cross-origin `fetch`/XHR, which need that header.
- **Status codes.** See the rules above. A 3xx redirect cannot be returned; use `BlockerResult.rewritten_url` / `redirect` only as a body, or ignore them.

### Kotlin sketch (not compiled or run here)

```kotlin
// in SiteClient
override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
    if (request.isForMainFrame) return null
    val url = request.url
    if (url.scheme != "https" && url.scheme != "http") return null
    val source = request.requestHeaders["Referer"] ?: pageUrl   // @Volatile, set on the UI thread
    if (!Adblock.shouldBlock(url.toString(), source, typeOf(request), request.method)) return null
    return WebResourceResponse("text/plain", "utf-8", null)     // WebView turns this into a 404
}
```

## 5. Cargo features and licence

### Features of adblock 0.13.6 (crates.io; same list on master c4fb340) [2][10]

| Feature | Default | For Prosa |
|---|---|---|
| `single-thread` | yes | **turn off**: makes `Engine` `Send + Sync`, required for WebView's parallel callbacks |
| `embedded-domain-resolver` | yes | **keep**: built-in PSL via `addr`; without it you must supply a resolver. The README says disabling it reduces "binary bloat" when the host already has one [1]; Android has no public PSL API to plug in **[unverified that none exists]** |
| `full-regex-handling` | yes | keep: without it, `/regex/` filters fail to parse (`FullRegexUnsupported`) [4]. Only 9 such lines are in EasyList, 0 in EasyPrivacy (measured here), so dropping it is possible but not measured for size |
| `css-validation` | no | leave off (pulls `cssparser`, `selectors`) |
| `content-blocking` | no | leave off (Apple content-blocker conversion) |
| `resource-assembler` | no | leave off (only for parsing uBO resource files) |
| `debug-info` | no | leave off |

- **Toolchain.** adblock-rust pins `channel = "1.100"` and uses edition 2024, with no `rust-version` in the manifest [2]. Prosa's Rust 1.100.1 built it.
- **Cosmetic filtering** (element hiding, scriptlets) is out of scope here. It would need JS injection in addition to network blocking.

### Licence [source]

- **The crate is MPL-2.0** [2][10]. Its `LICENSE` file is the Mozilla Public License 2.0 [13].
- **§1.7 "Larger Work"** is "a work that combines Covered Software with other material, in a separate file or files, that is not Covered Software". **§3.3** says "You may create and distribute a Larger Work under terms of Your choice, provided that You also comply with the requirements of this License for the Covered Software." So Prosa stays MIT.
- **§3.2 (Executable Form):** the covered software "must also be made available in Source Code Form … and You must inform recipients of the Executable Form how they can obtain a copy of such Source Code Form". In practice, name adblock-rust, its licence and its source URL in Prosa's licences or About screen and the README.
- **Changes stay MPL.** Modifications to adblock-rust's own files would have to stay MPL and be published. §1.10 defines "Modifications" as a file that changes Covered Software, or "any new file in Source Code Form that contains any Covered Software" [13]. New Prosa files that only call the crate contain none, so they are not Modifications; the MPL FAQ says the same [14].
- **Filter lists are a separate question, not researched.** EasyList and EasyPrivacy carry `! Licence: https://easylist.to/pages/licence.html`. Shipping a serialized engine built from them is redistributing the lists, and their licence terms decide whether that is allowed.

# Open points (not verified)

1. Speed and memory on a real arm64 phone. No published numbers exist; it needs a device run.
2. Whether `Sec-Fetch-Dest` or any type hint reaches `getRequestHeaders()`. Source reading says no; it needs a device check.
3. Whether WebSocket connections pass through `shouldInterceptRequest`.
4. Whether a serialized engine built on the x86_64 build host loads and matches identically on an aarch64 device. It was not tested.
5. Whether the serialized engine is byte-identical across machines (Windows against F-Droid's Debian buildserver). It was only tested twice on one machine.
6. The exact APK delta inside Prosa's own library: the figure here is a standalone upper bound, built with NDK 29. Whether the release APK stores native libraries uncompressed, as the debug APK does.
7. The licence terms of the filter lists.

# Citations

1. adblock-rust README, commit c4fb340 — https://github.com/brave/adblock-rust/blob/c4fb340e097c2e261dd6db61bd0b646ad8076b66/README.md
2. adblock-rust Cargo.toml and rust-toolchain.toml — https://github.com/brave/adblock-rust/blob/c4fb340e097c2e261dd6db61bd0b646ad8076b66/Cargo.toml , https://github.com/brave/adblock-rust/blob/c4fb340e097c2e261dd6db61bd0b646ad8076b66/rust-toolchain.toml
3. `src/request.rs` (`cpt_match_type` L73–90, `from_detailed_parameters`, `Request::new` L186–216) — https://github.com/brave/adblock-rust/blob/c4fb340e097c2e261dd6db61bd0b646ad8076b66/src/request.rs
4. `src/filters/network.rs` (masks L104–170, `check_cpt_allowed` L267, `From<&RequestType>` L304, default types L740–760, full regex L784–793) — https://github.com/brave/adblock-rust/blob/c4fb340e097c2e261dd6db61bd0b646ad8076b66/src/filters/network.rs
5. `src/engine.rs` (`serialize`/`deserialize` L435–468, `load_flatbuffer_memory` L469, `Send + Sync` assertions L482–490) — https://github.com/brave/adblock-rust/blob/c4fb340e097c2e261dd6db61bd0b646ad8076b66/src/engine.rs
6. `src/blocker.rs` (`BlockerResult` L20–67, `single-thread` cfgs L76–93) — https://github.com/brave/adblock-rust/blob/c4fb340e097c2e261dd6db61bd0b646ad8076b66/src/blocker.rs ; `src/filters/filter_data_context.rs` (`Rc` vs `Arc`)
7. `src/flatbuffers/unsafe_tools.rs` (`from_raw_unchecked` copies into a `Vec`) — https://github.com/brave/adblock-rust/blob/c4fb340e097c2e261dd6db61bd0b646ad8076b66/src/flatbuffers/unsafe_tools.rs
8. Benchmarks: `benches/bench_matching.rs`, `bench_rules.rs`, `bench_memory.rs`, `.github/workflows/perf-ci.yml`, `.github/scripts/run-benchmarks.sh` — https://github.com/brave/adblock-rust/tree/c4fb340e097c2e261dd6db61bd0b646ad8076b66/benches
9. Brave CI benchmark results (latest entry = commit c4fb340) — https://github.com/brave/adblock-rust/blob/gh-pages/dev/bench/data.js (rendered at https://brave.github.io/adblock-rust/dev/bench/)
10. crates.io API for `adblock` (0.13.6, 17 Nov 2026, MPL-2.0, feature list) — https://crates.io/api/v1/crates/adblock ; docs — https://docs.rs/adblock/0.13.6/adblock/ (not opened: API facts taken from source)
11. Brave, "Brave Improves Its Ad-Blocker Performance by 69x…", 26 Jun 2019 — https://brave.com/blog/improved-ad-blocker-performance/
12. Brave, "Brave overhauls adblock engine, cutting its memory consumption by 75%", Jan 2026 — https://brave.com/privacy-updates/36-adblock-memory-reduction/
13. adblock-rust LICENSE (MPL-2.0 text, §1.7, §3.2, §3.3) — https://github.com/brave/adblock-rust/blob/c4fb340e097c2e261dd6db61bd0b646ad8076b66/LICENSE
14. MPL 2.0 FAQ — https://www.mozilla.org/en-US/MPL/2.0/FAQ/
15. Android `WebViewClient` (`shouldInterceptRequest`, `onReceivedHttpError`) — https://developer.android.com/reference/android/webkit/WebViewClient
16. Android `WebResourceResponse` — https://developer.android.com/reference/android/webkit/WebResourceResponse
17. Android `WebResourceRequest` — https://developer.android.com/reference/android/webkit/WebResourceRequest
18. Android `ServiceWorkerClient` — https://developer.android.com/reference/android/webkit/ServiceWorkerClient
19. Chromium `android_webview/browser/network_service/aw_proxying_url_loader_factory.cc` (Referer, `InterceptResponseReceived`, `ShouldNotInterceptRequest`, `InputStreamFailed`, `SetRequestedWithHeader`, `Client-Via`) — https://chromium.googlesource.com/chromium/src/+/refs/heads/main/android_webview/browser/network_service/aw_proxying_url_loader_factory.cc ; 19b: `aw_web_resource_request.cc` in the same folder
20. Chromium `components/embedder_support/android/util/android_stream_reader_url_loader.cc` (null stream → 404) — https://chromium.googlesource.com/chromium/src/+/refs/heads/main/components/embedder_support/android/util/android_stream_reader_url_loader.cc ; 20b: `response_delegate_impl.cc` in the same folder (`OpenInputStream`, `AppendResponseHeaders`)
21. Chromium `android_webview/browser/aw_contents_io_thread_client.cc` (`ThreadPool::PostTask` with `MayBlock`, `ScopedBlockingCall`) — https://chromium.googlesource.com/chromium/src/+/refs/heads/main/android_webview/browser/aw_contents_io_thread_client.cc
22. Chromium `services/network/sec_header_helpers.cc` and `services/network/url_loader.cc` (`SetFetchMetadataHeaders`) — https://chromium.googlesource.com/chromium/src/+/refs/heads/main/services/network/sec_header_helpers.cc
23. Chromium commit "Mark shouldInterceptRequest as possibly blocking", 24 Mar 2025 — https://chromium.googlesource.com/chromium/src/+/f3e8125e4e0d65deeaffd908ee74bd3324bfbd2c
24. MDN, List of default Accept values — https://developer.mozilla.org/en-US/docs/Web/HTTP/Guides/Content_negotiation/List_of_default_Accept_values
25. `jni` crate 0.21.1 docs — https://docs.rs/jni/0.21.1/jni/
26. UniFFI Kotlin/Gradle (JNA requirement) — https://mozilla.github.io/uniffi-rs/latest/kotlin/gradle.html
27. adblockplus/libadblockplus-android, commit 9038f35 (`AdblockWebView.java`, `content_type/*Detector.java`) — https://github.com/adblockplus/libadblockplus-android/tree/9038f35795b16ac6da348729e57ecbd1746e63b3/adblock-android-webview/src/main/java/org/adblockplus/libadblockplus/android/webview
28. Edsuns/AdblockAndroid, commit a585487 (`ResourceType.kt`, `AdFilterImpl.kt`) — https://github.com/Edsuns/AdblockAndroid/blob/a585487eb19328f635a5b7b983fa38d4c97f2bc8/adblock-client/src/main/java/io/github/edsuns/adblockclient/ResourceType.kt
29. duckduckgo/Android, commit 12f0ce0 (`BrowserWebViewClient.kt` `shouldInterceptRequest`, `WebViewRequestInterceptor.kt`) — https://github.com/duckduckgo/Android/blob/12f0ce00dbaec81a47cc5672f1b54daa118c9a01/app/src/main/java/com/duckduckgo/app/browser/BrowserWebViewClient.kt
30. mlm-games/adblock-rs-kt-wrapper, commit f1d317d (Maven `io.github.mlm-games:adblock` 0.1.3) — https://github.com/mlm-games/adblock-rs-kt-wrapper/tree/f1d317da32c280bcd401e0f86fb606aedfd4c8dc
31. Prosa files read (not modified): `src-tauri/Cargo.toml`, `src-tauri/Cargo.lock` (jni 0.21.1, wry 0.58.2, tauri 2.13.0), `src-tauri/src/lib.rs`, `rust-toolchain.toml`, `docs/fdroid.md`, `src-tauri/gen/android/app/build.gradle.kts`, `…/MainActivity.kt` (`SiteClient`), generated `Rust.kt`, `RustWebViewClient.kt`, `proguard-wry.pro`.

The cited `src/` of adblock-rust master c4fb340 is identical to the published 0.13.6 crate (`diff -rq` against the cargo registry copy: no differences). Measurements were run in the session scratchpad (`measure/host`, `measure/host-mt`, `measure/jni-*`) with adblock 0.13.6, against the data files in adblock-rust commit c4fb340.
