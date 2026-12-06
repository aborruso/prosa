---
type: Decision
title: F-Droid ships Prosa with our own signature
description: Reproducible builds, so GitHub and F-Droid ship the same APK signed with the Prosa key.
resource: https://github.com/aborruso/prosa/issues/37
tags: [adr, f-droid, signing, reproducible-builds]
timestamp: 2026-12-05
---

# F-Droid ships Prosa with our own signature

F-Droid publishes an app either signed with its own key or, when its rebuild is byte-identical to ours, signed with the developer's key. We chose our own key, through a reproducible build: GitHub releases continue, both channels ship the same APK, and people can move between them without uninstalling and losing their history and settings. With F-Droid's key the two channels would be separate for good, since Android only accepts updates signed with the same certificate.

## Considered Options

- **F-Droid's key**: no reproducibility work, but GitHub and F-Droid installs could never update each other.
- **Both APKs** (F-Droid's and ours): not a safety net, because when our APK does not reproduce, F-Droid skips its own build of that version too.

## Consequences

- Rust (`rust-toolchain.toml`) and the NDK are pinned in the repository and change only through a pull request; the native library is built with `--remap-path-prefix`, and the APK is signed so that F-Droid can copy the signature.
- Before the first submission, and whenever the build changes, the same tag is built twice (GitHub Actions and F-Droid's buildserver image) and checked with `apksigcopier compare`, the tool F-Droid itself uses; see [F-Droid](/fdroid.md).
- A version that does not reproduce is fixed and followed by a patch release; we never fall back to F-Droid's key.
