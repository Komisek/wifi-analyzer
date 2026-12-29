package cz.wifianalyzer

import android.app.Application
import cz.wifianalyzer.data.OuiRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class WifiAnalyzerApplication : Application() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        scope.launch {
            runCatching { OuiRepository(this@WifiAnalyzerApplication).ensureLoaded() }
        }
    }
}
