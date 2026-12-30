package com.soraos.launcher.system

import android.content.Context
import com.soraos.launcher.R
import com.soraos.launcher.bridge.SoraBridge
import org.json.JSONArray
import org.json.JSONObject

class SettingsStore(private val context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): SoraSettingsData {
        // Apply the bundled Comet OS preset once (schema v2) via Rust Core importer!
        if (!prefs.getBoolean(KEY_COMET_SEEDED, false)) {
            val seeded = importBundledCometPreset()
            if (seeded != null) {
                prefs.edit().putBoolean(KEY_COMET_SEEDED, true).apply()
                return seeded
            }
        }
        val raw = prefs.getString(KEY_SETTINGS, null) ?: return SoraSettingsData()
        return SoraSettingsData.fromJsonString(raw)
    }

    fun importBundledCometPreset(): SoraSettingsData? = runCatching {
        val rawComet = context.resources.openRawResource(R.raw.comet_preset)
            .bufferedReader().use { it.readText() }
        importCometBackupJson(rawComet)
    }.getOrNull()

    fun importCometBackupJson(cometJson: String): SoraSettingsData? {
        if (!SoraBridge.isLoaded) return null
        val parsedJson = runCatching { SoraBridge.importCometBackup(cometJson) }.getOrNull() ?: return null
        if (parsedJson.isBlank() || parsedJson.contains("\"error\"")) return null
        val imported = SoraSettingsData.fromJsonString(parsedJson)
        prefs.edit().putString(KEY_SETTINGS, imported.toJsonString()).apply()
        return imported
    }

    fun save(settings: SoraSettingsData): SoraSettingsData {
        val rawJson = settings.toJsonString()
        val validatedJson = if (SoraBridge.isLoaded) {
            runCatching { SoraBridge.validateSettings(rawJson) }.getOrDefault(rawJson)
        } else {
            rawJson
        }
        val validated = SoraSettingsData.fromJsonString(validatedJson)
        prefs.edit().putString(KEY_SETTINGS, validated.toJsonString()).apply()
        return validated
    }

    fun reset(): SoraSettingsData = save(SoraSettingsData())

    fun loadWidgets(): List<WidgetPlacement> {
        val raw = prefs.getString(KEY_WIDGETS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        WidgetPlacement(
                            appWidgetId = o.getInt("id"),
                            heightDp = o.optInt("heightDp", 180).coerceIn(80, 480)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveWidgets(items: List<WidgetPlacement>) {
        val arr = JSONArray()
        items.forEach {
            arr.put(JSONObject().apply {
                put("id", it.appWidgetId)
                put("heightDp", it.heightDp)
            })
        }
        prefs.edit().putString(KEY_WIDGETS, arr.toString()).apply()
    }

    fun loadMediaWidgets(): List<MediaWidgetPlacement> {
        val raw = prefs.getString(KEY_MEDIA_WIDGETS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        MediaWidgetPlacement(
                            id = o.optString("id"),
                            type = o.optString("type"),
                            uri = o.optString("uri"),
                            heightDp = o.optInt("heightDp", 180).coerceIn(80, 480)
                        )
                    )
                }
            }.filter { it.id.isNotBlank() && it.uri.isNotBlank() }
        }.getOrDefault(emptyList())
    }

    fun saveMediaWidgets(items: List<MediaWidgetPlacement>) {
        val arr = JSONArray()
        items.forEach {
            arr.put(JSONObject().apply {
                put("id", it.id)
                put("type", it.type)
                put("uri", it.uri)
                put("heightDp", it.heightDp)
            })
        }
        prefs.edit().putString(KEY_MEDIA_WIDGETS, arr.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "sora_os_prefs"
        private const val KEY_SETTINGS = "settings_json"
        private const val KEY_WIDGETS = "widgets_json"
        private const val KEY_MEDIA_WIDGETS = "media_widgets_json"
        private const val KEY_COMET_SEEDED = "comet_preset_v2_seeded"
    }
}
