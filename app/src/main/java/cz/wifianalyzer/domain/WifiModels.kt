package cz.wifianalyzer.domain

/**
 * Wi-Fi frequency band
 */
enum class WifiBand(val label: String, val frequencyRange: IntRange) {
    BAND_2_4_GHZ("2.4 GHz", 2400..2500),
    BAND_5_GHZ("5 GHz", 5150..5895),
    BAND_6_GHZ("6 GHz", 5925..7125);

    companion object {
        fun fromFrequency(frequencyMhz: Int): WifiBand = when {
            frequencyMhz in BAND_2_4_GHZ.frequencyRange -> BAND_2_4_GHZ
            frequencyMhz in BAND_5_GHZ.frequencyRange -> BAND_5_GHZ
            frequencyMhz in BAND_6_GHZ.frequencyRange -> BAND_6_GHZ
            else -> BAND_2_4_GHZ
        }
    }
}

/**
 * Wi-Fi standard (generation)
 */
enum class WifiStandard(val label: String, val generation: Int) {
    WIFI_4("Wi-Fi 4", 4),      // 802.11n
    WIFI_5("Wi-Fi 5", 5),      // 802.11ac
    WIFI_6("Wi-Fi 6", 6),      // 802.11ax (2.4/5 GHz)
    WIFI_6E("Wi-Fi 6E", 6),    // 802.11ax (6 GHz)
    WIFI_7("Wi-Fi 7", 7),      // 802.11be
    UNKNOWN("Unknown", 0);

    companion object {
        fun fromAndroidStandard(wifiStandard: Int, frequencyMhz: Int): WifiStandard {
            return when (wifiStandard) {
                4 -> WIFI_4   // WIFI_STANDARD_11N
                5 -> WIFI_5   // WIFI_STANDARD_11AC
                6 -> if (frequencyMhz > 5925) WIFI_6E else WIFI_6  // WIFI_STANDARD_11AX
                7 -> WIFI_7   // WIFI_STANDARD_11BE
                else -> UNKNOWN
            }
        }
    }
}

/**
 * Channel width in MHz
 */
enum class ChannelWidth(val widthMhz: Int, val label: String) {
    WIDTH_20_MHZ(20, "20 MHz"),
    WIDTH_40_MHZ(40, "40 MHz"),
    WIDTH_80_MHZ(80, "80 MHz"),
    WIDTH_160_MHZ(160, "160 MHz"),
    WIDTH_320_MHZ(320, "320 MHz"),
    UNKNOWN(0, "Unknown");

    companion object {
        fun fromAndroidChannelWidth(channelWidth: Int): ChannelWidth {
            return when (channelWidth) {
                0 -> WIDTH_20_MHZ   // CHANNEL_WIDTH_20MHZ
                1 -> WIDTH_40_MHZ   // CHANNEL_WIDTH_40MHZ
                2 -> WIDTH_80_MHZ   // CHANNEL_WIDTH_80MHZ
                3 -> WIDTH_160_MHZ  // CHANNEL_WIDTH_160MHZ
                4 -> WIDTH_80_MHZ   // CHANNEL_WIDTH_80MHZ_PLUS_MHZ (treat as 80)
                5 -> WIDTH_320_MHZ  // CHANNEL_WIDTH_320MHZ
                else -> UNKNOWN
            }
        }
    }
}

/**
 * Security type
 */
enum class SecurityType(val label: String) {
    OPEN("Open"),
    WEP("WEP"),
    WPA("WPA"),
    WPA2("WPA2"),
    WPA3("WPA3"),
    WPA2_WPA3("WPA2/WPA3"),
    OWE("OWE"),
    EAP("WPA2-Enterprise"),
    EAP_WPA3("WPA3-Enterprise"),
    UNKNOWN("Unknown");

    companion object {
        fun fromAndroidSecurityType(securityTypes: IntArray?): SecurityType {
            if (securityTypes == null || securityTypes.isEmpty()) return UNKNOWN
            
            val hasWpa3 = securityTypes.any { it == 4 || it == 9 } // WPA3-Personal or WPA3-Enterprise
            val hasWpa2 = securityTypes.any { it == 2 || it == 3 } // WPA2-Personal or WPA2-Enterprise
            val hasOwe = securityTypes.any { it == 6 } // OWE
            val hasWep = securityTypes.any { it == 1 } // WEP
            val hasOpen = securityTypes.any { it == 0 } // Open
            val hasEap = securityTypes.any { it == 3 || it == 9 } // Enterprise variants
            
            return when {
                hasWpa3 && hasWpa2 -> WPA2_WPA3
                hasWpa3 && hasEap -> EAP_WPA3
                hasWpa3 -> WPA3
                hasWpa2 && hasEap -> EAP
                hasWpa2 -> WPA2
                hasOwe -> OWE
                hasWep -> WEP
                hasOpen -> OPEN
                else -> UNKNOWN
            }
        }
        
        /**
         * Convert from WifiInfo.currentSecurityType (API 31+)
         * @param securityType WifiInfo.SECURITY_TYPE_* constant
         */
        fun fromWifiInfoSecurityType(securityType: Int): SecurityType {
            return when (securityType) {
                0 -> OPEN        // SECURITY_TYPE_OPEN
                1 -> WEP         // SECURITY_TYPE_WEP
                2 -> WPA2        // SECURITY_TYPE_PSK (WPA/WPA2-Personal)
                3 -> EAP         // SECURITY_TYPE_EAP (WPA/WPA2-Enterprise)
                4 -> WPA3        // SECURITY_TYPE_SAE (WPA3-Personal)
                5 -> EAP_WPA3    // SECURITY_TYPE_EAP_WPA3_ENTERPRISE_192_BIT
                6 -> OWE         // SECURITY_TYPE_OWE
                7 -> WPA2        // SECURITY_TYPE_WAPI_PSK
                8 -> EAP         // SECURITY_TYPE_WAPI_CERT
                9 -> EAP_WPA3    // SECURITY_TYPE_EAP_WPA3_ENTERPRISE
                10 -> OWE        // SECURITY_TYPE_OSEN
                11 -> OPEN       // SECURITY_TYPE_PASSPOINT_R1_R2
                12 -> OPEN       // SECURITY_TYPE_PASSPOINT_R3
                13 -> WPA2       // SECURITY_TYPE_DPP
                else -> UNKNOWN
            }
        }
    }
}

/**
 * Scanned Wi-Fi network
 */
data class WifiNetwork(
    val ssid: String,
    val bssid: String,
    val rssi: Int,
    val frequencyMhz: Int,
    val channelWidth: ChannelWidth,
    val wifiStandard: WifiStandard,
    val securityType: SecurityType,
    val timestamp: Long = System.currentTimeMillis()
) {
    val band: WifiBand = WifiBand.fromFrequency(frequencyMhz)
    val channel: Int = FrequencyChannelMapper.frequencyToChannel(frequencyMhz)
    val hiddenSsid: Boolean = ssid.isBlank()
    val displaySsid: String = ssid
    val vendor: String
        get() = OuiLookup.getVendor(bssid)
    val locallyAdministeredMac: Boolean
        get() = OuiLookup.isLocallyAdministered(bssid)
    
    val signalQuality: SignalQuality = when {
        rssi >= -50 -> SignalQuality.EXCELLENT
        rssi >= -60 -> SignalQuality.GOOD
        rssi >= -70 -> SignalQuality.FAIR
        rssi >= -80 -> SignalQuality.WEAK
        else -> SignalQuality.VERY_WEAK
    }
    
    val channelSpan: IntRange by lazy {
        FrequencyChannelMapper.getChannelSpan(channel, channelWidth, band)
    }
}

/**
 * Signal quality level
 */
enum class SignalQuality(val label: String, val colorIndex: Int) {
    EXCELLENT("Excellent", 0),
    GOOD("Good", 1),
    FAIR("Fair", 2),
    WEAK("Weak", 3),
    VERY_WEAK("Very weak", 4)
}

/**
 * Currently connected Wi-Fi info
 */
data class ConnectedWifiInfo(
    val ssid: String,
    val bssid: String,
    val rssi: Int,
    val frequencyMhz: Int,
    val channelWidth: ChannelWidth,
    val wifiStandard: WifiStandard,
    val securityType: SecurityType,
    val txLinkSpeedMbps: Int,
    val rxLinkSpeedMbps: Int,
    val maxTxLinkSpeedMbps: Int,
    val maxRxLinkSpeedMbps: Int,
    val ipv4Address: String?,
    val ipv6Addresses: List<String>,
    val gateway: String?,
    val dnsServers: List<String>,
    val subnetPrefixLength: Int?
) {
    val band: WifiBand = WifiBand.fromFrequency(frequencyMhz)
    val channel: Int = FrequencyChannelMapper.frequencyToChannel(frequencyMhz)

    val isSsidRedacted: Boolean = ConnectedNetworkIdentity.isRedactedSsid(ssid)
    val isBssidRedacted: Boolean = ConnectedNetworkIdentity.isRedactedBssid(bssid)

    val displaySsid: String = when {
        isSsidRedacted && ssid.isBlank() -> ""
        isSsidRedacted -> ConnectedNetworkIdentity.REDACTED_SSID
        else -> ConnectedNetworkIdentity.normalizeSsid(ssid)
    }

    val displayBssid: String = if (isBssidRedacted) {
        ConnectedNetworkIdentity.REDACTED_BSSID
    } else {
        ConnectedNetworkIdentity.normalizeBssid(bssid)
    }

    val vendor: String
        get() = if (isBssidRedacted) "" else OuiLookup.getVendor(bssid)
    val locallyAdministeredMac: Boolean
        get() = !isBssidRedacted && OuiLookup.isLocallyAdministered(bssid)
    
    val signalQuality: SignalQuality = when {
        rssi >= -50 -> SignalQuality.EXCELLENT
        rssi >= -60 -> SignalQuality.GOOD
        rssi >= -70 -> SignalQuality.FAIR
        rssi >= -80 -> SignalQuality.WEAK
        else -> SignalQuality.VERY_WEAK
    }
}

/**
 * Channel recommendation result
 */
data class ChannelRecommendation(
    val channel: Int,
    val score: Int,
    val explanation: ChannelExplanation,
    val isDfs: Boolean = false,
    val isPsc: Boolean = false,
    val isCurrent: Boolean = false,
    val interferingNetworkCount: Int = 0
)

enum class ChannelScoreBand {
    EXCELLENT,
    GOOD,
    AVERAGE,
    WEAK,
    POOR
}

enum class ChannelHint {
    NONE,
    NON_OVERLAPPING_24,
    DFS,
    PSC
}

data class ChannelExplanation(
    val scoreBand: ChannelScoreBand,
    val overlappingCount: Int,
    val strongCount: Int,
    val evaluateForeign: Boolean,
    val hint: ChannelHint
)

/**
 * Channel analysis for a band, optionally relative to the connected network.
 */
data class ChannelAdvice(
    val band: WifiBand,
    val recommendations: List<ChannelRecommendation>,
    val displayedRecommendations: List<ChannelRecommendation>,
    val currentChannel: Int? = null,
    val currentScore: Int? = null,
    val bestChannel: Int? = null,
    val bestScore: Int? = null,
    val verdict: ChannelVerdict? = null,
    val connectionNote: ChannelConnectionNote? = null,
    val evaluatesForeignInterference: Boolean = false
)

data class ChannelVerdict(
    val ssid: String,
    val currentChannel: Int,
    val currentScore: Int,
    val bestChannel: Int,
    val bestScore: Int,
    val optimal: Boolean
)

data class ChannelConnectionNote(
    val connectedBand: WifiBand,
    val connectedChannel: Int,
    val viewedBand: WifiBand
)

/**
 * Signal measurement point for time-series
 */
data class SignalMeasurement(
    val rssi: Int,
    val bssid: String,
    val timestamp: Long
)

/**
 * Network signal history for time-series graph
 */
data class NetworkSignalHistory(
    val ssid: String,
    val bssid: String,
    val measurements: List<SignalMeasurement>
) {
    val currentRssi: Int? = measurements.lastOrNull()?.rssi
    val minRssi: Int? = measurements.minOfOrNull { it.rssi }
    val maxRssi: Int? = measurements.maxOfOrNull { it.rssi }
    val avgRssi: Double? = measurements.takeIf { it.isNotEmpty() }?.map { it.rssi }?.average()
    val roamingChanges: Int = ConnectedNetworkIdentity.roamingChangeCount(measurements)
}
