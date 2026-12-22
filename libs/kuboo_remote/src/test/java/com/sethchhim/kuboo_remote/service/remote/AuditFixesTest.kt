package com.sethchhim.kuboo_remote.service.remote

import com.sethchhim.kuboo_remote.model.Book
import com.sethchhim.kuboo_remote.model.Login
import com.sethchhim.kuboo_remote.util.applyServerMark
import com.sethchhim.kuboo_remote.util.setFinishedMark
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AuditFixesTest {

    private val login = Login(server = "http://server:2202/opds/")

    private fun feed(ids: IntRange) = ids.joinToString("", "<feed>", "</feed>") {
        "<entry><id>$it</id><title>Tome $it</title>" +
                "<link rel=\"subsection\" href=\"/opds/comics/$it\"/></entry>"
    }

    @Test
    fun longFeedKeepsEveryIdAndTitleWhole() {
        val books = ParseService().parseOpds(login, feed(1..3000))
        assertEquals((1..3000).toList(), books.map { it.id })
        assertTrue(books.all { it.title == "Tome ${it.id}" })
    }

    @Test
    fun trackingDeletesNothingWhenTheBookIsGone() {
        val parser = ParseService()
        assertNull(parser.parseSeriesNeighbors(login, Book(id = 99), feed(1..5), 3))
        assertNull(parser.parseSeriesNeighbors(login, Book(id = 1), "<feed><entry>", 3))
        assertEquals(listOf(3, 4), parser.parseSeriesNeighbors(login, Book(id = 2), feed(1..4), 3)!!.map { it.id })
    }

    @Test
    fun markingReadSendsTheLastPageAndUnreadSendsTheFirst() {
        val comic = Book(linkAcquisition = "a.cbz", totalPages = 20, currentPage = 4)
        assertTrue(comic.setFinishedMark(true))
        assertEquals(19, comic.currentPage)
        assertTrue(comic.setFinishedMark(false))
        assertEquals(0, comic.currentPage)

        val epub = Book(linkAcquisition = "a.epub", bookMark = "3#0.5")
        assertFalse(epub.setFinishedMark(true))
        assertEquals("3#0.5", epub.bookMark)
    }

    @Test
    fun serverMarkRestoresAnEpubPosition() {
        val epub = Book(linkAcquisition = "a.epub")
        epub.applyServerMark("15#0.3")
        assertEquals("15#0.3", epub.bookMark)

        val comic = Book(linkAcquisition = "a.cbz")
        comic.applyServerMark("7")
        assertEquals(7, comic.currentPage)
    }

    @Test
    fun sameFileNameOfTwoBooksGoesToTwoFiles() {
        val first = Book(id = 1, server = login.server, linkAcquisition = "/opds/comics/download/1/01.cbz")
        val second = Book(id = 2, server = login.server, linkAcquisition = "/opds/comics/download/2/01.cbz")
        val paths = listOf(first, second).map { it.getDownloadPath("/save") }
        assertEquals(2, paths.distinct().size)
        assertTrue(paths.all { it.startsWith("/save") && it.endsWith("01.cbz") })
    }
}
