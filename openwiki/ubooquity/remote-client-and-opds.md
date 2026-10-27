---
type: architecture
title: Remote Client and OPDS Access
description: How the kuboo_remote module talks to Ubooquity 2 and 3 — task-per-request design, the shared OkHttp client, OPDS feed parsing, link resolution, page streaming through /pagereader, and the bookmark user-api.
tags: [ubooquity, opds, okhttp, networking, kuboo_remote]
verified:
  - by: openwiki/0.7.2
    at: 2026-10-27T17:53:03.066Z
sources:
  - id: openwiki-source-057395857c6829555ac7a11f
    resource: repo://libs/kuboo_remote/src/main/java/com/sethchhim/kuboo_remote/client/OkHttpClientFactory.kt
  - id: openwiki-source-094360f84aa5af6de976f9d8
    resource: repo://libs/kuboo_remote/src/main/java/com/sethchhim/kuboo_remote/KubooRemote.kt
  - id: openwiki-source-3479a79fb9a85fab2b1fd169
    resource: repo://libs/kuboo_remote/src/main/java/com/sethchhim/kuboo_remote/model/Book.kt
  - id: openwiki-source-728ca350160fe13c246fb315
    resource: repo://libs/kuboo_remote/src/main/java/com/sethchhim/kuboo_remote/task/Task_Ping.kt
  - id: openwiki-source-951a58607ee87f54094b44c6
    resource: repo://libs/kuboo_remote/src/main/java/com/sethchhim/kuboo_remote/task/Task_RemoteBookList.kt
  - id: openwiki-source-977c601de8a88ba5844cb229
    resource: repo://libs/kuboo_remote/src/main/java/com/sethchhim/kuboo_remote/task/Task_RemoteUserApiBase.kt
  - id: openwiki-source-149a9031c4a4d79ce2d242a9
    resource: repo://libs/kuboo_remote/src/main/java/com/sethchhim/kuboo_remote/task/Task_RemoteUserApiPut.kt
  - id: openwiki-source-bdb400f66580ebf52fb36436
    resource: repo://libs/kuboo_remote/src/main/java/com/sethchhim/kuboo_remote/util/UrlUtil.kt
generated: { by: "claude-code", at: "2026-10-27T17:53:03.066Z" }
---

# Remote Client and OPDS Access

<!-- openwiki: broken internal link [/openwiki/architecture/modules-and-app-structure.md] link "/openwiki/architecture/modules-and-app-structure.md" is root-absolute, which no real consumer resolves against the repository root (not a coding agent reading the page, not GitHub's Markdown renderer, not a local viewer); use a path relative to this file instead. Fix the href or restore the target, then delete this comment. -->
`kuboo_remote` is the only module that talks to an Ubooquity server. The app reaches it through `KubooRemote`, wrapped by `RemoteRepository` in `:app` (see [Modules and App Structure](/openwiki/architecture/modules-and-app-structure.md)). It supports Ubooquity 3 and still works with Ubooquity 2; the server address the user enters decides the OPDS root (`/opds/` for version 3, `/opds-comics/` or `/opds-books/` for version 2).

## Task-per-request design

`KubooRemote` exposes one method per operation and each returns a `LiveData`. Each method constructs a `Task_*` object whose `init` block schedules the work on the injected `networkIO` executor and posts the result on the `mainThread` executor. There is no coroutine or callback layer: a task is created, runs once and its `LiveData` is observed by the caller.

Common conventions across tasks:

- Failure is reported as `null` (or `false` for bookmark writes) on the main thread, not as an exception, so every observer must handle a null result. Timeouts, malformed URLs and unexpected errors all collapse to null.
- A cancelled call (`"Canceled"` or `"Socket closed"`) is treated as intentional and reports nothing from the book-list task. The ping task is the exception: it reports failure on cancel so a loading spinner never waits for an answer that will not come, since tab reselection cancels pings routinely.
- Feed requests use `CacheControl.FORCE_NETWORK`, so lists and pings always reflect the live server even though the client has a disk cache.
- Requests are tagged with the task class name so `cancelAllByTag` can abort them in bulk.

<!-- openwiki: broken internal link [/openwiki/downloads/download-pipeline.md] link "/openwiki/downloads/download-pipeline.md" is root-absolute, which no real consumer resolves against the repository root (not a coding agent reading the page, not GitHub's Markdown renderer, not a local viewer); use a path relative to this file instead. Fix the href or restore the target, then delete this comment. -->
Operations include ping, book lists (browse, search, latest), pagination, first book, item count, neighbors and series neighbors (for next-book navigation), file fetch, bookmark get and put, and image-width probing. Download queueing lives in the same module; see [Download Pipeline](/openwiki/downloads/download-pipeline.md).

## Shared OkHttp client

`OkHttpClientFactory` builds the single client used by everything, including the Fetch downloader:

- HTTP/1.1 only, configurable connect and read timeouts, and a disk cache under the app cache directory.
<!-- openwiki: broken internal link [/openwiki/ubooquity/session-and-authentication.md] link "/openwiki/ubooquity/session-and-authentication.md" is root-absolute, which no real consumer resolves against the repository root (not a coding agent reading the page, not GitHub's Markdown renderer, not a local viewer); use a path relative to this file instead. Fix the href or restore the target, then delete this comment. -->
- A per-host-and-port cookie jar and `UbooquitySessionInterceptor`, which provide the session cookie that Ubooquity 3's page endpoint requires. Details are in [Session and Authentication](/openwiki/ubooquity/session-and-authentication.md).
- A handshake interceptor that records TLS information for the app's HTTPS indicator.
- An optional trust-everything mode: when the self-signed-certificate setting is on, certificate and hostname checks are disabled entirely, otherwise the platform hostname verifier applies. The client is rebuilt whenever that setting changes, because the socket factory cannot be altered after construction. This is a deliberate user opt-in for home servers, and it removes protection against interception while enabled.
- The factory used to subclass `OkHttpClient`; that is not allowed from OkHttp 4, so it now uses the builder.

## Link resolution

OPDS hrefs and app-built paths are resolved against the configured server with standard `URL` resolution (`resolveLink`). Ubooquity 3 emits absolute paths from the server root (such as `/opds/comics/download/4/x.cbz`), which must not be appended to a configured suffix like `/opds-comics/`, or the server silently answers with its root navigation feed instead of an error. Relative paths built by the app (`all?groupByFolder=true`, `?latest=true`) resolve against the configured address. If resolution throws, the code falls back to plain concatenation and logs.

<!-- openwiki: broken internal link [/openwiki/architecture/browsing-and-ui-flow.md] link "/openwiki/architecture/browsing-and-ui-flow.md" is root-absolute, which no real consumer resolves against the repository root (not a coding agent reading the page, not GitHub's Markdown renderer, not a local viewer); use a path relative to this file instead. Fix the href or restore the target, then delete this comment. -->
This "wrong path returns the root feed" behavior is a recurring hazard: the app cannot rely on errors to discover a wrong guess, which is why the latest-feed link is discovered from the root feed (see [Browsing, Login and Main UI Flow](/openwiki/architecture/browsing-and-ui-flow.md)).

## Page streaming

Comics and PDFs can be read page by page without downloading. The OPDS feed carries a page-stream link per book (`linkPse`), and `Book.getPse` builds each page URL from it.

- For Ubooquity 2 the feed's template is used with the page number and maximum width substituted.
- For Ubooquity 3 the advertised `/opds/comicreader/{id}` address answers with the catalogue feed instead of an image, which produced blank pages. `getPse` detects that shape and rewrites it to `/pagereader/{id}?page={n}&width={w}`, the address Ubooquity's own web reader uses. Only that shape is rewritten; a version 2 link passes through unchanged.
- Covers use page 0 of the stream whenever the feed offers a stream at all, not only for comic file types, which also gives PDFs a real cover instead of the small thumbnail.

<!-- openwiki: broken internal link [/openwiki/reading/readers.md] link "/openwiki/reading/readers.md" is root-absolute, which no real consumer resolves against the repository root (not a coding agent reading the page, not GitHub's Markdown renderer, not a local viewer); use a path relative to this file instead. Fix the href or restore the target, then delete this comment. -->
If a stream still fails, the reader falls back to downloading the file (see [Comic, Book and PDF Readers](/openwiki/reading/readers.md)).

## Bookmarks (user-api)

Reading position is read and written at `/user-api/bookmark?isBook={true|false}&docId={id}`. Ubooquity 3 expects the position as a plain-text request body: an integer page for comics, or `spineIndex#percentage` for epubs. The Ubooquity 2 JSON body is rejected, and a form content type makes the servlet consume the body before the handler reads it, so the content type must be `text/plain`. A bookmark write that receives a 401 signs in again and retries once. The finished flag is no longer sent to the server and stays local. Marking many books finished goes through a separate batch update task.

## Where to change things

- A new server call is a new `Task_*` class plus a `KubooRemote` method and, in the app, a `RemoteRepository` wrapper that applies the offline guard.
- Link shapes and feed quirks are covered by the OPDS handler tests in the module; add a case there when a server version behaves differently.
