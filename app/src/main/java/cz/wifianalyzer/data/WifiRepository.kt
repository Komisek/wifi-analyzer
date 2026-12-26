package cz.wifianalyzer.data

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.ScanResult
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import androidx.core.content.ContextCompat
import cz.wifianalyzer.domain.*
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import java.net.Inet4Address
import java.net.Inet6Address

/**
 * Repository for Wi-Fi scanning and connection monitoring
 */
class WifiRepository(private val context: Context) {
    
    private val wifiManager: WifiManager = 
        context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
    
    private val connectivityManager: ConnectivityManager =
        context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    
    private val locationManager: LocationManager =
        context.applicationContext.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    
    private val _scanResults = MutableStateFlow<List<WifiNetwork>>(emptyList())
    val scanResults: StateFlow<List<WifiNetwork>> = _scanResults.asStateFlow()
    
    private val _lastScanTimestamp = MutableStateFlow<Long>(0)
    val lastScanTimestamp: StateFlow<Long> = _lastScanTimestamp.asStateFlow()
    
    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()
    
    private val _connectedWifi = MutableStateFlow<ConnectedWifiInfo?>(null)
    val connectedWifi: StateFlow<ConnectedWifiInfo?> = _connectedWifi.asStateFlow()
    
    private var scanReceiver: BroadcastReceiver? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    
    /**
     * Check if Wi-Fi is enabled
     */
    fun isWifiEnabled(): Boolean = wifiManager.isWifiEnabled
    
    /**
     * Check if location services are enabled (required for Wi-Fi scanning)
     */
    fun isLocationEnabled(): Boolean {
        return locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
    }
    
    /**
     * Check if required permissions are granted
     */
    fun hasRequiredPermissions(): Boolean {
        val fineLocation = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        
        val nearbyDevices = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.NEARBY_WIFI_DEVICES
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        
        return fineLocation && nearbyDevices
    }
    
    /**
     * Get required permissions list based on API level
     */
    fun getRequiredPermissions(): List<String> {
        val permissions = mutableListOf(Manifest.permission.ACCESS_FINE_LOCATION)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions.add(Manifest.permission.NEARBY_WIFI_DEVICES)
        }
        return permissions
    }
    
    /**
     * Start listening for scan results
     */
    fun startScanResultsListener() {
        if (scanReceiver != null) return
        
        scanReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action == WifiManager.SCAN_RESULTS_AVAILABLE_ACTION) {
                    val success = intent.getBooleanExtra(WifiManager.EXTRA_RESULTS_UPDATED, false)
                    processScanResults(success)
                }
            }
        }
        
        val filter = IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION)
        context.registerReceiver(scanReceiver, filter)
        
        // Also process any existing results
        processScanResults(true)
    }
    
    /**
     * Stop listening for scan results
     */
    fun stopScanResultsListener() {
        scanReceiver?.let {
            try {
                context.unregisterReceiver(it)
            } catch (e: IllegalArgumentException) {
                // Receiver not registered
            }
        }
        scanReceiver = null
    }
    
    /**
     * Trigger a new Wi-Fi scan
     * @return true if scan was started successfully
     */
    @Suppress("DEPRECATION")
    fun startScan(): Boolean {
        if (!hasRequiredPermissions()) return false
        if (!isWifiEnabled()) return false
        if (!isLocationEnabled()) return false
        
        _isScanning.value = true
        return wifiManager.startScan()
    }
    
    /**
     * Process scan results from WifiManager
     */
    private fun processScanResults(success: Boolean) {
        _isScanning.value = false
        
        if (!hasRequiredPermissions()) return
        
        try {
            val results = wifiManager.scanResults
            _scanResults.value = results.map { it.toWifiNetwork() }
            _lastScanTimestamp.value = System.currentTimeMillis()
        } catch (e: SecurityException) {
            // Permission denied
        }
    }
    
    /**
     * Start monitoring connected Wi-Fi state
     */
    fun startConnectionMonitor() {
        if (networkCallback != null) return
        
        networkCallback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities
            ) {
                if (networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                    updateConnectedWifiInfo(network)
                }
            }
            
            override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) {
                val capabilities = connectivityManager.getNetworkCapabilities(network)
                if (capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true) {
                    updateConnectedWifiInfo(network)
                }
            }
            
            override fun onLost(network: Network) {
                _connectedWifi.value = null
            }
        }
        
        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .build()
        
        connectivityManager.registerNetworkCallback(request, networkCallback!!)
        
        // Initial update
        val activeNetwork = connectivityManager.activeNetwork
        if (activeNetwork != null) {
            val capabilities = connectivityManager.getNetworkCapabilities(activeNetwork)
            if (capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true) {
                updateConnectedWifiInfo(activeNetwork)
            }
        }
    }
    
    /**
     * Stop monitoring connected Wi-Fi state
     */
    fun stopConnectionMonitor() {
        networkCallback?.let {
            try {
                connectivityManager.unregisterNetworkCallback(it)
            } catch (e: IllegalArgumentException) {
                // Callback not registered
            }
        }
        networkCallback = null
    }
    
    /**
     * Update connected Wi-Fi info
     */
    @Suppress("DEPRECATION")
    private fun updateConnectedWifiInfo(network: Network) {
        try {
            val capabilities = connectivityManager.getNetworkCapabilities(network)
            val linkProperties = connectivityManager.getLinkProperties(network)
            val wifiInfo = capabilities?.transportInfo as? WifiInfo
            
            if (wifiInfo == null) {
                _connectedWifi.value = null
                return
            }
            
            val ssid = wifiInfo.ssid?.removePrefix("\"")?.removeSuffix("\"") ?: ""
            val bssid = wifiInfo.bssid ?: ""
            val rssi = wifiInfo.rssi
            val frequency = wifiInfo.frequency
            
            val channelWidth = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                ChannelWidth.fromAndroidChannelWidth(
                    capabilities.transportInfo?.let { 
                        (it as? WifiInfo)?.let { info ->
                            // Try to get channel bandwidth from scan results for this BSSID
                            wifiManager.scanResults.find { scan -> 
                                scan.BSSID == bssid 
                            }?.channelWidth ?: 0
                        }
                    } ?: 0
                )
            } else {
                ChannelWidth.UNKNOWN
            }
            
            val wifiStandard = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                WifiStandard.fromAndroidStandard(wifiInfo.wifiStandard, frequency)
            } else {
                WifiStandard.UNKNOWN
            }
            
            val securityType = wifiManager.scanResults.find { it.BSSID == bssid }?.let {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    SecurityType.fromAndroidSecurityType(it.securityTypes)
                } else {
                    @Suppress("DEPRECATION")
                    parseSecurityFromCapabilities(it.capabilities)
                }
            } ?: SecurityType.UNKNOWN
            
            val txLinkSpeed = wifiInfo.linkSpeed
            val rxLinkSpeed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                wifiInfo.rxLinkSpeedMbps
            } else {
                0
            }
            
            val maxTxSpeed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                wifiInfo.maxSupportedTxLinkSpeedMbps
            } else {
                0
            }
            
            val maxRxSpeed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                wifiInfo.maxSupportedRxLinkSpeedMbps
            } else {
                0
            }
            
            // Get IP addresses
            var ipv4: String? = null
            val ipv6List = mutableListOf<String>()
            var gateway: String? = null
            val dnsList = mutableListOf<String>()
            var prefixLength: Int? = null
            
            linkProperties?.let { lp ->
                lp.linkAddresses.forEach { la ->
                    when (la.address) {
                        is Inet4Address -> {
                            ipv4 = la.address.hostAddress
                            prefixLength = la.prefixLength
                        }
                        is Inet6Address -> {
                            la.address.hostAddress?.let { ipv6List.add(it) }
                        }
                    }
                }
                
                lp.routes.forEach { route ->
                    if (route.isDefaultRoute) {
                        gateway = route.gateway?.hostAddress
                    }
                }
                
                lp.dnsServers.forEach { dns ->
                    dns.hostAddress?.let { dnsList.add(it) }
                }
            }
            
            _connectedWifi.value = ConnectedWifiInfo(
                ssid = ssid,
                bssid = bssid,
                rssi = rssi,
                frequencyMhz = frequency,
                channelWidth = channelWidth,
                wifiStandard = wifiStandard,
                securityType = securityType,
                txLinkSpeedMbps = txLinkSpeed,
                rxLinkSpeedMbps = rxLinkSpeed,
                maxTxLinkSpeedMbps = maxTxSpeed,
                maxRxLinkSpeedMbps = maxRxSpeed,
                ipv4Address = ipv4,
                ipv6Addresses = ipv6List,
                gateway = gateway,
                dnsServers = dnsList,
                subnetPrefixLength = prefixLength
            )
        } catch (e: SecurityException) {
            _connectedWifi.value = null
        }
    }
    
    /**
     * Parse security type from capabilities string (legacy API)
     */
    @Suppress("DEPRECATION")
    private fun parseSecurityFromCapabilities(capabilities: String): SecurityType {
        return when {
            capabilities.contains("WPA3") && capabilities.contains("WPA2") -> SecurityType.WPA2_WPA3
            capabilities.contains("WPA3") && capabilities.contains("EAP") -> SecurityType.EAP_WPA3
            capabilities.contains("WPA3") -> SecurityType.WPA3
            capabilities.contains("WPA2") && capabilities.contains("EAP") -> SecurityType.EAP
            capabilities.contains("WPA2") -> SecurityType.WPA2
            capabilities.contains("WPA") -> SecurityType.WPA
            capabilities.contains("WEP") -> SecurityType.WEP
            capabilities.contains("OWE") -> SecurityType.OWE
            capabilities.contains("ESS") && !capabilities.contains("WPA") && !capabilities.contains("WEP") -> SecurityType.OPEN
            else -> SecurityType.UNKNOWN
        }
    }
    
    /**
     * Flow of signal measurements for the connected network
     */
    fun connectedSignalFlow(): Flow<SignalMeasurement?> = callbackFlow {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities
            ) {
                if (networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                    val wifiInfo = networkCapabilities.transportInfo as? WifiInfo
                    if (wifiInfo != null) {
                        trySend(
                            SignalMeasurement(
                                rssi = wifiInfo.rssi,
                                bssid = wifiInfo.bssid ?: "",
                                timestamp = System.currentTimeMillis()
                            )
                        )
                    }
                }
            }
            
            override fun onLost(network: Network) {
                trySend(null)
            }
        }
        
        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .build()
        
        connectivityManager.registerNetworkCallback(request, callback)
        
        awaitClose {
            connectivityManager.unregisterNetworkCallback(callback)
        }
    }
    
    /**
     * Clean up resources
     */
    fun cleanup() {
        stopScanResultsListener()
        stopConnectionMonitor()
    }
    
    /**
     * Extension to convert Android ScanResult to our WifiNetwork model
     */
    @Suppress("DEPRECATION")
    private fun ScanResult.toWifiNetwork(): WifiNetwork {
        val channelWidth = ChannelWidth.fromAndroidChannelWidth(this.channelWidth)
        
        val wifiStandard = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            WifiStandard.fromAndroidStandard(this.wifiStandard, this.frequency)
        } else {
            // Estimate based on frequency and channel width
            when {
                this.frequency > 5925 -> WifiStandard.WIFI_6E
                this.channelWidth >= 3 -> WifiStandard.WIFI_5 // 160MHz implies Wi-Fi 5+
                this.frequency > 5000 -> WifiStandard.WIFI_5
                else -> WifiStandard.WIFI_4
            }
        }
        
        val securityType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            SecurityType.fromAndroidSecurityType(this.securityTypes)
        } else {
            @Suppress("DEPRECATION")
            parseSecurityFromCapabilities(this.capabilities)
        }
        
        return WifiNetwork(
            ssid = this.SSID ?: "",
            bssid = this.BSSID ?: "",
            rssi = this.level,
            frequencyMhz = this.frequency,
            channelWidth = channelWidth,
            wifiStandard = wifiStandard,
            securityType = securityType,
            timestamp = this.timestamp / 1000 // Convert microseconds to milliseconds
        )
    }
}
