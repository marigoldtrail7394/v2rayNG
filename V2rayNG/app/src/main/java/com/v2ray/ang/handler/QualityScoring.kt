package com.v2ray.ang.handler

import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Real quality score for a config, from measured probes only.
 *
 * A low ping alone does not mean a usable config: some servers answer one
 * probe fast, then drop connections so a photo never downloads. The score
 * therefore combines, from repeated real probes through the outbound:
 *  - success rate (35): how many probes actually completed
 *  - median delay (30): typical latency, log-scaled
 *  - jitter (15): spread of the samples relative to the median
 *  - payload throughput (20): time to fetch a small real payload
 *
 * History is blended in and decays with a 7-day half-life, so an old good
 * score fades instead of pinning a now-dead config at the top forever;
 * retesting refreshes it. Nothing here invents numbers: untested configs
 * have no record and display no score.
 */
object QualityScoring {

    data class Record(
        val score: Double,
        val tests: Int,
        val failures: Int,
        val lastTestedMillis: Long,
        val lastDelayMillis: Long,
        val jitterMillis: Double,
        val payloadKbps: Double,
    )

    const val HALF_LIFE_DAYS = 7.0
    private const val DAY_MILLIS = 86_400_000.0

    /** Score of one fresh probe round, 0..100. Samples <= 0 are failures. */
    fun probeScore(samples: List<Long>, payloadMillis: Long, payloadBytes: Int): Double {
        if (samples.isEmpty()) return 0.0
        val successes = samples.filter { it > 0L }
        val successPart = 35.0 * successes.size.toDouble() / samples.size
        if (successes.isEmpty()) return successPart

        val median = median(successes)
        // 100 ms or faster: full marks. 900 ms or slower: none. Log between.
        val delayPart = 30.0 * logScale(median, best = 100.0, worst = 900.0)

        val jitter = stdDev(successes, median)
        // Coefficient of variation: 0 = perfectly steady, >= 0.8 = chaotic.
        val cv = if (median > 0) jitter / median else 1.0
        val jitterPart = 15.0 * (1.0 - (cv / 0.8).coerceIn(0.0, 1.0))

        // Delay/jitter only count in proportion to completed probes: one
        // lucky fast answer among failures must not look steady or fast.
        val successRate = successes.size.toDouble() / samples.size
        var total = successPart + (delayPart + jitterPart) * successRate
        var weight = 80.0
        if (payloadMillis > 0L && payloadBytes > 0) {
            val kbps = payloadBytes * 8.0 / payloadMillis // bits per ms = kbit/s
            // >= 1024 kbit/s full marks, <= 64 kbit/s none, log between.
            total += 20.0 * logScaleInverse(kbps, worst = 64.0, best = 1024.0)
            weight = 100.0
        }
        return (total / weight * 100.0).coerceIn(0.0, 100.0)
    }

    /**
     * Blend a fresh probe round with the decayed history. Fresh evidence
     * dominates (70%) so a config that died drops quickly, while one lucky
     * round cannot fully erase a bad track record.
     */
    fun blend(previous: Record?, freshScore: Double, nowMillis: Long): Double {
        if (previous == null) return freshScore
        val decayed = decayedScore(previous, nowMillis)
        return (0.7 * freshScore + 0.3 * decayed).coerceIn(0.0, 100.0)
    }

    /** Stored score faded by age: half every [HALF_LIFE_DAYS] days. */
    fun decayedScore(record: Record, nowMillis: Long): Double {
        val ageDays = ((nowMillis - record.lastTestedMillis).coerceAtLeast(0L)) / DAY_MILLIS
        return record.score * 0.5.pow(ageDays / HALF_LIFE_DAYS)
    }

    fun displayScore(record: Record?, nowMillis: Long): Int? =
        record?.let { decayedScore(it, nowMillis).roundToInt().coerceIn(0, 100) }

    fun median(values: List<Long>): Double {
        val sorted = values.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[mid].toDouble()
        else (sorted[mid - 1] + sorted[mid]) / 2.0
    }

    fun stdDev(values: List<Long>, mean: Double): Double {
        if (values.size < 2) return 0.0
        val variance = values.sumOf { (it - mean) * (it - mean) } / values.size
        return sqrt(variance)
    }

    /** 1.0 at [best] or below, 0.0 at [worst] or above, log in between. */
    private fun logScale(value: Double, best: Double, worst: Double): Double {
        if (value <= best) return 1.0
        if (value >= worst) return 0.0
        return 1.0 - (ln(value) - ln(best)) / (ln(worst) - ln(best))
    }

    /** 1.0 at [best] or above, 0.0 at [worst] or below, log in between. */
    private fun logScaleInverse(value: Double, worst: Double, best: Double): Double {
        if (value >= best) return 1.0
        if (value <= worst) return 0.0
        return (ln(value) - ln(worst)) / (ln(best) - ln(worst))
    }
}
