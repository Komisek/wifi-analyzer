package cz.wifianalyzer.domain

import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/**
 * CSV / JSON serialization of scan snapshots and measurement history.
 * Formats are documented in docs/export-format.md.
 */
object ScanExport {

    val CSV_HEADER = listOf(
        "timestamp",
        "ssid",
        "bssid",
        "vendor",
        "rssi",
        "frequency_mhz",
        "channel",
        "width_mhz",
        "band",
        "standard",
        "security",
        "connected"
    )

    private val ISO_INSTANT: DateTimeFormatter =
        DateTimeFormatter.ISO_INSTANT.withZone(ZoneOffset.UTC)

    fun scanCsv(
        networks: List<WifiNetwork>,
        scanTimestampMs: Long,
        connectedBssid: String?
    ): String {
        val timestamp = formatTimestamp(scanTimestampMs)
        val rows = networks.map { network ->
            csvRow(
                timestamp = timestamp,
                network = network,
                connected = isConnected(network.bssid, connectedBssid)
            )
        }
        return buildString {
            append(CSV_HEADER.joinToString(","))
            append('\n')
            rows.forEach { row ->
                append(row)
                append('\n')
            }
        }
    }

    fun scanJson(
        networks: List<WifiNetwork>,
        scanTimestampMs: Long,
        connectedBssid: String?
    ): String {
        val items = networks.joinToString(",\n") { network ->
            jsonNetwork(network, scanTimestampMs, isConnected(network.bssid, connectedBssid), indent = "    ")
        }
        return """
            |{
            |  "exportedAt": ${jsonString(formatTimestamp(System.currentTimeMillis()))},
            |  "scanTimestamp": ${jsonString(formatTimestamp(scanTimestampMs))},
            |  "connectedBssid": ${jsonNullable(connectedBssid)},
            |  "networks": [
            |$items
            |  ]
            |}
        """.trimMargin() + "\n"
    }

    fun historyCsv(sessions: List<ExportSession>): String {
        return buildString {
            append("session_id,session_timestamp,session_label,session_type,")
            append(CSV_HEADER.joinToString(","))
            append('\n')
            sessions.forEach { session ->
                val sessionTs = formatTimestamp(session.timestampMs)
                session.networks.forEach { network ->
                    append(csvEscape(session.id.toString()))
                    append(',')
                    append(csvEscape(sessionTs))
                    append(',')
                    append(csvEscape(session.label.orEmpty()))
                    append(',')
                    append(csvEscape(session.type))
                    append(',')
                    append(
                        csvRow(
                            timestamp = formatTimestamp(network.timestamp.takeIf { it > 0 } ?: session.timestampMs),
                            network = network,
                            connected = isConnected(network.bssid, session.connectedBssid)
                        )
                    )
                    append('\n')
                }
            }
        }
    }

    fun historyJson(sessions: List<ExportSession>): String {
        val body = sessions.joinToString(",\n") { session ->
            val networks = session.networks.joinToString(",\n") { network ->
                jsonNetwork(
                    network = network,
                    scanTimestampMs = session.timestampMs,
                    connected = isConnected(network.bssid, session.connectedBssid),
                    indent = "        "
                )
            }
            """
            |    {
            |      "id": ${session.id},
            |      "timestamp": ${jsonString(formatTimestamp(session.timestampMs))},
            |      "label": ${jsonNullable(session.label)},
            |      "type": ${jsonString(session.type)},
            |      "connectedSsid": ${jsonNullable(session.connectedSsid)},
            |      "connectedBssid": ${jsonNullable(session.connectedBssid)},
            |      "connectedChannel": ${session.connectedChannel ?: "null"},
            |      "connectedRssi": ${session.connectedRssi ?: "null"},
            |      "txLinkSpeedMbps": ${session.txLinkSpeedMbps ?: "null"},
            |      "rxLinkSpeedMbps": ${session.rxLinkSpeedMbps ?: "null"},
            |      "networks": [
            |$networks
            |      ]
            |    }
            """.trimMargin()
        }
        return """
            |{
            |  "exportedAt": ${jsonString(formatTimestamp(System.currentTimeMillis()))},
            |  "sessions": [
            |$body
            |  ]
            |}
        """.trimMargin() + "\n"
    }

    fun csvEscape(value: String): String {
        val needsQuotes = value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        val escaped = value.replace("\"", "\"\"")
        return if (needsQuotes) "\"$escaped\"" else escaped
    }

    fun formatTimestamp(timestampMs: Long): String {
        if (timestampMs <= 0L) return ""
        return ISO_INSTANT.format(Instant.ofEpochMilli(timestampMs))
    }

    private fun csvRow(
        timestamp: String,
        network: WifiNetwork,
        connected: Boolean
    ): String {
        return listOf(
            csvEscape(timestamp),
            csvEscape(network.ssid),
            csvEscape(network.bssid),
            csvEscape(network.vendor),
            network.rssi.toString(),
            network.frequencyMhz.toString(),
            network.channel.toString(),
            network.channelWidth.widthMhz.toString(),
            csvEscape(bandToken(network.band)),
            csvEscape(standardToken(network.wifiStandard)),
            csvEscape(securityToken(network.securityType)),
            if (connected) "true" else "false"
        ).joinToString(",")
    }

    private fun jsonNetwork(
        network: WifiNetwork,
        scanTimestampMs: Long,
        connected: Boolean,
        indent: String
    ): String {
        val ts = formatTimestamp(network.timestamp.takeIf { it > 0 } ?: scanTimestampMs)
        return """
            |$indent{
            |$indent  "timestamp": ${jsonString(ts)},
            |$indent  "ssid": ${jsonString(network.ssid)},
            |$indent  "bssid": ${jsonString(network.bssid)},
            |$indent  "vendor": ${jsonString(network.vendor)},
            |$indent  "rssi": ${network.rssi},
            |$indent  "frequencyMhz": ${network.frequencyMhz},
            |$indent  "channel": ${network.channel},
            |$indent  "widthMhz": ${network.channelWidth.widthMhz},
            |$indent  "band": ${jsonString(bandToken(network.band))},
            |$indent  "standard": ${jsonString(standardToken(network.wifiStandard))},
            |$indent  "security": ${jsonString(securityToken(network.securityType))},
            |$indent  "connected": $connected
            |$indent}
        """.trimMargin()
    }

    fun jsonString(value: String): String {
        val escaped = buildString {
            value.forEach { ch ->
                when (ch) {
                    '\\' -> append("\\\\")
                    '"' -> append("\\\"")
                    '\n' -> append("\\n")
                    '\r' -> append("\\r")
                    '\t' -> append("\\t")
                    else -> if (ch.code < 0x20) {
                        append("\\u%04x".format(ch.code))
                    } else {
                        append(ch)
                    }
                }
            }
        }
        return "\"$escaped\""
    }

    private fun jsonNullable(value: String?): String {
        return if (value == null) "null" else jsonString(value)
    }

    private fun isConnected(bssid: String, connectedBssid: String?): Boolean {
        return !connectedBssid.isNullOrBlank() && bssid.equals(connectedBssid, ignoreCase = true)
    }

    fun bandToken(band: WifiBand): String = when (band) {
        WifiBand.BAND_2_4_GHZ -> "2.4 GHz"
        WifiBand.BAND_5_GHZ -> "5 GHz"
        WifiBand.BAND_6_GHZ -> "6 GHz"
    }

    fun standardToken(standard: WifiStandard): String = when (standard) {
        WifiStandard.WIFI_4 -> "Wi-Fi 4"
        WifiStandard.WIFI_5 -> "Wi-Fi 5"
        WifiStandard.WIFI_6 -> "Wi-Fi 6"
        WifiStandard.WIFI_6E -> "Wi-Fi 6E"
        WifiStandard.WIFI_7 -> "Wi-Fi 7"
        WifiStandard.UNKNOWN -> "unknown"
    }

    fun securityToken(security: SecurityType): String = when (security) {
        SecurityType.OPEN -> "Open"
        SecurityType.WEP -> "WEP"
        SecurityType.WPA -> "WPA"
        SecurityType.WPA2 -> "WPA2"
        SecurityType.WPA3 -> "WPA3"
        SecurityType.WPA2_WPA3 -> "WPA2/WPA3"
        SecurityType.OWE -> "OWE"
        SecurityType.EAP -> "WPA2-Enterprise"
        SecurityType.EAP_WPA3 -> "WPA3-Enterprise"
        SecurityType.UNKNOWN -> "unknown"
    }
}

data class ExportSession(
    val id: Long,
    val timestampMs: Long,
    val label: String?,
    val type: String,
    val connectedSsid: String?,
    val connectedBssid: String?,
    val connectedChannel: Int?,
    val connectedRssi: Int?,
    val txLinkSpeedMbps: Int? = null,
    val rxLinkSpeedMbps: Int? = null,
    val networks: List<WifiNetwork>
)
