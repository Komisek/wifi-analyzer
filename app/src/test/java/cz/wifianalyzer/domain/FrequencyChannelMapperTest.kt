package cz.wifianalyzer.domain

import org.junit.Assert.*
import org.junit.Test

class FrequencyChannelMapperTest {
    
    // ==================== 2.4 GHz Band Tests ====================
    
    @Test
    fun `frequencyToChannel returns correct channel for 2_4 GHz band`() {
        // Channel 1 = 2412 MHz
        assertEquals(1, FrequencyChannelMapper.frequencyToChannel(2412))
        // Channel 6 = 2437 MHz
        assertEquals(6, FrequencyChannelMapper.frequencyToChannel(2437))
        // Channel 11 = 2462 MHz
        assertEquals(11, FrequencyChannelMapper.frequencyToChannel(2462))
        // Channel 13 = 2472 MHz
        assertEquals(13, FrequencyChannelMapper.frequencyToChannel(2472))
    }
    
    @Test
    fun `frequencyToChannel returns channel 14 for 2484 MHz`() {
        assertEquals(14, FrequencyChannelMapper.frequencyToChannel(2484))
    }
    
    @Test
    fun `channelToFrequency returns correct frequency for 2_4 GHz channels`() {
        assertEquals(2412, FrequencyChannelMapper.channelToFrequency(1, WifiBand.BAND_2_4_GHZ))
        assertEquals(2437, FrequencyChannelMapper.channelToFrequency(6, WifiBand.BAND_2_4_GHZ))
        assertEquals(2462, FrequencyChannelMapper.channelToFrequency(11, WifiBand.BAND_2_4_GHZ))
        assertEquals(2484, FrequencyChannelMapper.channelToFrequency(14, WifiBand.BAND_2_4_GHZ))
    }
    
    // ==================== 5 GHz Band Tests ====================
    
    @Test
    fun `frequencyToChannel returns correct channel for 5 GHz band`() {
        // UNII-1
        assertEquals(36, FrequencyChannelMapper.frequencyToChannel(5180))
        assertEquals(40, FrequencyChannelMapper.frequencyToChannel(5200))
        assertEquals(44, FrequencyChannelMapper.frequencyToChannel(5220))
        assertEquals(48, FrequencyChannelMapper.frequencyToChannel(5240))
        
        // UNII-2A (DFS)
        assertEquals(52, FrequencyChannelMapper.frequencyToChannel(5260))
        assertEquals(64, FrequencyChannelMapper.frequencyToChannel(5320))
        
        // UNII-2C (DFS)
        assertEquals(100, FrequencyChannelMapper.frequencyToChannel(5500))
        assertEquals(144, FrequencyChannelMapper.frequencyToChannel(5720))
        
        // UNII-3
        assertEquals(149, FrequencyChannelMapper.frequencyToChannel(5745))
        assertEquals(165, FrequencyChannelMapper.frequencyToChannel(5825))
    }
    
    @Test
    fun `channelToFrequency returns correct frequency for 5 GHz channels`() {
        assertEquals(5180, FrequencyChannelMapper.channelToFrequency(36, WifiBand.BAND_5_GHZ))
        assertEquals(5260, FrequencyChannelMapper.channelToFrequency(52, WifiBand.BAND_5_GHZ))
        assertEquals(5500, FrequencyChannelMapper.channelToFrequency(100, WifiBand.BAND_5_GHZ))
        assertEquals(5745, FrequencyChannelMapper.channelToFrequency(149, WifiBand.BAND_5_GHZ))
    }
    
    // ==================== 6 GHz Band Tests ====================
    
    @Test
    fun `frequencyToChannel returns correct channel for 6 GHz band`() {
        // Channel 1 starts at 5935 MHz
        assertEquals(1, FrequencyChannelMapper.frequencyToChannel(5935))
        // Channel 5 at 5955 MHz (PSC)
        assertEquals(5, FrequencyChannelMapper.frequencyToChannel(5955))
        // Channel 21 at 6035 MHz (PSC)
        assertEquals(21, FrequencyChannelMapper.frequencyToChannel(6035))
    }
    
    @Test
    fun `channelToFrequency returns correct frequency for 6 GHz channels`() {
        assertEquals(5935, FrequencyChannelMapper.channelToFrequency(1, WifiBand.BAND_6_GHZ))
        assertEquals(5955, FrequencyChannelMapper.channelToFrequency(5, WifiBand.BAND_6_GHZ))
    }
    
    // ==================== Channel Span Tests ====================
    
    @Test
    fun `getChannelSpan returns correct span for 20 MHz width in 2_4 GHz`() {
        val span = FrequencyChannelMapper.getChannelSpan(6, ChannelWidth.WIDTH_20_MHZ, WifiBand.BAND_2_4_GHZ)
        assertEquals(4, span.first)
        assertEquals(8, span.last)
    }
    
    @Test
    fun `getChannelSpan returns correct span for 40 MHz width in 2_4 GHz`() {
        val span = FrequencyChannelMapper.getChannelSpan(6, ChannelWidth.WIDTH_40_MHZ, WifiBand.BAND_2_4_GHZ)
        assertEquals(2, span.first)
        assertEquals(10, span.last)
    }
    
    @Test
    fun `getChannelSpan returns correct span for 20 MHz width in 5 GHz`() {
        val span = FrequencyChannelMapper.getChannelSpan(36, ChannelWidth.WIDTH_20_MHZ, WifiBand.BAND_5_GHZ)
        assertEquals(36, span.first)
        assertEquals(36, span.last)
    }
    
    @Test
    fun `getChannelSpan returns correct span for 80 MHz width in 5 GHz`() {
        val span = FrequencyChannelMapper.getChannelSpan(42, ChannelWidth.WIDTH_80_MHZ, WifiBand.BAND_5_GHZ)
        assertEquals(38, span.first)
        assertEquals(46, span.last)
    }
    
    @Test
    fun `getChannelSpan returns correct span for 160 MHz width in 5 GHz`() {
        val span = FrequencyChannelMapper.getChannelSpan(50, ChannelWidth.WIDTH_160_MHZ, WifiBand.BAND_5_GHZ)
        assertEquals(42, span.first)
        assertEquals(58, span.last)
    }
    
    @Test
    fun `getChannelSpan returns correct span for 320 MHz width in 6 GHz`() {
        val span = FrequencyChannelMapper.getChannelSpan(100, ChannelWidth.WIDTH_320_MHZ, WifiBand.BAND_6_GHZ)
        assertEquals(84, span.first)
        assertEquals(116, span.last)
    }
    
    // ==================== Channel Overlap Tests ====================
    
    @Test
    fun `calculateOverlap returns 1 for same channel and width`() {
        val overlap = FrequencyChannelMapper.calculateOverlap(
            6, ChannelWidth.WIDTH_20_MHZ,
            6, ChannelWidth.WIDTH_20_MHZ,
            WifiBand.BAND_2_4_GHZ
        )
        assertEquals(1f, overlap, 0.01f)
    }
    
    @Test
    fun `calculateOverlap returns 0 for non-overlapping channels`() {
        val overlap = FrequencyChannelMapper.calculateOverlap(
            1, ChannelWidth.WIDTH_20_MHZ,
            11, ChannelWidth.WIDTH_20_MHZ,
            WifiBand.BAND_2_4_GHZ
        )
        assertEquals(0f, overlap, 0.01f)
    }
    
    @Test
    fun `calculateOverlap returns partial overlap for adjacent channels in 2_4 GHz`() {
        // Channels 1 and 4 have partial overlap
        // Channel 1 span: (1, 3), Channel 4 span: (2, 6)
        // Overlap at (2, 3) = 2 channels, span1 size = 3, so overlap = 2/3
        val overlap = FrequencyChannelMapper.calculateOverlap(
            1, ChannelWidth.WIDTH_20_MHZ,
            4, ChannelWidth.WIDTH_20_MHZ,
            WifiBand.BAND_2_4_GHZ
        )
        assertTrue("Expected partial overlap, got $overlap", overlap > 0f && overlap < 1f)
    }
    
    @Test
    fun `calculateOverlap returns no overlap for channels 1, 6, 11 in 2_4 GHz`() {
        val overlap1_6 = FrequencyChannelMapper.calculateOverlap(
            1, ChannelWidth.WIDTH_20_MHZ,
            6, ChannelWidth.WIDTH_20_MHZ,
            WifiBand.BAND_2_4_GHZ
        )
        val overlap6_11 = FrequencyChannelMapper.calculateOverlap(
            6, ChannelWidth.WIDTH_20_MHZ,
            11, ChannelWidth.WIDTH_20_MHZ,
            WifiBand.BAND_2_4_GHZ
        )
        assertEquals(0f, overlap1_6, 0.01f)
        assertEquals(0f, overlap6_11, 0.01f)
    }
    
    // ==================== DFS and PSC Channel Tests ====================
    
    @Test
    fun `isDfsChannel returns true for DFS channels`() {
        assertTrue(FrequencyChannelMapper.isDfsChannel(52))
        assertTrue(FrequencyChannelMapper.isDfsChannel(100))
        assertTrue(FrequencyChannelMapper.isDfsChannel(144))
    }
    
    @Test
    fun `isDfsChannel returns false for non-DFS channels`() {
        assertFalse(FrequencyChannelMapper.isDfsChannel(36))
        assertFalse(FrequencyChannelMapper.isDfsChannel(149))
        assertFalse(FrequencyChannelMapper.isDfsChannel(165))
    }
    
    @Test
    fun `isPscChannel returns true for PSC channels`() {
        assertTrue(FrequencyChannelMapper.isPscChannel(5))
        assertTrue(FrequencyChannelMapper.isPscChannel(21))
        assertTrue(FrequencyChannelMapper.isPscChannel(37))
        assertTrue(FrequencyChannelMapper.isPscChannel(229))
    }
    
    @Test
    fun `isPscChannel returns false for non-PSC channels`() {
        assertFalse(FrequencyChannelMapper.isPscChannel(1))
        assertFalse(FrequencyChannelMapper.isPscChannel(10))
        assertFalse(FrequencyChannelMapper.isPscChannel(50))
    }
    
    // ==================== Valid Channels Tests ====================
    
    @Test
    fun `getValidChannels returns correct channels for 2_4 GHz`() {
        val channels = FrequencyChannelMapper.getValidChannels(WifiBand.BAND_2_4_GHZ)
        assertEquals(13, channels.size)
        assertEquals(1, channels.first())
        assertEquals(13, channels.last())
    }
    
    @Test
    fun `getValidChannels returns all defined 5 GHz channels`() {
        val channels = FrequencyChannelMapper.getValidChannels(WifiBand.BAND_5_GHZ)
        assertTrue(channels.contains(36))
        assertTrue(channels.contains(52))
        assertTrue(channels.contains(100))
        assertTrue(channels.contains(149))
        assertTrue(channels.contains(165))
    }
}
