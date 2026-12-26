package com.v2ray.ang.handler

import com.v2ray.ang.dto.entities.ProfileItem
import com.v2ray.ang.enums.EConfigType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ServerIntelTest {

    private fun vless(remarks: String = "NL", server: String = "example.com") =
        ProfileItem(configType = EConfigType.VLESS).apply {
            this.remarks = remarks
            this.server = server
            serverPort = "443"
            password = "uuid-1"
            security = "reality"
            publicKey = "pk"
        }

    @Test
    fun fingerprintIgnoresRemarksButNotServer() {
        assertEquals(
            ServerIntel.fingerprint(vless(remarks = "a")),
            ServerIntel.fingerprint(vless(remarks = "b")),
        )
        assertNotEquals(
            ServerIntel.fingerprint(vless(server = "a.example.com")),
            ServerIntel.fingerprint(vless(server = "b.example.com")),
        )
    }

    @Test
    fun duplicateGroupsFindsOnlyTrueDuplicates() {
        val groups = ServerIntel.duplicateGroups(
            mapOf("1" to vless("x"), "2" to vless("y"), "3" to vless(server = "other.com"))
        )
        assertEquals(1, groups.size)
        assertEquals(setOf("1", "2"), groups[0].toSet())
    }

    @Test
    fun subscriptionDiffCounts() {
        val diff = ServerIntel.subscriptionDiff(setOf("a", "b", "c"), setOf("b", "c", "d"))
        assertEquals(1, diff.added)
        assertEquals(1, diff.removed)
        assertEquals(2, diff.kept)
    }

    @Test
    fun validateFlagsMissingAndInsecure() {
        val bad = ProfileItem(configType = EConfigType.VLESS).apply {
            server = ""
            serverPort = "99999"
            insecure = true
        }
        val issues = ServerIntel.validate(bad)
        assertTrue(ServerIntel.Issue.MISSING_SERVER in issues)
        assertTrue(ServerIntel.Issue.BAD_PORT in issues)
        assertTrue(ServerIntel.Issue.MISSING_CREDENTIAL in issues)
        assertTrue(ServerIntel.Issue.INSECURE_TLS in issues)
        assertTrue(ServerIntel.validate(vless()).isEmpty())
    }

    @Test
    fun maskUrlHidesPathAndToken() {
        val masked = ServerIntel.maskUrl("https://panel.example.com/sub/SECRETTOKEN?x=1")
        assertEquals("https://panel.example.com/•••", masked)
        assertTrue(!masked.contains("SECRET"))
        assertEquals("•••", ServerIntel.maskUrl("not a url"))
    }

    private fun m(at: Long, delay: Long) = ServerIntel.Measurement(at, delay)

    @Test
    fun healthScoreNullWhenUnmeasuredAndBounded() {
        assertNull(ServerIntel.healthScore(emptyList(), 0L))
        val now = 1_000_000L
        val good = ServerIntel.healthScore(listOf(m(now, 60), m(now, 70)), now)!!
        val bad = ServerIntel.healthScore(listOf(m(now, -1), m(now, -1)), now)!!
        assertTrue(good in 85..100)
        assertTrue(bad in 0..20)
        val stale = ServerIntel.healthScore(
            listOf(m(now, 60)), now + ServerIntel.STALE_AFTER_MILLIS + 1,
        )!!
        assertTrue(stale < good)
    }

    @Test
    fun freshnessLabels() {
        assertEquals(
            ServerIntel.Freshness.UNMEASURED,
            ServerIntel.freshness(emptyList(), 0L),
        )
        assertEquals(
            ServerIntel.Freshness.FRESH,
            ServerIntel.freshness(listOf(m(1000, 50)), 2000),
        )
        assertEquals(
            ServerIntel.Freshness.STALE,
            ServerIntel.freshness(listOf(m(0, 50)), ServerIntel.STALE_AFTER_MILLIS + 1),
        )
    }

    @Test
    fun jitterNeedsTwoSuccesses() {
        assertNull(ServerIntel.jitterMillis(listOf(m(0, 100))))
        assertNull(ServerIntel.jitterMillis(listOf(m(0, 100), m(1, -1))))
        val jitter = ServerIntel.jitterMillis(listOf(m(0, 100), m(1, 200)))!!
        assertEquals(50.0, jitter, 0.001)
    }

    @Test
    fun rankingProfilesPickDifferentWinners() {
        val now = 10_000_000L
        val fastFlaky = ServerIntel.Candidate(
            "fast", 60, listOf(m(now, 60), m(now, -1), m(now, -1), m(now, 55)),
        )
        val slowStable = ServerIntel.Candidate(
            "stable", 220, listOf(m(now, 220), m(now, 225), m(now, 218), m(now, 222)),
        )
        val candidates = listOf(fastFlaky, slowStable)
        assertEquals(
            "fast",
            ServerIntel.rank(candidates, ServerIntel.RankingProfile.LOW_LATENCY, now),
        )
        assertEquals(
            "stable",
            ServerIntel.rank(candidates, ServerIntel.RankingProfile.STABILITY, now),
        )
        assertEquals(
            "stable",
            ServerIntel.rank(candidates, ServerIntel.RankingProfile.BALANCED, now),
        )
    }

    @Test
    fun lowDataRequiresFreshSuccess() {
        val now = 10_000_000L
        val stale = ServerIntel.Candidate(
            "stale", 50, listOf(m(now - ServerIntel.STALE_AFTER_MILLIS - 1, 50)),
        )
        assertNull(
            ServerIntel.rank(listOf(stale), ServerIntel.RankingProfile.LOW_DATA, now),
        )
        val fresh = ServerIntel.Candidate("fresh", 90, listOf(m(now, 90)))
        assertEquals(
            "fresh",
            ServerIntel.rank(listOf(stale, fresh), ServerIntel.RankingProfile.LOW_DATA, now),
        )
    }

    @Test
    fun doctorRules() {
        val base = ServerIntel.DoctorInput(
            isRunning = false, hasSelectedServer = true, selectedIssues = emptyList(),
            recentFailures = 0, recentSuccesses = 0, networkAvailable = true,
            dnsAvailable = true, lastDelayMillis = 0,
        )
        assertEquals("not_connected", ServerIntel.diagnose(base)[0].code)
        assertEquals(
            "no_network",
            ServerIntel.diagnose(base.copy(networkAvailable = false))[0].code,
        )
        assertEquals(
            "no_server_selected",
            ServerIntel.diagnose(base.copy(hasSelectedServer = false))[0].code,
        )
        val unstable = ServerIntel.diagnose(
            base.copy(isRunning = true, recentFailures = 4, recentSuccesses = 1),
        )
        assertTrue(unstable.any { it.code == "server_unstable" })
        val insecure = ServerIntel.diagnose(
            base.copy(selectedIssues = listOf(ServerIntel.Issue.INSECURE_TLS)),
        )
        assertTrue(insecure.any { it.code == "insecure_tls" })
    }
}
