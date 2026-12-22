package com.sethchhim.kuboo_remote.util

import com.sethchhim.kuboo_remote.model.Book

/**
 * Sets the position the server should store for a book marked read or unread. Ubooquity 3 has no
 * read flag, only the position. False when there is no position to send: the last page of an epub,
 * or of a book of unknown length, is not known.
 */
internal fun Book.setFinishedMark(finished: Boolean): Boolean {
    isFinished = finished
    if (isEpub()) {
        if (finished) return false
        bookMark = "0#0.0"
    } else if (finished) {
        if (totalPages <= 0) return false
        currentPage = totalPages - 1
    } else {
        currentPage = 0
    }
    return true
}

/** The server's plain bookmark: a page number for a comic, "spineIndex#percentage" for an epub. */
internal fun Book.applyServerMark(mark: String) {
    if (isEpub()) bookMark = mark
    else mark.substringBefore("#").toIntOrNull()?.let { currentPage = it }
}
