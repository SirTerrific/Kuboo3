---
type: guide
title: Kuboo3 Quickstart
description: Orientation and task-routing map for Kuboo3, an Android client for Ubooquity servers — what it is, how the modules fit, how to build it, and which wiki page covers each kind of change.
tags: [quickstart, overview, android, ubooquity]
verified:
  - by: openwiki/0.7.2
    at: 2026-10-27T17:53:03.066Z
sources:
  - id: openwiki-source-ba5e180102dd55751678e7a4
    resource: repo://app/build.gradle
  - id: openwiki-source-23775c3de52f3ab95a13cb8b
    resource: repo://README.md
  - id: openwiki-source-12eccab9eb2d86aae390f578
    resource: repo://settings.gradle
generated: { by: "claude-code", at: "2026-10-27T17:53:03.066Z" }
---

# Kuboo3 Quickstart

Kuboo3 is a maintained fork of Kuboo: an Android app (`io.github.sirterrific.kuboo3`, Android 7.0+) that browses, reads and downloads comics, books and PDFs from an Ubooquity server through its OPDS feed. It is not a standalone reader and needs a server with OPDS enabled. It targets Ubooquity 3 and still works with Ubooquity 2. The server address entered in the app is an OPDS root, such as `http://host:2202/opds/` for version 3 or `/opds-comics/` for version 2.

## Repository map

- `app/` is the application: screens, Dagger graph, repositories, services, preferences. Package root `com.sethchhim.kuboo_client`.
- `libs/kuboo_remote/` is all server communication (OkHttp, OPDS, session, bookmarks, Fetch downloads).
- `libs/kuboo_local/` reads pages from archive files on disk (zip/cbz, rar/cbr, tar, 7z).
- `libs/epublibdroid-kotlin/` is the embedded epub reader library.
- `docs/` holds screenshots; `.github/workflows/build.yml` is the CI build.

<!-- openwiki: broken internal link [/openwiki/architecture/modules-and-app-structure.md] link "/openwiki/architecture/modules-and-app-structure.md" is root-absolute, which no real consumer resolves against the repository root (not a coding agent reading the page, not GitHub's Markdown renderer, not a local viewer); use a path relative to this file instead. Fix the href or restore the target, then delete this comment. -->
Details: [Modules and App Structure](/openwiki/architecture/modules-and-app-structure.md).

## Where to read for a given task

| If you are working on... | Read |
| --- | --- |
<!-- openwiki: broken internal link [/openwiki/architecture/browsing-and-ui-flow.md] link "/openwiki/architecture/browsing-and-ui-flow.md" is root-absolute, which no real consumer resolves against the repository root (not a coding agent reading the page, not GitHub's Markdown renderer, not a local viewer); use a path relative to this file instead. Fix the href or restore the target, then delete this comment. -->
| Startup, tabs, back button, server picker, offline or ping behavior, browse path and selection | [Browsing, Login and Main UI Flow](/openwiki/architecture/browsing-and-ui-flow.md) |
<!-- openwiki: broken internal link [/openwiki/ubooquity/remote-client-and-opds.md] link "/openwiki/ubooquity/remote-client-and-opds.md" is root-absolute, which no real consumer resolves against the repository root (not a coding agent reading the page, not GitHub's Markdown renderer, not a local viewer); use a path relative to this file instead. Fix the href or restore the target, then delete this comment. -->
| A new or changed server request, OPDS parsing, link resolution, page-stream URLs, bookmark API, TLS or self-signed setting | [Remote Client and OPDS Access](/openwiki/ubooquity/remote-client-and-opds.md) |
<!-- openwiki: broken internal link [/openwiki/ubooquity/session-and-authentication.md] link "/openwiki/ubooquity/session-and-authentication.md" is root-absolute, which no real consumer resolves against the repository root (not a coding agent reading the page, not GitHub's Markdown renderer, not a local viewer); use a path relative to this file instead. Fix the href or restore the target, then delete this comment. -->
| Blank or "authentication error" pages and covers, login, cookies, session expiry | [Session and Authentication](/openwiki/ubooquity/session-and-authentication.md) |
<!-- openwiki: broken internal link [/openwiki/security/credential-storage.md] link "/openwiki/security/credential-storage.md" is root-absolute, which no real consumer resolves against the repository root (not a coding agent reading the page, not GitHub's Markdown renderer, not a local viewer); use a path relative to this file instead. Fix the href or restore the target, then delete this comment. -->
| Saved servers, passwords, keystore errors, lost server list | [Credential Storage](/openwiki/security/credential-storage.md) |
<!-- openwiki: broken internal link [/openwiki/downloads/download-pipeline.md] link "/openwiki/downloads/download-pipeline.md" is root-absolute, which no real consumer resolves against the repository root (not a coding agent reading the page, not GitHub's Markdown renderer, not a local viewer); use a path relative to this file instead. Fix the href or restore the target, then delete this comment. -->
| Downloads, the Fetch queue, notifications, partial or broken files | [Download Pipeline](/openwiki/downloads/download-pipeline.md) |
<!-- openwiki: broken internal link [/openwiki/reading/readers.md] link "/openwiki/reading/readers.md" is root-absolute, which no real consumer resolves against the repository root (not a coding agent reading the page, not GitHub's Markdown renderer, not a local viewer); use a path relative to this file instead. Fix the href or restore the target, then delete this comment. -->
| Comic, epub or PDF readers, reading position, preload, epub cache safety | [Comic, Book and PDF Readers](/openwiki/reading/readers.md) |
<!-- openwiki: broken internal link [/openwiki/operations/build-signing-and-release.md] link "/openwiki/operations/build-signing-and-release.md" is root-absolute, which no real consumer resolves against the repository root (not a coding agent reading the page, not GitHub's Markdown renderer, not a local viewer); use a path relative to this file instead. Fix the href or restore the target, then delete this comment. -->
| Building, signing, version bumps, changelog, CI, testing on an emulator | [Build, Signing and Release](/openwiki/operations/build-signing-and-release.md) |

## Fast facts

- Build with JDK 17 (`./gradlew assembleDebug`, `./gradlew test`). Release signing reads an uncommitted `keystore.properties`; without it the release APK is unsigned.
- A release raises `versionCode` and `versionName` in `app/build.gradle` and adds an entry to `app/src/main/res/raw/changelog.xml`.
- Failure is signalled across the app by `null` in a `LiveData` result, not by exceptions; handle null at every observer.
- Ubooquity 3 returns its root feed for unknown OPDS paths instead of an error, so a wrong URL fails silently. Resolve links with `resolveLink` and discover feed links instead of hard-coding paths.
- Source code and tests are authoritative; when a wiki page and the code disagree, trust the code and update the page.
