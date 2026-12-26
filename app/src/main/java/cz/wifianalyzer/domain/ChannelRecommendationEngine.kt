package cz.wifianalyzer.domain

import kotlin.math.abs
import kotlin.math.pow

/**
 * Engine for calculating optimal channel recommendations based on
 * detected network interference.
 */
object ChannelRecommendationEngine {
    
    private const val MAX_SCORE = 100
    private const val MIN_RSSI = -100
    private const val MAX_RSSI = -20
    
    /**
     * Calculate channel recommendations for a specific band
     */
    fun getRecommendations(
        networks: List<WifiNetwork>,
        band: WifiBand,
        targetChannelWidth: ChannelWidth = ChannelWidth.WIDTH_20_MHZ
    ): List<ChannelRecommendation> {
        val bandNetworks = networks.filter { it.band == band }
        val validChannels = getEvaluationChannels(band, targetChannelWidth)
        
        return validChannels.map { channel ->
            val score = calculateChannelScore(channel, targetChannelWidth, bandNetworks, band)
            val explanation = generateExplanation(channel, score, bandNetworks, band, targetChannelWidth)
            val isDfs = band == WifiBand.BAND_5_GHZ && FrequencyChannelMapper.isDfsChannel(channel)
            val isPsc = band == WifiBand.BAND_6_GHZ && FrequencyChannelMapper.isPscChannel(channel)
            
            ChannelRecommendation(
                channel = channel,
                score = score,
                explanation = explanation,
                isDfs = isDfs,
                isPsc = isPsc
            )
        }.sortedByDescending { it.score }
    }
    
    /**
     * Get channels to evaluate for a band
     */
    private fun getEvaluationChannels(band: WifiBand, channelWidth: ChannelWidth): List<Int> {
        return when (band) {
            WifiBand.BAND_2_4_GHZ -> {
                // For 2.4 GHz, prioritize non-overlapping channels (1, 6, 11)
                // but also evaluate all channels
                (1..13).toList()
            }
            WifiBand.BAND_5_GHZ -> {
                // All valid 5 GHz channels
                FrequencyChannelMapper.getValidChannels(WifiBand.BAND_5_GHZ)
            }
            WifiBand.BAND_6_GHZ -> {
                // PSC channels for 6 GHz (preferred for scanning)
                FrequencyChannelMapper.pscChannels6Ghz
            }
        }
    }
    
    /**
     * Calculate score for a specific channel (0-100, higher is better)
     */
    fun calculateChannelScore(
        channel: Int,
        channelWidth: ChannelWidth,
        networks: List<WifiNetwork>,
        band: WifiBand
    ): Int {
        if (networks.isEmpty()) return MAX_SCORE
        
        var totalInterference = 0.0
        
        for (network in networks) {
            val overlap = FrequencyChannelMapper.calculateOverlap(
                channel, channelWidth,
                network.channel, network.channelWidth,
                band
            )
            
            if (overlap > 0) {
                // Weight interference by signal strength (stronger signals cause more interference)
                val rssiWeight = calculateRssiWeight(network.rssi)
                val interference = overlap * rssiWeight
                
                // Apply additional penalty for co-channel interference (same channel)
                val coChannelPenalty = if (network.channel == channel) 1.5 else 1.0
                
                totalInterference += interference * coChannelPenalty
            }
        }
        
        // Convert interference to score (0-100)
        // Using exponential decay so small interference has minimal impact
        val score = (MAX_SCORE * (1 - minOf(1.0, totalInterference / 3))).toInt()
        
        // Apply bonus for non-overlapping channels in 2.4 GHz
        val bonus = when {
            band == WifiBand.BAND_2_4_GHZ && channel in FrequencyChannelMapper.nonOverlappingChannels2_4Ghz -> 5
            band == WifiBand.BAND_6_GHZ && FrequencyChannelMapper.isPscChannel(channel) -> 3
            else -> 0
        }
        
        return minOf(MAX_SCORE, score + bonus)
    }
    
    /**
     * Calculate RSSI weight (stronger signals = more interference)
     */
    fun calculateRssiWeight(rssi: Int): Double {
        // Normalize RSSI to 0-1 range (stronger = higher)
        val normalized = (rssi - MIN_RSSI).toDouble() / (MAX_RSSI - MIN_RSSI)
        // Apply power function to emphasize strong signals
        return normalized.pow(1.5)
    }
    
    /**
     * Generate Czech explanation for the recommendation
     */
    private fun generateExplanation(
        channel: Int,
        score: Int,
        networks: List<WifiNetwork>,
        band: WifiBand,
        channelWidth: ChannelWidth
    ): String {
        val overlappingNetworks = networks.filter { network ->
            FrequencyChannelMapper.calculateOverlap(
                channel, channelWidth,
                network.channel, network.channelWidth,
                band
            ) > 0
        }
        
        val parts = mutableListOf<String>()
        
        // Score description
        when {
            score >= 90 -> parts.add("Výborný kanál")
            score >= 70 -> parts.add("Dobrý kanál")
            score >= 50 -> parts.add("Průměrný kanál")
            score >= 30 -> parts.add("Slabý kanál")
            else -> parts.add("Nevhodný kanál")
        }
        
        // Interference info
        if (overlappingNetworks.isEmpty()) {
            parts.add("bez rušení")
        } else {
            val count = overlappingNetworks.size
            val strongCount = overlappingNetworks.count { it.rssi >= -60 }
            
            if (strongCount > 0) {
                parts.add("$count ${pluralize(count, "síť ruší", "sítě ruší", "sítí ruší")} ($strongCount ${pluralize(strongCount, "silná", "silné", "silných")})")
            } else {
                parts.add("$count ${pluralize(count, "síť ruší", "sítě ruší", "sítí ruší")}")
            }
        }
        
        // Special notes
        when {
            band == WifiBand.BAND_2_4_GHZ && channel in FrequencyChannelMapper.nonOverlappingChannels2_4Ghz -> {
                parts.add("nepřekrývající se kanál")
            }
            band == WifiBand.BAND_5_GHZ && FrequencyChannelMapper.isDfsChannel(channel) -> {
                parts.add("DFS kanál (radar)")
            }
            band == WifiBand.BAND_6_GHZ && FrequencyChannelMapper.isPscChannel(channel) -> {
                parts.add("PSC kanál (preferovaný)")
            }
        }
        
        return parts.joinToString(" – ")
    }
    
    /**
     * Czech pluralization helper
     */
    private fun pluralize(count: Int, one: String, few: String, many: String): String {
        return when {
            count == 1 -> one
            count in 2..4 -> few
            else -> many
        }
    }
    
    /**
     * Get the best channel for a band
     */
    fun getBestChannel(networks: List<WifiNetwork>, band: WifiBand): ChannelRecommendation? {
        return getRecommendations(networks, band).firstOrNull()
    }
    
    /**
     * Calculate interference score between two specific networks
     */
    fun calculateInterference(network1: WifiNetwork, network2: WifiNetwork): Double {
        if (network1.band != network2.band) return 0.0
        
        val overlap = FrequencyChannelMapper.calculateOverlap(
            network1.channel, network1.channelWidth,
            network2.channel, network2.channelWidth,
            network1.band
        )
        
        return overlap * calculateRssiWeight(network2.rssi)
    }
}
