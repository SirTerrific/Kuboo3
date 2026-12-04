package com.sethchhim.kuboo_client.service

import android.content.Context
import androidx.work.ListenableWorker
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.sethchhim.kuboo_client.BaseApplication
import com.sethchhim.kuboo_client.Constants
import com.sethchhim.kuboo_client.util.SharedPrefsHelper
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import javax.inject.Inject


class TrackingWorker(context: Context, workerParams: WorkerParameters) : Worker(context, workerParams) {

    init {
        BaseApplication.appComponent.inject(this)
    }

    @Inject lateinit var sharedPrefsHelper: SharedPrefsHelper
    @Inject lateinit var trackingService: TrackingService

    override fun doWork(): ListenableWorker.Result {
        sharedPrefsHelper.restoreSettings()
        // The password is not kept in the work data, which WorkManager stores in clear text:
        // the account is read back from the encrypted server list.
        val server = inputData.getString(Constants.KEY_LOGIN_SERVER).orEmpty()
        val username = inputData.getString(Constants.KEY_LOGIN_USERNAME).orEmpty()
        val login = sharedPrefsHelper.getServerList().firstOrNull { it.server == server && it.username == username }
                ?: return Result.success()

        // Wait for the tracking to end, or the system may stop the process before it did anything.
        val finished = CountDownLatch(1)
        trackingService.startTrackingServiceSingle(login) { finished.countDown() }
        return if (finished.await(TRACKING_TIMEOUT_MINUTES, TimeUnit.MINUTES)) Result.success() else Result.retry()
    }

    private companion object {
        const val TRACKING_TIMEOUT_MINUTES = 5L
    }
}
