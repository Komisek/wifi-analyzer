package cz.wifianalyzer.domain

data class SessionComparisonInput(
    val id: Long,
    val label: String?,
    val timestampMs: Long,
    val connectedSsid: String?,
    val connectedBssid: String?,
    val connectedChannel: Int?,
    val connectedRssi: Int?,
    val connectedBand: WifiBand?,
    val networks: List<WifiNetwork>
)

data class SessionComparison(
    val before: SessionComparisonInput,
    val after: SessionComparisonInput,
    val rssiDeltaDbm: Int?,
    val channelChanged: Boolean,
    val beforeCoChannelCount: Int,
    val afterCoChannelCount: Int,
    val beforeStrongestInterfererRssi: Int?,
    val afterStrongestInterfererRssi: Int?
)

object HistoryComparison {

    fun compare(before: SessionComparisonInput, after: SessionComparisonInput): SessionComparison {
        val rssiDelta = if (before.connectedRssi != null && after.connectedRssi != null) {
            after.connectedRssi - before.connectedRssi
        } else {
            null
        }
        val channelChanged = before.connectedChannel != null &&
            after.connectedChannel != null &&
            before.connectedChannel != after.connectedChannel

        return SessionComparison(
            before = before,
            after = after,
            rssiDeltaDbm = rssiDelta,
            channelChanged = channelChanged,
            beforeCoChannelCount = coChannelCount(before),
            afterCoChannelCount = coChannelCount(after),
            beforeStrongestInterfererRssi = strongestInterferer(before),
            afterStrongestInterfererRssi = strongestInterferer(after)
        )
    }

    fun coChannelCount(session: SessionComparisonInput): Int {
        val channel = session.connectedChannel ?: return 0
        val band = session.connectedBand
        return session.networks.count { network ->
            network.channel == channel &&
                (band == null || network.band == band) &&
                !network.bssid.equals(session.connectedBssid, ignoreCase = true)
        }
    }

    fun strongestInterferer(session: SessionComparisonInput): Int? {
        val channel = session.connectedChannel ?: return null
        val band = session.connectedBand
        return session.networks
            .filter { network ->
                network.channel == channel &&
                    (band == null || network.band == band) &&
                    !network.bssid.equals(session.connectedBssid, ignoreCase = true)
            }
            .maxOfOrNull { it.rssi }
    }
}
