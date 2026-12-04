package com.sethchhim.kuboo_client

import com.sethchhim.kuboo_client.service.afterAll
import org.junit.Assert.assertEquals
import org.junit.Test

class AfterAllTest {

    @Test
    fun finishesOnlyAfterTheLastCall() {
        var finished = 0
        val done = afterAll(3) { finished++ }
        done(); done()
        assertEquals(0, finished)
        done()
        assertEquals(1, finished)
    }

    @Test
    fun finishesAtOnceWhenThereIsNothingToTrack() {
        var finished = 0
        afterAll(0) { finished++ }
        assertEquals(1, finished)
    }
}
