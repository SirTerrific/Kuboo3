package com.sethchhim.kuboo_remote.service.remote

import androidx.lifecycle.MutableLiveData
import android.content.Context
import com.sethchhim.kuboo_remote.BuildConfig
import com.sethchhim.kuboo_remote.client.OkHttpClientFactory
import com.sethchhim.kuboo_remote.model.Book
import com.sethchhim.kuboo_remote.model.Login
import com.sethchhim.kuboo_remote.util.Authentication
import com.sethchhim.kuboo_remote.util.resolveLink
import com.tonyodev.fetch2.*
import com.tonyodev.fetch2core.Func
import com.tonyodev.fetch2okhttp.OkHttpDownloader
import timber.log.Timber
import java.io.File
import java.net.URL
import java.util.concurrent.Executor


class FetchService(val context: Context, okHttpClientFactory: OkHttpClientFactory, val mainThread: Executor) {

    private val CONCURRENT_LIMIT = 1
    private val NAMESPACE = "kuboo_fetch"
    private val NAMESPACE_DEBUG = "kuboo_fetch_debug"
    private val REPORTING_INTERVAL = 800L

    private val fetchConfiguration = FetchConfiguration.Builder(ReceiverFlagContext(context))
            .setHttpDownloader(OkHttpDownloader(okHttpClientFactory.client()))
            .setDownloadConcurrentLimit(CONCURRENT_LIMIT)
            .setProgressReportingInterval(REPORTING_INTERVAL)
            .setNamespace(if (BuildConfig.DEBUG) NAMESPACE_DEBUG else NAMESPACE)
            // Fetch says nothing by default, so a download stuck in the queue gave no reason
            // for it. Its own log is the only place that explains why the queue does not
            // advance.
            .enableLogging(true)
            .setLogger(FetchTimberLogger())
            .build()

    private val fetch = Fetch.getInstance(fetchConfiguration)

    private fun onRequestQueueFail(error: Error) {
        Timber.d("onRequestQueueFail $error")
    }

    private fun onRequestQueueSuccess(request: Request) {
        Timber.d("onRequestQueueSuccess $request")
    }


    /**
     * Enqueues each book and sets its filePath to the file the download really goes to.
     * A url already downloaded under [savePath] keeps its file, so older downloads are not fetched again.
     */
    internal fun download(login: Login, downloadList: List<Book>, savePath: String, onResolved: (List<Book>) -> Unit) {
        fetch.getDownloads(Func { existing ->
            downloadList.forEach { book ->
                val url = book.getAcquisitionUrl()
                val sameUrl = existing.filter { it.url == url }
                val kept = sameUrl.firstOrNull { it.file.startsWith(savePath + File.separator) }?.file
                book.filePath = kept ?: book.getDownloadPath(savePath)
                // the save location changed: drop the copy in the old one
                sameUrl.filter { it.file != book.filePath }.forEach { delete(it) }
                val request = createRequest(login, book, url)
                fetch.enqueue(request, Func { r -> onRequestQueueSuccess(r) }, Func { e -> onRequestQueueFail(e) })
            }
            onResolved(downloadList)
        })
    }

    private fun createRequest(login: Login, book: Book, url: String): Request {
        return Request(url, book.filePath).apply {
            enqueueAction = EnqueueAction.DO_NOT_ENQUEUE_IF_EXISTING
            addHeader(Authentication.getAuthorizationHeaderName(), Authentication.getAuthorizationHeaderValue(login))
            this.groupId = book.getXmlId()
            this.tag = "${book.id}"
        }
    }

    internal fun addListener(listener: FetchListener) = fetch.addListener(listener)

    internal fun resume(download: Download) = fetch.resume(download.id)

    // Fetch's own callback rather than LiveData: the notification buttons call these off the main thread.
    internal fun resumeAll() {
        fetch.getDownloads(Func { result ->
            result.forEach { download ->
                when (download.status) {
                    Status.PAUSED -> fetch.resume(download.id)
                    Status.CANCELLED, Status.FAILED -> fetch.retry(download.id)
                    else -> {}
                }
            }
        })
    }


    internal fun retry(download: Download) = fetch.retry(download.id)

    internal fun cancel(download: Download) = fetch.cancel(download.id)

    internal fun cancelAll() = fetch.cancelAll()

    internal fun pauseAll() {
        fetch.getDownloads(Func { result -> result.forEach { fetch.pause(it.id) } })
    }

    internal fun remove(download: Download) = fetch.remove(download.id)

    internal fun pause(download: Download) = fetch.pause(download.id)

    internal fun pauseGroup(group: Int) = fetch.pauseGroup(group)

    internal fun delete(download: Download) = fetch.delete(download.id)

    internal fun delete(book: Book) = fetch.getDownloads(Func { result ->
        result.forEach {
            val isMatchUrl = it.url == book.getAcquisitionUrl()
            if (isMatchUrl) delete(it)
        }
    })

    /** A folder id is only unique on its own server, so deleting a series also matches the server. */
    internal fun deleteSeries(group: Int, url: String, keepTag: String? = null) {
        fetch.getDownloads(Func { result ->
            result.filter { it.group == group && isSameAuthority(it.url, url) && (keepTag == null || it.tag != keepTag) }
                    .forEach { delete(it) }
        })
    }
    private fun isSameAuthority(first: String, second: String) = try {
        URL(first).authority.equals(URL(second).authority, ignoreCase = true)
    } catch (e: Exception) {
        false
    }

    internal fun deleteNotInList(doNotDeleteList: MutableList<Book>) {
        fetch.getDownloads(Func { fetchDownloads ->
            fetchDownloads
                    .groupBy { it.group }
                    .forEach { entry ->
                        entry.value.forEach { download ->
                            val isDoNotDeleteListValid = doNotDeleteList[0].getXmlId() == entry.key
                                    && isSameAuthority(download.url, doNotDeleteList[0].getAcquisitionUrl())
                            val isContains = doNotDeleteList.any { it.getAcquisitionUrl() == download.url }
                            if (isDoNotDeleteListValid && !isContains) {
                                delete(download)
                            }
                        }
                    }
        })
    }

    internal fun removeListener(fetchListener: FetchListener) = fetch.removeListener(fetchListener)

    internal fun isQueueEmpty(liveData: MutableLiveData<Boolean>) {
        getDownloads().observeForever { result ->
            var listCount = 0
            result?.forEach {
                val isQueued = it.status == Status.QUEUED
                val isDownloading = it.status == Status.DOWNLOADING
                if (isQueued || isDownloading) listCount += 1
            }
            mainThread.execute { liveData.value = listCount == 0 }
        }
    }

    internal fun isPauseEmpty(liveData: MutableLiveData<Boolean>) {
        getDownloads().observeForever { result ->
            var listCount = 0
            result?.forEach {
                val isQueued = it.status == Status.QUEUED
                val isDownloading = it.status == Status.DOWNLOADING
                val isPaused = it.status == Status.PAUSED
                if (isQueued || isDownloading || isPaused) listCount += 1
            }
            mainThread.execute { liveData.value = listCount == 0 }
        }
    }

    fun getDownload(book: Book): MutableLiveData<Download> {
        val liveData = MutableLiveData<Download>()
        fetch.getDownloads(Func { result ->
            result.forEach {
                val isMatch = book.getAcquisitionUrl() == it.url
                if (isMatch) {
                    liveData.value = it
                    return@forEach
                }
            }
        })
        return liveData
    }

    fun getDownload(download: Download): MutableLiveData<Download> {
        val liveData = MutableLiveData<Download>()
        fetch.getDownloads(Func { result ->
            result.forEach {
                val isMatchId = it.id == download.id
                if (isMatchId) {
                    liveData.value = it
                    return@forEach
                }
            }
        })
        return liveData
    }

    fun getDownloads(): MutableLiveData<List<Download>> {
        val liveData = MutableLiveData<List<Download>>()
        fetch.getDownloads(Func { result -> liveData.value = result })
        return liveData
    }

}