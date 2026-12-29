package cz.wifianalyzer.domain

import org.junit.Assert.*
import org.junit.Test

class HistoryComparisonTest {

    private fun ap(bssid: String, rssi: Int, channelFreq: Int) = WifiNetwork(
        ssid = "Home",
        bssid = bssid,
        rssi = rssi,
        frequencyMhz = channelFreq,
        channelWidth = ChannelWidth.WIDTH_20_MHZ,
        wifiStandard = WifiStandard.WIFI_4,
        securityType = SecurityType.WPA2
    )

    @Test
    fun `comparison reports rssi delta channel change and co-channel interference`() {
        val before = SessionComparisonInput(
            id = 1,
            label = "before",
            timestampMs = 1,
            connectedSsid = "Home",
            connectedBssid = "00:11:22:33:44:01",
            connectedChannel = 6,
            connectedRssi = -70,
            connectedBand = WifiBand.BAND_2_4_GHZ,
            networks = listOf(
                ap("00:11:22:33:44:01", -70, 2437),
                ap("00:11:22:33:44:99", -50, 2437),
                ap("00:11:22:33:44:98", -60, 2437)
            )
        )
        val after = SessionComparisonInput(
            id = 2,
            label = "after",
            timestampMs = 2,
            connectedSsid = "Home",
            connectedBssid = "00:11:22:33:44:01",
            connectedChannel = 11,
            connectedRssi = -55,
            connectedBand = WifiBand.BAND_2_4_GHZ,
            networks = listOf(
                ap("00:11:22:33:44:01", -55, 2462),
                ap("00:11:22:33:44:97", -72, 2462)
            )
        )

        val result = HistoryComparison.compare(before, after)
        assertEquals(15, result.rssiDeltaDbm)
        assertTrue(result.channelChanged)
        assertEquals(2, result.beforeCoChannelCount)
        assertEquals(1, result.afterCoChannelCount)
        assertEquals(-50, result.beforeStrongestInterfererRssi)
        assertEquals(-72, result.afterStrongestInterfererRssi)
    }
}
