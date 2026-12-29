package cz.wifianalyzer.ui.history

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cz.wifianalyzer.R
import cz.wifianalyzer.data.history.MeasurementSession
import cz.wifianalyzer.data.history.SessionType
import cz.wifianalyzer.domain.HistoryComparison
import cz.wifianalyzer.ui.WifiAnalyzerViewModel
import cz.wifianalyzer.ui.components.WifiNetworkItem
import cz.wifianalyzer.ui.components.displaySsid
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    viewModel: WifiAnalyzerViewModel,
    onBack: () -> Unit,
    onOpenSession: (Long) -> Unit,
    onCompare: (Long, Long) -> Unit
) {
    val sessions by viewModel.historySessions.collectAsState()
    val prefs by viewModel.persistedPreferences.collectAsState()
    var selected by remember { mutableStateOf(setOf<Long>()) }
    var showExport by remember { mutableStateOf(false) }
    var pendingExport by remember { mutableStateOf<Pair<String, String>?>(null) }
    val scope = rememberCoroutineScope()

    val createDocument = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        val payload = pendingExport
        if (uri != null && payload != null) viewModel.writeExport(uri, payload.first)
        pendingExport = null
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.history_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                actions = {
                    IconButton(onClick = { showExport = true }) {
                        Icon(Icons.Default.Share, contentDescription = stringResource(R.string.history_export))
                    }
                    DropdownMenu(expanded = showExport, onDismissRequest = { showExport = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.export_csv)) },
                            onClick = {
                                scope.launch {
                                    pendingExport = viewModel.exportHistoryCsv() to "text/csv"
                                    createDocument.launch("wifi-history.csv")
                                }
                                showExport = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.export_json)) },
                            onClick = {
                                scope.launch {
                                    pendingExport = viewModel.exportHistoryJson() to "application/json"
                                    createDocument.launch("wifi-history.json")
                                }
                                showExport = false
                            }
                        )
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(R.string.history_retention), style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(7, 30, 90).forEach { days ->
                        FilterChip(
                            selected = prefs.historyRetentionDays == days,
                            onClick = { viewModel.setHistoryRetentionDays(days) },
                            label = { Text(stringResource(R.string.history_retention_days, days)) }
                        )
                    }
                }
            }

            if (selected.size == 2) {
                val ids = selected.toList()
                Button(
                    onClick = { onCompare(ids[0], ids[1]) },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                ) {
                    Text(stringResource(R.string.history_compare))
                }
            } else {
                Text(
                    text = stringResource(R.string.history_compare_pick),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (sessions.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
                        Text(stringResource(R.string.history_empty), style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            stringResource(R.string.history_empty_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(sessions, key = { it.id }) { session ->
                        HistorySessionCard(
                            session = session,
                            selected = session.id in selected,
                            onToggleSelect = {
                                selected = if (session.id in selected) {
                                    selected - session.id
                                } else if (selected.size < 2) {
                                    selected + session.id
                                } else {
                                    setOf(session.id)
                                }
                            },
                            onOpen = { onOpenSession(session.id) },
                            onDelete = { viewModel.deleteSession(session.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HistorySessionCard(
    session: MeasurementSession,
    selected: Boolean,
    onToggleSelect: () -> Unit,
    onOpen: () -> Unit,
    onDelete: () -> Unit
) {
    val formatter = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(checked = selected, onCheckedChange = { onToggleSelect() })
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = session.label ?: stringResource(R.string.unlabeled),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = formatter.format(Date(session.timestampMs)) + " · " + sessionTypeLabel(session.type),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val ssid = session.connectedSsid
                if (!ssid.isNullOrBlank()) {
                    Text(
                        text = displaySsid(ssid) + (session.connectedRssi?.let { " · " + stringResource(R.string.rssi_dbm, it) } ?: ""),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.history_delete))
            }
        }
    }
}

@Composable
private fun sessionTypeLabel(type: String): String = stringResource(
    when (type) {
        SessionType.RECORDING -> R.string.history_type_recording
        SessionType.QUALITY -> R.string.history_type_quality
        else -> R.string.history_type_snapshot
    }
)


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryDetailScreen(
    viewModel: WifiAnalyzerViewModel,
    sessionId: Long,
    onBack: () -> Unit
) {
    var session by remember { mutableStateOf<MeasurementSession?>(null) }
    LaunchedEffect(sessionId) {
        session = viewModel.loadSession(sessionId)
    }
    val current = session
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.history_detail)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                }
            )
        }
    ) { padding ->
        if (current == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Text(
                        text = current.label ?: stringResource(R.string.unlabeled),
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(sessionTypeLabel(current.type), style = MaterialTheme.typography.bodyMedium)
                    current.connectedSsid?.let {
                        Text(displaySsid(it), style = MaterialTheme.typography.titleMedium)
                    }
                    current.connectedRssi?.let {
                        Text("${stringResource(R.string.current)}: ${stringResource(R.string.rssi_dbm, it)}")
                    }
                    current.connectedChannel?.let {
                        Text("${stringResource(R.string.channel_label)}: $it")
                    }
                    if (current.rssiSamples.isNotEmpty()) {
                        Text(stringResource(R.string.history_samples, current.rssiSamples.size))
                    }
                    current.qualityJson?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall)
                    }
                }
                items(current.networks, key = { it.bssid }) { network ->
                    WifiNetworkItem(
                        network = network,
                        isConnected = current.connectedBssid.equals(network.bssid, ignoreCase = true)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryCompareScreen(
    viewModel: WifiAnalyzerViewModel,
    firstId: Long,
    secondId: Long,
    onBack: () -> Unit
) {
    var comparison by remember { mutableStateOf<cz.wifianalyzer.domain.SessionComparison?>(null) }
    LaunchedEffect(firstId, secondId) {
        val first = viewModel.loadSession(firstId)
        val second = viewModel.loadSession(secondId)
        if (first != null && second != null) {
            val ordered = listOf(first, second).sortedBy { it.timestampMs }
            comparison = HistoryComparison.compare(
                ordered[0].toComparisonInput(),
                ordered[1].toComparisonInput()
            )
        }
    }
    val result = comparison
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.history_compare_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                }
            )
        }
    ) { padding ->
        if (result == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CompareSessionBlock(stringResource(R.string.history_before), result.before.label, result.before.connectedSsid, result.before.connectedRssi, result.before.connectedChannel)
                CompareSessionBlock(stringResource(R.string.history_after), result.after.label, result.after.connectedSsid, result.after.connectedRssi, result.after.connectedChannel)
                result.rssiDeltaDbm?.let {
                    Text(stringResource(R.string.history_rssi_delta, it), style = MaterialTheme.typography.titleMedium)
                }
                if (result.before.connectedChannel != null && result.after.connectedChannel != null) {
                    Text(
                        if (result.channelChanged) {
                            stringResource(
                                R.string.history_channel_changed,
                                result.before.connectedChannel,
                                result.after.connectedChannel
                            )
                        } else {
                            stringResource(R.string.history_channel_same, result.before.connectedChannel)
                        }
                    )
                }
                Text(
                    stringResource(
                        R.string.history_cochannel,
                        result.beforeCoChannelCount,
                        result.afterCoChannelCount
                    )
                )
            }
        }
    }
}

@Composable
private fun CompareSessionBlock(
    title: String,
    label: String?,
    ssid: String?,
    rssi: Int?,
    channel: Int?
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text(label ?: stringResource(R.string.unlabeled), style = MaterialTheme.typography.titleMedium)
            ssid?.let { Text(displaySsid(it)) }
            rssi?.let { Text(stringResource(R.string.rssi_dbm, it)) }
            channel?.let { Text("${stringResource(R.string.channel_label)} $it") }
        }
    }
}
