package cz.wifianalyzer.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import cz.wifianalyzer.R
import cz.wifianalyzer.domain.ChannelConnectionNote
import cz.wifianalyzer.domain.ChannelExplanation
import cz.wifianalyzer.domain.ChannelHint
import cz.wifianalyzer.domain.ChannelScoreBand
import cz.wifianalyzer.domain.ChannelVerdict
import cz.wifianalyzer.domain.ChannelWidth
import cz.wifianalyzer.domain.NetworkSortOption
import cz.wifianalyzer.domain.QualityTargetRole
import cz.wifianalyzer.domain.QualityVerdict
import cz.wifianalyzer.domain.SecurityType
import cz.wifianalyzer.domain.SignalQuality
import cz.wifianalyzer.domain.WifiBand
import cz.wifianalyzer.domain.WifiNetwork
import cz.wifianalyzer.domain.WifiStandard

@Composable
fun WifiBand.localizedLabel(): String = stringResource(
    when (this) {
        WifiBand.BAND_2_4_GHZ -> R.string.band_2_4ghz
        WifiBand.BAND_5_GHZ -> R.string.band_5ghz
        WifiBand.BAND_6_GHZ -> R.string.band_6ghz
    }
)

@Composable
fun SecurityType.localizedLabel(): String = stringResource(
    when (this) {
        SecurityType.OPEN -> R.string.security_open
        SecurityType.WEP -> R.string.security_wep
        SecurityType.WPA -> R.string.security_wpa
        SecurityType.WPA2 -> R.string.security_wpa2
        SecurityType.WPA3 -> R.string.security_wpa3
        SecurityType.WPA2_WPA3 -> R.string.security_wpa2_wpa3
        SecurityType.OWE -> R.string.security_owe
        SecurityType.EAP -> R.string.security_eap
        SecurityType.EAP_WPA3 -> R.string.security_eap_wpa3
        SecurityType.UNKNOWN -> R.string.security_unknown
    }
)

@Composable
fun SignalQuality.localizedLabel(): String = stringResource(
    when (this) {
        SignalQuality.EXCELLENT -> R.string.signal_excellent
        SignalQuality.GOOD -> R.string.signal_good
        SignalQuality.FAIR -> R.string.signal_fair
        SignalQuality.WEAK -> R.string.signal_weak
        SignalQuality.VERY_WEAK -> R.string.signal_very_weak
    }
)

@Composable
fun WifiStandard.localizedLabel(): String = stringResource(
    when (this) {
        WifiStandard.WIFI_4 -> R.string.standard_wifi4
        WifiStandard.WIFI_5 -> R.string.standard_wifi5
        WifiStandard.WIFI_6 -> R.string.standard_wifi6
        WifiStandard.WIFI_6E -> R.string.standard_wifi6e
        WifiStandard.WIFI_7 -> R.string.standard_wifi7
        WifiStandard.UNKNOWN -> R.string.standard_unknown
    }
)

@Composable
fun ChannelWidth.localizedLabel(): String = if (this == ChannelWidth.UNKNOWN) {
    stringResource(R.string.width_unknown)
} else {
    stringResource(R.string.width_mhz, widthMhz)
}

@Composable
fun NetworkSortOption.localizedLabel(): String = stringResource(
    when (this) {
        NetworkSortOption.SIGNAL_STRENGTH -> R.string.sort_signal
        NetworkSortOption.CHANNEL -> R.string.sort_channel
        NetworkSortOption.SSID -> R.string.sort_ssid
    }
)

@Composable
fun displaySsid(ssid: String, hidden: Boolean = ssid.isBlank()): String {
    return if (hidden || ssid.isBlank()) stringResource(R.string.hidden_network) else ssid
}

@Composable
fun WifiNetwork.localizedDisplaySsid(): String = displaySsid(ssid, hiddenSsid)

@Composable
fun vendorLabel(vendor: String, locallyAdministered: Boolean): String? {
    return when {
        locallyAdministered -> stringResource(R.string.vendor_randomized)
        vendor.isNotBlank() -> vendor
        else -> null
    }
}

@Composable
fun ChannelExplanation.localizedText(): String {
    val parts = mutableListOf<String>()
    parts += stringResource(
        when (scoreBand) {
            ChannelScoreBand.EXCELLENT -> R.string.score_excellent
            ChannelScoreBand.GOOD -> R.string.score_good
            ChannelScoreBand.AVERAGE -> R.string.score_average
            ChannelScoreBand.WEAK -> R.string.score_weak
            ChannelScoreBand.POOR -> R.string.score_poor
        }
    )
    if (overlappingCount == 0) {
        parts += stringResource(
            if (evaluateForeign) R.string.no_foreign_interference else R.string.no_interference
        )
    } else {
        val interference = if (evaluateForeign) {
            pluralStringResource(R.plurals.foreign_networks_interfere, overlappingCount, overlappingCount)
        } else {
            pluralStringResource(R.plurals.networks_interfere, overlappingCount, overlappingCount)
        }
        parts += if (strongCount > 0) {
            stringResource(
                R.string.interference_with_strong,
                interference,
                pluralStringResource(R.plurals.strong_networks, strongCount, strongCount)
            )
        } else {
            interference
        }
    }
    when (hint) {
        ChannelHint.NON_OVERLAPPING_24 -> parts += stringResource(R.string.non_overlapping)
        ChannelHint.DFS -> parts += stringResource(R.string.dfs_channel)
        ChannelHint.PSC -> parts += stringResource(R.string.psc_channel)
        ChannelHint.NONE -> Unit
    }
    return parts.joinToString(" · ")
}

@Composable
fun ChannelVerdict.localizedText(): String {
    val name = displaySsid(ssid)
    return if (optimal) {
        stringResource(R.string.verdict_optimal, currentChannel, name)
    } else {
        stringResource(
            R.string.verdict_switch,
            name,
            currentChannel,
            currentScore,
            bestChannel,
            bestScore,
            bestScore - currentScore
        )
    }
}

@Composable
fun ChannelConnectionNote.localizedText(): String {
    return stringResource(
        R.string.connection_note_other_band,
        connectedBand.localizedLabel(),
        connectedChannel,
        viewedBand.localizedLabel()
    )
}

@Composable
fun QualityVerdict.localizedLabel(): String = stringResource(
    when (this) {
        QualityVerdict.GOOD -> R.string.quality_verdict_good
        QualityVerdict.WIFI_PROBLEM -> R.string.quality_verdict_wifi
        QualityVerdict.INTERNET_PROBLEM -> R.string.quality_verdict_internet
        QualityVerdict.MIXED -> R.string.quality_verdict_mixed
        QualityVerdict.INCOMPLETE -> R.string.quality_verdict_incomplete
    }
)


@Composable
fun QualityTargetRole.localizedLabel(): String = stringResource(
    when (this) {
        QualityTargetRole.GATEWAY -> R.string.quality_target_gateway
        QualityTargetRole.PUBLIC_DNS -> R.string.quality_target_dns
        QualityTargetRole.CUSTOM -> R.string.quality_target_custom
    }
)

