package cz.wifianalyzer.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import cz.wifianalyzer.domain.NetworkFilterCriteria
import cz.wifianalyzer.domain.NetworkSortOption
import cz.wifianalyzer.domain.SecurityType
import cz.wifianalyzer.domain.WifiBand
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "wifi_analyzer_prefs")

data class PersistedUiPreferences(
    val band: WifiBand? = null,
    val securityTypes: Set<SecurityType> = emptySet(),
    val minRssiDbm: Int = NetworkFilterCriteria.MIN_RSSI_DBM,
    val sortOption: NetworkSortOption = NetworkSortOption.SIGNAL_STRENGTH,
    val groupBySsid: Boolean = false,
    val historyRetentionDays: Int = DEFAULT_RETENTION_DAYS,
    val customPingHost: String = DEFAULT_PING_HOST
) {
    companion object {
        const val DEFAULT_RETENTION_DAYS = 30
        const val DEFAULT_PING_HOST = "example.com"
    }
}

class UserPreferences(private val context: Context) {

    val preferences: Flow<PersistedUiPreferences> = context.dataStore.data.map { prefs ->
        PersistedUiPreferences(
            band = prefs[BAND]?.let { runCatching { WifiBand.valueOf(it) }.getOrNull() },
            securityTypes = prefs[SECURITY].orEmpty().mapNotNull {
                runCatching { SecurityType.valueOf(it) }.getOrNull()
            }.toSet(),
            minRssiDbm = prefs[MIN_RSSI] ?: NetworkFilterCriteria.MIN_RSSI_DBM,
            sortOption = prefs[SORT]?.let {
                runCatching { NetworkSortOption.valueOf(it) }.getOrNull()
            } ?: NetworkSortOption.SIGNAL_STRENGTH,
            groupBySsid = prefs[GROUP_BY_SSID] ?: false,
            historyRetentionDays = prefs[RETENTION_DAYS] ?: PersistedUiPreferences.DEFAULT_RETENTION_DAYS,
            customPingHost = prefs[PING_HOST] ?: PersistedUiPreferences.DEFAULT_PING_HOST
        )
    }

    suspend fun setBand(band: WifiBand?) {
        context.dataStore.edit { prefs ->
            if (band == null) prefs.remove(BAND) else prefs[BAND] = band.name
        }
    }

    suspend fun setSecurityTypes(types: Set<SecurityType>) {
        context.dataStore.edit { prefs ->
            prefs[SECURITY] = types.map { it.name }.toSet()
        }
    }

    suspend fun setMinRssi(minRssiDbm: Int) {
        context.dataStore.edit { prefs ->
            prefs[MIN_RSSI] = minRssiDbm
        }
    }

    suspend fun setSortOption(option: NetworkSortOption) {
        context.dataStore.edit { prefs ->
            prefs[SORT] = option.name
        }
    }

    suspend fun setGroupBySsid(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[GROUP_BY_SSID] = enabled
        }
    }

    suspend fun setHistoryRetentionDays(days: Int) {
        context.dataStore.edit { prefs ->
            prefs[RETENTION_DAYS] = days
        }
    }

    suspend fun setCustomPingHost(host: String) {
        context.dataStore.edit { prefs ->
            prefs[PING_HOST] = host
        }
    }

    companion object {
        private val BAND = stringPreferencesKey("band_filter")
        private val SECURITY = stringSetPreferencesKey("security_filters")
        private val MIN_RSSI = intPreferencesKey("min_rssi_dbm")
        private val SORT = stringPreferencesKey("sort_option")
        private val GROUP_BY_SSID = booleanPreferencesKey("group_by_ssid")
        private val RETENTION_DAYS = intPreferencesKey("history_retention_days")
        private val PING_HOST = stringPreferencesKey("custom_ping_host")
    }
}
