package cz.wifianalyzer.data.history

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "measurement_sessions")
data class MeasurementSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMs: Long,
    val label: String?,
    val type: String,
    val connectedSsid: String?,
    val connectedBssid: String?,
    val connectedChannel: Int?,
    val connectedRssi: Int?,
    val connectedFrequencyMhz: Int?,
    val txLinkSpeedMbps: Int?,
    val rxLinkSpeedMbps: Int?,
    val scanJson: String,
    val rssiSamplesJson: String?,
    val qualityJson: String?
)

object SessionType {
    const val SNAPSHOT = "snapshot"
    const val RECORDING = "recording"
    const val QUALITY = "quality"
}
