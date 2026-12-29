package cz.wifianalyzer.domain

import org.junit.Assert.*
import org.junit.Test

class NetworkFiltersTest {

    private fun network(
        ssid: String,
        bssid: String,
        rssi: Int,
        frequencyMhz: Int = 2437,
        security: SecurityType = SecurityType.WPA2
    ) = WifiNetwork(
        ssid = ssid,
        bssid = bssid,
        rssi = rssi,
        frequencyMhz = frequencyMhz,
        channelWidth = ChannelWidth.WIDTH_20_MHZ,
        wifiStandard = WifiStandard.WIFI_4,
        securityType = security
    )

    private val sample = listOf(
        network("Home", "00:11:22:33:44:01", -45, 2437, SecurityType.WPA2),
        network("Home", "00:11:22:33:44:02", -60, 5180, SecurityType.WPA2),
        network("Cafe", "00:11:22:33:44:03", -70, 2412, SecurityType.OPEN),
        network("Corp", "00:11:22:33:44:04", -55, 5500, SecurityType.EAP),
        network("", "00:11:22:33:44:05", -80, 2462, SecurityType.WPA3)
    )

    @Test
    fun `security and rssi filters combine with band and search`() {
        val filtered = NetworkFilters.apply(
            sample,
            NetworkFilterCriteria(
                band = WifiBand.BAND_2_4_GHZ,
                query = "ho",
                securityTypes = setOf(SecurityType.WPA2),
                minRssiDbm = -50
            )
        )
        assertEquals(listOf("00:11:22:33:44:01"), filtered.map { it.bssid })
    }

    @Test
    fun `empty security set keeps every security type`() {
        val filtered = NetworkFilters.apply(sample, NetworkFilterCriteria(minRssiDbm = -100))
        assertEquals(sample.size, filtered.size)
    }

    @Test
    fun `grouping collects APs that share an SSID`() {
        val groups = NetworkFilters.groupBySsid(
            networks = sample.filter { it.ssid.isNotBlank() },
            connectedBssid = "00:11:22:33:44:02",
            sortOption = NetworkSortOption.SIGNAL_STRENGTH
        )
        val home = groups.first { it.ssid == "Home" }
        assertEquals(2, home.apCount)
        assertEquals(-45, home.strongestRssi)
        assertTrue(home.connected)
        assertEquals(listOf(WifiBand.BAND_2_4_GHZ, WifiBand.BAND_5_GHZ), home.bands)
        assertTrue(groups.first().connected)
    }

    @Test
    fun `hidden SSIDs are not merged into one group`() {
        val hidden = listOf(
            network("", "AA:AA:AA:AA:AA:01", -50),
            network("", "AA:AA:AA:AA:AA:02", -55)
        )
        val groups = NetworkFilters.groupBySsid(hidden, null, NetworkSortOption.SSID)
        assertEquals(2, groups.size)
    }
}
