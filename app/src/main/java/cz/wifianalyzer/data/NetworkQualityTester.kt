package cz.wifianalyzer.data

import cz.wifianalyzer.domain.PingOutputParser
import cz.wifianalyzer.domain.PingStatistics
import cz.wifianalyzer.domain.ProbeMethod
import cz.wifianalyzer.domain.ProbeSample
import cz.wifianalyzer.domain.ProbeStats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.TimeUnit

class NetworkQualityTester {

    suspend fun probeHost(
        host: String,
        count: Int = PingStatistics.DEFAULT_PROBE_COUNT,
        intervalMs: Long = PingStatistics.DEFAULT_INTERVAL_MS,
        onProgress: (completed: Int, total: Int) -> Unit = { _, _ -> }
    ): ProbeStats = withContext(Dispatchers.IO) {
        val pingAvailable = pingBinaryAvailable()
        val samples = mutableListOf<ProbeSample>()
        var method = if (pingAvailable) ProbeMethod.ICMP else ProbeMethod.TCP
        var icmpWorked = false

        repeat(count) { index ->
            val sample = if (method == ProbeMethod.ICMP) {
                val icmp = icmpProbe(host)
                if (icmp.success) icmpWorked = true
                if (!icmp.success && index == 0 && !icmpWorked) {
                    method = ProbeMethod.TCP
                    tcpProbe(host)
                } else {
                    icmp
                }
            } else {
                tcpProbe(host)
            }
            samples.add(sample)
            onProgress(index + 1, count)
            if (index < count - 1) delay(intervalMs)
        }

        if (method == ProbeMethod.ICMP && !icmpWorked) {
            method = ProbeMethod.TCP
        }
        PingStatistics.compute(samples, method)
    }

    private fun pingBinaryAvailable(): Boolean {
        return PING_PATHS.any { File(it).canExecute() }
    }

    private fun icmpProbe(host: String): ProbeSample {
        val binary = PING_PATHS.firstOrNull { File(it).canExecute() } ?: return ProbeSample(false, null)
        return try {
            val process = ProcessBuilder(binary, "-c", "1", "-W", "2", host)
                .redirectErrorStream(true)
                .start()
            val finished = process.waitFor(3, TimeUnit.SECONDS)
            val output = process.inputStream.bufferedReader().readText()
            if (!finished) {
                process.destroyForcibly()
                ProbeSample(false, null)
            } else {
                PingOutputParser.parseSample(output, process.exitValue())
            }
        } catch (_: Exception) {
            ProbeSample(false, null)
        }
    }

    private fun tcpProbe(host: String): ProbeSample {
        for (port in TCP_PORTS) {
            val start = System.nanoTime()
            try {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(host, port), TCP_TIMEOUT_MS)
                }
                val rtt = (System.nanoTime() - start) / 1_000_000.0
                return ProbeSample(true, rtt)
            } catch (_: Exception) {
                // Try the next port.
            }
        }
        return ProbeSample(false, null)
    }

    companion object {
        private val PING_PATHS = listOf("/system/bin/ping", "/system/xbin/ping")
        private val TCP_PORTS = listOf(443, 80, 53)
        private const val TCP_TIMEOUT_MS = 2000
    }
}
