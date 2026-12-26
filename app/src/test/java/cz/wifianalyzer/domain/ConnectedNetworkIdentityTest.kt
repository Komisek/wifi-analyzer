package cz.wifianalyzer.domain

import org.junit.Assert.*
import org.junit.Test

class ConnectedNetworkIdentityTest {

    private fun scan(
        ssid: String,
        bssid: String,
        rssi: Int = -60,
        frequencyMhz: Int = 2462
    ) = WifiNetwork(
        ssid = ssid,
        bssid = bssid,
        rssi = rssi,
        frequencyMhz = frequencyMhz,
        channelWidth = ChannelWidth.WIDTH_20_MHZ,
        wifiStandard = WifiStandard.WIFI_4,
        securityType = SecurityType.WPA2
    )

    @Test
    fun `normalizeSsid strips quotes and whitespace`() {
        assertEquals("Komiskovi", ConnectedNetworkIdentity.normalizeSsid("\"Komiskovi\""))
        assertEquals("Komiskovi", ConnectedNetworkIdentity.normalizeSsid(" Komiskovi "))
    }

    @Test
    fun `isRedactedSsid detects Android placeholders`() {
        assertTrue(ConnectedNetworkIdentity.isRedactedSsid("<unknown ssid>"))
        assertTrue(ConnectedNetworkIdentity.isRedactedSsid("\"<unknown ssid>\""))
        assertTrue(ConnectedNetworkIdentity.isRedactedSsid("unknown ssid"))
        assertTrue(ConnectedNetworkIdentity.isRedactedSsid(""))
        assertFalse(ConnectedNetworkIdentity.isRedactedSsid("Komiskovi"))
    }

    @Test
    fun `isRedactedBssid detects placeholder MAC`() {
        assertTrue(ConnectedNetworkIdentity.isRedactedBssid("02:00:00:00:00:00"))
        assertTrue(ConnectedNetworkIdentity.isRedactedBssid("02:00:00:00:00:00".lowercase()))
        assertTrue(ConnectedNetworkIdentity.isRedactedBssid(""))
        assertFalse(ConnectedNetworkIdentity.isRedactedBssid("04:f0:21:23:26:96"))
    }

    @Test
    fun `matchScan prefers exact BSSID`() {
        val scans = listOf(
            scan("Komiskovi-guest", "06:f0:21:23:26:96", rssi = -66),
            scan("Komiskovi", "04:f0:21:23:26:96", rssi = -67)
        )

        val match = ConnectedNetworkIdentity.matchScan(
            ssid = "<unknown ssid>",
            bssid = "04:f0:21:23:26:96",
            frequencyMhz = 2462,
            scans = scans
        )

        assertEquals("Komiskovi", match?.ssid)
        assertEquals("04:f0:21:23:26:96", match?.bssid)
    }

    @Test
    fun `resolve fills redacted SSID and BSSID from matching scan`() {
        val scans = listOf(
            scan("Komiskovi", "04:F0:21:23:26:96", rssi = -67)
        )

        val resolved = ConnectedNetworkIdentity.resolve(
            ssid = "<unknown ssid>",
            bssid = "04:f0:21:23:26:96",
            frequencyMhz = 2462,
            scans = scans
        )

        assertEquals("Komiskovi", resolved.ssid)
        assertEquals("04:F0:21:23:26:96", resolved.bssid)
        assertEquals(SecurityType.WPA2, resolved.matchedScan?.securityType)
    }

    @Test
    fun `resolve keeps real WifiInfo identity when scan is missing`() {
        val resolved = ConnectedNetworkIdentity.resolve(
            ssid = "\"Komiskovi\"",
            bssid = "04:f0:21:23:26:96",
            frequencyMhz = 2462,
            scans = emptyList()
        )

        assertEquals("Komiskovi", resolved.ssid)
        assertEquals("04:F0:21:23:26:96", resolved.bssid)
        assertNull(resolved.matchedScan)
    }

    @Test
    fun `resolve does not invent identity when both values are redacted`() {
        val resolved = ConnectedNetworkIdentity.resolve(
            ssid = "<unknown ssid>",
            bssid = "02:00:00:00:00:00",
            frequencyMhz = 2462,
            scans = listOf(scan("Komiskovi", "04:f0:21:23:26:96"))
        )

        assertEquals("<unknown ssid>", resolved.ssid)
        assertEquals("02:00:00:00:00:00", resolved.bssid)
        assertNull(resolved.matchedScan)
    }

    @Test
    fun `roamingChangeCount ignores redacted BSSID placeholders`() {
        val measurements = listOf(
            SignalMeasurement(-67, "04:f0:21:23:26:96", 1000),
            SignalMeasurement(-68, "02:00:00:00:00:00", 2000),
            SignalMeasurement(-66, "06:f0:21:23:26:96", 3000)
        )

        assertEquals(1, ConnectedNetworkIdentity.roamingChangeCount(measurements))
        assertEquals(listOf(2), ConnectedNetworkIdentity.roamingMarkerIndices(measurements))
    }
}
