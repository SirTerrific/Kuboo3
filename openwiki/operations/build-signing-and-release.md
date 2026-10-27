---
type: operations
title: Build, Signing and Release
description: How Kuboo3 is built (Gradle, JDK 17, Android Gradle Plugin), how release APKs are signed from an uncommitted keystore.properties, how versionCode and the in-app changelog are bumped, what CI runs, and how releases are tested on an emulator.
tags: [build, gradle, signing, release, ci, android]
verified:
  - by: openwiki/0.7.2
    at: 2026-10-27T17:53:03.066Z
sources:
  - id: openwiki-source-7a80b79a6fb3618cbfab08a2
    resource: repo://.github/workflows/build.yml
  - id: openwiki-source-ba5e180102dd55751678e7a4
    resource: repo://app/build.gradle
  - id: openwiki-source-ff4af4086d8cba3620c63086
    resource: repo://app/src/main/java/com/sethchhim/kuboo_client/ui/main/MainActivity.kt
  - id: openwiki-source-06a7820bc8d97a7068d4569e
    resource: repo://app/src/main/res/raw/changelog.xml
  - id: openwiki-source-18fdeaac7d12c7b7f20e3a74
    resource: repo://build.gradle
generated: { by: "claude-code", at: "2026-10-27T17:53:03.066Z" }
---

# Build, Signing and Release

## Toolchain

- Root `build.gradle` pins Kotlin 2.4.21, coroutines 1.11.0 and Android Gradle Plugin 8.13.2. Dependencies come from Maven Central, Google, JitPack, the Sonatype snapshots repository, and `maven.ghostscript.com`, which is the only place the PDF renderer (mupdf) is published.
- Source and target compatibility is Java 17 with Kotlin `jvmTarget` 17, so the Gradle JVM must be a JDK 17. A newer or older default JDK on the machine fails the build; point `JAVA_HOME` at a 17 install (for example Android Studio's bundled runtime).
- `compileSdk` and `targetSdk` are 35, `minSdk` is 24. Data binding, view binding and `buildConfig` are enabled; Dagger, Room and Glide generate code through kapt with `correctErrorTypes` on.
- Gradle runs with a 4 GB heap and the build cache on.
- The lint rule `NullSafeMutableLiveData` is disabled on purpose: the app signals failure by assigning `null` to `MutableLiveData`, and observers test for it across the codebase.

<!-- openwiki: broken internal link [/openwiki/architecture/modules-and-app-structure.md] link "/openwiki/architecture/modules-and-app-structure.md" is root-absolute, which no real consumer resolves against the repository root (not a coding agent reading the page, not GitHub's Markdown renderer, not a local viewer); use a path relative to this file instead. Fix the href or restore the target, then delete this comment. -->
Module layout is covered in [Modules and App Structure](/openwiki/architecture/modules-and-app-structure.md).

## Build types

| Type | Behaviour |
| --- | --- |
| `release` | Minified (`minifyEnabled true`) with ProGuard, signed when keystore properties exist. |
| `debug` | Application id suffix `.debug`, not minified, own app label, ABI and density splits off. Installs beside the release app. |

The application id is `io.github.sirterrific.kuboo3`, so it installs next to the original Kuboo rather than replacing it.

## Signing

`signingConfigs.release` reads `keystore.properties` at the repository root (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`). The file holds passwords in clear text and is git-ignored; it must never be committed or pasted into logs or wiki pages. If the file is missing or empty the release signing config stays empty and the release build is produced unsigned, so a plain checkout still builds. The release build type only applies the signing config when a store file was actually set.

Because signing identity decides whether Android accepts an update over an installed copy, always release from the same keystore. After building, verify the APK with `apksigner verify --print-certs` and compare the certificate digest with the one published in the release notes. Installing the new APK over the previous one without uninstalling is the practical check that the signatures match.

## Versioning and changelog

<!-- openwiki: broken internal link [/openwiki/architecture/browsing-and-ui-flow.md] link "/openwiki/architecture/browsing-and-ui-flow.md" is root-absolute, which no real consumer resolves against the repository root (not a coding agent reading the page, not GitHub's Markdown renderer, not a local viewer); use a path relative to this file instead. Fix the href or restore the target, then delete this comment. -->
Each release raises `versionCode` and `versionName` in `app/build.gradle` and adds a new `changelogversion` block at the top of `app/src/main/res/raw/changelog.xml` with the date, the version name and one `changelogtext` line per user-visible change. `MainActivity` shows the changelog on the first launch of a new version (see [Browsing, Login and Main UI Flow](/openwiki/architecture/browsing-and-ui-flow.md)), so a version bump without a changelog entry shows nothing useful to users. Keep the two files in step in the same commit.

## Continuous integration

`.github/workflows/build.yml` runs on pushes to `master`, pull requests and manual dispatch, on Ubuntu with Temurin JDK 17 and the Android SDK action. It caches Gradle, makes `gradlew` executable (the bit can be lost when checked out from a Windows tree), runs `./gradlew test`, assembles the debug APK and uploads it plus the test reports as artifacts. CI never signs and never publishes; release APKs are built locally with the keystore and published as GitHub releases, which is where the README points users for downloads.

## Release checklist

1. Bump `versionCode` and `versionName`, add the changelog entry, commit.
2. Run the unit tests, then `./gradlew assembleRelease` with the keystore present and JDK 17 active.
3. Verify the signature and the version reported by the built APK.
4. Install over the previous release on an emulator or device and smoke-test: server list loads, browsing works, a page opens in the reader, a download completes.
5. Create the GitHub release for the tag with the changelog lines as notes and attach the APK, then push.

## Emulator test setup

<!-- openwiki: broken internal link [/openwiki/ubooquity/session-and-authentication.md] link "/openwiki/ubooquity/session-and-authentication.md" is root-absolute, which no real consumer resolves against the repository root (not a coding agent reading the page, not GitHub's Markdown renderer, not a local viewer); use a path relative to this file instead. Fix the href or restore the target, then delete this comment. -->
Testing against a real server uses a local Ubooquity in Docker (config under `.docker/ubooquity`) reachable at port 2202. From an Android emulator the host is `10.0.2.2`, so the server address entered in the app is `http://10.0.2.2:2202/opds/`. Session and sign-in behaviour only shows up when Ubooquity user management is enabled in its preferences, which requires a container restart to take effect (see [Session and Authentication](/openwiki/ubooquity/session-and-authentication.md)). The test servers and virtual devices are machine-local; none of that setup is checked in beyond the Docker config.
