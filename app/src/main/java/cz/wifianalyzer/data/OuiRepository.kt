package cz.wifianalyzer.data

import android.content.Context
import cz.wifianalyzer.domain.OuiLookup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Loads the gzip IEEE OUI asset off the main thread.
 */
class OuiRepository(private val context: Context) {

    private val mutex = Mutex()

    suspend fun ensureLoaded() {
        if (OuiLookup.isLoaded) return
        mutex.withLock {
            if (OuiLookup.isLoaded) return
            withContext(Dispatchers.IO) {
                context.assets.open(ASSET_PATH).use { stream ->
                    OuiLookup.load(stream)
                }
            }
        }
    }

    companion object {
        const val ASSET_PATH = "oui/oui.bin"
    }
}
