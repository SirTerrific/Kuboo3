package com.sethchhim.kuboo_remote

import androidx.lifecycle.MutableLiveData
import android.content.Context
import android.net.Uri
import com.sethchhim.kuboo_remote.client.OkHttpClientFactory
import com.sethchhim.kuboo_remote.client.OkHttpHelper
import com.sethchhim.kuboo_remote.util.setFinishedMark
import okhttp3.CacheControl
import org.apache.commons.io.input.BoundedInputStream
import timber.log.Timber
import com.sethchhim.kuboo_remote.model.Book
import com.sethchhim.kuboo_remote.model.Login
import com.sethchhim.kuboo_remote.service.remote.FetchService
import com.sethchhim.kuboo_remote.task.*
import com.tonyodev.fetch2.Download
import com.tonyodev.fetch2.FetchListener
import java.io.File
import java.util.concurrent.Executor

class KubooRemote(context: Context, val networkIO: Executor, val mainThread: Executor) {

    private val okHttpClientFactory = OkHttpClientFactory(context)

    internal val okHttpHelper = OkHttpHelper(okHttpClientFactory)
    private val fetchService = FetchService(context, okHttpClientFactory, mainThread)

    fun getOkHttpClient() = okHttpClientFactory.client()

    fun getOkHttpHelper() = okHttpHelper

    fun pingServer(login: Login, stringUrl: String) = Task_Ping(this, login, stringUrl).liveData

    fun getListByUrl(login: Login, stringUrl: String) =
            request(login, stringUrl, "Task_RemoteBookList", CacheControl.FORCE_NETWORK, silentWhenCancelled = true) {
                okHttpHelper.parseService.parseOpds(login, it) as List<Book>
            }

    fun getPaginationByBook(login: Login, stringUrl: String) =
            request(login, stringUrl, "Task_RemotePagination", maxBytes = 8 * 1024) { okHttpHelper.parseService.parsePagination(it) }

    fun getFirstByBook(login: Login, book: Book, stringUrl: String) =
            request(login, stringUrl, "FirstBook.${book.id}", maxBytes = 50 * 1024) {
                okHttpHelper.parseService.parseOpds(login, it, 1).firstOrNull()
            }

    fun getItemCountByBook(login: Login, stringUrl: String) =
            request(login, stringUrl, "ItemCount", maxBytes = 4 * 1024) { okHttpHelper.parseService.parseItemCount(it) }

    fun getListByQuery(login: Login, stringQuery: String) =
            request(login, login.server + "?search=true&searchstring=" + Uri.encode(stringQuery), "Search") {
                okHttpHelper.parseService.parseOpds(login, it) as List<Book>
            }

    fun getNeighbors(login: Login, book: Book, stringUrl: String) =
            request(login, stringUrl, "Neighbors") { okHttpHelper.parseService.parseNeighbor(login, book, it) }

    fun getNeighborsNextPage(login: Login, book: Book, stringUrl: String) =
            request(login, stringUrl, "NeighborsNextPage") { okHttpHelper.parseService.parseNeighborNextPage(login, book, it) }

    fun getSeriesNeighborsRemote(login: Login, book: Book, stringUrl: String, seriesLimit: Int) =
            request(login, stringUrl, "SeriesNeighbors", CacheControl.FORCE_NETWORK) {
                okHttpHelper.parseService.parseSeriesNeighbors(login, book, it, seriesLimit) as List<Book>?
            }

    fun getSeriesNeighborsNextPageRemote(login: Login, stringUrl: String, seriesLimit: Int) =
            request(login, stringUrl, "SeriesNeighborsNextPage", CacheControl.FORCE_NETWORK) {
                okHttpHelper.parseService.parseSeriesNeighborsNextPage(login, it, seriesLimit) as List<Book>?
            }

    fun getFile(login: Login, stringUrl: String, saveDir: File) = Task_RemoteDownloadFile(this, login, stringUrl, saveDir).liveData

    fun getTlsCipherSuite() = Task_RemoteTlsCipherSuite(okHttpHelper).getTlsCipherSuite()

    fun isConnectedEncrypted() = Task_RemoteIsConnectionEncrypted(okHttpHelper).isConnectionEncrypted()

    fun cancel(download: Download) = fetchService.cancel(download)

    fun addFetchListener(fetchListener: FetchListener) = fetchService.addListener(fetchListener)

    fun removeFetchListener(fetchListener: FetchListener) = fetchService.removeListener(fetchListener)

    fun resume(download: Download) = fetchService.resume(download)

    fun retry(download: Download) = fetchService.retry(download)

    fun resumeAll() = fetchService.resumeAll()

    fun pauseAll() = fetchService.pauseAll()

    fun cancelAll() = fetchService.cancelAll()

    fun isPauseEmpty(liveData: MutableLiveData<Boolean>) = fetchService.isPauseEmpty(liveData)

    fun isQueueEmpty(liveData: MutableLiveData<Boolean>) = fetchService.isQueueEmpty(liveData)

    fun remove(download: Download) = fetchService.remove(download)

    fun pause(download: Download) = fetchService.pause(download)

    fun pauseGroup(group: Int) = fetchService.pauseGroup(group)

    fun delete(download: Download) = fetchService.delete(download)

    fun deleteSeries(book: Book, keepBook: Boolean) =
            fetchService.deleteSeries(book.getXmlId(), book.getAcquisitionUrl(), if (keepBook) "${book.id}" else null)

    fun getRemoteUserApi(login: Login, book: Book) = Task_RemoteUserApiGet(this, login, book).liveData

    fun putRemoteUserApi(login: Login, book: Book) = Task_RemoteUserApiPut(this, login, book).liveData

    fun cancelAllByTag(tag: String) = okHttpHelper.cancelAllByTag(tag)

    fun addFinishedToRemoteUserApi(login: Login, book: Book) = putRemoteUserApi(login, book.apply { isFinished = true })

    fun removeFinishedFromRemoteUserApi(login: Login, book: Book) = putRemoteUserApi(login, book.apply { isFinished = false })

    fun addFinishedToRemoteUserApi(login: Login, list: List<Book>) = markList(login, list, true)

    fun removeFinishedFromRemoteUserApi(login: Login, list: List<Book>) = markList(login, list, false)

    private fun markList(login: Login, list: List<Book>, finished: Boolean): MutableLiveData<Boolean> {
        val sendable = list.filter { it.setFinishedMark(finished) }
        return Task_RemoteUserApiUpdate(this, login, sendable).liveData
    }

    fun isImageWide(loginItem: Login, stringUrl: String) = Task_RemoteIsImageWide(this, loginItem, stringUrl).liveData

    fun getFetchDownload(book: Book) = fetchService.getDownload(book)

    fun getFetchDownload(download: Download) = fetchService.getDownload(download)

    fun getFetchDownloads() = fetchService.getDownloads()

    fun startDownloads(login: Login, list: List<Book>, savePath: String, onResolved: (List<Book>) -> Unit) =
            fetchService.download(login, list, savePath, onResolved)

    fun deleteDownload(book: Book) = fetchService.delete(book)

    fun deleteDownload(download: Download) = fetchService.delete(download)

    fun deleteFetchDownloadsNotInList(doNotDeleteList: MutableList<Book>) = fetchService.deleteNotInList(doNotDeleteList)

    /** GET [stringUrl], parse the body off the main thread, post the result or null on any failure. */
    private fun <T> request(login: Login, stringUrl: String, tag: String, cacheControl: CacheControl? = null,
                            maxBytes: Long? = null, silentWhenCancelled: Boolean = false, parse: (String) -> T?): MutableLiveData<T?> {
        val liveData = MutableLiveData<T?>()
        networkIO.execute {
            val result: T? = try {
                okHttpHelper.getCall(login, stringUrl, tag, cacheControl).execute().use { response ->
                    val body = response.body
                    if (!response.isSuccessful || body == null) null
                    else {
                        val stream = maxBytes?.let { BoundedInputStream(body.byteStream(), it) } ?: body.byteStream()
                        parse(stream.bufferedReader().readText())
                    }
                }
            } catch (e: Exception) {
                if (silentWhenCancelled && (e.message == "Canceled" || e.message == "Socket closed")) return@execute
                Timber.d("message[${e.message}] url[$stringUrl]")
                null
            }
            mainThread.execute { liveData.value = result }
        }
        return liveData
    }

}
