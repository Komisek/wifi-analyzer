package cz.wifianalyzer.domain

/**
 * Helpers for recognizing the currently connected Wi-Fi network.
 *
 * Android redacts SSID/BSSID as "<unknown ssid>" and "02:00:00:00:00:00"
 * when location info is missing. These helpers detect those placeholders
 * and match the live connection against the latest scan results by BSSID.
 */
object ConnectedNetworkIdentity {

    const val REDACTED_BSSID = "02:00:00:00:00:00"
    const val REDACTED_SSID = "<unknown ssid>"

    fun normalizeSsid(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        return raw.trim().removePrefix("\"").removeSuffix("\"")
    }

    fun normalizeBssid(raw: String?): String {
        return raw?.trim()?.uppercase().orEmpty()
    }

    fun isRedactedSsid(ssid: String?): Boolean {
        val normalized = normalizeSsid(ssid)
        return normalized.isBlank() ||
            normalized.equals(REDACTED_SSID, ignoreCase = true) ||
            normalized.equals("unknown ssid", ignoreCase = true)
    }

    fun isRedactedBssid(bssid: String?): Boolean {
        val normalized = normalizeBssid(bssid)
        return normalized.isBlank() || normalized == REDACTED_BSSID
    }

    /**
     * Match a live connection to a scan result.
     * Prefers an exact BSSID match. If BSSID is redacted but SSID is known,
     * matches the same SSID on the same frequency.
     */
    fun matchScan(
        ssid: String?,
        bssid: String?,
        frequencyMhz: Int,
        scans: List<WifiNetwork>
    ): WifiNetwork? {
        val normalizedBssid = normalizeBssid(bssid)
        if (!isRedactedBssid(normalizedBssid)) {
            scans.find { normalizeBssid(it.bssid) == normalizedBssid }?.let { return it }
        }

        val normalizedSsid = normalizeSsid(ssid)
        if (!isRedactedSsid(normalizedSsid) && frequencyMhz > 0) {
            val sameNetwork = scans.filter {
                normalizeSsid(it.ssid).equals(normalizedSsid, ignoreCase = true) &&
                    it.frequencyMhz == frequencyMhz
            }
            if (sameNetwork.size == 1) return sameNetwork.first()
            if (sameNetwork.isNotEmpty()) return sameNetwork.maxByOrNull { it.rssi }
        }

        return null
    }

    /**
     * Fill redacted SSID/BSSID from a matched scan result when possible.
     */
    fun resolve(
        ssid: String?,
        bssid: String?,
        frequencyMhz: Int,
        scans: List<WifiNetwork>
    ): ResolvedConnectedIdentity {
        val normalizedSsid = normalizeSsid(ssid)
        val normalizedBssid = normalizeBssid(bssid)
        val scan = matchScan(normalizedSsid, normalizedBssid, frequencyMhz, scans)

        val resolvedSsid = when {
            !isRedactedSsid(normalizedSsid) -> normalizedSsid
            scan != null && scan.ssid.isNotBlank() -> normalizeSsid(scan.ssid)
            else -> normalizedSsid
        }
        val resolvedBssid = when {
            !isRedactedBssid(normalizedBssid) -> normalizedBssid
            scan != null && !isRedactedBssid(scan.bssid) -> normalizeBssid(scan.bssid)
            else -> normalizedBssid
        }

        return ResolvedConnectedIdentity(
            ssid = resolvedSsid,
            bssid = resolvedBssid,
            matchedScan = scan
        )
    }

    fun roamingChangeCount(measurements: List<SignalMeasurement>): Int {
        if (measurements.size < 2) return 0
        var changes = 0
        var lastBssid = measurements.first().bssid
        measurements.drop(1).forEach { measurement ->
            if (!isRedactedBssid(measurement.bssid) &&
                !isRedactedBssid(lastBssid) &&
                !measurement.bssid.equals(lastBssid, ignoreCase = true)
            ) {
                changes++
                lastBssid = measurement.bssid
            } else if (!isRedactedBssid(measurement.bssid)) {
                lastBssid = measurement.bssid
            }
        }
        return changes
    }

    fun roamingMarkerIndices(measurements: List<SignalMeasurement>): List<Int> {
        if (measurements.size < 2) return emptyList()
        val indices = mutableListOf<Int>()
        var lastBssid = measurements.first().bssid
        measurements.forEachIndexed { index, measurement ->
            if (index == 0) return@forEachIndexed
            if (!isRedactedBssid(measurement.bssid) &&
                !isRedactedBssid(lastBssid) &&
                !measurement.bssid.equals(lastBssid, ignoreCase = true)
            ) {
                indices.add(index)
            }
            if (!isRedactedBssid(measurement.bssid)) {
                lastBssid = measurement.bssid
            }
        }
        return indices
    }
}

data class ResolvedConnectedIdentity(
    val ssid: String,
    val bssid: String,
    val matchedScan: WifiNetwork?
)
