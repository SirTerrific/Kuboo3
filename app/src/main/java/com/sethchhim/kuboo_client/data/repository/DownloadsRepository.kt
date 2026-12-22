package com.sethchhim.kuboo_client.data.repository

import com.sethchhim.kuboo_client.data.task.download.*
import com.sethchhim.kuboo_remote.model.Book
import com.tonyodev.fetch2.Download

class DownloadsRepository {

    internal fun getDownloadNeighbors(book: Book) = Task_DownloadNeighbors(book).liveData

    internal fun getDownloadListLiveData() = Task_DownloadGetLiveData().liveData

    internal fun getDownloadList(favoriteCompressed: Boolean) = when (favoriteCompressed) {
        true -> Task_DownloadGetFavoriteCompressed().liveData
        false -> Task_DownloadGetAll().liveData
    }

    internal fun addDownloads(list: List<Book>) = list.forEach { addDownload(it) }

    internal fun addDownload(book: Book) = Task_DownloadInsert(book).liveData

    internal fun deleteDownload(book: Book) = Task_DownloadDelete(book).liveData

    internal fun deleteDownload(download: Download) {
        getDownloadList(favoriteCompressed = false).observeForever {
            it?.forEach {
                val isMatch = it.getAcquisitionUrl() == download.url
                if (isMatch) deleteDownload(it)
            }
        }
    }

}