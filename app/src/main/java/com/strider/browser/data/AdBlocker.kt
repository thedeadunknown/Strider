package com.strider.browser.data

import android.content.Context
import android.net.Uri
import android.util.Base64
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import org.json.JSONObject
import org.mlm.adblock.AdblockEngine
import org.mlm.adblock.RequestTypeMapper
import java.io.ByteArrayInputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.locks.ReentrantReadWriteLock
import kotlin.concurrent.read
import kotlin.concurrent.write

/**
 * Brave-grade ad & tracker blocker powered by Brave's open-source `adblock-rust` engine (0.13.x).
 *
 * Features:
 * - Full ABP/uBlock/Brave network filtering (`$third-party`, `$script`, `$redirect`, `$important`, `@@` exceptions)
 * - Cosmetic element-hiding CSS (`cos.css()`) and Brave scriptlets (`+js(...)`)
 * - Instant startup via serialized binary cache (`filesDir/adblock/engine.bin`)
 * - Offline baseline rules bundled in `assets/adblock/brave-base.txt`
 * - Background auto-update from EasyList, EasyPrivacy, uBlock Origin Filters, Brave lists, and Peter Lowe
 */
object AdBlocker {

    private data class FilterSource(
        val fileName: String,
        val url: String,
    )

    private val filterSources = listOf(
        FilterSource("easylist.txt", "https://easylist-downloads.adblockplus.org/easylist.txt"),
        FilterSource("easyprivacy.txt", "https://easylist.to/easylist/easyprivacy.txt"),
        FilterSource("ublock-filters.txt", "https://raw.githubusercontent.com/uBlockOrigin/uAssets/master/filters/filters.txt"),
        FilterSource("brave-specific.txt", "https://raw.githubusercontent.com/brave/adblock-lists/master/brave-lists/brave-specific.txt"),
        FilterSource("brave-android-specific.txt", "https://raw.githubusercontent.com/brave/adblock-lists/master/brave-lists/brave-android-specific.txt"),
        FilterSource("brave-unbreak.txt", "https://raw.githubusercontent.com/brave/adblock-lists/master/brave-unbreak.txt"),
        FilterSource("pgl-adservers.txt", "https://pgl.yoyo.org/adservers/serverlist.php?hostformat=adblockplus&showintro=0&mimetype=plaintext"),
    )

    private const val UPDATE_INTERVAL_MS = 24L * 60L * 60L * 1000L
    private const val BASE_ASSET = "adblock/brave-base.txt"
    private const val RESOURCES_ASSET = "adblock/resources.json"

    private val lock = ReentrantReadWriteLock()
    private var engine: AdblockEngine? = null
    private var resourcesJson: String? = null
    private val initialized = AtomicBoolean(false)
    private val updating = AtomicBoolean(false)

    @Volatile
    var statusText: String = "Brave adblock-rust · initializing…"
        private set

    @Volatile
    var isUpdating: Boolean = false
        private set

    private val defaultBlockedHosts: Set<String> = hashSetOf(
        // Fast pre-engine fallback while Rust finishes first compile
        "doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        "google-analytics.com",
        "googletagmanager.com",
        "googletagservices.com",
        "adservice.google.com",
        "pagead2.googlesyndication.com",
        "tpc.googlesyndication.com",
        "2mdn.net",
        "connect.facebook.net",
        "pixel.facebook.com",
        "analytics.tiktok.com",
        "ads.tiktok.com",
        "ads-twitter.com",
        "analytics.twitter.com",
        "snap.licdn.com",
        "tr.snapchat.com",
        "ct.pinterest.com",
        "amazon-adsystem.com",
        "adnxs.com",
        "rubiconproject.com",
        "pubmatic.com",
        "openx.net",
        "casalemedia.com",
        "criteo.com",
        "criteo.net",
        "taboola.com",
        "outbrain.com",
        "mgid.com",
        "revcontent.com",
        "adsrvr.org",
        "adform.net",
        "media.net",
        "smartadserver.com",
        "teads.tv",
        "triplelift.com",
        "moatads.com",
        "doubleverify.com",
        "adsafeprotected.com",
        "exoclick.com",
        "popads.net",
        "popcash.net",
        "propellerads.com",
        "adsterra.com",
        "hotjar.com",
        "clarity.ms",
        "mixpanel.com",
        "amplitude.com",
        "scorecardresearch.com",
        "quantserve.com",
        "demdex.net",
        "omtrdc.net",
        "appsflyer.com",
        "adjust.com",
        "branch.io",
        "bat.bing.com",
        "mc.yandex.ru",
    )

    private val emptyBytes = ByteArray(0)

    data class InterceptResult(
        val blocked: Boolean,
        val response: WebResourceResponse?,
    )

    fun emptyResponse(mimeType: String = "text/plain"): WebResourceResponse =
        WebResourceResponse(mimeType, "UTF-8", ByteArrayInputStream(emptyBytes))

    fun normalizeHost(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        return raw.trim().lowercase().removePrefix("www.")
    }

    /**
     * Initializes the Brave `adblock-rust` engine off the main thread.
     * Safe to call multiple times.
     */
    fun init(context: Context, onStatusChanged: ((String) -> Unit)? = null) {
        if (!initialized.compareAndSet(false, true)) return
        val appCtx = context.applicationContext
        val dir = File(appCtx.filesDir, "adblock").apply { mkdirs() }
        val binFile = File(dir, "engine.bin")
        val metaFile = File(dir, "meta.json")

        val loadedResources = runCatching {
            appCtx.assets.open(RESOURCES_ASSET).bufferedReader().use { it.readText() }
        }.getOrNull()
        resourcesJson = loadedResources

        // 1. Try fast binary cache first (full EasyList + EasyPrivacy + uBlock + Brave).
        val loadedFromCache = if (binFile.exists() && binFile.length() > 1024L) {
            runCatching {
                val candidate = AdblockEngine.create()
                val ok = candidate.deserializeFrom(binFile)
                if (ok) {
                    if (!loadedResources.isNullOrEmpty()) {
                        candidate.loadResources(loadedResources)
                    }
                    swapEngine(candidate)
                    val meta = readMeta(metaFile)
                    val count = meta.optInt("listCount", filterSources.size)
                    statusText = "Brave adblock-rust · $count lists active"
                    onStatusChanged?.invoke(statusText)
                    true
                } else {
                    candidate.close()
                    false
                }
            }.getOrDefault(false)
        } else {
            false
        }

        // 2. If no binary cache yet, compile bundled Brave baseline immediately so offline launch works.
        if (!loadedFromCache) {
            runCatching {
                val baseRules = appCtx.assets.open(BASE_ASSET).bufferedReader().use { it.readText() }
                val candidate = AdblockEngine.create()
                if (candidate.loadFilterList(baseRules)) {
                    if (!loadedResources.isNullOrEmpty()) {
                        candidate.loadResources(loadedResources)
                    }
                    swapEngine(candidate)
                    statusText = "Brave adblock-rust · baseline active"
                    onStatusChanged?.invoke(statusText)
                } else {
                    candidate.close()
                }
            }.onFailure {
                statusText = "Fallback host blocker active"
                onStatusChanged?.invoke(statusText)
            }
        }

        // 3. Auto-update full lists in the background if never updated or older than 24 hours.
        val lastUpdated = readMeta(metaFile).optLong("updatedAt", 0L)
        if (!loadedFromCache || System.currentTimeMillis() - lastUpdated > UPDATE_INTERVAL_MS) {
            refreshFilters(appCtx, force = false, onStatusChanged = onStatusChanged)
        }
    }

    /**
     * Downloads fresh EasyList, EasyPrivacy, uBlock Origin Filters, Brave lists, and Peter Lowe's list,
     * compiles them into a single `adblock-rust` engine, serializes to `engine.bin`, and atomically swaps it in.
     * Returns true if at least one list downloaded and compiled successfully.
     */
    fun refreshFilters(
        context: Context,
        force: Boolean = true,
        onStatusChanged: ((String) -> Unit)? = null,
    ): Boolean {
        if (!updating.compareAndSet(false, true)) return false
        isUpdating = true
        val prevStatus = statusText
        statusText = "Updating Brave & EasyList filters…"
        onStatusChanged?.invoke(statusText)

        return try {
            val appCtx = context.applicationContext
            val dir = File(appCtx.filesDir, "adblock").apply { mkdirs() }
            val binFile = File(dir, "engine.bin")
            val metaFile = File(dir, "meta.json")

            var fetchedCount = 0
            val combined = StringBuilder(4 * 1024 * 1024)

            // Always include bundled Brave baseline as a floor.
            runCatching {
                appCtx.assets.open(BASE_ASSET).bufferedReader().use {
                    combined.append(it.readText()).append('\n')
                }
            }

            for (source in filterSources) {
                val targetFile = File(dir, source.fileName)
                val shouldFetch = force || !targetFile.exists() || targetFile.length() == 0L ||
                    (System.currentTimeMillis() - targetFile.lastModified() > UPDATE_INTERVAL_MS)
                val content = if (shouldFetch) {
                    downloadText(source.url)?.also { text ->
                        if (text.length > 100) {
                            runCatching { targetFile.writeText(text) }
                        }
                    } ?: runCatching { targetFile.takeIf { it.exists() }?.readText() }.getOrNull()
                } else {
                    runCatching { targetFile.readText() }.getOrNull()
                }

                if (!content.isNullOrBlank() && content.length > 100) {
                    combined.append("! ").append(source.fileName).append('\n')
                    combined.append(content).append('\n')
                    fetchedCount++
                }
            }

            if (fetchedCount == 0) {
                statusText = prevStatus
                onStatusChanged?.invoke(statusText)
                return false
            }

            val candidate = AdblockEngine.create()
            val loaded = candidate.loadFilterList(combined.toString())
            if (!loaded) {
                candidate.close()
                statusText = prevStatus
                onStatusChanged?.invoke(statusText)
                return false
            }

            // Persist binary engine BEFORE loading resources (resources aren't serialized).
            candidate.serializeTo(binFile)

            val res = resourcesJson ?: runCatching {
                appCtx.assets.open(RESOURCES_ASSET).bufferedReader().use { it.readText() }
            }.getOrNull()?.also { resourcesJson = it }
            if (!res.isNullOrEmpty()) {
                candidate.loadResources(res)
            }

            swapEngine(candidate)

            val meta = JSONObject().apply {
                put("updatedAt", System.currentTimeMillis())
                put("listCount", fetchedCount)
            }
            runCatching { metaFile.writeText(meta.toString()) }

            statusText = "Brave adblock-rust · $fetchedCount lists active"
            onStatusChanged?.invoke(statusText)
            true
        } catch (_: Throwable) {
            statusText = prevStatus
            onStatusChanged?.invoke(statusText)
            false
        } finally {
            isUpdating = false
            updating.set(false)
        }
    }

    private fun swapEngine(next: AdblockEngine) {
        val old = lock.write {
            val prev = engine
            engine = next
            prev
        }
        // Safe to close old engine after write lock releases — no reader holds it.
        runCatching { old?.close() }
    }

    private fun downloadText(urlStr: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 20_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "StriderBrowser/1.0 (Android)")
            }
            if (conn.responseCode !in 200..299) return null
            conn.inputStream.bufferedReader().use { it.readText() }
        } catch (_: Throwable) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun readMeta(file: File): JSONObject = runCatching {
        if (file.exists()) JSONObject(file.readText()) else JSONObject()
    }.getOrDefault(JSONObject())

    /**
     * Checks a WebView resource request using Brave's `adblock-rust` engine.
     * Supports network blocking, `$important`, `@@` exceptions, and `$redirect` resource stubs.
     */
    fun interceptRequest(
        request: WebResourceRequest,
        pageUrl: String?,
        pageHost: String?,
        enabled: Boolean,
        allowlistedHosts: Set<String>,
        customBlockHosts: Set<String>,
    ): InterceptResult {
        if (!enabled) return InterceptResult(false, null)
        val reqUri = request.url ?: return InterceptResult(false, null)
        val scheme = reqUri.scheme?.lowercase() ?: return InterceptResult(false, null)
        if (scheme != "http" && scheme != "https") return InterceptResult(false, null)

        val normalizedPage = normalizeHost(pageHost ?: runCatching { Uri.parse(pageUrl).host }.getOrNull())
        if (normalizedPage.isNotEmpty() && matchesSet(normalizedPage, allowlistedHosts)) {
            return InterceptResult(false, null)
        }

        val reqHost = normalizeHost(reqUri.host)
        if (reqHost.isEmpty()) return InterceptResult(false, null)

        // Custom user blocklist always takes immediate priority (even across reloads before list rebuild).
        if (matchesSet(reqHost, customBlockHosts)) {
            return InterceptResult(true, emptyResponse(mimeForType(requestType(reqUri, request))))
        }

        // Skip blocking the top-level document navigation itself.
        if (request.isForMainFrame) {
            return InterceptResult(false, null)
        }

        val type = requestType(reqUri, request)
        val sourceUrl = pageUrl?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
            ?: if (normalizedPage.isNotEmpty()) "https://$normalizedPage/" else reqUri.toString()

        val decision = lock.read {
            engine?.checkNetworkRequest(reqUri.toString(), sourceUrl, type)
        }

        if (decision != null) {
            if (decision.exception && !decision.important) {
                return InterceptResult(false, null)
            }
            if (!decision.redirect.isNullOrBlank()) {
                val redirectResponse = decodeDataUri(decision.redirect!!)
                if (redirectResponse != null) {
                    return InterceptResult(true, redirectResponse)
                }
            }
            if (decision.matched) {
                return InterceptResult(true, emptyResponse(mimeForType(type)))
            }
            return InterceptResult(false, null)
        }

        // Pre-engine fallback during the first few milliseconds before Rust finishes initial load.
        if (normalizedPage.isNotEmpty() && (reqHost == normalizedPage || reqHost.endsWith(".$normalizedPage"))) {
            return InterceptResult(false, null)
        }
        return if (matchesSet(reqHost, defaultBlockedHosts)) {
            InterceptResult(true, emptyResponse(mimeForType(type)))
        } else {
            InterceptResult(false, null)
        }
    }

    /**
     * Injects Brave `adblock-rust` cosmetic element-hiding CSS and scriptlets into the given WebView.
     */
    fun injectCosmetics(
        webView: WebView,
        pageUrl: String,
        enabled: Boolean,
        allowlistedHosts: Set<String>,
        includeScriptlets: Boolean = true,
    ) {
        if (!enabled) return
        if (!pageUrl.startsWith("http://") && !pageUrl.startsWith("https://")) return
        val normalizedPage = normalizeHost(runCatching { Uri.parse(pageUrl).host }.getOrNull())
        if (normalizedPage.isNotEmpty() && matchesSet(normalizedPage, allowlistedHosts)) return

        val cos = lock.read {
            engine?.cosmeticResources(pageUrl)
        } ?: return

        val css = if (cos.selectors.isNotEmpty()) cos.css() else ""
        if (css.isNotBlank()) {
            val quotedCss = JSONObject.quote(css)
            val cssJs = """
                (function(){
                  var id = 'strider-brave-cosmetic';
                  var el = document.getElementById(id);
                  if(!el){
                    el = document.createElement('style');
                    el.id = id;
                    (document.head || document.documentElement).appendChild(el);
                  }
                  if(el.textContent !== $quotedCss){ el.textContent = $quotedCss; }
                })();
            """.trimIndent()
            webView.evaluateJavascript(cssJs, null)
        }

        if (includeScriptlets && cos.js.isNotBlank()) {
            val wrapped = "(function(){try{\n${cos.js}\n}catch(e){}})();"
            webView.evaluateJavascript(wrapped, null)
        }
    }

    private fun requestType(reqUri: Uri, request: WebResourceRequest): String {
        val accept = request.requestHeaders?.entries
            ?.firstOrNull { it.key.equals("Accept", ignoreCase = true) }
            ?.value
        return RequestTypeMapper.from(reqUri, accept)
    }

    private fun mimeForType(type: String): String = when (type) {
        "script" -> "application/javascript"
        "stylesheet" -> "text/css"
        "image" -> "image/gif"
        "xmlhttprequest" -> "text/plain"
        "subdocument" -> "text/html"
        else -> "text/plain"
    }

    private fun decodeDataUri(uri: String): WebResourceResponse? {
        if (!uri.startsWith("data:")) return null
        return runCatching {
            val comma = uri.indexOf(',')
            if (comma < 0) return null
            val meta = uri.substring(5, comma)
            val payload = uri.substring(comma + 1)
            val isBase64 = meta.contains(";base64", ignoreCase = true)
            val mime = meta.substringBefore(';').ifBlank { "text/plain" }
            val bytes = if (isBase64) {
                Base64.decode(payload, Base64.DEFAULT)
            } else {
                URLDecoder.decode(payload, "UTF-8").toByteArray(Charsets.UTF_8)
            }
            WebResourceResponse(mime, "UTF-8", ByteArrayInputStream(bytes))
        }.getOrNull()
    }

    private fun matchesSet(host: String, rules: Set<String>): Boolean {
        if (rules.isEmpty()) return false
        var candidate = host
        while (true) {
            if (rules.contains(candidate)) return true
            val dot = candidate.indexOf('.')
            if (dot < 0 || dot == candidate.lastIndex) return false
            candidate = candidate.substring(dot + 1)
        }
    }
}
