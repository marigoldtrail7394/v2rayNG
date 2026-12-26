package com.v2ray.ang.handler

import com.v2ray.ang.dto.entities.ProfileItem
import java.security.MessageDigest
import kotlin.math.sqrt

/**
 * v6 intelligent-configuration core: pure, deterministic logic only.
 *
 * Everything here works on data the app already measured or parsed.
 * Nothing invents latency, uptime, or reliability: unmeasured servers
 * score null, stale measurements are labeled stale, and the doctor
 * reports confidence instead of certainty.
 */
object ServerIntel {

    // ------------------------------------------------------------------
    // Fingerprinting / duplicate & change detection
    // ------------------------------------------------------------------

    /**
     * Stable fingerprint of everything that affects the connection.
     * Remarks, subscription id and timestamps are excluded, so the same
     * server re-imported under a new name keeps its fingerprint.
     */
    fun fingerprint(profile: ProfileItem): String {
        val id = profile.duplicateIdentity()
        val parts = listOf(
            id.configType.name, id.server, id.serverPort, id.password, id.method,
            id.flow, id.username, id.network, id.headerType, id.host, id.path,
            id.seed, id.kcpMtu?.toString(), id.kcpTti?.toString(), id.quicSecurity,
            id.quicKey, id.mode, id.serviceName, id.authority, id.xhttpMode,
            id.xhttpExtra, id.finalMask, id.security, id.sni, id.alpn,
            id.fingerPrint, id.insecure?.toString(), id.echConfigList,
            id.verifyPeerCertByName, id.pinnedCA256, id.publicKey, id.shortId,
            id.spiderX, id.secretKey, id.preSharedKey, id.localAddress,
            id.reserved, id.mtu?.toString(), id.remoteDNS, id.obfsPassword,
            id.portHopping, id.bandwidthDown, id.bandwidthUp,
            id.policyGroupType, id.policyGroupFilter, id.proxyChainProfiles,
            id.browserDialerMode,
        )
        val normalized = parts.joinToString("") { it?.trim()?.lowercase().orEmpty() }
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(normalized.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    /** Groups of GUIDs sharing one fingerprint; only true duplicates. */
    fun duplicateGroups(profiles: Map<String, ProfileItem>): List<List<String>> =
        profiles.entries
            .groupBy { fingerprint(it.value) }
            .values
            .filter { it.size > 1 }
            .map { group -> group.map { it.key } }

    data class SubscriptionDiff(val added: Int, val removed: Int, val kept: Int)

    fun subscriptionDiff(before: Set<String>, after: Set<String>): SubscriptionDiff =
        SubscriptionDiff(
            added = (after - before).size,
            removed = (before - after).size,
            kept = (before intersect after).size,
        )

    // ------------------------------------------------------------------
    // Validation & security warnings (understandable, no secrets echoed)
    // ------------------------------------------------------------------

    enum class Issue { MISSING_SERVER, BAD_PORT, MISSING_CREDENTIAL, INSECURE_TLS, NO_SNI }

    fun validate(profile: ProfileItem): List<Issue> {
        val issues = mutableListOf<Issue>()
        val type = profile.configType.name
        if (type != "CUSTOM" && profile.server.isNullOrBlank()) issues += Issue.MISSING_SERVER
        val port = profile.serverPort?.toIntOrNull()
        if (type != "CUSTOM" && (port == null || port !in 1..65535)) issues += Issue.BAD_PORT
        val needsCredential = type in setOf("VMESS", "VLESS", "TROJAN", "SHADOWSOCKS", "HYSTERIA2")
        if (needsCredential && profile.password.isNullOrBlank()) issues += Issue.MISSING_CREDENTIAL
        if (profile.insecure == true) issues += Issue.INSECURE_TLS
        if (profile.security.equals("tls", ignoreCase = true) &&
            profile.sni.isNullOrBlank() && profile.host.isNullOrBlank()
        ) issues += Issue.NO_SNI
        return issues
    }

    /** Host-only mask for subscription URLs: scheme + host, path/token hidden. */
    fun maskUrl(url: String): String {
        val trimmed = url.trim()
        val schemeEnd = trimmed.indexOf("://")
        if (schemeEnd < 0) return "•••"
        val rest = trimmed.substring(schemeEnd + 3)
        val host = rest.substringBefore('/').substringBefore('?').substringBefore('@')
            .ifBlank { rest.substringAfter('@').substringBefore('/') }
        if (host.isBlank()) return "•••"
        return trimmed.substring(0, schemeEnd + 3) + host + "/•••"
    }

    // ------------------------------------------------------------------
    // Measurements, health score, jitter
    // ------------------------------------------------------------------

    /** One real measurement. delayMillis <= 0 means the probe failed. */
    data class Measurement(val atMillis: Long, val delayMillis: Long) {
        val success: Boolean get() = delayMillis > 0L
    }

    enum class Freshness { UNMEASURED, FRESH, STALE }

    const val STALE_AFTER_MILLIS: Long = 24L * 60 * 60 * 1000

    fun freshness(history: List<Measurement>, nowMillis: Long): Freshness {
        val last = history.maxByOrNull { it.atMillis } ?: return Freshness.UNMEASURED
        return if (nowMillis - last.atMillis <= STALE_AFTER_MILLIS) Freshness.FRESH
        else Freshness.STALE
    }

    /**
     * Transparent health score 0..100, or null when never measured.
     * 50% latency (last successful delay: 50ms->100, 1000ms->0, linear),
     * 35% success rate over stored history, 15% recency (full within
     * 1h, zero at 24h+). Formula is fixed and documented; inputs are
     * only real stored measurements.
     */
    fun healthScore(history: List<Measurement>, nowMillis: Long): Int? {
        if (history.isEmpty()) return null
        val lastSuccess = history.filter { it.success }.maxByOrNull { it.atMillis }
        val latencyPart = if (lastSuccess == null) 0.0 else {
            val d = lastSuccess.delayMillis.toDouble()
            ((1000.0 - d) / 950.0).coerceIn(0.0, 1.0) * 50.0
        }
        val successPart = history.count { it.success }.toDouble() / history.size * 35.0
        val ageMillis = (nowMillis - history.maxOf { it.atMillis }).coerceAtLeast(0L)
        val recencyPart = when {
            ageMillis <= 3_600_000L -> 15.0
            ageMillis >= STALE_AFTER_MILLIS -> 0.0
            else -> 15.0 * (1.0 - (ageMillis - 3_600_000L).toDouble() /
                (STALE_AFTER_MILLIS - 3_600_000L))
        }
        return (latencyPart + successPart + recencyPart).toInt().coerceIn(0, 100)
    }

    /** Jitter = population stdev of successful delays; null under 2 samples. */
    fun jitterMillis(history: List<Measurement>): Double? {
        val delays = history.filter { it.success }.map { it.delayMillis.toDouble() }
        if (delays.size < 2) return null
        val mean = delays.average()
        return sqrt(delays.sumOf { (it - mean) * (it - mean) } / delays.size)
    }

    fun averageDelay(history: List<Measurement>): Double? =
        history.filter { it.success }.map { it.delayMillis.toDouble() }
            .takeIf { it.isNotEmpty() }?.average()

    // ------------------------------------------------------------------
    // Ranking profiles (manual override always wins; no silent switch)
    // ------------------------------------------------------------------

    enum class RankingProfile { BALANCED, LOW_LATENCY, STABILITY, LOW_DATA }

    data class Candidate(
        val guid: String,
        val lastDelayMillis: Long,
        val history: List<Measurement>,
    )

    /**
     * Picks a GUID from measured candidates, or null if none qualify.
     * LOW_DATA never triggers probes: it only considers candidates with
     * a fresh successful measurement and prefers the healthiest, so the
     * caller can skip testing every server.
     */
    fun rank(
        candidates: List<Candidate>,
        profile: RankingProfile,
        nowMillis: Long,
    ): String? {
        val measured = candidates.filter { it.history.isNotEmpty() || it.lastDelayMillis > 0L }
        if (measured.isEmpty()) return null
        return when (profile) {
            RankingProfile.LOW_LATENCY ->
                measured.filter { it.lastDelayMillis > 0L }
                    .minByOrNull { it.lastDelayMillis }?.guid
            RankingProfile.STABILITY ->
                measured.maxWithOrNull(
                    compareBy<Candidate> { successRate(it.history) }
                        .thenBy { -(jitterMillis(it.history) ?: Double.MAX_VALUE) }
                        .thenBy { healthScore(it.history, nowMillis) ?: -1 }
                )?.guid
            RankingProfile.BALANCED ->
                measured.maxByOrNull { healthScore(it.history, nowMillis) ?: -1 }?.guid
            RankingProfile.LOW_DATA ->
                measured.filter {
                    freshness(it.history, nowMillis) == Freshness.FRESH &&
                        it.history.maxByOrNull { m -> m.atMillis }?.success == true
                }.maxByOrNull { healthScore(it.history, nowMillis) ?: -1 }?.guid
        }
    }

    private fun successRate(history: List<Measurement>): Double =
        if (history.isEmpty()) 0.0
        else history.count { it.success }.toDouble() / history.size

    // ------------------------------------------------------------------
    // Local rule-based Network Doctor (no cloud, no certainty claims)
    // ------------------------------------------------------------------

    enum class Confidence { LOW, MEDIUM, HIGH }

    data class Diagnosis(
        val code: String,
        val confidence: Confidence,
    )

    data class DoctorInput(
        val isRunning: Boolean,
        val hasSelectedServer: Boolean,
        val selectedIssues: List<Issue>,
        val recentFailures: Int,
        val recentSuccesses: Int,
        val networkAvailable: Boolean,
        val dnsAvailable: Boolean?,
        val lastDelayMillis: Long,
    )

    /**
     * Returns diagnosis codes in priority order; UI maps codes to
     * localized explanation + safe steps. Rules only, fully offline.
     */
    fun diagnose(input: DoctorInput): List<Diagnosis> {
        val out = mutableListOf<Diagnosis>()
        if (!input.networkAvailable) {
            out += Diagnosis("no_network", Confidence.HIGH)
            return out
        }
        if (!input.hasSelectedServer) {
            out += Diagnosis("no_server_selected", Confidence.HIGH)
            return out
        }
        if (Issue.MISSING_SERVER in input.selectedIssues ||
            Issue.BAD_PORT in input.selectedIssues ||
            Issue.MISSING_CREDENTIAL in input.selectedIssues
        ) {
            out += Diagnosis("invalid_config", Confidence.HIGH)
        }
        if (Issue.INSECURE_TLS in input.selectedIssues) {
            out += Diagnosis("insecure_tls", Confidence.HIGH)
        }
        if (input.dnsAvailable == false) {
            out += Diagnosis("dns_unavailable", Confidence.MEDIUM)
        }
        val total = input.recentFailures + input.recentSuccesses
        if (total >= 3 && input.recentFailures.toDouble() / total >= 0.6) {
            out += Diagnosis("server_unstable", Confidence.MEDIUM)
        }
        if (input.isRunning && input.lastDelayMillis > 600L) {
            out += Diagnosis("high_latency", Confidence.MEDIUM)
        }
        if (out.isEmpty()) {
            out += Diagnosis(
                if (input.isRunning) "looks_healthy" else "not_connected",
                Confidence.LOW,
            )
        }
        return out
    }
}
