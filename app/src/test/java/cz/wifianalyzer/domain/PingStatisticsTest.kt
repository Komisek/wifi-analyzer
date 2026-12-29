package cz.wifianalyzer.domain

import org.junit.Assert.*
import org.junit.Test

class PingStatisticsTest {

    @Test
    fun `jitter is mean absolute difference of consecutive RTTs`() {
        assertEquals(5.0, PingStatistics.jitter(listOf(10.0, 15.0, 10.0))!!, 0.001)
        assertNull(PingStatistics.jitter(listOf(12.0)))
    }

    @Test
    fun `loss and latency stats ignore failed probes`() {
        val stats = PingStatistics.compute(
            samples = listOf(
                ProbeSample(true, 10.0),
                ProbeSample(false, null),
                ProbeSample(true, 20.0),
                ProbeSample(true, 30.0)
            ),
            method = ProbeMethod.ICMP
        )
        assertEquals(4, stats.sent)
        assertEquals(3, stats.received)
        assertEquals(1, stats.lost)
        assertEquals(25.0, stats.lossPercent, 0.001)
        assertEquals(10.0, stats.minMs!!, 0.001)
        assertEquals(20.0, stats.avgMs!!, 0.001)
        assertEquals(30.0, stats.maxMs!!, 0.001)
        assertEquals(10.0, stats.jitterMs!!, 0.001)
    }

    @Test
    fun `parser reads toybox ping time`() {
        val output = """
            PING 1.1.1.1 (1.1.1.1) 56(84) bytes of data.
            64 bytes from 1.1.1.1: icmp_seq=1 ttl=57 time=12.3 ms
        """.trimIndent()
        assertEquals(12.3, PingOutputParser.parseRttMs(output)!!, 0.001)
        val sample = PingOutputParser.parseSample(output, 0)
        assertTrue(sample.success)
        assertEquals(12.3, sample.rttMs!!, 0.001)
    }

    @Test
    fun `parser treats unreachable output as loss`() {
        val output = "From 192.168.1.1 icmp_seq=1 Destination Host Unreachable"
        val sample = PingOutputParser.parseSample(output, 1)
        assertFalse(sample.success)
        assertNull(sample.rttMs)
    }

    @Test
    fun `verdict separates wifi and internet problems`() {
        val good = ProbeStats(20, 20, 0, 0.0, 5.0, 10.0, 15.0, 1.0, ProbeMethod.ICMP)
        val badWifi = ProbeStats(20, 10, 10, 50.0, 80.0, 90.0, 120.0, 20.0, ProbeMethod.ICMP)
        val badInternet = ProbeStats(20, 20, 0, 0.0, 150.0, 180.0, 200.0, 10.0, ProbeMethod.TCP)

        assertEquals(
            QualityVerdict.WIFI_PROBLEM,
            PingStatistics.verdict(
                listOf(
                    QualityTargetResult(QualityTargetRole.GATEWAY, "192.168.1.1", badWifi),
                    QualityTargetResult(QualityTargetRole.PUBLIC_DNS, "1.1.1.1", good)
                )
            )
        )
        assertEquals(
            QualityVerdict.INTERNET_PROBLEM,
            PingStatistics.verdict(
                listOf(
                    QualityTargetResult(QualityTargetRole.GATEWAY, "192.168.1.1", good),
                    QualityTargetResult(QualityTargetRole.PUBLIC_DNS, "1.1.1.1", badInternet)
                )
            )
        )
        assertEquals(
            QualityVerdict.MIXED,
            PingStatistics.verdict(
                listOf(
                    QualityTargetResult(QualityTargetRole.GATEWAY, "192.168.1.1", badWifi),
                    QualityTargetResult(QualityTargetRole.PUBLIC_DNS, "1.1.1.1", badInternet)
                )
            )
        )
        assertEquals(
            QualityVerdict.GOOD,
            PingStatistics.verdict(
                listOf(
                    QualityTargetResult(QualityTargetRole.GATEWAY, "192.168.1.1", good),
                    QualityTargetResult(QualityTargetRole.PUBLIC_DNS, "1.1.1.1", good)
                )
            )
        )
    }
}
