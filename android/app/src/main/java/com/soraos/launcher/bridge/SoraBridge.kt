package com.soraos.launcher.bridge

object SoraBridge {
    val isLoaded: Boolean

    init {
        isLoaded = try {
            System.loadLibrary("sora_core")
            true
        } catch (_: UnsatisfiedLinkError) {
            false
        }
    }

    external fun getCoreVersion(): String
    external fun echoGreeting(name: String): String
    external fun syncAndSortApps(appsJson: String): String
    external fun searchApps(appsJson: String, query: String, category: String): String
    external fun validateSettings(settingsJson: String): String
    external fun computeHomeLayout(appsJson: String, settingsJson: String): String
    external fun importCometBackup(backupJson: String): String

    fun safeCoreVersion(): String = if (isLoaded) {
        runCatching { getCoreVersion() }.getOrDefault("sora_core (error)")
    } else {
        "sora_core (unavailable)"
    }
}
