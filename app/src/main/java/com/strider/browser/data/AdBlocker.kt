package com.strider.browser.data

import android.net.Uri
import android.webkit.WebResourceResponse
import java.io.ByteArrayInputStream

/**
 * Lightweight host-based ad & tracker blocker optimized for fast shouldInterceptRequest checks
 * with minimal APK footprint. Supports exact/subdomain matching, allowlisting, and custom rules.
 */
object AdBlocker {

    private val defaultBlockedHosts: Set<String> = hashSetOf(
        // Google ads & analytics
        "doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        "google-analytics.com",
        "googletagmanager.com",
        "googletagservices.com",
        "adservice.google.com",
        "pagead2.googlesyndication.com",
        "tpc.googlesyndication.com",
        "fundingchoicesmessages.google.com",
        "2mdn.net",
        // Meta / social trackers
        "connect.facebook.net",
        "pixel.facebook.com",
        "an.facebook.com",
        "analytics.tiktok.com",
        "ads.tiktok.com",
        "ads-twitter.com",
        "analytics.twitter.com",
        "static.ads-twitter.com",
        "snap.licdn.com",
        "px.ads.linkedin.com",
        "tr.snapchat.com",
        "sc-static.net",
        "ct.pinterest.com",
        "events.reddit.com",
        "alb.reddit.com",
        // Major ad networks & exchanges
        "amazon-adsystem.com",
        "aax.amazon-adsystem.com",
        "adnxs.com",
        "ib.adnxs.com",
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
        "zedo.com",
        "admob.com",
        "adsrvr.org",
        "advertising.com",
        "adform.net",
        "adroll.com",
        "media.net",
        "smartadserver.com",
        "yieldmo.com",
        "teads.tv",
        "sharethrough.com",
        "triplelift.com",
        "indexww.com",
        "bidswitch.net",
        "lijit.com",
        "sovrn.com",
        "33across.com",
        "spotxchange.com",
        "innovid.com",
        "flashtalking.com",
        "moatads.com",
        "doubleverify.com",
        "adsafeprotected.com",
        "exoclick.com",
        "juicyads.com",
        "popads.net",
        "popcash.net",
        "propellerads.com",
        "onclickads.net",
        "hilltopads.net",
        "adsterra.com",
        "trafficjunky.net",
        "yllix.com",
        "unityads.unity3d.com",
        "applovin.com",
        "ironsrc.com",
        "chartboost.com",
        "vungle.com",
        "inmobi.com",
        "mintegral.com",
        // Analytics, telemetry & session replay
        "hotjar.com",
        "clarity.ms",
        "mouseflow.com",
        "fullstory.com",
        "mixpanel.com",
        "segment.io",
        "segment.com",
        "amplitude.com",
        "heapanalytics.com",
        "newrelic.com",
        "nr-data.net",
        "bugsnag.com",
        "scorecardresearch.com",
        "quantserve.com",
        "quantcount.com",
        "chartbeat.com",
        "chartbeat.net",
        "omtrdc.net",
        "demdex.net",
        "krxd.net",
        "bluekai.com",
        "rlcdn.com",
        "tapad.com",
        "agkn.com",
        "exelator.com",
        "mathtag.com",
        "serving-sys.com",
        "eyeota.net",
        "lotame.com",
        "crwdcntrl.net",
        "branch.io",
        "adjust.com",
        "appsflyer.com",
        "onesignal.com",
        "braze.com",
        "optimizely.com",
        "crazyegg.com",
        "luckyorange.com",
        "inspectlet.com",
        "parsely.com",
        "statcounter.com",
        "histats.com",
        "yandex.ru",
        "mc.yandex.ru",
        "bat.bing.com",
        "ads.yahoo.com",
        "analytics.yahoo.com",
        "ad.mail.ru",
    )

    private val emptyBytes = ByteArray(0)

    fun emptyResponse(): WebResourceResponse =
        WebResourceResponse("text/plain", "UTF-8", ByteArrayInputStream(emptyBytes))

    fun normalizeHost(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        return raw.trim().lowercase().removePrefix("www.")
    }

    fun isBlocked(
        requestUrl: Uri,
        pageHost: String?,
        enabled: Boolean,
        allowlistedHosts: Set<String>,
        customBlockHosts: Set<String>,
    ): Boolean {
        if (!enabled) return false
        val scheme = requestUrl.scheme?.lowercase() ?: return false
        if (scheme != "http" && scheme != "https") return false

        val normalizedPage = normalizeHost(pageHost)
        if (normalizedPage.isNotEmpty() && matchesSet(normalizedPage, allowlistedHosts)) {
            return false
        }

        val reqHost = normalizeHost(requestUrl.host)
        if (reqHost.isEmpty()) return false
        // Never block first-party requests from the exact same domain.
        if (normalizedPage.isNotEmpty() && (reqHost == normalizedPage || reqHost.endsWith(".$normalizedPage"))) {
            return false
        }

        return matchesSet(reqHost, defaultBlockedHosts) || matchesSet(reqHost, customBlockHosts)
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
