package com.v2ray.ang.handler

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class QualityScoringTest {

    @Test
    fun `fast steady config with good payload scores high`() {
        val score = QualityScoring.probeScore(
            samples = listOf(120L, 130L, 125L),
            payloadMillis = 250L, payloadBytes = 32_768,
        )
        assertTrue(score > 85.0, "score=$score")
    }

    @Test
    fun `low ping but dropping probes scores below steady slower config`() {
        val flaky = QualityScoring.probeScore(
            samples = listOf(60L, -1L, -1L),
            payloadMillis = -1L, payloadBytes = 32_768,
        )
        val steady = QualityScoring.probeScore(
            samples = listOf(280L, 300L, 290L),
            payloadMillis = 600L, payloadBytes = 32_768,
        )
        assertTrue(flaky < steady, "flaky=$flaky steady=$steady")
        assertTrue(flaky < 40.0, "flaky=$flaky")
    }

    @Test
    fun `all probes failing scores zero`() {
        assertEquals(0.0, QualityScoring.probeScore(listOf(-1L, -1L, -1L), -1L, 32_768))
    }

    @Test
    fun `jitter lowers the score`() {
        val steady = QualityScoring.probeScore(listOf(200L, 205L, 195L), -1L, 0)
        val jittery = QualityScoring.probeScore(listOf(80L, 420L, 110L), -1L, 0)
        assertTrue(jittery < steady, "jittery=$jittery steady=$steady")
    }

    @Test
    fun `score decays with half life and retest refreshes`() {
        val now = 1_700_000_000_000L
        val record = QualityScoring.Record(
            score = 90.0, tests = 3, failures = 0,
            lastTestedMillis = now, lastDelayMillis = 120L,
            jitterMillis = 5.0, payloadKbps = 800.0,
        )
        val week = 7L * 86_400_000L
        assertEquals(90, QualityScoring.displayScore(record, now))
        assertEquals(45, QualityScoring.displayScore(record, now + week))
        assertTrue(QualityScoring.displayScore(record, now + 4 * week)!! < 10)
        // A fresh good round blended against the decayed history recovers.
        val blended = QualityScoring.blend(record, freshScore = 90.0, nowMillis = now + 4 * week)
        assertTrue(blended > 60.0, "blended=$blended")
    }

    @Test
    fun `untested has no score`() {
        assertNull(QualityScoring.displayScore(null, System.currentTimeMillis()))
    }
}
