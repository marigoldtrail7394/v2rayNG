package com.v2ray.ang.handler

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * v7 pure logic: session/traffic summaries, export formatting, server
 * comparison, duplicate cleanup planning, diagnostics, quiet hours and
 * change counting. Deterministic and side-effect free; persistence lives
 * in [V7Store]. Nothing here invents measurements: unknown inputs stay
 * null / NOT_TESTED instead of being guessed.
 */
object V7Logic {

    // ------------------------------------------------------------------
    // Sessions & smart profiles
    // ------------------------------------------------------------------

    data class SessionRecord(
        val startMillis: Long,
        val endMillis: Long,
        val serverGuid: String,
        val serverName: String,
        val downloadBytes: Long,
        val uploadBytes: Long,
        val interruptions: Int,
    ) {
        val durationMillis: Long get() = (endMillis - startMillis).coerceAtLeast(0L)
    }

    data class SmartProfile(
        val id: String,
        val name: String,
        val strategy: ServerIntel.RankingProfile,
        val dataSaver: Boolean,
        val autoTest: Boolean,
        val pinnedGuid: String?,
    )

    /** count, total duration millis, total traffic bytes (down + up). */
    fun sessionSummary(sessions: List<SessionRecord>): Triple<Int, Long, Long> =
        Triple(
            sessions.size,
            sessions.sumOf { it.durationMillis },
            sessions.sumOf { it.downloadBytes + it.uploadBytes },
        )

    // ------------------------------------------------------------------
    // Speed formatting
    // ------------------------------------------------------------------

    enum class SpeedUnit { BYTES, KB, MBPS }

    fun formatSpeed(bytesPerSecond: Long, unit: SpeedUnit): String {
        val bps = bytesPerSecond.coerceAtLeast(0L)
        return when (unit) {
            SpeedUnit.BYTES -> "$bps B/s"
            SpeedUnit.KB -> String.format(Locale.US, "%.1f KB/s", bps / 1024.0)
            SpeedUnit.MBPS -> String.format(Locale.US, "%.1f Mbps", bps * 8.0 / 1_000_000.0)
        }
    }

    // ------------------------------------------------------------------
    // Traffic aggregation
    // ------------------------------------------------------------------

    /**
     * Sum of (download, upload) over the [windowDays]-day window ending on
     * [today] inclusive. Dates are `yyyy-MM-dd`, so lexicographic string
     * comparison is chronological once the cutoff date is computed.
     */
    fun aggregateTraffic(
        days: List<MeasurementStore.DayTraffic>,
        windowDays: Int,
        today: String,
    ): Pair<Long, Long> {
        if (windowDays <= 0) return 0L to 0L
        val format = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
        val todayDate = runCatching { format.parse(today) }.getOrNull() ?: return 0L to 0L
        val cutoff = Calendar.getInstance().apply {
            time = todayDate
            add(Calendar.DAY_OF_YEAR, -(windowDays - 1))
        }
        val cutoffDate = format.format(cutoff.time)
        var down = 0L
        var up = 0L
        days.forEach { day ->
            if (day.date >= cutoffDate && day.date <= today) {
                down += day.downloadBytes
                up += day.uploadBytes
            }
        }
        return down to up
    }

    // ------------------------------------------------------------------
    // Export (CSV / JSON), with proper escaping of names
    // ------------------------------------------------------------------

    private fun csvField(value: String): String =
        if (value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
            "\"" + value.replace("\"", "\"\"") + "\""
        } else {
            value
        }

    private fun jsonString(value: String): String = buildString {
        append('"')
        value.forEach { c ->
            when (c) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> if (c.code < 0x20) append(String.format(Locale.US, "\\u%04x", c.code))
                else append(c)
            }
        }
        append('"')
    }

    fun sessionsToCsv(sessions: List<SessionRecord>): String = buildString {
        append("startMillis,endMillis,durationMillis,serverGuid,serverName,")
        append("downloadBytes,uploadBytes,interruptions")
        sessions.forEach { s ->
            append('\n')
            append(s.startMillis).append(',')
            append(s.endMillis).append(',')
            append(s.durationMillis).append(',')
            append(csvField(s.serverGuid)).append(',')
            append(csvField(s.serverName)).append(',')
            append(s.downloadBytes).append(',')
            append(s.uploadBytes).append(',')
            append(s.interruptions)
        }
    }

    fun sessionsToJson(sessions: List<SessionRecord>): String =
        sessions.joinToString(prefix = "[", postfix = "]", separator = ",") { s ->
            "{" +
                "\"startMillis\":${s.startMillis}," +
                "\"endMillis\":${s.endMillis}," +
                "\"durationMillis\":${s.durationMillis}," +
                "\"serverGuid\":${jsonString(s.serverGuid)}," +
                "\"serverName\":${jsonString(s.serverName)}," +
                "\"downloadBytes\":${s.downloadBytes}," +
                "\"uploadBytes\":${s.uploadBytes}," +
                "\"interruptions\":${s.interruptions}" +
                "}"
        }

    fun trafficToCsv(days: List<MeasurementStore.DayTraffic>): String = buildString {
        append("date,downloadBytes,uploadBytes")
        days.sortedBy { it.date }.forEach { day ->
            append('\n')
            append(csvField(day.date)).append(',')
            append(day.downloadBytes).append(',')
            append(day.uploadBytes)
        }
    }

    // ------------------------------------------------------------------
    // Server comparison
    // ------------------------------------------------------------------

    data class CompareEntry(
        val guid: String,
        val name: String,
        val health: Int?,
        val avgDelay: Double?,
        val jitter: Double?,
        val successRate: Double?,
        val failures: Int,
        val lastMeasuredAt: Long?,
        val confidence: String,
    )

    /**
     * Builds one comparison row from real stored measurements only.
     * Confidence: "none" when unmeasured, "high" with 5+ samples whose
     * newest is within 24h, "medium" with 2+ samples within 7 days,
     * otherwise "low".
     */
    fun compareEntry(
        guid: String,
        name: String,
        history: List<ServerIntel.Measurement>,
        nowMillis: Long,
    ): CompareEntry {
        val lastMeasuredAt = history.maxOfOrNull { it.atMillis }
        val ageMillis = lastMeasuredAt?.let { (nowMillis - it).coerceAtLeast(0L) }
        val confidence = when {
            history.isEmpty() || ageMillis == null -> "none"
            history.size >= 5 && ageMillis <= ServerIntel.STALE_AFTER_MILLIS -> "high"
            history.size >= 2 && ageMillis <= 7 * ServerIntel.STALE_AFTER_MILLIS -> "medium"
            else -> "low"
        }
        return CompareEntry(
            guid = guid,
            name = name,
            health = ServerIntel.healthScore(history, nowMillis),
            avgDelay = ServerIntel.averageDelay(history),
            jitter = ServerIntel.jitterMillis(history),
            successRate = if (history.isEmpty()) null
            else history.count { it.success }.toDouble() / history.size,
            failures = history.count { !it.success },
            lastMeasuredAt = lastMeasuredAt,
            confidence = confidence,
        )
    }

    /** Health descending (unmeasured last), then average delay ascending. */
    fun rankComparison(entries: List<CompareEntry>): List<CompareEntry> =
        entries.sortedWith(
            compareBy<CompareEntry> { it.health == null }
                .thenByDescending { it.health ?: Int.MIN_VALUE }
                .thenBy { it.avgDelay ?: Double.MAX_VALUE }
                .thenBy { it.name }
        )

    // ------------------------------------------------------------------
    // Duplicate cleanup & change detection
    // ------------------------------------------------------------------

    /**
     * GUIDs safe to delete from duplicate [groups]: every member except
     * the keeper of each group. The keeper is [keepGuid] when it belongs
     * to the group, otherwise the group's first member.
     */
    fun duplicateDeletePlan(groups: List<List<String>>, keepGuid: String?): List<String> =
        groups.flatMap { group ->
            if (group.size <= 1) {
                emptyList()
            } else {
                val keeper = if (keepGuid != null && keepGuid in group) keepGuid else group.first()
                group.filter { it != keeper }
            }
        }.distinct()

    /** Same GUID present in both maps but with a different fingerprint. */
    fun modifiedCount(before: Map<String, String>, after: Map<String, String>): Int =
        before.keys.count { guid -> after[guid]?.let { it != before[guid] } == true }

    // ------------------------------------------------------------------
    // Diagnostics (honest NOT_TESTED when an input was not measured)
    // ------------------------------------------------------------------

    enum class DiagStatus { HEALTHY, WARNING, FAILED, NOT_TESTED }

    data class DiagResult(
        val code: String,
        val status: DiagStatus,
        val evidence: String,
        val atMillis: Long,
    )

    data class DiagInput(
        val networkAvailable: Boolean,
        val dnsResolved: Boolean?,
        val dnsMillis: Long?,
        val engineRunning: Boolean,
        val hasSelectedServer: Boolean,
        val selectedIssues: List<ServerIntel.Issue>,
        val endpointDelayMillis: Long?,
        val freeStorageMb: Long,
    )

    fun runDiagnostics(input: DiagInput, nowMillis: Long): List<DiagResult> {
        fun result(code: String, status: DiagStatus, evidence: String) =
            DiagResult(code, status, evidence, nowMillis)

        val connectivity = if (input.networkAvailable) {
            result("connectivity", DiagStatus.HEALTHY, "network available")
        } else {
            result("connectivity", DiagStatus.FAILED, "no network available")
        }

        val dns = when (input.dnsResolved) {
            null -> result("dns", DiagStatus.NOT_TESTED, "dns not tested")
            true -> result(
                "dns", DiagStatus.HEALTHY,
                input.dnsMillis?.let { "dns resolved in $it ms" } ?: "dns resolved",
            )
            false -> result(
                "dns", DiagStatus.FAILED,
                input.dnsMillis?.let { "dns resolution failed after $it ms" }
                    ?: "dns resolution failed",
            )
        }

        val engine = if (input.engineRunning) {
            result("engine", DiagStatus.HEALTHY, "engine running")
        } else {
            result("engine", DiagStatus.WARNING, "engine not running")
        }

        val fatalIssues = input.selectedIssues.filter {
            it == ServerIntel.Issue.MISSING_SERVER ||
                it == ServerIntel.Issue.BAD_PORT ||
                it == ServerIntel.Issue.MISSING_CREDENTIAL
        }
        val config = when {
            !input.hasSelectedServer ->
                result("config", DiagStatus.FAILED, "no server selected")
            fatalIssues.isNotEmpty() -> result(
                "config", DiagStatus.FAILED,
                "selected config issues: " + fatalIssues.joinToString(", ") { it.name },
            )
            ServerIntel.Issue.NO_SNI in input.selectedIssues ->
                result("config", DiagStatus.WARNING, "selected config has no SNI")
            else -> result("config", DiagStatus.HEALTHY, "selected config looks valid")
        }

        val tls = when {
            !input.hasSelectedServer ->
                result("tls", DiagStatus.NOT_TESTED, "no server selected")
            ServerIntel.Issue.INSECURE_TLS in input.selectedIssues -> result(
                "tls", DiagStatus.FAILED,
                "insecure TLS: certificate verification is off",
            )
            ServerIntel.Issue.NO_SNI in input.selectedIssues ->
                result("tls", DiagStatus.WARNING, "no SNI in selected config")
            else -> result("tls", DiagStatus.HEALTHY, "no TLS issues in selected config")
        }

        val endpointDelay = input.endpointDelayMillis
        val endpoint = when {
            endpointDelay == null ->
                result("endpoint", DiagStatus.NOT_TESTED, "endpoint not tested")
            endpointDelay <= 0L ->
                result("endpoint", DiagStatus.FAILED, "endpoint probe failed")
            endpointDelay <= 600L ->
                result("endpoint", DiagStatus.HEALTHY, "endpoint delay $endpointDelay ms")
            else ->
                result("endpoint", DiagStatus.WARNING, "endpoint delay $endpointDelay ms")
        }

        val storage = when {
            input.freeStorageMb < 100L -> result(
                "storage", DiagStatus.FAILED, "${input.freeStorageMb} MB free",
            )
            input.freeStorageMb < 500L -> result(
                "storage", DiagStatus.WARNING, "${input.freeStorageMb} MB free",
            )
            else -> result("storage", DiagStatus.HEALTHY, "${input.freeStorageMb} MB free")
        }

        return listOf(connectivity, dns, engine, config, tls, endpoint, storage)
    }

    // ------------------------------------------------------------------
    // Quiet hours
    // ------------------------------------------------------------------

    /**
     * True when [hour] falls in [startHour, endHour), wrapping past
     * midnight (e.g. 23 -> 7). start == end means quiet hours are off.
     */
    fun inQuietHours(hour: Int, startHour: Int, endHour: Int): Boolean {
        fun norm(h: Int) = ((h % 24) + 24) % 24
        val h = norm(hour)
        val start = norm(startHour)
        val end = norm(endHour)
        if (start == end) return false
        return if (start < end) h in start until end else h >= start || h < end
    }

    // ---- system UI state mapping (QS tile / notification) -------------

    /** Tile state name from real service state; never stale-guessed. */
    fun tileStateName(isRunning: Boolean): String =
        if (isRunning) "active" else "inactive"

    /** Notification title hierarchy: status > server > app name. */
    fun notificationTitle(serverName: String?, appName: String): String {
        val server = serverName?.trim().orEmpty()
        return if (server.isNotBlank()) "متصل · $server" else appName
    }

    /** HH:MM:SS duration, clamped at zero. */
    fun formatDuration(totalSeconds: Long): String {
        val sec = totalSeconds.coerceAtLeast(0L)
        return "%02d:%02d:%02d".format(sec / 3600, (sec % 3600) / 60, sec % 60)
    }
}
