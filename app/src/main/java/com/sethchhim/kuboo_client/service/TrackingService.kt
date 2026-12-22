package com.sethchhim.kuboo_client.service

import androidx.work.*
import com.sethchhim.kuboo_client.BaseApplication
import com.sethchhim.kuboo_client.BuildConfig
import com.sethchhim.kuboo_client.Constants.KEY_LOGIN_SERVER
import com.sethchhim.kuboo_client.Constants.KEY_LOGIN_USERNAME
import com.sethchhim.kuboo_client.Constants.TAG_TRACKING_SERVICE
import com.sethchhim.kuboo_client.Settings
import com.sethchhim.kuboo_client.data.ViewModel
import com.sethchhim.kuboo_client.util.SystemUtil
import com.sethchhim.kuboo_remote.KubooRemote
import com.sethchhim.kuboo_remote.model.Book
import com.sethchhim.kuboo_remote.model.Login
import com.sethchhim.kuboo_remote.util.resolveLink
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import timber.log.Timber
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject

class TrackingService {

    init {
        BaseApplication.appComponent.inject(this)
    }

    @Inject
    lateinit var kubooRemote: KubooRemote
    @Inject
    lateinit var systemUtil: SystemUtil
    @Inject
    lateinit var viewModel: ViewModel

    internal fun startTrackingServicePeriodic() {
        val constraints = Constraints.Builder()
                .build()
        val login = viewModel.getActiveLogin()
        val inputData = Data.Builder()
                .putString(KEY_LOGIN_SERVER, login.server)
                .putString(KEY_LOGIN_USERNAME, login.username)
                .build()
        val trackingWork = when (BuildConfig.DEBUG) {
            true -> PeriodicWorkRequest
                    .Builder(TrackingWorker::class.java, PeriodicWorkRequest.MIN_PERIODIC_INTERVAL_MILLIS, TimeUnit.MILLISECONDS)
                    .setConstraints(constraints)
                    .setInputData(inputData)
                    .build()
            false -> PeriodicWorkRequest
                    .Builder(TrackingWorker::class.java, Settings.DOWNLOAD_TRACKING_INTERVAL.toLong(), TimeUnit.HOURS)
                    .setConstraints(constraints)
                    .setInputData(inputData)
                    .build()
        }
        WorkManager.getInstance().enqueueUniquePeriodicWork(TAG_TRACKING_SERVICE, ExistingPeriodicWorkPolicy.REPLACE, trackingWork)
    }

    internal fun startTrackingServiceSingle(login: Login, onFinished: () -> Unit = {}) {
        GlobalScope.launch(Dispatchers.Main) {
            viewModel.getDownloadList(favoriteCompressed = true).observeForever {
                if (it == null) {
                    onFinished()
                    return@observeForever
                }
                val favorites = it.filter { it.isFavorite }
                val bookFinished = afterAll(favorites.size, onFinished)
                favorites.forEach { startTrackingByBook(login, it, bookFinished) }
                kubooRemote.resumeAll()
            }
        }
    }

    internal fun startTrackingByBook(login: Login, book: Book, onFinished: () -> Unit = {}) {
        val isBookServerMatchActiveServer = login.server == book.server
        if (isBookServerMatchActiveServer) {
            Timber.d("Tracking of book start: title[${book.title}] isBookServerMatchActiveServer[$isBookServerMatchActiveServer]")
            val startTime = System.currentTimeMillis()
            viewModel.getSeriesNeighborsRemote(login, book, book.server.resolveLink(book.linkXmlPath), Settings.DOWNLOAD_TRACKING_LIMIT).observeForever {
                it?.let { result ->
                    val mutableResult = result.apply { forEach { it.isFavorite = true } }.toMutableList()
                    handleResult(login, mutableResult, book, startTime, onFinished)
                }
                        ?: run {
                            Timber.e("Tracking of book failed to getSeriesNeighborsRemote: title[${book.title}]")
                            onFinished()
                        }
            }
        } else {
            Timber.w("Tracking of book failed to match active server: title[${book.title}] isBookServerMatchActiveServer[$isBookServerMatchActiveServer]")
            onFinished()
        }
    }

    private fun handleResult(login: Login, seriesNeighbors: MutableList<Book>, book: Book, startTime: Long, onFinished: () -> Unit) {
        val isRequireNextPage = seriesNeighbors.size < Settings.DOWNLOAD_TRACKING_LIMIT && book.linkNext.isNotEmpty()
        when (isRequireNextPage) {
            true -> getRemainingSeriesNeighbors(login, seriesNeighbors, book, startTime, onFinished)
            false -> handleResultFinal(login, book, seriesNeighbors, startTime, onFinished)
        }
    }

    private fun getRemainingSeriesNeighbors(login: Login, seriesNeighbors: MutableList<Book>, book: Book, startTime: Long, onFinished: () -> Unit) {
        val remainingCount = Settings.DOWNLOAD_TRACKING_LIMIT - seriesNeighbors.size
        val url = book.server.resolveLink(book.linkNext)
        viewModel.getSeriesNeighborsNextPageRemote(login, url, seriesLimit = remainingCount).observeForever {
            if (it == null) {
                // an incomplete list would delete downloads that are still wanted
                Timber.e("Tracking of book failed to getSeriesNeighborsNextPageRemote: title[${book.title}]")
                onFinished()
            } else {
                it.forEach { next -> next.isFavorite = true }
                seriesNeighbors.addAll(it)
                handleResultFinal(login, book, seriesNeighbors, startTime, onFinished)
            }
        }
    }

    private fun handleResultFinal(login: Login, book: Book, seriesNeighbors: MutableList<Book>, startTime: Long, onFinished: () -> Unit) {
        val elapsedTime = System.currentTimeMillis() - startTime
        Timber.d("Tracking of book finished.  title[${book.title}] [$elapsedTime ms]")
        if (seriesNeighbors.isNotEmpty()) {
            val doNotDeleteList = mutableListOf<Book>().apply {
                add(book)
                addAll(seriesNeighbors)
            }
            doNotDeleteList.forEach {
                Timber.d("Tracking do not delete: ${it.title}")
            }
            viewModel.deleteFetchDownloadsNotInList(doNotDeleteList)
            viewModel.startFetchDownloads(login, seriesNeighbors, Settings.DOWNLOAD_SAVE_PATH)
        }
        onFinished()
    }

}

/** Returns a callback that runs [onFinished] once it has been called [count] times; at once when [count] is 0. */
internal fun afterAll(count: Int, onFinished: () -> Unit): () -> Unit {
    val pending = AtomicInteger(count)
    if (count == 0) onFinished()
    return { if (pending.decrementAndGet() == 0) onFinished() }
}
