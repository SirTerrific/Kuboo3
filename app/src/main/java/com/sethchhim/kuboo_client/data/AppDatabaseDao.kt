package com.sethchhim.kuboo_client.data

import androidx.lifecycle.LiveData
import androidx.room.*
import com.sethchhim.kuboo_client.data.model.Download
import com.sethchhim.kuboo_client.data.model.Favorite
import com.sethchhim.kuboo_client.data.model.Recent

@Dao
interface AppDatabaseDao {

    //Recent
    @Query("select * from Recent")
    fun getAllBookRecent(): List<Recent>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertRecent(recent: Recent)

    @Delete
    fun deleteRecent(recent: Recent)

    //Favorite
    @Query("select * from Favorite")
    fun getAllBookFavorite(): List<Favorite>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertFavorite(favorite: Favorite)

    @Delete
    fun deleteFavorite(favorite: Favorite)

    //Download
    @Query("select * from Download")
    fun getAllBookDownload(): List<Download>

    @Query("select * from Download")
    fun getAllBookDownloadLiveData(): LiveData<List<Download>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertDownload(download: Download)

    @Delete
    fun deleteDownload(download: Download)

}