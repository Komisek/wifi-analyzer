package cz.wifianalyzer.domain

import kotlin.math.pow

/**
 * Engine for calculating optimal channel recommendations based on
 * detected network interference.
 */
object ChannelRecommendationEngine {

    private const val MAX_SCORE = 100
    private const val MIN_RSSI = -100
    private const val MAX_RSSI = -20
    private const val OPTIMAL_SCORE_DELTA = 5
    private const val DEFAULT_DISPLAY_LIMIT = 5

    /**
     * Calculate channel recommendations for a specific band.
     * When [connectedWifi] is on the same band, the user's own AP
     * (and co-located / same-SSID radios on that channel) is excluded
     * so it does not count as interference against itself.
     */
    fun getRecommendations(
        networks: List<WifiNetwork>,
        band: WifiBand,
        targetChannelWidth: ChannelWidth = ChannelWidth.WIDTH_20_MHZ,
        connectedWifi: ConnectedWifiInfo? = null
    ): List<ChannelRecommendation> {
        val interferingNetworks = networksForInterference(networks, band, connectedWifi)
        val evaluateForeign = connectedWifi != null && connectedWifi.band == band
        val currentChannel = connectedWifi?.takeIf { it.band == band }?.channel
        val validChannels = getEvaluationChannels(band, currentChannel)

        return validChannels.map { channel ->
            val overlapping = overlappingNetworks(channel, targetChannelWidth, interferingNetworks, band)
            val score = calculateChannelScore(channel, targetChannelWidth, interferingNetworks, band)
            val explanation = generateExplanation(
                channel = channel,
                score = score,
                overlappingNetworks = overlapping,
                band = band,
                evaluateForeign = evaluateForeign
            )
            val isDfs = band == WifiBand.BAND_5_GHZ && FrequencyChannelMapper.isDfsChannel(channel)
            val isPsc = band == WifiBand.BAND_6_GHZ && FrequencyChannelMapper.isPscChannel(channel)

            ChannelRecommendation(
                channel = channel,
                score = score,
                explanation = explanation,
                isDfs = isDfs,
                isPsc = isPsc,
                isCurrent = currentChannel == channel,
                interferingNetworkCount = overlapping.size
            )
        }.sortedWith(
            compareByDescending<ChannelRecommendation> { it.score }
                .thenBy { it.channel }
        )
    }

    /**
     * Full channel advice for the Kanály UI, including current-vs-best verdict.
     */
    fun getChannelAdvice(
        networks: List<WifiNetwork>,
        band: WifiBand,
        connectedWifi: ConnectedWifiInfo? = null,
        targetChannelWidth: ChannelWidth = ChannelWidth.WIDTH_20_MHZ,
        displayLimit: Int = DEFAULT_DISPLAY_LIMIT
    ): ChannelAdvice {
        val recommendations = getRecommendations(networks, band, targetChannelWidth, connectedWifi)
        val connectedOnBand = connectedWifi != null && connectedWifi.band == band
        val current = if (connectedOnBand) {
            recommendations.find { it.channel == connectedWifi!!.channel }
        } else {
            null
        }
        val best = recommendations.firstOrNull()

        val displayed = buildDisplayedRecommendations(recommendations, current, displayLimit)
        val verdict = if (connectedOnBand && current != null && best != null) {
            buildVerdict(connectedWifi!!, current, best)
        } else {
            null
        }
        val connectionNote = if (connectedWifi != null && connectedWifi.band != band) {
            "Jste připojeni na ${connectedWifi.band.label} (CH ${connectedWifi.channel}) – níže jsou doporučení pro ${band.label}"
        } else {
            null
        }

        return ChannelAdvice(
            band = band,
            recommendations = recommendations,
            displayedRecommendations = displayed,
            currentChannel = current?.channel,
            currentScore = current?.score,
            bestChannel = best?.channel,
            bestScore = best?.score,
            verdict = verdict,
            connectionNote = connectionNote,
            evaluatesForeignInterference = connectedOnBand
        )
    }

    /**
     * Networks that should count as interference for [band].
     * Own connected AP / co-located radios are removed when connected on that band.
     */
    fun networksForInterference(
        networks: List<WifiNetwork>,
        band: WifiBand,
        connectedWifi: ConnectedWifiInfo?
    ): List<WifiNetwork> {
        val bandNetworks = networks.filter { it.band == band }
        if (connectedWifi == null || connectedWifi.band != band) {
            return bandNetworks
        }
        return bandNetworks.filterNot { isOwnNetwork(it, connectedWifi) }
    }

    /**
     * True when [network] is the connected AP, a co-located multi-BSSID
     * virtual interface of that AP, or another radio with the same SSID
     * on the same channel.
     */
    fun isOwnNetwork(network: WifiNetwork, connectedWifi: ConnectedWifiInfo): Boolean {
        if (network.band != connectedWifi.band) return false

        val connectedBssidUsable = !ConnectedNetworkIdentity.isRedactedBssid(connectedWifi.bssid)
        if (connectedBssidUsable && bssidEquals(network.bssid, connectedWifi.bssid)) return true

        val sameChannel = network.channel == connectedWifi.channel
        if (connectedBssidUsable && sameChannel && isCoLocatedBssid(network.bssid, connectedWifi.bssid)) {
            return true
        }

        val ownSsid = ConnectedNetworkIdentity.normalizeSsid(connectedWifi.ssid)
        val networkSsid = ConnectedNetworkIdentity.normalizeSsid(network.ssid)
        val ssidUsable = !ConnectedNetworkIdentity.isRedactedSsid(ownSsid)
        return sameChannel && ssidUsable && ownSsid.equals(networkSsid, ignoreCase = true)
    }

    /**
     * True when a scanned network is the currently connected AP.
     * Falls back to SSID + frequency when Android redacts the BSSID.
     */
    fun isConnectedScan(
        network: WifiNetwork,
        connectedWifi: ConnectedWifiInfo?,
        scans: List<WifiNetwork>
    ): Boolean {
        if (connectedWifi == null) return false
        val matched = ConnectedNetworkIdentity.matchScan(
            ssid = connectedWifi.ssid,
            bssid = connectedWifi.bssid,
            frequencyMhz = connectedWifi.frequencyMhz,
            scans = scans
        )
        return matched != null && bssidEquals(matched.bssid, network.bssid)
    }

    /**
     * Get channels to evaluate for a band
     */
    private fun getEvaluationChannels(
        band: WifiBand,
        currentChannel: Int?
    ): List<Int> {
        val channels = when (band) {
            WifiBand.BAND_2_4_GHZ -> (1..13).toList()
            WifiBand.BAND_5_GHZ -> FrequencyChannelMapper.getValidChannels(WifiBand.BAND_5_GHZ)
            WifiBand.BAND_6_GHZ -> FrequencyChannelMapper.pscChannels6Ghz
        }
        return if (currentChannel != null && currentChannel !in channels) {
            (channels + currentChannel).distinct()
        } else {
            channels
        }
    }

    /**
     * Calculate score for a specific channel (0-100, higher is better)
     */
    fun calculateChannelScore(
        channel: Int,
        channelWidth: ChannelWidth,
        networks: List<WifiNetwork>,
        band: WifiBand
    ): Int {
        if (networks.isEmpty()) return MAX_SCORE

        var totalInterference = 0.0

        for (network in networks) {
            val overlap = FrequencyChannelMapper.calculateOverlap(
                channel, channelWidth,
                network.channel, network.channelWidth,
                band
            )

            if (overlap > 0) {
                val rssiWeight = calculateRssiWeight(network.rssi)
                val interference = overlap * rssiWeight
                val coChannelPenalty = if (network.channel == channel) 1.5 else 1.0
                totalInterference += interference * coChannelPenalty
            }
        }

        val score = (MAX_SCORE * (1 - minOf(1.0, totalInterference / 3))).toInt()

        val bonus = when {
            band == WifiBand.BAND_2_4_GHZ && channel in FrequencyChannelMapper.nonOverlappingChannels2_4Ghz -> 5
            band == WifiBand.BAND_6_GHZ && FrequencyChannelMapper.isPscChannel(channel) -> 3
            else -> 0
        }

        return minOf(MAX_SCORE, score + bonus)
    }

    /**
     * Calculate RSSI weight (stronger signals = more interference)
     */
    fun calculateRssiWeight(rssi: Int): Double {
        val normalized = (rssi - MIN_RSSI).toDouble() / (MAX_RSSI - MIN_RSSI)
        return normalized.coerceIn(0.0, 1.0).pow(1.5)
    }

    /**
     * Generate Czech explanation for the recommendation
     */
    private fun generateExplanation(
        channel: Int,
        score: Int,
        overlappingNetworks: List<WifiNetwork>,
        band: WifiBand,
        evaluateForeign: Boolean
    ): String {
        val parts = mutableListOf<String>()

        when {
            score >= 90 -> parts.add("Výborný kanál")
            score >= 70 -> parts.add("Dobrý kanál")
            score >= 50 -> parts.add("Průměrný kanál")
            score >= 30 -> parts.add("Slabý kanál")
            else -> parts.add("Nevhodný kanál")
        }

        if (overlappingNetworks.isEmpty()) {
            parts.add(if (evaluateForeign) "bez cizího rušení" else "bez rušení")
        } else {
            val count = overlappingNetworks.size
            val strongCount = overlappingNetworks.count { it.rssi >= -60 }
            val interferenceText = if (evaluateForeign) {
                "$count ${pluralize(count, "cizí síť ruší", "cizí sítě ruší", "cizích sítí ruší")}"
            } else {
                "$count ${pluralize(count, "síť ruší", "sítě ruší", "sítí ruší")}"
            }

            if (strongCount > 0) {
                parts.add("$interferenceText ($strongCount ${pluralize(strongCount, "silná", "silné", "silných")})")
            } else {
                parts.add(interferenceText)
            }
        }

        when {
            band == WifiBand.BAND_2_4_GHZ && channel in FrequencyChannelMapper.nonOverlappingChannels2_4Ghz -> {
                parts.add("nepřekrývající se kanál")
            }
            band == WifiBand.BAND_5_GHZ && FrequencyChannelMapper.isDfsChannel(channel) -> {
                parts.add("DFS kanál (radar)")
            }
            band == WifiBand.BAND_6_GHZ && FrequencyChannelMapper.isPscChannel(channel) -> {
                parts.add("PSC kanál (preferovaný)")
            }
        }

        return parts.joinToString(" – ")
    }

    private fun overlappingNetworks(
        channel: Int,
        channelWidth: ChannelWidth,
        networks: List<WifiNetwork>,
        band: WifiBand
    ): List<WifiNetwork> {
        return networks.filter { network ->
            FrequencyChannelMapper.calculateOverlap(
                channel, channelWidth,
                network.channel, network.channelWidth,
                band
            ) > 0
        }
    }

    private fun buildDisplayedRecommendations(
        recommendations: List<ChannelRecommendation>,
        current: ChannelRecommendation?,
        displayLimit: Int
    ): List<ChannelRecommendation> {
        val top = recommendations.take(displayLimit)
        if (current == null || top.any { it.channel == current.channel }) {
            return top
        }
        return top + current
    }

    private fun buildVerdict(
        connectedWifi: ConnectedWifiInfo,
        current: ChannelRecommendation,
        best: ChannelRecommendation
    ): String {
        val name = connectedWifi.displaySsid
        val delta = best.score - current.score
        return if (current.channel == best.channel || delta <= OPTIMAL_SCORE_DELTA) {
            "Aktuální kanál ${current.channel} ($name) je optimální – není potřeba měnit."
        } else {
            "Doporučujeme přepnout $name z kanálu ${current.channel} (${current.score}/100) na kanál ${best.channel} (${best.score}/100, +$delta b., méně cizího rušení)."
        }
    }

    /**
     * Czech pluralization helper
     */
    internal fun pluralize(count: Int, one: String, few: String, many: String): String {
        return when {
            count == 1 -> one
            count in 2..4 -> few
            else -> many
        }
    }

    /**
     * Get the best channel for a band
     */
    fun getBestChannel(
        networks: List<WifiNetwork>,
        band: WifiBand,
        connectedWifi: ConnectedWifiInfo? = null
    ): ChannelRecommendation? {
        return getRecommendations(networks, band, connectedWifi = connectedWifi).firstOrNull()
    }

    /**
     * Calculate interference score between two specific networks
     */
    fun calculateInterference(network1: WifiNetwork, network2: WifiNetwork): Double {
        if (network1.band != network2.band) return 0.0

        val overlap = FrequencyChannelMapper.calculateOverlap(
            network1.channel, network1.channelWidth,
            network2.channel, network2.channelWidth,
            network1.band
        )

        return overlap * calculateRssiWeight(network2.rssi)
    }

    internal fun bssidEquals(first: String, second: String): Boolean {
        return first.trim().equals(second.trim(), ignoreCase = true)
    }

    /**
     * Co-located virtual SSIDs often share the last five MAC octets and
     * differ only in the locally-administered bit of the first octet,
     * e.g. 04:f0:21:23:26:96 vs 06:f0:21:23:26:96.
     */
    internal fun isCoLocatedBssid(first: String, second: String): Boolean {
        val a = parseMac(first) ?: return false
        val b = parseMac(second) ?: return false
        if (a.contentEquals(b)) return true
        if (!a.copyOfRange(1, 6).contentEquals(b.copyOfRange(1, 6))) return false

        val firstOctetDiff = (a[0].toInt() xor b[0].toInt()) and 0xFF
        if (firstOctetDiff == 0x02) return true

        return isLocallyAdministered(a[0]) || isLocallyAdministered(b[0])
    }

    private fun isLocallyAdministered(firstOctet: Byte): Boolean {
        return (firstOctet.toInt() and 0x02) != 0
    }

    private fun parseMac(bssid: String): ByteArray? {
        val parts = bssid.trim().split(':', '-')
        if (parts.size != 6) return null
        return try {
            ByteArray(6) { index -> parts[index].toInt(16).toByte() }
        } catch (_: NumberFormatException) {
            null
        }
    }
}
