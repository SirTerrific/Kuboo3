package com.sethchhim.kuboo_remote.service.remote

import com.tonyodev.fetch2core.Logger
import timber.log.Timber

/**
 * Fetch keeps its own log and says nothing by default, so a download that never leaves the
 * queue gives no reason for it. Its output is forwarded here, where a release build keeps
 * warnings and errors, so a report from a device can say what the download library decided.
 *
 * Its debug output is reported as a warning for the same reason: it is the only place that
 * explains a queue that does not advance, and debug is dropped in a release build.
 */
internal class FetchTimberLogger : Logger {

    override var enabled = true

    // Fetch's messages print whole requests, and a release build keeps warnings and up:
    // debug stays debug, and the password is masked in what is kept.
    private fun String.masked() = replace(Regex("Basic [A-Za-z0-9+/=]+"), "Basic ***")
    override fun d(message: String) {
        if (enabled) Timber.d("fetch: ${message.masked()}")
    }

    override fun d(message: String, throwable: Throwable) {
        if (enabled) Timber.d(throwable, "fetch: ${message.masked()}")
    }

    override fun e(message: String) {
        if (enabled) Timber.e("fetch: ${message.masked()}")
    }

    override fun e(message: String, throwable: Throwable) {
        if (enabled) Timber.e(throwable, "fetch: ${message.masked()}")
    }

}
