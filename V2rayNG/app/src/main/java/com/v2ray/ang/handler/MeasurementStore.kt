package com.v2ray.ang.handler

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * v6 local store for real measurements, favorites, daily traffic totals
 * and subscription change metadata. Persisted through MmkvManager
 * settings storage (multi-process safe) in a compact text encoding.
 * Contains no config secrets: GUIDs, timestamps, delays, byte counts.
 */
object MeasurementStore {

    private const val KEY_HISTORY = "pref_x_measure_history"
    private const val KEY_FAVORITES = "pref_x_favorites"
    private const val KEY_DAILY = "pref_x_daily_traffic"
    private const val KEY_DAILY_LAST = "pref_x_daily_last_session"
    private const val KEY_SUB_META = "pref_x_sub_meta"
    private const val KEY_RANKING = "pref_x_ranking_profile"
    private const val MAX_PER_SERVER = 30
    private const val MAX_DAYS = 62

    // ---- measurement history -------------------------------------------

    @Synchronized
    fun record(guid: String, delayMillis: Long, nowMillis: Long = System.currentTimeMillis()) {
        if (guid.isBlank() || delayMillis == 0L) return
        val all = decodeHistory().toMutableMap()
        val list = (all[guid].orEmpty() + ServerIntel.Measurement(nowMillis, delayMillis))
            .takeLast(MAX_PER_SERVER)
        all[guid] = list
        MmkvManager.encodeSettings(KEY_HISTORY, encodeHistory(all))
    }

    fun history(guid: String): List<ServerIntel.Measurement> =
        decodeHistory()[guid].orEmpty()

    fun allHistory(): Map<String, List<ServerIntel.Measurement>> = decodeHistory()

    @Synchronized
    fun clearHistory() {
        MmkvManager.encodeSettings(KEY_HISTORY, "")
    }

    private fun decodeHistory(): Map<String, List<ServerIntel.Measurement>> {
        val raw = MmkvManager.decodeSettingsString(KEY_HISTORY).orEmpty()
        if (raw.isBlank()) return emptyMap()
        val out = mutableMapOf<String, List<ServerIntel.Measurement>>()
        raw.split(';').forEach { entry ->
            val eq = entry.indexOf('=')
            if (eq <= 0) return@forEach
            val guid = entry.substring(0, eq)
            val items = entry.substring(eq + 1).split(',').mapNotNull { token ->
                val parts = token.split(':')
                if (parts.size != 2) null
                else {
                    val at = parts[0].toLongOrNull()
                    val delay = parts[1].toLongOrNull()
                    if (at == null || delay == null) null
                    else ServerIntel.Measurement(at, delay)
                }
            }
            if (items.isNotEmpty()) out[guid] = items
        }
        return out
    }

    private fun encodeHistory(all: Map<String, List<ServerIntel.Measurement>>): String =
        all.entries.joinToString(";") { (guid, items) ->
            guid + "=" + items.joinToString(",") { "${it.atMillis}:${it.delayMillis}" }
        }

    // ---- favorites ------------------------------------------------------

    fun favorites(): Set<String> =
        MmkvManager.decodeSettingsStringSet(KEY_FAVORITES)?.toSet().orEmpty()

    @Synchronized
    fun toggleFavorite(guid: String): Boolean {
        val current = favorites().toMutableSet()
        val nowFavorite = if (guid in current) {
            current.remove(guid); false
        } else {
            current.add(guid); true
        }
        MmkvManager.encodeSettings(KEY_FAVORITES, current)
        return nowFavorite
    }

    // ---- ranking profile ------------------------------------------------

    fun rankingProfile(): ServerIntel.RankingProfile =
        runCatching {
            ServerIntel.RankingProfile.valueOf(
                MmkvManager.decodeSettingsString(KEY_RANKING).orEmpty()
            )
        }.getOrDefault(ServerIntel.RankingProfile.BALANCED)

    fun setRankingProfile(profile: ServerIntel.RankingProfile) {
        MmkvManager.encodeSettings(KEY_RANKING, profile.name)
    }

    // ---- daily traffic (deltas of real session counters) ----------------

    data class DayTraffic(val date: String, val downloadBytes: Long, val uploadBytes: Long)

    /**
     * Called from the existing session-traffic publish point. Converts
     * cumulative session totals into per-day deltas; a totals decrease
     * means a new session started, so the whole total is the delta.
     */
    @Synchronized
    fun recordSessionTraffic(downloadBytes: Long, uploadBytes: Long) {
        val lastRaw = MmkvManager.decodeSettingsString(KEY_DAILY_LAST).orEmpty()
        val last = lastRaw.split(':').mapNotNull { it.toLongOrNull() }
        val lastDown = last.getOrElse(0) { 0L }
        val lastUp = last.getOrElse(1) { 0L }
        val deltaDown = if (downloadBytes >= lastDown) downloadBytes - lastDown else downloadBytes
        val deltaUp = if (uploadBytes >= lastUp) uploadBytes - lastUp else uploadBytes
        MmkvManager.encodeSettings(KEY_DAILY_LAST, "$downloadBytes:$uploadBytes")
        if (deltaDown <= 0L && deltaUp <= 0L) return
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val days = dailyTraffic().toMutableList()
        val index = days.indexOfFirst { it.date == today }
        if (index >= 0) {
            val day = days[index]
            days[index] = day.copy(
                downloadBytes = day.downloadBytes + deltaDown.coerceAtLeast(0L),
                uploadBytes = day.uploadBytes + deltaUp.coerceAtLeast(0L),
            )
        } else {
            days += DayTraffic(today, deltaDown.coerceAtLeast(0L), deltaUp.coerceAtLeast(0L))
        }
        val trimmed = days.sortedBy { it.date }.takeLast(MAX_DAYS)
        MmkvManager.encodeSettings(
            KEY_DAILY,
            trimmed.joinToString(";") { "${it.date}=${it.downloadBytes}:${it.uploadBytes}" },
        )
    }

    fun dailyTraffic(): List<DayTraffic> {
        val raw = MmkvManager.decodeSettingsString(KEY_DAILY).orEmpty()
        if (raw.isBlank()) return emptyList()
        return raw.split(';').mapNotNull { entry ->
            val eq = entry.indexOf('=')
            if (eq <= 0) return@mapNotNull null
            val parts = entry.substring(eq + 1).split(':')
            val down = parts.getOrNull(0)?.toLongOrNull() ?: return@mapNotNull null
            val up = parts.getOrNull(1)?.toLongOrNull() ?: return@mapNotNull null
            DayTraffic(entry.substring(0, eq), down, up)
        }.sortedBy { it.date }
    }

    @Synchronized
    fun clearDailyTraffic() {
        MmkvManager.encodeSettings(KEY_DAILY, "")
        MmkvManager.encodeSettings(KEY_DAILY_LAST, "")
    }

    // ---- subscription refresh metadata ----------------------------------

    data class SubMeta(
        val refreshedAtMillis: Long,
        val added: Int,
        val removed: Int,
        val kept: Int,
    )

    @Synchronized
    fun recordSubRefresh(subId: String, diff: ServerIntel.SubscriptionDiff) {
        if (subId.isBlank()) return
        val all = decodeSubMeta().toMutableMap()
        all[subId] = SubMeta(System.currentTimeMillis(), diff.added, diff.removed, diff.kept)
        MmkvManager.encodeSettings(
            KEY_SUB_META,
            all.entries.joinToString(";") { (id, meta) ->
                "$id=${meta.refreshedAtMillis}:${meta.added}:${meta.removed}:${meta.kept}"
            },
        )
    }

    fun subMeta(subId: String): SubMeta? = decodeSubMeta()[subId]

    private fun decodeSubMeta(): Map<String, SubMeta> {
        val raw = MmkvManager.decodeSettingsString(KEY_SUB_META).orEmpty()
        if (raw.isBlank()) return emptyMap()
        val out = mutableMapOf<String, SubMeta>()
        raw.split(';').forEach { entry ->
            val eq = entry.indexOf('=')
            if (eq <= 0) return@forEach
            val parts = entry.substring(eq + 1).split(':')
            if (parts.size != 4) return@forEach
            val values = parts.map { it.toLongOrNull() }
            if (values.any { it == null }) return@forEach
            out[entry.substring(0, eq)] = SubMeta(
                values[0]!!, values[1]!!.toInt(), values[2]!!.toInt(), values[3]!!.toInt(),
            )
        }
        return out
    }
}
