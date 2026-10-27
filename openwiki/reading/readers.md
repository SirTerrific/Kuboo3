---
type: architecture
title: Comic, Book and PDF Readers
description: How the comic, epub and PDF reader activities are built on a shared base, how a book is preloaded before opening, how reading position is saved locally and to Ubooquity, and how the epub library guards its cache folder.
tags: [reader, epub, comic, pdf, bookmark, android]
verified:
  - by: openwiki/0.7.2
    at: 2026-10-27T17:53:03.066Z
sources:
  - id: openwiki-source-0956a14fc7d941094987e821
    resource: repo://app/src/main/java/com/sethchhim/kuboo_client/ui/base/BaseActivityImpl2_Read.kt
  - id: openwiki-source-2c3f68d635b9d77da63569df
    resource: repo://app/src/main/java/com/sethchhim/kuboo_client/ui/reader/base/ReaderBaseActivityImpl5_Bookmark.kt
  - id: openwiki-source-4efb36725fe433bcdf0cc711
    resource: repo://app/src/main/java/com/sethchhim/kuboo_client/ui/reader/book/ReaderEpubActivityImpl3_Content.kt
  - id: openwiki-source-3b41a19d758c762c004aecba
    resource: repo://libs/epublibdroid-kotlin/src/main/java/com/sethchhim/epublibdroid_kotlin/EpubReaderViewImpl1_Content.kt
generated: { by: "claude-code", at: "2026-10-27T17:53:03.066Z" }
---

# Comic, Book and PDF Readers

Reading is split into three activity families under `ui/reader`: comic (`ReaderComicActivity` with single- and dual-page fragments), book (`ReaderEpubActivity`, backed by the `epublibdroid-kotlin` module) and PDF (`ReaderPdfActivity`). All extend `ReaderBaseActivity`, a layered chain of classes (view, preview, dialog, overlay, content, bookmark, neighbors, hardware keys) so behavior shared by all formats lives in one place. Portrait and landscape variants are thin subclasses.

## Opening a book: preload

Before a reader starts, `BaseActivityImpl2_Read.startPreload` shows a loading dialog and branches on the book's source:

- **Downloaded book:** the reader starts immediately from the file on disk.
<!-- openwiki: broken internal link [/openwiki/ubooquity/remote-client-and-opds.md] link "/openwiki/ubooquity/remote-client-and-opds.md" is root-absolute, which no real consumer resolves against the repository root (not a coding agent reading the page, not GitHub's Markdown renderer, not a local viewer); use a path relative to this file instead. Fix the href or restore the target, then delete this comment. -->
- **Remote comic:** it first tries to preload page images through Glide. If that fails, it falls back to fetching the whole file and reading it locally. This fallback exists because Ubooquity 3 advertises a page-stream link that it does not actually serve; see [Remote Client and OPDS Access](/openwiki/ubooquity/remote-client-and-opds.md).
- **Remote book (epub):** the file is fetched into the app cache directory through `Task_RemoteDownloadFile`, the cached path is stored on the book, and the reader starts. A `null` result shows a "failed to load image assets" toast. If the user cancelled the loading dialog, the success path does nothing.

<!-- openwiki: broken internal link [/openwiki/downloads/download-pipeline.md] link "/openwiki/downloads/download-pipeline.md" is root-absolute, which no real consumer resolves against the repository root (not a coding agent reading the page, not GitHub's Markdown renderer, not a local viewer); use a path relative to this file instead. Fix the href or restore the target, then delete this comment. -->
Because setting `filePath` is what switches a reader to local mode, a comic that fell back to a file download is read exactly like a downloaded comic. The temp-file and rename behavior of that fetch is described in [Download Pipeline](/openwiki/downloads/download-pipeline.md).

## Reading position

Each format stores position differently, and all of them funnel through `updateBookmark` in `ReaderBaseActivityImpl5_Bookmark`:

- **Comic:** the current page index, translated through `getReaderTrueIndexAt` before it is stored.
- **PDF:** the page position.
- **Epub:** the string `chapter#progress`, where progress is the midpoint of the visible range. This matches the format Ubooquity 3's bookmark API expects (`spineIndex#percentage`). Parsing is tolerant: a bookmark without `#` means chapter 0, progress 0.

`updateBookmark` then branches on whether the book is a saved download. A download updates its local database row; anything else is added to Recents and sent to the server through `putRemoteUserApi`. Finishing a book marks it finished, and moving to the next book in the series also removes the finished item's Fetch download.

## Epub reader specifics

- **Chapter-at-a-time web view.** The epub view loads one chapter into a web view and intercepts links. An internal link jumps to that chapter; any other link is handed to a browser intent, with a toast if no app can open it.
- **Restoring state.** On open the reader applies saved appearance settings (colors, font, line height, margin, zoom), then loads the saved chapter and progress. The library clamps an out-of-range chapter to the last chapter and an invalid progress to 0.
- **Missing file.** If the cached file is gone, the reader shows "File not found!" and finishes.
- **Cache-folder confinement.** The epub library extracts resources to a temporary directory. Resource paths come from inside the epub, so `resolveInside` resolves each one to its canonical path and returns null unless it stays strictly inside the extraction root. A path such as `../../shared_prefs/x.xml` or a sibling folder with a shared name prefix is skipped. Unit tests in the library cover traversal and prefix-collision cases.
- **Series continuation.** At the end of a book the reader offers the next book unless the current book is banned from recents or no next book exists, in which case it shows an end-of-series prompt.

## Where to change things

- A new format-agnostic reader behavior belongs in the `ReaderBaseActivity` chain.
- Bookmark encoding changes must stay consistent with the server API and with `getChapterFromEpubBookmark` and `getProgressFromEpubBookmark`.
<!-- openwiki: broken internal link [/openwiki/architecture/modules-and-app-structure.md] link "/openwiki/architecture/modules-and-app-structure.md" is root-absolute, which no real consumer resolves against the repository root (not a coding agent reading the page, not GitHub's Markdown renderer, not a local viewer); use a path relative to this file instead. Fix the href or restore the target, then delete this comment. -->
- The overall module boundaries are in [Modules and App Structure](/openwiki/architecture/modules-and-app-structure.md).
