package cz.wifianalyzer.domain

import java.io.File

object OuiTestSupport {
    fun loadGeneratedAsset() {
        if (OuiLookup.isLoaded) return
        val candidates = listOf(
            File("src/main/assets/oui/oui.bin"),
            File("app/src/main/assets/oui/oui.bin"),
            File("../app/src/main/assets/oui/oui.bin")
        )
        val file = candidates.firstOrNull { it.exists() }
            ?: error("OUI asset not found. Run scripts/update-oui.py")
        OuiLookup.load(file.readBytes())
    }
}
