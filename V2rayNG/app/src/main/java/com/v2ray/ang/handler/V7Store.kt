package com.v2ray.ang.handler

import java.net.URLDecoder
import java.net.URLEncoder

/**
 * v7 local store: recents, labels/notes, session history, smart profiles,
 * UI customization, notification/automation preferences, per-subscription
 * intervals and events, and the comparison selection.
 *
 * Persisted through MmkvManager settings storage under `pref_x7_` keys
 * (accent uses exactly `pref_x7_accent`, which Theme.kt already reads) in
 * a compact text encoding. Contains no config secrets: GUIDs, user-chosen
 * names/labels/notes, timestamps and byte counts only. Free-text values
 * are URL-encoded so separators can never collide with content.
 */
object V7Store {

    private const val KEY_RECENT = "pref_x7_recent"
    private const val KEY_LABELS = "pref_x7_labels"
    private const val KEY_NOTES = "pref_x7_notes"
    private const val KEY_SESSIONS = "pref_x7_sessions"
    private const val KEY_PROFILES = "pref_x7_profiles"
    private const val KEY_PROFILES_SEEDED = "pref_x7_profiles_seeded"
    private const val KEY_ACTIVE_PROFILE = "pref_x7_active_profile"
    private const val KEY_ACCENT = "pref_x7_accent"
    private const val KEY_COMPACT_CARDS = "pref_x7_compact_cards"
    private const val KEY_SPEED_UNIT = "pref_x7_speed_unit"
    private const val KEY_GRAPH_RANGE_DAYS = "pref_x7_graph_range_days"
    private const val KEY_HAPTICS = "pref_x7_haptics"
    private const val KEY_ANIMATIONS = "pref_x7_animations"
    private const val KEY_CARD_VISIBILITY = "pref_x7_card_visibility"
    private const val KEY_NOTIF_ENABLED = "pref_x7_notif_enabled"
    private const val KEY_QUIET_START = "pref_x7_quiet_start"
    private const val KEY_QUIET_END = "pref_x7_quiet_end"
    private const val KEY_AUTO_HEALTH_CHECK = "pref_x7_auto_health_check"
    private const val KEY_HEALTH_INTERVAL_HOURS = "pref_x7_health_interval_hours"
    private const val KEY_TRAFFIC_WARN_GB = "pref_x7_traffic_warn_gb"
    private const val KEY_BACKUP_REMINDER_DAYS = "pref_x7_backup_reminder_days"
    private const val KEY_LAST_HEALTH_CHECK_AT = "pref_x7_last_health_check_at"
    private const val KEY_LAST_BACKUP_AT = "pref_x7_last_backup_at"
    private const val KEY_SUB_INTERVAL = "pref_x7_sub_interval_hours"
    private const val KEY_SUB_EVENTS = "pref_x7_sub_events"
    private const val KEY_COMPARE = "pref_x7_compare_selection"

    private const val MAX_RECENT = 10
    private const val MAX_SESSIONS = 200
    private const val MAX_SUB_EVENTS = 10
    private const val MAX_COMPARE = 4

    // ---- encoding helpers ----------------------------------------------

    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")

    private fun dec(value: String): String =
        runCatching { URLDecoder.decode(value, "UTF-8") }.getOrDefault(value)

    /** `enc(key)=enc(value)` entries joined by `;`. */
    private fun decodeMap(key: String): MutableMap<String, String> {
        val raw = MmkvManager.decodeSettingsString(key).orEmpty()
        if (raw.isBlank()) return mutableMapOf()
        val out = mutableMapOf<String, String>()
        raw.split(';').forEach { entry ->
            val eq = entry.indexOf('=')
            if (eq <= 0) return@forEach
            out[dec(entry.substring(0, eq))] = dec(entry.substring(eq + 1))
        }
        return out
    }

    private fun encodeMap(key: String, map: Map<String, String>) {
        MmkvManager.encodeSettings(
            key,
            map.entries.joinToString(";") { (k, v) -> "${enc(k)}=${enc(v)}" },
        )
    }

    // ---- recent servers --------------------------------------------------

    @Synchronized
    fun recordRecent(guid: String) {
        if (guid.isBlank()) return
        val updated = (listOf(guid) + recentGuids().filter { it != guid }).take(MAX_RECENT)
        MmkvManager.encodeSettings(KEY_RECENT, updated.joinToString(",") { enc(it) })
    }

    /** Most recent first, deduplicated, at most 10. */
    fun recentGuids(): List<String> {
        val raw = MmkvManager.decodeSettingsString(KEY_RECENT).orEmpty()
        if (raw.isBlank()) return emptyList()
        return raw.split(',').map { dec(it) }.filter { it.isNotBlank() }
            .distinct().take(MAX_RECENT)
    }

    // ---- labels & notes ----------------------------------------------------

    fun label(guid: String): String? = decodeMap(KEY_LABELS)[guid]?.takeIf { it.isNotBlank() }

    @Synchronized
    fun setLabel(guid: String, label: String?) {
        if (guid.isBlank()) return
        val map = decodeMap(KEY_LABELS)
        if (label.isNullOrBlank()) map.remove(guid) else map[guid] = label
        encodeMap(KEY_LABELS, map)
    }

    fun note(guid: String): String? = decodeMap(KEY_NOTES)[guid]?.takeIf { it.isNotBlank() }

    @Synchronized
    fun setNote(guid: String, note: String?) {
        if (guid.isBlank()) return
        val map = decodeMap(KEY_NOTES)
        if (note.isNullOrBlank()) map.remove(guid) else map[guid] = note
        encodeMap(KEY_NOTES, map)
    }

    fun allLabels(): Map<String, String> =
        decodeMap(KEY_LABELS).filterValues { it.isNotBlank() }

    // ---- session history ---------------------------------------------------

    @Synchronized
    fun addSession(s: V7Logic.SessionRecord) {
        val updated = (listOf(s) + sessions()).take(MAX_SESSIONS)
        MmkvManager.encodeSettings(
            KEY_SESSIONS,
            updated.joinToString(";") { session ->
                listOf(
                    session.startMillis.toString(),
                    session.endMillis.toString(),
                    enc(session.serverGuid),
                    enc(session.serverName),
                    session.downloadBytes.toString(),
                    session.uploadBytes.toString(),
                    session.interruptions.toString(),
                ).joinToString("|")
            },
        )
    }

    /** Newest first, at most 200. */
    fun sessions(): List<V7Logic.SessionRecord> {
        val raw = MmkvManager.decodeSettingsString(KEY_SESSIONS).orEmpty()
        if (raw.isBlank()) return emptyList()
        return raw.split(';').mapNotNull { entry ->
            val parts = entry.split('|')
            if (parts.size != 7) return@mapNotNull null
            val start = parts[0].toLongOrNull() ?: return@mapNotNull null
            val end = parts[1].toLongOrNull() ?: return@mapNotNull null
            val down = parts[4].toLongOrNull() ?: return@mapNotNull null
            val up = parts[5].toLongOrNull() ?: return@mapNotNull null
            val interruptions = parts[6].toIntOrNull() ?: return@mapNotNull null
            V7Logic.SessionRecord(
                startMillis = start,
                endMillis = end,
                serverGuid = dec(parts[2]),
                serverName = dec(parts[3]),
                downloadBytes = down,
                uploadBytes = up,
                interruptions = interruptions,
            )
        }.take(MAX_SESSIONS)
    }

    @Synchronized
    fun clearSessions() {
        MmkvManager.encodeSettings(KEY_SESSIONS, "")
    }

    // ---- smart profiles ------------------------------------------------------

    private fun defaultProfiles(): List<V7Logic.SmartProfile> = listOf(
        V7Logic.SmartProfile(
            "default-balanced", "Balanced",
            ServerIntel.RankingProfile.BALANCED,
            dataSaver = false, autoTest = true, pinnedGuid = null,
        ),
        V7Logic.SmartProfile(
            "default-low-latency", "Low Latency",
            ServerIntel.RankingProfile.LOW_LATENCY,
            dataSaver = false, autoTest = true, pinnedGuid = null,
        ),
        V7Logic.SmartProfile(
            "default-stability", "Stability",
            ServerIntel.RankingProfile.STABILITY,
            dataSaver = false, autoTest = true, pinnedGuid = null,
        ),
        V7Logic.SmartProfile(
            "default-low-data", "Low Data",
            ServerIntel.RankingProfile.LOW_DATA,
            dataSaver = true, autoTest = false, pinnedGuid = null,
        ),
    )

    private fun decodeProfiles(): List<V7Logic.SmartProfile> {
        val raw = MmkvManager.decodeSettingsString(KEY_PROFILES).orEmpty()
        if (raw.isBlank()) return emptyList()
        return raw.split(';').mapNotNull { entry ->
            val parts = entry.split('|')
            if (parts.size != 6) return@mapNotNull null
            val strategy = runCatching {
                ServerIntel.RankingProfile.valueOf(parts[2])
            }.getOrNull() ?: return@mapNotNull null
            V7Logic.SmartProfile(
                id = dec(parts[0]),
                name = dec(parts[1]),
                strategy = strategy,
                dataSaver = parts[3] == "1",
                autoTest = parts[4] == "1",
                pinnedGuid = dec(parts[5]).takeIf { it.isNotBlank() },
            )
        }
    }

    private fun encodeProfiles(profiles: List<V7Logic.SmartProfile>) {
        MmkvManager.encodeSettings(
            KEY_PROFILES,
            profiles.joinToString(";") { p ->
                listOf(
                    enc(p.id),
                    enc(p.name),
                    p.strategy.name,
                    if (p.dataSaver) "1" else "0",
                    if (p.autoTest) "1" else "0",
                    enc(p.pinnedGuid.orEmpty()),
                ).joinToString("|")
            },
        )
    }

    /**
     * All profiles. On first use (never seeded) the 4 defaults are
     * written; deleting every profile afterwards stays deleted.
     */
    @Synchronized
    fun profiles(): List<V7Logic.SmartProfile> {
        val existing = decodeProfiles()
        if (existing.isNotEmpty()) return existing
        if (MmkvManager.decodeSettingsBool(KEY_PROFILES_SEEDED, false)) return emptyList()
        val defaults = defaultProfiles()
        encodeProfiles(defaults)
        MmkvManager.encodeSettings(KEY_PROFILES_SEEDED, true)
        return defaults
    }

    /** Insert or replace by id. */
    @Synchronized
    fun saveProfile(p: V7Logic.SmartProfile) {
        if (p.id.isBlank()) return
        val current = profiles().toMutableList()
        val index = current.indexOfFirst { it.id == p.id }
        if (index >= 0) current[index] = p else current += p
        encodeProfiles(current)
        MmkvManager.encodeSettings(KEY_PROFILES_SEEDED, true)
    }

    @Synchronized
    fun deleteProfile(id: String) {
        encodeProfiles(profiles().filter { it.id != id })
        MmkvManager.encodeSettings(KEY_PROFILES_SEEDED, true)
        if (activeProfileId() == id) setActiveProfileId(null)
    }

    /** Replaces all profiles with the 4 defaults. */
    @Synchronized
    fun restoreDefaultProfiles() {
        val defaults = defaultProfiles()
        encodeProfiles(defaults)
        MmkvManager.encodeSettings(KEY_PROFILES_SEEDED, true)
        val active = activeProfileId()
        if (active != null && defaults.none { it.id == active }) setActiveProfileId(null)
    }

    fun activeProfileId(): String? =
        MmkvManager.decodeSettingsString(KEY_ACTIVE_PROFILE)?.takeIf { it.isNotBlank() }

    fun setActiveProfileId(id: String?) {
        MmkvManager.encodeSettings(KEY_ACTIVE_PROFILE, id?.takeIf { it.isNotBlank() }.orEmpty())
    }

    // ---- customization -------------------------------------------------------

    /** Accent name (petrol/emerald/cyan/violet/amber); Theme.kt reads this key. */
    fun accent(): String =
        MmkvManager.decodeSettingsString(KEY_ACCENT)?.trim()?.lowercase()
            ?.takeIf { it.isNotBlank() } ?: "petrol"

    fun setAccent(accent: String) {
        MmkvManager.encodeSettings(
            KEY_ACCENT,
            accent.trim().lowercase().ifBlank { "petrol" },
        )
    }

    fun compactCards(): Boolean = MmkvManager.decodeSettingsBool(KEY_COMPACT_CARDS, false)

    fun setCompactCards(compact: Boolean) {
        MmkvManager.encodeSettings(KEY_COMPACT_CARDS, compact)
    }

    fun speedUnit(): V7Logic.SpeedUnit =
        runCatching {
            V7Logic.SpeedUnit.valueOf(MmkvManager.decodeSettingsString(KEY_SPEED_UNIT).orEmpty())
        }.getOrDefault(V7Logic.SpeedUnit.KB)

    fun setSpeedUnit(unit: V7Logic.SpeedUnit) {
        MmkvManager.encodeSettings(KEY_SPEED_UNIT, unit.name)
    }

    /** One of 7 / 30 / 62. */
    fun graphRangeDays(): Int =
        MmkvManager.decodeSettingsInt(KEY_GRAPH_RANGE_DAYS, 7)
            .takeIf { it == 7 || it == 30 || it == 62 } ?: 7

    fun setGraphRangeDays(days: Int) {
        MmkvManager.encodeSettings(
            KEY_GRAPH_RANGE_DAYS,
            if (days == 7 || days == 30 || days == 62) days else 7,
        )
    }

    fun haptics(): Boolean = MmkvManager.decodeSettingsBool(KEY_HAPTICS, true)

    fun setHaptics(enabled: Boolean) {
        MmkvManager.encodeSettings(KEY_HAPTICS, enabled)
    }

    fun animations(): Boolean = MmkvManager.decodeSettingsBool(KEY_ANIMATIONS, true)

    fun setAnimations(enabled: Boolean) {
        MmkvManager.encodeSettings(KEY_ANIMATIONS, enabled)
    }

    fun cardVisible(card: String): Boolean =
        // Precision-minimal Home: only diagnostics + subscription cards
        // show by default; history/profiles are opt-in via Customize.
        decodeMap(KEY_CARD_VISIBILITY)[card]?.let { it == "1" }
            ?: (card == "diagnostics" || card == "subscription")

    @Synchronized
    fun setCardVisible(card: String, visible: Boolean) {
        if (card.isBlank()) return
        val map = decodeMap(KEY_CARD_VISIBILITY)
        map[card] = if (visible) "1" else "0"
        encodeMap(KEY_CARD_VISIBILITY, map)
    }

    // ---- notifications --------------------------------------------------------

    fun notifEnabled(kind: String): Boolean =
        decodeMap(KEY_NOTIF_ENABLED)[kind]?.let { it == "1" } ?: true

    @Synchronized
    fun setNotifEnabled(kind: String, enabled: Boolean) {
        if (kind.isBlank()) return
        val map = decodeMap(KEY_NOTIF_ENABLED)
        map[kind] = if (enabled) "1" else "0"
        encodeMap(KEY_NOTIF_ENABLED, map)
    }

    fun quietStart(): Int = MmkvManager.decodeSettingsInt(KEY_QUIET_START, 23)

    fun quietEnd(): Int = MmkvManager.decodeSettingsInt(KEY_QUIET_END, 7)

    fun setQuiet(startHour: Int, endHour: Int) {
        MmkvManager.encodeSettings(KEY_QUIET_START, startHour.coerceIn(0, 23))
        MmkvManager.encodeSettings(KEY_QUIET_END, endHour.coerceIn(0, 23))
    }

    // ---- automation -------------------------------------------------------------

    fun autoHealthCheck(): Boolean =
        MmkvManager.decodeSettingsBool(KEY_AUTO_HEALTH_CHECK, false)

    fun setAutoHealthCheck(enabled: Boolean) {
        MmkvManager.encodeSettings(KEY_AUTO_HEALTH_CHECK, enabled)
    }

    fun healthIntervalHours(): Int =
        MmkvManager.decodeSettingsInt(KEY_HEALTH_INTERVAL_HOURS, 12).coerceAtLeast(1)

    fun setHealthIntervalHours(hours: Int) {
        MmkvManager.encodeSettings(KEY_HEALTH_INTERVAL_HOURS, hours.coerceAtLeast(1))
    }

    /** 0 = off. */
    fun trafficWarnGb(): Int =
        MmkvManager.decodeSettingsInt(KEY_TRAFFIC_WARN_GB, 0).coerceAtLeast(0)

    fun setTrafficWarnGb(gb: Int) {
        MmkvManager.encodeSettings(KEY_TRAFFIC_WARN_GB, gb.coerceAtLeast(0))
    }

    /** 0 = off. */
    fun backupReminderDays(): Int =
        MmkvManager.decodeSettingsInt(KEY_BACKUP_REMINDER_DAYS, 0).coerceAtLeast(0)

    fun setBackupReminderDays(days: Int) {
        MmkvManager.encodeSettings(KEY_BACKUP_REMINDER_DAYS, days.coerceAtLeast(0))
    }

    fun lastHealthCheckAt(): Long =
        MmkvManager.decodeSettingsLong(KEY_LAST_HEALTH_CHECK_AT, 0L)

    fun setLastHealthCheckAt(atMillis: Long) {
        MmkvManager.encodeSettings(KEY_LAST_HEALTH_CHECK_AT, atMillis)
    }

    fun lastBackupAt(): Long = MmkvManager.decodeSettingsLong(KEY_LAST_BACKUP_AT, 0L)

    fun setLastBackupAt(atMillis: Long) {
        MmkvManager.encodeSettings(KEY_LAST_BACKUP_AT, atMillis)
    }

    // ---- subscriptions -------------------------------------------------------------

    /** Per-subscription refresh interval; 0 = use the app default. */
    fun subIntervalHours(subId: String): Int =
        decodeMap(KEY_SUB_INTERVAL)[subId]?.toIntOrNull()?.coerceAtLeast(0) ?: 0

    @Synchronized
    fun setSubIntervalHours(subId: String, hours: Int) {
        if (subId.isBlank()) return
        val map = decodeMap(KEY_SUB_INTERVAL)
        if (hours <= 0) map.remove(subId) else map[subId] = hours.toString()
        encodeMap(KEY_SUB_INTERVAL, map)
    }

    private data class SubEvent(
        val subId: String,
        val atMillis: Long,
        val ok: Boolean,
        val summary: String,
    )

    private fun decodeSubEvents(): List<SubEvent> {
        val raw = MmkvManager.decodeSettingsString(KEY_SUB_EVENTS).orEmpty()
        if (raw.isBlank()) return emptyList()
        return raw.split(';').mapNotNull { entry ->
            val parts = entry.split('|')
            if (parts.size != 4) return@mapNotNull null
            val at = parts[1].toLongOrNull() ?: return@mapNotNull null
            SubEvent(dec(parts[0]), at, parts[2] == "1", dec(parts[3]))
        }
    }

    @Synchronized
    fun recordSubEvent(subId: String, ok: Boolean, summary: String) {
        if (subId.isBlank()) return
        val event = SubEvent(subId, System.currentTimeMillis(), ok, summary)
        val existing = decodeSubEvents()
        // Keep the newest 10 for this subscription, all events for others.
        val keptForSub = (listOf(event) + existing.filter { it.subId == subId })
            .take(MAX_SUB_EVENTS)
        val keptOthers = existing.filter { it.subId != subId }
        MmkvManager.encodeSettings(
            KEY_SUB_EVENTS,
            (keptForSub + keptOthers).joinToString(";") { e ->
                listOf(
                    enc(e.subId),
                    e.atMillis.toString(),
                    if (e.ok) "1" else "0",
                    enc(e.summary),
                ).joinToString("|")
            },
        )
    }

    /** (atMillis, ok, summary), newest first, at most 10. */
    fun subEvents(subId: String): List<Triple<Long, Boolean, String>> =
        decodeSubEvents()
            .filter { it.subId == subId }
            .sortedByDescending { it.atMillis }
            .take(MAX_SUB_EVENTS)
            .map { Triple(it.atMillis, it.ok, it.summary) }

    // ---- comparison selection -------------------------------------------------------

    fun compareSelection(): Set<String> =
        MmkvManager.decodeSettingsStringSet(KEY_COMPARE)?.toSet().orEmpty()

    /**
     * Toggles [guid] in the comparison selection (max 4). Returns false
     * when the selection is full and [guid] is not already in it.
     */
    @Synchronized
    fun toggleCompare(guid: String): Boolean {
        if (guid.isBlank()) return false
        val current = compareSelection().toMutableSet()
        if (guid in current) {
            current.remove(guid)
        } else {
            if (current.size >= MAX_COMPARE) return false
            current.add(guid)
        }
        MmkvManager.encodeSettings(KEY_COMPARE, current)
        return true
    }

    @Synchronized
    fun clearCompare() {
        MmkvManager.encodeSettings(KEY_COMPARE, mutableSetOf<String>())
    }
}
