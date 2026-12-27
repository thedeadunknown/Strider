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
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.locks.ReentrantReadWriteLock
import kotlin.concurrent.read
import kotlin.concurrent.write

/**
 * Brave-grade ad & tracker blocker powered by Brave's open-source `adblock-rust` engine (0.13.x).
 *
 * Two-layer protection matching Brave Shields:
 * 1. Network layer (`shouldInterceptRequest`): returns HTTP 403 + aborting stream (instead of 200 OK)
 *    for hard-blocked resources, and serves decoded `data:` stubs only for genuine `$redirect` rules.
 * 2. Document-start JS layer (`StriderShields`): intercepts `fetch` (including `mode: 'no-cors'`),
 *    `XMLHttpRequest`, and `navigator.sendBeacon` before page scripts run so blocked probes actually
 *    reject like Brave's native `net::ERR_BLOCKED_BY_CLIENT`.
 * Plus cosmetic element-hiding CSS (`cos.css()`) and Brave `+js(...)` scriptlets.
 */
object AdBlocker {

    private data class FilterSource(
        val fileName: String,
        val url: String,
    )

    private const val ENGINE_CACHE_VERSION = 3

    private val filterSources = listOf(
        FilterSource("easylist.txt", "https://easylist-downloads.adblockplus.org/easylist.txt"),
        FilterSource("easyprivacy.txt", "https://easylist.to/easylist/easyprivacy.txt"),
        FilterSource("ublock-filters.txt", "https://raw.githubusercontent.com/uBlockOrigin/uAssets/master/filters/filters.txt"),
        FilterSource("ublock-quick-fixes.txt", "https://raw.githubusercontent.com/uBlockOrigin/uAssets/master/filters/quick-fixes.txt"),
        FilterSource("ublock-privacy.txt", "https://raw.githubusercontent.com/uBlockOrigin/uAssets/master/filters/privacy.txt"),
        FilterSource("ublock-badware.txt", "https://raw.githubusercontent.com/uBlockOrigin/uAssets/master/filters/badware.txt"),
        FilterSource("adguard-dns.txt", "https://adguardteam.github.io/AdGuardSDNSFilter/Filters/filter.txt"),
        FilterSource("brave-specific.txt", "https://raw.githubusercontent.com/brave/adblock-lists/master/brave-lists/brave-specific.txt"),
        FilterSource("brave-android-specific.txt", "https://raw.githubusercontent.com/brave/adblock-lists/master/brave-lists/brave-android-specific.txt"),
        FilterSource("brave-unbreak.txt", "https://raw.githubusercontent.com/brave/adblock-lists/master/brave-unbreak.txt"),
        FilterSource("pgl-adservers.txt", "https://pgl.yoyo.org/adservers/serverlist.php?hostformat=adblockplus&showintro=0&mimetype=plaintext"),
    )

    private const val UPDATE_INTERVAL_MS = 24L * 60L * 60L * 1000L
    private const val BASE_ASSET = "adblock/brave-base.txt"
    private const val RESOURCES_ASSET = "adblock/resources.json"

    /**
     * Injected at document-start via `WebViewCompat.addDocumentStartJavaScript` (with `onPageStarted`
     * fallback). Mirrors Brave's `net::ERR_BLOCKED_BY_CLIENT` for `fetch`, `XHR`, and `sendBeacon`,
     * including `mode: 'no-cors'` requests where Android WebView's `shouldInterceptRequest` cannot
     * directly return a network error status.
     */
    const val DOCUMENT_START_SHIELD_JS: String = """
(function(){
  if (window.__striderShieldInstalled || !window.__striderShields) return;
  window.__striderShieldInstalled = true;
  var bridge = window.__striderShields;
  function shieldActive() {
    try { return typeof bridge.isShieldEnabled !== 'function' || !!bridge.isShieldEnabled(location.href); }
    catch (e) { return true; }
  }
  function resolveUrl(input) {
    try {
      if (typeof input === 'string') return new URL(input, location.href).href;
      if (input && typeof input.url === 'string') return new URL(input.url, location.href).href;
    } catch (e) {}
    return '';
  }
  function isBlocked(url, type) {
    try {
      if (!url || (url.indexOf('http://') !== 0 && url.indexOf('https://') !== 0)) return false;
      return !!bridge.shouldBlock(url, location.href, type);
    } catch (e) {
      return false;
    }
  }

  var isYouTube = /(^|\.)youtube(-nocookie)?\.com$/i.test(location.hostname || '');
  var ytAdKeys = ['adPlacements', 'playerAds', 'adSlots'];
  var ytAdRenderers = {
    adSlotRenderer: 1,
    promotedSparklesWebRenderer: 1,
    promotedSparklesTextSearchRenderer: 1,
    promotedVideoRenderer: 1,
    displayAdRenderer: 1,
    bannerPromoRenderer: 1,
    inFeedAdLayoutRenderer: 1,
    statementBannerRenderer: 1,
    mastheadAdRenderer: 1,
    companionAdRenderer: 1,
    playerLegacyDesktopWatchAdsRenderer: 1,
    searchPyvRenderer: 1
  };
  var ytApiRe = /\/youtubei\/v1\/(player|next|browse|search)(\?|$)/i;
  var ytMediaSafeRe = /(^|\.)googlevideo\.com$/i;

  function hasAdRenderer(item) {
    if (!item || typeof item !== 'object') return false;
    for (var k in ytAdRenderers) {
      if (Object.prototype.hasOwnProperty.call(item, k)) return true;
    }
    var r = item.richItemRenderer && item.richItemRenderer.content;
    if (r && typeof r === 'object') {
      for (var k2 in ytAdRenderers) {
        if (Object.prototype.hasOwnProperty.call(r, k2)) return true;
      }
    }
    return false;
  }

  function stripYtPlayerAds(obj) {
    if (!obj || typeof obj !== 'object') return obj;
    try {
      if ('adPlacements' in obj) obj.adPlacements = [];
      if ('playerAds' in obj) obj.playerAds = [];
      if ('adSlots' in obj) obj.adSlots = [];
      if (obj.playerResponse && typeof obj.playerResponse === 'object') {
        stripYtPlayerAds(obj.playerResponse);
      }
    } catch (e) {}
    return obj;
  }

  function stripYtFeedAds(obj, depth) {
    if (!obj || typeof obj !== 'object' || depth > 7) return obj;
    if (Array.isArray(obj)) {
      for (var i = obj.length - 1; i >= 0; i--) {
        if (hasAdRenderer(obj[i])) obj.splice(i, 1);
        else stripYtFeedAds(obj[i], depth + 1);
      }
      return obj;
    }
    if ('adPlacements' in obj) obj.adPlacements = [];
    if ('playerAds' in obj) obj.playerAds = [];
    if ('adSlots' in obj) obj.adSlots = [];
    var keys = Object.keys(obj);
    for (var m = 0; m < keys.length; m++) {
      var k = keys[m];
      if (k === 'streamingData' || k === 'videoDetails' || k === 'captions' || k === 'microformat') continue;
      var val = obj[k];
      if (val && typeof val === 'object') stripYtFeedAds(val, depth + 1);
    }
    return obj;
  }

  if (isYouTube && shieldActive()) {
    // 1. Intercept ytInitialPlayerResponse cleanly (only empties ad arrays, never touches streamingData)
    try {
      var _ytPR = window.ytInitialPlayerResponse;
      if (_ytPR) stripYtPlayerAds(_ytPR);
      Object.defineProperty(window, 'ytInitialPlayerResponse', {
        configurable: true,
        get: function() { return _ytPR; },
        set: function(v) {
          _ytPR = v && typeof v === 'object' ? stripYtPlayerAds(v) : v;
        }
      });
    } catch (e) {}

    // 2. Inject YouTube cosmetic CSS immediately
    function injectYtCss() {
      if (!shieldActive()) return;
      var id = 'strider-yt-cosmetic';
      if (document.getElementById(id)) return;
      var root = document.head || document.documentElement;
      if (!root) return;
      var st = document.createElement('style');
      st.id = id;
      st.textContent = [
        '.video-ads, .ytp-ad-module, .ytp-ad-overlay-container, .ytp-ad-message-container,',
        'ytm-promoted-sparkles-web-renderer, ytm-promoted-video-renderer, ytm-companion-ad-renderer,',
        'ytm-banner-promo-renderer, ytm-statement-banner-renderer, ytm-mealbar-promo-renderer,',
        'ytd-ad-slot-renderer, ytd-in-feed-ad-layout-renderer, ytd-banner-promo-renderer,',
        'ytd-masthead-ad-v3-renderer, ytd-promoted-sparkles-web-renderer, ytd-display-ad-renderer,',
        'ytd-player-legacy-desktop-watch-ads-renderer, ad-slot-renderer, #masthead-ad, #player-ads',
        '{ display: none !important; }'
      ].join(' ');
      root.appendChild(st);
    }
    injectYtCss();

    // 3. Safety net: auto-mute, fast-forward, and auto-skip ONLY real short ad clips
    var ytAdActive = false;
    var prevMuted = false;
    var prevRate = 1;
    function skipYtAdIfPlaying() {
      if (!shieldActive()) return;
      injectYtCss();
      var skipBtns = document.querySelectorAll(
        '.ytp-skip-ad-button, .ytp-ad-skip-button, .ytp-ad-skip-button-modern, ' +
        '.ytp-ad-overlay-close-button, button[class*="skip-ad"]'
      );
      for (var i = 0; i < skipBtns.length; i++) {
        try { skipBtns[i].click(); } catch (e) {}
      }
      var player = document.querySelector('.html5-video-player');
      var adShowing = player && (player.classList.contains('ad-showing') || player.classList.contains('ad-interrupting'));
      var video = document.querySelector('video');
      if (adShowing && video && video.readyState >= 2 && isFinite(video.duration) && video.duration > 0 && video.duration <= 180) {
        if (!ytAdActive) {
          ytAdActive = true;
          prevMuted = video.muted;
          prevRate = video.playbackRate || 1;
        }
        try {
          video.muted = true;
          video.playbackRate = 16;
          if (video.currentTime < video.duration - 0.1) {
            video.currentTime = video.duration;
          }
        } catch (e) {}
      } else if (ytAdActive && video) {
        ytAdActive = false;
        try {
          video.muted = prevMuted;
          video.playbackRate = prevRate;
        } catch (e) {}
      }
    }
    setInterval(skipYtAdIfPlaying, 250);
  }

  var origFetch = window.fetch;
  if (typeof origFetch === 'function') {
    window.fetch = function(input, init) {
      var u = resolveUrl(input);
      var isMediaSafe = false;
      try {
        isMediaSafe = ytMediaSafeRe.test(new URL(u).hostname) || (isYouTube && ytApiRe.test(u));
      } catch (e) {}
      if (!isMediaSafe && isBlocked(u, 'xmlhttprequest')) {
        return Promise.reject(new TypeError('Failed to fetch'));
      }
      if (isYouTube && shieldActive() && ytApiRe.test(u)) {
        return origFetch.apply(this, arguments).then(function(resp) {
          try {
            if (!resp || !resp.ok || resp.status === 204) return resp;
            var ct = (resp.headers && resp.headers.get('content-type')) || '';
            if (ct.indexOf('json') === -1) return resp;
            return resp.clone().text().then(function(raw) {
              if (!raw || (raw.indexOf('adPlacements') === -1 && raw.indexOf('playerAds') === -1 &&
                           raw.indexOf('adSlots') === -1 && raw.indexOf('adSlotRenderer') === -1 &&
                           raw.indexOf('promotedSparkles') === -1)) {
                return resp;
              }
              var data = JSON.parse(raw);
              if (u.indexOf('/player') !== -1) stripYtPlayerAds(data);
              else stripYtFeedAds(data, 0);
              var headers = new Headers();
              resp.headers.forEach(function(v, k) {
                var kl = k.toLowerCase();
                if (kl !== 'content-length' && kl !== 'content-encoding') headers.append(k, v);
              });
              return new Response(JSON.stringify(data), {
                status: resp.status,
                statusText: resp.statusText,
                headers: headers
              });
            }).catch(function() { return resp; });
          } catch (e) {
            return resp;
          }
        });
      }
      return origFetch.apply(this, arguments);
    };
  }

  var XHR = window.XMLHttpRequest;
  if (XHR && XHR.prototype) {
    var origOpen = XHR.prototype.open;
    var origSend = XHR.prototype.send;
    XHR.prototype.open = function(method, url) {
      var resolved = resolveUrl(String(url || ''));
      this.__striderUrl = resolved;
      var safe = false;
      try {
        safe = ytMediaSafeRe.test(new URL(resolved).hostname) || (isYouTube && ytApiRe.test(resolved));
      } catch (e) {}
      this.__striderBlocked = !safe && isBlocked(resolved, 'xmlhttprequest');
      return origOpen.apply(this, arguments);
    };
    XHR.prototype.send = function() {
      if (this.__striderBlocked) {
        var self = this;
        setTimeout(function() {
          try {
            Object.defineProperty(self, 'readyState', { value: 4, configurable: true });
            Object.defineProperty(self, 'status', { value: 0, configurable: true });
            self.dispatchEvent(new Event('error'));
            self.dispatchEvent(new Event('loadend'));
          } catch (e) {}
        }, 0);
        return;
      }
      return origSend.apply(this, arguments);
    };
    if (isYouTube) {
      try {
        var respTextDesc = Object.getOwnPropertyDescriptor(XHR.prototype, 'responseText');
        if (respTextDesc && respTextDesc.get) {
          Object.defineProperty(XHR.prototype, 'responseText', {
            configurable: true,
            get: function() {
              var raw = respTextDesc.get.call(this);
              if (shieldActive() && this.__striderUrl && ytApiRe.test(this.__striderUrl) &&
                  typeof raw === 'string' &&
                  (raw.indexOf('adPlacements') !== -1 || raw.indexOf('playerAds') !== -1 || raw.indexOf('adSlots') !== -1)) {
                try {
                  var data = JSON.parse(raw);
                  if (this.__striderUrl.indexOf('/player') !== -1) stripYtPlayerAds(data);
                  else stripYtFeedAds(data, 0);
                  return JSON.stringify(data);
                } catch (e) {}
              }
              return raw;
            }
          });
        }
      } catch (e) {}
    }
  }

  if (navigator && typeof navigator.sendBeacon === 'function') {
    var origBeacon = navigator.sendBeacon.bind(navigator);
    navigator.sendBeacon = function(url, data) {
      if (isBlocked(resolveUrl(String(url || '')), 'xmlhttprequest')) return false;
      return origBeacon.apply(navigator, arguments);
    };
  }
})();
"""

    private val lock = ReentrantReadWriteLock()
    private var engine: AdblockEngine? = null
    private var resourcesJson: String? = null
    private val initialized = AtomicBoolean(false)
    private val updating = AtomicBoolean(false)

    // Thread-safe per-tab main-frame URL tracker so shouldInterceptRequest never races Compose state.
    private val tabMainFrameUrls = ConcurrentHashMap<String, String>()

    @Volatile
    var statusText: String = "Brave adblock-rust · initializing…"
        private set

    @Volatile
    var isUpdating: Boolean = false
        private set

    private val defaultBlockedHosts: Set<String> = hashSetOf(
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

    private class BlockedInputStream : InputStream() {
        override fun read(): Int = throw IOException("ERR_BLOCKED_BY_CLIENT")
        override fun read(b: ByteArray, off: Int, len: Int): Int = throw IOException("ERR_BLOCKED_BY_CLIENT")
        override fun available(): Int = 0
    }

    data class InterceptResult(
        val blocked: Boolean,
        val response: WebResourceResponse?,
    )

    fun recordMainFrameUrl(tabId: String, url: String) {
        if (url.startsWith("http://") || url.startsWith("https://")) {
            tabMainFrameUrls[tabId] = url
        }
    }

    /**
     * Returns an HTTP 403 response backed by an aborting `InputStream` so Chromium rejects
     * blocked `<script>`, `<img>`, `<iframe>`, CSS, and CORS `fetch()` calls instead of treating
     * them as HTTP 200 OK reachable responses.
     */
    fun blockedResponse(mimeType: String = "text/plain"): WebResourceResponse =
        WebResourceResponse(
            mimeType,
            "UTF-8",
            403,
            "Blocked",
            mapOf(
                "Cache-Control" to "no-store",
                "X-Blocked-By" to "Strider-Shields",
            ),
            BlockedInputStream(),
        )

    fun emptyResponse(mimeType: String = "text/plain"): WebResourceResponse = blockedResponse(mimeType)

    fun normalizeHost(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        return raw.trim().lowercase().removePrefix("www.")
    }

    /**
     * Initializes the Brave `adblock-rust` engine off the main thread.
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

        val meta = readMeta(metaFile)
        val cacheVersion = meta.optInt("version", 0)

        // 1. Try fast binary cache first.
        val loadedFromCache = if (binFile.exists() && binFile.length() > 1024L) {
            runCatching {
                val candidate = AdblockEngine.create()
                val ok = candidate.deserializeFrom(binFile)
                if (ok) {
                    if (!loadedResources.isNullOrEmpty()) {
                        candidate.loadResources(loadedResources)
                    }
                    swapEngine(candidate)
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

        // 3. Refresh full lists when cache is missing, from an older engine version, or >24h old.
        val lastUpdated = meta.optLong("updatedAt", 0L)
        val needsUpgrade = cacheVersion < ENGINE_CACHE_VERSION
        if (!loadedFromCache || needsUpgrade || System.currentTimeMillis() - lastUpdated > UPDATE_INTERVAL_MS) {
            refreshFilters(appCtx, force = needsUpgrade, onStatusChanged = onStatusChanged)
        }
    }

    /**
     * Downloads fresh EasyList, EasyPrivacy, uBlock Origin Filters/Privacy/Badware,
     * AdGuard DNS Filter, Brave lists, and Peter Lowe's list, compiles into `adblock-rust`,
     * serializes to `engine.bin`, and atomically swaps it in.
     */
    fun refreshFilters(
        context: Context,
        force: Boolean = true,
        onStatusChanged: ((String) -> Unit)? = null,
    ): Boolean {
        if (!updating.compareAndSet(false, true)) return false
        isUpdating = true
        val prevStatus = statusText
        statusText = "Updating Brave & AdGuard filters…"
        onStatusChanged?.invoke(statusText)

        return try {
            val appCtx = context.applicationContext
            val dir = File(appCtx.filesDir, "adblock").apply { mkdirs() }
            val binFile = File(dir, "engine.bin")
            val metaFile = File(dir, "meta.json")

            var fetchedCount = 0
            val combined = StringBuilder(8 * 1024 * 1024)

            val baseText = runCatching {
                appCtx.assets.open(BASE_ASSET).bufferedReader().use { it.readText() }
            }.getOrNull()
            if (!baseText.isNullOrBlank()) {
                combined.append(baseText).append('\n')
            }

            for (source in filterSources) {
                val targetFile = File(dir, source.fileName)
                val shouldFetch = force || !targetFile.exists() || targetFile.length() == 0L ||
                    (System.currentTimeMillis() - targetFile.lastModified() > UPDATE_INTERVAL_MS)
                val content = if (shouldFetch) {
                    val downloaded = downloadText(source.url)
                    if (downloaded != null && downloaded.length > 100) {
                        val saved = runCatching { targetFile.writeText(downloaded) }
                        if (saved.isFailure) { /* ignore cache write error */ }
                        downloaded
                    } else {
                        runCatching { targetFile.takeIf { it.exists() }?.readText() }.getOrNull()
                    }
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

            candidate.serializeTo(binFile)

            val res = resourcesJson ?: runCatching {
                appCtx.assets.open(RESOURCES_ASSET).bufferedReader().use { it.readText() }
            }.getOrNull()?.also { resourcesJson = it }
            if (!res.isNullOrEmpty()) {
                candidate.loadResources(res)
            }

            swapEngine(candidate)

            val meta = JSONObject().apply {
                put("version", ENGINE_CACHE_VERSION)
                put("updatedAt", System.currentTimeMillis())
                put("listCount", fetchedCount)
            }
            val savedMeta = runCatching { metaFile.writeText(meta.toString()) }
            if (savedMeta.isFailure) { /* ignore metadata write error */ }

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
        val closed = runCatching { old?.close() }
        if (closed.isFailure) { /* ignore */ }
    }

    private fun downloadText(urlStr: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 25_000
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

    private val ytBlockedPaths = listOf(
        "/pagead/",
        "/api/stats/ads",
        "/youtubei/v1/ad_break",
    )

    private fun isEssentialYouTubeMedia(reqUri: Uri): Boolean {
        val host = normalizeHost(reqUri.host)
        if (host == "googlevideo.com" || host.endsWith(".googlevideo.com")) return true
        if (host.endsWith("youtube.com") || host.endsWith("youtube-nocookie.com")) {
            val path = reqUri.path?.lowercase() ?: return false
            if (path.startsWith("/youtubei/v1/player") ||
                path.startsWith("/youtubei/v1/next") ||
                path.startsWith("/youtubei/v1/browse") ||
                path.startsWith("/youtubei/v1/search") ||
                path.startsWith("/youtubei/v1/reel") ||
                path.startsWith("/api/stats/playback") ||
                path.startsWith("/api/stats/watchtime") ||
                path.startsWith("/api/stats/qoe") ||
                path.startsWith("/api/timedtext")
            ) {
                return true
            }
        }
        return false
    }

    private fun isYouTubeAdEndpoint(reqUri: Uri): Boolean {
        val host = normalizeHost(reqUri.host)
        if (!host.endsWith("youtube.com") && !host.endsWith("youtube-nocookie.com")) return false
        val path = reqUri.path?.lowercase() ?: return false
        return ytBlockedPaths.any { path.contains(it) }
    }

    fun isShieldEnabledForUrl(
        pageUrl: String?,
        enabled: Boolean,
        allowlistedHosts: Set<String>,
    ): Boolean {
        if (!enabled) return false
        val normalizedPage = normalizeHost(runCatching { Uri.parse(pageUrl).host }.getOrNull())
        if (normalizedPage.isNotEmpty() && matchesSet(normalizedPage, allowlistedHosts)) {
            return false
        }
        return true
    }

    /**
     * Thread-safe URL check for the document-start JS shield (`fetch`, `XHR`, `sendBeacon`).
     */
    fun shouldBlockUrl(
        url: String,
        pageUrl: String?,
        requestType: String,
        enabled: Boolean,
        allowlistedHosts: Set<String>,
        customBlockHosts: Set<String>,
    ): Boolean {
        if (!enabled) return false
        val reqUri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        val scheme = reqUri.scheme?.lowercase() ?: return false
        if (scheme != "http" && scheme != "https") return false

        val normalizedPage = normalizeHost(runCatching { Uri.parse(pageUrl).host }.getOrNull())
        if (normalizedPage.isNotEmpty() && matchesSet(normalizedPage, allowlistedHosts)) {
            return false
        }

        val reqHost = normalizeHost(reqUri.host)
        if (reqHost.isEmpty()) return false
        if (isEssentialYouTubeMedia(reqUri)) return false
        if (matchesSet(reqHost, customBlockHosts)) return true
        if (isYouTubeAdEndpoint(reqUri)) return true

        val sourceUrl = pageUrl?.takeIf { it.startsWith("http://") || it.startsWith("https://") } ?: url
        val decision = lock.read {
            engine?.checkNetworkRequest(url, sourceUrl, requestType)
        }
        if (decision != null) {
            if (decision.exception && !decision.important) return false
            // Never hard-reject $redirect rules from JS fetch/XHR (let network layer serve the stub).
            if (!decision.redirect.isNullOrBlank()) return false
            return decision.matched
        }

        if (normalizedPage.isNotEmpty() && (reqHost == normalizedPage || reqHost.endsWith(".$normalizedPage"))) {
            return false
        }
        return matchesSet(reqHost, defaultBlockedHosts)
    }

    /**
     * Checks a WebView resource request using Brave's `adblock-rust` engine.
     * Supports network blocking (`403` + aborting stream), `$important`, `@@` exceptions,
     * and genuine `$redirect` resource stubs.
     */
    fun interceptRequest(
        tabId: String,
        request: WebResourceRequest,
        fallbackPageUrl: String?,
        fallbackPageHost: String?,
        enabled: Boolean,
        allowlistedHosts: Set<String>,
        customBlockHosts: Set<String>,
    ): InterceptResult {
        val reqUri = request.url ?: return InterceptResult(false, null)
        val reqUrlStr = reqUri.toString()
        if (request.isForMainFrame) {
            recordMainFrameUrl(tabId, reqUrlStr)
            return InterceptResult(false, null)
        }
        if (!enabled) return InterceptResult(false, null)

        val scheme = reqUri.scheme?.lowercase() ?: return InterceptResult(false, null)
        if (scheme != "http" && scheme != "https") return InterceptResult(false, null)

        val referer = request.requestHeaders?.entries
            ?.firstOrNull { it.key.equals("Referer", ignoreCase = true) }
            ?.value
        val sourceUrl = tabMainFrameUrls[tabId]
            ?: referer?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
            ?: fallbackPageUrl?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
            ?: fallbackPageHost?.takeIf { it.isNotBlank() }?.let { "https://$it/" }
            ?: reqUrlStr

        val normalizedPage = normalizeHost(runCatching { Uri.parse(sourceUrl).host }.getOrNull() ?: fallbackPageHost)
        if (normalizedPage.isNotEmpty() && matchesSet(normalizedPage, allowlistedHosts)) {
            return InterceptResult(false, null)
        }

        val reqHost = normalizeHost(reqUri.host)
        if (reqHost.isEmpty()) return InterceptResult(false, null)

        val type = requestType(reqUri, request)
        if (isEssentialYouTubeMedia(reqUri)) {
            return InterceptResult(false, null)
        }
        if (matchesSet(reqHost, customBlockHosts) || isYouTubeAdEndpoint(reqUri)) {
            return InterceptResult(true, blockedResponse(mimeForType(type)))
        }

        val decision = lock.read {
            engine?.checkNetworkRequest(reqUrlStr, sourceUrl, type)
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
                return InterceptResult(true, blockedResponse(mimeForType(type)))
            }
            return InterceptResult(false, null)
        }

        if (normalizedPage.isNotEmpty() && (reqHost == normalizedPage || reqHost.endsWith(".$normalizedPage"))) {
            return InterceptResult(false, null)
        }
        return if (matchesSet(reqHost, defaultBlockedHosts)) {
            InterceptResult(true, blockedResponse(mimeForType(type)))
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
