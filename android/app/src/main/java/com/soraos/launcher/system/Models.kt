package com.soraos.launcher.system

import org.json.JSONArray
import org.json.JSONObject

data class AppItem(
    val packageName: String,
    val activityName: String,
    val label: String,
    val category: String = "",
    val isSystem: Boolean = false,
    val isFavorite: Boolean = false,
    val isHidden: Boolean = false,
    val installTimeMs: Long = 0L
) {
    val uniqueKey: String get() = "$packageName/$activityName"

    fun toJson(): JSONObject = JSONObject().apply {
        put("packageName", packageName)
        put("activityName", activityName)
        put("label", label)
        put("category", category)
        put("isSystem", isSystem)
        put("isFavorite", isFavorite)
        put("isHidden", isHidden)
        put("installTimeMs", installTimeMs)
    }

    companion object {
        fun fromJson(obj: JSONObject): AppItem = AppItem(
            packageName = obj.optString("packageName"),
            activityName = obj.optString("activityName"),
            label = obj.optString("label"),
            category = obj.optString("category"),
            isSystem = obj.optBoolean("isSystem", false),
            isFavorite = obj.optBoolean("isFavorite", false),
            isHidden = obj.optBoolean("isHidden", false),
            installTimeMs = obj.optLong("installTimeMs", 0L)
        )

        fun listToJsonString(items: List<AppItem>): String {
            val arr = JSONArray()
            items.forEach { arr.put(it.toJson()) }
            return arr.toString()
        }

        fun listFromJsonString(raw: String): List<AppItem> {
            if (raw.isBlank() || !raw.trimStart().startsWith("[")) return emptyList()
            val arr = JSONArray(raw)
            return buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    add(fromJson(arr.getJSONObject(i)))
                }
            }
        }
    }
}

data class SearchHit(
    val packageName: String,
    val activityName: String,
    val label: String,
    val category: String,
    val score: Int,
    val matchRanges: List<IntRange>
) {
    companion object {
        fun listFromJsonString(raw: String): List<SearchHit> {
            if (raw.isBlank() || !raw.trimStart().startsWith("[")) return emptyList()
            val arr = JSONArray(raw)
            return buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val rangesArr = obj.optJSONArray("matchRanges")
                    val ranges = buildList {
                        if (rangesArr != null) {
                            for (j in 0 until rangesArr.length()) {
                                val pair = rangesArr.getJSONArray(j)
                                add(pair.getInt(0) until pair.getInt(1))
                            }
                        }
                    }
                    add(
                        SearchHit(
                            packageName = obj.optString("packageName"),
                            activityName = obj.optString("activityName"),
                            label = obj.optString("label"),
                            category = obj.optString("category"),
                            score = obj.optInt("score", 0),
                            matchRanges = ranges
                        )
                    )
                }
            }
        }
    }
}

data class SoraSettingsData(
    val themeMode: String = "dark",
    val iconShape: String = "squircle",
    val iconSizeDp: Int = 56,
    val gridColumns: Int = 4,
    val gridRows: Int = 5,
    val dockSize: Int = 4,
    val showLabels: Boolean = true,
    val blurEnabled: Boolean = true,
    val animationScale: Float = 1.0f,
    val swipeDownAction: String = "search",
    val iconPackPackage: String = "",
    val dockPackages: List<String> = emptyList(),
    val favoritePackages: List<String> = emptyList(),
    val hiddenPackages: List<String> = emptyList()
) {
    fun toJsonString(): String = JSONObject().apply {
        put("themeMode", themeMode)
        put("iconShape", iconShape)
        put("iconSizeDp", iconSizeDp)
        put("gridColumns", gridColumns)
        put("gridRows", gridRows)
        put("dockSize", dockSize)
        put("showLabels", showLabels)
        put("blurEnabled", blurEnabled)
        put("animationScale", animationScale.toDouble())
        put("swipeDownAction", swipeDownAction)
        put("iconPackPackage", iconPackPackage)
        put("dockPackages", JSONArray(dockPackages))
        put("favoritePackages", JSONArray(favoritePackages))
        put("hiddenPackages", JSONArray(hiddenPackages))
    }.toString()

    companion object {
        private fun readStringList(obj: JSONObject, key: String): List<String> {
            val arr = obj.optJSONArray(key) ?: return emptyList()
            return buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val v = arr.optString(i).trim()
                    if (v.isNotEmpty()) add(v)
                }
            }
        }

        fun fromJsonString(raw: String): SoraSettingsData = runCatching {
            val o = JSONObject(raw)
            SoraSettingsData(
                themeMode = o.optString("themeMode", "dark"),
                iconShape = o.optString("iconShape", "squircle"),
                iconSizeDp = o.optInt("iconSizeDp", 56).coerceIn(44, 68),
                gridColumns = o.optInt("gridColumns", 4).coerceIn(3, 6),
                gridRows = o.optInt("gridRows", 5).coerceIn(4, 6),
                dockSize = o.optInt("dockSize", 4).coerceIn(4, 5),
                showLabels = o.optBoolean("showLabels", true),
                blurEnabled = o.optBoolean("blurEnabled", true),
                animationScale = o.optDouble("animationScale", 1.0).toFloat().coerceIn(0f, 2f),
                swipeDownAction = o.optString("swipeDownAction", "search"),
                iconPackPackage = o.optString("iconPackPackage", ""),
                dockPackages = readStringList(o, "dockPackages"),
                favoritePackages = readStringList(o, "favoritePackages"),
                hiddenPackages = readStringList(o, "hiddenPackages")
            )
        }.getOrDefault(SoraSettingsData())
    }
}

data class HomeLayoutData(
    val dock: List<AppItem>,
    val pages: List<List<AppItem>>
) {
    companion object {
        fun fromJsonString(raw: String): HomeLayoutData? = runCatching {
            val o = JSONObject(raw)
            if (o.has("error")) return null
            val dockArr = o.optJSONArray("dock") ?: JSONArray()
            val dock = buildList(dockArr.length()) {
                for (i in 0 until dockArr.length()) add(AppItem.fromJson(dockArr.getJSONObject(i)))
            }
            val pagesArr = o.optJSONArray("pages") ?: JSONArray()
            val pages = buildList(pagesArr.length()) {
                for (p in 0 until pagesArr.length()) {
                    val pArr = pagesArr.getJSONArray(p)
                    add(buildList(pArr.length()) {
                        for (i in 0 until pArr.length()) add(AppItem.fromJson(pArr.getJSONObject(i)))
                    })
                }
            }
            HomeLayoutData(dock, pages.ifEmpty { listOf(emptyList()) })
        }.getOrNull()
    }
}

data class WidgetPlacement(
    val appWidgetId: Int,
    val heightDp: Int = 180
)
