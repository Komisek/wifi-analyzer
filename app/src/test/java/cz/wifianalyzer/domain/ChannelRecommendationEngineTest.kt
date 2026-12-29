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
    
    // ==================== Connected Network Awareness ====================

    @Test
    fun `own connected BSSID is excluded from interference on its channel`() {
        val ownNetwork = createTestNetwork(
            channel = 11,
            rssi = -40,
            channelWidth = ChannelWidth.WIDTH_20_MHZ,
            band = WifiBand.BAND_2_4_GHZ,
            ssid = "Komiskovi",
            bssid = "04:f0:21:23:26:96"
        )
        val connected = createConnectedWifi(
            ssid = "Komiskovi",
            bssid = "04:f0:21:23:26:96",
            channel = 11
        )

        val scoreWithoutExclusion = ChannelRecommendationEngine.calculateChannelScore(
            channel = 11,
            channelWidth = ChannelWidth.WIDTH_20_MHZ,
            networks = listOf(ownNetwork),
            band = WifiBand.BAND_2_4_GHZ
        )
        val recommendations = ChannelRecommendationEngine.getRecommendations(
            networks = listOf(ownNetwork),
            band = WifiBand.BAND_2_4_GHZ,
            connectedWifi = connected
        )
        val channel11 = recommendations.find { it.channel == 11 }

        assertTrue(scoreWithoutExclusion < 100)
        assertNotNull(channel11)
        assertEquals(100, channel11!!.score)
        assertEquals(0, channel11.interferingNetworkCount)
        assertTrue(channel11.explanation.evaluateForeign)
        assertEquals(0, channel11.explanation.overlappingCount)
        assertTrue(channel11.isCurrent)
    }

    @Test
    fun `same SSID and co-located multi-BSSID radios are treated as own network`() {
        val connectedBssid = "04:f0:21:23:26:96"
        val virtualBssid = "06:f0:21:23:26:96"
        val ownPrimary = createTestNetwork(
            channel = 11,
            rssi = -42,
            channelWidth = ChannelWidth.WIDTH_20_MHZ,
            band = WifiBand.BAND_2_4_GHZ,
            ssid = "Komiskovi",
            bssid = connectedBssid
        )
        val ownVirtual = createTestNetwork(
            channel = 11,
            rssi = -43,
            channelWidth = ChannelWidth.WIDTH_20_MHZ,
            band = WifiBand.BAND_2_4_GHZ,
            ssid = "Komiskovi-IoT",
            bssid = virtualBssid
        )
        val neighbor = createTestNetwork(
            channel = 1,
            rssi = -70,
            channelWidth = ChannelWidth.WIDTH_20_MHZ,
            band = WifiBand.BAND_2_4_GHZ,
            ssid = "Palkovci",
            bssid = "aa:bb:cc:dd:ee:ff"
        )
        val connected = createConnectedWifi(
            ssid = "Komiskovi",
            bssid = connectedBssid,
            channel = 11
        )

        assertTrue(ChannelRecommendationEngine.isOwnNetwork(ownPrimary, connected))
        assertTrue(ChannelRecommendationEngine.isOwnNetwork(ownVirtual, connected))
        assertFalse(ChannelRecommendationEngine.isOwnNetwork(neighbor, connected))

        val interfering = ChannelRecommendationEngine.networksForInterference(
            networks = listOf(ownPrimary, ownVirtual, neighbor),
            band = WifiBand.BAND_2_4_GHZ,
            connectedWifi = connected
        )
        assertEquals(listOf(neighbor.bssid), interfering.map { it.bssid })

        val channel11 = ChannelRecommendationEngine.getRecommendations(
            networks = listOf(ownPrimary, ownVirtual, neighbor),
            band = WifiBand.BAND_2_4_GHZ,
            connectedWifi = connected
        ).find { it.channel == 11 }

        assertNotNull(channel11)
        assertEquals(0, channel11!!.interferingNetworkCount)
        assertTrue(channel11.explanation.evaluateForeign)
        assertEquals(0, channel11.explanation.overlappingCount)
    }

    @Test
    fun `foreign networks still penalize the current channel`() {
        val ownNetwork = createTestNetwork(
            channel = 11,
            rssi = -40,
            channelWidth = ChannelWidth.WIDTH_20_MHZ,
            band = WifiBand.BAND_2_4_GHZ,
            ssid = "Komiskovi",
            bssid = "04:f0:21:23:26:96"
        )
        val foreignNetwork = createTestNetwork(
            channel = 11,
            rssi = -45,
            channelWidth = ChannelWidth.WIDTH_20_MHZ,
            band = WifiBand.BAND_2_4_GHZ,
            ssid = "Soused",
            bssid = "11:22:33:44:55:66"
        )
        val connected = createConnectedWifi(
            ssid = "Komiskovi",
            bssid = "04:f0:21:23:26:96",
            channel = 11
        )

        val channel11 = ChannelRecommendationEngine.getRecommendations(
            networks = listOf(ownNetwork, foreignNetwork),
            band = WifiBand.BAND_2_4_GHZ,
            connectedWifi = connected
        ).find { it.channel == 11 }

        assertNotNull(channel11)
        assertEquals(1, channel11!!.interferingNetworkCount)
        assertEquals(1, channel11.explanation.overlappingCount)
        assertTrue(channel11.explanation.evaluateForeign)
        assertTrue(channel11.score < 100)
    }

    @Test
    fun `current channel verdict reports optimal when own network is excluded`() {
        val ownNetwork = createTestNetwork(
            channel = 11,
            rssi = -40,
            channelWidth = ChannelWidth.WIDTH_20_MHZ,
            band = WifiBand.BAND_2_4_GHZ,
            ssid = "Komiskovi",
            bssid = "04:f0:21:23:26:96"
        )
        val connected = createConnectedWifi(
            ssid = "Komiskovi",
            bssid = "04:f0:21:23:26:96",
            channel = 11
        )

        val advice = ChannelRecommendationEngine.getChannelAdvice(
            networks = listOf(ownNetwork),
            band = WifiBand.BAND_2_4_GHZ,
            connectedWifi = connected
        )

        assertEquals(11, advice.currentChannel)
        assertEquals(100, advice.currentScore)
        assertTrue(advice.evaluatesForeignInterference)
        assertNotNull(advice.verdict)
        assertTrue(advice.verdict!!.optimal)
        assertEquals(11, advice.verdict!!.currentChannel)
        assertEquals("Komiskovi", advice.verdict!!.ssid)
        assertTrue(advice.displayedRecommendations.any { it.channel == 11 && it.isCurrent })
        assertNull(advice.connectionNote)
    }

    @Test
    fun `current channel verdict recommends a meaningfully better channel`() {
        val ownNetwork = createTestNetwork(
            channel = 11,
            rssi = -35,
            channelWidth = ChannelWidth.WIDTH_20_MHZ,
            band = WifiBand.BAND_2_4_GHZ,
            ssid = "Komiskovi",
            bssid = "04:f0:21:23:26:96"
        )
        val foreignStrong = createTestNetwork(
            channel = 11,
            rssi = -30,
            channelWidth = ChannelWidth.WIDTH_20_MHZ,
            band = WifiBand.BAND_2_4_GHZ,
            ssid = "CiziSit",
            bssid = "22:33:44:55:66:77"
        )
        val connected = createConnectedWifi(
            ssid = "Komiskovi",
            bssid = "04:f0:21:23:26:96",
            channel = 11
        )

        val advice = ChannelRecommendationEngine.getChannelAdvice(
            networks = listOf(ownNetwork, foreignStrong),
            band = WifiBand.BAND_2_4_GHZ,
            connectedWifi = connected
        )

        assertNotNull(advice.currentScore)
        assertNotNull(advice.bestScore)
        assertTrue(
            "Current channel should be meaningfully worse than the best alternative",
            advice.bestScore!! - advice.currentScore!! > 5
        )
        assertNotNull(advice.verdict)
        assertFalse(advice.verdict!!.optimal)
        assertEquals("Komiskovi", advice.verdict!!.ssid)
        assertEquals(11, advice.verdict!!.currentChannel)
        assertTrue(advice.displayedRecommendations.any { it.isCurrent && it.channel == 11 })
    }

    @Test
    fun `current channel is included in displayed recommendations even when outside top list`() {
        val interferers = (1..8).map { index ->
            createTestNetwork(
                channel = 11,
                rssi = -35,
                channelWidth = ChannelWidth.WIDTH_20_MHZ,
                band = WifiBand.BAND_2_4_GHZ,
                ssid = "Sit$index",
                bssid = "10:00:00:00:00:${"%02x".format(index)}"
            )
        }
        val ownNetwork = createTestNetwork(
            channel = 11,
            rssi = -40,
            channelWidth = ChannelWidth.WIDTH_20_MHZ,
            band = WifiBand.BAND_2_4_GHZ,
            ssid = "Komiskovi",
            bssid = "04:f0:21:23:26:96"
        )
        val connected = createConnectedWifi(
            ssid = "Komiskovi",
            bssid = "04:f0:21:23:26:96",
            channel = 11
        )

        val advice = ChannelRecommendationEngine.getChannelAdvice(
            networks = interferers + ownNetwork,
            band = WifiBand.BAND_2_4_GHZ,
            connectedWifi = connected,
            displayLimit = 3
        )

        val topWithoutCurrent = advice.recommendations.take(3)
        assertFalse(topWithoutCurrent.any { it.channel == 11 })
        assertTrue(advice.displayedRecommendations.any { it.channel == 11 && it.isCurrent })
        assertEquals(4, advice.displayedRecommendations.size)
    }

    @Test
    fun `redacted connected BSSID still matches own network by SSID and channel`() {
        val ownNetwork = createTestNetwork(
            channel = 11,
            rssi = -40,
            channelWidth = ChannelWidth.WIDTH_20_MHZ,
            band = WifiBand.BAND_2_4_GHZ,
            ssid = "Komiskovi",
            bssid = "04:f0:21:23:26:96"
        )
        val connected = createConnectedWifi(
            ssid = "Komiskovi",
            bssid = "02:00:00:00:00:00",
            channel = 11
        )

        assertTrue(ChannelRecommendationEngine.isOwnNetwork(ownNetwork, connected))
        assertTrue(
            ChannelRecommendationEngine.isConnectedScan(
                network = ownNetwork,
                connectedWifi = connected,
                scans = listOf(ownNetwork)
            )
        )

        val channel11 = ChannelRecommendationEngine.getRecommendations(
            networks = listOf(ownNetwork),
            band = WifiBand.BAND_2_4_GHZ,
            connectedWifi = connected
        ).find { it.channel == 11 }

        assertNotNull(channel11)
        assertEquals(0, channel11!!.interferingNetworkCount)
        assertEquals(100, channel11.score)
    }

    @Test
    fun `cross-band advice keeps recommendations for the selected band`() {
        val own24 = createTestNetwork(
            channel = 11,
            rssi = -40,
            channelWidth = ChannelWidth.WIDTH_20_MHZ,
            band = WifiBand.BAND_2_4_GHZ,
            ssid = "Komiskovi",
            bssid = "04:f0:21:23:26:96"
        )
        val neighbor5 = createTestNetwork(
            channel = 36,
            rssi = -50,
            channelWidth = ChannelWidth.WIDTH_20_MHZ,
            band = WifiBand.BAND_5_GHZ,
            ssid = "Soused5",
            bssid = "aa:aa:aa:aa:aa:aa"
        )
        val connected = createConnectedWifi(
            ssid = "Komiskovi",
            bssid = "04:f0:21:23:26:96",
            channel = 11,
            band = WifiBand.BAND_2_4_GHZ
        )

        val advice = ChannelRecommendationEngine.getChannelAdvice(
            networks = listOf(own24, neighbor5),
            band = WifiBand.BAND_5_GHZ,
            connectedWifi = connected
        )

        assertFalse(advice.evaluatesForeignInterference)
        assertNull(advice.verdict)
        assertNull(advice.currentChannel)
        assertNotNull(advice.connectionNote)
        assertEquals(WifiBand.BAND_2_4_GHZ, advice.connectionNote!!.connectedBand)
        assertEquals(11, advice.connectionNote!!.connectedChannel)
        assertEquals(WifiBand.BAND_5_GHZ, advice.connectionNote!!.viewedBand)

        val channel36 = advice.recommendations.find { it.channel == 36 }
        assertNotNull(channel36)
        assertTrue(channel36!!.score < 100)
        assertFalse(channel36.explanation.evaluateForeign)
        assertTrue(advice.displayedRecommendations.none { it.isCurrent })
    }

    // ==================== Helper Function ====================
    
    private fun createTestNetwork(
        channel: Int,
        rssi: Int,
        channelWidth: ChannelWidth,
        band: WifiBand,
        ssid: String = "TestNetwork",
        bssid: String = "00:11:22:33:44:55"
    ): WifiNetwork {
        val frequency = FrequencyChannelMapper.channelToFrequency(channel, band)
        return WifiNetwork(
            ssid = ssid,
            bssid = bssid,
            rssi = rssi,
            frequencyMhz = frequency,
            channelWidth = channelWidth,
            wifiStandard = WifiStandard.WIFI_6,
            securityType = SecurityType.WPA3
        )
    }

    private fun createConnectedWifi(
        ssid: String,
        bssid: String,
        channel: Int,
        rssi: Int = -50,
        band: WifiBand = WifiBand.BAND_2_4_GHZ
    ): ConnectedWifiInfo {
        val frequency = FrequencyChannelMapper.channelToFrequency(channel, band)
        return ConnectedWifiInfo(
            ssid = ssid,
            bssid = bssid,
            rssi = rssi,
            frequencyMhz = frequency,
            channelWidth = ChannelWidth.WIDTH_20_MHZ,
            wifiStandard = WifiStandard.WIFI_6,
            securityType = SecurityType.WPA3,
            txLinkSpeedMbps = 144,
            rxLinkSpeedMbps = 144,
            maxTxLinkSpeedMbps = 144,
            maxRxLinkSpeedMbps = 144,
            ipv4Address = null,
            ipv6Addresses = emptyList(),
            gateway = null,
            dnsServers = emptyList(),
            subnetPrefixLength = null
        )
    }
}
