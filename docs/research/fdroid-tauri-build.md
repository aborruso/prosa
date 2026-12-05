---
type: Research
title: Building a Tauri Android app on F-Droid
description: Whether F-Droid's build server can build Prosa (Tauri 2), with published examples and the recipe pattern they share.
tags: [android, f-droid, tauri, build, research]
timestamp: 2026-12-05
---

# Verdict

**Yes, it is feasible.** F-Droid already publishes several Tauri 2 Android apps built on its own servers. Their recipes (`metadata/*.yml` in fdroiddata) share one pattern: install Debian's `rustup`, `nodejs` and `npm` in `sudo`, pin a Rust toolchain with `rustup`, add the Android target, run `npm ci` and then `tauri android build`. Two of these apps are close to Prosa: Word Hunter Pocket (signed by F-Droid) and Nooto (developer-signed, reproducible) [1][2][9][10].

Prosa needs two changes that the examples do not cover:

- **Recreate `gradlew`.** fdroidserver deletes `gradlew` before the build, and `scripts/licenses.mjs` calls `src-tauri/gen/android/gradlew` directly.
- **Keep the two passes of `apk.yml`.**

Neither is a blocker. One open choice belongs to the maintainer: F-Droid signs the APK, or F-Droid verifies and ships the APK signed with the Prosa key (see [Signing](#signing-an-open-choice)).

# Examples in fdroiddata

A search of fdroiddata `metadata/` on 2026-12-05 found **16 recipes** that mention Tauri. It counted every file that matches `tauri`, minus `mobi.omegacentauri.SendReduced`, which matched only as a substring. None of the 16 has a `disable:` line. The table lists the ones I read. I checked publication on f-droid.org for the apps marked as checked.

| App | Build command | Rust | Signing | Published (checked) |
|---|---|---|---|---|
| Word Hunter Pocket `com.wordhunter.pocket` [1] | `cargo tauri android build --apk --target aarch64 --ci -- --locked` | apt `rustup`, `rustup default 1.97.1`, `cargo install tauri-cli --version 2.11.4 --locked` | F-Droid | yes, 1.1.5 and 1.1.6, Nov 2026 [11] |
| Nooto `com.nooto.app` [2] | `npm run tauri android build -- --apk --split-per-abi --target aarch64` | apt `rustup`, `rustup default 1.98.0` | developer (`Binaries`) | yes, 0.2.5 [10] |
| Tine `page.tine.app` [3] | `./node_modules/.bin/tauri android build --target aarch64 --apk` | apt `rustup`, `rustup default 1.96.0` | F-Droid | yes, 0.8.4 to 0.9.3 [9] |
| Karasu `dev.kyu.karasu` [4] | `npx tauri android build --apk --target aarch64 --split-per-abi` | apt `rustup`, toolchain 1.97.1 | F-Droid | yes, 1.68.0.926 [12] |
| Read Later `io.github.sak.read.it.later` [5] | `cargo tauri android build --split-per-abi --target aarch64` | apt `rustup`, version read from `.build-tool-versions` | developer (`Binaries`) | yes, 0.1.102 to 0.1.104 [13] |
| Bosun `com.bosun.app` [6] | `npx tauri android build --apk --ci -- --locked` | apt `rustup`, `rustup default 1.97.1`, four Android targets | developer (`Binaries`) | yes, 0.8.4 to 0.8.7 [14] |
| SnowRaven `com.dtgibson.snowraven` [7] | `sh scripts/android/build-apk.sh` (one ABI per build) | apt `rustup`, 1.96.1, `cargo install tauri-cli` | F-Droid | not checked |
| The One App `io.theoneapp` [8] | `cargo tauri android build --features tauri --apk --split-per-abi --target …` | older pattern: `srclibs: rustup@1.27.0` and `$$rustup$$/rustup-init.sh` | F-Droid | not checked |

These recipes are also present, but I did not read them in detail or check their publication: `net.curiana.recipes` (older pattern, `srclibs: rustup@1.27.1`), `io.menu_generator`, `io.open_biking`, `com.thomas.pedot.gitlalchemy`, `com.safrone.trackexploder`, `com.leenhawk.gproxy.desktop`, `org.opengrind` and `com.noorconnect.app`. The last one only names `src-tauri/Cargo.toml` in a scan list, and its recipe is built around Capacitor.

The fdroiddata merge request list shows more Tauri submissions that were merged in October and November 2026: Karasu, SnowRaven and Word Hunter Pocket. It also shows Tauri submissions that were closed without merging, such as Otium Reader, Alloy, Vector and justrain [15]. I could not read why those were closed: the API returns the merge request discussions only to signed-in users.

# How the recipes provide each piece

- **Rust.** Current recipes install Debian's `rustup` package through `sudo: apt-get install -y … rustup`. Then they pin a toolchain (`rustup default 1.97.1`) and add `aarch64-linux-android` [1][2][3][4]. Older recipes run `rustup-init.sh` from the `rustup` srclib instead [8]. The buildserver image is `debian:trixie` [17].
- **NDK.** The `ndk:` field selects the version [16]. Recipes pass it to Tauri with `export NDK_HOME=$$NDK$$`, where `$$NDK$$` is replaced by the NDK path [16][1][6]. The versions used range from r25b to 29.0.14206865.
- **Node and npm.** Every recipe I read takes Debian's `nodejs npm`. On trixie that is Node 20.19.2 [18]. No recipe I read installs a newer Node.
- **The build.** All of them call the Tauri CLI, never plain Gradle. Some use the npm package (`npx tauri`, `npm run tauri`), others build the CLI from crates.io (`cargo install tauri-cli --locked`). With `output:` set and no `gradle:` key, fdroidserver runs the `raw` method: it runs the `build:` commands and takes the APK from `output:` [21].
- **Gradle.** Before the scan, fdroidserver deletes `gradlew` and `gradlew.bat` in every directory that holds a `build.gradle(.kts)` or `settings.gradle(.kts)` [19]. The buildserver links both `gradle` and `gradlew-fdroid` in `/usr/local/bin` to F-Droid's `gradlew-fdroid` [20]. Recipes get Gradle back in one of three ways:
  - write a one-line `gradlew` that runs `gradlew-fdroid` (Word Hunter, Bosun) [1][6];
  - symlink `gradle` as `gradlew` (Karasu) [4];
  - do nothing and rely on the Tauri CLI's fallback (Nooto, Tine). The Tauri CLI, via cargo-mobile2, runs `./gradlew` when it exists, and otherwise `gradlew` or `gradle` on `PATH` [22].

  `gradlew-fdroid` reads the version from `distributionUrl` and checks the download against F-Droid's Gradle transparency log [23]. That log lists `gradle-9.9.2-bin.zip`, the version Prosa uses [24].

# Known problems

- **Network.** The build has network access. The recipes run `npm ci`, `cargo install …` and `rustup toolchain install` inside `build:` or `prebuild:`, and these builds are published [1][3][4]. The Build Metadata Reference does not say this explicitly [16].
- **Scanner and `node_modules`.** fdroidserver runs the scanner and makes the source tarball *after* `prebuild` and *before* `build` [19]. So `node_modules` installed in `build:` is never scanned. It holds native binaries such as the Tauri CLI's and Rolldown's. Tine, Nooto and Word Hunter run `npm ci` in `build:` [1][2][3]. A recipe that installs in `init`/`prebuild` must `scandelete: node_modules` (Karasu) [4]. The One App rebuilds esbuild from source [8]. The scanner explicitly accepts `gradle-wrapper.jar`, `gradlew` and `gradlew.bat` [25], so Prosa's committed `gradle-wrapper.jar` is not a problem.
- **Rust determinism.** This only matters for developer-signed (`Binaries`) builds. Read Later sets `RUSTFLAGS="--remap-path-prefix $PWD=. -C metadata=deadbeef --emit=llvm-bc"`, `SOURCE_DATE_EPOCH` and a fixed `CARGO_HOME` [5]. Nooto and Bosun use `--remap-path-prefix` to map `$PWD` and the cargo home to fixed paths [2][6]. Karasu, which F-Droid signs, sets `--remap-path-prefix` as well [4].
- **Time limit.** The default is 7200 s per build in server mode, and the `timeout:` field changes it [16][26]. SnowRaven sets `timeout: 10800` for builds that compile Rust for several targets [7]. Prosa builds one ABI and its release profile has `lto = true` and `codegen-units = 1`. I have not measured its build time on comparable hardware.
- **srclibs.** These are no longer needed for Rust. The `rustup` srclib appears only in older recipes [8].

# What this means for Prosa

Prosa's build (`.github/workflows/apk.yml`, `docs/build-and-install.md`) checks out as follows:

- Tauri 2. `src-tauri/gen/android` is committed, with Prosa's own Kotlin code.
- One ABI (`--target aarch64`).
- `beforeBuildCommand` is `npm run build`, which ends with `node scripts/licenses.mjs`. That script runs `cargo metadata`, then runs `src-tauri/gen/android/gradlew -q :app:dependencies`, then reads `~/.gradle/caches/modules-2`.
- It needs a first pass because Tauri writes `tauri.settings.gradle` only during the first build.

Against what F-Droid provides:

- **Node.** Debian's Node 20.19.2 satisfies the `engines` of Vite 8.4.0 and Rolldown 1.3.4 (`^20.19.0 || >=22.12.0`), and of jsdom 29.1.1, according to `package-lock.json`. Prosa's CI uses Node 24, but none of its dependencies requires it.
- **Gradle.** Gradle 9.9.2 is in F-Droid's checksum log [24].
- **Gradle dependencies.** The ones in `app/build.gradle.kts` (androidx, material) come from `google()` and `mavenCentral()` only. Tine had to `scanignore` its `build.gradle.kts` because of an extra local Maven repository (rustls-platform-verifier) that Prosa does not have.
- **`gradlew`.** It will be deleted, so `licenses.mjs` would fail. The recipe must recreate it, as Word Hunter does [1].
- **`versionCode`.** `tauri.conf.json` has none, so Tauri derives it as `major*1000000 + minor*1000 + patch` [27]: 0.2.0 becomes 2000. `UpdateCheckData` can read `"version"` from `tauri.conf.json`, and the `versionCode` follows by that formula, or an explicit `bundle.android.versionCode` can be added.

## Recipe sketch

This sketch is untested. It follows Word Hunter [1] and Nooto [2], with Prosa's two passes:

```yaml
Builds:
  - versionName: 0.2.0
    versionCode: 2000
    commit: <tag commit>
    sudo:
      - apt-get update
      - apt-get install -y build-essential nodejs npm rustup
    output: src-tauri/gen/android/app/build/outputs/apk/universal/release/app-universal-release-unsigned.apk
    build:
      - rustup set profile minimal
      - rustup default <pinned stable, e.g. 1.97.1>
      - rustup target add aarch64-linux-android
      - export PATH="$HOME/.cargo/bin:$PATH"
      - export NDK_HOME=$$NDK$$
      - printf '#!/bin/sh\nexec gradlew-fdroid "$@"\n' > src-tauri/gen/android/gradlew
      - chmod +x src-tauri/gen/android/gradlew
      - npm ci --no-audit --no-fund
      - npm run tauri -- android build --apk --target aarch64 --config '{"build":{"beforeBuildCommand":"tsc && vite build && vite build -c vite.extract.config.ts"}}'
      - npm run tauri -- android build --apk --target aarch64
    ndk: <an NDK version F-Droid offers, e.g. 27.0.12077973>
```

## Signing: an open choice

- **F-Droid-signed** (Tine, Word Hunter, Karasu): this recipe as it stands. The F-Droid APK then has a different signature from the GitHub release APK, so users cannot update one from the other.
- **Reproducible, developer-signed** (Read Later, Nooto, Bosun): add `Binaries: https://github.com/aborruso/prosa/releases/download/v%v/Prosa-%v.apk` and `AllowedAPKSigningKeys: <SHA-256 of the Prosa certificate>`. Then make the CI build byte-identical to F-Droid's: same Rust and NDK versions, the `RUSTFLAGS --remap-path-prefix …` and `SOURCE_DATE_EPOCH` lines in *both* builds. F-Droid ships the upstream APK only if verification succeeds [16].

# Not verified

- Whether the buildserver has, or downloads, Android platform 37 and build-tools 36.0.0 (`compileSdk = 37`).
- Whether `licenses.mjs` finds the POMs in `~/.gradle/caches` when Gradle runs through `gradlew-fdroid` (`provision-gradle` creates `/home/vagrant/.gradle` [20]).
- The build time of Prosa's Rust build within 7200 s.
- Why the closed Tauri merge requests were closed.
- Nobody has run `fdroid build` on this recipe.

# Citations

1. Word Hunter Pocket recipe — https://gitlab.com/fdroid/fdroiddata/-/blob/master/metadata/com.wordhunter.pocket.yml
2. Nooto recipe — https://gitlab.com/fdroid/fdroiddata/-/blob/master/metadata/com.nooto.app.yml
3. Tine recipe — https://gitlab.com/fdroid/fdroiddata/-/blob/master/metadata/page.tine.app.yml
4. Karasu recipe — https://gitlab.com/fdroid/fdroiddata/-/blob/master/metadata/dev.kyu.karasu.yml
5. Read Later recipe — https://gitlab.com/fdroid/fdroiddata/-/blob/master/metadata/io.github.sak.read.it.later.yml
6. Bosun recipe — https://gitlab.com/fdroid/fdroiddata/-/blob/master/metadata/com.bosun.app.yml
7. SnowRaven recipe — https://gitlab.com/fdroid/fdroiddata/-/blob/master/metadata/com.dtgibson.snowraven.yml
8. The One App recipe — https://gitlab.com/fdroid/fdroiddata/-/blob/master/metadata/io.theoneapp.yml
9. Tine on F-Droid — https://f-droid.org/en/packages/page.tine.app/
10. Nooto on F-Droid — https://f-droid.org/en/packages/com.nooto.app/
11. Word Hunter Pocket on F-Droid — https://f-droid.org/en/packages/com.wordhunter.pocket/
12. Karasu on F-Droid — https://f-droid.org/en/packages/dev.kyu.karasu/
13. Read Later on F-Droid — https://f-droid.org/en/packages/io.github.sak.read.it.later/
14. Bosun on F-Droid — https://f-droid.org/en/packages/com.bosun.app/
15. fdroiddata merge requests matching "tauri" — https://gitlab.com/api/v4/projects/fdroid%2Ffdroiddata/merge_requests?search=tauri&state=all
16. Build Metadata Reference (sudo, srclibs, ndk, `$$NDK$$`, timeout, Binaries, AllowedAPKSigningKeys) — https://f-droid.org/docs/Build_Metadata_Reference/
17. fdroidserver buildserver Dockerfile (`FROM debian:trixie`) — https://gitlab.com/fdroid/fdroidserver/-/blob/master/buildserver/Dockerfile
18. Debian trixie `nodejs` 20.19.2 — https://packages.debian.org/trixie/nodejs
19. fdroidserver `build.py`: gradlew deletion, scan, tarball, then `build` commands — https://gitlab.com/fdroid/fdroidserver/-/blob/e9dcaa11bccec6c0376563055756f7d96eb45ce5/fdroidserver/build.py#L551-L630
20. fdroidserver `provision-gradle` (links `gradle` and `gradlew-fdroid`) — https://gitlab.com/fdroid/fdroidserver/-/blob/master/buildserver/provision-gradle
21. fdroidserver `metadata.py` `build_method` — https://gitlab.com/fdroid/fdroidserver/-/blob/e9dcaa11bccec6c0376563055756f7d96eb45ce5/fdroidserver/metadata.py#L307-L313
22. cargo-mobile2 `gradlew()` fallback — https://github.com/tauri-apps/cargo-mobile2/blob/cd1f8c24220b97ab82c9d13003d274371a4e3b12/src/util/mod.rs#L646-L679
23. gradlew-fdroid `gradlew.py` — https://gitlab.com/fdroid/gradlew-fdroid/-/blob/main/gradlew.py
24. F-Droid Gradle transparency log — https://gitlab.com/fdroid/gradle-transparency-log/-/raw/master/checksums.json
25. fdroidserver `scanner.py` (wrapper files accepted) — https://gitlab.com/fdroid/fdroidserver/-/blob/e9dcaa11bccec6c0376563055756f7d96eb45ce5/fdroidserver/scanner.py#L995-L1000
26. fdroidserver `build.py` default timeout 7200 — https://gitlab.com/fdroid/fdroidserver/-/blob/e9dcaa11bccec6c0376563055756f7d96eb45ce5/fdroidserver/build.py#L1185-L1192
27. Tauri configuration reference, `bundle.android.versionCode` — https://v2.tauri.app/reference/config/
