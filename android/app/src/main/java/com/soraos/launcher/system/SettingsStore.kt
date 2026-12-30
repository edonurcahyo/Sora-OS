package com.soraos.launcher.system

import android.content.Context
import com.soraos.launcher.bridge.SoraBridge
import org.json.JSONArray
import org.json.JSONObject

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): SoraSettingsData {
        val raw = prefs.getString(KEY_SETTINGS, null) ?: return SoraSettingsData()
        return SoraSettingsData.fromJsonString(raw)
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

    companion object {
        private const val PREFS_NAME = "sora_os_prefs"
        private const val KEY_SETTINGS = "settings_json"
        private const val KEY_WIDGETS = "widgets_json"
    }
}
