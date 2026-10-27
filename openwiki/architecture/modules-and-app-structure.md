---
type: architecture
title: Modules and App Structure
description: Gradle module layout of Kuboo3 (app, kuboo_remote, kuboo_local, epublibdroid-kotlin), how Dagger wires them, and what lives in each app package.
tags: [android, gradle, modules, dagger, architecture]
verified:
  - by: openwiki/0.7.2
    at: 2026-10-27T17:53:03.066Z
sources:
  - id: openwiki-source-ba5e180102dd55751678e7a4
    resource: repo://app/build.gradle
  - id: openwiki-source-e472a73d51c662e0b3652a93
    resource: repo://app/src/main/java/com/sethchhim/kuboo_client/di/AppComponent.kt
  - id: openwiki-source-414a4ad7a62261a37d4a756b
    resource: repo://app/src/main/java/com/sethchhim/kuboo_client/di/AppModule.kt
  - id: openwiki-source-59e3c6a3b5005d7ae50a4b16
    resource: repo://libs/kuboo_local/src/main/java/com/sethchhim/kuboo_local/KubooLocal.kt
  - id: openwiki-source-161da2adc929f45d15472c9a
    resource: repo://libs/kuboo_local/src/main/java/com/sethchhim/kuboo_local/task/Task_LocalFileParser.kt
  - id: openwiki-source-12eccab9eb2d86aae390f578
    resource: repo://settings.gradle
generated: { by: "claude-code", at: "2026-10-27T17:53:03.066Z" }
---

# Modules and App Structure

Kuboo3 is a single Android application (`io.github.sirterrific.kuboo3`, min SDK 24, target SDK 35) built from four Gradle modules declared in `settings.gradle`. The three library modules sit under `libs/` and are consumed only by `:app`.

## Modules

| Module | Role |
| --- | --- |
| `:app` | UI, Dagger graph, repositories, services, Room and preferences storage. Depends on all three libraries. |
<!-- openwiki: broken internal link [/openwiki/ubooquity/remote-client-and-opds.md] link "/openwiki/ubooquity/remote-client-and-opds.md" is root-absolute, which no real consumer resolves against the repository root (not a coding agent reading the page, not GitHub's Markdown renderer, not a local viewer); use a path relative to this file instead. Fix the href or restore the target, then delete this comment. -->
| `:kuboo_remote` | Everything that talks to an Ubooquity server: OkHttp client, session handling, OPDS parsing, bookmark API and file download. Entry point is `KubooRemote`. See [Remote Client and OPDS Access](/openwiki/ubooquity/remote-client-and-opds.md). |
| `:kuboo_local` | Reading pages out of archive files on disk. Entry point is `KubooLocal`. |
<!-- openwiki: broken internal link [/openwiki/reading/readers.md] link "/openwiki/reading/readers.md" is root-absolute, which no real consumer resolves against the repository root (not a coding agent reading the page, not GitHub's Markdown renderer, not a local viewer); use a path relative to this file instead. Fix the href or restore the target, then delete this comment. -->
| `:epublibdroid-kotlin` | Embedded epub rendering library with bundled jars. It excludes an old slf4j Android binding that would collide with slf4j-api 2.x. See [Comic, Book and PDF Readers](/openwiki/reading/readers.md). |

The libraries do not depend on `:app` or on one another; `:app` composes them.

## Local archive parsing

`KubooLocal` holds a single current `Parser`. `Task_LocalFileParser` picks the parser from the file extension: zip/cbz, rar/cbr, cbt, and 7z/cb7 map to dedicated parser classes, and anything else logs "Unsupported file type" and leaves the parser unset. Parsing failures are caught and logged rather than thrown, so callers must tolerate an empty parser. `cleanupParser` resets the path and chapter info and destroys the parser. Page streams are exposed as `LiveData` through the executors passed to `KubooLocal`.

## Dependency injection

A single `@AppScope` Dagger component (`AppComponent`) built from `AppModule` and `InjectorsModule` provides the shared objects: the Room DAO, `SharedPrefsHelper`, `AppExecutors`, utility classes, `KubooRemote`, `KubooLocal`, the notification, intent and tracking services, and every repository (browser, downloads, favorite, fetch, latest, local, log, login, pdf, reader, recent, remote). Adapters, Glide fetchers, services and workers that Android constructs themselves are given explicit `inject` methods on the component. The two library entry points are built once in `AppModule` using the app's executors, so repositories receive the same instances everywhere.

## App package layout

Under `com.sethchhim.kuboo_client`:

- `data/` holds enums, models, Glide fetchers, repositories and the `task/` classes for downloads, favorites, logs, PDF, reader and recents.
- `di/` holds the Dagger component and modules.
- `service/` holds the download notification service, intent service, tracking service and worker, and the service that reacts to the app being cleared from recents.
- `ui/` is organized by screen: `splash`, `main` (browser, downloads, home, login, settings), `reader` (comic, book, pdf), `about`, `log`, plus shared `base`, `scope` and `state`.
- `util/` holds `SharedPrefsHelper`, `CredentialCipher`, `SystemUtil`, dialog, view, file and Glide helpers, and `AppExecutors`.

<!-- openwiki: broken internal link [/openwiki/architecture/browsing-and-ui-flow.md] link "/openwiki/architecture/browsing-and-ui-flow.md" is root-absolute, which no real consumer resolves against the repository root (not a coding agent reading the page, not GitHub's Markdown renderer, not a local viewer); use a path relative to this file instead. Fix the href or restore the target, then delete this comment. -->
How the main screens use these pieces is described in [Browsing, Login and Main UI Flow](/openwiki/architecture/browsing-and-ui-flow.md).

## Extension seams

- Support for another archive format means adding a `Parser` and an extension branch in `Task_LocalFileParser`.
- A new server API call goes in `kuboo_remote` and is exposed to the app through `RemoteRepository`, which also applies the offline guard.
