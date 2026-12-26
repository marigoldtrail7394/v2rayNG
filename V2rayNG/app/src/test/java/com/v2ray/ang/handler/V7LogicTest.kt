package com.v2ray.ang.handler

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class V7LogicTest {

    // ---- formatSpeed ----------------------------------------------------

    @Test
    fun formatSpeedUnits() {
        assertEquals("0 B/s", V7Logic.formatSpeed(0, V7Logic.SpeedUnit.BYTES))
        assertEquals("512 B/s", V7Logic.formatSpeed(512, V7Logic.SpeedUnit.BYTES))
        assertEquals("1.5 KB/s", V7Logic.formatSpeed(1536, V7Logic.SpeedUnit.KB))
        assertEquals("0.0 KB/s", V7Logic.formatSpeed(0, V7Logic.SpeedUnit.KB))
        // 125_000 B/s = 1_000_000 bit/s = 1.0 Mbps
        assertEquals("1.0 Mbps", V7Logic.formatSpeed(125_000, V7Logic.SpeedUnit.MBPS))
        assertEquals("8.0 Mbps", V7Logic.formatSpeed(1_000_000, V7Logic.SpeedUnit.MBPS))
        // Negative input is clamped, never shown as a negative speed.
        assertEquals("0 B/s", V7Logic.formatSpeed(-100, V7Logic.SpeedUnit.BYTES))
    }

    // ---- aggregateTraffic -------------------------------------------------

    private fun day(date: String, down: Long, up: Long) =
        MeasurementStore.DayTraffic(date, down, up)

    @Test
    fun aggregateTrafficWindow() {
        val days = listOf(
            day("2026-12-19", 100, 10),
            day("2026-12-20", 200, 20),
            day("2026-12-25", 400, 40),
            day("2026-12-26", 800, 80),
            day("2026-12-27", 1600, 160), // future relative to today: excluded
        )
        // 7-day window ending 2026-12-26 starts 2026-12-20 inclusive.
        assertEquals(1400L to 140L, V7Logic.aggregateTraffic(days, 7, "2026-12-26"))
        assertEquals(800L to 80L, V7Logic.aggregateTraffic(days, 1, "2026-12-26"))
        assertEquals(1500L to 150L, V7Logic.aggregateTraffic(days, 30, "2026-12-26"))
        assertEquals(0L to 0L, V7Logic.aggregateTraffic(days, 0, "2026-12-26"))
        assertEquals(0L to 0L, V7Logic.aggregateTraffic(emptyList(), 7, "2026-12-26"))
        assertEquals(0L to 0L, V7Logic.aggregateTraffic(days, 7, "not-a-date"))
    }

    @Test
    fun aggregateTrafficCrossesMonthBoundary() {
        val days = listOf(
            day("2026-11-29", 1, 1),
            day("2026-11-30", 2, 2),
            day("2026-12-01", 4, 4),
        )
        assertEquals(6L to 6L, V7Logic.aggregateTraffic(days, 2, "2026-12-01"))
        assertEquals(7L to 7L, V7Logic.aggregateTraffic(days, 3, "2026-12-01"))
    }

    // ---- CSV / JSON export --------------------------------------------------

    private fun session(
        name: String = "NL-1",
        start: Long = 1_000L,
        end: Long = 61_000L,
    ) = V7Logic.SessionRecord(
        startMillis = start,
        endMillis = end,
        serverGuid = "guid-1",
        serverName = name,
        downloadBytes = 2048,
        uploadBytes = 1024,
        interruptions = 2,
    )

    @Test
    fun sessionsToCsvEscapesNames() {
        val csv = V7Logic.sessionsToCsv(listOf(session(name = "A, \"B\"\nC")))
        val lines = csv.split('\n')
        assertEquals(
            "startMillis,endMillis,durationMillis,serverGuid,serverName," +
                "downloadBytes,uploadBytes,interruptions",
            lines[0],
        )
        // The embedded newline is inside the quoted field, so the raw
        // row spans two physical lines but stays one CSV record.
        assertTrue(csv.contains("\"A, \"\"B\"\"\nC\""))
        assertTrue(csv.contains("1000,61000,60000,guid-1,"))
        assertTrue(csv.endsWith(",2048,1024,2"))
        // Plain names are not quoted.
        assertTrue(V7Logic.sessionsToCsv(listOf(session())).contains(",NL-1,"))
        // Empty list is header only.
        assertEquals(1, V7Logic.sessionsToCsv(emptyList()).split('\n').size)
    }

    @Test
    fun sessionsToJsonEscapesNames() {
        val json = V7Logic.sessionsToJson(listOf(session(name = "A\"B\\C\nD")))
        assertTrue(json.startsWith("[{"))
        assertTrue(json.endsWith("}]"))
        assertTrue(json.contains("\"serverName\":\"A\\\"B\\\\C\\nD\""))
        assertTrue(json.contains("\"durationMillis\":60000"))
        assertTrue(json.contains("\"interruptions\":2"))
        assertEquals("[]", V7Logic.sessionsToJson(emptyList()))
    }

    @Test
    fun trafficToCsvSortedByDate() {
        val csv = V7Logic.trafficToCsv(
            listOf(day("2026-12-26", 8, 1), day("2026-12-25", 4, 2))
        )
        assertEquals(
            "date,downloadBytes,uploadBytes\n2026-12-25,4,2\n2026-12-26,8,1",
            csv,
        )
        assertEquals("date,downloadBytes,uploadBytes", V7Logic.trafficToCsv(emptyList()))
    }

    // ---- compareEntry / rankComparison ---------------------------------------

    private fun m(at: Long, delay: Long) = ServerIntel.Measurement(at, delay)

    @Test
    fun compareEntryUnmeasured() {
        val entry = V7Logic.compareEntry("g1", "A", emptyList(), 10_000L)
        assertNull(entry.health)
        assertNull(entry.avgDelay)
        assertNull(entry.jitter)
        assertNull(entry.successRate)
        assertEquals(0, entry.failures)
        assertNull(entry.lastMeasuredAt)
        assertEquals("none", entry.confidence)
    }

    @Test
    fun compareEntryConfidenceLevels() {
        val now = 100L * ServerIntel.STALE_AFTER_MILLIS
        val many = (1..5).map { m(now - it * 1000L, 100L + it) }
        val high = V7Logic.compareEntry("g", "A", many, now)
        assertEquals("high", high.confidence)
        assertEquals(1.0, high.successRate!!, 0.001)
        assertEquals(0, high.failures)
        assertEquals(now - 1000L, high.lastMeasuredAt)
        assertTrue(high.health != null && high.health in 0..100)
        assertTrue(high.jitter != null)

        val two = listOf(m(now - 1000, 100), m(now - 2000, -1))
        val medium = V7Logic.compareEntry("g", "A", two, now)
        assertEquals("medium", medium.confidence)
        assertEquals(0.5, medium.successRate!!, 0.001)
        assertEquals(1, medium.failures)
        assertEquals(100.0, medium.avgDelay!!, 0.001)
        assertNull(medium.jitter) // only one success

        val singleOld = listOf(m(now - 30 * ServerIntel.STALE_AFTER_MILLIS, 100))
        assertEquals("low", V7Logic.compareEntry("g", "A", singleOld, now).confidence)
    }

    @Test
    fun rankComparisonHealthDescNullsLastThenDelay() {
        fun entry(guid: String, health: Int?, avgDelay: Double?) = V7Logic.CompareEntry(
            guid = guid, name = guid, health = health, avgDelay = avgDelay,
            jitter = null, successRate = null, failures = 0,
            lastMeasuredAt = null, confidence = "low",
        )
        val ranked = V7Logic.rankComparison(
            listOf(
                entry("unmeasured", null, null),
                entry("mid-slow", 50, 300.0),
                entry("best", 90, 500.0),
                entry("mid-fast", 50, 120.0),
            )
        )
        assertEquals(
            listOf("best", "mid-fast", "mid-slow", "unmeasured"),
            ranked.map { it.guid },
        )
    }

    // ---- duplicateDeletePlan ---------------------------------------------------

    @Test
    fun duplicateDeletePlanKeepsFirstOrPinned() {
        val groups = listOf(listOf("a", "b", "c"), listOf("d", "e"), listOf("f"))
        assertEquals(listOf("b", "c", "e"), V7Logic.duplicateDeletePlan(groups, null))
        // keepGuid inside a group is kept instead of the first member;
        // groups not containing it still keep their first member.
        assertEquals(listOf("a", "c", "e"), V7Logic.duplicateDeletePlan(groups, "b"))
        assertEquals(listOf("b", "c", "d"), V7Logic.duplicateDeletePlan(groups, "e"))
        // keepGuid in no group behaves like null.
        assertEquals(listOf("b", "c", "e"), V7Logic.duplicateDeletePlan(groups, "zzz"))
        assertEquals(emptyList<String>(), V7Logic.duplicateDeletePlan(emptyList(), null))
    }

    // ---- runDiagnostics ----------------------------------------------------------

    private fun diagInput(
        networkAvailable: Boolean = true,
        dnsResolved: Boolean? = true,
        dnsMillis: Long? = 12L,
        engineRunning: Boolean = true,
        hasSelectedServer: Boolean = true,
        selectedIssues: List<ServerIntel.Issue> = emptyList(),
        endpointDelayMillis: Long? = 120L,
        freeStorageMb: Long = 4096L,
    ) = V7Logic.DiagInput(
        networkAvailable, dnsResolved, dnsMillis, engineRunning,
        hasSelectedServer, selectedIssues, endpointDelayMillis, freeStorageMb,
    )

    private fun statusOf(results: List<V7Logic.DiagResult>, code: String) =
        results.first { it.code == code }.status

    @Test
    fun diagnosticsHealthyBaseline() {
        val results = V7Logic.runDiagnostics(diagInput(), 42L)
        assertEquals(
            listOf("connectivity", "dns", "engine", "config", "tls", "endpoint", "storage"),
            results.map { it.code },
        )
        assertTrue(results.all { it.status == V7Logic.DiagStatus.HEALTHY })
        assertTrue(results.all { it.atMillis == 42L })
        assertTrue(results.first { it.code == "dns" }.evidence.contains("12 ms"))
    }

    @Test
    fun diagnosticsNotTestedWhenUnknown() {
        val results = V7Logic.runDiagnostics(
            diagInput(dnsResolved = null, dnsMillis = null, endpointDelayMillis = null),
            0L,
        )
        assertEquals(V7Logic.DiagStatus.NOT_TESTED, statusOf(results, "dns"))
        assertEquals(V7Logic.DiagStatus.NOT_TESTED, statusOf(results, "endpoint"))
    }

    @Test
    fun diagnosticsFailuresAndWarnings() {
        val noNetwork = V7Logic.runDiagnostics(
            diagInput(networkAvailable = false, dnsResolved = false), 0L,
        )
        assertEquals(V7Logic.DiagStatus.FAILED, statusOf(noNetwork, "connectivity"))
        assertEquals(V7Logic.DiagStatus.FAILED, statusOf(noNetwork, "dns"))

        val stopped = V7Logic.runDiagnostics(diagInput(engineRunning = false), 0L)
        assertEquals(V7Logic.DiagStatus.WARNING, statusOf(stopped, "engine"))

        val noServer = V7Logic.runDiagnostics(diagInput(hasSelectedServer = false), 0L)
        assertEquals(V7Logic.DiagStatus.FAILED, statusOf(noServer, "config"))
        assertEquals(V7Logic.DiagStatus.NOT_TESTED, statusOf(noServer, "tls"))

        val badConfig = V7Logic.runDiagnostics(
            diagInput(
                selectedIssues = listOf(
                    ServerIntel.Issue.BAD_PORT,
                    ServerIntel.Issue.INSECURE_TLS,
                )
            ),
            0L,
        )
        assertEquals(V7Logic.DiagStatus.FAILED, statusOf(badConfig, "config"))
        assertEquals(V7Logic.DiagStatus.FAILED, statusOf(badConfig, "tls"))

        val noSni = V7Logic.runDiagnostics(
            diagInput(selectedIssues = listOf(ServerIntel.Issue.NO_SNI)), 0L,
        )
        assertEquals(V7Logic.DiagStatus.WARNING, statusOf(noSni, "config"))
        assertEquals(V7Logic.DiagStatus.WARNING, statusOf(noSni, "tls"))

        val slow = V7Logic.runDiagnostics(diagInput(endpointDelayMillis = 900L), 0L)
        assertEquals(V7Logic.DiagStatus.WARNING, statusOf(slow, "endpoint"))
        val dead = V7Logic.runDiagnostics(diagInput(endpointDelayMillis = -1L), 0L)
        assertEquals(V7Logic.DiagStatus.FAILED, statusOf(dead, "endpoint"))

        val lowStorage = V7Logic.runDiagnostics(diagInput(freeStorageMb = 300L), 0L)
        assertEquals(V7Logic.DiagStatus.WARNING, statusOf(lowStorage, "storage"))
        val fullStorage = V7Logic.runDiagnostics(diagInput(freeStorageMb = 50L), 0L)
        assertEquals(V7Logic.DiagStatus.FAILED, statusOf(fullStorage, "storage"))
    }

    // ---- inQuietHours --------------------------------------------------------------

    @Test
    fun quietHoursWrapAround() {
        // 23 -> 7 wraps past midnight; end hour is exclusive.
        assertTrue(V7Logic.inQuietHours(23, 23, 7))
        assertTrue(V7Logic.inQuietHours(0, 23, 7))
        assertTrue(V7Logic.inQuietHours(6, 23, 7))
        assertFalse(V7Logic.inQuietHours(7, 23, 7))
        assertFalse(V7Logic.inQuietHours(22, 23, 7))
        assertFalse(V7Logic.inQuietHours(12, 23, 7))
    }

    @Test
    fun quietHoursSameDayAndDisabled() {
        assertTrue(V7Logic.inQuietHours(13, 13, 14))
        assertFalse(V7Logic.inQuietHours(14, 13, 14))
        assertFalse(V7Logic.inQuietHours(12, 13, 14))
        // start == end disables quiet hours entirely.
        assertFalse(V7Logic.inQuietHours(0, 0, 0))
        assertFalse(V7Logic.inQuietHours(23, 23, 23))
    }

    // ---- modifiedCount / sessionSummary ------------------------------------------------

    @Test
    fun modifiedCountOnlySameGuidDifferentFingerprint() {
        val before = mapOf("a" to "fp1", "b" to "fp2", "c" to "fp3")
        val after = mapOf("a" to "fp1", "b" to "fpX", "d" to "fp4")
        assertEquals(1, V7Logic.modifiedCount(before, after))
        assertEquals(0, V7Logic.modifiedCount(before, before))
        assertEquals(0, V7Logic.modifiedCount(emptyMap(), after))
        assertEquals(0, V7Logic.modifiedCount(before, emptyMap()))
    }

    @Test
    fun sessionSummaryTotals() {
        val sessions = listOf(
            session(start = 0L, end = 60_000L),
            session(start = 100_000L, end = 130_000L),
        )
        val (count, duration, traffic) = V7Logic.sessionSummary(sessions)
        assertEquals(2, count)
        assertEquals(90_000L, duration)
        assertEquals(2L * (2048L + 1024L), traffic)
        assertEquals(Triple(0, 0L, 0L), V7Logic.sessionSummary(emptyList()))
        // Clock skew (end before start) contributes zero duration.
        assertEquals(0L, session(start = 5_000L, end = 1_000L).durationMillis)
    }

    @Test
    fun systemUiStateMapping() {
        assertEquals("active", V7Logic.tileStateName(true))
        assertEquals("inactive", V7Logic.tileStateName(false))
        assertEquals("متصل · NL-1", V7Logic.notificationTitle("NL-1", "v2rayNG X"))
        assertEquals("v2rayNG X", V7Logic.notificationTitle("  ", "v2rayNG X"))
        assertEquals("v2rayNG X", V7Logic.notificationTitle(null, "v2rayNG X"))
        assertEquals("00:00:00", V7Logic.formatDuration(-5))
        assertEquals("01:02:03", V7Logic.formatDuration(3723))
    }
}
