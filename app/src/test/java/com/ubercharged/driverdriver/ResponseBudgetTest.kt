package com.ubercharged.driverdriver

import org.junit.Assert.*
import org.junit.Test

class ResponseBudgetTest {
    @Test fun acceptsAnExactLimitAndClosesStreamsOnFailure() {
        class Body(val value: String) : java.io.ByteArrayInputStream(value.toByteArray()) {
            var closed = false
            override fun close() { super.close(); closed = true }
        }
        val sample = "ド".repeat(8193)
        val valid = Body(sample)
        assertEquals(sample, valid.readApiText(sample.length))
        assertTrue(valid.closed)
        val large = Body(sample + "x".repeat(40_000))
        assertThrows(org.json.JSONException::class.java) { large.readApiText(sample.length) }
        assertTrue(large.closed)
        assertTrue(large.available() > 0)
    }

    @Test fun cacheExpiresByAgeAndEvictsTheLeastRecentlyUsedWithinItsSizeBudget() {
        val data = ReportCache(maxEntries = 3, maxChars = 6, ttlMillis = 5)
        data.put("a", "11", 100)
        data.put("b", "22", 101)
        assertEquals("11", data.get("a", 102))
        data.put("c", "333", 103)
        assertNull(data.get("b", 103))
        assertEquals("11", data.get("a", 104))
        assertNull(data.get("a", 105))
        assertNull(data.get("c", 99))
        data.put("d", "4444444", 106)
        assertNull(data.get("d", 106))
        for (i in 1..4) data.put("$i", "a", 106)
        assertNull(data.get("1", 106))
        assertEquals("a", data.get("2", 106))
        data.put("2", "bbbbbb", 106)
        assertEquals("bbbbbb", data.get("2", 106))
        assertNull(data.get("3", 106))
    }
}
