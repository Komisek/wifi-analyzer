package cz.wifianalyzer.domain

/**
 * Maps Wi-Fi frequencies to channels and calculates channel spans.
 * Supports 2.4 GHz, 5 GHz, and 6 GHz bands.
 */
object FrequencyChannelMapper {
    
    // 2.4 GHz: Channels 1-14 (channel 14 only in Japan)
    // Channel 1 = 2412 MHz, each channel +5 MHz
    private const val BAND_2_4_START_FREQ = 2412
    private const val BAND_2_4_CHANNEL_SPACING = 5
    
    // 5 GHz: Channels 32-177 (various allocations by region)
    // Base frequency mapping
    private val band5GhzChannelToFreq = mapOf(
        // UNII-1 (5150-5250 MHz)
        32 to 5160, 36 to 5180, 40 to 5200, 44 to 5220, 48 to 5240,
        // UNII-2A (5250-5350 MHz) - DFS
        52 to 5260, 56 to 5280, 60 to 5300, 64 to 5320,
        // UNII-2C (5470-5730 MHz) - DFS
        100 to 5500, 104 to 5520, 108 to 5540, 112 to 5560,
        116 to 5580, 120 to 5600, 124 to 5620, 128 to 5640,
        132 to 5660, 136 to 5680, 140 to 5700, 144 to 5720,
        // UNII-3 (5725-5850 MHz)
        149 to 5745, 153 to 5765, 157 to 5785, 161 to 5805, 165 to 5825,
        // UNII-4 (5850-5895 MHz) - Wi-Fi 6E extension
        169 to 5845, 173 to 5865, 177 to 5885
    )
    
    // 6 GHz: Channels 1-233 (5925-7125 MHz)
    // Starting at 5935 MHz for channel 1, 20 MHz spacing
    private const val BAND_6_START_FREQ = 5935
    private const val BAND_6_CHANNEL_SPACING = 5
    
    // PSC (Preferred Scanning Channels) in 6 GHz band
    // Every 4th 20 MHz channel starting at channel 5
    val pscChannels6Ghz = listOf(5, 21, 37, 53, 69, 85, 101, 117, 133, 149, 165, 181, 197, 213, 229)
    
    // DFS channels in 5 GHz band (radar detection required)
    val dfsChannels5Ghz = listOf(52, 56, 60, 64, 100, 104, 108, 112, 116, 120, 124, 128, 132, 136, 140, 144)
    
    // Non-overlapping channels in 2.4 GHz band
    val nonOverlappingChannels2_4Ghz = listOf(1, 6, 11)
    
    /**
     * Convert frequency in MHz to channel number
     */
    fun frequencyToChannel(frequencyMhz: Int): Int {
        return when {
            // 2.4 GHz band
            frequencyMhz in 2400..2500 -> {
                when (frequencyMhz) {
                    2484 -> 14  // Channel 14 (Japan only)
                    else -> ((frequencyMhz - BAND_2_4_START_FREQ) / BAND_2_4_CHANNEL_SPACING) + 1
                }
            }
            // 5 GHz band
            frequencyMhz in 5150..5895 -> {
                band5GhzChannelToFreq.entries.minByOrNull { 
                    kotlin.math.abs(it.value - frequencyMhz) 
                }?.key ?: ((frequencyMhz - 5000) / 5)
            }
            // 6 GHz band
            frequencyMhz in 5925..7125 -> {
                ((frequencyMhz - BAND_6_START_FREQ) / BAND_6_CHANNEL_SPACING) + 1
            }
            else -> 0
        }
    }
    
    /**
     * Convert channel number to center frequency in MHz
     */
    fun channelToFrequency(channel: Int, band: WifiBand): Int {
        return when (band) {
            WifiBand.BAND_2_4_GHZ -> {
                when (channel) {
                    14 -> 2484
                    in 1..13 -> BAND_2_4_START_FREQ + (channel - 1) * BAND_2_4_CHANNEL_SPACING
                    else -> 0
                }
            }
            WifiBand.BAND_5_GHZ -> band5GhzChannelToFreq[channel] ?: 0
            WifiBand.BAND_6_GHZ -> BAND_6_START_FREQ + (channel - 1) * BAND_6_CHANNEL_SPACING
        }
    }
    
    /**
     * Get all valid channels for a band
     */
    fun getValidChannels(band: WifiBand): List<Int> {
        return when (band) {
            WifiBand.BAND_2_4_GHZ -> (1..13).toList()
            WifiBand.BAND_5_GHZ -> band5GhzChannelToFreq.keys.sorted()
            WifiBand.BAND_6_GHZ -> (1..233 step 4).toList() // 20 MHz channels
        }
    }
    
    /**
     * Calculate the channel span (range of channels) for a network
     * based on its center channel and channel width
     */
    fun getChannelSpan(centerChannel: Int, channelWidth: ChannelWidth, band: WifiBand): IntRange {
        val halfWidthChannels = when (band) {
            WifiBand.BAND_2_4_GHZ -> {
                // 2.4 GHz: each channel is 5 MHz apart, but actual bandwidth overlaps
                // 20 MHz width = ~4 channels overlap
                when (channelWidth) {
                    ChannelWidth.WIDTH_20_MHZ -> 2
                    ChannelWidth.WIDTH_40_MHZ -> 4
                    else -> 2
                }
            }
            WifiBand.BAND_5_GHZ, WifiBand.BAND_6_GHZ -> {
                // 5/6 GHz: 20 MHz per channel
                when (channelWidth) {
                    ChannelWidth.WIDTH_20_MHZ -> 0
                    ChannelWidth.WIDTH_40_MHZ -> 2
                    ChannelWidth.WIDTH_80_MHZ -> 4
                    ChannelWidth.WIDTH_160_MHZ -> 8
                    ChannelWidth.WIDTH_320_MHZ -> 16
                    else -> 0
                }
            }
        }
        
        val startChannel = maxOf(1, centerChannel - halfWidthChannels)
        val endChannel = centerChannel + halfWidthChannels
        
        return startChannel..endChannel
    }
    
    /**
     * Check if a channel is a DFS channel (5 GHz only)
     */
    fun isDfsChannel(channel: Int): Boolean = channel in dfsChannels5Ghz
    
    /**
     * Check if a channel is a PSC (Preferred Scanning Channel) in 6 GHz band
     */
    fun isPscChannel(channel: Int): Boolean = channel in pscChannels6Ghz
    
    /**
     * Calculate channel overlap between two channels considering their widths
     */
    fun calculateOverlap(
        channel1: Int, width1: ChannelWidth,
        channel2: Int, width2: ChannelWidth,
        band: WifiBand
    ): Float {
        val span1 = getChannelSpan(channel1, width1, band)
        val span2 = getChannelSpan(channel2, width2, band)
        
        val overlapStart = maxOf(span1.first, span2.first)
        val overlapEnd = minOf(span1.last, span2.last)
        
        if (overlapStart > overlapEnd) return 0f
        
        val overlapSize = overlapEnd - overlapStart + 1
        val span1Size = span1.last - span1.first + 1
        
        return overlapSize.toFloat() / span1Size.toFloat()
    }
}
