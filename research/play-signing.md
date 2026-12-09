# Can the Play Store copy of Prosa keep our signing certificate? (issue #294)

Researched 2026-12-09. I read the sources on that date. Google's pages show no date unless one is given below. For the Play help page and the v3.2 page I quote page text that I fetched raw with curl. Tauri's CLI options come from `crates/tauri-cli/src/mobile/android/build.rs` on the `dev` branch. Local checks ran on the v0.13.2 release APK from GitHub Releases, using build-tools 36.0.0 and the NDK's `llvm-readelf`.

Labels used below:
- **Unverified:** I could not confirm it from a primary source, or it needs a Play Console account to test.
- **Interpretation:** my own reasoning, not something a source says.

## Short answer

**Partly. Our certificate can be the one Play signs with, but on Android 17 and later Google's new hybrid signing may break updates between channels in one direction.**

1. **Play App Signing is mandatory for a new app.** Every new app must publish as an Android App Bundle (AAB), and Google signs the APKs it delivers [1][2][3].
2. **We can hand Google our existing key.** Before the first release reaches open testing or production, Play Console offers **Change key → provide a copy of your app signing key** [1][2]. Google requires an RSA key of 2048 bits or more [1]. Ours is RSA 4096 and valid until 2054 (checked below). Google also documents this route as the way to "use the same signing key across multiple stores" [2].
3. **Upload key and app signing key are different keys.** We sign the AAB with the upload key. Google signs the APKs it delivers with the app signing key, which for us would be the Prosa key. The upload key can be a separate, new key, and Google recommends that [1][2].
4. **The catch is quantum-ready hybrid signing.** Since 2026 Play enrols new apps by default in "quantum-ready, hybrid signing with Google-generated keys" [1]. On Android 17 (API 37) and later, a hybrid-signed APK counts as a key rotation to two new Google keys [4]. After that rotation, an APK signed only with our key cannot update the app, unless Google's lineage grants our key the `ROLLBACK` capability [4].
   - **Unverified:** whether Play still adds the hybrid block when we supply our own key, and whether it grants `ROLLBACK`. No Google page says. The help page describes hybrid signing only together with Google-generated keys [1].
   - Android 16 and lower ignore the hybrid block [4]. On those devices, our key alone decides.
5. **Updates between Play's split APKs and our universal APK.** Android accepts an update when three things hold: the application ID is the same, the signing certificate is the same (or has valid proof of rotation), and the version code is the same or higher [5]. Nothing on that list depends on APK splits, and no installer blocks another by default [5].
   - **Without the hybrid block:** GitHub, F-Droid and Play can update each other in both directions.
   - **With the hybrid block:** the direction "Play installed, then our APK on top" fails on Android 17+ (see 4).
6. **Build requirements.**
   - **AAB:** `tauri android build --aab` produces it [6][7]. It has to be signed with `jarsigner`, not `apksigner` [8].
   - **Target API:** since 2026-08-31, new apps and updates must target API 36 or higher [9]. Prosa targets 37.
   - **16 KB page size:** required for apps targeting API 35+. Updates that do not support it are blocked from 2027-02-01 [10]. Our APK already supports it (checked below).

## 1. Is Play App Signing mandatory, and can we bring our own key?

Android developer docs, "Sign your app" [2]:

> When publishing your app to Google Play for the first time, you must also configure Play App Signing. Play App Signing is optional for apps created before August 2021.

> configuring Play App Signing is required to sign your app for distribution through Google Play (except for apps created before August 2021, which may continue distributing self-signed APKs).

> **Important:** If you want to use the same signing key across multiple stores, make sure to provide your own signing key when you configure Play App Signing, instead of having Google generate one for you.

> To provide your own signing key for Google to use when signing your app, select **Change app signing key** and select one of the **Export and upload** options that lets you securely upload a private key and its public certificate.

> after you configure Play App Signing with either an auto-generated key, or a key that you supply, you cannot retrieve a copy of your app's signing key and Google may retain a backup copy of the key for disaster recovery purposes.

Play Console Help, "Use Play App Signing" [1], under "For new apps":

> Optional: Change your app signing key. Advanced developers who want to manage their own key can change this default before a release is rolled out in the open testing or production track. Go to the Play app signing page [...] and click Change key. You can then choose to: Use the same key as another app in this developer account. Provide a copy of your app signing key by following the instructions.

The same page, under "Distributing outside Google Play":

> Generate the app signing key you want to use for all app stores and transfer a copy of it to Google when you configure Play App Signing.

- **The PEPK tool.** [1] names it only in the "For existing apps" steps ("Download the PEPK tool and follow the step-by-step instructions to encrypt and upload your existing app signing key"). For a new app, [1] says only "by following the instructions". **Unverified:** which of the "Export and upload" options [2] Play Console shows a new app (PEPK or another). That is visible only inside Play Console.
- **The deadline is firm.** The key can be changed only before the first release reaches open testing or production [1]. Interpretation: Play Console's internal and closed testing tracks come before that point, so the choice has to be made at the first upload, and checked before anything is promoted.
- **Key requirements.** The app signing key must be "RSA 2048-bit or higher" [1]. For publishing on Play, the key's validity must end "after 22 October 2033" [2].
- **The other route doesn't work for us.** Google offers to let it generate the key, after which you "download a signed, universal APK" to distribute elsewhere [1]. Interpretation: that APK is built by Play from the AAB, so it cannot be the byte-for-byte reproducible APK that F-Droid copies our signature onto (ADR 0001). It also leaves the GitHub build pipeline without a key.

### What I checked on our release APK

`apksigner verify -v --print-certs Prosa-0.13.2.apk` (build-tools 36.0.0):

- Signature schemes: v3 only (v1, v2, v3.1 and v4 all false).
- Certificate: one signer, `CN=Prosa`, RSA, 4096 bits.
- Certificate SHA-256: `1211d01c4385c49067febba736ea4dfd99d15e22d42e853cce9601d46b6331ca`.

`keytool -printcert` on the certificate exported with `apksigner verify --print-certs-pem`: valid from 2026-12-04 to 2054-04-21. That meets the RSA 2048+ rule [1] and the end-after-2033-10-22 rule [2].

## 2. Upload key versus app signing key

Play Console Help [1]:

| Key | Who holds it | What the page says |
|---|---|---|
| Upload key | You | "Stored in a Java keystore (.jks or .keystore)." "Must be an RSA key of 2048 bits or more." "You use this key to sign your app bundle before uploading it [...] If compromised or lost, Google can reset it for you." |
| App signing key | Google Play | "Google-generated keys are RSA 4096-bit. Custom keys must be RSA 2048-bit or higher." "Google uses this key to sign the final APKs delivered to users' devices." |
| Quantum-ready | Google Play | "combines a classical RSA 4096-bit key and a post-quantum ML-DSA-65 key. Google generates a new classical key for the hybrid signature that differs from the classical key it uses for devices running Android versions lower than 17, resulting in your app using three distinct keys." |

"For maximum security, your upload key and app signing key should be different" [1]. If you supply your own app signing key and don't create a new upload key, "you continue to use your app signing key as your upload key" [2].

Interpretation, for Prosa:

- The Prosa key would become the app signing key.
- A new upload key, kept only for Play, would sign the AAB.
- If the upload key leaks, Google can reset it [1][2]. That does not touch the Prosa certificate.

Play also adds two entries to the manifest of the APKs it signs, `com.android.stamp.source` and `com.android.stamp.type` [1]. Interpretation: this changes the bytes of Play's APKs, not the certificate, so it has no effect on whether updates are accepted.

## 3. Quantum-ready hybrid signing (APK Signature Scheme v3.2)

Play Console Help [1], "For new apps":

> Create a new app. Your app will be automatically enrolled in quantum-ready, hybrid signing with Google-generated keys. We also generate a separate classical key to be used in signature blocks recognized on devices running Android 16 or lower.

> By default, when you upload your app bundle, your app is automatically enrolled in quantum-ready, hybrid signing with Google-generated keys.

The Google blog, 2026-03-25 [11]:

> During the Android 17 release cycle, Google Play will handle the generation of quantum-safe ML-DSA signing keys for new apps and existing apps that opt-in, independent of the applications target API. Later, developers will be able to choose their own classical and ML-DSA signing keys and delegate them to Google Play for their hybrid key upgrade. To promote security best practices, Google Play will also start prompting developers to upgrade their signing keys at least every two years.

APK Signature Scheme v3.2, source.android.com, last updated 2026-12-01 [4]:

> Implicit rotation: The platform treats the hybrid block as an implicit key rotation. The platform appends the new classical key to the app's existing signing lineage as the next-to-last key, and treats the new PQC key as the app's current signing identity.

> Updating from a single signer: If the installed app was signed with a single classical key, that key must be present in the new hybrid block's signing lineage as a predecessor to the hybrid signers.

> Transitioning away from a hybrid signer: If the installed app was signed with a v3.2 hybrid block and the update APK transitions back to a single signer (either PQC or classical), both of the previous hybrid signers must be present in the update APK's signing lineage and attest to the new single signing key.

> Invalid update paths: If a developer attempts to update a hybrid-signed app using only one of the hybrid keys as a single signer without a proper rotation, the update fails.

> During the initial deployment of the v3.2 scheme, the signing lineage for the hybrid block should grant the ROLLBACK capability to K0. If deployment issues arise, this capability lets the app fall back to a classical signature without disrupting user updates. Once sufficient runtime data confirms the hybrid deployment is stable, we recommend removing the ROLLBACK capability in subsequent updates to fully secure your new keys.

> On Android 16 (API level 36) and lower platform releases, the platform doesn't process this hybrid signature block and uses previous schemes instead.

**Unverified: does Play add the hybrid block when we supply our own key?** Neither [1] nor [2] says.

- [1] calls hybrid signing "with Google-generated keys" the *default* that "Change key" changes. That could mean supplying our key turns hybrid off. It could equally mean our key becomes K0 and Google still adds its two hybrid keys.
- The blog says developers will be able to bring their own hybrid keys only "Later" [11]. That fits either reading.
- We cannot generate the hybrid block ourselves: Google keeps the hybrid keys and "you cannot retrieve a copy" [2].

The two branches (interpretation, from [4] and [5]):

| Play signs with | Android 16 and lower | Android 17+ (API 37) |
|---|---|---|
| Our key only (classical v3) | Updates work in both directions | Updates work in both directions |
| Our key as K0, plus Google's hybrid block | Updates work in both directions | GitHub/F-Droid → Play: works (K0 is in the lineage). Play → GitHub/F-Droid: **fails**, unless Google's lineage grants `ROLLBACK` to K0, which [4] advises only for the initial deployment |

Two more points from the sources:

- **Key-upgrade prompts.** Play will prompt for a signing-key upgrade "at least every two years" [11]. Interpretation: accepting one would move Play installs on Android 13+ (and on Android 17+, with the hybrid key) to a key that our GitHub/F-Droid APKs don't carry [1]. Each prompt has to be declined to keep the channels linked.
- **How to settle the hybrid question (needs a Play Console account):**
  1. Create the app and pick "provide a copy of your app signing key".
  2. Upload an AAB to the internal testing track.
  3. Download a device APK from the app bundle explorer or internal app sharing [1].
  4. Run `apksigner verify -v --print-certs`. A v3.2 block (ID `0x70e1c89f` [4]) or several signers means hybrid. If `apksigner` 36.0.0 doesn't report v3.2, a newer build-tools may.
  5. Check whether Play Console lets you switch hybrid signing off.

  This must happen before anything goes to open testing or production, because the key choice locks there [1].

## 4. Do Play's split APKs and our universal APK update each other?

Android developer docs, "App updates" [5]:

> In order for an update to be accepted by the Android platform, the following conditions must be met: The application ID of the update must be the same as the installed app. The signing certificate of the update must be the same as the signing certificate of the installed app, or it must contain a valid proof-of-rotation. The version code of the update must be higher or equal to the version code of the installed app. In some cases, the user might need to accept the update.

> Note that there is no built-in prevention against different installers updating an app when the updates have the same signing certificate and the same or higher version code.

> As long as you use the same application ID and signing keys across all app stores where you publish your app, then each app store has the ability to update installations of your app regardless of where the user downloaded the app initially.

On when Google Play itself offers an update [5]: the app must be "part of the user's library" ("Any active Google Account on the device has previously acquired the app by tapping the install or purchase button on Google Play"). The version on Play must have "a higher version code" than the installed one.

- **Split APKs versus a single APK.** No Google page I read covers updating a split install with a single APK, or the reverse. Interpretation: the platform conditions above say nothing about splits. A normal APK install is a `MODE_FULL_INSTALL` session, whose "staged APKs should fully replace any existing APKs for the target app" [12]. So our universal APK replaces Play's base and config splits, and Play's split set replaces our universal APK. To be confirmed on a phone during closed testing.
- **Update ownership (Android 14+).** An installer can ask to be the update owner. Other installers then "will need the user action to update the package" [12]. **Unverified:** whether the Play Store or F-Droid client asks for this. Interpretation: if one does, a cross-channel update shows a confirmation dialog rather than failing.
- **Version codes.** Our scheme, `major*1000000 + minor*1000 + patch` (`docs/workflow.md`), gives the same code to the same release in every channel. Interpretation: whichever channel ships a release first offers the update, and the others see nothing newer. [5] notes that a store with a lower version code "won't be able to cross-update".

## 5. Play's requirements for the build

### Android App Bundle

> From August 2021, new apps are required to publish with the Android App Bundle on Google Play. [3]

Tauri 2 builds one with `tauri android build --aab` [6]. Per [6], the output is at `gen/android/app/build/outputs/bundle/universalRelease/app-universal-release.aab`; unverified until we build one. In the Tauri CLI source [7], `--apk` and `--aab` are separate flags, and with neither flag the CLI builds both. `--split-per-abi` applies to both formats. The Tauri page says splitting is "only useful for testing or distribution outside Google Play" [6].

Signing the AAB:

- "You can sign your app from the command line, using `apksigner` for APKs or `jarsigner` for app bundles" [8].
- "You cannot use `apksigner` to sign your app bundle" [8].
- Tauri's signing guide adds a Gradle `signingConfig` for the release build type [13].

How it could fit `apk.yml` (interpretation; no change made here):

- **Leave the Gradle signing alone.** Don't follow Tauri's `signingConfig` route [13]. It would sign `app-universal-release-unsigned.apk` inside Gradle. The workflow and F-Droid's reproducible build (ADR 0001) depend on that file staying unsigned and being signed afterwards with `apksigner --alignment-preserved`.
- **Build both in one step.** Pass `--aab` next to `--apk` in the Build step: `tauri android build --apk --aab --target aarch64`. Then sign the AAB in its own step with `jarsigner` and the **upload** key. That key would be a new secret, separate from `ANDROID_KEYSTORE_BASE64`.
- **Check reproducibility.** Adding `--aab` must not change the APK's bytes. Check with `apksigcopier compare`, as ADR 0001 asks whenever the build changes.
- **Only arm64.** `--target aarch64` puts only arm64 code in the AAB. Play would then serve the app only to arm64 devices, which matches the APK we ship today.
- **The first upload is manual.** "The first upload must be made manually in the website so it can verify your app signature and bundle identifier" [6]. Automating it (Play Developer API) belongs to the release-pipeline ticket of map #292.

### Target API level

> Starting August 31 2026: New apps and app updates must target Android 16 (API level 36) or higher to be submitted to Google Play [...] [9]

Prosa has `targetSdk = 37` and `compileSdk = 37` (`src-tauri/gen/android/app/build.gradle.kts`), so it is above the requirement. The page doesn't announce a 2027 level yet [9].

### 16 KB page size

> all apps targeting Android 15 (API level 35) and higher must support 16 KB memory page sizes on 64-bit devices on Google Play. Starting February 1, 2027, if your app updates don't support 16 KB memory page sizes, you won't be able to release these updates. [10]

> If you update your tools to the latest versions (AGP version 8.5.1 or higher and NDK version r28 or higher) and use 16 KB-compatible prebuilt dependencies, then your app is 16 KB compatible by default [10]

What the repository does: nothing explicit. No `max-page-size` flag and no `useLegacyPackaging` setting. It uses NDK `30.0.16248370` (`apk.yml`) and AGP `9.5.2` (`src-tauri/gen/android/build.gradle.kts`). Both are above the versions [10] names.

What I checked on `Prosa-0.13.2.apk`, following the steps in [10]:

- **ELF alignment.** `llvm-readelf -lW` on `lib/arm64-v8a/liblettura_browser_lib.so`: all four `LOAD` segments have `Align 0x4000` (16 KB).
- **RELRO.** `GNU_RELRO` starts at `0x649ab0` with size `0x7a550`. That is exactly the third `LOAD` segment, and it ends at `0x6c4000`, a multiple of `0x4000`. So it is compliant on both of the conditions in [10].
- **Zip alignment.** `zipalign -c -P 16 -v 4`: `lib/arm64-v8a/liblettura_browser_lib.so (OK)`, "Verification successful". The library is stored uncompressed.
- **For the AAB:** compliant by documentation (AGP 9.5.2 is at least 8.5.1 [10]), not by test. [10] gives the check for when we build one: `bundletool dump config --bundle=<aab> | grep alignment` should print `PAGE_ALIGNMENT_16K`.

## What stays open for the map (#292)

- **The hybrid question in §3.** It decides whether "the same certificate" means updates work both ways on Android 17+, or one way only. The test needs a Play Console account and must run before open testing or production.
- **If Play does add the hybrid block and there is no way to switch it off,** that is the "own decision" the map anticipated. One option is to accept that on Android 17+ a move from Play to GitHub/F-Droid needs an uninstall. Another is to keep Play as a separate channel.
- **Declining key upgrades.** Play's key-upgrade prompts [11] have to be declined for as long as the channels share one certificate.

## Citations

1. Play Console Help, "Use Play App Signing", https://support.google.com/googleplay/android-developer/answer/9842756?hl=en (read 2026-12-09; no date on the page)
2. Android Developers, "Sign your app", https://developer.android.com/studio/publish/app-signing (read 2026-12-09)
3. Android Developers, "About Android App Bundles", https://developer.android.com/guide/app-bundle (read 2026-12-09)
4. Android Open Source Project, "APK signature scheme v3.2", https://source.android.com/docs/security/features/apksigning/v3-2 (last updated 2026-12-01)
5. Android Developers, "App updates" (how Android and Google Play handle updates; apps on multiple stores), https://developer.android.com/google/play/app-updates (read 2026-12-09)
6. Tauri, "Google Play", https://v2.tauri.app/distribute/google-play/ (page last updated 2026-12-08)
7. Tauri CLI source, `crates/tauri-cli/src/mobile/android/build.rs`, https://github.com/tauri-apps/tauri/blob/dev/crates/tauri-cli/src/mobile/android/build.rs (`dev` branch, read 2026-12-09)
8. Android Developers, "Build your app from the command line", https://developer.android.com/build/building-cmdline (read 2026-12-09)
9. Android Developers, "Meet Google Play's target API level requirement", https://developer.android.com/google/play/requirements/target-sdk (read 2026-12-09)
10. Android Developers, "Support 16 KB page sizes", https://developer.android.com/guide/practices/page-sizes (read 2026-12-09)
11. Google blog, "Security for the quantum era: implementing post-quantum cryptography in Android", 2026-03-25, https://blog.google/security/security-for-the-quantum-era-implementing-post-quantum-cryptography-in-android/
12. Android API reference, `PackageInstaller.SessionParams` (`MODE_FULL_INSTALL`, `setRequestUpdateOwnership`), https://developer.android.com/reference/android/content/pm/PackageInstaller.SessionParams (read 2026-12-09)
13. Tauri, "Android Code Signing", https://v2.tauri.app/distribute/sign/android/ (page last updated 2026-12-08)
