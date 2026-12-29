package cz.wifianalyzer.data.history

import cz.wifianalyzer.domain.ConnectedWifiInfo
import cz.wifianalyzer.domain.ExportSession
import cz.wifianalyzer.domain.QualityTargetResult
import cz.wifianalyzer.domain.QualityVerdict
import cz.wifianalyzer.domain.SessionComparisonInput
import cz.wifianalyzer.domain.SessionJson
import cz.wifianalyzer.domain.SignalMeasurement
import cz.wifianalyzer.domain.WifiBand
import cz.wifianalyzer.domain.WifiNetwork
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class MeasurementSession(
    val id: Long,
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
    val networks: List<WifiNetwork>,
    val rssiSamples: List<SignalMeasurement>,
    val qualityJson: String?
) {
    fun toExportSession(): ExportSession = ExportSession(
        id = id,
        timestampMs = timestampMs,
        label = label,
        type = type,
        connectedSsid = connectedSsid,
        connectedBssid = connectedBssid,
        connectedChannel = connectedChannel,
        connectedRssi = connectedRssi,
        txLinkSpeedMbps = txLinkSpeedMbps,
        rxLinkSpeedMbps = rxLinkSpeedMbps,
        networks = networks
    )

    fun toComparisonInput(): SessionComparisonInput = SessionComparisonInput(
        id = id,
        label = label,
        timestampMs = timestampMs,
        connectedSsid = connectedSsid,
        connectedBssid = connectedBssid,
        connectedChannel = connectedChannel,
        connectedRssi = connectedRssi,
        connectedBand = connectedFrequencyMhz?.let { WifiBand.fromFrequency(it) },
        networks = networks
    )
}

class HistoryRepository(private val dao: HistoryDao) {

    val sessions: Flow<List<MeasurementSession>> = dao.observeSessions().map { list ->
        list.map { it.toModel() }
    }

    suspend fun getSession(id: Long): MeasurementSession? = dao.getSession(id)?.toModel()

    suspend fun getAll(): List<MeasurementSession> = dao.getAll().map { it.toModel() }

    suspend fun saveSnapshot(
        label: String?,
        connected: ConnectedWifiInfo?,
        networks: List<WifiNetwork>,
        type: String = SessionType.SNAPSHOT,
        rssiSamples: List<SignalMeasurement> = emptyList(),
        qualityResults: List<QualityTargetResult>? = null,
        verdict: QualityVerdict? = null
    ): Long {
        val entity = MeasurementSessionEntity(
            timestampMs = System.currentTimeMillis(),
            label = label?.trim()?.takeIf { it.isNotEmpty() },
            type = type,
            connectedSsid = connected?.displaySsid,
            connectedBssid = connected?.bssid,
            connectedChannel = connected?.channel,
            connectedRssi = connected?.rssi,
            connectedFrequencyMhz = connected?.frequencyMhz,
            txLinkSpeedMbps = connected?.txLinkSpeedMbps,
            rxLinkSpeedMbps = connected?.rxLinkSpeedMbps,
            scanJson = SessionJson.encodeNetworks(networks),
            rssiSamplesJson = rssiSamples.takeIf { it.isNotEmpty() }?.let { SessionJson.encodeRssiSamples(it) },
            qualityJson = if (qualityResults != null && verdict != null) {
                SessionJson.encodeQuality(qualityResults, verdict)
            } else {
                null
            }
        )
        return dao.insert(entity)
    }

    suspend fun updateRecording(
        id: Long,
        connected: ConnectedWifiInfo?,
        networks: List<WifiNetwork>,
        rssiSamples: List<SignalMeasurement>
    ) {
        val existing = dao.getSession(id) ?: return
        dao.update(
            existing.copy(
                connectedSsid = connected?.displaySsid ?: existing.connectedSsid,
                connectedBssid = connected?.bssid ?: existing.connectedBssid,
                connectedChannel = connected?.channel ?: existing.connectedChannel,
                connectedRssi = connected?.rssi ?: existing.connectedRssi,
                connectedFrequencyMhz = connected?.frequencyMhz ?: existing.connectedFrequencyMhz,
                txLinkSpeedMbps = connected?.txLinkSpeedMbps ?: existing.txLinkSpeedMbps,
                rxLinkSpeedMbps = connected?.rxLinkSpeedMbps ?: existing.rxLinkSpeedMbps,
                scanJson = SessionJson.encodeNetworks(networks),
                rssiSamplesJson = SessionJson.encodeRssiSamples(rssiSamples)
            )
        )
    }

    suspend fun delete(id: Long) = dao.delete(id)

    suspend fun applyRetention(retentionDays: Int) {
        if (retentionDays <= 0) return
        val cutoff = System.currentTimeMillis() - retentionDays * 24L * 60L * 60L * 1000L
        dao.deleteOlderThan(cutoff)
    }

    private fun MeasurementSessionEntity.toModel(): MeasurementSession {
        return MeasurementSession(
            id = id,
            timestampMs = timestampMs,
            label = label,
            type = type,
            connectedSsid = connectedSsid,
            connectedBssid = connectedBssid,
            connectedChannel = connectedChannel,
            connectedRssi = connectedRssi,
            connectedFrequencyMhz = connectedFrequencyMhz,
            txLinkSpeedMbps = txLinkSpeedMbps,
            rxLinkSpeedMbps = rxLinkSpeedMbps,
            networks = SessionJson.decodeNetworks(scanJson),
            rssiSamples = SessionJson.decodeRssiSamples(rssiSamplesJson),
            qualityJson = qualityJson
        )
    }
}
