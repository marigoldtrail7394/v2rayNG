package com.v2ray.ang.handler

import com.v2ray.ang.dto.entities.ProfileItem
import java.security.MessageDigest

/**
 * Persists [QualityScoring.Record]s in MMKV, keyed by a fingerprint of the
 * config itself (not its GUID), so history survives subscription updates
 * that re-issue GUIDs for the same server. Only the SHA-256 hash is stored
 * as the key; no config contents are written here.
 */
object QualityScoreManager {

    private const val KEY_PREFIX = "x_quality_"

    fun fingerprint(profile: ProfileItem): String {
        val identity = profile.duplicateIdentity().toString()
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(identity.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(32)
    }

    fun recordFor(profile: ProfileItem): QualityScoring.Record? =
        decode(MmkvManager.decodeSettingsString(KEY_PREFIX + fingerprint(profile)))

    /** Decayed 0..100 score for display/sort, or null when never tested. */
    fun displayScore(profile: ProfileItem, nowMillis: Long = System.currentTimeMillis()): Int? =
        QualityScoring.displayScore(recordFor(profile), nowMillis)

    /**
     * Record one quality probe round and return the blended score.
     * [samples] are repeated real-delay results (<= 0 = failed probe);
     * [payloadMillis] is the small-payload fetch time (<= 0 = not measured).
     */
    fun recordProbe(
        profile: ProfileItem,
        samples: List<Long>,
        payloadMillis: Long,
        payloadBytes: Int,
        nowMillis: Long = System.currentTimeMillis(),
    ): Double {
        val previous = recordFor(profile)
        val fresh = QualityScoring.probeScore(samples, payloadMillis, payloadBytes)
        val blended = QualityScoring.blend(previous, fresh, nowMillis)
        val successes = samples.filter { it > 0L }
        val median = if (successes.isEmpty()) -1L
        else QualityScoring.median(successes).toLong()
        val record = QualityScoring.Record(
            score = blended,
            tests = (previous?.tests ?: 0) + 1,
            failures = (previous?.failures ?: 0) + (samples.size - successes.size),
            lastTestedMillis = nowMillis,
            lastDelayMillis = median,
            jitterMillis = if (successes.isEmpty()) 0.0
            else QualityScoring.stdDev(successes, QualityScoring.median(successes)),
            payloadKbps = if (payloadMillis > 0L && payloadBytes > 0)
                payloadBytes * 8.0 / payloadMillis else 0.0,
        )
        MmkvManager.encodeSettings(KEY_PREFIX + fingerprint(profile), encode(record))
        return blended
    }

    private fun encode(record: QualityScoring.Record): String = listOf(
        record.score, record.tests, record.failures, record.lastTestedMillis,
        record.lastDelayMillis, record.jitterMillis, record.payloadKbps,
    ).joinToString(",")

    private fun decode(raw: String?): QualityScoring.Record? {
        val parts = raw?.split(",") ?: return null
        if (parts.size != 7) return null
        return try {
            QualityScoring.Record(
                score = parts[0].toDouble(),
                tests = parts[1].toInt(),
                failures = parts[2].toInt(),
                lastTestedMillis = parts[3].toLong(),
                lastDelayMillis = parts[4].toLong(),
                jitterMillis = parts[5].toDouble(),
                payloadKbps = parts[6].toDouble(),
            )
        } catch (_: NumberFormatException) {
            null
        }
    }
}
