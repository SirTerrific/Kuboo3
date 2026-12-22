package com.sethchhim.kuboo_client.ui.reader.book

import android.annotation.SuppressLint
import com.sethchhim.kuboo_client.data.model.GlideEpub

@SuppressLint("Registered")
open class ReaderEpubActivityImpl1_Preview : ReaderEpubActivityImpl0_View() {

    override fun loadLocalPreviewImage() {
        previewImageView.loadPreviewImage(GlideEpub(currentBook, 0, singleInstance = true))
    }

    override fun onLoadPreviewSuccessFirstRun() {
        supportStartPostponedEnterTransition()
        showEnterTransition()
    }

    // A book without a cover takes the same way in: removing the shared element here left the
    // page under it undrawn, a black screen.
    override fun onLoadPreviewFail() = onLoadPreviewSuccessFirstRun()

}