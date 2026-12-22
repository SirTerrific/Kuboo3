package com.sethchhim.epublibdroid_kotlin

import nl.siegmann.epublib.domain.Book
import nl.siegmann.epublib.domain.Resource
import org.junit.Assert.assertEquals
import org.junit.Test

class SpineChaptersTest {

    @Test
    fun filesMissingFromTheTableOfContentsAreStillRead() {
        val book = Book()
        book.addSection("One", Resource("<p>a</p>".toByteArray(), "one.xhtml"))
        book.spine.addResource(book.resources.add(Resource("<p>b</p>".toByteArray(), "one_split.xhtml")))
        book.addSection("Two", Resource("<p>c</p>".toByteArray(), "two.xhtml"))

        val chapters = spineChapters(book)

        assertEquals(listOf("one.xhtml", "one_split.xhtml", "two.xhtml"), chapters.map { it.href })
        assertEquals(listOf("<p>a</p>", "<p>b</p>", "<p>c</p>"), chapters.map { it.content })
        assertEquals("One", chapters[0].name)
        assertEquals("Two", chapters[2].name)
    }
}
