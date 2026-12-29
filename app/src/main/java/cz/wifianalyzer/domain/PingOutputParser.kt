package cz.wifianalyzer.domain

/**
 * Parses toybox / iputils ping output from `/system/bin/ping`.
 */
object PingOutputParser {

    private val TIME_REGEX = Regex("""time[=<]\s*([0-9]*\.?[0-9]+)\s*ms""", RegexOption.IGNORE_CASE)
    private val UNREACHABLE_REGEX = Regex(
        """(unreachable|unknown host|100% packet loss|0 received)""",
        RegexOption.IGNORE_CASE
    )

    fun parseRttMs(output: String): Double? {
        val match = TIME_REGEX.find(output) ?: return null
        return match.groupValues[1].toDoubleOrNull()
    }

    fun parseSample(output: String, exitCode: Int): ProbeSample {
        val rtt = parseRttMs(output)
        if (rtt != null && exitCode == 0) {
            return ProbeSample(success = true, rttMs = rtt)
        }
        if (rtt != null && !UNREACHABLE_REGEX.containsMatchIn(output)) {
            return ProbeSample(success = true, rttMs = rtt)
        }
        return ProbeSample(success = false, rttMs = null)
    }

    fun looksLikePingBinaryMissing(error: String?): Boolean {
        if (error.isNullOrBlank()) return false
        val lower = error.lowercase()
        return lower.contains("no such file") ||
            lower.contains("not found") ||
            lower.contains("permission denied")
    }
}
