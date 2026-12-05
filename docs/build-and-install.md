---
type: Playbook
title: Build and install
description: Build the release APK on Windows, sign it and install it on a phone.
tags: [android, build, tauri]
timestamp: 2026-12-05
---

# Why a release build

Test on a release build, not a debug one: they differ. For example, the release build allows no cleartext (`http://`) traffic (`usesCleartextTraffic` in `src-tauri/gen/android/app/build.gradle.kts`).

# Requirements

- JDK 17, the Android SDK with build-tools 36.0.0 and an NDK, Rust with the `aarch64-linux-android` target, Node 24.
- The Prosa keystore (alias `prosa`) and a file with its password, both **outside** the repository.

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

Signing with the same key as the published releases lets `adb install -r` replace the installed app and keep its settings and history.

# Examples

The same steps, run by GitHub on every `v*` tag: [`.github/workflows/apk.yml`](../.github/workflows/apk.yml).
