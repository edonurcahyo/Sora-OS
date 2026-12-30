package com.soraos.launcher.system

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.LruCache
import com.soraos.launcher.bridge.SoraBridge
import com.soraos.launcher.theme.SoraTheme
import org.xmlpull.v1.XmlPullParser

data class IconPackInfo(val packageName: String, val label: String)

class AppRepository(private val context: Context) {
    private val pm: PackageManager = context.packageManager

    // Memory-tuned LRU icon cache (~10% max heap, safe for Realme C25s).
    private val cacheBytes = ((Runtime.getRuntime().maxMemory() / 1024L).toInt() / 10).coerceIn(4096, 16384)
    private val iconCache = object : LruCache<String, Bitmap>(cacheBytes) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

    private var activeIconPack: String = ""
    private var iconPackMap: Map<String, String> = emptyMap()

    fun discoverApps(settings: SoraSettingsData): List<AppItem> {
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }

        val myPkg = context.packageName
        val favSet = settings.favoritePackages.toSet()
        val hiddenSet = settings.hiddenPackages.toSet()

        val rawList = resolveInfos.mapNotNull { ri ->
            val ai = ri.activityInfo ?: return@mapNotNull null
            if (ai.packageName == myPkg) return@mapNotNull null
            val label = ri.loadLabel(pm).toString().trim()
            if (label.isEmpty()) return@mapNotNull null
            val appInfo = ai.applicationInfo
            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0

            AppItem(
                packageName = ai.packageName,
                activityName = ai.name,
                label = label,
                category = androidCategoryName(appInfo),
                isSystem = isSystem,
                isFavorite = favSet.contains(ai.packageName),
                isHidden = hiddenSet.contains(ai.packageName),
                installTimeMs = 0L
            )
        }.distinctBy { "${it.packageName}/${it.label.lowercase()}" }

        if (SoraBridge.isLoaded) {
            val jsonOut = runCatching {
                SoraBridge.syncAndSortApps(AppItem.listToJsonString(rawList))
            }.getOrNull()
            if (!jsonOut.isNullOrBlank()) {
                val parsed = AppItem.listFromJsonString(jsonOut)
                if (parsed.isNotEmpty() || rawList.isEmpty()) return parsed
            }
        }
        return rawList.sortedBy { it.label.lowercase() }
    }

    private fun androidCategoryName(info: ApplicationInfo): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            return when (info.category) {
                ApplicationInfo.CATEGORY_GAME -> "Games"
                ApplicationInfo.CATEGORY_AUDIO, ApplicationInfo.CATEGORY_VIDEO, ApplicationInfo.CATEGORY_IMAGE -> "Media"
                ApplicationInfo.CATEGORY_SOCIAL -> "Social"
                ApplicationInfo.CATEGORY_PRODUCTIVITY -> "Productivity"
                else -> "Other"
            }
        }
        return "Other"
    }

    fun computeLayout(apps: List<AppItem>, settings: SoraSettingsData): HomeLayoutData {
        if (SoraBridge.isLoaded) {
            val raw = runCatching {
                SoraBridge.computeHomeLayout(
                    AppItem.listToJsonString(apps),
                    settings.toJsonString()
                )
            }.getOrNull()
            val parsed = raw?.let { HomeLayoutData.fromJsonString(it) }
            if (parsed != null) return parsed
        }
        val visible = apps.filter { !it.isHidden }
        val dock = visible.take(settings.dockSize)
        val rest = visible.drop(settings.dockSize)
        val cap = (settings.gridColumns * settings.gridRows).coerceAtLeast(8)
        val pages = if (rest.isEmpty()) {
            listOf(emptyList())
        } else {
            rest.chunked(cap).map { chunk -> chunk.map { HomeEntryData.App(it) } }
        }
        return HomeLayoutData(dock, pages)
    }

    fun search(apps: List<AppItem>, query: String, category: String): List<SearchHit> {
        if (SoraBridge.isLoaded) {
            val raw = runCatching {
                SoraBridge.searchApps(AppItem.listToJsonString(apps), query, category)
            }.getOrNull()
            if (!raw.isNullOrBlank() && raw.trimStart().startsWith("[")) {
                return SearchHit.listFromJsonString(raw)
            }
        }
        val q = query.trim().lowercase()
        return apps
            .filter { !it.isHidden }
            .filter {
                category.equals("All", true) ||
                    (category.equals("Favorites", true) && it.isFavorite) ||
                    it.category.equals(category, true)
            }
            .filter { q.isEmpty() || it.label.lowercase().contains(q) }
            .map {
                val idx = if (q.isEmpty()) -1 else it.label.lowercase().indexOf(q)
                val ranges = if (idx >= 0) listOf(idx until (idx + q.length)) else emptyList()
                SearchHit(it.packageName, it.activityName, it.label, it.category, 0, ranges)
            }
    }

    fun clearIconCache() {
        iconCache.evictAll()
    }

    fun prepareIconPack(iconPackPackage: String) {
        if (iconPackPackage == activeIconPack) return
        activeIconPack = iconPackPackage
        clearIconCache()
        iconPackMap = if (iconPackPackage.isBlank()) {
            emptyMap()
        } else {
            loadAppFilter(iconPackPackage)
        }
    }

    fun discoverIconPacks(): List<IconPackInfo> {
        val actions = listOf("org.adw.launcher.THEMES", "com.novalauncher.THEME")
        val seen = LinkedHashMap<String, IconPackInfo>()
        actions.forEach { act ->
            val list = runCatching {
                pm.queryIntentActivities(Intent(act), 0)
            }.getOrDefault(emptyList())
            list.forEach { ri ->
                val pkg = ri.activityInfo?.packageName
                if (pkg != null && !seen.containsKey(pkg)) {
                    seen[pkg] = IconPackInfo(pkg, ri.loadLabel(pm).toString())
                }
            }
        }
        return seen.values.sortedBy { it.label.lowercase() }
    }

    private fun loadAppFilter(packPkg: String): Map<String, String> = runCatching {
        val res = pm.getResourcesForApplication(packPkg)
        val map = HashMap<String, String>()
        val xmlId = res.getIdentifier("appfilter", "xml", packPkg)
        val parser: XmlPullParser = if (xmlId != 0) {
            res.getXml(xmlId)
        } else {
            return@runCatching emptyMap()
        }
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && parser.name == "item") {
                val comp = parser.getAttributeValue(null, "component")
                val draw = parser.getAttributeValue(null, "drawable")
                if (!comp.isNullOrBlank() && !draw.isNullOrBlank()) {
                    map[comp] = draw
                }
            }
            event = parser.next()
        }
        map
    }.getOrDefault(emptyMap())

    fun loadIcon(app: AppItem, sizePx: Int, shape: String, cornerPct: Int = 26): Bitmap? {
        val key = "${app.uniqueKey}@${sizePx}_${shape}_${cornerPct}_$activeIconPack"
        iconCache.get(key)?.let { return it }

        val drawable = runCatching {
            val compKey = "ComponentInfo{${app.packageName}/${app.activityName}}"
            val packDrawableName = iconPackMap[compKey]
            if (activeIconPack.isNotBlank() && !packDrawableName.isNullOrBlank()) {
                val res = pm.getResourcesForApplication(activeIconPack)
                val resId = res.getIdentifier(packDrawableName, "drawable", activeIconPack)
                if (resId != 0) res.getDrawable(resId, null) else null
            } else {
                null
            } ?: pm.getActivityIcon(ComponentName(app.packageName, app.activityName))
        }.getOrElse {
            runCatching { pm.getApplicationIcon(app.packageName) }.getOrNull()
        } ?: return null

        val bmp = SoraTheme.renderMaskedIcon(drawable, sizePx, shape, cornerPct)
        iconCache.put(key, bmp)
        return bmp
    }

    fun launchApp(app: AppItem): Boolean = runCatching {
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
            component = ComponentName(app.packageName, app.activityName)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
        }
        context.startActivity(intent)
        true
    }.getOrDefault(false)

    fun openAppInfo(packageName: String) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.parse("package:$packageName")
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
            )
        }
    }

    fun uninstallApp(packageName: String) {
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_DELETE).apply {
                    data = Uri.parse("package:$packageName")
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
            )
        }
    }

    fun registerPackageReceiver(onChanged: () -> Unit): BroadcastReceiver {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                clearIconCache()
                onChanged()
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            context.registerReceiver(receiver, filter)
        }
        return receiver
    }
}
