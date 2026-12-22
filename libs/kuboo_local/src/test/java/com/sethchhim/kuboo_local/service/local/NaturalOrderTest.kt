package com.sethchhim.kuboo_local.service.local

import org.junit.Assert.assertEquals
import org.junit.Test

class NaturalOrderTest {

    @Test
    fun numbersSortByValue() {
        val names = listOf("page10.jpg", "page2.jpg", "Page1.jpg", "ch2/001.jpg", "ch10/001.jpg", "page002b.jpg")
        assertEquals(listOf("ch2/001.jpg", "ch10/001.jpg", "Page1.jpg", "page2.jpg", "page002b.jpg", "page10.jpg"),
                names.sortedWith(NATURAL_ORDER))
    }
}
