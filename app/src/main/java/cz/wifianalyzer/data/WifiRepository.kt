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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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

    private val _lastScanTimestamp = MutableStateFlow(0L)
    val lastScanTimestamp: StateFlow<Long> = _lastScanTimestamp.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _connectedWifi = MutableStateFlow<ConnectedWifiInfo?>(null)
    val connectedWifi: StateFlow<ConnectedWifiInfo?> = _connectedWifi.asStateFlow()

    private var scanReceiver: BroadcastReceiver? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private var lastWifiNetwork: Network? = null
    private var lastCallbackCapabilities: NetworkCapabilities? = null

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
     * Check if location permission is granted. Required to read unredacted SSID/BSSID.
     */
    fun hasLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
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
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(scanReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            context.registerReceiver(scanReceiver, filter)
        }

        processScanResults(true)
    }

    /**
     * Stop listening for scan results
     */
    fun stopScanResultsListener() {
        scanReceiver?.let {
            try {
                context.unregisterReceiver(it)
            } catch (_: IllegalArgumentException) {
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
            refreshConnectedWifi()
        } catch (_: SecurityException) {
            // Permission denied
        }
    }

    /**
     * Start monitoring connected Wi-Fi state.
     * On Android 12+ the callback must request location info, otherwise SSID/BSSID
     * are redacted as "<unknown ssid>" / "02:00:00:00:00:00".
     */
    fun startConnectionMonitor() {
        if (networkCallback != null) return

        networkCallback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            object : ConnectivityManager.NetworkCallback(
                ConnectivityManager.NetworkCallback.FLAG_INCLUDE_LOCATION_INFO
            ) {
                override fun onCapabilitiesChanged(
                    network: Network,
                    networkCapabilities: NetworkCapabilities
                ) {
                    handleWifiCapabilities(network, networkCapabilities)
                }

                override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) {
                    val capabilities = lastCallbackCapabilities
                        ?: connectivityManager.getNetworkCapabilities(network)
                    if (capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true) {
                        publishConnectedWifi(network, capabilities)
                    }
                }

                override fun onLost(network: Network) {
                    if (network == lastWifiNetwork) {
                        lastWifiNetwork = null
                        lastCallbackCapabilities = null
                        _connectedWifi.value = null
                    }
                }
            }
        } else {
            object : ConnectivityManager.NetworkCallback() {
                override fun onCapabilitiesChanged(
                    network: Network,
                    networkCapabilities: NetworkCapabilities
                ) {
                    handleWifiCapabilities(network, networkCapabilities)
                }

                override fun onLost(network: Network) {
                    if (network == lastWifiNetwork) {
                        lastWifiNetwork = null
                        lastCallbackCapabilities = null
                        _connectedWifi.value = null
                    }
                }
            }
        }

        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .build()

        connectivityManager.registerNetworkCallback(request, networkCallback!!)
        refreshConnectedWifi()
    }

    private fun handleWifiCapabilities(
        network: Network,
        networkCapabilities: NetworkCapabilities
    ) {
        if (networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
            lastWifiNetwork = network
            lastCallbackCapabilities = networkCapabilities
            publishConnectedWifi(network, networkCapabilities)
        }
    }

    /**
     * Stop monitoring connected Wi-Fi state
     */
    fun stopConnectionMonitor() {
        networkCallback?.let {
            try {
                connectivityManager.unregisterNetworkCallback(it)
            } catch (_: IllegalArgumentException) {
                // Callback not registered
            }
        }
        networkCallback = null
    }

    /**
     * Re-register the connection monitor after runtime permissions are granted
     * so FLAG_INCLUDE_LOCATION_INFO can return the real SSID/BSSID.
     */
    fun refreshConnectionMonitor() {
        stopConnectionMonitor()
        startConnectionMonitor()
        refreshConnectedWifi()
    }

    /**
     * Re-read the current connection using the latest callback capabilities,
     * WifiManager connection info and scan results.
     */
    fun refreshConnectedWifi() {
        val network = lastWifiNetwork ?: connectivityManager.activeNetwork
        if (network == null) {
            if (!isWifiEnabled()) {
                _connectedWifi.value = null
            }
            return
        }

        val capabilities = lastCallbackCapabilities
            ?: connectivityManager.getNetworkCapabilities(network)
        if (capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true) {
            lastWifiNetwork = network
            publishConnectedWifi(network, capabilities)
        } else if (!isWifiEnabled()) {
            _connectedWifi.value = null
        }
    }

    /**
     * Sample the live connected RSSI from WifiInfo / WifiManager.
     * This is independent of scan throttling and is safe to call every second.
     */
    fun sampleLiveConnection(): ConnectedWifiInfo? {
        refreshConnectedWifi()
        return _connectedWifi.value
    }

    /**
     * Update connected Wi-Fi info from callback capabilities, WifiManager and scans.
     */
    @Suppress("DEPRECATION")
    private fun publishConnectedWifi(network: Network, capabilities: NetworkCapabilities?) {
        try {
            val linkProperties = connectivityManager.getLinkProperties(network)
            val wifiInfo = readBestWifiInfo(capabilities) ?: run {
                _connectedWifi.value = null
                return
            }

            val resolved = ConnectedNetworkIdentity.resolve(
                ssid = wifiInfo.ssid,
                bssid = wifiInfo.bssid,
                frequencyMhz = wifiInfo.frequency,
                scans = _scanResults.value
            )

            val rssi = wifiInfo.rssi
            val frequency = wifiInfo.frequency
            val matchedScan = resolved.matchedScan
                ?: ConnectedNetworkIdentity.matchScan(
                    resolved.ssid,
                    resolved.bssid,
                    frequency,
                    _scanResults.value
                )

            val channelWidth = matchedScan?.channelWidth ?: ChannelWidth.UNKNOWN
            val wifiStandard = if (wifiInfo.wifiStandard != 0) {
                WifiStandard.fromAndroidStandard(wifiInfo.wifiStandard, frequency)
            } else {
                matchedScan?.wifiStandard ?: WifiStandard.UNKNOWN
            }

            val securityType = resolveSecurityType(wifiInfo, matchedScan)

            val txLinkSpeed = wifiInfo.linkSpeed
            val rxLinkSpeed = wifiInfo.rxLinkSpeedMbps
            val maxTxSpeed = wifiInfo.maxSupportedTxLinkSpeedMbps
            val maxRxSpeed = wifiInfo.maxSupportedRxLinkSpeedMbps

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
                ssid = resolved.ssid,
                bssid = resolved.bssid,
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
        } catch (_: SecurityException) {
            _connectedWifi.value = null
        }
    }

    @Suppress("DEPRECATION")
    private fun readBestWifiInfo(capabilities: NetworkCapabilities?): WifiInfo? {
        val fromCallback = capabilities?.transportInfo as? WifiInfo
        val fromManager = try {
            wifiManager.connectionInfo
        } catch (_: SecurityException) {
            null
        }

        val candidates = listOfNotNull(fromCallback, fromManager)
        return candidates.firstOrNull { !ConnectedNetworkIdentity.isRedactedBssid(it.bssid) }
            ?: candidates.firstOrNull { !ConnectedNetworkIdentity.isRedactedSsid(it.ssid) }
            ?: candidates.firstOrNull()
    }

    private fun resolveSecurityType(wifiInfo: WifiInfo, matchedScan: WifiNetwork?): SecurityType {
        val currentSecurityType = wifiInfo.currentSecurityType
        if (currentSecurityType != WifiInfo.SECURITY_TYPE_UNKNOWN) {
            val mapped = SecurityType.fromWifiInfoSecurityType(currentSecurityType)
            if (mapped != SecurityType.UNKNOWN) return mapped
        }
        return matchedScan?.securityType ?: SecurityType.UNKNOWN
    }

    /**
     * Parse security type from capabilities string (legacy API)
     */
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
            when {
                this.frequency > 5925 -> WifiStandard.WIFI_6E
                this.channelWidth >= 3 -> WifiStandard.WIFI_5
                this.frequency > 5000 -> WifiStandard.WIFI_5
                else -> WifiStandard.WIFI_4
            }
        }

        val securityType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            SecurityType.fromAndroidSecurityType(this.securityTypes)
        } else {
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
            timestamp = this.timestamp / 1000
        )
    }
}
