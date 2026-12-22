package com.sethchhim.kuboo_client.data.model

import android.annotation.SuppressLint
import androidx.room.Entity
import androidx.room.Ignore
import androidx.room.PrimaryKey
import android.os.Parcelable
import kotlinx.parcelize.Parcelize

@Entity
@Parcelize
@SuppressLint("ParcelCreator")
data class Log(
        @PrimaryKey(autoGenerate = true) var autoId: Int = 0,
        var currentTimeMilliseconds: Long = System.currentTimeMillis(),
        var logType: Int = 0,
        var message: String = "",
        var isError: Boolean = false,
        @Ignore var ignored: String? = null) : Parcelable
