package cz.wifianalyzer.domain

import kotlin.math.abs

enum class ProbeMethod {
    ICMP,
    TCP
}

enum class QualityVerdict {
    GOOD,
    WIFI_PROBLEM,
    INTERNET_PROBLEM,
    MIXED,
    INCOMPLETE
}

data class ProbeSample(
    val success: Boolean,
    val rttMs: Double?
)

data class ProbeStats(
    val sent: Int,
    val received: Int,
    val lost: Int,
    val lossPercent: Double,
    val minMs: Double?,
    val avgMs: Double?,
    val maxMs: Double?,
    val jitterMs: Double?,
    val method: ProbeMethod
)

data class QualityTargetResult(
    val role: QualityTargetRole,
    val host: String,
    val stats: ProbeStats
)

enum class QualityTargetRole {
    GATEWAY,
    PUBLIC_DNS,
    CUSTOM
}

object PingStatistics {

    const val DEFAULT_PROBE_COUNT = 20
    const val DEFAULT_INTERVAL_MS = 400L
    const val WIFI_LATENCY_WARN_MS = 50.0
    const val WIFI_LOSS_WARN_PERCENT = 5.0
    const val INTERNET_LATENCY_WARN_MS = 120.0
    const val INTERNET_LOSS_WARN_PERCENT = 8.0

    fun compute(samples: List<ProbeSample>, method: ProbeMethod): ProbeStats {
        val sent = samples.size
        val rtts = samples.mapNotNull { sample -> sample.rttMs.takeIf { sample.success } }
        val received = rtts.size
        val lost = (sent - received).coerceAtLeast(0)
        val lossPercent = if (sent == 0) 0.0 else lost * 100.0 / sent
        val minMs = rtts.minOrNull()
        val maxMs = rtts.maxOrNull()
        val avgMs = rtts.takeIf { it.isNotEmpty() }?.average()
        val jitterMs = jitter(rtts)
        return ProbeStats(
            sent = sent,
            received = received,
            lost = lost,
            lossPercent = lossPercent,
            minMs = minMs,
            avgMs = avgMs,
            maxMs = maxMs,
            jitterMs = jitterMs,
            method = method
        )
    }

    /**
     * Mean absolute difference of consecutive successful RTTs.
     */
    fun jitter(rtts: List<Double>): Double? {
        if (rtts.size < 2) return null
        var total = 0.0
        for (i in 1 until rtts.size) {
            total += abs(rtts[i] - rtts[i - 1])
        }
        return total / (rtts.size - 1)
    }

    fun verdict(results: List<QualityTargetResult>): QualityVerdict {
        val gateway = results.find { it.role == QualityTargetRole.GATEWAY }?.stats
        val internet = results.filter { it.role != QualityTargetRole.GATEWAY }.map { it.stats }
        if (gateway == null || gateway.sent == 0) return QualityVerdict.INCOMPLETE
        if (internet.isEmpty() || internet.all { it.sent == 0 }) return QualityVerdict.INCOMPLETE

        val wifiBad = isUnhealthy(gateway, WIFI_LATENCY_WARN_MS, WIFI_LOSS_WARN_PERCENT)
        val internetBad = internet.any { isUnhealthy(it, INTERNET_LATENCY_WARN_MS, INTERNET_LOSS_WARN_PERCENT) }

        return when {
            wifiBad && internetBad -> QualityVerdict.MIXED
            wifiBad -> QualityVerdict.WIFI_PROBLEM
            internetBad -> QualityVerdict.INTERNET_PROBLEM
            else -> QualityVerdict.GOOD
        }
    }

    fun isUnhealthy(stats: ProbeStats, latencyWarnMs: Double, lossWarnPercent: Double): Boolean {
        if (stats.received == 0) return true
        if (stats.lossPercent >= lossWarnPercent) return true
        val avg = stats.avgMs ?: return true
        return avg >= latencyWarnMs
    }
}
