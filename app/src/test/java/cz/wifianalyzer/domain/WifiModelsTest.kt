package cz.wifianalyzer.domain

import org.junit.Assert.*
import org.junit.Test

class WifiModelsTest {

    companion object {
        @JvmStatic
        @org.junit.BeforeClass
        fun loadOui() {
            OuiTestSupport.loadGeneratedAsset()
        }
    }
    
    // ==================== WifiBand Tests ====================
    
    @Test
    fun `WifiBand fromFrequency returns correct band for 2_4 GHz frequencies`() {
        assertEquals(WifiBand.BAND_2_4_GHZ, WifiBand.fromFrequency(2412))
        assertEquals(WifiBand.BAND_2_4_GHZ, WifiBand.fromFrequency(2437))
        assertEquals(WifiBand.BAND_2_4_GHZ, WifiBand.fromFrequency(2484))
    }
    
    @Test
    fun `WifiBand fromFrequency returns correct band for 5 GHz frequencies`() {
        assertEquals(WifiBand.BAND_5_GHZ, WifiBand.fromFrequency(5180))
        assertEquals(WifiBand.BAND_5_GHZ, WifiBand.fromFrequency(5500))
        assertEquals(WifiBand.BAND_5_GHZ, WifiBand.fromFrequency(5825))
    }
    
    @Test
    fun `WifiBand fromFrequency returns correct band for 6 GHz frequencies`() {
        assertEquals(WifiBand.BAND_6_GHZ, WifiBand.fromFrequency(5935))
        assertEquals(WifiBand.BAND_6_GHZ, WifiBand.fromFrequency(6500))
        assertEquals(WifiBand.BAND_6_GHZ, WifiBand.fromFrequency(7100))
    }
    
    // ==================== WifiStandard Tests ====================
    
    @Test
    fun `WifiStandard fromAndroidStandard returns correct standards`() {
        assertEquals(WifiStandard.WIFI_4, WifiStandard.fromAndroidStandard(4, 2437))
        assertEquals(WifiStandard.WIFI_5, WifiStandard.fromAndroidStandard(5, 5180))
        assertEquals(WifiStandard.WIFI_6, WifiStandard.fromAndroidStandard(6, 5180))
        assertEquals(WifiStandard.WIFI_6E, WifiStandard.fromAndroidStandard(6, 5955))
        assertEquals(WifiStandard.WIFI_7, WifiStandard.fromAndroidStandard(7, 5955))
    }
    
    @Test
    fun `WifiStandard fromAndroidStandard returns WIFI_6E for 6 GHz with standard 6`() {
        assertEquals(WifiStandard.WIFI_6E, WifiStandard.fromAndroidStandard(6, 6000))
    }
    
    // ==================== ChannelWidth Tests ====================
    
    @Test
    fun `ChannelWidth fromAndroidChannelWidth returns correct widths`() {
        assertEquals(ChannelWidth.WIDTH_20_MHZ, ChannelWidth.fromAndroidChannelWidth(0))
        assertEquals(ChannelWidth.WIDTH_40_MHZ, ChannelWidth.fromAndroidChannelWidth(1))
        assertEquals(ChannelWidth.WIDTH_80_MHZ, ChannelWidth.fromAndroidChannelWidth(2))
        assertEquals(ChannelWidth.WIDTH_160_MHZ, ChannelWidth.fromAndroidChannelWidth(3))
        assertEquals(ChannelWidth.WIDTH_80_MHZ, ChannelWidth.fromAndroidChannelWidth(4)) // 80+80
        assertEquals(ChannelWidth.WIDTH_320_MHZ, ChannelWidth.fromAndroidChannelWidth(5))
    }
    
    @Test
    fun `ChannelWidth widthMhz returns correct values`() {
        assertEquals(20, ChannelWidth.WIDTH_20_MHZ.widthMhz)
        assertEquals(40, ChannelWidth.WIDTH_40_MHZ.widthMhz)
        assertEquals(80, ChannelWidth.WIDTH_80_MHZ.widthMhz)
        assertEquals(160, ChannelWidth.WIDTH_160_MHZ.widthMhz)
        assertEquals(320, ChannelWidth.WIDTH_320_MHZ.widthMhz)
    }
    
    // ==================== SecurityType Tests ====================
    
    @Test
    fun `SecurityType fromAndroidSecurityType handles WPA3`() {
        assertEquals(SecurityType.WPA3, SecurityType.fromAndroidSecurityType(intArrayOf(4)))
    }
    
    @Test
    fun `SecurityType fromAndroidSecurityType handles WPA2`() {
        assertEquals(SecurityType.WPA2, SecurityType.fromAndroidSecurityType(intArrayOf(2)))
    }
    
    @Test
    fun `SecurityType fromAndroidSecurityType handles mixed WPA2_WPA3`() {
        assertEquals(SecurityType.WPA2_WPA3, SecurityType.fromAndroidSecurityType(intArrayOf(2, 4)))
    }
    
    @Test
    fun `SecurityType fromAndroidSecurityType handles Open`() {
        assertEquals(SecurityType.OPEN, SecurityType.fromAndroidSecurityType(intArrayOf(0)))
    }
    
    @Test
    fun `SecurityType fromAndroidSecurityType handles OWE`() {
        assertEquals(SecurityType.OWE, SecurityType.fromAndroidSecurityType(intArrayOf(6)))
    }

    @Test
    fun `SecurityType fromWifiInfoSecurityType maps current connection security`() {
        assertEquals(SecurityType.OPEN, SecurityType.fromWifiInfoSecurityType(0))
        assertEquals(SecurityType.WPA2, SecurityType.fromWifiInfoSecurityType(2))
        assertEquals(SecurityType.WPA3, SecurityType.fromWifiInfoSecurityType(4))
        assertEquals(SecurityType.EAP, SecurityType.fromWifiInfoSecurityType(3))
        assertEquals(SecurityType.OWE, SecurityType.fromWifiInfoSecurityType(6))
        assertEquals(SecurityType.UNKNOWN, SecurityType.fromWifiInfoSecurityType(-1))
    }
    
    // ==================== WifiNetwork Tests ====================
    
    @Test
    fun `WifiNetwork computes correct band from frequency`() {
        val network = WifiNetwork(
            ssid = "Test",
            bssid = "00:11:22:33:44:55",
            rssi = -50,
            frequencyMhz = 5180,
            channelWidth = ChannelWidth.WIDTH_80_MHZ,
            wifiStandard = WifiStandard.WIFI_6,
            securityType = SecurityType.WPA3
        )
        assertEquals(WifiBand.BAND_5_GHZ, network.band)
    }
    
    @Test
    fun `WifiNetwork computes correct channel from frequency`() {
        val network = WifiNetwork(
            ssid = "Test",
            bssid = "00:11:22:33:44:55",
            rssi = -50,
            frequencyMhz = 5180,
            channelWidth = ChannelWidth.WIDTH_80_MHZ,
            wifiStandard = WifiStandard.WIFI_6,
            securityType = SecurityType.WPA3
        )
        assertEquals(36, network.channel)
    }
    
    @Test
    fun `WifiNetwork displaySsid returns hidden network label for empty SSID`() {
        val network = WifiNetwork(
            ssid = "",
            bssid = "00:11:22:33:44:55",
            rssi = -50,
            frequencyMhz = 2437,
            channelWidth = ChannelWidth.WIDTH_20_MHZ,
            wifiStandard = WifiStandard.WIFI_4,
            securityType = SecurityType.WPA2
        )
        assertEquals("", network.displaySsid)
        assertTrue(network.hiddenSsid)
    }
    
    @Test
    fun `WifiNetwork displaySsid returns actual SSID when not empty`() {
        val network = WifiNetwork(
            ssid = "MyNetwork",
            bssid = "00:11:22:33:44:55",
            rssi = -50,
            frequencyMhz = 2437,
            channelWidth = ChannelWidth.WIDTH_20_MHZ,
            wifiStandard = WifiStandard.WIFI_4,
            securityType = SecurityType.WPA2
        )
        assertEquals("MyNetwork", network.displaySsid)
    }
    
    @Test
    fun `WifiNetwork signalQuality returns EXCELLENT for strong signal`() {
        val network = WifiNetwork(
            ssid = "Test",
            bssid = "00:11:22:33:44:55",
            rssi = -45,
            frequencyMhz = 2437,
            channelWidth = ChannelWidth.WIDTH_20_MHZ,
            wifiStandard = WifiStandard.WIFI_4,
            securityType = SecurityType.WPA2
        )
        assertEquals(SignalQuality.EXCELLENT, network.signalQuality)
    }
    
    @Test
    fun `WifiNetwork signalQuality returns GOOD for good signal`() {
        val network = WifiNetwork(
            ssid = "Test",
            bssid = "00:11:22:33:44:55",
            rssi = -55,
            frequencyMhz = 2437,
            channelWidth = ChannelWidth.WIDTH_20_MHZ,
            wifiStandard = WifiStandard.WIFI_4,
            securityType = SecurityType.WPA2
        )
        assertEquals(SignalQuality.GOOD, network.signalQuality)
    }
    
    @Test
    fun `WifiNetwork signalQuality returns FAIR for average signal`() {
        val network = WifiNetwork(
            ssid = "Test",
            bssid = "00:11:22:33:44:55",
            rssi = -65,
            frequencyMhz = 2437,
            channelWidth = ChannelWidth.WIDTH_20_MHZ,
            wifiStandard = WifiStandard.WIFI_4,
            securityType = SecurityType.WPA2
        )
        assertEquals(SignalQuality.FAIR, network.signalQuality)
    }
    
    @Test
    fun `WifiNetwork signalQuality returns WEAK for weak signal`() {
        val network = WifiNetwork(
            ssid = "Test",
            bssid = "00:11:22:33:44:55",
            rssi = -75,
            frequencyMhz = 2437,
            channelWidth = ChannelWidth.WIDTH_20_MHZ,
            wifiStandard = WifiStandard.WIFI_4,
            securityType = SecurityType.WPA2
        )
        assertEquals(SignalQuality.WEAK, network.signalQuality)
    }
    
    @Test
    fun `WifiNetwork signalQuality returns VERY_WEAK for very weak signal`() {
        val network = WifiNetwork(
            ssid = "Test",
            bssid = "00:11:22:33:44:55",
            rssi = -85,
            frequencyMhz = 2437,
            channelWidth = ChannelWidth.WIDTH_20_MHZ,
            wifiStandard = WifiStandard.WIFI_4,
            securityType = SecurityType.WPA2
        )
        assertEquals(SignalQuality.VERY_WEAK, network.signalQuality)
    }
    
    @Test
    fun `WifiNetwork vendor lookup works for known vendor`() {
        val network = WifiNetwork(
            ssid = "Test",
            bssid = "24:5A:4C:11:22:33", // Ubiquiti
            rssi = -50,
            frequencyMhz = 2437,
            channelWidth = ChannelWidth.WIDTH_20_MHZ,
            wifiStandard = WifiStandard.WIFI_4,
            securityType = SecurityType.WPA2
        )
        assertEquals("Ubiquiti Inc", network.vendor)
    }
    
    // ==================== NetworkSignalHistory Tests ====================
    
    @Test
    fun `NetworkSignalHistory computes correct stats`() {
        val measurements = listOf(
            SignalMeasurement(-50, "00:11:22:33:44:55", 1000),
            SignalMeasurement(-60, "00:11:22:33:44:55", 2000),
            SignalMeasurement(-55, "00:11:22:33:44:55", 3000)
        )
        
        val history = NetworkSignalHistory(
            ssid = "Test",
            bssid = "00:11:22:33:44:55",
            measurements = measurements
        )
        
        assertEquals(-55, history.currentRssi)
        assertEquals(-60, history.minRssi)
        assertEquals(-50, history.maxRssi)
        assertEquals(-55.0, history.avgRssi!!, 0.01)
    }
    
    @Test
    fun `ConnectedWifiInfo hides vendor when BSSID is redacted`() {
        val info = ConnectedWifiInfo(
            ssid = "<unknown ssid>",
            bssid = "02:00:00:00:00:00",
            rssi = -67,
            frequencyMhz = 2462,
            channelWidth = ChannelWidth.WIDTH_20_MHZ,
            wifiStandard = WifiStandard.WIFI_4,
            securityType = SecurityType.UNKNOWN,
            txLinkSpeedMbps = 52,
            rxLinkSpeedMbps = 104,
            maxTxLinkSpeedMbps = 0,
            maxRxLinkSpeedMbps = 0,
            ipv4Address = null,
            ipv6Addresses = emptyList(),
            gateway = null,
            dnsServers = emptyList(),
            subnetPrefixLength = null
        )

        assertTrue(info.isSsidRedacted)
        assertTrue(info.isBssidRedacted)
        assertEquals("<unknown ssid>", info.displaySsid)
        assertEquals("", info.vendor)
    }

    @Test
    fun `ConnectedWifiInfo exposes vendor for a real BSSID`() {
        val info = ConnectedWifiInfo(
            ssid = "\"Komiskovi\"",
            bssid = "24:5A:4C:11:22:33",
            rssi = -55,
            frequencyMhz = 2462,
            channelWidth = ChannelWidth.WIDTH_20_MHZ,
            wifiStandard = WifiStandard.WIFI_4,
            securityType = SecurityType.WPA2,
            txLinkSpeedMbps = 52,
            rxLinkSpeedMbps = 104,
            maxTxLinkSpeedMbps = 0,
            maxRxLinkSpeedMbps = 0,
            ipv4Address = null,
            ipv6Addresses = emptyList(),
            gateway = null,
            dnsServers = emptyList(),
            subnetPrefixLength = null
        )

        assertEquals("Komiskovi", info.displaySsid)
        assertEquals("Ubiquiti Inc", info.vendor)
        assertFalse(info.isBssidRedacted)
    }

    @Test
    fun `NetworkSignalHistory handles empty measurements`() {
        val history = NetworkSignalHistory(
            ssid = "Test",
            bssid = "00:11:22:33:44:55",
            measurements = emptyList()
        )
        
        assertNull(history.currentRssi)
        assertNull(history.minRssi)
        assertNull(history.maxRssi)
        assertNull(history.avgRssi)
    }
}
