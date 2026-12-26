package cz.wifianalyzer.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import cz.wifianalyzer.data.WifiRepository
import cz.wifianalyzer.domain.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Main ViewModel for Wi-Fi Analyzer
 */
class WifiAnalyzerViewModel(application: Application) : AndroidViewModel(application) {
    
    private val repository = WifiRepository(application)
    
    // Scan state
    val scanResults = repository.scanResults
    val lastScanTimestamp = repository.lastScanTimestamp
    val isScanning = repository.isScanning
    
    // Connected Wi-Fi state
    val connectedWifi = repository.connectedWifi
    
    // Filter and sort state
    private val _selectedBandFilter = MutableStateFlow<WifiBand?>(null)
    val selectedBandFilter: StateFlow<WifiBand?> = _selectedBandFilter.asStateFlow()
    
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()
    
    private val _sortOption = MutableStateFlow(SortOption.SIGNAL_STRENGTH)
    val sortOption: StateFlow<SortOption> = _sortOption.asStateFlow()
    
    // Auto-scan state
    private val _autoScanEnabled = MutableStateFlow(false)
    val autoScanEnabled: StateFlow<Boolean> = _autoScanEnabled.asStateFlow()
    
    private val _autoScanInterval = MutableStateFlow(10_000L) // 10 seconds default
    val autoScanInterval: StateFlow<Long> = _autoScanInterval.asStateFlow()
    
    private var autoScanJob: Job? = null
    
    // Channel recommendations
    private val _channelAdvice = MutableStateFlow<Map<WifiBand, ChannelAdvice>>(emptyMap())
    val channelAdvice: StateFlow<Map<WifiBand, ChannelAdvice>> = _channelAdvice.asStateFlow()

    private val _channelRecommendations = MutableStateFlow<Map<WifiBand, List<ChannelRecommendation>>>(emptyMap())
    val channelRecommendations: StateFlow<Map<WifiBand, List<ChannelRecommendation>>> = _channelRecommendations.asStateFlow()
    
    // Signal history for time-series
    private val _signalHistory = MutableStateFlow<Map<String, NetworkSignalHistory>>(emptyMap())
    val signalHistory: StateFlow<Map<String, NetworkSignalHistory>> = _signalHistory.asStateFlow()

    // Continuous history of the currently connected network, including roaming
    private val _connectedSignalHistory = MutableStateFlow<NetworkSignalHistory?>(null)
    val connectedSignalHistory: StateFlow<NetworkSignalHistory?> = _connectedSignalHistory.asStateFlow()
    
    private val _selectedNetworksForGraph = MutableStateFlow<Set<String>>(emptySet()) // BSSIDs
    val selectedNetworksForGraph: StateFlow<Set<String>> = _selectedNetworksForGraph.asStateFlow()
    
    private val _signalRecordingPaused = MutableStateFlow(false)
    val signalRecordingPaused: StateFlow<Boolean> = _signalRecordingPaused.asStateFlow()
    
    private var signalRecordingJob: Job? = null
    
    // Throttling tip state
    private val _showThrottlingTip = MutableStateFlow(true)
    val showThrottlingTip: StateFlow<Boolean> = _showThrottlingTip.asStateFlow()
    
    init {
        repository.startScanResultsListener()
        repository.startConnectionMonitor()
        
        // Update channel recommendations when scan results or connection change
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
        
        // Start signal recording
        startSignalRecording()
    }
    
    // Permission and state checks
    fun hasRequiredPermissions() = repository.hasRequiredPermissions()
    fun getRequiredPermissions() = repository.getRequiredPermissions()
    fun isWifiEnabled() = repository.isWifiEnabled()
    fun isLocationEnabled() = repository.isLocationEnabled()
    
    /**
     * Called after runtime permissions are granted to refresh the connection monitor.
     * This ensures SSID/BSSID are properly detected with FLAG_INCLUDE_LOCATION_INFO.
     */
    fun onPermissionsGranted() {
        repository.refreshConnectionMonitor()
        startScan()
    }

    /**
     * Refresh connection identity when the app returns to the foreground,
     * for example after the user granted permissions in system settings.
     */
    fun onAppResumed() {
        if (hasRequiredPermissions()) {
            repository.refreshConnectionMonitor()
            repository.refreshConnectedWifi()
        } else {
            repository.refreshConnectedWifi()
        }
    }
    
    // Scanning
    fun startScan(): Boolean = repository.startScan()
    
    fun setAutoScan(enabled: Boolean) {
        _autoScanEnabled.value = enabled
        if (enabled) {
            startAutoScan()
        } else {
            stopAutoScan()
        }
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
                if (_autoScanEnabled.value) {
                    startScan()
                }
            }
        }
    }
    
    private fun stopAutoScan() {
        autoScanJob?.cancel()
        autoScanJob = null
    }
    
    // Filtering and sorting
    fun setBandFilter(band: WifiBand?) {
        _selectedBandFilter.value = band
    }
    
    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }
    
    fun setSortOption(option: SortOption) {
        _sortOption.value = option
    }
    
    fun getFilteredAndSortedNetworks(): List<WifiNetwork> {
        var networks = scanResults.value
        
        // Apply band filter
        _selectedBandFilter.value?.let { band ->
            networks = networks.filter { it.band == band }
        }
        
        // Apply search filter
        val query = _searchQuery.value.lowercase()
        if (query.isNotBlank()) {
            networks = networks.filter { 
                it.displaySsid.lowercase().contains(query) ||
                it.bssid.lowercase().contains(query)
            }
        }
        
        // Apply sorting
        networks = when (_sortOption.value) {
            SortOption.SIGNAL_STRENGTH -> networks.sortedByDescending { it.rssi }
            SortOption.CHANNEL -> networks.sortedWith(
                compareBy({ it.band.ordinal }, { it.channel })
            )
            SortOption.SSID -> networks.sortedBy { it.displaySsid.lowercase() }
        }
        
        return networks
    }
    
    // Channel recommendations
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
    
    // Signal history / time-series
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
    
    fun clearSelectedNetworks() {
        _selectedNetworksForGraph.value = emptySet()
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
                delay(1000) // Record every second from live WifiInfo
                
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
                    val measurement = SignalMeasurement(
                        rssi = rssi,
                        bssid = bssid,
                        timestamp = currentTime
                    )
                    
                    val existingHistory = newHistory[bssid]
                    val measurements = (existingHistory?.measurements ?: emptyList()) + measurement
                    val trimmedMeasurements = measurements.takeLast(300)
                    
                    newHistory[bssid] = NetworkSignalHistory(
                        ssid = ssid,
                        bssid = bssid,
                        measurements = trimmedMeasurements
                    )
                }
            }
            
            newHistory
        }
    }
    
    // Throttling tip
    fun dismissThrottlingTip() {
        _showThrottlingTip.value = false
    }
    
    override fun onCleared() {
        super.onCleared()
        repository.cleanup()
        autoScanJob?.cancel()
        signalRecordingJob?.cancel()
    }
}

enum class SortOption(val label: String) {
    SIGNAL_STRENGTH("Síla signálu"),
    CHANNEL("Kanál"),
    SSID("SSID")
}
