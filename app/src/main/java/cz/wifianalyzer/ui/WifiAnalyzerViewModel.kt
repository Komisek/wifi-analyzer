package cz.wifianalyzer.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import cz.wifianalyzer.data.ExportWriter
import cz.wifianalyzer.data.NetworkQualityTester
import cz.wifianalyzer.data.OuiRepository
import cz.wifianalyzer.data.PersistedUiPreferences
import cz.wifianalyzer.data.UserPreferences
import cz.wifianalyzer.data.WifiRepository
import cz.wifianalyzer.data.history.HistoryDatabase
import cz.wifianalyzer.data.history.HistoryRepository
import cz.wifianalyzer.data.history.MeasurementSession
import cz.wifianalyzer.data.history.SessionType
import cz.wifianalyzer.domain.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class WifiAnalyzerViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = WifiRepository(application)
    private val preferences = UserPreferences(application)
    private val historyRepository = HistoryRepository(HistoryDatabase.get(application).historyDao())
    private val ouiRepository = OuiRepository(application)
    private val qualityTester = NetworkQualityTester()

    val scanResults = repository.scanResults
    val lastScanTimestamp = repository.lastScanTimestamp
    val isScanning = repository.isScanning
    val connectedWifi = repository.connectedWifi

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    val persistedPreferences: StateFlow<PersistedUiPreferences> = preferences.preferences.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        PersistedUiPreferences()
    )

    val historySessions: StateFlow<List<MeasurementSession>> = historyRepository.sessions.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList()
    )

    private val _ouiReady = MutableStateFlow(OuiLookup.isLoaded)
    val ouiReady: StateFlow<Boolean> = _ouiReady.asStateFlow()

    private val _autoScanEnabled = MutableStateFlow(false)
    val autoScanEnabled: StateFlow<Boolean> = _autoScanEnabled.asStateFlow()

    private val _autoScanInterval = MutableStateFlow(10_000L)
    val autoScanInterval: StateFlow<Long> = _autoScanInterval.asStateFlow()

    private var autoScanJob: Job? = null

    private val _channelAdvice = MutableStateFlow<Map<WifiBand, ChannelAdvice>>(emptyMap())
    val channelAdvice: StateFlow<Map<WifiBand, ChannelAdvice>> = _channelAdvice.asStateFlow()

    private val _channelRecommendations = MutableStateFlow<Map<WifiBand, List<ChannelRecommendation>>>(emptyMap())
    val channelRecommendations: StateFlow<Map<WifiBand, List<ChannelRecommendation>>> = _channelRecommendations.asStateFlow()

    private val _signalHistory = MutableStateFlow<Map<String, NetworkSignalHistory>>(emptyMap())
    val signalHistory: StateFlow<Map<String, NetworkSignalHistory>> = _signalHistory.asStateFlow()

    private val _connectedSignalHistory = MutableStateFlow<NetworkSignalHistory?>(null)
    val connectedSignalHistory: StateFlow<NetworkSignalHistory?> = _connectedSignalHistory.asStateFlow()

    private val _selectedNetworksForGraph = MutableStateFlow<Set<String>>(emptySet())
    val selectedNetworksForGraph: StateFlow<Set<String>> = _selectedNetworksForGraph.asStateFlow()

    private val _signalRecordingPaused = MutableStateFlow(false)
    val signalRecordingPaused: StateFlow<Boolean> = _signalRecordingPaused.asStateFlow()

    private var signalRecordingJob: Job? = null

    private val _showThrottlingTip = MutableStateFlow(true)
    val showThrottlingTip: StateFlow<Boolean> = _showThrottlingTip.asStateFlow()

    private val _historyRecording = MutableStateFlow(false)
    val historyRecording: StateFlow<Boolean> = _historyRecording.asStateFlow()
    private var historyRecordingJob: Job? = null
    private var historyRecordingSessionId: Long? = null
    private val historyRecordingSamples = mutableListOf<SignalMeasurement>()

    private val _qualityState = MutableStateFlow(QualityTestUiState())
    val qualityState: StateFlow<QualityTestUiState> = _qualityState.asStateFlow()
    private var qualityJob: Job? = null

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    val filterCriteria: StateFlow<NetworkFilterCriteria> = combine(
        persistedPreferences,
        searchQuery
    ) { prefs, query ->
        NetworkFilterCriteria(
            band = prefs.band,
            query = query,
            securityTypes = prefs.securityTypes,
            minRssiDbm = prefs.minRssiDbm,
            sortOption = prefs.sortOption,
            groupBySsid = prefs.groupBySsid
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, NetworkFilterCriteria())

    init {
        repository.startScanResultsListener()
        repository.startConnectionMonitor()

        viewModelScope.launch {
            ouiRepository.ensureLoaded()
            _ouiReady.value = true
        }

        viewModelScope.launch {
            combine(scanResults, connectedWifi) { networks, connected ->
                networks to connected
            }.collect { (networks, connected) ->
                updateChannelRecommendations(networks, connected)
            }
        }

        viewModelScope.launch {
            scanResults.collect {
                repository.refreshConnectedWifi()
            }
        }

        viewModelScope.launch {
            connectedWifi.collect { wifi ->
                val bssid = wifi?.bssid
                if (!bssid.isNullOrBlank() && !wifi.isBssidRedacted) {
                    _selectedNetworksForGraph.update { it + bssid }
                }
            }
        }

        viewModelScope.launch {
            persistedPreferences.collect { prefs ->
                historyRepository.applyRetention(prefs.historyRetentionDays)
            }
        }

        startSignalRecording()
    }

    fun hasRequiredPermissions() = repository.hasRequiredPermissions()
    fun getRequiredPermissions() = repository.getRequiredPermissions()
    fun isWifiEnabled() = repository.isWifiEnabled()
    fun isLocationEnabled() = repository.isLocationEnabled()

    fun onPermissionsGranted() {
        repository.refreshConnectionMonitor()
        startScan()
    }

    fun onAppResumed() {
        if (hasRequiredPermissions()) {
            repository.refreshConnectionMonitor()
            repository.refreshConnectedWifi()
        } else {
            repository.refreshConnectedWifi()
        }
    }

    fun startScan(): Boolean = repository.startScan()

    fun setAutoScan(enabled: Boolean) {
        _autoScanEnabled.value = enabled
        if (enabled) startAutoScan() else stopAutoScan()
    }

    fun setAutoScanInterval(intervalMs: Long) {
        _autoScanInterval.value = intervalMs
        if (_autoScanEnabled.value) {
            stopAutoScan()
            startAutoScan()
        }
    }

    private fun startAutoScan() {
        autoScanJob?.cancel()
        autoScanJob = viewModelScope.launch {
            while (true) {
                delay(_autoScanInterval.value)
                if (_autoScanEnabled.value) startScan()
            }
        }
    }

    private fun stopAutoScan() {
        autoScanJob?.cancel()
        autoScanJob = null
    }

    fun setBandFilter(band: WifiBand?) {
        viewModelScope.launch { preferences.setBand(band) }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSortOption(option: NetworkSortOption) {
        viewModelScope.launch { preferences.setSortOption(option) }
    }

    fun toggleSecurityFilter(type: SecurityType) {
        viewModelScope.launch {
            val current = persistedPreferences.value.securityTypes
            val next = if (type in current) current - type else current + type
            preferences.setSecurityTypes(next)
        }
    }

    fun clearSecurityFilters() {
        viewModelScope.launch { preferences.setSecurityTypes(emptySet()) }
    }

    fun setMinRssi(minRssiDbm: Int) {
        viewModelScope.launch { preferences.setMinRssi(minRssiDbm) }
    }

    fun setGroupBySsid(enabled: Boolean) {
        viewModelScope.launch { preferences.setGroupBySsid(enabled) }
    }

    fun setHistoryRetentionDays(days: Int) {
        viewModelScope.launch { preferences.setHistoryRetentionDays(days) }
    }

    fun setCustomPingHost(host: String) {
        viewModelScope.launch { preferences.setCustomPingHost(host) }
        _qualityState.update { it.copy(customHost = host) }
    }

    fun filteredNetworks(): List<WifiNetwork> {
        return NetworkFilters.apply(scanResults.value, filterCriteria.value)
    }

    fun groupedNetworks(): List<SsidGroup> {
        val connectedBssid = connectedWifi.value?.takeIf { !it.isBssidRedacted }?.bssid
        return NetworkFilters.groupBySsid(
            networks = filteredNetworks(),
            connectedBssid = connectedBssid,
            sortOption = filterCriteria.value.sortOption
        )
    }

    private fun updateChannelRecommendations(
        networks: List<WifiNetwork>,
        connectedWifi: ConnectedWifiInfo?
    ) {
        val advice = mutableMapOf<WifiBand, ChannelAdvice>()
        val recommendations = mutableMapOf<WifiBand, List<ChannelRecommendation>>()
        WifiBand.entries.forEach { band ->
            val bandAdvice = ChannelRecommendationEngine.getChannelAdvice(
                networks = networks,
                band = band,
                connectedWifi = connectedWifi
            )
            advice[band] = bandAdvice
            recommendations[band] = bandAdvice.recommendations
        }
        _channelAdvice.value = advice
        _channelRecommendations.value = recommendations
    }

    fun toggleNetworkSelection(bssid: String) {
        _selectedNetworksForGraph.update { current ->
            if (bssid in current) current - bssid else current + bssid
        }
    }

    fun selectConnectedNetwork() {
        connectedWifi.value?.bssid?.let { bssid ->
            if (bssid.isNotBlank()) {
                _selectedNetworksForGraph.update { it + bssid }
            }
        }
    }

    fun toggleSignalRecording() {
        _signalRecordingPaused.value = !_signalRecordingPaused.value
    }

    fun clearSignalHistory() {
        _signalHistory.value = emptyMap()
        _connectedSignalHistory.value = null
    }

    private fun startSignalRecording() {
        signalRecordingJob?.cancel()
        signalRecordingJob = viewModelScope.launch {
            while (true) {
                delay(1000)
                if (!_signalRecordingPaused.value) {
                    recordCurrentSignals()
                }
            }
        }
    }

    private fun recordCurrentSignals() {
        val currentTime = System.currentTimeMillis()
        val networks = scanResults.value
        val selectedBssids = _selectedNetworksForGraph.value
        val connectedInfo = repository.sampleLiveConnection()

        val connectedBssid = connectedInfo?.bssid
        val bssidsToRecord = if (!connectedBssid.isNullOrBlank()) {
            selectedBssids + connectedBssid
        } else {
            selectedBssids
        }

        if (connectedInfo != null) {
            val measurement = SignalMeasurement(
                rssi = connectedInfo.rssi,
                bssid = connectedInfo.bssid,
                timestamp = currentTime
            )
            val previous = _connectedSignalHistory.value
            val sameNetwork = previous == null ||
                previous.ssid.equals(connectedInfo.ssid, ignoreCase = true) ||
                previous.ssid.isBlank() ||
                connectedInfo.isSsidRedacted
            val measurements = if (sameNetwork) {
                ((previous?.measurements ?: emptyList()) + measurement).takeLast(300)
            } else {
                listOf(measurement)
            }
            _connectedSignalHistory.value = NetworkSignalHistory(
                ssid = connectedInfo.displaySsid,
                bssid = connectedInfo.bssid,
                measurements = measurements
            )
        } else {
            _connectedSignalHistory.value = null
        }

        if (bssidsToRecord.isEmpty()) return

        _signalHistory.update { history ->
            val newHistory = history.toMutableMap()
            bssidsToRecord.forEach { bssid ->
                val network = networks.find { it.bssid.equals(bssid, ignoreCase = true) }
                val connectedMatch = connectedInfo?.takeIf { it.bssid.equals(bssid, ignoreCase = true) }
                val rssi = connectedMatch?.rssi ?: network?.rssi
                val ssid = connectedMatch?.displaySsid ?: network?.displaySsid ?: ""
                if (rssi != null) {
                    val measurement = SignalMeasurement(rssi = rssi, bssid = bssid, timestamp = currentTime)
                    val existingHistory = newHistory[bssid]
                    val measurements = ((existingHistory?.measurements ?: emptyList()) + measurement).takeLast(300)
                    newHistory[bssid] = NetworkSignalHistory(
                        ssid = ssid,
                        bssid = bssid,
                        measurements = measurements
                    )
                }
            }
            newHistory
        }
    }

    fun dismissThrottlingTip() {
        _showThrottlingTip.value = false
    }

    fun saveSnapshot(label: String?) {
        viewModelScope.launch {
            historyRepository.saveSnapshot(
                label = label,
                connected = connectedWifi.value,
                networks = scanResults.value
            )
        }
    }

    fun toggleHistoryRecording(label: String?) {
        if (_historyRecording.value) {
            stopHistoryRecording()
        } else {
            startHistoryRecording(label)
        }
    }

    private fun startHistoryRecording(label: String?) {
        viewModelScope.launch {
            historyRecordingSamples.clear()
            val id = historyRepository.saveSnapshot(
                label = label,
                connected = connectedWifi.value,
                networks = scanResults.value,
                type = SessionType.RECORDING
            )
            historyRecordingSessionId = id
            _historyRecording.value = true
            historyRecordingJob?.cancel()
            historyRecordingJob = viewModelScope.launch {
                while (_historyRecording.value) {
                    delay(1000)
                    val connected = repository.sampleLiveConnection() ?: continue
                    historyRecordingSamples.add(
                        SignalMeasurement(connected.rssi, connected.bssid, System.currentTimeMillis())
                    )
                    val sessionId = historyRecordingSessionId ?: continue
                    historyRepository.updateRecording(
                        id = sessionId,
                        connected = connected,
                        networks = scanResults.value,
                        rssiSamples = historyRecordingSamples.toList()
                    )
                }
            }
        }
    }

    private fun stopHistoryRecording() {
        _historyRecording.value = false
        historyRecordingJob?.cancel()
        historyRecordingJob = null
        historyRecordingSessionId = null
    }

    suspend fun loadSession(id: Long): MeasurementSession? = historyRepository.getSession(id)

    fun deleteSession(id: Long) {
        viewModelScope.launch { historyRepository.delete(id) }
    }

    fun startQualityTest(customHost: String) {
        if (_qualityState.value.running) return
        qualityJob?.cancel()
        qualityJob = viewModelScope.launch {
            val gateway = connectedWifi.value?.gateway
            val host = customHost.trim().ifBlank { persistedPreferences.value.customPingHost }
            preferences.setCustomPingHost(host)
            _qualityState.value = QualityTestUiState(
                running = true,
                customHost = host,
                progressLabelRole = QualityTargetRole.GATEWAY
            )

            val results = mutableListOf<QualityTargetResult>()
            if (!gateway.isNullOrBlank()) {
                val stats = qualityTester.probeHost(gateway) { done, total ->
                    _qualityState.update {
                        it.copy(progressDone = done, progressTotal = total, progressLabelRole = QualityTargetRole.GATEWAY)
                    }
                }
                results += QualityTargetResult(QualityTargetRole.GATEWAY, gateway, stats)
                _qualityState.update { it.copy(results = results.toList()) }
            }

            val dnsStats = qualityTester.probeHost("1.1.1.1") { done, total ->
                _qualityState.update {
                    it.copy(progressDone = done, progressTotal = total, progressLabelRole = QualityTargetRole.PUBLIC_DNS)
                }
            }
            results += QualityTargetResult(QualityTargetRole.PUBLIC_DNS, "1.1.1.1", dnsStats)
            _qualityState.update { it.copy(results = results.toList()) }

            if (host.isNotBlank() && host != "1.1.1.1" && host != gateway) {
                val customStats = qualityTester.probeHost(host) { done, total ->
                    _qualityState.update {
                        it.copy(progressDone = done, progressTotal = total, progressLabelRole = QualityTargetRole.CUSTOM)
                    }
                }
                results += QualityTargetResult(QualityTargetRole.CUSTOM, host, customStats)
            }

            val verdict = PingStatistics.verdict(results)
            _qualityState.value = QualityTestUiState(
                running = false,
                customHost = host,
                results = results,
                verdict = verdict
            )
        }
    }

    fun saveQualityResults(label: String?) {
        val state = _qualityState.value
        val verdict = state.verdict ?: return
        viewModelScope.launch {
            historyRepository.saveSnapshot(
                label = label,
                connected = connectedWifi.value,
                networks = scanResults.value,
                type = SessionType.QUALITY,
                qualityResults = state.results,
                verdict = verdict
            )
        }
    }

    fun exportScanCsv(): String {
        return ScanExport.scanCsv(
            networks = scanResults.value,
            scanTimestampMs = lastScanTimestamp.value,
            connectedBssid = connectedWifi.value?.bssid
        )
    }

    fun exportScanJson(): String {
        return ScanExport.scanJson(
            networks = scanResults.value,
            scanTimestampMs = lastScanTimestamp.value,
            connectedBssid = connectedWifi.value?.bssid
        )
    }

    suspend fun exportHistoryCsv(): String {
        return ScanExport.historyCsv(historyRepository.getAll().map { it.toExportSession() })
    }

    suspend fun exportHistoryJson(): String {
        return ScanExport.historyJson(historyRepository.getAll().map { it.toExportSession() })
    }

    fun writeExport(uri: Uri, content: String) {
        ExportWriter.writeToUri(getApplication(), uri, content)
    }

    fun shareExport(fileName: String, mimeType: String, content: String) {
        ExportWriter.share(getApplication(), fileName, mimeType, content)
    }

    override fun onCleared() {
        super.onCleared()
        repository.cleanup()
        autoScanJob?.cancel()
        signalRecordingJob?.cancel()
        historyRecordingJob?.cancel()
        qualityJob?.cancel()
    }
}

data class QualityTestUiState(
    val running: Boolean = false,
    val customHost: String = PersistedUiPreferences.DEFAULT_PING_HOST,
    val results: List<QualityTargetResult> = emptyList(),
    val verdict: QualityVerdict? = null,
    val progressDone: Int = 0,
    val progressTotal: Int = PingStatistics.DEFAULT_PROBE_COUNT,
    val progressLabelRole: QualityTargetRole? = null
)
