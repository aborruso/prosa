---
type: Research
title: What F-Droid's inclusion policy asks of Prosa
description: Checks Prosa's licences, dependencies, committed binaries, network use and anti-features against F-Droid's inclusion policy.
tags: [f-droid, licensing, dependencies, anti-features, android]
timestamp: 2026-12-05
---

# Verdict

Nothing in Prosa's code or dependencies breaks F-Droid's rules on licences, repositories or proprietary libraries. One rule does not depend on the code: how long the project has been developed in public. And it is still unverified whether F-Droid's build server can build the app.

- **Likely blocker, for now: project age.** The policy says an app "should have been actively developed for at least 3 months in public", unless it has proven users, its author already maintains apps on F-Droid, or it is made for an event [1]. The GitHub repository was created on 2026-12-04, and its first commit is dated 2026-12-04 15:00 +0100 (`gh repo view`, `git log --reverse`). Whether one of the exceptions applies is for the owner to say. If none does, the earliest date is early March 2027.
- **Needs declaring: `NonFreeNet`, very likely.** Searches typed in the address bar always go to DuckDuckGo, and no setting changes that (`MainActivity.kt`, `searchUrl`). F-Droid labels the DuckDuckGo browser `NonFreeNet` because it "Uses DuckDuckGo as the exclusive search engine, which is not libre" [5]. An anti-feature that is not disclosed leads to rejection [1]. Making the search engine configurable would probably remove the label; that is a reviewer's judgement, not a written rule.
- **Not a blocker: `gradle-wrapper.jar`.** fdroidserver's scanner deletes it, along with `gradlew` and `gradlew.bat`, without counting an error [4].
- **Not a blocker: fonts.** They are under OFL-1.1, a free licence [1][7], and the scanner does not flag `.ttf` or `.woff2` files that are not executable [4].
- **Open: buildability.** No F-Droid build has been tried. The build needs Node, npm packages that ship prebuilt native tools (the Tauri CLI and Vite's rolldown), Rust with the Android target, Gradle 9.9.2, AGP 9.5.2 and SDK 37. The policy says prebuilt FLOSS binaries from "Rust/Rustup, Golang and Node.js (current versions) and compilers or build tools which are not included in Debian can be acceptable" [1]. This needs a test build to settle.

# Licences

The policy requires FLOSS as defined by DFSG, FSF, GNU or OSI [1]. Every licence below is OSI-approved or FSF-libre in the SPDX licence list [7].

## The app

MIT (`LICENSE`, `package.json`, `src-tauri/Cargo.toml`).

## npm packages in the bundle

What `src/` imports, read from the code (`src/reader.ts`, `src/extract.ts`, `src/markdown.ts`), with the licence each package declares in `node_modules/*/package.json`:

| Package | Version | Licence |
|---|---|---|
| @mozilla/readability | 0.6.0 | Apache-2.0 |
| dompurify | 3.5.0 | MPL-2.0 OR Apache-2.0 |
| tldts / tldts-core | 7.6.4 | MIT |
| turndown | 7.2.5 | MIT |

- `@mixmark-io/domino` (BSD-2-Clause) is a turndown dependency, but turndown's `browser` field maps it to `false`, and no built bundle contains it (checked in `dist/assets` and `extract.js` in the main checkout).
- `@tauri-apps/api` is in `dependencies` but nothing in `src/` imports it.
- **tldts carries the Public Suffix List** as a generated trie (`tldts/src/data/trie.ts`, "Auto-generated flat public-suffix trie"). The list itself is under MPL-2.0 [6], a free licence. tldts's LICENSE file is MIT only. The "Open source licences" screen (`scripts/licenses.mjs`) shows tldts as MIT, so it does not give the MPL-2.0 notice for the list. That does not block inclusion, but the notice is missing.
- npm packages come from the npm registry, which is not one of the Maven repositories the policy names [1]. The policy covers JAR and binary dependencies, and these packages are JavaScript, so the rule probably does not apply. Unverified: no F-Droid text covers npm-bundled JavaScript.

## Rust crates

`src-tauri/Cargo.toml` names `tauri` and `tauri-build`. `Cargo.lock` is committed. `cargo metadata --filter-platform aarch64-linux-android --offline` resolves 258 packages:

- 257 come from crates.io and 1 is the app itself. The policy does not name crates.io, but Cargo compiles crates from source. That meets "Library dependencies must be built from source or provided in a trusted Maven repo" [1].
- 212 crates are compiled into the Android library, by the same walk `scripts/licenses.mjs` makes (normal dependencies, not build scripts or proc macros).
- Licences found, alone or in combination: MIT, Apache-2.0, BSD-3-Clause, MPL-2.0 (4 crates), Unicode-3.0 (18 crates), Unlicense, Zlib, CC0-1.0, MIT-0 and 0BSD. All are OSI-approved or FSF-libre [7]. Every crate declares a licence.

## Gradle and Maven artifacts

- **Repositories:** `google()` and `mavenCentral()` only, in `src-tauri/gen/android/build.gradle.kts` and `buildSrc/build.gradle.kts`. The policy accepts both "Maven Central, Google Maven" [1], and both are in the scanner's list of allowed repositories (`repo1.maven.org/maven2`, `maven.google.com`) [4].
- **Direct dependencies** (`app/build.gradle.kts`): androidx.webkit, appcompat, activity-ktx, lifecycle-process, and `com.google.android.material:material` 1.12.0. The Tauri Android library (`:tauri-android`) is built from source out of the `tauri` crate, through the generated `tauri.settings.gradle`.
- **Resolved runtime set:** 80 artifacts (androidx, Material Components, Jackson 2.15.3, Kotlin stdlib and coroutines, kotlinx-serialization, errorprone annotations, listenablefuture, JetBrains annotations, jspecify). Each POM declares Apache 2.0, and `scripts/licenses.mjs` aborts the build otherwise. *This list comes from `assets/licenses/index.json`, a gitignored build output in the main checkout, not from this worktree.*
- **No proprietary libraries.** The policy forbids Google Play Services, Firebase, Crashlytics and ad or tracking SDKs [1]. None is a dependency. Material Components (`com.google.android.material`) is Apache-2.0, and the scanner's Play Services pattern covers `com.google.android.gms` and `play-services`, not Material [4].

# Binaries and data committed to the repo

The policy wants binary dependencies built from source or taken from trusted sources [1]. The scanner sorts committed files by name and extension [4].

| File(s) | What the scanner does | Status |
|---|---|---|
| `src-tauri/gen/android/gradle/wrapper/gradle-wrapper.jar`, `gradlew`, `gradlew.bat` | Deleted automatically, not counted as an error [4] | Fine |
| `src/assets/fonts/*.ttf`, `*.woff2` (Literata, Atkinson Hyperlegible Next and Mono) | No rule matches them, and they are not executable (mode 100644), so they are not flagged [4] | Fine. OFL-1.1, with licence files alongside |
| PNG icons in `res/mipmap-*`, `src-tauri/icons/`, `design/` | `drawable`/`mipmap` PNGs are on the scanner's safe list. All are mode 100644 (`git ls-files -s`), so they are not flagged [4] | The scanner lets them through. The repo does not say where the artwork comes from or under which licence: the owner should confirm |
| `src-tauri/icons/icon.icns`, `icon.ico` | Not matched, not executable | Fine |
| Vector drawables `res/drawable/ic_*.xml` | Text, not scanned as binaries | Only `ic_more_vert.xml` says where it comes from ("Material icon … (Apache 2.0)"). The others say nothing |
| `package.json` and `Cargo.toml` | The scanner wants a lock file next to each one [4] | `package-lock.json` and `Cargo.lock` are committed |

No `.jar`, `.aar`, `.so`, `.dex`, `.zip` or `.wasm` file is committed apart from the Gradle wrapper (`git ls-files`).

# Network use and anti-features

From `PRIVACY.md` and the code:

- **Pages the user opens:** a browser's normal job. No precedent found that labels this.
- **Address-bar search → DuckDuckGo, hard-coded:** **`NonFreeNet`**, following the precedent of the DuckDuckGo browser [5]. The anti-feature applies to apps that "promote or depend entirely on a proprietary network service" [2]. Prosa does not depend entirely on DuckDuckGo, since typed addresses and shared links work without it. The precedent applies the label to an exclusive search engine anyway. Declare it, or make the engine configurable.
- **Google Safe Browsing, left on in Android's WebView:** *Unverified.* `PRIVACY.md` discloses it. `Tracking` covers data that "is tracked or leaks, by default", including requests to a data-collecting service [3]. I found no F-Droid text or metadata about WebView Safe Browsing, so I do not assign the label. The FOSS Browser (WebView-based) has no anti-features in fdroiddata [5], but I did not check how it handles Safe Browsing. A reviewer may ask.
- **Android backup:** handled by the operating system, not by the app. Not an anti-feature of Prosa.
- **No analytics, crash reporting, update checks, ads, API keys, or downloads of executable code.** The only Cargo dependency is `tauri`, with no updater plugin. So `Tracking` (as the docs give examples [2]), `Ads`, and rule 5 on downloading executables [1] do not apply.
- **Other anti-features:** `NonFreeAssets` does not apply to the fonts (OFL-1.1). For the icons it depends on where they come from, which the repo states only for `ic_more_vert.xml` (Apache-2.0): the owner should confirm. `NonFreeDep` and `NonFreeAdd` do not apply. `KnownVuln` and `DisabledAlgorithm` are set by F-Droid's tools, not declared by the developer [2].

# Other policy points

- **Application ID** `it.letturabrowser.app`: the policy only *advises* "an Application ID that stems from a domain name owned by the developer" and rejects IDs that duplicate "another domain name" [1]. `letturabrowser.it` returned NXDOMAIN from this machine's resolver on 2026-12-05. That is an observation, not proof of who owns it. Keeping the ID or moving to one such as `io.github.aborruso.prosa` is the owner's decision. Changing it means existing installs cannot upgrade in place.
- **Wraps a website?** No: Prosa is a general browser with its own reading view.
- **Signing:** F-Droid builds and signs with its own key unless a reproducible build matches the upstream APK given in `Binaries:` [3]. Optional.
- **Metadata:** when submitting, anti-features go in the `AntiFeatures` field, preferably with a reason [3]. `scanignore` and `scandelete` exist, to be used "only … where there is a very good reason" [3]. Prosa does not seem to need either.

# Summary

| Item | Status |
|---|---|
| Licences: app, npm, crates, Maven, fonts | Fine |
| Repositories: Google Maven, Maven Central; crates built from source | Fine (npm registry: not covered by the policy text) |
| Icon artwork (apart from `ic_more_vert`) | Origin and licence not stated in the repo |
| Proprietary SDKs (GMS, Firebase, ads, analytics) | None |
| gradle-wrapper.jar | Deleted by the scanner, fine |
| Fonts and PSL data | Fine. MPL-2.0 notice for the PSL missing from the licences screen |
| DuckDuckGo search | Declare `NonFreeNet` (or make the engine configurable) |
| Safe Browsing | Unverified, a reviewer may raise it |
| 3 months in public | Not met (first commit 2026-12-04), unless an exception applies |
| Builds on F-Droid's server | Untested |

# Citations

1. F-Droid, Inclusion Policy — https://f-droid.org/docs/Inclusion_Policy/ (source: https://gitlab.com/fdroid/fdroid-website/-/blob/master/_docs/Inclusion_Policy.md)
2. F-Droid, Anti-Features — https://f-droid.org/docs/Anti-Features/ (source: https://gitlab.com/fdroid/fdroid-website/-/blob/master/_docs/Anti-Features.md)
3. F-Droid, Build Metadata Reference (`AntiFeatures`, `Binaries`, `scanignore`, `scandelete`) — https://f-droid.org/docs/Build_Metadata_Reference/ (source: https://gitlab.com/fdroid/fdroid-website/-/blob/master/_docs/Build_Metadata_Reference.md)
4. fdroidserver, `scanner.py` (`scan_source`: allowed repos, gradle-wrapper removal, extension rules, `DEPFILE`, `safe_paths`; SUSS signatures) — https://gitlab.com/fdroid/fdroidserver/-/blob/master/fdroidserver/scanner.py
5. fdroiddata metadata: DuckDuckGo browser (`NonFreeNet`) https://gitlab.com/fdroid/fdroiddata/-/blob/master/metadata/com.duckduckgo.mobile.android.yml ; Fennec F-Droid (`Tracking`) https://gitlab.com/fdroid/fdroiddata/-/blob/master/metadata/org.mozilla.fennec_fdroid.yml ; FOSS Browser (none) https://gitlab.com/fdroid/fdroiddata/-/blob/master/metadata/de.baumann.browser.yml
6. Public Suffix List, licence header — https://publicsuffix.org/list/public_suffix_list.dat
7. SPDX License List (OSI and FSF status) — https://spdx.org/licenses/ (data: https://spdx.org/licenses/licenses.json)
