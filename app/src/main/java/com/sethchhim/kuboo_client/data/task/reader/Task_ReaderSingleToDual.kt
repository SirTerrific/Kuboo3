package com.sethchhim.kuboo_client.data.task.reader

import androidx.lifecycle.MutableLiveData
import com.sethchhim.kuboo_client.Constants.KEY_SINGLE
import com.sethchhim.kuboo_client.data.model.PageUrl
import com.sethchhim.kuboo_client.data.model.Progress
import com.sethchhim.kuboo_client.data.task.base.Task_LocalBase

open class Task_ReaderSingleToDual : Task_LocalBase() {

    protected val liveDataProgress = MutableLiveData<Progress>()
    protected val liveDataResult = MutableLiveData<List<PageUrl>>()

    internal val liveDataList = listOf<Any>(liveDataProgress, liveDataResult)

    protected fun MutableList<PageUrl>.processWideList() = pairPages(this)

}

/** Puts two narrow pages side by side; the first page and wide pages stay alone. */
internal fun pairPages(pages: List<PageUrl>): MutableList<PageUrl> {
    // by page number (as text "10" sorts before "2"), on copies: the single pane list keeps its own
    val list = pages.sortedBy { it.index }.map { it.copy() }.toMutableList()
    var index = 1
    while (index + 1 < list.size) {
        val current = list[index]
        val next = list[index + 1]
        if (current.page1 != KEY_SINGLE && next.page1 != KEY_SINGLE) {
            current.page1 = next.page0
            list.removeAt(index + 1)
        }
        index++
    }
    list.forEach { if (it.page1.isEmpty()) it.page1 = KEY_SINGLE }
    return list
}

/** Right to left shows the later page first. Safe to call again with the same direction. */
internal fun applyReadingDirection(pages: List<PageUrl>, rtl: Boolean) = pages.forEach {
    if (it.page1 != KEY_SINGLE && it.isSwapped != rtl) {
        it.page0 = it.page1.also { _ -> it.page1 = it.page0 }
        it.isSwapped = rtl
    }
}
