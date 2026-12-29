package com.strider.browser.model

import java.util.UUID

// Exact TrueColorOS ThemeMode & KeyColorOptions
enum class ThemeMode(val label: String) {
    SYSTEM("Follow system"),
    LIGHT("Light"),
    DARK("Dark"),
}

data class KeyColorOption(
    val name: String,
    val argb: Int,
)

val KeyColorOptions = listOf(
    KeyColorOption("Default", 0),
    KeyColorOption("Blue", 0xFF3182F6.toInt()),
    KeyColorOption("Green", 0xFF29A857.toInt()),
    KeyColorOption("Purple", 0xFF8B5CF6.toInt()),
    KeyColorOption("Amber", 0xFFE58E26.toInt()),
    KeyColorOption("Red", 0xFFE5484D.toInt()),
    KeyColorOption("Teal", 0xFF14A39A.toInt()),
)

enum class ToolbarPosition(val label: String) {
    BOTTOM("Bottom"),
    TOP("Top"),
}

enum class CornerStyle(val label: String) {
    SQUIRCLE("Squircle"),
    RECTANGLE("Rectangle"),
}

enum class SearchEngine(val label: String, val searchUrl: String, val homeUrl: String) {
    DUCKDUCKGO("DuckDuckGo", "https://duckduckgo.com/?q=%s", "https://duckduckgo.com"),
    GOOGLE("Google", "https://www.google.com/search?q=%s", "https://www.google.com"),
    BRAVE("Brave", "https://search.brave.com/search?q=%s", "https://search.brave.com"),
    BING("Bing", "https://www.bing.com/search?q=%s", "https://www.bing.com"),
    ECOSIA("Ecosia", "https://www.ecosia.org/search?q=%s", "https://www.ecosia.org"),
    CUSTOM("Custom", "https://duckduckgo.com/?q=%s", "https://duckduckgo.com"),
}

enum class UserAgentPreset(val label: String, val userAgent: String?) {
    DEFAULT("Android default", null),
    DESKTOP(
        "Desktop Chrome",
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Safari/537.36",
    ),
    IOS_SAFARI(
        "Safari iOS",
        "Mozilla/5.0 (iPhone; CPU iPhone OS 18_3 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.3 Mobile/15E148 Safari/604.1",
    ),
    FIREFOX(
        "Firefox Android",
        "Mozilla/5.0 (Android 15; Mobile; rv:136.0) Gecko/136.0 Firefox/136.0",
    ),
    CUSTOM("Custom", null),
}

enum class ScriptType(val label: String) {
    CSS("CSS"),
    JS("JavaScript"),
}

enum class DownloadStatus(val label: String) {
    QUEUED("Queued"),
    DOWNLOADING("Downloading"),
    PAUSED("Paused"),
    COMPLETED("Completed"),
    FAILED("Failed"),
    CANCELLED("Cancelled"),
}

data class DownloadItem(
    val id: String = UUID.randomUUID().toString(),
    val url: String,
    val fileName: String,
    val mimeType: String = "application/octet-stream",
    val userAgent: String = "",
    val cookie: String = "",
    val referer: String = "",
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = -1L,
    val speedBytesPerSec: Long = 0L,
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val uriString: String = "",
    val errorMessage: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

data class Bookmark(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val url: String,
    val createdAt: Long = System.currentTimeMillis(),
)

data class HistoryItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val url: String,
    val visitedAt: Long = System.currentTimeMillis(),
)

data class Shortcut(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val url: String,
)

data class UserScript(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val type: ScriptType,
    val hostPattern: String = "*",
    val code: String,
    val enabled: Boolean = true,
)

data class TabState(
    val id: String = UUID.randomUUID().toString(),
    val url: String = "",
    val title: String = "New tab",
    val isIncognito: Boolean = false,
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val blockedCount: Int = 0,
    val desktopMode: Boolean = false,
) {
    val isStartPage: Boolean get() = url.isBlank()
    val host: String
        get() = if (url.isBlank()) {
            "Start page"
        } else {
            runCatching {
                android.net.Uri.parse(url).host?.removePrefix("www.") ?: url
            }.getOrDefault(url)
        }
}

data class BrowserSettings(
    // Exact TrueColorOS KSU v3.3.2 appearance defaults
    val themeMode: ThemeMode = ThemeMode.DARK,
    val monetEnabled: Boolean = false,
    val keyColor: Int = 0,
    val pureBlack: Boolean = false,
    val blurEnabled: Boolean = true,
    val blurIntensity: Int = 7,
    val statusBarBlur: Boolean = true,
    val liquidGlassEnabled: Boolean = true,
    val floatingBottomBar: Boolean = false,
    val cornerStyle: CornerStyle = CornerStyle.SQUIRCLE,
    // Browser customization
    val toolbarPosition: ToolbarPosition = ToolbarPosition.BOTTOM,
    val autoHideBars: Boolean = false,
    val tinySearchBar: Boolean = false,
    val showHomepageSearchBar: Boolean = true,
    val searchEngine: SearchEngine = SearchEngine.DUCKDUCKGO,
    val customSearchUrl: String = "https://duckduckgo.com/?q=%s",
    val customHomepage: String = "",
    val downloadFolderUri: String = "",
    val downloadFolderLabel: String = "Downloads",
    val restoreTabsOnRestart: Boolean = true,
    val predictiveGestures: Boolean = true,
    val userAgentPreset: UserAgentPreset = UserAgentPreset.DEFAULT,
    val customUserAgent: String = "",
    // Privacy & web controls
    val adBlockEnabled: Boolean = true,
    val blockPopups: Boolean = true,
    val javascriptEnabled: Boolean = true,
    val loadImages: Boolean = true,
    val acceptCookies: Boolean = true,
    val thirdPartyCookies: Boolean = false,
    val doNotTrack: Boolean = true,
    val forceDarkWeb: Boolean = false,
    val clearOnExit: Boolean = false,
    val pullToRefresh: Boolean = true,
    val totalAdsBlocked: Long = 0L,
    val allowlistedHosts: Set<String> = emptySet(),
    val customBlockHosts: Set<String> = emptySet(),
)

data class Notice(
    val text: String,
    val isError: Boolean = false,
)

data class FindState(
    val active: Boolean = false,
    val query: String = "",
    val currentMatch: Int = 0,
    val totalMatches: Int = 0,
)

data class BrowserUiState(
    val tabs: List<TabState> = listOf(TabState()),
    val activeTabId: String = tabs.first().id,
    val settings: BrowserSettings = BrowserSettings(),
    val bookmarks: List<Bookmark> = emptyList(),
    val history: List<HistoryItem> = emptyList(),
    val shortcuts: List<Shortcut> = emptyList(),
    val scripts: List<UserScript> = emptyList(),
    val downloads: List<DownloadItem> = emptyList(),
    val findState: FindState = FindState(),
    val addressEditorOpen: Boolean = false,
    val menuSheetOpen: Boolean = false,
    val notice: Notice? = null,
    val barsHiddenByScroll: Boolean = false,
) {
    val activeTab: TabState
        get() = tabs.firstOrNull { it.id == activeTabId } ?: tabs.first()
}

val DefaultShortcuts = listOf(
    Shortcut(title = "DuckDuckGo", url = "https://duckduckgo.com"),
    Shortcut(title = "Wikipedia", url = "https://en.m.wikipedia.org"),
    Shortcut(title = "GitHub", url = "https://github.com"),
    Shortcut(title = "YouTube", url = "https://m.youtube.com"),
    Shortcut(title = "Reddit", url = "https://old.reddit.com"),
    Shortcut(title = "Hacker News", url = "https://news.ycombinator.com"),
)
