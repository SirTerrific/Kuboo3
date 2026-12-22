package com.sethchhim.kuboo_client

import com.sethchhim.kuboo_client.data.model.PageUrl
import com.sethchhim.kuboo_client.data.task.reader.applyReadingDirection
import com.sethchhim.kuboo_client.data.task.reader.pairPages
import org.junit.Assert.assertEquals
import org.junit.Test

class PagePairingTest {

    // the first page is marked single, as both readers do before pairing
    private fun book(count: Int) = List(count) { PageUrl(it, "?page=$it", if (it == 0) Constants.KEY_SINGLE else "") }

    private fun List<PageUrl>.layout() = map { if (it.page1 == Constants.KEY_SINGLE) "${it.index}" else "${it.page0.last()}|${it.page1.substringAfter('=')}" }

    @Test
    fun pagesArePairedInNumericOrder() {
        val result = pairPages(book(12).reversed())
        assertEquals(listOf(0, 1, 3, 5, 7, 9, 11), result.map { it.index })
        assertEquals("?page=10", result[5].page1)
    }

    @Test
    fun orderHoldsPastAHundredPages() {
        val result = pairPages(book(101))
        assertEquals((listOf(0) + (1..99 step 2)), result.map { it.index })
    }

    @Test
    fun rightToLeftSwapsOnceAndBack() {
        val source = book(3)
        val pages = pairPages(source)
        applyReadingDirection(pages, true)
        applyReadingDirection(pages, true)
        assertEquals(listOf("0", "2|1"), pages.layout())
        applyReadingDirection(pages, false)
        assertEquals(listOf("0", "1|2"), pages.layout())
        assertEquals("the single pane list is not touched", "?page=1", source[1].page0)
    }
}
