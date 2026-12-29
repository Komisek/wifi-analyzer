package cz.wifianalyzer.domain

/**
 * Compact JSON codec for scan snapshots stored in Room.
 */
object SessionJson {

    fun encodeNetworks(networks: List<WifiNetwork>): String {
        val items = networks.joinToString(",") { network ->
            buildString {
                append('{')
                append("\"ssid\":").append(ScanExport.jsonString(network.ssid)).append(',')
                append("\"bssid\":").append(ScanExport.jsonString(network.bssid)).append(',')
                append("\"rssi\":").append(network.rssi).append(',')
                append("\"frequencyMhz\":").append(network.frequencyMhz).append(',')
                append("\"channelWidth\":").append(ScanExport.jsonString(network.channelWidth.name)).append(',')
                append("\"wifiStandard\":").append(ScanExport.jsonString(network.wifiStandard.name)).append(',')
                append("\"securityType\":").append(ScanExport.jsonString(network.securityType.name)).append(',')
                append("\"timestamp\":").append(network.timestamp)
                append('}')
            }
        }
        return "[$items]"
    }

    fun decodeNetworks(json: String): List<WifiNetwork> {
        val objects = splitObjects(json)
        return objects.mapNotNull { obj ->
            val ssid = stringField(obj, "ssid") ?: ""
            val bssid = stringField(obj, "bssid") ?: return@mapNotNull null
            val rssi = intField(obj, "rssi") ?: return@mapNotNull null
            val frequency = intField(obj, "frequencyMhz") ?: return@mapNotNull null
            val width = enumField(obj, "channelWidth", ChannelWidth.entries) ?: ChannelWidth.UNKNOWN
            val standard = enumField(obj, "wifiStandard", WifiStandard.entries) ?: WifiStandard.UNKNOWN
            val security = enumField(obj, "securityType", SecurityType.entries) ?: SecurityType.UNKNOWN
            val timestamp = longField(obj, "timestamp") ?: 0L
            WifiNetwork(
                ssid = ssid,
                bssid = bssid,
                rssi = rssi,
                frequencyMhz = frequency,
                channelWidth = width,
                wifiStandard = standard,
                securityType = security,
                timestamp = timestamp
            )
        }
    }

    fun encodeRssiSamples(samples: List<SignalMeasurement>): String {
        val items = samples.joinToString(",") { sample ->
            """{"rssi":${sample.rssi},"bssid":${ScanExport.jsonString(sample.bssid)},"timestamp":${sample.timestamp}}"""
        }
        return "[$items]"
    }

    fun decodeRssiSamples(json: String?): List<SignalMeasurement> {
        if (json.isNullOrBlank()) return emptyList()
        return splitObjects(json).mapNotNull { obj ->
            val rssi = intField(obj, "rssi") ?: return@mapNotNull null
            val bssid = stringField(obj, "bssid") ?: ""
            val timestamp = longField(obj, "timestamp") ?: return@mapNotNull null
            SignalMeasurement(rssi, bssid, timestamp)
        }
    }

    fun encodeQuality(results: List<QualityTargetResult>, verdict: QualityVerdict): String {
        val items = results.joinToString(",") { result ->
            val stats = result.stats
            buildString {
                append('{')
                append("\"role\":").append(ScanExport.jsonString(result.role.name)).append(',')
                append("\"host\":").append(ScanExport.jsonString(result.host)).append(',')
                append("\"method\":").append(ScanExport.jsonString(stats.method.name)).append(',')
                append("\"sent\":").append(stats.sent).append(',')
                append("\"received\":").append(stats.received).append(',')
                append("\"lost\":").append(stats.lost).append(',')
                append("\"lossPercent\":").append(stats.lossPercent).append(',')
                append("\"minMs\":").append(stats.minMs ?: "null").append(',')
                append("\"avgMs\":").append(stats.avgMs ?: "null").append(',')
                append("\"maxMs\":").append(stats.maxMs ?: "null").append(',')
                append("\"jitterMs\":").append(stats.jitterMs ?: "null")
                append('}')
            }
        }
        return """{"verdict":${ScanExport.jsonString(verdict.name)},"targets":[$items]}"""
    }

    private fun splitObjects(json: String): List<String> {
        val objects = mutableListOf<String>()
        var depth = 0
        var start = -1
        json.forEachIndexed { index, ch ->
            when (ch) {
                '{' -> {
                    if (depth == 0) start = index
                    depth++
                }
                '}' -> {
                    depth--
                    if (depth == 0 && start >= 0) {
                        objects.add(json.substring(start, index + 1))
                        start = -1
                    }
                }
            }
        }
        return objects
    }

    private fun stringField(obj: String, key: String): String? {
        val pattern = Regex(""""$key"\s*:\s*"(.*?)"""")
        val match = pattern.find(obj) ?: return null
        return match.groupValues[1]
            .replace("\\\"", "\"")
            .replace("\\\\", "\\")
            .replace("\\n", "\n")
    }

    private fun intField(obj: String, key: String): Int? {
        val pattern = Regex(""""$key"\s*:\s*(-?\d+)""")
        return pattern.find(obj)?.groupValues?.get(1)?.toIntOrNull()
    }

    private fun longField(obj: String, key: String): Long? {
        val pattern = Regex(""""$key"\s*:\s*(-?\d+)""")
        return pattern.find(obj)?.groupValues?.get(1)?.toLongOrNull()
    }

    private fun <T : Enum<T>> enumField(obj: String, key: String, values: List<T>): T? {
        val raw = stringField(obj, key) ?: return null
        return values.find { it.name == raw }
    }
}
