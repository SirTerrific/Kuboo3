---
type: workflow
title: Download Pipeline
description: How Kuboo3 gets book files onto the device — the Fetch-based download queue for user downloads and the single-file temp-then-rename fetch used to open a book for reading — and how progress reaches notifications.
tags: [downloads, fetch, okhttp, notifications, android]
verified:
  - by: openwiki/0.7.2
    at: 2026-10-27T17:53:03.066Z
sources:
  - id: openwiki-source-5f36fe82c78bf45fd807e3da
    resource: repo://app/src/main/java/com/sethchhim/kuboo_client/data/repository/FetchRepository.kt
  - id: openwiki-source-bcbfb6759fe0bf60d931a6d1
    resource: repo://libs/kuboo_remote/src/main/java/com/sethchhim/kuboo_remote/service/remote/FetchService.kt
  - id: openwiki-source-9e9b76ca11d7b0a87983d339
    resource: repo://libs/kuboo_remote/src/main/java/com/sethchhim/kuboo_remote/task/Task_RemoteDownloadFile.kt
generated: { by: "claude-code", at: "2026-10-27T17:53:03.066Z" }
---

# Download Pipeline

Kuboo3 has two separate paths that bring a file from Ubooquity to local storage. They share the same OkHttp client and authentication, but differ in purpose, queuing and failure handling.

## Path 1: user downloads (Fetch queue)

Selecting books and choosing download ends in `FetchRepository.startDownloads`, which refuses to start when `SystemUtil.isNetworkAllowed()` is false (for example when cellular is disabled in settings) and logs a warning instead. Otherwise it delegates to `KubooRemote` and `FetchService`.

`FetchService` owns a singleton Tonyodev Fetch instance:

<!-- openwiki: broken internal link [/openwiki/ubooquity/session-and-authentication.md] link "/openwiki/ubooquity/session-and-authentication.md" is root-absolute, which no real consumer resolves against the repository root (not a coding agent reading the page, not GitHub's Markdown renderer, not a local viewer); use a path relative to this file instead. Fix the href or restore the target, then delete this comment. -->
- **Transport:** Fetch uses the app's `OkHttpClientFactory` client, so downloads share the session and TLS configuration described in [Session and Authentication](/openwiki/ubooquity/session-and-authentication.md).
- **Concurrency:** the download concurrency limit is 1, so queued books download one at a time. Progress is reported every 800 ms.
- **Namespace:** release builds use `kuboo_fetch` and debug builds use `kuboo_fetch_debug`, so the two builds do not share a queue.
- **Logging:** Fetch's own logger is routed to Timber because a stalled queue otherwise gives no reason.

For each book `createRequest` resolves the acquisition link against the server, derives the file name from the URL, and builds a request with the basic-auth header, the book's XML id as group id and the book id as tag. The enqueue action is `DO_NOT_ENQUEUE_IF_EXISTING`. Before enqueueing, any existing request for the same URL but a different file name is deleted, so a renamed file does not leave a duplicate entry.

### Progress and notifications

`FetchRepository` is the Fetch listener. It translates events into `NotificationService` calls:

- progress events show the progress notification only while the download is actually in `DOWNLOADING` status, passing the number of queued downloads;
- completion increments a completed counter and, when the queue is empty, replaces the progress notification with a completed notification;
- cancel, error and removal cancel the progress notification; pause shows a paused notification only when paused items remain;
- deletion also removes the row from `DownloadsRepository`.

<!-- openwiki: broken internal link [/openwiki/architecture/browsing-and-ui-flow.md] link "/openwiki/architecture/browsing-and-ui-flow.md" is root-absolute, which no real consumer resolves against the repository root (not a coding agent reading the page, not GitHub's Markdown renderer, not a local viewer); use a path relative to this file instead. Fix the href or restore the target, then delete this comment. -->
On Android 13 and later the notification permission is requested at startup, otherwise these notifications are hidden (see [Browsing, Login and Main UI Flow](/openwiki/architecture/browsing-and-ui-flow.md)).
## Path 2: fetch a book to open it (single file)

When a book must be read without being a saved download, the app calls `Task_RemoteDownloadFile` through `RemoteRepository.getRemoteFile`, saving into the app cache directory. This is used for epub reading, where the reader needs a whole file.

Behavior worth knowing:

- The response is always closed, because an abandoned response holds the connection open and the server logs a broken pipe.
- If a file with the target name already exists and its length equals the announced content length, it is reused without a new transfer.
- `ResponseBody.saveTo` streams the body to a temporary `kuboo_*.part` file next to the target, checks that the received length equals the announced length, and only then renames it over the real name. A cut-off transfer therefore leaves nothing under the real name, and the temp file is always deleted. Streaming straight to disk also avoids holding the whole comic in memory twice, which exhausted the heap on large files.
- Any failure, including `OutOfMemoryError`, is reported as a `null` result on the main thread rather than an exception, so callers must treat `null` as "download failed".

<!-- openwiki: broken internal link [/openwiki/ubooquity/remote-client-and-opds.md] link "/openwiki/ubooquity/remote-client-and-opds.md" is root-absolute, which no real consumer resolves against the repository root (not a coding agent reading the page, not GitHub's Markdown renderer, not a local viewer); use a path relative to this file instead. Fix the href or restore the target, then delete this comment. -->
<!-- openwiki: broken internal link [/openwiki/reading/readers.md] link "/openwiki/reading/readers.md" is root-absolute, which no real consumer resolves against the repository root (not a coding agent reading the page, not GitHub's Markdown renderer, not a local viewer); use a path relative to this file instead. Fix the href or restore the target, then delete this comment. -->
A unit test exercises these guarantees (complete body ends up under its real name; short or failed transfers leave nothing; a finished download is replaced by a newer one). See [Remote Client and OPDS Access](/openwiki/ubooquity/remote-client-and-opds.md) for the surrounding client and [Comic, Book and PDF Readers](/openwiki/reading/readers.md) for how the cached file is opened.

## Failure and ordering summary

- Queue order is Fetch's; with a concurrency limit of 1 a stuck first item blocks later ones, which is why Fetch logging is enabled.
- Network policy is checked before enqueue or retry, not while a transfer is running.
- Atomicity applies only to the single-file path; Fetch manages its own partial files for queued downloads.
