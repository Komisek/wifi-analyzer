package cz.wifianalyzer.domain

import org.junit.Assert.*
import org.junit.Test

class SessionJsonTest {
    @Test
    fun `round trip scan snapshot json`() {
        val networks = listOf(
            WifiNetwork(
                ssid = "Home",
                bssid = "00:11:22:33:44:55",
                rssi = -48,
                frequencyMhz = 5180,
                channelWidth = ChannelWidth.WIDTH_80_MHZ,
                wifiStandard = WifiStandard.WIFI_6,
                securityType = SecurityType.WPA2,
                timestamp = 1234
            )
        )
        val decoded = SessionJson.decodeNetworks(SessionJson.encodeNetworks(networks))
        assertEquals(1, decoded.size)
        assertEquals("Home", decoded[0].ssid)
        assertEquals(-48, decoded[0].rssi)
        assertEquals(ChannelWidth.WIDTH_80_MHZ, decoded[0].channelWidth)
        assertEquals(SecurityType.WPA2, decoded[0].securityType)
    }
}
