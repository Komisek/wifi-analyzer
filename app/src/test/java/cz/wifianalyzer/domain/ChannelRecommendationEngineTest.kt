package cz.wifianalyzer.domain

import org.junit.Assert.*
import org.junit.Test

class ChannelRecommendationEngineTest {
    
    // ==================== Score Calculation Tests ====================
    
    @Test
    fun `calculateChannelScore returns max score for empty network list`() {
        val score = ChannelRecommendationEngine.calculateChannelScore(
            channel = 6,
            channelWidth = ChannelWidth.WIDTH_20_MHZ,
            networks = emptyList(),
            band = WifiBand.BAND_2_4_GHZ
        )
        assertEquals(100, score)
    }
    
    @Test
    fun `calculateChannelScore returns lower score for channel with strong interference`() {
        val network = createTestNetwork(
            channel = 6,
            rssi = -40,
            channelWidth = ChannelWidth.WIDTH_20_MHZ,
            band = WifiBand.BAND_2_4_GHZ
        )
        
        val score = ChannelRecommendationEngine.calculateChannelScore(
            channel = 6,
            channelWidth = ChannelWidth.WIDTH_20_MHZ,
            networks = listOf(network),
            band = WifiBand.BAND_2_4_GHZ
        )
        
        assertTrue(score < 100)
    }
    
    @Test
    fun `calculateChannelScore returns higher score for non-overlapping channel in 2_4 GHz`() {
        val network = createTestNetwork(
            channel = 1,
            rssi = -50,
            channelWidth = ChannelWidth.WIDTH_20_MHZ,
            band = WifiBand.BAND_2_4_GHZ
        )
        
        val scoreChannel6 = ChannelRecommendationEngine.calculateChannelScore(
            channel = 6,
            channelWidth = ChannelWidth.WIDTH_20_MHZ,
            networks = listOf(network),
            band = WifiBand.BAND_2_4_GHZ
        )
        
        val scoreChannel3 = ChannelRecommendationEngine.calculateChannelScore(
            channel = 3,
            channelWidth = ChannelWidth.WIDTH_20_MHZ,
            networks = listOf(network),
            band = WifiBand.BAND_2_4_GHZ
        )
        
        assertTrue(scoreChannel6 > scoreChannel3)
    }
    
    @Test
    fun `calculateChannelScore gives bonus to non-overlapping channels 1, 6, 11`() {
        // With no networks, non-overlapping channels should have bonus
        val score1 = ChannelRecommendationEngine.calculateChannelScore(
            channel = 1,
            channelWidth = ChannelWidth.WIDTH_20_MHZ,
            networks = emptyList(),
            band = WifiBand.BAND_2_4_GHZ
        )
        
        val score2 = ChannelRecommendationEngine.calculateChannelScore(
            channel = 2,
            channelWidth = ChannelWidth.WIDTH_20_MHZ,
            networks = emptyList(),
            band = WifiBand.BAND_2_4_GHZ
        )
        
        val score6 = ChannelRecommendationEngine.calculateChannelScore(
            channel = 6,
            channelWidth = ChannelWidth.WIDTH_20_MHZ,
            networks = emptyList(),
            band = WifiBand.BAND_2_4_GHZ
        )
        
        val score11 = ChannelRecommendationEngine.calculateChannelScore(
            channel = 11,
            channelWidth = ChannelWidth.WIDTH_20_MHZ,
            networks = emptyList(),
            band = WifiBand.BAND_2_4_GHZ
        )
        
        // Non-overlapping channels (1, 6, 11) should have bonus over other channels
        assertTrue("Channel 1 (score=$score1) should be >= channel 2 (score=$score2)", score1 >= score2)
        assertTrue("Channel 6 (score=$score6) should be >= channel 2 (score=$score2)", score6 >= score2)
        assertTrue("Channel 11 (score=$score11) should be >= channel 2 (score=$score2)", score11 >= score2)
        // Non-overlapping channels should all be capped at max score (100) or max + bonus (105 capped to 100)
        assertEquals("Channel 1 should have max score", 100, score1)
        assertEquals("Channel 6 should have max score", 100, score6)
        assertEquals("Channel 11 should have max score", 100, score11)
    }
    
    @Test
    fun `calculateChannelScore considers RSSI weight - stronger signals cause more interference`() {
        val strongNetwork = createTestNetwork(
            channel = 6,
            rssi = -40,
            channelWidth = ChannelWidth.WIDTH_20_MHZ,
            band = WifiBand.BAND_2_4_GHZ
        )
        
        val weakNetwork = createTestNetwork(
            channel = 6,
            rssi = -80,
            channelWidth = ChannelWidth.WIDTH_20_MHZ,
            band = WifiBand.BAND_2_4_GHZ
        )
        
        val scoreWithStrong = ChannelRecommendationEngine.calculateChannelScore(
            channel = 6,
            channelWidth = ChannelWidth.WIDTH_20_MHZ,
            networks = listOf(strongNetwork),
            band = WifiBand.BAND_2_4_GHZ
        )
        
        val scoreWithWeak = ChannelRecommendationEngine.calculateChannelScore(
            channel = 6,
            channelWidth = ChannelWidth.WIDTH_20_MHZ,
            networks = listOf(weakNetwork),
            band = WifiBand.BAND_2_4_GHZ
        )
        
        assertTrue(scoreWithWeak > scoreWithStrong)
    }
    
    // ==================== RSSI Weight Tests ====================
    
    @Test
    fun `calculateRssiWeight returns higher weight for stronger signals`() {
        val strongWeight = ChannelRecommendationEngine.calculateRssiWeight(-40)
        val weakWeight = ChannelRecommendationEngine.calculateRssiWeight(-80)
        
        assertTrue(strongWeight > weakWeight)
    }
    
    @Test
    fun `calculateRssiWeight returns values between 0 and 1`() {
        for (rssi in -100..-20) {
            val weight = ChannelRecommendationEngine.calculateRssiWeight(rssi)
            assertTrue(weight >= 0.0)
            assertTrue(weight <= 1.0)
        }
    }
    
    @Test
    fun `calculateRssiWeight returns near 0 for very weak signals`() {
        val weight = ChannelRecommendationEngine.calculateRssiWeight(-100)
        assertTrue(weight < 0.1)
    }
    
    @Test
    fun `calculateRssiWeight returns near 1 for very strong signals`() {
        val weight = ChannelRecommendationEngine.calculateRssiWeight(-20)
        assertTrue(weight > 0.9)
    }
    
    // ==================== Recommendations Tests ====================
    
    @Test
    fun `getRecommendations returns sorted list by score descending`() {
        val network = createTestNetwork(
            channel = 6,
            rssi = -50,
            channelWidth = ChannelWidth.WIDTH_20_MHZ,
            band = WifiBand.BAND_2_4_GHZ
        )
        
        val recommendations = ChannelRecommendationEngine.getRecommendations(
            networks = listOf(network),
            band = WifiBand.BAND_2_4_GHZ
        )
        
        for (i in 0 until recommendations.size - 1) {
            assertTrue(recommendations[i].score >= recommendations[i + 1].score)
        }
    }
    
    @Test
    fun `getRecommendations marks DFS channels correctly`() {
        val recommendations = ChannelRecommendationEngine.getRecommendations(
            networks = emptyList(),
            band = WifiBand.BAND_5_GHZ
        )
        
        val channel52 = recommendations.find { it.channel == 52 }
        val channel36 = recommendations.find { it.channel == 36 }
        
        assertNotNull(channel52)
        assertTrue(channel52!!.isDfs)
        
        assertNotNull(channel36)
        assertFalse(channel36!!.isDfs)
    }
    
    @Test
    fun `getRecommendations marks PSC channels correctly for 6 GHz`() {
        val recommendations = ChannelRecommendationEngine.getRecommendations(
            networks = emptyList(),
            band = WifiBand.BAND_6_GHZ
        )
        
        val channel5 = recommendations.find { it.channel == 5 }
        assertNotNull(channel5)
        assertTrue(channel5!!.isPsc)
    }
    
    @Test
    fun `getBestChannel returns channel with highest score`() {
        val network = createTestNetwork(
            channel = 1,
            rssi = -50,
            channelWidth = ChannelWidth.WIDTH_20_MHZ,
            band = WifiBand.BAND_2_4_GHZ
        )
        
        val best = ChannelRecommendationEngine.getBestChannel(
            networks = listOf(network),
            band = WifiBand.BAND_2_4_GHZ
        )
        
        assertNotNull(best)
        // Best channel should be one of the non-overlapping channels (1, 6, 11)
        // that is furthest from channel 1 with interference
        // Channel 6 or 11 should be best (both get bonus for non-overlapping)
        assertTrue(
            "Best channel should be 6 or 11, got ${best!!.channel}",
            best.channel == 6 || best.channel == 11
        )
    }
    
    // ==================== Interference Calculation Tests ====================
    
    @Test
    fun `calculateInterference returns 0 for different bands`() {
        val network1 = createTestNetwork(
            channel = 6,
            rssi = -50,
            channelWidth = ChannelWidth.WIDTH_20_MHZ,
            band = WifiBand.BAND_2_4_GHZ
        )
        
        val network2 = createTestNetwork(
            channel = 36,
            rssi = -50,
            channelWidth = ChannelWidth.WIDTH_20_MHZ,
            band = WifiBand.BAND_5_GHZ
        )
        
        val interference = ChannelRecommendationEngine.calculateInterference(network1, network2)
        assertEquals(0.0, interference, 0.01)
    }
    
    @Test
    fun `calculateInterference returns positive value for same channel`() {
        val network1 = createTestNetwork(
            channel = 6,
            rssi = -50,
            channelWidth = ChannelWidth.WIDTH_20_MHZ,
            band = WifiBand.BAND_2_4_GHZ
        )
        
        val network2 = createTestNetwork(
            channel = 6,
            rssi = -50,
            channelWidth = ChannelWidth.WIDTH_20_MHZ,
            band = WifiBand.BAND_2_4_GHZ
        )
        
        val interference = ChannelRecommendationEngine.calculateInterference(network1, network2)
        assertTrue(interference > 0)
    }
    
    // ==================== Helper Function ====================
    
    private fun createTestNetwork(
        channel: Int,
        rssi: Int,
        channelWidth: ChannelWidth,
        band: WifiBand
    ): WifiNetwork {
        val frequency = FrequencyChannelMapper.channelToFrequency(channel, band)
        return WifiNetwork(
            ssid = "TestNetwork",
            bssid = "00:11:22:33:44:55",
            rssi = rssi,
            frequencyMhz = frequency,
            channelWidth = channelWidth,
            wifiStandard = WifiStandard.WIFI_6,
            securityType = SecurityType.WPA3
        )
    }
}
