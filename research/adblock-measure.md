# Measure blocking on the Pixel with a rough build (issue #183)

Measured on 2026-12-06 on the maintainer's Pixel, with a signed release build of this branch (`research/adblock-measure`, never merged), compared with the published Prosa 0.7.0.

## The build

- `adblock` 0.13.6 with `default-features = false`, features `embedded-domain-resolver` and `full-regex-handling`, plus `jni` 0.21, in Prosa's own Rust library (`src-tauri/src/lib.rs`). Two JNI functions: `build` and `check`.
- Two engines, built on the phone at start from text lists in `assets/adblock/`, network rules only:
  - **trackers:** EasyPrivacy, uBlock filters – Privacy, and the `@@` / `badfilter` lines of uBlock filters – Unbreak;
  - **ads:** EasyList, uBlock filters (Ads), EasyList Italy, and the whole of uBlock filters – Unbreak.

  The lists were the files downloaded by the research of #182 on 2026-12-06. They are not committed here, because they are 6 MB of text.
- `SiteClient.shouldInterceptRequest`: the main frame is never checked. The request type is inferred from the `Accept` header, then from the extension. The page comes from `Referer`, else the page on screen. A blocked request returns `WebResourceResponse("text/plain", "utf-8", null)`.
- The mode is set with `am start … --es adblock on|trackers|off`. Logs use the tag `ProsaBlock`.

## Results

### Building the engines on the phone

| Engine | Build time (3 starts) | Serialized size |
|---|---|---|
| trackers | 188, 217 ms (and 80 ms on a warm restart) | 2.78 MB |
| ads | 255, 146 ms (119 ms warm) | 3.05 MB |

Built on a background thread at start, so it costs no visible time. Decision #188 (build on the phone) holds: no need for a build-time engine.

### APK size

| | 0.7.0 | research build | Difference |
|---|---|---|---|
| APK | 8.98 MB | 13.17 MB | +4.19 MB |
| `liblettura_browser_lib.so` (stored) | 4.81 MB | 7.06 MB | +2.26 MB |
| the six lists (deflated) | – | 1.91 MB (6.1 MB of text) | +1.91 MB |

### Pages

Each page was opened from an intent four times, in the order off, on, off, on, 16 s apart. "Finished" is the time from `onPageStarted` to `onPageFinished`. "Requests" are the subresources seen before `onPageFinished`, so later requests are not counted. With blocking off, the build does not count requests (0).

| Page | Off: finished (ms) | On: finished (ms) | On: requests seen | Trackers blocked | Ads blocked | Reading view |
|---|---|---|---|---|---|---|
| corriere.it article | 1421, 563 | 559, 381 | 34, 29 | 12, 11 | 3, 3 | same in both modes |
| ilfattoquotidiano.it article | 3682, 2114 | 157, 156 | 24, 18 | 5, 4 | 5, 0 | same in both modes |
| repubblica.it home | 5014, 1424 | 346, 311 | 32, 31 | 5, 5 | 1, 1 | same in both modes |
| ilsole24ore.com home | 2698, 2211 | 703, 656 | 75, 88 | 15, 15 | 2, 2 | "not available" in both (a home page) |
| ansa.it home | 9494, 7736 | 1321, 1181 | 67, 66 | 7, 7 | 6, 6 | same in both modes |

- **Nothing broke in the Reading view.** The reading state was the same with blocking on and off on all five pages.
- **On the Original page**, corriere.it with blocking on still shows its consent wall, with "Accetta e continua", "Preferenze" and "Rifiuta e abbonati". Its consent manager is not blocked. Nothing was accepted.
- **Load time** fell a lot with blocking on, from 3 to 20 times faster to `onPageFinished`. But the order off, on, off, on and the WebView cache favour later loads, and `onPageFinished` is not the moment the article is readable. Take it as an indication, not a benchmark.

### Check time

- On Wikipedia, which has no trackers, and on the first pages after start, some checks took **4–12 ms** each, logged when over 2 ms, instead of the about 5 µs measured on a laptop.
- The likely cause is that adblock-rust takes the regex manager lock for the whole check, so parallel WebView threads wait for each other. Regex compilation on the first matches may add to it. Not investigated further.
- To look at in the implementation: one engine lock per check, and regex compilation at start.

### Memory

- Same corriere.it article, Original page, a few seconds after loading. One reading each, so it is noisy:

  | Build | Total PSS |
  |---|---|
  | research build, blocking on | 381.5 MB |
  | 0.7.0 | 296.8 MB |

- The difference, +85 MB, is far more than the 6 MB of serialized engines. Probable reasons:
  - the lists are read as Kotlin strings, UTF-16, about 12 MB, before garbage collection;
  - the full list text is copied into Rust;
  - the parsed `FilterSet` lives until the engine is built.
- This needs repeated readings and a look at what stays after GC before deciding anything.

## Not checked

- Whether `Sec-Fetch-Dest` or another type hint reaches `getRequestHeaders()`; only `Accept` and the extension were used.
- WebSockets.
- Pages with video or a payment.
- Mode `trackers` (ads allowed), which was built but not measured.

## Found along the way

- The crate `seahash`, which comes with adblock, ships no licence file. `scripts/licenses.mjs` stops the build. This branch adds a standard MIT text taken from `jni`. The real implementation needs a proper solution: seahash's own copyright line.
