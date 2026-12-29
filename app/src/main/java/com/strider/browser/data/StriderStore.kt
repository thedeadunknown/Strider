package com.strider.browser.data

import android.content.Context
import com.strider.browser.model.Bookmark
import com.strider.browser.model.BrowserSettings
import com.strider.browser.model.CornerStyle
import com.strider.browser.model.DefaultShortcuts
import com.strider.browser.model.DownloadItem
import com.strider.browser.model.DownloadStatus
import com.strider.browser.model.HistoryItem
import com.strider.browser.model.ScriptType
import com.strider.browser.model.SearchEngine
import com.strider.browser.model.Shortcut
import com.strider.browser.model.TabState
import com.strider.browser.model.ThemeMode
import com.strider.browser.model.ToolbarPosition
import com.strider.browser.model.UserAgentPreset
import com.strider.browser.model.UserScript
import org.json.JSONArray
import org.json.JSONObject

class StriderStore(context: Context) {
    private val prefs = context.getSharedPreferences("strider_prefs", Context.MODE_PRIVATE)

    fun loadSettings(): BrowserSettings {
        val raw = prefs.getString(KEY_SETTINGS, null) ?: return BrowserSettings()
        return runCatching { parseSettings(JSONObject(raw)) }.getOrDefault(BrowserSettings())
    }

    fun saveSettings(settings: BrowserSettings) {
        prefs.edit().putString(KEY_SETTINGS, settingsToJson(settings).toString()).apply()
    }

    fun loadBookmarks(): List<Bookmark> {
        val raw = prefs.getString(KEY_BOOKMARKS, null) ?: return emptyList()
        return runCatching { parseBookmarks(JSONArray(raw)) }.getOrDefault(emptyList())
    }

    fun saveBookmarks(items: List<Bookmark>) {
        prefs.edit().putString(KEY_BOOKMARKS, bookmarksToJson(items).toString()).apply()
    }

    fun loadHistory(): List<HistoryItem> {
        val raw = prefs.getString(KEY_HISTORY, null) ?: return emptyList()
        return runCatching { parseHistory(JSONArray(raw)) }.getOrDefault(emptyList())
    }

    fun saveHistory(items: List<HistoryItem>) {
        prefs.edit().putString(KEY_HISTORY, historyToJson(items.take(MAX_HISTORY)).toString()).apply()
    }

    fun loadShortcuts(): List<Shortcut> {
        val raw = prefs.getString(KEY_SHORTCUTS, null) ?: return DefaultShortcuts
        return runCatching {
            val arr = JSONArray(raw)
            if (arr.length() == 0) emptyList() else parseShortcuts(arr)
        }.getOrDefault(DefaultShortcuts)
    }

    fun saveShortcuts(items: List<Shortcut>) {
        prefs.edit().putString(KEY_SHORTCUTS, shortcutsToJson(items).toString()).apply()
    }

    fun loadScripts(): List<UserScript> {
        val raw = prefs.getString(KEY_SCRIPTS, null) ?: return emptyList()
        return runCatching { parseScripts(JSONArray(raw)) }.getOrDefault(emptyList())
    }

    fun saveScripts(items: List<UserScript>) {
        prefs.edit().putString(KEY_SCRIPTS, scriptsToJson(items).toString()).apply()
    }

    fun loadDownloads(): List<DownloadItem> {
        val raw = prefs.getString(KEY_DOWNLOADS, null) ?: return emptyList()
        return runCatching { parseDownloads(JSONArray(raw)) }.getOrDefault(emptyList())
    }

    fun saveDownloads(items: List<DownloadItem>) {
        prefs.edit().putString(KEY_DOWNLOADS, downloadsToJson(items.take(MAX_DOWNLOADS)).toString()).apply()
    }

    data class SavedTabs(
        val tabs: List<TabState>,
        val activeTabId: String,
    )

    fun saveOpenTabs(tabs: List<TabState>, activeTabId: String) {
        val publicTabs = tabs.filterNot { it.isIncognito }
        if (publicTabs.isEmpty()) {
            prefs.edit().remove(KEY_SAVED_TABS).apply()
            return
        }
        val safeActive = if (publicTabs.any { it.id == activeTabId }) activeTabId else publicTabs.last().id
        val arr = JSONArray().apply {
            publicTabs.forEach { t ->
                put(
                    JSONObject().apply {
                        put("id", t.id)
                        put("url", t.url)
                        put("title", t.title)
                        put("desktopMode", t.desktopMode)
                    },
                )
            }
        }
        val root = JSONObject().apply {
            put("activeTabId", safeActive)
            put("tabs", arr)
        }
        prefs.edit().putString(KEY_SAVED_TABS, root.toString()).apply()
    }

    fun loadOpenTabs(): SavedTabs? {
        val raw = prefs.getString(KEY_SAVED_TABS, null) ?: return null
        return runCatching {
            val root = JSONObject(raw)
            val arr = root.optJSONArray("tabs") ?: return null
            val restored = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id").ifBlank { java.util.UUID.randomUUID().toString() }
                    val url = o.optString("url")
                    val title = o.optString("title").ifBlank { if (url.isBlank()) "New tab" else url }
                    add(
                        TabState(
                            id = id,
                            url = url,
                            title = title,
                            isIncognito = false,
                            desktopMode = o.optBoolean("desktopMode", false),
                        ),
                    )
                }
            }
            if (restored.isEmpty()) return null
            val savedActive = root.optString("activeTabId")
            val activeId = if (restored.any { it.id == savedActive }) savedActive else restored.last().id
            SavedTabs(tabs = restored, activeTabId = activeId)
        }.getOrNull()
    }

    fun clearSavedTabs() {
        prefs.edit().remove(KEY_SAVED_TABS).apply()
    }

    fun exportBackup(
        settings: BrowserSettings,
        bookmarks: List<Bookmark>,
        shortcuts: List<Shortcut>,
        scripts: List<UserScript>,
    ): String {
        val root = JSONObject()
        root.put("version", 1)
        root.put("settings", settingsToJson(settings))
        root.put("bookmarks", bookmarksToJson(bookmarks))
        root.put("shortcuts", shortcutsToJson(shortcuts))
        root.put("scripts", scriptsToJson(scripts))
        return root.toString(2)
    }

    data class BackupData(
        val settings: BrowserSettings?,
        val bookmarks: List<Bookmark>?,
        val shortcuts: List<Shortcut>?,
        val scripts: List<UserScript>?,
    )

    fun importBackup(json: String): BackupData {
        val root = JSONObject(json)
        return BackupData(
            settings = root.optJSONObject("settings")?.let(::parseSettings),
            bookmarks = root.optJSONArray("bookmarks")?.let(::parseBookmarks),
            shortcuts = root.optJSONArray("shortcuts")?.let(::parseShortcuts),
            scripts = root.optJSONArray("scripts")?.let(::parseScripts),
        )
    }

    private fun settingsToJson(s: BrowserSettings): JSONObject = JSONObject().apply {
        put("themeMode", s.themeMode.name)
        put("monetEnabled", s.monetEnabled)
        put("keyColor", s.keyColor)
        put("pureBlack", s.pureBlack)
        put("blurEnabled", s.blurEnabled)
        put("blurIntensity", s.blurIntensity)
        put("statusBarBlur", s.statusBarBlur)
        put("liquidGlassEnabled", s.liquidGlassEnabled)
        put("floatingBottomBar", s.floatingBottomBar)
        put("cornerStyle", s.cornerStyle.name)
        put("toolbarPosition", s.toolbarPosition.name)
        put("autoHideBars", s.autoHideBars)
        put("tinySearchBar", s.tinySearchBar)
        put("showHomepageSearchBar", s.showHomepageSearchBar)
        put("searchEngine", s.searchEngine.name)
        put("customSearchUrl", s.customSearchUrl)
        put("customHomepage", s.customHomepage)
        put("downloadFolderUri", s.downloadFolderUri)
        put("downloadFolderLabel", s.downloadFolderLabel)
        put("restoreTabsOnRestart", s.restoreTabsOnRestart)
        put("predictiveGestures", s.predictiveGestures)
        put("userAgentPreset", s.userAgentPreset.name)
        put("customUserAgent", s.customUserAgent)
        put("adBlockEnabled", s.adBlockEnabled)
        put("blockPopups", s.blockPopups)
        put("javascriptEnabled", s.javascriptEnabled)
        put("loadImages", s.loadImages)
        put("acceptCookies", s.acceptCookies)
        put("thirdPartyCookies", s.thirdPartyCookies)
        put("doNotTrack", s.doNotTrack)
        put("forceDarkWeb", s.forceDarkWeb)
        put("clearOnExit", s.clearOnExit)
        put("pullToRefresh", s.pullToRefresh)
        put("totalAdsBlocked", s.totalAdsBlocked)
        put("allowlistedHosts", JSONArray(s.allowlistedHosts.toList()))
        put("customBlockHosts", JSONArray(s.customBlockHosts.toList()))
    }

    private fun parseSettings(o: JSONObject): BrowserSettings = BrowserSettings(
        themeMode = o.optString("themeMode").toEnum(ThemeMode.DARK),
        monetEnabled = o.optBoolean("monetEnabled", false),
        keyColor = o.optInt("keyColor", 0),
        pureBlack = o.optBoolean("pureBlack", false),
        blurEnabled = o.optBoolean("blurEnabled", true),
        blurIntensity = o.optInt("blurIntensity", 7).coerceIn(2, 20),
        statusBarBlur = o.optBoolean("statusBarBlur", true),
        liquidGlassEnabled = o.optBoolean("liquidGlassEnabled", true),
        floatingBottomBar = o.optBoolean("floatingBottomBar", false),
        cornerStyle = o.optString("cornerStyle").toEnum(CornerStyle.SQUIRCLE),
        toolbarPosition = o.optString("toolbarPosition").toEnum(ToolbarPosition.BOTTOM),
        autoHideBars = o.optBoolean("autoHideBars", false),
        tinySearchBar = o.optBoolean("tinySearchBar", false),
        showHomepageSearchBar = o.optBoolean("showHomepageSearchBar", true),
        searchEngine = o.optString("searchEngine").toEnum(SearchEngine.DUCKDUCKGO),
        customSearchUrl = o.optString("customSearchUrl", "https://duckduckgo.com/?q=%s"),
        customHomepage = o.optString("customHomepage", ""),
        downloadFolderUri = o.optString("downloadFolderUri", ""),
        downloadFolderLabel = o.optString("downloadFolderLabel", "Downloads"),
        restoreTabsOnRestart = o.optBoolean("restoreTabsOnRestart", true),
        predictiveGestures = o.optBoolean("predictiveGestures", true),
        userAgentPreset = o.optString("userAgentPreset").toEnum(UserAgentPreset.DEFAULT),
        customUserAgent = o.optString("customUserAgent", ""),
        adBlockEnabled = o.optBoolean("adBlockEnabled", true),
        blockPopups = o.optBoolean("blockPopups", true),
        javascriptEnabled = o.optBoolean("javascriptEnabled", true),
        loadImages = o.optBoolean("loadImages", true),
        acceptCookies = o.optBoolean("acceptCookies", true),
        thirdPartyCookies = o.optBoolean("thirdPartyCookies", false),
        doNotTrack = o.optBoolean("doNotTrack", true),
        forceDarkWeb = o.optBoolean("forceDarkWeb", false),
        clearOnExit = o.optBoolean("clearOnExit", false),
        pullToRefresh = o.optBoolean("pullToRefresh", true),
        totalAdsBlocked = o.optLong("totalAdsBlocked", 0L),
        allowlistedHosts = o.optJSONArray("allowlistedHosts").toStringSet(),
        customBlockHosts = o.optJSONArray("customBlockHosts").toStringSet(),
    )

    private fun bookmarksToJson(items: List<Bookmark>): JSONArray = JSONArray().apply {
        items.forEach { b ->
            put(
                JSONObject().apply {
                    put("id", b.id)
                    put("title", b.title)
                    put("url", b.url)
                    put("createdAt", b.createdAt)
                },
            )
        }
    }

    private fun parseBookmarks(arr: JSONArray): List<Bookmark> = buildList {
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val url = o.optString("url")
            if (url.isBlank()) continue
            add(
                Bookmark(
                    id = o.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
                    title = o.optString("title").ifBlank { url },
                    url = url,
                    createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                ),
            )
        }
    }

    private fun historyToJson(items: List<HistoryItem>): JSONArray = JSONArray().apply {
        items.forEach { h ->
            put(
                JSONObject().apply {
                    put("id", h.id)
                    put("title", h.title)
                    put("url", h.url)
                    put("visitedAt", h.visitedAt)
                },
            )
        }
    }

    private fun parseHistory(arr: JSONArray): List<HistoryItem> = buildList {
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val url = o.optString("url")
            if (url.isBlank()) continue
            add(
                HistoryItem(
                    id = o.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
                    title = o.optString("title").ifBlank { url },
                    url = url,
                    visitedAt = o.optLong("visitedAt", System.currentTimeMillis()),
                ),
            )
        }
    }

    private fun shortcutsToJson(items: List<Shortcut>): JSONArray = JSONArray().apply {
        items.forEach { s ->
            put(
                JSONObject().apply {
                    put("id", s.id)
                    put("title", s.title)
                    put("url", s.url)
                },
            )
        }
    }

    private fun parseShortcuts(arr: JSONArray): List<Shortcut> = buildList {
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val url = o.optString("url")
            if (url.isBlank()) continue
            add(
                Shortcut(
                    id = o.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
                    title = o.optString("title").ifBlank { url },
                    url = url,
                ),
            )
        }
    }

    private fun scriptsToJson(items: List<UserScript>): JSONArray = JSONArray().apply {
        items.forEach { s ->
            put(
                JSONObject().apply {
                    put("id", s.id)
                    put("name", s.name)
                    put("type", s.type.name)
                    put("hostPattern", s.hostPattern)
                    put("code", s.code)
                    put("enabled", s.enabled)
                },
            )
        }
    }

    private fun parseScripts(arr: JSONArray): List<UserScript> = buildList {
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val code = o.optString("code")
            if (code.isBlank()) continue
            add(
                UserScript(
                    id = o.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
                    name = o.optString("name").ifBlank { "Script" },
                    type = o.optString("type").toEnum(ScriptType.CSS),
                    hostPattern = o.optString("hostPattern", "*").ifBlank { "*" },
                    code = code,
                    enabled = o.optBoolean("enabled", true),
                ),
            )
        }
    }

    private fun downloadsToJson(items: List<DownloadItem>): JSONArray = JSONArray().apply {
        items.forEach { d ->
            put(
                JSONObject().apply {
                    put("id", d.id)
                    put("url", d.url)
                    put("fileName", d.fileName)
                    put("mimeType", d.mimeType)
                    put("userAgent", d.userAgent)
                    put("cookie", d.cookie)
                    put("referer", d.referer)
                    put("downloadedBytes", d.downloadedBytes)
                    put("totalBytes", d.totalBytes)
                    put("status", d.status.name)
                    put("uriString", d.uriString)
                    put("errorMessage", d.errorMessage)
                    put("createdAt", d.createdAt)
                },
            )
        }
    }

    private fun parseDownloads(arr: JSONArray): List<DownloadItem> = buildList {
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val url = o.optString("url")
            val fileName = o.optString("fileName")
            if (url.isBlank() || fileName.isBlank()) continue
            val rawStatus = o.optString("status").toEnum(DownloadStatus.FAILED)
            val safeStatus = if (rawStatus == DownloadStatus.DOWNLOADING || rawStatus == DownloadStatus.QUEUED) {
                DownloadStatus.PAUSED
            } else {
                rawStatus
            }
            add(
                DownloadItem(
                    id = o.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
                    url = url,
                    fileName = fileName,
                    mimeType = o.optString("mimeType", "application/octet-stream"),
                    userAgent = o.optString("userAgent", ""),
                    cookie = o.optString("cookie", ""),
                    referer = o.optString("referer", ""),
                    downloadedBytes = o.optLong("downloadedBytes", 0L),
                    totalBytes = o.optLong("totalBytes", -1L),
                    status = safeStatus,
                    uriString = o.optString("uriString", ""),
                    errorMessage = o.optString("errorMessage", ""),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                ),
            )
        }
    }

    private fun JSONArray?.toStringSet(): Set<String> {
        if (this == null) return emptySet()
        return buildSet {
            for (i in 0 until length()) {
                val v = optString(i).trim().lowercase()
                if (v.isNotEmpty()) add(v)
            }
        }
    }

    private inline fun <reified T : Enum<T>> String.toEnum(default: T): T =
        runCatching { enumValueOf<T>(this) }.getOrDefault(default)

    companion object {
        private const val KEY_SETTINGS = "settings_json"
        private const val KEY_BOOKMARKS = "bookmarks_json"
        private const val KEY_HISTORY = "history_json"
        private const val KEY_SHORTCUTS = "shortcuts_json"
        private const val KEY_SCRIPTS = "scripts_json"
        private const val KEY_SAVED_TABS = "saved_tabs_json"
        private const val KEY_DOWNLOADS = "downloads_json"
        private const val MAX_HISTORY = 300
        private const val MAX_DOWNLOADS = 200
    }
}
