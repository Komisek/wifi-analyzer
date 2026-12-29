package cz.wifianalyzer.domain

import org.junit.Assert.*
import org.junit.Test

class ScanExportTest {

    private val network = WifiNetwork(
        ssid = "Cafe, \"Lobby\"",
        bssid = "00:11:22:33:44:55",
        rssi = -61,
        frequencyMhz = 5180,
        channelWidth = ChannelWidth.WIDTH_80_MHZ,
        wifiStandard = WifiStandard.WIFI_6,
        securityType = SecurityType.WPA3,
        timestamp = 1_700_000_000_000
    )

    @Test
    fun `csvEscape quotes commas and doubled quotes`() {
        assertEquals("plain", ScanExport.csvEscape("plain"))
        assertEquals("\"Cafe, Lobby\"", ScanExport.csvEscape("Cafe, Lobby"))
        assertEquals("\"say \"\"hello\"\"\"", ScanExport.csvEscape("say \"hello\""))
        assertEquals("\"line\nbreak\"", ScanExport.csvEscape("line\nbreak"))
    }

    @Test
    fun `scan CSV contains header and escaped SSID`() {
        val csv = ScanExport.scanCsv(listOf(network), 1_700_000_000_000, "00:11:22:33:44:55")
        val lines = csv.trim().lines()
        assertEquals(ScanExport.CSV_HEADER.joinToString(","), lines[0])
        assertTrue(lines[1].contains("\"Cafe, \"\"Lobby\"\"\""))
        assertTrue(lines[1].endsWith("true"))
        assertTrue(lines[1].contains("WPA3"))
        assertTrue(lines[1].contains("5 GHz"))
    }

    @Test
    fun `scan JSON escapes quotes in SSID`() {
        val json = ScanExport.scanJson(listOf(network), 1_700_000_000_000, null)
        assertTrue(json.contains("\"ssid\": \"Cafe, \\\"Lobby\\\"\""))
        assertTrue(json.contains("\"connected\": false"))
        assertTrue(json.contains("\"security\": \"WPA3\""))
    }
}
