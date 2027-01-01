package com.strider.browser.viewmodel

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.net.Uri
import android.os.Environment
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewDatabase
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import com.strider.browser.data.AdBlocker
import com.strider.browser.data.DevToolsEngine
import com.strider.browser.data.DownloadNotifications
import com.strider.browser.data.StriderDownloader
import com.strider.browser.data.StriderStore
import com.strider.browser.model.Bookmark
import com.strider.browser.model.BrowserSettings
import com.strider.browser.model.BrowserUiState
import com.strider.browser.model.DownloadItem
import com.strider.browser.model.DownloadStatus
import com.strider.browser.model.FindState
import com.strider.browser.model.HistoryItem
import com.strider.browser.model.Notice
import com.strider.browser.model.ScriptType
import com.strider.browser.model.SearchEngine
import com.strider.browser.model.Shortcut
import com.strider.browser.model.TabState
import com.strider.browser.model.ThemeMode
import com.strider.browser.model.ToolbarPosition
import com.strider.browser.model.UserAgentPreset
import com.strider.browser.model.UserScript
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

class StriderViewModel(app: Application) : AndroidViewModel(app) {
    private val store = StriderStore(app)
    private val erudaScript: String by lazy {
        runCatching {
            app.assets.open("devtools/eruda.min.js").bufferedReader(Charsets.UTF_8).use { it.readText() }
        }.getOrDefault("")
    }
    private val scriptsToolScript: String by lazy {
        runCatching {
            app.assets.open("devtools/webee-scripts-tool.js").bufferedReader(Charsets.UTF_8).use { it.readText() }
        }.getOrDefault("")
    }
    private val suiteToolScript: String by lazy {
        runCatching {
            app.assets.open("devtools/webee-devtools-suite.js").bufferedReader(Charsets.UTF_8).use { it.readText() }
        }.getOrDefault("")
    }
    private val tabCertJson = java.util.concurrent.ConcurrentHashMap<String, String>()

    fun updateTabCertificateJson(tabId: String, json: String) {
        tabCertJson[tabId] = json
    }

    fun getTabCertificateJson(tabId: String): String =
        tabCertJson[tabId] ?: "{\"https\":false,\"hasCert\":false}"
    private val webViews = mutableMapOf<String, WebView>()
    private val downloadJobs = mutableMapOf<String, Job>()
    private val previewDir = File(app.cacheDir, "tab_thumbs").apply { mkdirs() }
    private val tabPreviews = mutableMapOf<String, ImageBitmap>()
    private val lastPreviewKeys = mutableMapOf<String, String>()
    private val historySnapshots = mutableMapOf<String, LinkedHashMap<String, ImageBitmap>>()
    private val tabScrollY = mutableMapOf<String, Int>()
    private val lastBackNavAtMs = mutableMapOf<String, Long>()
    private val lastCommittedUrl = mutableMapOf<String, String>()

    fun markPageCommitted(tabId: String, url: String?) {
        val clean = url?.takeIf { it.isNotBlank() && it != "about:blank" } ?: return
        lastCommittedUrl[tabId] = clean
    }

    fun isRecentBackNav(tabId: String): Boolean {
        val ts = lastBackNavAtMs[tabId] ?: return false
        return (System.currentTimeMillis() - ts) < 1200L
    }

    var activeWebScrollY by mutableIntStateOf(0)
        private set

    fun setTabScrollY(tabId: String, scrollY: Int) {
        val clamped = scrollY.coerceAtLeast(0)
        tabScrollY[tabId] = clamped
        if (tabId == uiState.activeTabId && activeWebScrollY != clamped) {
            activeWebScrollY = clamped
        }
    }

    var previewVersion by mutableIntStateOf(0)
        private set

    var adBlockStatus by mutableStateOf(AdBlocker.statusText)
        private set

    var adBlockUpdating by mutableStateOf(false)
        private set

    data class ClosedTabRecord(
        val tab: TabState,
        val index: Int,
        val preview: ImageBitmap?,
        val replacementTabId: String? = null,
    )

    var recentlyClosedTab by mutableStateOf<ClosedTabRecord?>(null)
        private set

    var activeDownloadPopup by mutableStateOf<Pair<String, Long>?>(null)
        private set

    var pendingDownload by mutableStateOf<DownloadItem?>(null)
        private set

    var uiState by mutableStateOf(loadInitialState())
        private set

    init {
        // Initialize Brave adblock-rust engine off the main thread (loads cached binary or baseline immediately,
        // then refreshes EasyList + EasyPrivacy + uBlock Origin Filters + Brave lists if stale).
        viewModelScope.launch(Dispatchers.IO) {
            AdBlocker.init(app) { status ->
                viewModelScope.launch(Dispatchers.Main) {
                    adBlockStatus = status
                    adBlockUpdating = AdBlocker.isUpdating
                }
            }
        }
        // Prune orphaned thumbnails and preload thumbnails for restored tabs.
        val validIds = uiState.tabs.filterNot { it.isIncognito }.map { it.id }.toSet()
        viewModelScope.launch(Dispatchers.IO) {
            previewDir.listFiles()?.forEach { file ->
                if (file.extension == "jpg" && file.nameWithoutExtension !in validIds) {
                    file.delete()
                }
            }
            var loadedAny = false
            validIds.forEach { id ->
                val f = File(previewDir, "$id.jpg")
                if (f.exists()) {
                    val bmp = runCatching { BitmapFactory.decodeFile(f.absolutePath) }.getOrNull()
                    if (bmp != null) {
                        tabPreviews[id] = bmp.asImageBitmap()
                        loadedAny = true
                    }
                }
            }
            if (loadedAny) {
                launch(Dispatchers.Main) { previewVersion++ }
            }
        }
    }

    fun getTabPreview(tabId: String): ImageBitmap? = tabPreviews[tabId]

    fun getStartPagePreview(): ImageBitmap? {
        uiState.tabs.forEach { tab ->
            if (tab.isStartPage && !tab.isIncognito) {
                tabPreviews[tab.id]?.let { return it }
            }
        }
        return null
    }

    fun setTabPreview(tabId: String, bitmap: ImageBitmap) {
        val copyBmp = runCatching {
            val src = bitmap.asAndroidBitmap()
            src.copy(Bitmap.Config.ARGB_8888, false)
        }.getOrNull()
        tabPreviews[tabId] = copyBmp?.asImageBitmap() ?: bitmap
        previewVersion++
        val isIncognito = uiState.tabs.firstOrNull { it.id == tabId }?.isIncognito == true
        if (!isIncognito && copyBmp != null) {
            viewModelScope.launch(Dispatchers.IO) {
                runCatching {
                    FileOutputStream(File(previewDir, "$tabId.jpg")).use { out ->
                        copyBmp.compress(Bitmap.CompressFormat.JPEG, 74, out)
                    }
                }
            }
        }
    }

    fun getTabZoomSnapshot(tabId: String): ImageBitmap? {
        val wv = webViews[tabId]
        val list = runCatching { wv?.copyBackForwardList() }.getOrNull()
        val currIdx = list?.currentIndex ?: -1
        val liveUrl = wv?.url?.takeIf { it.isNotBlank() && it != "about:blank" }
        val snapMap = historySnapshots[tabId]
        if (liveUrl != null && snapMap != null) {
            if (currIdx >= 0) {
                snapMap["$currIdx:$liveUrl"]?.let { return it }
            }
            snapMap[liveUrl]?.let { return it }
            snapMap[liveUrl.substringBefore('#')]?.let { return it }
        }
        return tabPreviews[tabId]
    }

    fun getPreviousPageUrl(tabId: String): String? {
        val wv = webViews[tabId] ?: return null
        val list = runCatching { wv.copyBackForwardList() }.getOrNull() ?: return null
        if (list.currentIndex <= 0) return null
        return list.getItemAtIndex(list.currentIndex - 1)?.url
    }

    fun getPreviousPageSnapshot(tabId: String): ImageBitmap? {
        val wv = webViews[tabId] ?: return null
        val list = runCatching { wv.copyBackForwardList() }.getOrNull() ?: return null
        val prevIdx = list.currentIndex - 1
        if (prevIdx < 0) return null
        val prevUrl = list.getItemAtIndex(prevIdx)?.url?.takeIf { it.isNotBlank() && it != "about:blank" } ?: return null
        val currUrl = list.getItemAtIndex(list.currentIndex)?.url
        val map = historySnapshots[tabId] ?: return null
        // 1. Exact history-slot key prevents hash/redirect/SPA entries from returning current page pixels.
        map["$prevIdx:$prevUrl"]?.let { return it }
        // 2. URL fallback only when strictly distinct from the current page URL.
        if (prevUrl != currUrl && prevUrl.substringBefore('#') != currUrl?.substringBefore('#')) {
            map[prevUrl]?.let { return it }
            map[prevUrl.substringBefore('#')]?.let { return it }
        }
        return null
    }

    fun capturePageSnapshot(tabId: String, urlOverride: String? = null, requireCommitted: Boolean = false) {
        val tab = uiState.tabs.firstOrNull { it.id == tabId } ?: return
        if (tab.isStartPage) return
        val wv = webViews[tabId] ?: return
        val liveUrl = wv.url?.takeIf { it.isNotBlank() && it != "about:blank" } ?: return
        // Never save current WebView pixels under a stale URL from a previous navigation.
        if (urlOverride != null && liveUrl.substringBefore('#') != urlOverride.substringBefore('#')) {
            return
        }
        // Guard against capturing the outgoing page right after goBack()/goForward() before the new page paints.
        if (requireCommitted && lastCommittedUrl[tabId]?.substringBefore('#') != liveUrl.substringBefore('#')) {
            return
        }
        val list = runCatching { wv.copyBackForwardList() }.getOrNull()
        val currIdx = list?.currentIndex ?: -1
        val keyUrl = liveUrl
        val w = wv.width
        val h = wv.height
        if (w <= 0 || h <= 0) return
        runCatching {
            val scale = (540f / w.toFloat()).coerceIn(0.3f, 0.6f)
            val targetW = (w * scale).toInt().coerceIn(240, 540)
            val targetH = (h * scale).toInt().coerceIn(360, 1280)
            val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.RGB_565)
            val canvas = Canvas(bmp)
            val bg = if (uiState.settings.themeMode == ThemeMode.LIGHT) android.graphics.Color.WHITE else android.graphics.Color.BLACK
            canvas.drawColor(bg)
            canvas.scale(scale, scale)
            canvas.translate(-wv.scrollX.toFloat(), -wv.scrollY.toFloat())
            wv.draw(canvas)
            // Never save or overwrite a valid history snapshot with a blank/unpainted frame.
            if (isSolidColorBitmap(bmp, bg)) {
                bmp.recycle()
                return
            }
            val map = historySnapshots.getOrPut(tabId) {
                object : LinkedHashMap<String, ImageBitmap>(16, 0.75f, true) {
                    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>?): Boolean {
                        return size > 16
                    }
                }
            }
            val img = bmp.asImageBitmap()
            if (currIdx >= 0) {
                map["$currIdx:$keyUrl"] = img
            }
            map[keyUrl] = img
            val baseKey = keyUrl.substringBefore('#')
            // Only populate base URL key if it is not already stored for a different hash/page.
            if (baseKey != keyUrl && !map.containsKey(baseKey)) {
                map[baseKey] = img
            }
            previewVersion++
        }
    }

    fun captureTabPreview(tabId: String = uiState.activeTabId, force: Boolean = false) {
        val tab = uiState.tabs.firstOrNull { it.id == tabId } ?: return
        if (tab.isStartPage) return
        val wv = webViews[tabId] ?: return
        val w = wv.width
        val h = wv.height
        if (w <= 0 || h <= 0) return
        // Never overwrite a good preview while a tab is still loading / blank black.
        if (!force && tab.isLoading && tab.progress < 90 && tabPreviews.containsKey(tabId)) {
            return
        }
        val captureKey = "${wv.url.orEmpty()}:${wv.scrollY}"
        if (!force && tabPreviews.containsKey(tabId) && lastPreviewKeys[tabId] == captureKey) {
            return
        }
        runCatching {
            val targetW = 360
            val scale = targetW.toFloat() / w.toFloat()
            val targetH = (h.toFloat() * scale).toInt().coerceIn(280, 960)
            val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.RGB_565)
            val canvas = Canvas(bmp)
            val bg = if (uiState.settings.themeMode == ThemeMode.LIGHT) android.graphics.Color.WHITE else android.graphics.Color.BLACK
            canvas.drawColor(bg)
            canvas.scale(scale, scale)
            canvas.translate(-wv.scrollX.toFloat(), -wv.scrollY.toFloat())
            wv.draw(canvas)
            // Guard against blank/unpainted Chromium frames overwriting a valid cached thumbnail.
            if (!force && tabPreviews.containsKey(tabId) && isSolidColorBitmap(bmp, bg)) {
                bmp.recycle()
                return
            }
            tabPreviews[tabId] = bmp.asImageBitmap()
            lastPreviewKeys[tabId] = captureKey
            previewVersion++
            if (!tab.isIncognito) {
                viewModelScope.launch(Dispatchers.IO) {
                    runCatching {
                        FileOutputStream(File(previewDir, "$tabId.jpg")).use { out ->
                            bmp.compress(Bitmap.CompressFormat.JPEG, 74, out)
                        }
                    }
                }
            }
        }
    }

    private fun isSolidColorBitmap(bmp: Bitmap, expectedBg: Int): Boolean {
        val xs = intArrayOf(bmp.width / 4, bmp.width / 2, (bmp.width * 3) / 4)
        val ys = intArrayOf(bmp.height / 5, bmp.height / 2, (bmp.height * 4) / 5)
        for (x in xs) {
            for (y in ys) {
                if (bmp.getPixel(x, y) != expectedBg) return false
            }
        }
        return true
    }

    private fun deletePreviewFile(tabId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { File(previewDir, "$tabId.jpg").delete() }
        }
    }

    private fun clearAllPreviewFiles() {
        tabPreviews.clear()
        lastPreviewKeys.clear()
        historySnapshots.clear()
        previewVersion++
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { previewDir.listFiles()?.forEach { it.delete() } }
        }
    }

    private fun loadInitialState(): BrowserUiState {
        val settings = store.loadSettings()
        val restored = if (settings.restoreTabsOnRestart) store.loadOpenTabs() else null
        val initialTabs = restored?.tabs ?: listOf(TabState(url = settings.customHomepage))
        val initialActiveId = restored?.activeTabId ?: initialTabs.first().id
        return BrowserUiState(
            tabs = initialTabs,
            activeTabId = initialActiveId,
            settings = settings,
            bookmarks = store.loadBookmarks(),
            history = store.loadHistory(),
            shortcuts = store.loadShortcuts(),
            scripts = store.loadScripts(),
            downloads = store.loadDownloads(),
        )
    }

    fun getOrTrackWebView(tabId: String, factory: () -> WebView): WebView {
        return webViews.getOrPut(tabId, factory)
    }

    fun getWebView(tabId: String): WebView? = webViews[tabId]

    fun activeWebView(): WebView? = webViews[uiState.activeTabId]

    private fun updateSettings(transform: (BrowserSettings) -> BrowserSettings) {
        val next = transform(uiState.settings)
        uiState = uiState.copy(settings = next)
        store.saveSettings(next)
    }

    // ---- Theme (exact TrueColorOS KSU v3.3.2 controls) ----
    fun setThemeMode(mode: ThemeMode) = updateSettings { it.copy(themeMode = mode) }
    fun setMonetEnabled(enabled: Boolean) = updateSettings { it.copy(monetEnabled = enabled) }
    fun setKeyColor(argb: Int) = updateSettings { it.copy(keyColor = argb) }
    fun setPureBlack(enabled: Boolean) = updateSettings { it.copy(pureBlack = enabled) }
    fun setBlurEnabled(enabled: Boolean) = updateSettings { it.copy(blurEnabled = enabled) }
    fun setBlurIntensity(dp: Int) = updateSettings { it.copy(blurIntensity = dp.coerceIn(2, 20)) }
    fun setStatusBarBlur(enabled: Boolean) = updateSettings { it.copy(statusBarBlur = enabled) }
    fun setLiquidGlassEnabled(enabled: Boolean) = updateSettings { it.copy(liquidGlassEnabled = enabled) }
    fun setFloatingBottomBar(enabled: Boolean) = updateSettings { it.copy(floatingBottomBar = enabled) }

    // ---- Browser preferences ----
    fun setToolbarPosition(pos: ToolbarPosition) = updateSettings { it.copy(toolbarPosition = pos) }
    fun setAutoHideBars(enabled: Boolean) {
        updateSettings { it.copy(autoHideBars = enabled) }
        if (!enabled) uiState = uiState.copy(barsHiddenByScroll = false)
    }

    fun setTinySearchBar(enabled: Boolean) {
        updateSettings { it.copy(tinySearchBar = enabled) }
    }

    fun setShowHomepageSearchBar(enabled: Boolean) {
        updateSettings { it.copy(showHomepageSearchBar = enabled) }
    }

    fun setDownloadFolder(uriString: String, label: String) {
        updateSettings {
            it.copy(
                downloadFolderUri = uriString,
                downloadFolderLabel = label.ifBlank { StriderDownloader.DEFAULT_FOLDER_LABEL },
            )
        }
        showNotice("Downloads will save to ${label.ifBlank { StriderDownloader.DEFAULT_FOLDER_LABEL }}")
    }

    fun resetDownloadFolder() {
        updateSettings {
            it.copy(
                downloadFolderUri = "",
                downloadFolderLabel = StriderDownloader.DEFAULT_FOLDER_LABEL,
            )
        }
        showNotice("Downloads folder reset to Downloads")
    }

    fun setBarsHiddenByScroll(hidden: Boolean) {
        if (uiState.barsHiddenByScroll == hidden) return
        uiState = uiState.copy(barsHiddenByScroll = hidden)
    }

    fun setSearchEngine(engine: SearchEngine) = updateSettings { it.copy(searchEngine = engine) }
    fun setCustomSearchUrl(url: String) = updateSettings { it.copy(customSearchUrl = url.trim()) }
    fun setCustomHomepage(url: String) = updateSettings { it.copy(customHomepage = url.trim()) }
    fun setRestoreTabsOnRestart(enabled: Boolean) {
        updateSettings { it.copy(restoreTabsOnRestart = enabled) }
        if (enabled) {
            store.saveOpenTabs(uiState.tabs, uiState.activeTabId)
        } else {
            store.clearSavedTabs()
        }
    }
    fun setPredictiveGestures(enabled: Boolean) = updateSettings { it.copy(predictiveGestures = enabled) }
    fun setUserAgentPreset(preset: UserAgentPreset) {
        updateSettings { it.copy(userAgentPreset = preset) }
        applyWebViewSettingsToAll()
    }

    fun setCustomUserAgent(ua: String) {
        updateSettings { it.copy(customUserAgent = ua.trim()) }
        applyWebViewSettingsToAll()
    }

    fun setAdBlockEnabled(enabled: Boolean) = updateSettings { it.copy(adBlockEnabled = enabled) }

    fun updateAdBlockFilters() {
        if (adBlockUpdating) return
        adBlockUpdating = true
        adBlockStatus = "Updating Brave & EasyList filters…"
        viewModelScope.launch(Dispatchers.IO) {
            val ok = AdBlocker.refreshFilters(getApplication(), force = true) { status ->
                viewModelScope.launch(Dispatchers.Main) {
                    adBlockStatus = status
                    adBlockUpdating = AdBlocker.isUpdating
                }
            }
            launch(Dispatchers.Main) {
                adBlockUpdating = false
                adBlockStatus = AdBlocker.statusText
                showNotice(
                    if (ok) "Brave adblock filter lists updated" else "Could not update filter lists",
                    isError = !ok,
                )
            }
        }
    }

    fun injectEarlyAdBlockCosmetics(webView: WebView, url: String) {
        val s = uiState.settings
        AdBlocker.injectCosmetics(
            webView = webView,
            pageUrl = url,
            enabled = s.adBlockEnabled,
            allowlistedHosts = s.allowlistedHosts,
            includeScriptlets = true,
        )
    }

    fun setBlockPopups(enabled: Boolean) {
        updateSettings { it.copy(blockPopups = enabled) }
        applyWebViewSettingsToAll()
    }

    fun setJavascriptEnabled(enabled: Boolean) {
        updateSettings { it.copy(javascriptEnabled = enabled) }
        applyWebViewSettingsToAll()
    }

    fun setLoadImages(enabled: Boolean) {
        updateSettings { it.copy(loadImages = enabled) }
        applyWebViewSettingsToAll()
    }

    fun setAcceptCookies(enabled: Boolean) {
        updateSettings { it.copy(acceptCookies = enabled) }
        CookieManager.getInstance().setAcceptCookie(enabled)
    }

    fun setThirdPartyCookies(enabled: Boolean) {
        updateSettings { it.copy(thirdPartyCookies = enabled) }
        webViews.values.forEach { wv ->
            CookieManager.getInstance().setAcceptThirdPartyCookies(wv, enabled)
        }
    }

    fun setDoNotTrack(enabled: Boolean) = updateSettings { it.copy(doNotTrack = enabled) }
    fun setForceDarkWeb(enabled: Boolean) {
        updateSettings { it.copy(forceDarkWeb = enabled) }
        activeWebView()?.reload()
    }

    fun setClearOnExit(enabled: Boolean) = updateSettings { it.copy(clearOnExit = enabled) }
    fun setPullToRefresh(enabled: Boolean) = updateSettings { it.copy(pullToRefresh = enabled) }

    fun toggleAllowlistForCurrentHost() {
        val host = AdBlocker.normalizeHost(uiState.activeTab.host)
        if (host.isEmpty() || host == "start page") return
        val wasAllowed = uiState.settings.allowlistedHosts.contains(host)
        updateSettings { s ->
            val next = s.allowlistedHosts.toMutableSet()
            if (wasAllowed) next.remove(host) else next.add(host)
            s.copy(allowlistedHosts = next)
        }
        activeWebView()?.reload()
        showNotice(if (wasAllowed) "Shield re-enabled for $host" else "Shield paused for $host")
    }

    fun addCustomBlockHost(raw: String) {
        val host = AdBlocker.normalizeHost(raw.removePrefix("https://").removePrefix("http://").substringBefore("/"))
        if (host.isEmpty()) return
        updateSettings { it.copy(customBlockHosts = it.customBlockHosts + host) }
        showNotice("Blocked $host")
    }

    fun removeCustomBlockHost(host: String) {
        updateSettings { it.copy(customBlockHosts = it.customBlockHosts - host) }
    }

    fun onAdBlocked(tabId: String) {
        val tabs = uiState.tabs.map { tab ->
            if (tab.id == tabId) tab.copy(blockedCount = tab.blockedCount + 1) else tab
        }
        val nextSettings = uiState.settings.copy(totalAdsBlocked = uiState.settings.totalAdsBlocked + 1)
        uiState = uiState.copy(tabs = tabs, settings = nextSettings)
    }

    fun persistStats() {
        store.saveSettings(uiState.settings)
        persistTabsIfEnabled()
    }

    private fun persistTabsIfEnabled() {
        if (uiState.settings.restoreTabsOnRestart) {
            store.saveOpenTabs(uiState.tabs, uiState.activeTabId)
        }
    }

    // ---- Tabs ----
    fun newTab(url: String = "", incognito: Boolean = false, select: Boolean = true): String {
        if (select) captureTabPreview(uiState.activeTabId)
        val targetUrl = if (url.isBlank()) uiState.settings.customHomepage else url
        val tab = TabState(url = targetUrl, title = if (incognito) "Private tab" else "New tab", isIncognito = incognito)
        uiState = uiState.copy(
            tabs = uiState.tabs + tab,
            activeTabId = if (select) tab.id else uiState.activeTabId,
            barsHiddenByScroll = false,
            findState = FindState(),
        )
        if (select) activeWebScrollY = 0
        persistTabsIfEnabled()
        return tab.id
    }

    fun selectTab(tabId: String) {
        if (uiState.tabs.none { it.id == tabId }) return
        if (tabId != uiState.activeTabId) captureTabPreview(uiState.activeTabId)
        uiState = uiState.copy(
            activeTabId = tabId,
            barsHiddenByScroll = false,
            findState = FindState(),
        )
        activeWebScrollY = (tabScrollY[tabId] ?: (webViews[tabId]?.scrollY ?: 0)).coerceAtLeast(0)
        persistTabsIfEnabled()
    }

    fun closeTab(tabId: String) {
        val idx = uiState.tabs.indexOfFirst { it.id == tabId }
        if (idx < 0) return
        val target = uiState.tabs[idx]
        val savedPreview = tabPreviews[tabId]
        tabPreviews.remove(tabId)
        lastPreviewKeys.remove(tabId)
        historySnapshots.remove(tabId)
        lastCommittedUrl.remove(tabId)
        lastBackNavAtMs.remove(tabId)
        DevToolsEngine.clearTab(tabId)
        tabCertJson.remove(tabId)
        deletePreviewFile(tabId)
        previewVersion++
        webViews.remove(tabId)?.let { wv ->
            if (target.isIncognito) {
                wv.clearHistory()
                wv.clearCache(true)
            }
            wv.destroy()
        }
        val remaining = uiState.tabs.filterNot { it.id == tabId }
        if (remaining.isEmpty()) {
            val replacement = TabState(url = uiState.settings.customHomepage)
            recentlyClosedTab = ClosedTabRecord(target, idx, savedPreview, replacementTabId = replacement.id)
            uiState = uiState.copy(
                tabs = listOf(replacement),
                activeTabId = replacement.id,
                barsHiddenByScroll = false,
                findState = FindState(),
            )
        } else {
            recentlyClosedTab = ClosedTabRecord(target, idx, savedPreview)
            val nextActive = if (uiState.activeTabId == tabId) remaining.last().id else uiState.activeTabId
            uiState = uiState.copy(
                tabs = remaining,
                activeTabId = nextActive,
                barsHiddenByScroll = false,
                findState = FindState(),
            )
        }
        persistTabsIfEnabled()
    }

    fun undoCloseTab() {
        val rec = recentlyClosedTab ?: return
        recentlyClosedTab = null
        val base = if (rec.replacementTabId != null && uiState.tabs.size == 1 && uiState.tabs.first().id == rec.replacementTabId) {
            emptyList()
        } else {
            uiState.tabs
        }
        val insertAt = rec.index.coerceIn(0, base.size)
        val restoredTabs = base.toMutableList().apply { add(insertAt, rec.tab) }
        rec.preview?.let {
            tabPreviews[rec.tab.id] = it
            previewVersion++
        }
        uiState = uiState.copy(
            tabs = restoredTabs,
            activeTabId = rec.tab.id,
            barsHiddenByScroll = false,
            findState = FindState(),
        )
        persistTabsIfEnabled()
    }

    fun dismissClosedTabNotice() {
        recentlyClosedTab = null
    }

    fun closeAllTabs(): String {
        clearAllPreviewFiles()
        webViews.keys.forEach { DevToolsEngine.clearTab(it) }
        tabCertJson.clear()
        webViews.values.forEach { it.destroy() }
        webViews.clear()
        val fresh = TabState(url = uiState.settings.customHomepage)
        uiState = uiState.copy(
            tabs = listOf(fresh),
            activeTabId = fresh.id,
            barsHiddenByScroll = false,
            findState = FindState(),
        )
        persistTabsIfEnabled()
        return fresh.id
    }

    fun updateTab(tabId: String, transform: (TabState) -> TabState) {
        val nextTabs = uiState.tabs.map { if (it.id == tabId) transform(it) else it }
        uiState = uiState.copy(tabs = nextTabs)
    }

    fun toggleDesktopMode() {
        val tab = uiState.activeTab
        val nextDesktop = !tab.desktopMode
        updateTab(tab.id) { it.copy(desktopMode = nextDesktop) }
        webViews[tab.id]?.let { wv ->
            applySettingsToWebView(wv, nextDesktop)
            wv.reload()
        }
        persistTabsIfEnabled()
        showNotice(if (nextDesktop) "Desktop site enabled" else "Mobile site enabled")
    }

    fun toggleDevTools(isDark: Boolean) {
        val tab = uiState.activeTab
        if (tab.isStartPage) {
            showNotice("Open a website to use DevTools")
            return
        }
        if (!uiState.settings.javascriptEnabled) {
            showNotice("Enable JavaScript in Settings to use DevTools", isError = true)
            return
        }
        val nextEnabled = !tab.devToolsEnabled
        DevToolsEngine.setEnabled(tab.id, nextEnabled)
        updateTab(tab.id) { it.copy(devToolsEnabled = nextEnabled) }
        if (nextEnabled) {
            uiState = uiState.copy(barsHiddenByScroll = false)
            webViews[tab.id]?.let { wv ->
                updateTabCertificateJson(tab.id, DevToolsEngine.getCertificateJson(wv))
                injectDevTools(wv, isDark = isDark, openPanel = true)
            }
            showNotice("DevTools enabled")
        } else {
            webViews[tab.id]?.let { wv ->
                destroyDevTools(wv)
            }
            showNotice("DevTools disabled")
        }
    }

    fun injectDevToolsIfEnabled(webView: WebView, tabId: String, isDark: Boolean) {
        val tab = uiState.tabs.firstOrNull { it.id == tabId } ?: return
        if (!tab.devToolsEnabled || tab.isStartPage || !uiState.settings.javascriptEnabled) return
        val currentUrl = webView.url ?: tab.url
        if (currentUrl.isBlank() || currentUrl.equals("about:blank", ignoreCase = true)) return
        injectDevTools(webView, isDark = isDark, openPanel = false)
    }

    private fun injectDevTools(webView: WebView, isDark: Boolean, openPanel: Boolean) {
        val themeName = if (isDark) "Dark" else "Light"
        val showClause = if (openPanel) "window.eruda.show('scripts');" else ""
        val initSnippet = """
            (function() {
              try {
                if (!window.eruda) return;
                if (!window.eruda._isInit) {
                  window.eruda.init({
                    useShadowDom: true,
                    autoScale: true,
                    tool: ['console', 'elements', 'network', 'resources', 'sources', 'info', 'snippets'],
                    defaults: {
                      displaySize: 60,
                      transparency: 0.97,
                      theme: '$themeName'
                    }
                  });
                  try {
                    window.eruda.position({
                      x: Math.max(8, window.innerWidth - 52),
                      y: Math.max(8, window.innerHeight - 64)
                    });
                  } catch (e) {}
                } else {
                  try {
                    var dt = window.eruda.get && window.eruda.get();
                    if (dt && dt.config && dt.config.set) dt.config.set('theme', '$themeName');
                  } catch (e) {}
                }
                if (window.__webeeScriptsTool && !window.eruda.get('scripts')) {
                  window.eruda.add(window.__webeeScriptsTool);
                }
                if (window.__webeeDevToolsSuite && Array.isArray(window.__webeeDevToolsSuite)) {
                  window.__webeeDevToolsSuite.forEach(function (tool) {
                    if (tool && tool.name && !window.eruda.get(tool.name)) {
                      window.eruda.add(tool);
                    }
                  });
                }
                try {
                  var sr = window.eruda._shadowRoot;
                  if (sr) {
                    var tabBar = sr.querySelector('.luna-tab-tabs');
                    if (tabBar) {
                      var wantedOrder = ['console', 'scripts', 'net+', 'styles', 'app', 'perf', 'extras', 'elements', 'network', 'resources', 'info', 'snippets', 'settings'];
                      var itemsMap = {};
                      var allItems = tabBar.querySelectorAll('.luna-tab-item');
                      for (var i = 0; i < allItems.length; i++) {
                        var key = (allItems[i].textContent || '').trim().toLowerCase();
                        itemsMap[key] = allItems[i];
                      }
                      wantedOrder.forEach(function (name) {
                        var node = itemsMap[name];
                        if (node) tabBar.appendChild(node);
                      });
                    }
                  }
                } catch (e) {}
                $showClause
              } catch (e) {
                console.error('[Webee DevTools]', e);
              }
            })();
        """.trimIndent()
        webView.evaluateJavascript("Boolean(window.eruda && window.eruda._isInit && window.eruda.get('scripts') && window.eruda.get('net+'))") { result ->
            if (result == "true") {
                webView.evaluateJavascript(initSnippet, null)
            } else {
                val bundle = erudaScript
                val scriptsPlugin = scriptsToolScript
                val suitePlugin = suiteToolScript
                if (bundle.isBlank()) {
                    showNotice("DevTools bundle missing", isError = true)
                    return@evaluateJavascript
                }
                webView.evaluateJavascript("$bundle;\n$scriptsPlugin;\n$suitePlugin;\n$initSnippet", null)
            }
        }
    }

    fun probeResourceForDevTools(tabId: String, rawUrl: String, includeBody: Boolean, requestId: String) {
        val tab = uiState.tabs.firstOrNull { it.id == tabId } ?: return
        if (!tab.devToolsEnabled) return
        val wv = webViews[tabId] ?: return
        val scheme = runCatching { Uri.parse(rawUrl).scheme?.lowercase() }.getOrNull()
        if (scheme != "http" && scheme != "https") {
            deliverDevToolsProbeResult(
                wv,
                requestId,
                JSONObject().put("ok", false).put("error", "Unsupported URL scheme").toString(),
            )
            return
        }
        val referer = tab.url
        val userAgent = wv.settings.userAgentString.orEmpty()
        viewModelScope.launch(Dispatchers.IO) {
            val payload = DevToolsEngine.probeResourceJson(
                rawUrl = rawUrl,
                userAgent = userAgent,
                referer = referer,
                includeBody = includeBody,
            )
            launch(Dispatchers.Main) {
                if (webViews[tabId] === wv) {
                    deliverDevToolsProbeResult(wv, requestId, payload)
                }
            }
        }
    }

    private fun deliverDevToolsProbeResult(webView: WebView, requestId: String, payloadJson: String) {
        val reqQuoted = JSONObject.quote(requestId)
        val payloadQuoted = JSONObject.quote(payloadJson)
        webView.evaluateJavascript(
            "if(window.__webeeOnProbeResult){window.__webeeOnProbeResult($reqQuoted,$payloadQuoted);}",
            null,
        )
    }

    fun fetchScriptForDevTools(tabId: String, rawUrl: String, requestId: String) {
        val tab = uiState.tabs.firstOrNull { it.id == tabId } ?: return
        if (!tab.devToolsEnabled) return
        val wv = webViews[tabId] ?: return
        val scheme = runCatching { Uri.parse(rawUrl).scheme?.lowercase() }.getOrNull()
        if (scheme != "http" && scheme != "https") {
            deliverDevToolsFetchResult(
                wv,
                requestId,
                JSONObject().put("ok", false).put("error", "Unsupported URL scheme").toString(),
            )
            return
        }
        val referer = tab.url
        val userAgent = wv.settings.userAgentString.orEmpty()
        viewModelScope.launch(Dispatchers.IO) {
            val payload = runCatching {
                val conn = (URL(rawUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = true
                    connectTimeout = 10_000
                    readTimeout = 12_000
                    requestMethod = "GET"
                    setRequestProperty("Accept", "application/javascript, text/javascript, application/json, */*;q=0.1")
                    if (userAgent.isNotBlank()) setRequestProperty("User-Agent", userAgent)
                    if (referer.startsWith("http")) setRequestProperty("Referer", referer)
                    val cookie = runCatching { CookieManager.getInstance().getCookie(rawUrl) }.getOrNull()
                    if (!cookie.isNullOrBlank()) setRequestProperty("Cookie", cookie)
                }
                try {
                    val code = conn.responseCode
                    val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                    val maxBytes = 2 * 1024 * 1024
                    val buf = java.io.ByteArrayOutputStream()
                    var truncated = false
                    stream?.use { input ->
                        val chunk = ByteArray(16 * 1024)
                        var total = 0
                        while (true) {
                            val read = input.read(chunk)
                            if (read <= 0) break
                            val keep = minOf(read, maxBytes - total)
                            if (keep > 0) {
                                buf.write(chunk, 0, keep)
                                total += keep
                            }
                            if (total >= maxBytes) {
                                truncated = true
                                break
                            }
                        }
                    }
                    val ct = conn.contentType.orEmpty()
                    val charsetName = Regex("charset=([^;\\s]+)", RegexOption.IGNORE_CASE)
                        .find(ct)?.groupValues?.getOrNull(1)?.trim('"', '\'')
                    val charset = runCatching {
                        if (!charsetName.isNullOrBlank()) java.nio.charset.Charset.forName(charsetName) else Charsets.UTF_8
                    }.getOrDefault(Charsets.UTF_8)
                    if (code in 200..299) {
                        JSONObject()
                            .put("ok", true)
                            .put("status", code)
                            .put("contentType", ct)
                            .put("truncated", truncated)
                            .put("code", String(buf.toByteArray(), charset))
                            .toString()
                    } else {
                        JSONObject()
                            .put("ok", false)
                            .put("error", "HTTP $code")
                            .toString()
                    }
                } finally {
                    conn.disconnect()
                }
            }.getOrElse { err ->
                JSONObject()
                    .put("ok", false)
                    .put("error", err.localizedMessage ?: err.javaClass.simpleName)
                    .toString()
            }
            launch(Dispatchers.Main) {
                if (webViews[tabId] === wv) {
                    deliverDevToolsFetchResult(wv, requestId, payload)
                }
            }
        }
    }

    private fun deliverDevToolsFetchResult(webView: WebView, requestId: String, payloadJson: String) {
        val reqQuoted = JSONObject.quote(requestId)
        val payloadQuoted = JSONObject.quote(payloadJson)
        webView.evaluateJavascript(
            "if(window.__webeeOnScriptFetched){window.__webeeOnScriptFetched($reqQuoted,$payloadQuoted);}",
            null,
        )
    }

    private fun destroyDevTools(webView: WebView) {
        val js = """
            (function() {
              try {
                if (window.eruda) {
                  try { window.eruda.hide(); } catch (e) {}
                  try { window.eruda.destroy(); } catch (e) {}
                  try { delete window.eruda; } catch (e) { window.eruda = undefined; }
                }
                var el = document.getElementById('eruda');
                if (el && el.parentNode) el.parentNode.removeChild(el);
              } catch (e) {}
            })();
        """.trimIndent()
        webView.evaluateJavascript(js, null)
    }

    // ---- Navigation ----
    fun resolveInputToUrl(input: String): String {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return ""
        val lower = trimmed.lowercase()
        if (lower.startsWith("http://") || lower.startsWith("https://") || lower.startsWith("file://") || lower.startsWith("about:")) {
            return trimmed
        }
        val looksLikeUrl = !trimmed.contains(' ') &&
            (trimmed.contains('.') || lower.startsWith("localhost") || trimmed.matches(Regex("^\\d+\\.\\d+\\.\\d+\\.\\d+(:\\d+)?(/.*)?$")))
        if (looksLikeUrl) return "https://$trimmed"

        val template = if (uiState.settings.searchEngine == SearchEngine.CUSTOM && uiState.settings.customSearchUrl.contains("%s")) {
            uiState.settings.customSearchUrl
        } else {
            uiState.settings.searchEngine.searchUrl
        }
        val encoded = URLEncoder.encode(trimmed, StandardCharsets.UTF_8.name())
        return template.replace("%s", encoded)
    }

    fun navigate(input: String, tabId: String = uiState.activeTabId) {
        val url = resolveInputToUrl(input)
        uiState = uiState.copy(
            addressEditorOpen = false,
            menuSheetOpen = false,
            barsHiddenByScroll = false,
            findState = FindState(),
        )
        if (url.isBlank()) {
            updateTab(tabId) { it.copy(url = "", title = "New tab", isLoading = false, progress = 0) }
            return
        }
        updateTab(tabId) { it.copy(url = url, isLoading = true, blockedCount = 0) }
        webViews[tabId]?.let { wv ->
            val headers = if (uiState.settings.doNotTrack) mapOf("DNT" to "1") else emptyMap()
            wv.loadUrl(url, headers)
        }
    }

    fun goHome() {
        val home = uiState.settings.customHomepage
        navigate(home)
    }

    fun goBack(): Boolean {
        val tab = uiState.activeTab
        val wv = webViews[tab.id]
        if (wv != null && wv.canGoBack()) {
            capturePageSnapshot(tab.id)
            lastBackNavAtMs[tab.id] = System.currentTimeMillis()
            lastCommittedUrl.remove(tab.id)
            wv.goBack()
            return true
        }
        if (!tab.isStartPage) {
            updateTab(tab.id) {
                it.copy(url = "", title = if (it.isIncognito) "Private tab" else "New tab", isLoading = false, canGoBack = false)
            }
            return true
        }
        return false
    }

    fun goForward() {
        activeWebView()?.let { if (it.canGoForward()) it.goForward() }
    }

    fun reloadOrStop() {
        val tab = uiState.activeTab
        val wv = webViews[tab.id] ?: return
        if (tab.isLoading) wv.stopLoading() else wv.reload()
    }

    // ---- Find in page ----
    fun openFind() {
        uiState = uiState.copy(findState = FindState(active = true), menuSheetOpen = false)
    }

    fun updateFindQuery(query: String) {
        uiState = uiState.copy(findState = uiState.findState.copy(query = query))
        val wv = activeWebView() ?: return
        if (query.isEmpty()) {
            wv.clearMatches()
            uiState = uiState.copy(findState = uiState.findState.copy(currentMatch = 0, totalMatches = 0))
        } else {
            wv.findAllAsync(query)
        }
    }

    fun findNext(forward: Boolean) {
        activeWebView()?.findNext(forward)
    }

    fun onFindMatches(activeOrdinal: Int, totalMatches: Int) {
        uiState = uiState.copy(
            findState = uiState.findState.copy(
                currentMatch = if (totalMatches > 0) activeOrdinal + 1 else 0,
                totalMatches = totalMatches,
            ),
        )
    }

    fun closeFind() {
        activeWebView()?.clearMatches()
        uiState = uiState.copy(findState = FindState())
    }

    // ---- Overlays ----
    fun setAddressEditorOpen(open: Boolean) {
        uiState = uiState.copy(addressEditorOpen = open, menuSheetOpen = false)
    }

    fun setMenuSheetOpen(open: Boolean) {
        uiState = uiState.copy(menuSheetOpen = open)
    }

    fun showNotice(text: String, isError: Boolean = false) {
        uiState = uiState.copy(notice = Notice(text, isError))
    }

    fun dismissNotice() {
        uiState = uiState.copy(notice = null)
    }

    // ---- Bookmarks ----
    fun isBookmarked(url: String): Boolean = url.isNotBlank() && uiState.bookmarks.any { it.url == url }

    fun toggleCurrentBookmark() {
        val tab = uiState.activeTab
        if (tab.url.isBlank()) return
        if (isBookmarked(tab.url)) {
            removeBookmarkByUrl(tab.url)
            showNotice("Removed bookmark")
        } else {
            addBookmark(tab.title.ifBlank { tab.host }, tab.url)
            showNotice("Bookmarked ${tab.host}")
        }
    }

    fun addBookmark(title: String, rawUrl: String) {
        val url = resolveInputToUrl(rawUrl)
        if (url.isBlank()) return
        val next = listOf(Bookmark(title = title.ifBlank { url }, url = url)) +
            uiState.bookmarks.filterNot { it.url == url }
        uiState = uiState.copy(bookmarks = next)
        store.saveBookmarks(next)
    }

    fun removeBookmark(id: String) {
        val next = uiState.bookmarks.filterNot { it.id == id }
        uiState = uiState.copy(bookmarks = next)
        store.saveBookmarks(next)
    }

    private fun removeBookmarkByUrl(url: String) {
        val next = uiState.bookmarks.filterNot { it.url == url }
        uiState = uiState.copy(bookmarks = next)
        store.saveBookmarks(next)
    }

    // ---- History ----
    fun recordHistory(tabId: String, title: String, url: String) {
        val tab = uiState.tabs.firstOrNull { it.id == tabId } ?: return
        persistTabsIfEnabled()
        if (tab.isIncognito || url.isBlank() || url.startsWith("about:") || url.startsWith("data:")) return
        val deduped = uiState.history.filterNot { it.url == url }
        val next = (listOf(HistoryItem(title = title.ifBlank { url }, url = url)) + deduped).take(300)
        uiState = uiState.copy(history = next)
        store.saveHistory(next)
    }

    fun removeHistoryItem(id: String) {
        val next = uiState.history.filterNot { it.id == id }
        uiState = uiState.copy(history = next)
        store.saveHistory(next)
    }

    fun clearHistory() {
        uiState = uiState.copy(history = emptyList())
        store.saveHistory(emptyList())
        showNotice("History cleared")
    }

    // ---- Start page shortcuts ----
    fun addShortcut(title: String, rawUrl: String) {
        val url = resolveInputToUrl(rawUrl)
        if (url.isBlank()) return
        val next = uiState.shortcuts + Shortcut(title = title.ifBlank { Uri.parse(url).host ?: url }, url = url)
        uiState = uiState.copy(shortcuts = next)
        store.saveShortcuts(next)
    }

    fun removeShortcut(id: String) {
        val next = uiState.shortcuts.filterNot { it.id == id }
        uiState = uiState.copy(shortcuts = next)
        store.saveShortcuts(next)
    }

    // ---- Userscripts / Custom CSS ----
    fun saveScript(script: UserScript) {
        val exists = uiState.scripts.any { it.id == script.id }
        val next = if (exists) {
            uiState.scripts.map { if (it.id == script.id) script else it }
        } else {
            listOf(script) + uiState.scripts
        }
        uiState = uiState.copy(scripts = next)
        store.saveScripts(next)
    }

    fun toggleScript(id: String, enabled: Boolean) {
        val next = uiState.scripts.map { if (it.id == id) it.copy(enabled = enabled) else it }
        uiState = uiState.copy(scripts = next)
        store.saveScripts(next)
    }

    fun deleteScript(id: String) {
        val next = uiState.scripts.filterNot { it.id == id }
        uiState = uiState.copy(scripts = next)
        store.saveScripts(next)
    }

    fun injectScriptsAndStyles(webView: WebView, url: String) {
        val s = uiState.settings
        AdBlocker.injectCosmetics(
            webView = webView,
            pageUrl = url,
            enabled = s.adBlockEnabled,
            allowlistedHosts = s.allowlistedHosts,
            includeScriptlets = false,
        )
        val host = AdBlocker.normalizeHost(runCatching { Uri.parse(url).host }.getOrNull())
        if (uiState.settings.forceDarkWeb) {
            val darkCss = """
                html { filter: invert(0.9) hue-rotate(180deg) !important; background: #111 !important; }
                img, video, picture, canvas, svg, [style*="background-image"] { filter: invert(1) hue-rotate(180deg) !important; }
            """.trimIndent()
            injectCss(webView, "webee-force-dark", darkCss)
        }
        uiState.scripts.filter { it.enabled && hostMatches(host, it.hostPattern) }.forEach { script ->
            when (script.type) {
                ScriptType.CSS -> injectCss(webView, "webee-css-${script.id}", script.code)
                ScriptType.JS -> webView.evaluateJavascript(script.code, null)
            }
        }
    }

    private fun injectCss(webView: WebView, styleId: String, css: String) {
        val quoted = JSONObject.quote(css)
        val js = """
            (function(){
              var id = '$styleId';
              var el = document.getElementById(id);
              if(!el){
                el = document.createElement('style');
                el.id = id;
                (document.head || document.documentElement).appendChild(el);
              }
              el.textContent = $quoted;
            })();
        """.trimIndent()
        webView.evaluateJavascript(js, null)
    }

    private fun hostMatches(host: String, pattern: String): Boolean {
        val p = pattern.trim().lowercase().removePrefix("www.")
        if (p.isEmpty() || p == "*") return true
        val cleaned = p.removePrefix("*.")
        return host == cleaned || host.endsWith(".$cleaned")
    }

    // ---- WebView configuration & cleanup ----
    fun applySettingsToWebView(webView: WebView, desktopMode: Boolean) {
        val s = uiState.settings
        webView.settings.apply {
            javaScriptEnabled = s.javascriptEnabled
            domStorageEnabled = true
            loadsImagesAutomatically = s.loadImages
            javaScriptCanOpenWindowsAutomatically = !s.blockPopups
            setSupportMultipleWindows(false)
            builtInZoomControls = true
            displayZoomControls = false
            useWideViewPort = true
            loadWithOverviewMode = true
            setSupportZoom(true)
            mediaPlaybackRequiresUserGesture = false
            allowFileAccess = true
            mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            userAgentString = when {
                desktopMode -> UserAgentPreset.DESKTOP.userAgent
                s.userAgentPreset == UserAgentPreset.CUSTOM && s.customUserAgent.isNotBlank() -> s.customUserAgent
                s.userAgentPreset.userAgent != null -> s.userAgentPreset.userAgent
                else -> null
            }
        }
        val cm = CookieManager.getInstance()
        cm.setAcceptCookie(s.acceptCookies)
        cm.setAcceptThirdPartyCookies(webView, s.thirdPartyCookies)
    }

    private fun applyWebViewSettingsToAll() {
        uiState.tabs.forEach { tab ->
            webViews[tab.id]?.let { applySettingsToWebView(it, tab.desktopMode) }
        }
    }

    fun clearBrowsingData(includeHistory: Boolean = true) {
        val ctx = getApplication<Application>()
        CookieManager.getInstance().removeAllCookies(null)
        CookieManager.getInstance().flush()
        WebStorage.getInstance().deleteAllData()
        WebViewDatabase.getInstance(ctx).clearFormData()
        webViews.values.forEach { it.clearCache(true) }
        if (includeHistory) {
            uiState = uiState.copy(history = emptyList())
            store.saveHistory(emptyList())
        }
        showNotice("Browsing data cleared")
    }

    fun requestDownloadConfirmation(
        url: String,
        userAgent: String,
        contentDisposition: String,
        mimeType: String,
        referer: String = "",
    ) {
        if (url.startsWith("blob:", ignoreCase = true)) {
            showNotice("Blob downloads are not supported yet", isError = true)
            return
        }
        val fileName = StriderDownloader.guessFileName(url, contentDisposition, mimeType)
        val resolvedMime = StriderDownloader.resolveMimeType(fileName, mimeType)
        val cookie = runCatching { CookieManager.getInstance().getCookie(url) }.getOrNull().orEmpty()
        pendingDownload = DownloadItem(
            url = url,
            fileName = fileName,
            mimeType = resolvedMime,
            userAgent = userAgent,
            cookie = cookie,
            referer = referer,
            status = DownloadStatus.QUEUED,
        )
    }

    fun cancelPendingDownload() {
        pendingDownload = null
    }

    fun confirmPendingDownload() {
        val item = pendingDownload ?: return
        pendingDownload = null
        val next = listOf(item) + uiState.downloads
        uiState = uiState.copy(downloads = next)
        store.saveDownloads(next)
        activeDownloadPopup = item.id to System.currentTimeMillis()
        startDownloadJob(item)
    }

    fun enqueueDownload(
        url: String,
        userAgent: String,
        contentDisposition: String,
        mimeType: String,
        referer: String = "",
    ) {
        if (url.startsWith("blob:", ignoreCase = true)) {
            showNotice("Blob downloads are not supported yet", isError = true)
            return
        }
        val fileName = StriderDownloader.guessFileName(url, contentDisposition, mimeType)
        val resolvedMime = StriderDownloader.resolveMimeType(fileName, mimeType)
        val cookie = runCatching { CookieManager.getInstance().getCookie(url) }.getOrNull().orEmpty()
        val item = DownloadItem(
            url = url,
            fileName = fileName,
            mimeType = resolvedMime,
            userAgent = userAgent,
            cookie = cookie,
            referer = referer,
            status = DownloadStatus.QUEUED,
        )
        val next = listOf(item) + uiState.downloads
        uiState = uiState.copy(downloads = next)
        store.saveDownloads(next)
        showNotice("Downloading $fileName")
        activeDownloadPopup = item.id to System.currentTimeMillis()
        startDownloadJob(item)
    }

    fun dismissDownloadPopup() {
        activeDownloadPopup = null
    }

    fun startDownloadFromUrl(rawUrl: String) {
        val trimmed = rawUrl.trim()
        val normalized = when {
            trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true) ||
                trimmed.startsWith("data:", ignoreCase = true) -> trimmed
            else -> "https://$trimmed"
        }
        val ua = activeWebView()?.settings?.userAgentString.orEmpty()
        enqueueDownload(normalized, ua, "", "")
    }

    private fun startDownloadJob(item: DownloadItem) {
        downloadJobs[item.id]?.cancel()
        updateDownloadItem(item.id, persist = true) {
            it.copy(status = DownloadStatus.DOWNLOADING, speedBytesPerSec = 0L, errorMessage = "")
        }
        val appCtx = getApplication<Application>()
        val customTreeUri = uiState.settings.downloadFolderUri
        DownloadNotifications.showProgress(appCtx, item.fileName, item.id, item.downloadedBytes, item.totalBytes, 0L)
        val job = viewModelScope.launch(Dispatchers.IO) {
            var lastNotifAt = 0L
            val result = StriderDownloader.download(
                context = appCtx,
                item = item,
                customTreeUri = customTreeUri,
                onProgress = { downloaded, total, speed, mime, name ->
                    val now = System.currentTimeMillis()
                    if (now - lastNotifAt >= 500L) {
                        lastNotifAt = now
                        DownloadNotifications.showProgress(appCtx, name, item.id, downloaded, total, speed)
                    }
                    launch(Dispatchers.Main) {
                        updateDownloadItem(item.id, persist = false) { current ->
                            if (current.status != DownloadStatus.DOWNLOADING) current
                            else current.copy(
                                fileName = name,
                                mimeType = mime,
                                downloadedBytes = downloaded,
                                totalBytes = total,
                                speedBytesPerSec = speed,
                            )
                        }
                    }
                },
            )
            launch(Dispatchers.Main) {
                downloadJobs.remove(item.id)
                updateDownloadItem(item.id, persist = true) { result }
                if (result.status == DownloadStatus.COMPLETED) {
                    DownloadNotifications.showCompleted(appCtx, result)
                    activeDownloadPopup = result.id to System.currentTimeMillis()
                    showNotice("Downloaded ${result.fileName}")
                } else if (result.status == DownloadStatus.FAILED) {
                    DownloadNotifications.showFailed(appCtx, result)
                    showNotice("Download failed: ${result.errorMessage}", isError = true)
                }
            }
        }
        downloadJobs[item.id] = job
    }

    fun pauseDownload(id: String) {
        downloadJobs.remove(id)?.cancel()
        DownloadNotifications.cancel(getApplication(), id)
        updateDownloadItem(id, persist = true) {
            it.copy(status = DownloadStatus.PAUSED, speedBytesPerSec = 0L)
        }
    }

    fun resumeDownload(id: String) {
        val item = uiState.downloads.firstOrNull { it.id == id } ?: return
        activeDownloadPopup = item.id to System.currentTimeMillis()
        startDownloadJob(item)
    }

    fun cancelDownload(id: String) {
        downloadJobs.remove(id)?.cancel()
        DownloadNotifications.cancel(getApplication(), id)
        StriderDownloader.deletePartial(getApplication(), id)
        updateDownloadItem(id, persist = true) {
            it.copy(status = DownloadStatus.CANCELLED, speedBytesPerSec = 0L)
        }
    }

    fun deleteDownload(id: String, deleteFile: Boolean) {
        downloadJobs.remove(id)?.cancel()
        DownloadNotifications.cancel(getApplication(), id)
        val target = uiState.downloads.firstOrNull { it.id == id }
        StriderDownloader.deletePartial(getApplication(), id)
        if (deleteFile && target != null) {
            StriderDownloader.deleteMediaEntry(getApplication(), target.uriString)
        }
        val next = uiState.downloads.filterNot { it.id == id }
        uiState = uiState.copy(downloads = next)
        store.saveDownloads(next)
    }

    fun clearFinishedDownloads() {
        val appCtx = getApplication<Application>()
        val remaining = uiState.downloads.filter { item ->
            val keep = item.status == DownloadStatus.DOWNLOADING || item.status == DownloadStatus.QUEUED
            if (!keep) StriderDownloader.deletePartial(appCtx, item.id)
            keep
        }
        uiState = uiState.copy(downloads = remaining)
        store.saveDownloads(remaining)
    }

    fun openDownload(item: DownloadItem) {
        if (!StriderDownloader.openFile(getApplication(), item)) {
            showNotice("No app available to open ${item.fileName}", isError = true)
        }
    }

    fun shareDownload(item: DownloadItem) {
        if (!StriderDownloader.shareFile(getApplication(), item)) {
            showNotice("Could not share ${item.fileName}", isError = true)
        }
    }

    private fun updateDownloadItem(
        id: String,
        persist: Boolean,
        transform: (DownloadItem) -> DownloadItem,
    ) {
        val next = uiState.downloads.map { if (it.id == id) transform(it) else it }
        uiState = uiState.copy(downloads = next)
        if (persist) store.saveDownloads(next)
    }

    // ---- Backup & restore ----
    fun buildBackupJson(): String = store.exportBackup(
        settings = uiState.settings,
        bookmarks = uiState.bookmarks,
        shortcuts = uiState.shortcuts,
        scripts = uiState.scripts,
    )

    fun restoreFromBackupJson(json: String) {
        runCatching {
            val data = store.importBackup(json)
            data.settings?.let {
                store.saveSettings(it)
                uiState = uiState.copy(settings = it)
            }
            data.bookmarks?.let {
                store.saveBookmarks(it)
                uiState = uiState.copy(bookmarks = it)
            }
            data.shortcuts?.let {
                store.saveShortcuts(it)
                uiState = uiState.copy(shortcuts = it)
            }
            data.scripts?.let {
                store.saveScripts(it)
                uiState = uiState.copy(scripts = it)
            }
            applyWebViewSettingsToAll()
            showNotice("Backup restored")
        }.onFailure {
            showNotice("Invalid backup file", isError = true)
        }
    }

    fun onAppExit() {
        persistStats()
        if (uiState.settings.clearOnExit) {
            store.clearSavedTabs()
            clearAllPreviewFiles()
            clearBrowsingData(includeHistory = true)
        }
    }

    override fun onCleared() {
        persistStats()
        downloadJobs.values.forEach { it.cancel() }
        downloadJobs.clear()
        webViews.values.forEach { it.destroy() }
        webViews.clear()
        super.onCleared()
    }
}
