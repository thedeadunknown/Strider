package com.strider.browser.data

import android.net.http.SslCertificate
import android.os.Build
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.Charset
import java.security.MessageDigest
import java.security.interfaces.ECPublicKey
import java.security.interfaces.RSAPublicKey
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

/**
 * Native backing engine for Webee's on-device DevTools suite.
 * Zero overhead when DevTools is disabled on a tab.
 */
object DevToolsEngine {
    const val MAX_ENTRIES = 400
    const val THROTTLE_ONLINE = "online"
    const val THROTTLE_FAST_3G = "fast3g"
    const val THROTTLE_SLOW_3G = "slow3g"
    const val THROTTLE_OFFLINE = "offline"

    data class CapturedRequest(
        val id: Int,
        val url: String,
        val method: String,
        val type: String,
        val isMainFrame: Boolean,
        val timestampMs: Long,
        val blocked: Boolean,
        val blockedBy: String,
        val throttled: Boolean,
        val headers: Map<String, String>,
    )

    private class TabSession {
        @Volatile var enabled: Boolean = false
        @Volatile var throttleMode: String = THROTTLE_ONLINE
        val blockPatterns = CopyOnWriteArrayList<String>()
        val requests = ArrayDeque<CapturedRequest>(MAX_ENTRIES)
        val seq = AtomicInteger(0)
        val lock = Any()
    }

    private val sessions = ConcurrentHashMap<String, TabSession>()

    private fun session(tabId: String): TabSession =
        sessions.getOrPut(tabId) { TabSession() }

    fun setEnabled(tabId: String, enabled: Boolean) {
        if (!enabled) {
            sessions.remove(tabId)
        } else {
            session(tabId).enabled = true
        }
    }

    fun isEnabled(tabId: String): Boolean = sessions[tabId]?.enabled == true

    fun clearTab(tabId: String) {
        sessions.remove(tabId)
    }

    fun clearRequests(tabId: String) {
        val s = sessions[tabId] ?: return
        synchronized(s.lock) { s.requests.clear() }
    }

    fun getThrottle(tabId: String): String = sessions[tabId]?.throttleMode ?: THROTTLE_ONLINE

    fun setThrottle(tabId: String, mode: String) {
        val normalized = when (mode.lowercase(Locale.US)) {
            THROTTLE_FAST_3G -> THROTTLE_FAST_3G
            THROTTLE_SLOW_3G -> THROTTLE_SLOW_3G
            THROTTLE_OFFLINE -> THROTTLE_OFFLINE
            else -> THROTTLE_ONLINE
        }
        session(tabId).throttleMode = normalized
    }

    fun getBlockPatterns(tabId: String): List<String> =
        sessions[tabId]?.blockPatterns?.toList() ?: emptyList()

    fun addBlockPattern(tabId: String, rawPattern: String) {
        val p = rawPattern.trim().lowercase(Locale.US)
        if (p.isEmpty()) return
        val s = session(tabId)
        if (!s.blockPatterns.contains(p)) s.blockPatterns.add(p)
    }

    fun removeBlockPattern(tabId: String, rawPattern: String) {
        val p = rawPattern.trim().lowercase(Locale.US)
        sessions[tabId]?.blockPatterns?.remove(p)
    }

    fun clearBlockPatterns(tabId: String) {
        sessions[tabId]?.blockPatterns?.clear()
    }

    private fun matchesAnyPattern(url: String, patterns: List<String>): Boolean {
        if (patterns.isEmpty()) return false
        val lower = url.lowercase(Locale.US)
        return patterns.any { pat ->
            if (pat.contains('*')) {
                val regexStr = pat.split('*').joinToString(".*") { Regex.escape(it) }
                runCatching { Regex(regexStr).containsMatchIn(lower) }.getOrDefault(false)
            } else {
                lower.contains(pat)
            }
        }
    }

    private fun inferResourceType(req: WebResourceRequest): String {
        if (req.isForMainFrame) return "document"
        val url = req.url?.toString()?.lowercase(Locale.US)?.substringBefore('?')?.substringBefore('#').orEmpty()
        val accept = req.requestHeaders?.entries
            ?.firstOrNull { it.key.equals("accept", ignoreCase = true) }
            ?.value?.lowercase(Locale.US).orEmpty()
        return when {
            url.endsWith(".js") || url.endsWith(".mjs") || url.endsWith(".cjs") -> "script"
            url.endsWith(".css") -> "stylesheet"
            url.endsWith(".woff") || url.endsWith(".woff2") || url.endsWith(".ttf") || url.endsWith(".otf") || url.endsWith(".eot") -> "font"
            url.endsWith(".png") || url.endsWith(".jpg") || url.endsWith(".jpeg") || url.endsWith(".webp") ||
                url.endsWith(".gif") || url.endsWith(".svg") || url.endsWith(".avif") || url.endsWith(".ico") -> "image"
            url.endsWith(".mp4") || url.endsWith(".webm") || url.endsWith(".m3u8") || url.endsWith(".mpd") ||
                url.endsWith(".mp3") || url.endsWith(".ogg") || url.endsWith(".wav") -> "media"
            url.endsWith(".json") || url.endsWith(".xml") -> "xhr"
            accept.contains("text/css") -> "stylesheet"
            accept.contains("image/") -> "image"
            accept.contains("javascript") -> "script"
            accept.contains("text/html") -> "document"
            accept.contains("application/json") || accept.contains("event-stream") -> "xhr"
            req.requestHeaders?.keys?.any { it.equals("x-requested-with", ignoreCase = true) } == true -> "xhr"
            else -> "other"
        }
    }

    fun recordShieldBlocked(tabId: String, req: WebResourceRequest) {
        val s = sessions[tabId] ?: return
        if (!s.enabled) return
        appendEntry(s, req, blocked = true, blockedBy = "shields", throttled = false)
    }

    /**
     * Called from WebViewClient.shouldInterceptRequest ONLY when DevTools may be active.
     * Returns a non-null WebResourceResponse when blocked by a DevTools rule or Offline mode.
     * Otherwise returns null so Chromium loads the request natively (HTTP/2, HTTP/3, Brotli, etc.).
     */
    fun interceptIfDevTools(tabId: String, req: WebResourceRequest): WebResourceResponse? {
        val s = sessions[tabId] ?: return null
        if (!s.enabled) return null
        val urlStr = req.url?.toString().orEmpty()
        if (urlStr.isBlank()) return null

        val isNetwork = urlStr.startsWith("http://", ignoreCase = true) ||
            urlStr.startsWith("https://", ignoreCase = true)

        val blockedByRule = isNetwork && matchesAnyPattern(urlStr, s.blockPatterns)
        if (blockedByRule) {
            appendEntry(s, req, blocked = true, blockedBy = "devtools", throttled = false)
            return WebResourceResponse(
                "text/plain",
                "UTF-8",
                403,
                "Blocked by DevTools",
                mapOf("X-Webee-Blocked" to "devtools"),
                ByteArrayInputStream(ByteArray(0)),
            )
        }

        val mode = s.throttleMode
        if (isNetwork && mode == THROTTLE_OFFLINE) {
            appendEntry(s, req, blocked = true, blockedBy = "offline", throttled = true)
            return WebResourceResponse(
                "text/plain",
                "UTF-8",
                503,
                "Offline (DevTools)",
                mapOf("X-Webee-Throttle" to "offline"),
                ByteArrayInputStream(ByteArray(0)),
            )
        }

        val throttled = isNetwork && (mode == THROTTLE_FAST_3G || mode == THROTTLE_SLOW_3G)
        appendEntry(s, req, blocked = false, blockedBy = "", throttled = throttled)

        if (throttled) {
            val delayMs = if (mode == THROTTLE_FAST_3G) 120L else 450L
            runCatching { Thread.sleep(delayMs) }
        }
        return null
    }

    private fun appendEntry(
        s: TabSession,
        req: WebResourceRequest,
        blocked: Boolean,
        blockedBy: String,
        throttled: Boolean,
    ) {
        val headersCopy = runCatching {
            val src = req.requestHeaders
            if (src.isNullOrEmpty()) emptyMap() else LinkedHashMap(src)
        }.getOrDefault(emptyMap())
        val entry = CapturedRequest(
            id = s.seq.incrementAndGet(),
            url = req.url?.toString().orEmpty(),
            method = req.method ?: "GET",
            type = inferResourceType(req),
            isMainFrame = req.isForMainFrame,
            timestampMs = System.currentTimeMillis(),
            blocked = blocked,
            blockedBy = blockedBy,
            throttled = throttled,
            headers = headersCopy,
        )
        synchronized(s.lock) {
            if (s.requests.size >= MAX_ENTRIES) s.requests.removeFirst()
            s.requests.addLast(entry)
        }
    }

    fun getNetworkStateJson(tabId: String): String {
        val s = sessions[tabId]
        val out = JSONObject()
        if (s == null || !s.enabled) {
            return out.put("throttle", THROTTLE_ONLINE)
                .put("blocks", JSONArray())
                .put("requests", JSONArray())
                .toString()
        }
        out.put("throttle", s.throttleMode)
        val blocksArr = JSONArray()
        s.blockPatterns.forEach { blocksArr.put(it) }
        out.put("blocks", blocksArr)

        val arr = JSONArray()
        val snapshot = synchronized(s.lock) { s.requests.toList() }
        for (item in snapshot) {
            val hdr = JSONObject()
            item.headers.forEach { (k, v) -> hdr.put(k, v) }
            arr.put(
                JSONObject()
                    .put("id", item.id)
                    .put("url", item.url)
                    .put("method", item.method)
                    .put("type", item.type)
                    .put("mainFrame", item.isMainFrame)
                    .put("ts", item.timestampMs)
                    .put("blocked", item.blocked)
                    .put("blockedBy", item.blockedBy)
                    .put("throttled", item.throttled)
                    .put("headers", hdr),
            )
        }
        out.put("requests", arr)
        return out.toString()
    }

    fun getCertificateJson(webView: WebView): String {
        val cert: SslCertificate? = runCatching { webView.certificate }.getOrNull()
        val url = runCatching { webView.url }.getOrNull().orEmpty()
        val isHttps = url.startsWith("https://", ignoreCase = true)
        val out = JSONObject()
            .put("url", url)
            .put("https", isHttps)
        if (cert == null) {
            return out.put("hasCert", false).toString()
        }
        val iso = SimpleDateFormat("yyyy-MM-dd HH:mm 'UTC'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        out.put("hasCert", true)
            .put("issuedToCN", cert.issuedTo?.cName.orEmpty())
            .put("issuedToO", cert.issuedTo?.oName.orEmpty())
            .put("issuedToOU", cert.issuedTo?.uName.orEmpty())
            .put("issuedToDN", cert.issuedTo?.dName.orEmpty())
            .put("issuedByCN", cert.issuedBy?.cName.orEmpty())
            .put("issuedByO", cert.issuedBy?.oName.orEmpty())
            .put("issuedByDN", cert.issuedBy?.dName.orEmpty())
            .put("validFrom", cert.validNotBeforeDate?.let { iso.format(it) }.orEmpty())
            .put("validUntil", cert.validNotAfterDate?.let { iso.format(it) }.orEmpty())

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val x509 = runCatching { cert.x509Certificate }.getOrNull()
            if (x509 != null) {
                runCatching {
                    val digest = MessageDigest.getInstance("SHA-256").digest(x509.encoded)
                    out.put("sha256", digest.joinToString(":") { "%02X".format(it) })
                }
                out.put("serial", x509.serialNumber?.toString(16)?.uppercase(Locale.US).orEmpty())
                out.put("sigAlg", x509.sigAlgName.orEmpty())
                out.put("version", "X.509 v${x509.version}")
                val keyDesc = when (val pk = x509.publicKey) {
                    is RSAPublicKey -> "RSA ${pk.modulus.bitLength()}-bit"
                    is ECPublicKey -> "EC ${pk.params?.order?.bitLength() ?: 0}-bit"
                    else -> pk?.algorithm.orEmpty()
                }
                out.put("publicKey", keyDesc)
                val sans = JSONArray()
                runCatching {
                    x509.subjectAlternativeNames?.forEach { entry ->
                        if (entry.size >= 2) sans.put(entry[1].toString())
                    }
                }
                out.put("sans", sans)
            }
        }
        return out.toString()
    }

    /**
     * Fetches response headers (and optional body preview up to 256 KB) without CORS limits.
     * Used on-demand when inspecting a request in Network+ or checking Security Headers.
     */
    fun probeResourceJson(
        rawUrl: String,
        userAgent: String,
        referer: String,
        includeBody: Boolean,
        maxBytes: Int = 256 * 1024,
    ): String {
        return runCatching {
            val conn = (URL(rawUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 8_000
                readTimeout = 10_000
                requestMethod = "GET"
                if (userAgent.isNotBlank()) setRequestProperty("User-Agent", userAgent)
                if (referer.startsWith("http")) setRequestProperty("Referer", referer)
                val cookie = runCatching { CookieManager.getInstance().getCookie(rawUrl) }.getOrNull()
                if (!cookie.isNullOrBlank()) setRequestProperty("Cookie", cookie)
            }
            try {
                val start = System.currentTimeMillis()
                val status = conn.responseCode
                val headersObj = JSONObject()
                conn.headerFields?.forEach { (k, values) ->
                    if (!k.isNullOrBlank()) {
                        headersObj.put(k.lowercase(Locale.US), values.joinToString(", "))
                    }
                }
                val ct = conn.contentType.orEmpty()
                var body = ""
                var truncated = false
                if (includeBody) {
                    val stream = if (status in 200..299) conn.inputStream else conn.errorStream
                    val buf = ByteArrayOutputStream()
                    stream?.use { input ->
                        val chunk = ByteArray(8 * 1024)
                        var total = 0
                        while (true) {
                            val r = input.read(chunk)
                            if (r <= 0) break
                            val keep = minOf(r, maxBytes - total)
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
                    val charsetName = Regex("charset=([^;\\s]+)", RegexOption.IGNORE_CASE)
                        .find(ct)?.groupValues?.getOrNull(1)?.trim('"', '\'')
                    val charset = runCatching {
                        if (!charsetName.isNullOrBlank()) Charset.forName(charsetName) else Charsets.UTF_8
                    }.getOrDefault(Charsets.UTF_8)
                    val isText = ct.contains("text", true) || ct.contains("json", true) ||
                        ct.contains("javascript", true) || ct.contains("xml", true) ||
                        ct.contains("svg", true) || ct.isBlank()
                    body = if (isText) {
                        String(buf.toByteArray(), charset)
                    } else {
                        "[Binary response: $ct, ${buf.size()} bytes]"
                    }
                }
                val duration = System.currentTimeMillis() - start
                JSONObject()
                    .put("ok", true)
                    .put("url", conn.url?.toString() ?: rawUrl)
                    .put("status", status)
                    .put("statusText", conn.responseMessage.orEmpty())
                    .put("contentType", ct)
                    .put("durationMs", duration)
                    .put("headers", headersObj)
                    .put("truncated", truncated)
                    .put("body", body)
                    .toString()
            } finally {
                conn.disconnect()
            }
        }.getOrElse { err ->
            JSONObject()
                .put("ok", false)
                .put("error", err.localizedMessage ?: err.javaClass.simpleName)
                .toString()
        }
    }
}
