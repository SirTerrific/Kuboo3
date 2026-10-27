---
type: architecture
title: Browsing, Login and Main UI Flow
description: How Kuboo3 starts (splash preload), picks the active server login, pings it, and shows the Home, Browse, Downloads and Settings tabs, with the in-memory repositories that back browsing.
tags: [android, ui, navigation, login, browsing, repository]
verified:
  - by: openwiki/0.7.2
    at: 2026-10-27T17:53:03.066Z
sources:
  - id: openwiki-source-acf70ca72206b77e66cdb01f
    resource: repo://app/src/main/java/com/sethchhim/kuboo_client/data/repository/BrowserRepository.kt
  - id: openwiki-source-eecc07354219bc23ba224d87
    resource: repo://app/src/main/java/com/sethchhim/kuboo_client/data/repository/LoginRepository.kt
  - id: openwiki-source-3916a1b8e7f786bb8475bba6
    resource: repo://app/src/main/java/com/sethchhim/kuboo_client/data/repository/RemoteRepository.kt
  - id: openwiki-source-ff4af4086d8cba3620c63086
    resource: repo://app/src/main/java/com/sethchhim/kuboo_client/ui/main/MainActivity.kt
  - id: openwiki-source-c35ea1c21c90279abbd9c339
    resource: repo://app/src/main/java/com/sethchhim/kuboo_client/ui/main/MainActivityImpl1_Content.kt
  - id: openwiki-source-669780d08b1303a2e7c5de6d
    resource: repo://app/src/main/java/com/sethchhim/kuboo_client/ui/splash/SplashActivity.kt
generated: { by: "claude-code", at: "2026-10-27T17:53:03.066Z" }
---

# Browsing, Login and Main UI Flow

<!-- openwiki: broken internal link [/openwiki/ubooquity/remote-client-and-opds.md] link "/openwiki/ubooquity/remote-client-and-opds.md" is root-absolute, which no real consumer resolves against the repository root (not a coding agent reading the page, not GitHub's Markdown renderer, not a local viewer); use a path relative to this file instead. Fix the href or restore the target, then delete this comment. -->
<!-- openwiki: broken internal link [/openwiki/architecture/modules-and-app-structure.md] link "/openwiki/architecture/modules-and-app-structure.md" is root-absolute, which no real consumer resolves against the repository root (not a coding agent reading the page, not GitHub's Markdown renderer, not a local viewer); use a path relative to this file instead. Fix the href or restore the target, then delete this comment. -->
This page covers the app-side flow from process start to a visible tab: the splash preload, the active server login, the connectivity ping that gates the Home and Browse tabs, bottom navigation and back handling, and the in-memory repositories that hold browsing state. Network calls themselves live in `kuboo_remote` (see [Remote Client and OPDS Access](/openwiki/ubooquity/remote-client-and-opds.md)); the module split is described in [Modules and App Structure](/openwiki/architecture/modules-and-app-structure.md).

## Startup: splash preload

`SplashActivity` runs a small list of preload tasks (timber init, debug servers, favorites) in parallel and counts completions. When every task has reported back through `onPreloadTaskFinished`, it starts `MainActivity` and finishes itself. Two intent extras, a download-fragment request and a remote-browser request, are copied onto the `MainActivity` intent so that notification taps and series shortcuts survive the hop.

## Main activity

`MainActivity` is built in layers (`MainActivityImpl0_View`, `Impl1_Content`, `Impl2_Selection`) over a single `MainViewModel`.

- **Create:** it wires the bottom navigation, asks for `POST_NOTIFICATIONS` on Android 13+ (otherwise download notifications are hidden), shows the changelog on the first run of a new version, and starts `OnClearFromRecentService`.
- **Post-create:** it shows the loading state, loads the last accessed login as the active login, then handles any intent request. Without a request, the user setting `START_TAB` picks Home, Browse (1) or Downloads (2).
- **Intent requests:** a download request selects Downloads; a remote-browser request opens a series browser from a `Book` payload and shows an error toast if the payload is missing. The extras are removed after use so they do not replay.

## Active login and the ping gate

<!-- openwiki: broken internal link [/openwiki/security/credential-storage.md] link "/openwiki/security/credential-storage.md" is root-absolute, which no real consumer resolves against the repository root (not a coding agent reading the page, not GitHub's Markdown renderer, not a local viewer); use a path relative to this file instead. Fix the href or restore the target, then delete this comment. -->
The active login is a `LiveData<Login>` owned by `LoginRepository`. Setting it stamps the access time, adds the login to the saved list if it is new, and persists the server list through `SharedPrefsHelper` (see [Credential Storage](/openwiki/security/credential-storage.md)). Saved logins are kept sorted by most recently accessed.

When the active login changes, `MainActivity` clears the browsing path and branches:

- Empty or null login: if no servers are saved it shows a "no server detected" disconnected state; otherwise it opens the login browser so a server can be chosen.
- Valid login: it starts periodic tracking.

Home and Browse do not load content directly. Selecting either tab cancels outstanding pings, shows the loading state, pings the active server, and only on success switches to the connected state and shows the fragment. On failure the disconnected state is shown only if that tab is still the selected one, so a slow failure from an earlier tab does not overwrite the current screen. Downloads and Settings need no server and open immediately. Reselecting a tab resets or scrolls to top when it is already visible, and otherwise repeats the normal selection flow.

## Back handling

`onBackPressed` is fully custom and never calls super. Latest, Recent, Search and Series browsers return to Home; the remote browser pops its own path level; login edit returns to the login browser, which returns to Settings; advanced settings return to Settings. On a root tab, Home requests app exit and the other tabs return to Home.

## Repositories behind browsing

- **`RemoteRepository`** wraps `KubooRemote` and refuses network work when `SystemUtil.isNetworkAllowed()` is false, returning a `LiveData` that is set to null after 50 ms so callers observe a failure rather than hanging.
- **Latest feed discovery:** the latest-books feed has no stable path across Ubooquity versions, and Ubooquity 3 answers unknown OPDS paths with its root feed instead of an error. `getLatestList` therefore reads the root feed, uses the first link containing `latest=true`, and falls back to the legacy path constant.
- **`BrowserRepository`** keeps the content list (folders versus media, optionally forced to list layout), a breadcrumb path stack, saved `RecyclerView` scroll state keyed by `linkSubsection`, and the multi-selection list. Path entries use their stack position as the stable id, because Ubooquity 3 navigation ids are non-numeric and would all parse to 0, which crashes `RecyclerView` with duplicate stable ids. Adding a path while not at the top of the stack trims the forward entries first. Selecting a book resets its current page to 0.

## Operational notes

- All of this state is in memory except the saved server list and last-accessed login; process death returns the user to the start tab with an empty path.
- Navigation guards rely on observers being re-registered per ping; changing tab quickly is safe because pings are cancelled first.
