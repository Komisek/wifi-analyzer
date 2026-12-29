package cz.wifianalyzer.domain

/**
 * Combinable scan-list filters and optional SSID grouping.
 * Empty [securityTypes] means every security type is allowed.
 */
data class NetworkFilterCriteria(
    val band: WifiBand? = null,
    val query: String = "",
    val securityTypes: Set<SecurityType> = emptySet(),
    val minRssiDbm: Int = MIN_RSSI_DBM,
    val sortOption: NetworkSortOption = NetworkSortOption.SIGNAL_STRENGTH,
    val groupBySsid: Boolean = false
) {
    companion object {
        const val MIN_RSSI_DBM = -100
        const val MAX_RSSI_DBM = -30
    }
}

enum class NetworkSortOption {
    SIGNAL_STRENGTH,
    CHANNEL,
    SSID
}

data class SsidGroup(
    val ssid: String,
    val displaySsid: String,
    val hidden: Boolean,
    val accessPoints: List<WifiNetwork>,
    val strongestRssi: Int,
    val connected: Boolean
) {
    val apCount: Int = accessPoints.size
    val bands: List<WifiBand> = accessPoints.map { it.band }.distinct().sortedBy { it.ordinal }
    val channels: List<Int> = accessPoints.map { it.channel }.distinct().sorted()
}

object NetworkFilters {

    fun apply(
        networks: List<WifiNetwork>,
        criteria: NetworkFilterCriteria
    ): List<WifiNetwork> {
        var filtered = networks

        criteria.band?.let { band ->
            filtered = filtered.filter { it.band == band }
        }

        if (criteria.securityTypes.isNotEmpty()) {
            filtered = filtered.filter { it.securityType in criteria.securityTypes }
        }

        if (criteria.minRssiDbm > NetworkFilterCriteria.MIN_RSSI_DBM) {
            filtered = filtered.filter { it.rssi >= criteria.minRssiDbm }
        }

        val query = criteria.query.trim().lowercase()
        if (query.isNotEmpty()) {
            filtered = filtered.filter {
                it.ssid.lowercase().contains(query) ||
                    it.bssid.lowercase().contains(query) ||
                    it.vendor.lowercase().contains(query)
            }
        }

        return sort(filtered, criteria.sortOption)
    }

    fun sort(
        networks: List<WifiNetwork>,
        sortOption: NetworkSortOption
    ): List<WifiNetwork> {
        return when (sortOption) {
            NetworkSortOption.SIGNAL_STRENGTH -> networks.sortedByDescending { it.rssi }
            NetworkSortOption.CHANNEL -> networks.sortedWith(
                compareBy({ it.band.ordinal }, { it.channel }, { it.displaySsid.lowercase() })
            )
            NetworkSortOption.SSID -> networks.sortedWith(
                compareBy({ it.displaySsid.lowercase() }, { -it.rssi })
            )
        }
    }

    fun groupBySsid(
        networks: List<WifiNetwork>,
        connectedBssid: String?,
        sortOption: NetworkSortOption
    ): List<SsidGroup> {
        val grouped = networks.groupBy { groupingKey(it) }
        val groups = grouped.map { (_, aps) ->
            val sortedAps = sort(aps, NetworkSortOption.SIGNAL_STRENGTH)
            val representative = sortedAps.first()
            val connected = connectedBssid != null &&
                sortedAps.any { it.bssid.equals(connectedBssid, ignoreCase = true) }
            SsidGroup(
                ssid = representative.ssid,
                displaySsid = representative.displaySsid,
                hidden = representative.ssid.isBlank(),
                accessPoints = sortedAps,
                strongestRssi = sortedAps.maxOf { it.rssi },
                connected = connected
            )
        }

        return when (sortOption) {
            NetworkSortOption.SIGNAL_STRENGTH -> groups.sortedWith(
                compareByDescending<SsidGroup> { it.connected }.thenByDescending { it.strongestRssi }
            )
            NetworkSortOption.CHANNEL -> groups.sortedWith(
                compareBy<SsidGroup> { it.accessPoints.minOf { ap -> ap.band.ordinal } }
                    .thenBy { it.channels.minOrNull() ?: Int.MAX_VALUE }
            )
            NetworkSortOption.SSID -> groups.sortedBy { it.displaySsid.lowercase() }
        }
    }

    private fun groupingKey(network: WifiNetwork): String {
        return if (network.ssid.isBlank()) {
            "hidden:${network.bssid.uppercase()}"
        } else {
            network.ssid
        }
    }
}
