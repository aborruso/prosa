---
type: Research
title: F-Droid reproducible builds and signing
description: Whether F-Droid can ship Prosa with our own signature, what that requires, and what Prosa would have to change.
tags: [fdroid, reproducible-builds, signing, rust, android, research]
timestamp: 2026-12-05
---

# Verdict

**Possible, but not with today's build.** F-Droid can publish the APK we sign. It does so only if its own build from source matches ours byte for byte, apart from the signature [1][2][3]. Prosa does not meet that today, for three reasons, each checked on the repo or on the published `Prosa-0.2.0.apk`:

- **Signing.** We sign with `apksigner` from build-tools 36.0.0, without `--alignment-preserved`. That combination is the documented case that F-Droid's signature-copying tool cannot verify [1][4].
- **Toolchains.** The Rust toolchain, the NDK and the runner image are not pinned (`.github/workflows/apk.yml`). The native library records the exact `rustc` and NDK clang versions in its `.comment` section.
- **Embedded paths.** The native library contains absolute paths from the GitHub runner (`/home/runner/.cargo/registry/...`). An F-Droid build in another directory produces different bytes [1][5].

All three can be fixed: each has a documented fix [1][4][5]. The uncertain part is Tauri and Vite. I found no first-hand report from an F-Droid maintainer of a reproducible Tauri 2 app, so their determinism is **untested** (see [What I could not verify](#what-i-could-not-verify)).

There are three ways to publish on F-Droid. The choice between them is the maintainer's:

| Option | Who signs what F-Droid serves | Users who installed from GitHub | Cost |
|---|---|---|---|
| A. Developer-signed only (`Binaries:` + `AllowedAPKSigningKeys`) | Us | Get F-Droid updates without reinstalling (same certificate) | Every release must reproduce, or that version is **not published** [1][3] |
| B. Both (signatures stored in fdroiddata) | Us and F-Droid | Same as A for the developer-signed APK | Same reproducibility requirement, plus extracting each release's signature into fdroiddata [1]. In this mode, if our signature does not verify, the F-Droid-signed build is skipped too [3] |
| C. F-Droid key (normal F-Droid app) | F-Droid | Cannot update across sources: they must uninstall, losing settings and history [6] | No reproducibility needed |

# How it works

## Reproducible build, definition

A build is reproducible when, given the same source code, build environment and build instructions, anyone can recreate bit-for-bit identical copies of the specified artifacts [7].

## Signature copying

F-Droid verifies reproducibility through the APK signature itself:

> "F-Droid verifies reproducible builds using the APK signature […] which requires copying the signature from a signed APK to an unsigned one and then checking if the latter verifies. The old v1 (JAR) signatures only cover the *contents* of the APK […], but v2/v3 signatures cover *all other bytes in the APK*. Thus, the APKs must be completely identical *before* and *after* signing (apart from the signature) in order to verify correctly." [1]

The copying is done with [apksigcopier](https://github.com/obfusk/apksigcopier) [1][4]. Because the copy "uses the same algorithm that `apksigner` uses", F-Droid asks developers to sign with `apksigner` [1]. Prosa already does.

## The metadata fields

- **`Binaries:`** (or `binary:` per build): "If specified, F-Droid will verify the output APK file of a build against the one specified. You can use `%v` and `%c` to point to the version name and version code of the current build. […] F-Droid will use upstream binaries if the verification succeeded." The URL "must be versioned" [2]. For Prosa it would be `https://github.com/aborruso/prosa/releases/download/v%v/Prosa-%v.apk`, matching the asset name in `apk.yml`.
- **`AllowedAPKSigningKeys`:** the lowercase hex SHA-256 fingerprint of the signing certificate. APKs signed by any other key "will not be included in the repo" [2]. You get it with `apksigner verify --print-certs example.apk | grep SHA-256` [2]; `apk.yml` already runs `--print-certs` on every release.

## What `fdroid publish` does

The implementation is `fdroidserver/publish.py` [3]. In mode A, it downloads our APK and compares it with its own unsigned build:

- If the reference binary is missing, publishing is skipped. If it "only contains v1 signature", publishing is skipped [3].
- If the comparison fails, the log reads "verification failed - publish skipped" and that version is not published [3]. The docs say the same: "Otherwise F-Droid will skip publishing this version of the app" [1].
- On success, our signed file goes into the repo and F-Droid's build is deleted [3]. In this mode, "F-Droid will never attempt to publish APKs signed by F-Droid" [1].

In mode B, F-Droid implants our stored signature into its build. If the result does not verify, it logs "verification failed - skipping" and sets `skipsigning = True`, so the F-Droid-signed APK of that version is not published either [3].

# What happens to GitHub users if F-Droid uses its own key

Android compares certificates on every update:

> "When the system is installing an update to an app, it compares the certificate(s) in the new version with those in the existing version. The system allows the update if the certificates match. If you sign the new version with a different certificate, you must assign a different package name to the app" [6]

and "users can only update your app if the update is signed with the same signing key" [6].

With option C, F-Droid's APK (F-Droid key) cannot update a Prosa installed from GitHub (Prosa key), and the reverse also fails. Switching sources means uninstalling, which loses the app's data. `docs/build-and-install.md` notes that signing with the same key is what keeps settings and history on `adb install -r`. F-Droid's docs give options A and B as the remedy: they "ship updates for users who installed apps from other sources than F-Droid" [1].

Key changes cost reinstalls too. An F-Droid blog post notes that after a developer changes key, "Updates won't work without uninstall/reinstall" (paraphrased from the post [8]).

# Causes of non-reproducibility that apply to Prosa

## Signing: apksigner 35+ (applies now)

F-Droid's docs say: "Using `apksigner` from build-tools version 34 produces APKs verifiable by `apksigcopier`, but newer versions will fail" [1]. The apksigcopier FAQ explains why. Since build-tools 35.0.0-rc1, `apksigner` "by default forcibly replaces existing alignment padding", "except when `--alignment-preserved` is specified" [4]. It lists three workarounds:

1. Use `apksigner` ≤ 34.0.0.
2. Use `apksigner sign --alignment-preserved` (35+).
3. Run `zipalign.py --page-size 16 --pad-like-apksigner --replace` on the unsigned APK [4].

**Prosa:** `apk.yml` runs `zipalign -f -p 4` and then `apksigner sign` from build-tools 36.0.0 with no `--alignment-preserved`. That is the failing case.

There is a second problem in the same step. Our `zipalign -p` (4 KiB `.so` alignment, "deprecated" in favour of `-P 16` [9]) changes the APK after Gradle. F-Droid's recipe would have to repeat exactly the same post-processing, or we drop it and sign Gradle's output directly.

## Rust native library

From F-Droid's Rust section [1]:

- Compiler and linker flags go in Cargo `build.rustflags` or the rustc codegen options. `--remap-path-prefix=<old>=<new>` "can be added to strip build paths".
- Cargo's `trim-paths` does the same automatically, but it is **unstable**. It is still listed only on Cargo's unstable-features page [10].
- "The Rust toolchain should be pinned to the same version as upstream."
- "`CARGO_HOME` path plays an important part too and ends up in the built libs, it's recommended to match it between builds."
- Reproducibility "can depend on the number of CPUs/cores". For Rust, set `codegen-units = 1` [1]. rustc's default is 16 units for non-incremental builds [11].

The rustc docs say what `--remap-path-prefix` covers. It rewrites path prefixes "as a best effort" in compiler output, including debug info and the expansion of `file!()`, which is where the paths in panic messages come from. For reproducible builds they recommend the default `all` scope, because it is the only one that also covers metadata. Paths introduced by external tools or build scripts may escape it [5] (paraphrased).

reproducible-builds.org gives the general reason: compilers write source paths into binaries, and the fixes are a fixed build path or prefix maps [12] (paraphrased).

**Prosa, checked on `lib/arm64-v8a/liblettura_browser_lib.so` from the published `Prosa-0.2.0.apk`:**

| Item | Found | Consequence |
|---|---|---|
| Absolute paths | Many `/home/runner/.cargo/registry/src/index.crates.io-…/<crate>/…` strings (tao, tokio, tauri, wry, …), most likely panic locations from `file!()`, which `strip = true` does not remove | F-Droid builds under another `CARGO_HOME`, so the bytes differ. Fix: remap `CARGO_HOME`, or use the same path |
| Project paths | No `/home/runner/work/...` found | Good, but the remap should cover the project dir anyway |
| `.comment` | `rustc version 1.100.1 (20ddd0171 2026-11-25)`, NDK clang 21.0.0 / 22.0.1, `LLD 21.0.0` | The toolchain must be identical. `stable` and "latest NDK" drift with every runner update |
| GNU build-id note | None (only `.note.android.ident`, NDK `r30`) | The build-id cause from F-Droid's doc [1] does not apply today. Re-check if linker flags change |
| `[profile.release]` | `codegen-units = 1`, `lto = true`, `strip = true`, `panic = "abort"` | Already as F-Droid recommends for Rust |

F-Droid's NDK-specific causes still apply. They are the exact NDK version (set with the `ndk:` field [2]), the `.comment` section differing between macOS and Linux NDK builds, and `.shstrtab` changes when AGP finds an NDK and re-strips libraries [1]. Prosa builds on Linux CI, so the macOS/Linux split does not arise as long as releases come only from CI.

## Gradle / AGP

From F-Droid's list [1]:

- **ZIP ordering.** This affected Android Studio builds; it "should be fixed" in AGP 7.1.x and later. Prosa uses AGP 9.5.2, built by the Gradle CLI, so it should be fine.
- **ZIP timestamps.** These are zeroed since AGP 2.2.2. The published APK confirms it: all entries are dated `1981-01-01 01:01`.
- **`baseline.prof` / `baseline.profm`.** Both are known to be nondeterministic at times. The workarounds are rebuilding, matching the CPU count, or disabling the `ArtProfile` tasks. **Prosa:** both files are in the APK (`assets/dexopt/`). They come from `androidx.profileinstaller`, which is in `META-INF`.
- **R8.** Some optimisations (for example of `ServiceLoader`) are nondeterministic, and DEX output can depend on the CPU count. F-Droid points to R8 8.6.33, 8.7.20, 8.8 or newer. **Prosa:** release has `optimization { enable = true }`, so R8 is on. kotlinx-coroutines, whose classes F-Droid's example keeps, is in the APK.
- **VCS info.** AGP 8.3+ writes `META-INF/version-control-info.textproto`. **Prosa:** the file contains `generate_error_reason: NO_SUPPORTED_VCS_FOUND`, probably because the Gradle project lives in `src-tauri/gen/android`, not at the git root (inferred, not tested). It is harmless as long as F-Droid's build produces the same text.
- **JDK.** Mixed or different JDKs change `classes.dex`. F-Droid's buildserver has JDK 17 from Debian Bookworm; CI uses Temurin 17. Same major version, different distribution: untested.
- **Line endings.** Windows and Linux builds differ. `docs/build-and-install.md` describes a Windows build, so only the CI APK can serve as the reference.

## JS front end and Tauri

F-Droid's docs say nothing specific about Vite or Tauri. What the repo shows:

- `package-lock.json` and `Cargo.lock` pin the dependency trees.
- `scripts/licenses.mjs` names files by content hash and sorts its entries. It reads licence texts from `node_modules`, the Cargo registry and the Gradle cache. It looks deterministic, but this was not tested by running it twice.
- The build runs twice in CI (a first pass to generate Tauri's Gradle files). An F-Droid recipe would have to replicate that sequence.

Whether Vite's bundle, and Tauri's embedding of the front-end assets into the Rust library, are byte-stable across machines is **not verified**.

# What Prosa would have to change

To make the release APK reproducible (options A or B):

1. **Signing step in `apk.yml`.** Add `--alignment-preserved` to `apksigner sign`, or use build-tools 34's `apksigner` [1][4]. Also decide whether to keep `zipalign -p 4`. If we keep it, the F-Droid recipe must run the same command. If we drop it, sign Gradle's output (AGP already aligns).
2. **Pin the Rust toolchain** with a `rust-toolchain.toml` (exact version and the `aarch64-linux-android` target). Use it in CI instead of `dtolnay/rust-toolchain@stable` [1].
3. **Pin the NDK** to an exact version, both in CI (instead of `ANDROID_NDK_LATEST_HOME`) and in the recipe's `ndk:` field [1][2].
4. **Remove build paths from the `.so`.** Pass `--remap-path-prefix` for `CARGO_HOME` (and the project directory) through `RUSTFLAGS` or `.cargo/config.toml`, or fix `CARGO_HOME`/`CARGO_TARGET_DIR` to the same absolute paths in CI and in the recipe [1][5].
5. **Pin the runner and JDK** where possible: a fixed `ubuntu-XX.04` image instead of `ubuntu-latest`, and JDK 17.
6. **Release only from CI**, never from a Windows build.
7. **Test before asking F-Droid.**
   - Build twice in CI, in two different directories (and ideally with different core counts), then compare with `diffoscope` [1].
   - Then run `apksigcopier compare` between the signed release and an unsigned rebuild.
   - Fix whatever differs. `baseline.prof` and R8 output are the likely suspects after the native library.
8. **Recipe.** Then propose the fdroiddata recipe with `Binaries:` and `AllowedAPKSigningKeys` (the SHA-256 printed by the CI step).

# What I could not verify

- **apksigner 35+.** fdroiddata issue #3299 ("apksigner from build-tools >= 35.0.0-rc1 requires workaround") is **closed** (2025-05-08), and so is apksigcopier #105 [13][14]. I could not read the closing notes of #3299: the API requires login. F-Droid's live docs still say to use build-tools 34. I treat the problem as current; the `--alignment-preserved` workaround is the one shown working in apksigcopier #105 [14].
- **Tauri and Vite.** Whether a Tauri 2 Android app has ever reproduced on F-Droid. Tauri requests in F-Droid's RFP tracker exist, but their discussions were not readable without login, and I found no fdroiddata recipe for a Tauri app with `Binaries:`.
- **Determinism of Vite's bundle, Tauri's asset embedding, `licenses.mjs`, `baseline.prof` and R8 for this app.** This needs the two-build test in step 7.
- **Temurin JDK 17 vs Debian OpenJDK 17**: whether the `.dex` output is identical.
- **What the F-Droid client shows** when a user tries to update across a signature mismatch. Only Android's platform rule [6] was checked.
- **Whether F-Droid would accept Prosa at all.** Its other inclusion rules (building every dependency from source, npm and Gradle dependencies, network access during the build) were out of scope.
- **The flowchart image** in F-Droid's reproducible-builds page was not read. `publish.py` was used instead [3].

# Citations

1. F-Droid, *Reproducible Builds*: https://f-droid.org/docs/Reproducible_Builds/ (source: https://gitlab.com/fdroid/fdroid-website/-/blob/master/_docs/Reproducible_Builds.md)
2. F-Droid, *Build Metadata Reference* (`Binaries`, `binary`, `AllowedAPKSigningKeys`, `ndk`): https://f-droid.org/docs/Build_Metadata_Reference/
3. fdroidserver, `fdroidserver/publish.py` (commit 671b728): https://gitlab.com/fdroid/fdroidserver/-/blob/671b72878957ec86a7b527b3539f47baece34c6f/fdroidserver/publish.py
4. apksigcopier README, FAQ "What about signatures made by apksigner from build-tools >= 35.0.0-rc1?": https://github.com/obfusk/apksigcopier#what-about-signatures-made-by-apksigner-from-build-tools--3500-rc1
5. The rustc book, *Remap source paths*: https://doc.rust-lang.org/rustc/remap-source-paths.html
6. Android Developers, *Sign your app* (signing considerations, upgrade your app signing key): https://developer.android.com/studio/publish/app-signing
7. reproducible-builds.org, *Definitions*: https://reproducible-builds.org/docs/definition/
8. F-Droid blog, *Reproducible builds, signing keys, and binary repos* (2023-09-03): https://f-droid.org/2023/09/03/reproducible-builds-signing-keys-and-binary-repos.html
9. Android Developers, *zipalign*: https://developer.android.com/tools/zipalign
10. The Cargo book, *Unstable features: profile `trim-paths` option*: https://doc.rust-lang.org/cargo/reference/unstable.html#profile-trim-paths-option
11. The rustc book, *Codegen options: codegen-units*: https://doc.rust-lang.org/rustc/codegen-options/index.html#codegen-units
12. reproducible-builds.org, *Build path*: https://reproducible-builds.org/docs/build-path/
13. fdroiddata issue #3299: https://gitlab.com/fdroid/fdroiddata/-/issues/3299
14. apksigcopier issue #105: https://github.com/obfusk/apksigcopier/issues/105
