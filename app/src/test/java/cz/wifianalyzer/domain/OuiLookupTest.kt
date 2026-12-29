package cz.wifianalyzer.domain

import org.junit.Assert.*
import org.junit.BeforeClass
import org.junit.Test
import java.io.File
import java.util.zip.GZIPInputStream

class OuiLookupTest {

    companion object {
        @JvmStatic
        @BeforeClass
        fun loadDatabase() {
            OuiTestSupport.loadGeneratedAsset()
        }
    }

    @Test
    fun `getVendor returns Ubiquiti for Ubiquiti OUI`() {
        assertEquals("Ubiquiti Inc", OuiLookup.getVendor("24:5A:4C:00:00:00"))
        assertEquals("Ubiquiti Inc", OuiLookup.getVendor("FC:EC:DA:11:22:33"))
    }

    @Test
    fun `getVendor returns MikroTik manufacturer for Routerboard OUI`() {
        assertEquals("Routerboard.com", OuiLookup.getVendor("48:8F:5A:00:00:00"))
        assertEquals("Routerboard.com", OuiLookup.getVendor("C4:AD:34:AA:BB:CC"))
    }

    @Test
    fun `getVendor returns TP-Link for TP-Link OUI`() {
        assertTrue(OuiLookup.getVendor("54:C8:0F:00:00:00").contains("TP-LINK", ignoreCase = true))
        assertTrue(OuiLookup.getVendor("F4:EC:38:11:22:33").contains("TP-LINK", ignoreCase = true))
    }

    @Test
    fun `getVendor returns ASUS for ASUS OUI`() {
        assertTrue(OuiLookup.getVendor("04:92:26:00:00:00").contains("ASUS", ignoreCase = true))
        assertTrue(OuiLookup.getVendor("AC:9E:17:AA:BB:CC").contains("ASUS", ignoreCase = true))
    }

    @Test
    fun `getVendor returns Cisco for Cisco OUI`() {
        assertTrue(OuiLookup.getVendor("00:00:0C:00:00:00").contains("Cisco", ignoreCase = true))
    }

    @Test
    fun `getVendor returns Cisco for Meraki OUI`() {
        assertTrue(OuiLookup.getVendor("18:33:9D:00:00:00").contains("Cisco", ignoreCase = true))
    }

    @Test
    fun `getVendor returns Hewlett Packard Enterprise for former Aruba OUI`() {
        assertTrue(OuiLookup.getVendor("00:0B:86:00:00:00").contains("Hewlett Packard", ignoreCase = true))
        assertTrue(OuiLookup.getVendor("D8:C7:C8:11:22:33").contains("Hewlett Packard", ignoreCase = true))
    }

    @Test
    fun `getVendor returns Netgear for Netgear OUI`() {
        assertEquals("NETGEAR", OuiLookup.getVendor("00:14:6C:00:00:00"))
    }

    @Test
    fun `getVendor returns Apple for Apple OUI`() {
        assertTrue(OuiLookup.getVendor("00:03:93:00:00:00").contains("Apple", ignoreCase = true))
    }

    @Test
    fun `getVendor returns Google for Google OUI`() {
        assertTrue(OuiLookup.getVendor("54:60:09:00:00:00").contains("Google", ignoreCase = true))
    }

    @Test
    fun `getVendor returns Huawei for Huawei OUI`() {
        assertTrue(OuiLookup.getVendor("FC:48:EF:11:22:33").contains("HUAWEI", ignoreCase = true))
    }

    @Test
    fun `getVendor returns empty string for unknown OUI`() {
        assertEquals("", OuiLookup.getVendor("F0:00:00:00:00:00"))
    }

    @Test
    fun `getVendor handles lowercase MAC addresses`() {
        assertEquals("Ubiquiti Inc", OuiLookup.getVendor("24:5a:4c:00:00:00"))
    }

    @Test
    fun `getVendor handles dash-separated MAC addresses`() {
        assertEquals("Ubiquiti Inc", OuiLookup.getVendor("24-5A-4C-00-00-00"))
    }

    @Test
    fun `isKnownVendor returns true for known vendor`() {
        assertTrue(OuiLookup.isKnownVendor("24:5A:4C:00:00:00"))
        assertTrue(OuiLookup.isKnownVendor("54:C8:0F:11:22:33"))
    }

    @Test
    fun `isKnownVendor returns false for unknown vendor`() {
        assertFalse(OuiLookup.isKnownVendor("F0:00:00:00:00:00"))
    }

    @Test
    fun `locally administered MAC is not looked up`() {
        assertTrue(OuiLookup.isLocallyAdministered("02:00:00:00:00:00"))
        assertTrue(OuiLookup.isLocallyAdministered("DA:A1:19:00:00:00"))
        val lookup = OuiLookup.lookup("02:11:22:33:44:55")
        assertTrue(lookup.locallyAdministered)
        assertEquals("", lookup.vendorName)
        assertEquals("", OuiLookup.getVendor("06:F0:21:23:26:96"))
    }

    @Test
    fun `loader accepts gzip payload and unpacked bytes`() {
        val gzip = listOf(
            File("src/main/assets/oui/oui.bin"),
            File("app/src/main/assets/oui/oui.bin")
        ).first { it.exists() }.readBytes()
        OuiLookup.unload()
        OuiLookup.load(gzip)
        assertEquals("Ubiquiti Inc", OuiLookup.getVendor("24:5A:4C:00:00:00"))

        val unpacked = GZIPInputStream(gzip.inputStream()).use { it.readBytes() }
        OuiLookup.unload()
        OuiLookup.load(unpacked)
        assertEquals("Ubiquiti Inc", OuiLookup.getVendor("24:5A:4C:00:00:00"))
        OuiLookup.unload()
        OuiTestSupport.loadGeneratedAsset()
    }

    @Test
    fun `longest prefix match prefers MA-M over parent MA-L`() {
        // C8:5C:E2:F0 is not assigned in MA-M, so the 24-bit parent remains.
        assertEquals("IEEE Registration Authority", OuiLookup.getVendor("C8:5C:E2:F0:00:00"))
        assertEquals("SYNERGY SYSTEMS AND SOLUTIONS", OuiLookup.getVendor("C8:5C:E2:70:00:00"))
        assertEquals("San Telequip (P) Ltd.,", OuiLookup.getVendor("C8:5C:E2:A0:00:00"))
    }

    @Test
    fun `MA-S 36-bit prefix is resolved`() {
        // 8C:1F:64:FF:F0 is not assigned in MA-S, so the 24-bit parent remains.
        assertEquals("IEEE Registration Authority", OuiLookup.getVendor("8C:1F:64:FF:F0:00"))
        assertEquals("DATA ELECTRONIC DEVICES, INC", OuiLookup.getVendor("8C:1F:64:AF:A0:00"))
        assertEquals("QUERCUS TECHNOLOGIES, S.L.", OuiLookup.getVendor("8C:1F:64:9B:90:00"))
    }
}
