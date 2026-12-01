package com.fitshape.core

import com.fitshape.model.BodyLog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 取「最新一次记录」必须按日期，而不是列表顺序（素材里日期经常乱序） */
class BodyTrendTest {

    private fun log(date: String, w: Double?, bf: Double? = null) =
        BodyLog(date = date, weightKg = w, bodyFatPct = bf)

    @Test
    fun `latest weight uses max date not list order`() {
        val logs = listOf(log("2026-12-01", 68.0), log("2026-11-30", 68.4))
        assertEquals(68.0, BodyTrend.latestWeight(logs)!!, 0.001)
    }

    @Test
    fun `latest weight ignores null weights`() {
        val logs = listOf(log("2026-12-02", null, 25.0), log("2026-12-01", 68.0))
        assertEquals(68.0, BodyTrend.latestWeight(logs)!!, 0.001)
    }

    @Test
    fun `latest body fat uses max date`() {
        val logs = listOf(log("2026-12-01", 68.0, 26.0), log("2026-11-30", 68.4, 26.2))
        assertEquals(26.0, BodyTrend.latestBodyFat(logs)!!, 0.001)
    }

    @Test
    fun `empty logs return null`() {
        assertNull(BodyTrend.latestWeight(emptyList()))
        assertNull(BodyTrend.latestBodyFat(emptyList()))
    }

    @Test
    fun `same date prefers later entry`() {
        val logs = listOf(log("2026-12-01", 68.0), log("2026-12-01", 67.6))
        assertEquals(67.6, BodyTrend.latestWeight(logs)!!, 0.001)
    }
}
