package cz.wifianalyzer.domain

import org.junit.Assert.*
import org.junit.Test

class OuiLookupTest {
    
    @Test
    fun `getVendor returns Ubiquiti for Ubiquiti OUI`() {
        assertEquals("Ubiquiti", OuiLookup.getVendor("24:5A:4C:00:00:00"))
        assertEquals("Ubiquiti", OuiLookup.getVendor("FC:EC:DA:11:22:33"))
    }
    
    @Test
    fun `getVendor returns MikroTik for MikroTik OUI`() {
        assertEquals("MikroTik", OuiLookup.getVendor("48:8F:5A:00:00:00"))
        assertEquals("MikroTik", OuiLookup.getVendor("C4:AD:34:AA:BB:CC"))
    }
    
    @Test
    fun `getVendor returns TP-Link for TP-Link OUI`() {
        assertEquals("TP-Link", OuiLookup.getVendor("54:C8:0F:00:00:00"))
        assertEquals("TP-Link", OuiLookup.getVendor("F4:EC:38:11:22:33"))
    }
    
    @Test
    fun `getVendor returns ASUS for ASUS OUI`() {
        assertEquals("ASUS", OuiLookup.getVendor("04:92:26:00:00:00"))
        assertEquals("ASUS", OuiLookup.getVendor("AC:9E:17:AA:BB:CC"))
    }
    
    @Test
    fun `getVendor returns Cisco for Cisco OUI`() {
        assertEquals("Cisco", OuiLookup.getVendor("00:00:0C:00:00:00"))
    }
    
    @Test
    fun `getVendor returns Cisco Meraki for Meraki OUI`() {
        assertEquals("Cisco Meraki", OuiLookup.getVendor("18:33:9D:00:00:00"))
    }
    
    @Test
    fun `getVendor returns Aruba for Aruba OUI`() {
        assertEquals("Aruba", OuiLookup.getVendor("00:0B:86:00:00:00"))
        assertEquals("Aruba", OuiLookup.getVendor("D8:C7:C8:11:22:33"))
    }
    
    @Test
    fun `getVendor returns Netgear for Netgear OUI`() {
        assertEquals("Netgear", OuiLookup.getVendor("00:14:6C:00:00:00"))
        assertEquals("Netgear", OuiLookup.getVendor("F8:32:E4:AA:BB:CC"))
    }
    
    @Test
    fun `getVendor returns Apple for Apple OUI`() {
        assertEquals("Apple", OuiLookup.getVendor("00:03:93:00:00:00"))
        assertEquals("Apple", OuiLookup.getVendor("F8:E0:79:11:22:33"))
    }
    
    @Test
    fun `getVendor returns Google for Google OUI`() {
        assertEquals("Google", OuiLookup.getVendor("54:60:09:00:00:00"))
        assertEquals("Google Nest", OuiLookup.getVendor("18:D6:C7:AA:BB:CC"))
    }
    
    @Test
    fun `getVendor returns Huawei for Huawei OUI`() {
        assertEquals("Huawei", OuiLookup.getVendor("00:0C:E5:00:00:00"))
        assertEquals("Huawei", OuiLookup.getVendor("FC:48:EF:11:22:33"))
    }
    
    @Test
    fun `getVendor returns empty string for unknown OUI`() {
        assertEquals("", OuiLookup.getVendor("FF:FF:FF:00:00:00"))
        assertEquals("", OuiLookup.getVendor("11:11:11:22:33:44"))
    }
    
    @Test
    fun `getVendor handles lowercase MAC addresses`() {
        assertEquals("Ubiquiti", OuiLookup.getVendor("24:5a:4c:00:00:00"))
    }
    
    @Test
    fun `getVendor handles dash-separated MAC addresses`() {
        assertEquals("Ubiquiti", OuiLookup.getVendor("24-5A-4C-00-00-00"))
    }
    
    @Test
    fun `isKnownVendor returns true for known vendor`() {
        assertTrue(OuiLookup.isKnownVendor("24:5A:4C:00:00:00"))
        assertTrue(OuiLookup.isKnownVendor("54:C8:0F:11:22:33"))
    }
    
    @Test
    fun `isKnownVendor returns false for unknown vendor`() {
        assertFalse(OuiLookup.isKnownVendor("FF:FF:FF:00:00:00"))
        assertFalse(OuiLookup.isKnownVendor("11:11:11:22:33:44"))
    }
}
