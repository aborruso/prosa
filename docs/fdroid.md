---
type: Playbook
title: F-Droid
description: How Prosa reaches the F-Droid catalogue with its own signature - the trial build that proves it, and the checklist for the submission.
resource: https://github.com/aborruso/prosa/issues/33
tags: [android, f-droid, reproducible-builds, release]
timestamp: 2026-12-06
---

# Why

F-Droid builds every app from source by itself. When its build is byte-identical to ours, it ships our APK, signed with the Prosa key. People can then move between GitHub releases and F-Droid without uninstalling. See [ADR 0001](/adr/0001-fdroid-ships-our-signature.md); the decisions behind this page are in the map issue (#33).

# What makes the build reproducible

All of these are in the release workflow (`.github/workflows/apk.yml`), and the recipe below does the same:

- **Rust 1.100.1**, pinned in `rust-toolchain.toml`.
- **NDK 30.0.16248370**: the release workflow takes it by path and fails if the runner lacks it. F-Droid downloads it itself and checks it against its transparency log.
- **`--remap-path-prefix` of the cargo home to `/cargo`.** The native library embeds the cargo home path, which is `/home/runner/.cargo` on GitHub and `/home/vagrant/.cargo` on F-Droid (#48).
- **Signing with `apksigner sign --alignment-preserved`, without `zipalign`.** zipalign changed the padding of 160 zip entries, so F-Droid could not copy the signature onto its own Gradle output (#110).

The JDK (Temurin 17 against OpenJDK 21) and Node (24 against Debian's 20) do not change the APK: dex, resources and bundled JS came out identical.

APKs signed before 0.5.1 (0.4.1, 0.5.0) were zipaligned and can never match.

# The trial build

The `fdroid-trial` branch is never merged. It holds:
- `.github/workflows/fdroid-trial.yml`, which runs on every push to that branch;
- `fdroid/trial-build.sh`, a copy of fdroiddata's "fdroid build" CI job, run in F-Droid's buildserver image;
- `fdroid/metadata/io.github.aborruso.prosa.yml`, the recipe.

The workflow builds one commit (`COMMIT`, `APP` in the workflow) in two ways:
- as `apk.yml` does, signed with a throwaway key;
- with `fdroid build`, in F-Droid's buildserver image.

Then `apksigcopier compare`, the tool F-Droid uses, copies the GitHub signature onto F-Droid's build. **"REPRODUCIBLE: the signature copies onto F-Droid's build"** in the `compare` job means F-Droid would accept it.

**Run it again before merging any change** to `rust-toolchain.toml`, to the NDK, to `RUSTFLAGS` or to the signing in `apk.yml`, and when a new dependency adds native code:
1. Set `COMMIT` and `APP` (`appid:versionCode`) in the workflow, and `commit`, `versionName` and `versionCode` in the recipe.
2. Push to `fdroid-trial`. It takes about 10 minutes.

If the result is not reproducible:
- the `fdroid` job's artifact holds F-Droid's APK;
- unzip it and the GitHub one, then compare the entries outside `META-INF`, and the local headers' extra fields for alignment.

# Submission checklist

Not before **2027-03-04**: three months of public history (#39).

Changes to this repository, still to do:
- [x] An explicit `bundle.android.versionCode` in `src-tauri/tauri.conf.json`, valued like Tauri's formula (0.5.1 → 5001) and bumped at every release; see [Workflow](/workflow.md). The recipe's `UpdateCheckData` reads it (#46, #115).
- [x] The store listing as Fastlane metadata in `fastlane/metadata/android/`, `en-US` and `it` (#38, #116). The feature graphic's source is `design/feature-graphic.html`:
  - summaries "The web, for reading. Every page opens with just its text." and "Il web, da leggere. Ogni pagina si apre soltanto con il suo testo.";
  - four Wikipedia screenshots per language;
  - a 1024×500 feature graphic per language, from a source in `design/`;
  - a changelog per release, named by versionCode.

The fdroiddata merge request: `metadata/io.github.aborruso.prosa.yml`, from the latest release built with the settings above. Draft:

```yaml
Categories:
  - Browser
  - Reading
License: MIT
AuthorName: Andrea Borruso
SourceCode: https://github.com/aborruso/prosa
IssueTracker: https://github.com/aborruso/prosa/issues

AutoName: Prosa

RepoType: git
Repo: https://github.com/aborruso/prosa.git
Binaries: https://github.com/aborruso/prosa/releases/download/v%v/Prosa-%v.apk

Builds:
  - versionName: <version>
    versionCode: <versionCode>
    commit: v<version>
    sudo:
      - apt-get update
      - apt-get install -y build-essential nodejs npm rustup
    output: src-tauri/gen/android/app/build/outputs/apk/universal/release/app-universal-release-unsigned.apk
    build:
      - rustup set profile minimal
      - rustup default 1.100.1
      - rustup target add aarch64-linux-android
      - export PATH="$HOME/.cargo/bin:$PATH"
      - export NDK_HOME=$$NDK$$
      - export RUSTFLAGS="--remap-path-prefix=$HOME/.cargo=/cargo"
      - printf '#!/bin/sh\nexec gradlew-fdroid "$@"\n' > src-tauri/gen/android/gradlew
      - chmod +x src-tauri/gen/android/gradlew
      - npm ci --no-audit --no-fund
      - npm run tauri -- android build --apk --target aarch64 --config '{"build":{"beforeBuildCommand":"tsc
        && vite build && vite build -c vite.extract.config.ts"}}'
      - npm run tauri -- android build --apk --target aarch64
    ndk: 30.0.16248370

AllowedAPKSigningKeys: 1211d01c4385c49067febba736ea4dfd99d15e22d42e853cce9601d46b6331ca

AutoUpdateMode: Version
UpdateCheckMode: Tags ^v[0-9.]+$
UpdateCheckData: src-tauri/tauri.conf.json|"versionCode":\s*(\d+)|.|"version":\s*"([\d.]+)"
CurrentVersion: <version>
CurrentVersionCode: <versionCode>
```

- **Anti-feature `NonFreeNet`**: address-bar searches go to DuckDuckGo, the only engine. The store listing says so in one line (#40).
- **Safe Browsing**: no anti-feature (#47).
- **Before opening the merge request**, run the trial build on that release's tag, with `Binaries:` in the recipe. `fdroid build` must accept the signature copy.

Not tested yet: `UpdateCheckData` with `fdroid checkupdates`. It needs the explicit versionCode first.

# Citations

1. Build Metadata Reference (Binaries, AllowedAPKSigningKeys, UpdateCheckData) - https://f-droid.org/docs/Build_Metadata_Reference/
2. fdroiddata categories - https://gitlab.com/fdroid/fdroiddata/-/blob/master/config/categories.yml
3. apksigcopier - https://github.com/obfusk/apksigcopier
