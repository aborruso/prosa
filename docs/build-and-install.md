---
type: Playbook
title: Build and install
description: Build the release APK on Windows, sign it and install it on a phone.
tags: [android, build, tauri]
timestamp: 2026-12-07
---

# Why a release build

Test on a release build, not a debug one: they differ. For example, the release build allows no cleartext (`http://`) traffic (`usesCleartextTraffic` in `src-tauri/gen/android/app/build.gradle.kts`).

# Requirements

- JDK 17, the Android SDK with build-tools 36.0.0 and an NDK, Node 24, and rustup: the Rust version and its Android target are pinned in `rust-toolchain.toml`, and rustup installs them at the first build.
- The Prosa keystore (alias `prosa`) and a file with its password, both **outside** the repository. On the maintainer's Windows PC they are `%USERPROFILE%\.android\prosa-release.jks` and `%USERPROFILE%\.android\prosa-release.password.txt`.

# Build

In PowerShell, from the repository root:

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-17'
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
$env:NDK_HOME = "$env:ANDROID_HOME\ndk\<version>"
npm.cmd run tauri -- android build --apk --target aarch64
```

On Windows, call `npm.cmd` and `npx.cmd`, not `npm` and `npx`. The build takes a few minutes; the unsigned APK ends up in `src-tauri/gen/android/app/build/outputs/apk/universal/release/`.

# Sign and install

```bash
BT="$LOCALAPPDATA/Android/Sdk/build-tools/36.0.0"
"$BT/zipalign.exe" -f 4 app-universal-release-unsigned.apk aligned.apk
"$BT/apksigner.bat" sign --ks <keystore>.jks --ks-key-alias prosa --ks-pass file:<password file> --out prosa.apk aligned.apk
adb install -r prosa.apk
```

In Git Bash, give `--ks` and `--ks-pass file:` as Windows paths (`C:/Users/...`): Git Bash does not convert a `/c/...` path inside `file:...`, and apksigner then looks for `C:\c\Users\...` and fails.

Signing with the same key as the published releases lets `adb install -r` replace the installed app and keep its settings and history.

# Examples

GitHub builds the published APK on every `v*` tag: [`.github/workflows/apk.yml`](../.github/workflows/apk.yml). It differs from the steps above on purpose:
- it uses the pinned NDK (30.0.16248370);
- it remaps the cargo path;
- it signs with `--alignment-preserved` and no `zipalign`.

That makes the APK reproducible by F-Droid ([F-Droid](/fdroid.md)). A local build only goes to a phone, so `zipalign` is fine there.
