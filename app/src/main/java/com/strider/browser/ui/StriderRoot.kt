package com.strider.browser.ui

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.webkit.GeolocationPermissions
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.SslErrorHandler
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import kotlin.math.roundToInt
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.navigationevent.compose.rememberNavigationEventDispatcherOwner
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.kyant.backdrop.backdrops.layerBackdrop as kyantLayerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop as rememberKyantLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.Shadow
import com.kyant.shapes.RoundedRectangle
import com.strider.browser.data.AdBlocker
import com.strider.browser.data.DevToolsEngine
import com.strider.browser.data.StriderDownloader
import com.strider.browser.model.DownloadItem
import com.strider.browser.model.DownloadStatus
import com.strider.browser.model.TabState
import com.strider.browser.model.ToolbarPosition
import com.strider.browser.ui.components.LiquidGlassPill
import com.strider.browser.ui.components.LocalPageBackdrop
import com.strider.browser.ui.components.PredictiveBackScreen
import com.strider.browser.ui.components.StriderGlassDialog
import com.strider.browser.ui.components.StriderPageMotion
import com.strider.browser.ui.components.rememberAppHaptics
import com.strider.browser.ui.components.rememberMiuixBlurBackdrop
import com.strider.browser.ui.liquid.LiquidBottomTab
import com.strider.browser.ui.liquid.LiquidBottomTabs
import com.strider.browser.ui.screens.AddressEditorOverlay
import com.strider.browser.ui.screens.BrowserMenuSheet
import com.strider.browser.ui.screens.DownloadsScreen
import com.strider.browser.ui.screens.FindInPageBar
import com.strider.browser.ui.screens.LibraryScreen
import com.strider.browser.ui.screens.SafariTabCardAspect
import com.strider.browser.ui.screens.SafariTabCardCorner
import com.strider.browser.ui.screens.ScriptsScreen
import com.strider.browser.ui.screens.SettingsScreen
import com.strider.browser.ui.screens.StartPageScreen
import com.strider.browser.ui.screens.TabsScreen
import com.strider.browser.ui.screens.ThemeScreen
import com.strider.browser.ui.theme.LocalIsDarkTheme
import com.strider.browser.ui.theme.StriderMiuixTheme
import com.strider.browser.viewmodel.StriderViewModel
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.ProgressiveBlur
import top.yukonga.miuix.kmp.blur.layerBackdrop as miuixLayerBackdrop
import top.yukonga.miuix.kmp.blur.progressiveTextureBlur
import top.yukonga.miuix.kmp.glass.GlassMotion
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme

private data class NavTab(
    val label: String,
    val icon: ImageVector,
)

@Composable
fun StriderApp(
    viewModel: StriderViewModel,
    onRequestFileChooser: (ValueCallback<Array<Uri>>, Intent) -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
) {
    val navEventOwner = LocalNavigationEventDispatcherOwner.current
        ?: rememberNavigationEventDispatcherOwner(enabled = true, parent = null)
    CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides navEventOwner) {
        StriderMiuixTheme(settings = viewModel.uiState.settings) {
            StriderRoot(
                viewModel = viewModel,
                onRequestFileChooser = onRequestFileChooser,
                onExportBackup = onExportBackup,
                onImportBackup = onImportBackup,
            )
        }
    }
}

private data class PendingSslError(
    val host: String,
    val handler: SslErrorHandler,
)

private const val BackParallaxRatio = StriderPageMotion.ParallaxRatio

@Composable
private fun StriderRoot(
    viewModel: StriderViewModel,
    onRequestFileChooser: (ValueCallback<Array<Uri>>, Intent) -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
) {
    val state = viewModel.uiState
    val s = state.settings
    val isDark = LocalIsDarkTheme.current
    val scope = rememberCoroutineScope()
    val haptics = rememberAppHaptics()
    val context = LocalContext.current
    val navTabs = listOf(
        NavTab("Home", Icons.Filled.Home),
        NavTab(if (state.tabs.size > 1) "Tabs (${state.tabs.size})" else "Tabs", Icons.Filled.Layers),
    )
    // Middle pill has 2 real pages (Home=false, Tabs=true); left circle = Search/Back, right circle = Menu.
    var tabsOpen by rememberSaveable { mutableStateOf(false) }
    var closeAllTabsConfirmOpen by remember { mutableStateOf(false) }
    val tabsProgress = remember { Animatable(if (tabsOpen) 1f else 0f) }
    var isZoomAnimating by remember { mutableStateOf(false) }
    var tabsLayerVisible by remember { mutableStateOf(tabsOpen) }
    var activeZoomBounds by remember { mutableStateOf(Rect.Zero) }
    var flyingSnapshot by remember { mutableStateOf<ImageBitmap?>(null) }
    var flyingTabId by remember { mutableStateOf<String?>(null) }
    var flyingIsStartPage by remember { mutableStateOf(false) }
    var flyingIsIncognito by remember { mutableStateOf(false) }
    var flyingRevealFade by remember { mutableStateOf(false) }
    val flyingAlpha by animateFloatAsState(
        targetValue = if (flyingRevealFade) 0f else 1f,
        animationSpec = tween(durationMillis = 90),
        label = "flyingHandOff",
    )
    val startPageGraphicsLayer = rememberGraphicsLayer()

    var libraryOpen by rememberSaveable { mutableStateOf(false) }
    var librarySection by rememberSaveable { mutableStateOf(0) }
    var downloadsOpen by rememberSaveable { mutableStateOf(false) }
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    var themeOpen by rememberSaveable { mutableStateOf(false) }
    var scriptsOpen by rememberSaveable { mutableStateOf(false) }
    var customVideoView by remember { mutableStateOf<View?>(null) }
    var customVideoCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }
    var pendingSsl by remember { mutableStateOf<PendingSslError?>(null) }

    val openDownloads = {
        downloadsOpen = true
    }

    // Per-screen slide animatables (0f = offscreen right / closed, 1f = fully open on screen)
    val libraryAnim = remember { Animatable(0f) }
    val downloadsAnim = remember { Animatable(0f) }
    val settingsAnim = remember { Animatable(0f) }
    val themeAnim = remember { Animatable(0f) }
    val scriptsAnim = remember { Animatable(0f) }
    // Live predictive drag progress reported by each screen's PredictiveBackScreen (0f..1f)
    var libraryDrag by remember { mutableFloatStateOf(0f) }
    var downloadsDrag by remember { mutableFloatStateOf(0f) }
    var settingsDrag by remember { mutableFloatStateOf(0f) }
    var themeDrag by remember { mutableFloatStateOf(0f) }
    var scriptsDrag by remember { mutableFloatStateOf(0f) }
    var webDrag by remember { mutableFloatStateOf(0f) }
    // Suppress duplicate exit slide when PredictiveBackScreen already animated the card offscreen
    var librarySkipExit by remember { mutableStateOf(false) }
    var downloadsSkipExit by remember { mutableStateOf(false) }
    var settingsSkipExit by remember { mutableStateOf(false) }
    var themeSkipExit by remember { mutableStateOf(false) }
    var scriptsSkipExit by remember { mutableStateOf(false) }
    var webSkipExit by remember { mutableStateOf(false) }
    // WebView button/classic back-slide progress (0f = resting, 1f = slid off right)
    val webBackProgress = remember { Animatable(0f) }
    var webBackAnimating by remember { mutableStateOf(false) }
    // Keeps the previous page snapshot visible across Chromium's async goBack() frames so
    // the departing page never flashes back after releasing a back gesture.
    var webHoldSnapshot by remember { mutableStateOf<ImageBitmap?>(null) }
    var webHoldTargetUrl by remember { mutableStateOf<String?>(null) }
    var webHoldSetAtMs by remember { mutableStateOf(0L) }

    LaunchedEffect(webHoldSnapshot) {
        if (webHoldSnapshot != null) {
            kotlinx.coroutines.delay(650L)
            webHoldSnapshot = null
            webHoldTargetUrl = null
        }
    }

    val performGoBackWithHold: () -> Unit = {
        val canBack = viewModel.activeWebView()?.canGoBack() == true
        val targetUrl = if (canBack) viewModel.getPreviousPageUrl(state.activeTabId) else null
        val snap = if (canBack) viewModel.getPreviousPageSnapshot(state.activeTabId) else null
        if (snap != null) {
            webHoldTargetUrl = targetUrl
            webHoldSetAtMs = System.currentTimeMillis()
            webHoldSnapshot = snap
        }
        viewModel.goBack()
    }

    LaunchedEffect(libraryOpen) {
        if (libraryOpen) {
            librarySkipExit = false
            libraryAnim.animateTo(1f, StriderPageMotion.pageSlideFloatSpec())
        } else if (librarySkipExit) {
            librarySkipExit = false
            libraryAnim.snapTo(0f)
        } else if (libraryAnim.value > 0f) {
            libraryAnim.animateTo(0f, StriderPageMotion.pageSlideFloatSpec())
        }
    }
    LaunchedEffect(downloadsOpen) {
        if (downloadsOpen) {
            downloadsSkipExit = false
            downloadsAnim.animateTo(1f, StriderPageMotion.pageSlideFloatSpec())
        } else if (downloadsSkipExit) {
            downloadsSkipExit = false
            downloadsAnim.snapTo(0f)
        } else if (downloadsAnim.value > 0f) {
            downloadsAnim.animateTo(0f, StriderPageMotion.pageSlideFloatSpec())
        }
    }
    LaunchedEffect(settingsOpen) {
        if (settingsOpen) {
            settingsSkipExit = false
            settingsAnim.animateTo(1f, StriderPageMotion.pageSlideFloatSpec())
        } else if (settingsSkipExit) {
            settingsSkipExit = false
            settingsAnim.snapTo(0f)
        } else if (settingsAnim.value > 0f) {
            settingsAnim.animateTo(0f, StriderPageMotion.pageSlideFloatSpec())
        }
    }
    LaunchedEffect(themeOpen) {
        if (themeOpen) {
            themeSkipExit = false
            themeAnim.animateTo(1f, StriderPageMotion.pageSlideFloatSpec())
        } else if (themeSkipExit) {
            themeSkipExit = false
            themeAnim.snapTo(0f)
        } else if (themeAnim.value > 0f) {
            themeAnim.animateTo(0f, StriderPageMotion.pageSlideFloatSpec())
        }
    }
    LaunchedEffect(scriptsOpen) {
        if (scriptsOpen) {
            scriptsSkipExit = false
            scriptsAnim.animateTo(1f, StriderPageMotion.pageSlideFloatSpec())
        } else if (scriptsSkipExit) {
            scriptsSkipExit = false
            scriptsAnim.snapTo(0f)
        } else if (scriptsAnim.value > 0f) {
            scriptsAnim.animateTo(0f, StriderPageMotion.pageSlideFloatSpec())
        }
    }

    val triggerWebBack: () -> Unit = {
        if (!webBackAnimating) {
            scope.launch {
                webBackAnimating = true
                try {
                    val remaining = (1f - webBackProgress.value).coerceIn(0.2f, 1f)
                    webBackProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = StriderPageMotion.pageSlideFloatSpec((280 * remaining).toInt().coerceAtLeast(120)),
                    )
                    performGoBackWithHold()
                    webBackProgress.snapTo(0f)
                } finally {
                    webBackAnimating = false
                }
            }
        }
    }

    val anySubpageOpen = libraryOpen || downloadsOpen || settingsOpen || themeOpen || scriptsOpen
    val modalOverlayOpen = customVideoView != null ||
        viewModel.pendingDownload != null ||
        state.menuSheetOpen ||
        state.addressEditorOpen ||
        state.findState.active

    val tabCardBoundsMap = remember { HashMap<String, Rect>() }
    val tabsListState = rememberLazyListState()
    val tabsScrollBehavior = MiuixScrollBehavior()
    var lastVisibleTabIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    val statusInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val density = LocalDensity.current

    val estimateTabCardBounds: (String) -> Rect = { tabId ->
        val dm = context.resources.displayMetrics
        val fullW = dm.widthPixels.toFloat().coerceAtLeast(1f)
        val fullH = dm.heightPixels.toFloat().coerceAtLeast(1f)
        val idx = state.tabs.indexOfFirst { it.id == tabId }.coerceAtLeast(0)
        val col = idx % 2
        val row = idx / 2
        with(density) {
            val outerPad = 12.dp.toPx()
            val colGap = 12.dp.toPx()
            val cardW = ((fullW - outerPad * 2f - colGap) / 2f).coerceAtLeast(64f)
            val cardH = cardW / SafariTabCardAspect
            val rowStride = cardH + 44.dp.toPx()
            val firstCardTop = statusInset.toPx() + 178.dp.toPx()
            val left = outerPad + col * (cardW + colGap)
            val top = (firstCardTop + row * rowStride).coerceAtMost(fullH - cardH - 40f)
            Rect(left = left, top = top, right = left + cardW, bottom = top + cardH)
        }
    }

    val safariZoomEasing = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }

    val openTabsWithZoom: () -> Unit = {
        if (!tabsOpen && !isZoomAnimating) {
            val activeTab = state.activeTab
            val activeIdx = state.tabs.indexOfFirst { it.id == activeTab.id }.coerceAtLeast(0)
            val activeRowItemIdx = (activeIdx / 2) + 1
            val isKnownVisible = activeTab.id in lastVisibleTabIds
            val cachedBounds = if (isKnownVisible) tabCardBoundsMap[activeTab.id] else null
            val target = cachedBounds ?: estimateTabCardBounds(activeTab.id)
            activeZoomBounds = target
            flyingIsStartPage = activeTab.isStartPage
            flyingIsIncognito = activeTab.isIncognito
            flyingRevealFade = false
            if (!activeTab.isStartPage) {
                viewModel.captureTabPreview(activeTab.id)
                flyingSnapshot = viewModel.getTabPreview(activeTab.id)
                flyingTabId = activeTab.id
                tabsLayerVisible = true
                tabsOpen = true
                scope.launch {
                    if (!isKnownVisible) {
                        tabsListState.scrollToItem(activeRowItemIdx)
                    }
                    withFrameNanos { }
                    run {
                        val limit = tabsScrollBehavior.state.heightOffsetLimit
                        if (limit.isFinite() && limit < 0f) {
                            tabsScrollBehavior.state.heightOffset = limit
                        }
                    }
                    withFrameNanos { }
                    tabCardBoundsMap[activeTab.id]?.let { measured ->
                        if (!measured.isEmpty) activeZoomBounds = measured
                    }
                    isZoomAnimating = true
                    tabsProgress.snapTo(0f)
                    tabsProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 480, easing = safariZoomEasing),
                    )
                    lastVisibleTabIds = tabsListState.layoutInfo.visibleItemsInfo
                        .flatMap { it.key.toString().split("|") }
                        .filter { it.isNotBlank() && it != "tabs_actions" }
                        .toSet()
                    isZoomAnimating = false
                    flyingTabId = null
                    flyingSnapshot = null
                }
            } else {
                scope.launch {
                    val bmp = runCatching { startPageGraphicsLayer.toImageBitmap() }.getOrNull()
                    if (bmp != null) viewModel.setTabPreview(activeTab.id, bmp)
                    flyingSnapshot = bmp ?: viewModel.getTabPreview(activeTab.id)
                    flyingTabId = activeTab.id
                    tabsLayerVisible = true
                    tabsOpen = true
                    if (!isKnownVisible) {
                        tabsListState.scrollToItem(activeRowItemIdx)
                    }
                    withFrameNanos { }
                    run {
                        val limit = tabsScrollBehavior.state.heightOffsetLimit
                        if (limit.isFinite() && limit < 0f) {
                            tabsScrollBehavior.state.heightOffset = limit
                        }
                    }
                    withFrameNanos { }
                    tabCardBoundsMap[activeTab.id]?.let { measured ->
                        if (!measured.isEmpty) activeZoomBounds = measured
                    }
                    isZoomAnimating = true
                    tabsProgress.snapTo(0f)
                    tabsProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 480, easing = safariZoomEasing),
                    )
                    lastVisibleTabIds = tabsListState.layoutInfo.visibleItemsInfo
                        .flatMap { it.key.toString().split("|") }
                        .filter { it.isNotBlank() && it != "tabs_actions" }
                        .toSet()
                    isZoomAnimating = false
                    flyingTabId = null
                    flyingSnapshot = null
                }
            }
        }
    }

    val openTabWithZoom: (String, Rect?, ImageBitmap?, Boolean?) -> Unit = { tabId, bounds, previewOverride, isStartPageOverride ->
        if (tabsOpen || tabsProgress.value > 0.001f) {
            lastVisibleTabIds = tabsListState.layoutInfo.visibleItemsInfo
                .flatMap { it.key.toString().split("|") }
                .filter { it.isNotBlank() && it != "tabs_actions" }
                .toSet()
        }
        val targetTab = viewModel.uiState.tabs.firstOrNull { it.id == tabId }
        val resolvedBounds = bounds?.takeIf { !it.isEmpty }
            ?: tabCardBoundsMap[tabId]
            ?: estimateTabCardBounds(tabId)
        tabCardBoundsMap[tabId] = resolvedBounds
        activeZoomBounds = resolvedBounds
        val resolvedIsStartPage = isStartPageOverride ?: (targetTab?.isStartPage == true)
        flyingIsStartPage = resolvedIsStartPage
        flyingIsIncognito = targetTab?.isIncognito == true
        flyingSnapshot = previewOverride ?: viewModel.getTabPreview(tabId)
        flyingRevealFade = false
        flyingTabId = tabId
        // Select tab immediately so WebView stays warm / renders behind the flying card during the entire zoom!
        viewModel.selectTab(tabId)
        if (tabsOpen || tabsProgress.value > 0.001f) {
            isZoomAnimating = true
            tabsLayerVisible = true
            tabsOpen = false
            scope.launch {
                tabsProgress.snapTo(1f)
                tabsProgress.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 300, easing = safariZoomEasing),
                )
                // Remove TabsScreen + dim scrim immediately at p=0 so the flying card reveals the bright live WebView directly.
                tabsLayerVisible = false
                if (resolvedIsStartPage) {
                    withFrameNanos { }
                    isZoomAnimating = false
                    flyingTabId = null
                    flyingSnapshot = null
                } else {
                    val wv = viewModel.getWebView(tabId)
                    var settled = false
                    if (wv != null && wv.width > 0) {
                        wv.postVisualStateCallback(
                            System.nanoTime(),
                            object : WebView.VisualStateCallback() {
                                override fun onComplete(requestId: Long) {
                                    if (!settled) {
                                        settled = true
                                        flyingRevealFade = true
                                    }
                                }
                            },
                        )
                    }
                    kotlinx.coroutines.delay(140L)
                    if (!settled) {
                        settled = true
                        flyingRevealFade = true
                    }
                    kotlinx.coroutines.delay(100L)
                    isZoomAnimating = false
                    flyingTabId = null
                    flyingSnapshot = null
                    flyingRevealFade = false
                }
            }
        } else {
            tabsLayerVisible = false
            isZoomAnimating = false
            flyingTabId = null
            flyingSnapshot = null
        }
    }

    val openNewTabWithZoom: (Boolean, Rect?) -> Unit = { incognito, buttonBounds ->
        val startSnap = if (!incognito) viewModel.getStartPagePreview() else null
        val newTabId = viewModel.newTab(incognito = incognito)
        val dm = context.resources.displayMetrics
        val fullW = dm.widthPixels.toFloat().coerceAtLeast(1f)
        val fallbackBtn = with(density) {
            val top = statusInset.toPx() + 92.dp.toPx()
            val h = 48.dp.toPx()
            val left = if (incognito) fullW * 0.52f else 12.dp.toPx()
            val right = if (incognito) fullW - 12.dp.toPx() else fullW * 0.48f
            Rect(left = left, top = top, right = right, bottom = top + h)
        }
        val originBounds = buttonBounds?.takeIf { !it.isEmpty } ?: fallbackBtn
        flyingIsIncognito = incognito
        openTabWithZoom(newTabId, originBounds, startSnap, true)
    }

    // Modal & tabs BackHandlers (strictly mutually exclusive with PredictiveBackScreen hosts below).
    BackHandler(enabled = tabsOpen && !anySubpageOpen && !modalOverlayOpen) {
        openTabWithZoom(state.activeTabId, tabCardBoundsMap[state.activeTabId], null, null)
    }
    BackHandler(enabled = modalOverlayOpen) {
        when {
            customVideoView != null -> {
                customVideoCallback?.onCustomViewHidden()
                customVideoView = null
                customVideoCallback = null
            }
            viewModel.pendingDownload != null -> viewModel.cancelPendingDownload()
            state.menuSheetOpen -> viewModel.setMenuSheetOpen(false)
            state.addressEditorOpen -> viewModel.setAddressEditorOpen(false)
            state.findState.active -> viewModel.closeFind()
        }
    }

    val surfaceColor = colorScheme.surface
    val outerBackdropBg = if (isDark) Color.Black else Color(0xFFE5E5EA)
    val pageBackdrop = rememberMiuixBlurBackdrop(s.blurEnabled)
    val tabsMiuixBackdrop = rememberMiuixBlurBackdrop(s.blurEnabled)
    val webMiuixBackdrop = rememberMiuixBlurBackdrop(s.blurEnabled)
    // Live composited page scene (only active when FloatingAddressPill is visible over a website)
    // so the pill always blurs moving page edges and the previous webpage without wasting copies elsewhere.
    val pageSceneBackdrop = rememberKyantLayerBackdrop {
        drawRect(surfaceColor)
        drawContent()
    }
    // Captures the live scaled + dimmed scene for the floating nav bar.
    val navGlassBackdrop = rememberKyantLayerBackdrop {
        drawRect(outerBackdropBg)
        drawContent()
    }

    val isWebTabActive = !state.activeTab.isStartPage
    val showAddressPillOnBrowse = !tabsOpen && isWebTabActive
    val statusBlurActive = s.blurEnabled && s.statusBarBlur
    val recordMenuBackdrop = state.menuSheetOpen || closeAllTabsConfirmOpen
    val recordWebStatusBlur = showAddressPillOnBrowse && !tabsOpen && statusBlurActive
    val recordWebMiuixBackdrop = recordMenuBackdrop || recordWebStatusBlur
    // NEVER pass navGlassBackdrop to FloatingAddressPill: it lives inside navGlassBackdrop,
    // which causes infinite recursive RenderNode drawing during exit animations.
    // Keep pageSceneBackdrop active across zoom transitions so the search bar never drops its glass blur.
    val activeGlassBackdrop = if (showAddressPillOnBrowse) pageSceneBackdrop else null
    val activeMiuixBackdrop = when {
        tabsOpen -> tabsMiuixBackdrop
        showAddressPillOnBrowse -> webMiuixBackdrop
        else -> pageBackdrop
    }
    var menuAnchorBounds by remember { mutableStateOf(Rect.Zero) }
    var downloadIconBounds by remember { mutableStateOf(Rect.Zero) }
    var popupRestingBounds by remember { mutableStateOf(Rect.Zero) }
    val navBarBottomPad = (navBarInset + 2.dp).coerceAtLeast(14.dp)
    val bottomChromePad = navBarBottomPad + if (isWebTabActive && s.toolbarPosition == ToolbarPosition.BOTTOM) 136.dp else 80.dp
    val imeBottomPad = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
    val devToolsBottomPad = if (isWebTabActive && state.activeTab.devToolsEnabled) {
        val barClearance = if (s.toolbarPosition == ToolbarPosition.BOTTOM) {
            bottomChromePad - 4.dp
        } else {
            navBarBottomPad + 64.dp
        }
        maxOf(barClearance, imeBottomPad)
    } else {
        0.dp
    }
    val barsVisible = !s.autoHideBars || !state.barsHiddenByScroll || tabsOpen || state.activeTab.isStartPage || state.activeTab.devToolsEnabled
    val canCollapseBottomBars = !s.autoHideBars &&
        showAddressPillOnBrowse &&
        s.toolbarPosition == ToolbarPosition.BOTTOM &&
        !tabsOpen &&
        !state.addressEditorOpen &&
        !state.menuSheetOpen &&
        !state.activeTab.devToolsEnabled
    val barsCollapsed = canCollapseBottomBars && state.barsHiddenByScroll
    val statusInsetPx = with(density) { statusInset.toPx() }.coerceAtLeast(1f)
    val statusInsetDpInt = statusInset.value.toInt().coerceAtLeast(0)
    // Crisp, clearly readable 3-stage collapse (Back -> Home|Tabs -> Menu + pill drop).
    val collapseProgress by animateFloatAsState(
        targetValue = if (barsCollapsed) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (barsCollapsed) 420 else 380,
            easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f),
        ),
        label = "scrollCollapse",
    )
    val smoothStep: (Float) -> Float = { t ->
        val c = t.coerceIn(0f, 1f)
        c * c * (3f - 2f * c)
    }
    val overlayActive = state.menuSheetOpen || state.addressEditorOpen
    val depthProgress by animateFloatAsState(
        targetValue = if (overlayActive) 1f else 0f,
        animationSpec = GlassMotion.arcBounds(overlayActive),
        label = "depthProgress",
    )
    val searchMorph by animateFloatAsState(
        targetValue = if (state.addressEditorOpen) 1f else 0f,
        animationSpec = GlassMotion.arcBounds(state.addressEditorOpen),
        label = "searchMorph",
    )

    // Aggregate download progress for the circular ring around the address bar Download icon.
    val activeDownloads = state.downloads.filter {
        it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED
    }
    val isDownloading = activeDownloads.isNotEmpty()
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { }
    var askedNotifPermission by remember { mutableStateOf(false) }
    LaunchedEffect(isDownloading) {
        if (isDownloading && !askedNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                askedNotifPermission = true
                notifPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
    val downloadProgress: Float? = if (!isDownloading) {
        null
    } else {
        val known = activeDownloads.filter { it.totalBytes > 0L }
        if (known.isNotEmpty()) {
            val total = known.sumOf { it.totalBytes }.coerceAtLeast(1L)
            val done = known.sumOf { it.downloadedBytes.coerceAtMost(it.totalBytes) }
            (done.toFloat() / total.toFloat()).coerceIn(0f, 1f)
        } else {
            null
        }
    }

    // Auto-collapse download popup into the Download icon 3 seconds after starting (never while confirming).
    val pendingConfirmItem = viewModel.pendingDownload
    val popupEvent = viewModel.activeDownloadPopup
    LaunchedEffect(popupEvent, pendingConfirmItem) {
        if (pendingConfirmItem == null && popupEvent != null) {
            kotlinx.coroutines.delay(3000L)
            viewModel.dismissDownloadPopup()
        }
    }
    val activePopupItem = popupEvent?.let { (id, _) ->
        state.downloads.firstOrNull { it.id == id }
    }
    val popupDownloadItem = pendingConfirmItem ?: activePopupItem
    val isPopupConfirmMode = pendingConfirmItem != null
    var lastPopupDownloadItem by remember { mutableStateOf<DownloadItem?>(null) }
    var lastPopupConfirmMode by remember { mutableStateOf(false) }
    if (popupDownloadItem != null) {
        lastPopupDownloadItem = popupDownloadItem
        lastPopupConfirmMode = isPopupConfirmMode
    }
    val downloadPopupVisible = popupDownloadItem != null && !downloadsOpen && !state.addressEditorOpen && !state.menuSheetOpen
    val downloadPopupProgress by animateFloatAsState(
        targetValue = if (downloadPopupVisible) 1f else 0f,
        animationSpec = GlassMotion.arcBounds(downloadPopupVisible),
        label = "dlPopupMorph",
    )

    // Auto-dismiss Closed tab + Undo pill after 4 seconds.
    val closedTabRecord = viewModel.recentlyClosedTab
    LaunchedEffect(closedTabRecord) {
        if (closedTabRecord != null) {
            kotlinx.coroutines.delay(4000L)
            viewModel.dismissClosedTabNotice()
        }
    }

    Scaffold {
    CompositionLocalProvider(LocalPageBackdrop provides pageBackdrop) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(outerBackdropBg),
    ) {
    val currentRootCover: () -> Float = {
        maxOf(
            libraryAnim.value * (1f - libraryDrag),
            downloadsAnim.value * (1f - downloadsDrag),
            settingsAnim.value * (1f - settingsDrag),
            themeAnim.value * (1f - themeDrag),
            scriptsAnim.value * (1f - scriptsDrag),
        )
    }
    val anySubpageAnimating = libraryOpen || downloadsOpen || settingsOpen || themeOpen || scriptsOpen ||
        libraryAnim.value > 0.001f || downloadsAnim.value > 0.001f ||
        settingsAnim.value > 0.001f || themeAnim.value > 0.001f || scriptsAnim.value > 0.001f
    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                val cover = currentRootCover()
                if (cover > 0.001f) {
                    translationX = -size.width * BackParallaxRatio * cover
                }
            },
    ) {
        // Live backdrop wrapper capturing the scaled background + dim scrim for the floating nav bar
        Box(
            modifier = Modifier
                .fillMaxSize()
                .kyantLayerBackdrop(navGlassBackdrop),
        ) {
        // Scaled background depth wrapper (dim + scale only — no background blur)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = depthProgress
                    if (p > 0.001f) {
                        val scale = 1f - 0.06f * p
                        scaleX = scale
                        scaleY = scale
                        shape = RoundedCornerShape((24f * p).dp)
                        clip = true
                    }
                }
                .background(surfaceColor),
        ) {
        // Live composited page scene (kept active through zoom transitions so FloatingAddressPill never flickers)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (showAddressPillOnBrowse) {
                        Modifier.kyantLayerBackdrop(pageSceneBackdrop)
                    } else {
                        Modifier
                    },
                ),
        ) {
        // 1. High-performance Safari-style tab switcher stack:
        //    - Active tab stays mounted underneath TabsScreen so it stays warm and renders during tab zoom (0 black flash).
        //    - tabsProgress.value is ONLY read inside graphicsLayer / drawWithContent (0 per-frame recompositions).
        val showTabsLayer = tabsOpen || tabsLayerVisible
        val showActiveTabLayer = true
        val maxTabsBlurPx = with(density) { 16.dp.toPx() }
        val blurEffectCache = remember { arrayOfNulls<Pair<Int, RenderEffect>>(1) }

        if (showActiveTabLayer) {
            val activeTab = state.activeTab
            Box(modifier = Modifier.fillMaxSize()) {
                // Underlying StartPage / previous-page preview for back-swipe & Menu blur (only when Menu is open)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (pageBackdrop != null && recordMenuBackdrop && !showTabsLayer) Modifier.miuixLayerBackdrop(pageBackdrop) else Modifier),
                ) {
                    if (activeTab.isStartPage) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .drawWithContent {
                                    startPageGraphicsLayer.record {
                                        this@drawWithContent.drawContent()
                                    }
                                    drawContent()
                                }
                                .background(surfaceColor),
                        ) {
                            StartPageScreen(
                                state = state,
                                viewModel = viewModel,
                                topPadding = 0.dp,
                                bottomPadding = bottomChromePad,
                                onOpenBookmarks = {
                                    if (!tabsOpen && state.activeTab.isStartPage) {
                                        scope.launch {
                                            runCatching { viewModel.setTabPreview(state.activeTabId, startPageGraphicsLayer.toImageBitmap()) }
                                        }
                                    }
                                    librarySection = 0
                                    libraryOpen = true
                                },
                                onOpenHistory = {
                                    if (!tabsOpen && state.activeTab.isStartPage) {
                                        scope.launch {
                                            runCatching { viewModel.setTabPreview(state.activeTabId, startPageGraphicsLayer.toImageBitmap()) }
                                        }
                                    }
                                    librarySection = 1
                                    libraryOpen = true
                                },
                            )
                        }
                    } else if (maxOf(webBackProgress.value, webDrag) > 0.001f) {
                        val wp = maxOf(webBackProgress.value, webDrag).coerceIn(0f, 1f)
                        if (viewModel.activeWebView()?.canGoBack() == true) {
                            val prevSnap = remember(activeTab.id, activeTab.url, viewModel.previewVersion) {
                                viewModel.getPreviousPageSnapshot(activeTab.id)
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(surfaceColor),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (prevSnap != null) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .graphicsLayer {
                                                translationX = -size.width * BackParallaxRatio * (1f - wp)
                                            },
                                    ) {
                                        Image(
                                            bitmap = prevSnap,
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            alignment = Alignment.TopCenter,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(Color.Black.copy(alpha = 0.24f * (1f - wp))),
                                        )
                                    }
                                } else {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = null,
                                        tint = (if (isDark) Color.White else Color.Black).copy(alpha = 0.35f * wp),
                                        modifier = Modifier
                                            .size(34.dp)
                                            .graphicsLayer {
                                                translationX = -size.width * 0.4f * (1f - wp)
                                            },
                                    )
                                }
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        translationX = -size.width * BackParallaxRatio * (1f - wp)
                                    },
                            ) {
                                StartPageScreen(
                                    state = state,
                                    viewModel = viewModel,
                                    topPadding = 0.dp,
                                    bottomPadding = bottomChromePad,
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.Black.copy(alpha = 0.24f * (1f - wp))),
                                )
                            }
                        }
                    } else {
                        Box(modifier = Modifier.fillMaxSize().background(surfaceColor))
                    }
                }

                // Live hardware WebView kept at FIXED statusInset padding (never resized during zoom -> zero stretch!).
                if (isWebTabActive) {
                    val wp = webBackProgress.value
                    val webBackEnabled = !anySubpageOpen && !modalOverlayOpen && !tabsOpen && !isZoomAnimating
                    PredictiveBackScreen(
                        enabled = webBackEnabled,
                        predictiveEnabled = s.predictiveGestures,
                        cardBackgroundColor = surfaceColor,
                        resetKey = "${activeTab.id}:${activeTab.url}",
                        onProgress = { p -> webDrag = p },
                        onPredictiveCommit = { webSkipExit = true },
                        onBack = {
                            if (webSkipExit) {
                                webSkipExit = false
                                performGoBackWithHold()
                            } else {
                                triggerWebBack()
                            }
                        },
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    if (wp > 0.001f) {
                                        translationX = size.width * wp
                                    }
                                },
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(
                                        top = if (statusBlurActive) 0.dp else statusInset,
                                        bottom = devToolsBottomPad,
                                    )
                                    .graphicsLayer {
                                        // Keep WebView stationary (translationY = 0f) so Chromium's compositor
                                        // scroll and touch coordinates NEVER fight each other on slow scrolls.
                                        compositingStrategy = CompositingStrategy.Offscreen
                                    }
                                    .then(if (webMiuixBackdrop != null && recordWebMiuixBackdrop) Modifier.miuixLayerBackdrop(webMiuixBackdrop) else Modifier),
                            ) {
                                key(activeTab.id) {
                                    BrowserWebView(
                                        tab = activeTab,
                                        viewModel = viewModel,
                                        isDark = isDark,
                                        statusInsetDp = if (statusBlurActive) statusInsetDpInt else 0,
                                        onRequestFileChooser = onRequestFileChooser,
                                        onShowCustomView = { view, cb ->
                                            customVideoView = view
                                            customVideoCallback = cb
                                        },
                                        onHideCustomView = {
                                            customVideoView = null
                                            customVideoCallback = null
                                        },
                                        onSslError = { host, handler ->
                                            pendingSsl = PendingSslError(host, handler)
                                        },
                                        onPageVisualReady = { wv, readyUrl ->
                                            val expected = webHoldTargetUrl
                                            if (webHoldSnapshot != null) {
                                                val urlMatches = expected == null ||
                                                    readyUrl.isNullOrBlank() ||
                                                    readyUrl.substringBefore('#') == expected.substringBefore('#')
                                                if (urlMatches) {
                                                    val clearHold = {
                                                        scope.launch {
                                                            val elapsed = System.currentTimeMillis() - webHoldSetAtMs
                                                            val minWait = (180L - elapsed).coerceAtLeast(0L)
                                                            if (minWait > 0L) kotlinx.coroutines.delay(minWait)
                                                            withFrameNanos { }
                                                            withFrameNanos { }
                                                            webHoldSnapshot = null
                                                            webHoldTargetUrl = null
                                                        }
                                                    }
                                                    if (wv != null) {
                                                        wv.postVisualStateCallback(
                                                            System.nanoTime(),
                                                            object : WebView.VisualStateCallback() {
                                                                override fun onComplete(requestId: Long) {
                                                                    clearHold()
                                                                }
                                                            },
                                                        )
                                                    } else {
                                                        clearHold()
                                                    }
                                                }
                                            }
                                        },
                                    )
                                }
                                if (activeTab.isLoading && activeTab.progress in 1..99) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(activeTab.progress / 100f)
                                            .height(2.5.dp)
                                            .align(Alignment.TopStart)
                                            .background(colorScheme.primary),
                                    )
                                }
                            }
                            // iOS Safari-style status bar attached inside the sliding page layer so the
                            // blurred header slides away WITH the webpage during swipe-back gestures.
                            // Extracted to a leaf composable reading activeWebScrollY only in graphicsLayer
                            // with a CONSTANT 4dp RenderEffect (0 recompositions, 0 RenderEffect churn on scroll).
                            if (showAddressPillOnBrowse && !tabsOpen) {
                                WebsiteStatusBarOverlay(
                                    viewModel = viewModel,
                                    webMiuixBackdrop = webMiuixBackdrop,
                                    blurEnabled = statusBlurActive,
                                    isDark = isDark,
                                    surfaceColor = surfaceColor,
                                    statusInset = statusInset,
                                    statusInsetPx = statusInsetPx,
                                    modifier = Modifier.align(Alignment.TopCenter),
                                )
                            }
                            if (wp > 0.001f) {
                                SlidingLeftEdgeShadow(isDark = isDark)
                            }
                        }
                    }
                    webHoldSnapshot?.let { hold ->
                        Image(
                            bitmap = hold,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            alignment = Alignment.TopCenter,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }

        if (showTabsLayer) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(surfaceColor)
                    .graphicsLayer {
                        val p = tabsProgress.value.coerceIn(0f, 1f)
                        val bgScale = if (!isZoomAnimating && p < 0.001f) 1f else 1.10f - 0.10f * p
                        scaleX = bgScale
                        scaleY = bgScale
                        alpha = (p * 2.0f).coerceIn(0f, 1f)
                        if (s.blurEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && p < 0.99f) {
                            // Quantize blur radius to 2px steps so RenderEffect isn't reallocated every frame.
                            val step = ((maxTabsBlurPx * (1f - p)) / 2f).roundToInt().coerceAtLeast(0)
                            if (step > 0) {
                                val cached = blurEffectCache[0]
                                renderEffect = if (cached != null && cached.first == step) {
                                    cached.second
                                } else {
                                    val r = (step * 2).toFloat()
                                    android.graphics.RenderEffect
                                        .createBlurEffect(r, r, android.graphics.Shader.TileMode.CLAMP)
                                        .asComposeRenderEffect()
                                        .also { blurEffectCache[0] = step to it }
                                }
                            } else {
                                renderEffect = null
                            }
                        } else {
                            renderEffect = null
                        }
                    }
                    .then(if (tabsMiuixBackdrop != null && recordMenuBackdrop) Modifier.miuixLayerBackdrop(tabsMiuixBackdrop) else Modifier),
            ) {
                TabsScreen(
                    state = state,
                    viewModel = viewModel,
                    bottomPadding = navBarBottomPad + 80.dp,
                    onJumpToBrowse = { openTabWithZoom(state.activeTabId, tabCardBoundsMap[state.activeTabId], null, null) },
                    onTabCardBounds = { id, rect ->
                        if (!isZoomAnimating || tabsProgress.value >= 0.995f) {
                            tabCardBoundsMap[id] = rect
                        }
                    },
                    onSelectTab = { id, rect -> openTabWithZoom(id, rect, null, null) },
                    onNewTab = { incognito, buttonBounds -> openNewTabWithZoom(incognito, buttonBounds) },
                    onCloseAllTabs = { freshId -> openTabWithZoom(freshId, null, viewModel.getStartPagePreview(), true) },
                    flyingTabId = if (isZoomAnimating) flyingTabId else null,
                    flyingTabProgress = { tabsProgress.value },
                    listState = tabsListState,
                    scrollBehavior = tabsScrollBehavior,
                )
            }
            if (isZoomAnimating && tabsLayerVisible) {
                val scrimColor = Color.Black
                val maxScrimAlpha = if (isDark) 0.40f else 0.18f
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val p = tabsProgress.value.coerceIn(0f, 1f)
                            alpha = if (p < 0.01f) 0f else (1f - p) * maxScrimAlpha
                        }
                        .background(scrimColor),
                )
            }
        }

        // Pure GPU-transformed flying card snapshot: ZERO per-frame recompositions, pure layer transform.
        val currentFlyingId = flyingTabId
        if (currentFlyingId != null) {
            val statusInsetPx = with(density) { statusInset.toPx() }
            val startTopPx = 0f
            val cardCornerPx = with(density) { SafariTabCardCorner.toPx() }
            val ringStrokeBasePx = with(density) { 2.dp.toPx() }
            val activeRingColor = colorScheme.primary.copy(alpha = 0.90f)
            val snap = flyingSnapshot
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val p = tabsProgress.value.coerceIn(0f, 1f)
                        val fullW = size.width.coerceAtLeast(1f)
                        val fullH = size.height.coerceAtLeast(1f)
                        val startH = (fullH - startTopPx).coerceAtLeast(1f)
                        val t = if (!activeZoomBounds.isEmpty) activeZoomBounds else estimateTabCardBounds(currentFlyingId)
                        val targetScale = (t.width / fullW).coerceIn(0.12f, 1f)
                        val scale = 1f + (targetScale - 1f) * p
                        val targetClipH = (t.height / targetScale).coerceIn(1f, startH)
                        val clipH = startH + (targetClipH - startH) * p
                        val visualCornerPx = cardCornerPx * p
                        val layerCornerPx = visualCornerPx / scale.coerceAtLeast(0.01f)

                        transformOrigin = TransformOrigin(0f, 0f)
                        scaleX = scale
                        scaleY = scale
                        translationX = t.left * p
                        translationY = startTopPx + (t.top - startTopPx) * p
                        shape = CroppedRoundedRectShape(clipH, layerCornerPx)
                        clip = true
                        shadowElevation = 20f * p
                        alpha = if (flyingRevealFade) flyingAlpha else 1f
                    }
                    .background(surfaceColor)
                    .drawWithContent {
                        drawContent()
                        // Smoothly animate the active selection ring appearing on minimize and dissolving on maximize.
                        val p = tabsProgress.value.coerceIn(0f, 1f)
                        val ringT = ((p - 0.30f) / 0.70f).coerceIn(0f, 1f)
                        val smoothRing = ringT * ringT * (3f - 2f * ringT)
                        if (smoothRing > 0.01f) {
                            val fullW = size.width.coerceAtLeast(1f)
                            val fullH = size.height.coerceAtLeast(1f)
                            val startH = (fullH - startTopPx).coerceAtLeast(1f)
                            val t = if (!activeZoomBounds.isEmpty) activeZoomBounds else estimateTabCardBounds(currentFlyingId)
                            val targetScale = (t.width / fullW).coerceIn(0.12f, 1f)
                            val scale = (1f + (targetScale - 1f) * p).coerceAtLeast(0.01f)
                            val targetClipH = (t.height / targetScale).coerceIn(1f, startH)
                            val clipH = (startH + (targetClipH - startH) * p).coerceAtMost(fullH)
                            val layerCornerPx = (cardCornerPx * p) / scale
                            val strokePx = (ringStrokeBasePx * (0.4f + 0.6f * smoothRing)) / scale
                            val halfStroke = strokePx / 2f
                            drawRoundRect(
                                color = activeRingColor.copy(alpha = activeRingColor.alpha * smoothRing),
                                topLeft = Offset(halfStroke, halfStroke),
                                size = Size((fullW - strokePx).coerceAtLeast(1f), (clipH - strokePx).coerceAtLeast(1f)),
                                cornerRadius = CornerRadius(
                                    (layerCornerPx - halfStroke).coerceAtLeast(0f),
                                    (layerCornerPx - halfStroke).coerceAtLeast(0f),
                                ),
                                style = Stroke(width = strokePx),
                            )
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (snap != null) {
                    Image(
                        bitmap = snap,
                        contentDescription = null,
                        contentScale = ContentScale.FillWidth,
                        alignment = Alignment.TopCenter,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = if (flyingIsIncognito) Icons.Rounded.DarkMode else Icons.Filled.Home,
                        contentDescription = null,
                        tint = colorScheme.onSurfaceVariantSummary.copy(alpha = 0.35f),
                        modifier = Modifier.size(48.dp),
                    )
                }
            }
        }
        // Close pageSceneBackdrop wrapper before FloatingAddressPill
        }

        // Top-position floating address pill when browsing a site
        AnimatedVisibility(
            visible = showAddressPillOnBrowse && s.toolbarPosition == ToolbarPosition.TOP && barsVisible,
            enter = slideInVertically(tween(200)) { -it } + fadeIn(tween(150)),
            exit = slideOutVertically(tween(180)) { -it } + fadeOut(tween(120)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 6.dp),
        ) {
            FloatingAddressPill(
                tab = state.activeTab,
                backdrop = activeGlassBackdrop,
                isDark = isDark,
                blurEnabled = s.blurEnabled,
                blurIntensity = s.blurIntensity,
                liquidGlassEnabled = s.liquidGlassEnabled,
                adBlockEnabled = s.adBlockEnabled,
                isDownloading = isDownloading,
                downloadProgress = downloadProgress,
                onDownloadIconBounds = { bounds ->
                    if (!bounds.isEmpty) downloadIconBounds = bounds
                },
                onBack = {
                    haptics.tap()
                    triggerWebBack()
                },
                onForward = {
                    haptics.tap()
                    viewModel.goForward()
                },
                onOpenEditor = {
                    haptics.tap()
                    viewModel.setAddressEditorOpen(true)
                },
                onReload = {
                    haptics.tap()
                    viewModel.reloadOrStop()
                },
                onDownloads = {
                    haptics.tap()
                    openDownloads()
                },
            )
        }

        // Find-in-page bar floating above bottom chrome
        AnimatedVisibility(
            visible = state.findState.active && !tabsOpen,
            enter = fadeIn(tween(140)),
            exit = fadeOut(tween(120)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = navBarBottomPad + if (showAddressPillOnBrowse && s.toolbarPosition == ToolbarPosition.BOTTOM) 132.dp else 76.dp),
        ) {
            FindInPageBar(state = state, viewModel = viewModel)
        }

        // Bottom-position floating address pill when browsing a site:
        // - Default (tinySearchBar = false): glides down & narrows beside the 48dp Menu circle as Home|Tabs tucks in.
        // - Tiny search bar (tinySearchBar = true): glides down & morphs into a tiny centered Safari-style domain pill
        //   while the Menu button smoothly shrinks and fades away.
        val cpRaw = collapseProgress.coerceIn(0f, 1f)
        val pillSlide = smoothStep((cpRaw - 0.38f) / 0.62f)
        val tinyProgress = if (s.tinySearchBar) smoothStep((cpRaw - 0.45f) / 0.55f) else 0f
        AnimatedVisibility(
            visible = showAddressPillOnBrowse && s.toolbarPosition == ToolbarPosition.BOTTOM && !state.addressEditorOpen && (!s.autoHideBars || barsVisible),
            enter = slideInVertically(tween(200)) { it } + fadeIn(tween(150)),
            exit = slideOutVertically(tween(180)) { it } + fadeOut(tween(120)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(
                    start = if (s.tinySearchBar) 18.dp else lerp(18.dp, 16.dp, pillSlide),
                    end = if (s.tinySearchBar) 18.dp else lerp(18.dp, 76.dp, pillSlide),
                    bottom = if (s.tinySearchBar) lerp(navBarBottomPad, (navBarBottomPad - 4.dp).coerceAtLeast(6.dp), tinyProgress) else navBarBottomPad,
                )
                .graphicsLayer {
                    translationY = -74.dp.toPx() * (1f - pillSlide)
                },
        ) {
            FloatingAddressPill(
                tab = state.activeTab,
                backdrop = activeGlassBackdrop,
                isDark = isDark,
                blurEnabled = s.blurEnabled,
                blurIntensity = s.blurIntensity,
                liquidGlassEnabled = s.liquidGlassEnabled,
                adBlockEnabled = s.adBlockEnabled,
                tinyProgress = tinyProgress,
                isDownloading = isDownloading,
                downloadProgress = downloadProgress,
                onDownloadIconBounds = { bounds ->
                    if (!bounds.isEmpty) downloadIconBounds = bounds
                },
                onExpandFromTiny = {
                    haptics.tap()
                    viewModel.setBarsHiddenByScroll(false)
                },
                onBack = {
                    haptics.tap()
                    triggerWebBack()
                },
                onForward = {
                    haptics.tap()
                    viewModel.goForward()
                },
                onOpenEditor = {
                    haptics.tap()
                    viewModel.setAddressEditorOpen(true)
                },
                onReload = {
                    haptics.tap()
                    viewModel.reloadOrStop()
                },
                onDownloads = {
                    haptics.tap()
                    openDownloads()
                },
            )
        }

        // Close scaled background depth wrapper before Menu popup & floating nav bar
        }

        // Subtle dim scrim behind Menu popup & floating Search bar (scales + dims background, no background blur)
        if (overlayActive || depthProgress > 0.005f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = (if (isDark) 0.36f else 0.18f) * depthProgress.coerceIn(0f, 1f)))
                    .clickable(
                        enabled = overlayActive,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {
                            if (state.menuSheetOpen) viewModel.setMenuSheetOpen(false)
                            if (state.addressEditorOpen) viewModel.setAddressEditorOpen(false)
                        },
                    ),
            )
        }
        // Close navGlassBackdrop wrapper before Menu popup & floating nav bar
        }

        // Exact Miuix GlassDropdownPopup anchored just above the bottom-right Menu circle
        if (!menuAnchorBounds.isEmpty) {
            val density = LocalDensity.current
            val popupAnchorBounds = remember(menuAnchorBounds, density) {
                val gapPx = with(density) { 10.dp.toPx() }
                val bottomY = (menuAnchorBounds.top - gapPx).coerceAtLeast(1f)
                Rect(
                    left = menuAnchorBounds.left,
                    top = (bottomY - menuAnchorBounds.height).coerceAtLeast(0f),
                    right = menuAnchorBounds.right,
                    bottom = bottomY,
                )
            }
            BrowserMenuSheet(
                state = state,
                viewModel = viewModel,
                anchorBounds = popupAnchorBounds,
                backdrop = activeMiuixBackdrop,
                onDismiss = { viewModel.setMenuSheetOpen(false) },
                onOpenBookmarks = {
                    if (!tabsOpen) {
                        if (state.activeTab.isStartPage) {
                            scope.launch {
                                runCatching { viewModel.setTabPreview(state.activeTabId, startPageGraphicsLayer.toImageBitmap()) }
                            }
                        } else {
                            viewModel.captureTabPreview()
                        }
                    }
                    librarySection = 0
                    libraryOpen = true
                },
                onOpenHistory = {
                    if (!tabsOpen) {
                        if (state.activeTab.isStartPage) {
                            scope.launch {
                                runCatching { viewModel.setTabPreview(state.activeTabId, startPageGraphicsLayer.toImageBitmap()) }
                            }
                        } else {
                            viewModel.captureTabPreview()
                        }
                    }
                    librarySection = 1
                    libraryOpen = true
                },
                onOpenDownloads = { downloadsOpen = true },
                onOpenScripts = { scriptsOpen = true },
                onOpenSettings = { settingsOpen = true },
                onOpenTheme = { themeOpen = true },
            )
        }

        // Floating "Closed <tab>" + Undo pill right above bottom nav bar
        AnimatedVisibility(
            visible = closedTabRecord != null && tabsOpen && !state.menuSheetOpen && !state.addressEditorOpen,
            enter = slideInVertically(tween(220, easing = safariZoomEasing)) { it / 2 } + fadeIn(tween(160)),
            exit = slideOutVertically(tween(180)) { it / 2 } + fadeOut(tween(140)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 16.dp, end = 16.dp, bottom = navBarBottomPad + 76.dp),
        ) {
            val rec = closedTabRecord
            if (rec != null) {
                val label = if (rec.tab.isStartPage) "New tab" else rec.tab.title.ifBlank { rec.tab.host }
                ClosedTabUndoPill(
                    label = "Closed $label",
                    backdrop = navGlassBackdrop,
                    isDark = isDark,
                    blurEnabled = s.blurEnabled,
                    blurIntensity = s.blurIntensity,
                    liquidGlassEnabled = s.floatingBottomBar && s.liquidGlassEnabled,
                    onUndo = {
                        haptics.confirm()
                        viewModel.undoCloseTab()
                    },
                )
            }
        }

        // 3-piece floating nav bar: [ Search/Back ]  [ Home | Tabs ]  [ Menu ]
        // Default on scroll-down over a website (bottom toolbar): Back + Home/Tabs collapse into Menu
        // while Menu shrinks to 48dp to match the address bar height.
        // With "Auto-hide bars on scroll" enabled, bars hide completely instead.
        val navRowVisible = barsVisible && !state.addressEditorOpen
        AnimatedVisibility(
            visible = navRowVisible,
            enter = fadeIn(tween(170)),
            exit = fadeOut(tween(100)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 16.dp, end = 16.dp, bottom = navBarBottomPad),
        ) {
            val inactiveColor = if (isDark) Color(0xFFD8D8DC) else Color(0xFF3A3A40)
            val accentColor = colorScheme.primary
            val useLens = s.floatingBottomBar && s.liquidGlassEnabled
            val cp = collapseProgress.coerceIn(0f, 1f)
            // Stage 1 (0.00 -> 0.42): Search/Back glides right & shrinks inside Home | Tabs.
            val backTuck = smoothStep(cp / 0.42f)
            val backAlpha = 1f - smoothStep((cp - 0.16f) / 0.26f)
            // Stage 2 (0.28 -> 0.76): Home | Tabs glides right & shrinks inside Menu.
            val tabsTuck = smoothStep((cp - 0.28f) / 0.48f)
            val tabsAlpha = 1f - smoothStep((cp - 0.50f) / 0.26f)
            // Stage 3 (0.45 -> 1.00): Menu smoothly scales down 64dp -> 48dp to match the address pill.
            val menuShrink = smoothStep((cp - 0.45f) / 0.55f)
            val showExpandedControls = cp < 0.88f

            Row(
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (showExpandedControls) {
                    // Left morphing pill: [ Search/Back ] on Home/Web  <->  [ + | Delete ] on Tabs
                    // Stage 1: glides right & tucks behind/inside [ Home | Tabs ].
                    val addTabBtnBoundsRef = remember { arrayOfNulls<Rect>(1) }
                    Box(
                        modifier = Modifier.graphicsLayer {
                            if (backTuck > 0.001f) {
                                transformOrigin = TransformOrigin(1f, 0.5f)
                                translationX = 88.dp.toPx() * backTuck
                                val sc = 1f - 0.55f * backTuck
                                scaleX = sc
                                scaleY = sc
                                alpha = backAlpha
                            }
                        },
                    ) {
                        MorphingLeftActionPill(
                            tabsOpen = tabsOpen,
                            showBack = showAddressPillOnBrowse,
                            backdrop = navGlassBackdrop,
                            isDark = isDark,
                            blurEnabled = s.blurEnabled,
                            blurIntensity = s.blurIntensity,
                            liquidGlassEnabled = useLens,
                            tint = if (isDark) Color(0xFFE5E5EA) else Color(0xFF2C2C2E),
                            onAddButtonBounds = { b -> if (!b.isEmpty) addTabBtnBoundsRef[0] = b },
                            onPrimaryClick = {
                                if (!barsCollapsed) {
                                    haptics.tap()
                                    if (showAddressPillOnBrowse) {
                                        triggerWebBack()
                                    } else {
                                        viewModel.setAddressEditorOpen(true)
                                    }
                                }
                            },
                            onNewTab = {
                                if (!barsCollapsed) {
                                    haptics.tap()
                                    openNewTabWithZoom(false, addTabBtnBoundsRef[0])
                                }
                            },
                            onCloseAllTabs = {
                                if (!barsCollapsed) {
                                    haptics.tap()
                                    closeAllTabsConfirmOpen = true
                                }
                            },
                        )
                    }

                    // Middle capsule pill: Home | Tabs ONLY
                    // Stage 2: glides right & shrinks cleanly behind/inside the [ Menu ] circle.
                    LiquidBottomTabs(
                        selectedTabIndex = { if (tabsOpen) 1 else 0 },
                        onTabSelected = { idx ->
                            if (!barsCollapsed) {
                                if (idx == 1 && !tabsOpen) {
                                    openTabsWithZoom()
                                } else if (idx == 0 && tabsOpen) {
                                    openTabWithZoom(state.activeTabId, tabCardBoundsMap[state.activeTabId], null, null)
                                }
                            }
                        },
                        backdrop = navGlassBackdrop,
                        tabsCount = navTabs.size,
                        isDark = isDark,
                        accentColor = accentColor,
                        blurEnabled = s.blurEnabled,
                        blurIntensity = s.blurIntensity,
                        liquidGlassEnabled = useLens,
                        modifier = Modifier
                            .weight(1f)
                            .graphicsLayer {
                                if (tabsTuck > 0.001f) {
                                    transformOrigin = TransformOrigin(1f, 0.5f)
                                    translationX = 76.dp.toPx() * tabsTuck
                                    scaleX = 1f - 0.78f * tabsTuck
                                    scaleY = 1f - 0.28f * tabsTuck
                                    alpha = tabsAlpha
                                }
                            },
                    ) {
                        navTabs.forEachIndexed { idx, tab ->
                            val selected = (if (tabsOpen) 1 else 0) == idx
                            // Always draw base content in inactiveColor: LiquidBottomTabs applies ColorFilter.tint(accentColor)
                            // exclusively inside the sliding pill layer so both Home and Tabs split cleanly half-white / half-accent.
                            val tint = inactiveColor
                            LiquidBottomTab(
                                onClick = {
                                    if (!barsCollapsed) {
                                        haptics.tick()
                                        if (idx == 1 && !tabsOpen) {
                                            openTabsWithZoom()
                                        } else if (idx == 0 && tabsOpen) {
                                            openTabWithZoom(state.activeTabId, tabCardBoundsMap[state.activeTabId], null, null)
                                        }
                                    }
                                },
                            ) {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = tab.label,
                                    tint = tint,
                                    modifier = Modifier.size(22.dp),
                                )
                                Text(
                                    text = tab.label,
                                    fontSize = 11.5.sp,
                                    fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                                    color = tint,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                } else {
                    Spacer(Modifier.weight(1f))
                }

                // Right circle: Menu — pure GPU scale pinned bottom-right.
                // - Default: scales 64dp -> 48dp to match the address pill.
                // - Tiny search bar: shrinks further and fades/slides out cleanly.
                val menuExit = if (s.tinySearchBar) smoothStep((cp - 0.58f) / 0.42f) else 0f
                Box(
                    modifier = Modifier
                        .graphicsLayer {
                            transformOrigin = TransformOrigin(1f, 1f)
                            val sc = (1f - 0.25f * menuShrink) * (1f - 0.42f * menuExit)
                            scaleX = sc
                            scaleY = sc
                            translationX = 24.dp.toPx() * menuExit
                            alpha = 1f - menuExit
                        }
                        .onGloballyPositioned { coords ->
                            menuAnchorBounds = coords.boundsInRoot()
                        },
                ) {
                    FloatingCircleActionButton(
                        icon = if (state.menuSheetOpen) Icons.Rounded.Close else Icons.Rounded.Menu,
                        contentDescription = if (state.menuSheetOpen) "Close menu" else "Menu",
                        backdrop = navGlassBackdrop,
                        isDark = isDark,
                        blurEnabled = s.blurEnabled,
                        blurIntensity = s.blurIntensity,
                        liquidGlassEnabled = useLens,
                        tint = if (isDark) Color(0xFFE5E5EA) else Color(0xFF2C2C2E),
                        onClick = {
                            if (menuExit < 0.5f) {
                                haptics.tick()
                                viewModel.setMenuSheetOpen(!state.menuSheetOpen)
                            }
                        },
                    )
                }
            }
        }
        // Subtle dim scrim over the browser root while a subpage slides over it
        if (anySubpageAnimating) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = 0.28f * currentRootCover().coerceIn(0f, 1f)
                    }
                    .background(Color.Black),
            )
        }
    }

        // Slide-in Library subpage (opened from Menu -> Bookmarks / History)
        PredictiveSlidePage(
            visible = libraryOpen || libraryAnim.value > 0.001f,
            openProgress = { libraryAnim.value },
            isDark = isDark,
        ) {
            PredictiveBackScreen(
                enabled = libraryOpen && !downloadsOpen && !settingsOpen && !themeOpen && !scriptsOpen && !modalOverlayOpen,
                predictiveEnabled = s.predictiveGestures,
                cardBackgroundColor = surfaceColor,
                onProgress = { libraryDrag = it },
                onPredictiveCommit = { librarySkipExit = true },
                onBack = { libraryOpen = false },
            ) {
                LibraryScreen(
                    state = state,
                    viewModel = viewModel,
                    initialSection = librarySection,
                    bottomPadding = navBarInset + 24.dp,
                    onBack = { libraryOpen = false },
                    onOpenUrl = { url ->
                        libraryOpen = false
                        viewModel.navigate(url)
                        if (tabsOpen) {
                            openTabWithZoom(state.activeTabId, tabCardBoundsMap[state.activeTabId], null, null)
                        }
                    },
                )
            }
        }

        // Downloads popup: bursts out of Download icon for confirmation (Download/Cancel),
        // then stays 3s while downloading (with Cancel × icon) before collapsing back into it.
        val renderPopupItem = popupDownloadItem ?: lastPopupDownloadItem
        val renderConfirmMode = if (popupDownloadItem != null) isPopupConfirmMode else lastPopupConfirmMode
        val targetPopupHeight = if (renderConfirmMode) 104.dp else 56.dp
        if (renderPopupItem != null && (downloadPopupVisible || downloadPopupProgress > 0.01f)) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(
                        start = 18.dp,
                        end = 18.dp,
                        bottom = navBarBottomPad + if (showAddressPillOnBrowse && s.toolbarPosition == ToolbarPosition.BOTTOM && barsVisible) 132.dp else 76.dp,
                    )
                    .fillMaxWidth()
                    .height(targetPopupHeight)
                    .onGloballyPositioned { coords ->
                        val b = coords.boundsInRoot()
                        if (!b.isEmpty) popupRestingBounds = b
                    }
                    .graphicsLayer {
                        val p = downloadPopupProgress.coerceIn(0f, 1f)
                        val hasAnchor = !downloadIconBounds.isEmpty && !popupRestingBounds.isEmpty
                        val dx = if (hasAnchor) downloadIconBounds.center.x - popupRestingBounds.center.x else size.width * 0.42f
                        val dy = if (hasAnchor) downloadIconBounds.center.y - popupRestingBounds.center.y else 52.dp.toPx()
                        translationX = dx * (1f - p)
                        translationY = dy * (1f - p)
                        alpha = (p * 1.65f).coerceIn(0f, 1f)
                    },
                contentAlignment = Alignment.Center,
            ) {
                DownloadStartedPopup(
                    item = renderPopupItem,
                    isConfirmMode = renderConfirmMode,
                    morphProgress = downloadPopupProgress,
                    backdrop = navGlassBackdrop,
                    isDark = isDark,
                    blurEnabled = s.blurEnabled,
                    blurIntensity = s.blurIntensity,
                    liquidGlassEnabled = s.floatingBottomBar && s.liquidGlassEnabled,
                    onConfirmDownload = {
                        haptics.confirm()
                        viewModel.confirmPendingDownload()
                    },
                    onCancelDownload = {
                        haptics.tick()
                        if (renderConfirmMode) {
                            viewModel.cancelPendingDownload()
                        } else {
                            viewModel.cancelDownload(renderPopupItem.id)
                            viewModel.dismissDownloadPopup()
                        }
                    },
                    onClick = {
                        if (!renderConfirmMode) {
                            haptics.tap()
                            viewModel.dismissDownloadPopup()
                            if (renderPopupItem.status == DownloadStatus.COMPLETED) {
                                viewModel.openDownload(renderPopupItem)
                            } else {
                                downloadsOpen = true
                            }
                        }
                    },
                )
            }
        }

        // Slide-in Downloads subpage (built-in downloader)
        PredictiveSlidePage(
            visible = downloadsOpen || downloadsAnim.value > 0.001f,
            openProgress = { downloadsAnim.value },
            isDark = isDark,
        ) {
            PredictiveBackScreen(
                enabled = downloadsOpen && !settingsOpen && !themeOpen && !scriptsOpen && !modalOverlayOpen,
                predictiveEnabled = s.predictiveGestures,
                cardBackgroundColor = surfaceColor,
                onProgress = { downloadsDrag = it },
                onPredictiveCommit = { downloadsSkipExit = true },
                onBack = { downloadsOpen = false },
            ) {
                DownloadsScreen(
                    state = state,
                    viewModel = viewModel,
                    bottomPadding = navBarInset + 24.dp,
                    onBack = { downloadsOpen = false },
                )
            }
        }

        // Slide-in Settings subpage (opened from Menu sheet)
        PredictiveSlidePage(
            visible = settingsOpen || settingsAnim.value > 0.001f,
            openProgress = { settingsAnim.value },
            coveredProgress = {
                if (settingsOpen) {
                    maxOf(
                        themeAnim.value * (1f - themeDrag),
                        scriptsAnim.value * (1f - scriptsDrag),
                    )
                } else {
                    0f
                }
            },
            isDark = isDark,
        ) {
            PredictiveBackScreen(
                enabled = settingsOpen && !themeOpen && !scriptsOpen && !modalOverlayOpen,
                predictiveEnabled = s.predictiveGestures,
                cardBackgroundColor = surfaceColor,
                onProgress = { settingsDrag = it },
                onPredictiveCommit = { settingsSkipExit = true },
                onBack = { settingsOpen = false },
            ) {
                SettingsScreen(
                    state = state,
                    viewModel = viewModel,
                    bottomPadding = navBarInset + 24.dp,
                    onBack = { settingsOpen = false },
                    onOpenTheme = { themeOpen = true },
                    onOpenScripts = { scriptsOpen = true },
                    onExportBackup = onExportBackup,
                    onImportBackup = onImportBackup,
                )
            }
        }

        // Slide-in Theme subpage (exact TrueColorOS animation)
        PredictiveSlidePage(
            visible = themeOpen || themeAnim.value > 0.001f,
            openProgress = { themeAnim.value },
            isDark = isDark,
        ) {
            PredictiveBackScreen(
                enabled = themeOpen && !scriptsOpen && !modalOverlayOpen,
                predictiveEnabled = s.predictiveGestures,
                cardBackgroundColor = surfaceColor,
                onProgress = { themeDrag = it },
                onPredictiveCommit = { themeSkipExit = true },
                onBack = { themeOpen = false },
            ) {
                ThemeScreen(
                    settings = s,
                    viewModel = viewModel,
                    onBack = { themeOpen = false },
                )
            }
        }

        // Slide-in Scripts & CSS subpage
        PredictiveSlidePage(
            visible = scriptsOpen || scriptsAnim.value > 0.001f,
            openProgress = { scriptsAnim.value },
            isDark = isDark,
        ) {
            PredictiveBackScreen(
                enabled = scriptsOpen && !modalOverlayOpen,
                predictiveEnabled = s.predictiveGestures,
                cardBackgroundColor = surfaceColor,
                onProgress = { scriptsDrag = it },
                onPredictiveCommit = { scriptsSkipExit = true },
                onBack = { scriptsOpen = false },
            ) {
                ScriptsScreen(
                    scripts = state.scripts,
                    viewModel = viewModel,
                    onBack = { scriptsOpen = false },
                )
            }
        }

        // Safari-style bottom floating search bar (morphs smoothly from the bottom-left Search icon)
        if (state.addressEditorOpen || searchMorph > 0.01f) {
            AddressEditorOverlay(
                state = state,
                viewModel = viewModel,
                backdrop = navGlassBackdrop,
                isDark = isDark,
                blurEnabled = s.blurEnabled,
                blurIntensity = s.blurIntensity,
                liquidGlassEnabled = s.floatingBottomBar && s.liquidGlassEnabled,
                searchMorph = searchMorph,
                onDismiss = { viewModel.setAddressEditorOpen(false) },
            )
        }

        // Fullscreen HTML5 video view
        customVideoView?.let { videoView ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black),
            ) {
                AndroidView(
                    factory = { ctx ->
                        (videoView.parent as? ViewGroup)?.removeView(videoView)
                        FrameLayout(ctx).apply {
                            addView(
                                videoView,
                                FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                ),
                            )
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }

    StriderGlassDialog(
        show = closeAllTabsConfirmOpen,
        title = "Close all tabs?",
        summary = "Closes ${state.tabs.size} open tab${if (state.tabs.size == 1) "" else "s"} and opens a fresh start page.",
        backdrop = tabsMiuixBackdrop,
        bottomPadding = 82.dp,
        onDismissRequest = { closeAllTabsConfirmOpen = false },
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TextButton(
                text = "Cancel",
                onClick = { closeAllTabsConfirmOpen = false },
                modifier = Modifier.weight(1f),
            )
            TextButton(
                text = "Close all",
                onClick = {
                    haptics.confirm()
                    closeAllTabsConfirmOpen = false
                    val freshId = viewModel.closeAllTabs()
                    openTabWithZoom(freshId, null, viewModel.getStartPagePreview(), true)
                },
                colors = ButtonDefaults.textButtonColorsPrimary(),
                modifier = Modifier.weight(1f),
            )
        }
    }

    var lastPendingSsl by remember { mutableStateOf<PendingSslError?>(null) }
    LaunchedEffect(pendingSsl) { if (pendingSsl != null) lastPendingSsl = pendingSsl }
    StriderGlassDialog(
        show = pendingSsl != null,
        title = "Connection not private",
        summary = lastPendingSsl?.let { "The SSL certificate for ${it.host} could not be verified. Continuing may expose your data." },
        backdrop = activeMiuixBackdrop,
        onDismissRequest = {
            lastPendingSsl?.handler?.cancel()
            pendingSsl = null
        },
    ) {
        val ssl = lastPendingSsl
        if (ssl != null) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TextButton(
                    text = "Go back",
                    onClick = {
                        ssl.handler.cancel()
                        pendingSsl = null
                    },
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    text = "Proceed",
                    onClick = {
                        ssl.handler.proceed()
                        pendingSsl = null
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
    }
    }
}

@Composable
private fun ClosedTabUndoPill(
    label: String,
    backdrop: com.kyant.backdrop.Backdrop?,
    isDark: Boolean,
    blurEnabled: Boolean,
    blurIntensity: Int,
    liquidGlassEnabled: Boolean,
    onUndo: () -> Unit,
) {
    val fgTint = if (isDark) Color(0xFFF2F2F7) else Color(0xFF1C1C1E)
    val undoBg = if (isDark) Color(0xFFF2F2F7) else Color(0xFF1C1C1E)
    val undoFg = if (isDark) Color(0xFF1C1C1E) else Color(0xFFF2F2F7)
    LiquidGlassPill(
        backdrop = backdrop,
        isDark = isDark,
        blurEnabled = blurEnabled,
        blurIntensity = blurIntensity,
        liquidGlassEnabled = liquidGlassEnabled,
        height = 54.dp,
        modifier = Modifier
            .widthIn(max = 420.dp)
            .fillMaxWidth(),
    ) {
        Spacer(Modifier.width(4.dp))
        Icon(
            imageVector = Icons.Filled.Layers,
            contentDescription = null,
            tint = fgTint.copy(alpha = 0.85f),
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            color = fgTint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(undoBg)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onUndo,
                )
                .padding(horizontal = 18.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Undo",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = undoFg,
            )
        }
    }
}

@Composable
private fun MorphingLeftActionPill(
    tabsOpen: Boolean,
    showBack: Boolean,
    backdrop: com.kyant.backdrop.Backdrop?,
    isDark: Boolean,
    blurEnabled: Boolean,
    blurIntensity: Int,
    liquidGlassEnabled: Boolean,
    tint: Color,
    onAddButtonBounds: (Rect) -> Unit,
    onPrimaryClick: () -> Unit,
    onNewTab: () -> Unit,
    onCloseAllTabs: () -> Unit,
) {
    val pillWidth by animateDpAsState(
        targetValue = if (tabsOpen) 112.dp else 64.dp,
        animationSpec = spring(dampingRatio = 0.84f, stiffness = 380f),
        label = "leftPillWidth",
    )
    LiquidGlassPill(
        backdrop = backdrop,
        isDark = isDark,
        blurEnabled = blurEnabled,
        blurIntensity = blurIntensity,
        liquidGlassEnabled = liquidGlassEnabled,
        height = 64.dp,
        modifier = Modifier
            .width(pillWidth)
            .height(64.dp),
    ) {
        AnimatedContent(
            targetState = tabsOpen,
            transitionSpec = {
                (fadeIn(tween(180)) + scaleIn(tween(220), initialScale = 0.78f)) togetherWith
                    (fadeOut(tween(120)) + scaleOut(tween(150), targetScale = 0.78f))
            },
            label = "leftPillContent",
            modifier = Modifier.fillMaxSize(),
        ) { inTabs ->
            if (inTabs) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .onGloballyPositioned { coords ->
                                onAddButtonBounds(coords.boundsInRoot())
                            }
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onNewTab,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "New tab",
                            tint = tint,
                            modifier = Modifier.size(25.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onCloseAllTabs,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Close all tabs",
                            tint = tint,
                            modifier = Modifier.size(23.dp),
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onPrimaryClick,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    AnimatedContent(
                        targetState = if (showBack) Icons.Rounded.ArrowBackIosNew else Icons.Rounded.Search,
                        transitionSpec = {
                            (fadeIn(tween(150)) + scaleIn(tween(150), initialScale = 0.72f)) togetherWith
                                (fadeOut(tween(110)) + scaleOut(tween(110), targetScale = 0.72f))
                        },
                        label = "leftSingleIcon",
                    ) { targetIcon ->
                        Icon(
                            imageVector = targetIcon,
                            contentDescription = if (showBack) "Back" else "Search",
                            tint = tint,
                            modifier = Modifier.size(if (targetIcon == Icons.Rounded.ArrowBackIosNew) 21.dp else 24.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingCircleActionButton(
    icon: ImageVector,
    contentDescription: String,
    backdrop: com.kyant.backdrop.Backdrop?,
    isDark: Boolean,
    blurEnabled: Boolean,
    blurIntensity: Int,
    liquidGlassEnabled: Boolean,
    tint: Color,
    circleSize: androidx.compose.ui.unit.Dp = 64.dp,
    iconSize: androidx.compose.ui.unit.Dp = 24.dp,
    onClick: () -> Unit,
) {
    LiquidGlassPill(
        backdrop = backdrop,
        isDark = isDark,
        blurEnabled = blurEnabled,
        blurIntensity = blurIntensity,
        liquidGlassEnabled = liquidGlassEnabled,
        height = circleSize,
        modifier = Modifier
            .size(circleSize)
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedContent(
                targetState = icon,
                transitionSpec = {
                    (fadeIn(tween(150)) + scaleIn(tween(150), initialScale = 0.72f)) togetherWith
                        (fadeOut(tween(110)) + scaleOut(tween(110), targetScale = 0.72f))
                },
                label = "circleIcon",
            ) { targetIcon ->
                Icon(
                    imageVector = targetIcon,
                    contentDescription = contentDescription,
                    tint = tint,
                    modifier = Modifier.size(iconSize),
                )
            }
        }
    }
}

@Composable
private fun FloatingAddressPill(
    tab: TabState,
    backdrop: com.kyant.backdrop.Backdrop?,
    isDark: Boolean,
    blurEnabled: Boolean,
    blurIntensity: Int,
    liquidGlassEnabled: Boolean,
    adBlockEnabled: Boolean,
    tinyProgress: Float = 0f,
    isDownloading: Boolean = false,
    downloadProgress: Float? = null,
    onDownloadIconBounds: (Rect) -> Unit = {},
    onExpandFromTiny: () -> Unit = {},
    onBack: () -> Unit,
    onForward: () -> Unit,
    onOpenEditor: () -> Unit,
    onReload: () -> Unit,
    onDownloads: () -> Unit,
) {
    val iconTint = if (isDark) Color(0xFFE5E5EA) else Color(0xFF2C2C2E)
    val tp = tinyProgress.coerceIn(0f, 1f)
    val expandedAlpha = (1f - tp * 1.9f).coerceIn(0f, 1f)
    val tinyAlpha = ((tp - 0.35f) / 0.65f).coerceIn(0f, 1f)
    val pillHeight = lerp(48.dp, 32.dp, tp)

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.BottomCenter,
    ) {
        if (tp < 0.99f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        transformOrigin = TransformOrigin(0.5f, 1f)
                        scaleX = 1f - 0.56f * tp
                        scaleY = 1f - 0.33f * tp
                        alpha = expandedAlpha
                    },
            ) {
                LiquidGlassPill(
                    backdrop = backdrop,
                    isDark = isDark,
                    blurEnabled = blurEnabled,
                    blurIntensity = blurIntensity,
                    liquidGlassEnabled = liquidGlassEnabled,
                    height = 48.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    IconButton(onClick = onBack, enabled = tp < 0.3f, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowBackIosNew,
                            contentDescription = "Back",
                            tint = iconTint,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    IconButton(
                        onClick = onForward,
                        enabled = tab.canGoForward && tp < 0.3f,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowBackIosNew,
                            contentDescription = "Forward",
                            tint = iconTint.copy(alpha = if (tab.canGoForward) 1f else 0.35f),
                            modifier = Modifier
                                .size(16.dp)
                                .graphicsLayer { scaleX = -1f },
                        )
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(99.dp))
                            .clickable(
                                enabled = tp < 0.3f,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onOpenEditor,
                            )
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val leadIcon = when {
                            tab.isIncognito -> Icons.Rounded.DarkMode
                            tab.url.startsWith("https://") -> Icons.Rounded.Lock
                            else -> Icons.Rounded.Shield
                        }
                        Icon(
                            imageVector = leadIcon,
                            contentDescription = null,
                            tint = if (tab.isIncognito) Color(0xFFA78BFA) else if (adBlockEnabled) colorScheme.primary else iconTint,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(
                            text = tab.host,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = iconTint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (tab.blockedCount > 0) {
                            Text(
                                text = "${tab.blockedCount}",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colorScheme.primary,
                                modifier = Modifier.padding(start = 4.dp),
                            )
                        }
                    }
                    IconButton(onClick = onReload, enabled = tp < 0.3f, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = if (tab.isLoading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                            contentDescription = if (tab.isLoading) "Stop" else "Reload",
                            tint = iconTint,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(
                        onClick = onDownloads,
                        enabled = tp < 0.3f,
                        modifier = Modifier
                            .size(34.dp)
                            .onGloballyPositioned { coords ->
                                onDownloadIconBounds(coords.boundsInRoot())
                            },
                    ) {
                        DownloadIconWithProgress(
                            isDownloading = isDownloading,
                            progress = downloadProgress,
                            iconTint = iconTint,
                        )
                    }
                }
            }
        }

        // Tiny centered Safari-style domain pill shown when collapsed with Tiny search bar enabled.
        if (tp > 0.01f) {
            Box(
                modifier = Modifier
                    .graphicsLayer {
                        transformOrigin = TransformOrigin(0.5f, 1f)
                        val sc = 0.86f + 0.14f * tinyAlpha
                        scaleX = sc
                        scaleY = sc
                        alpha = tinyAlpha
                    },
            ) {
                LiquidGlassPill(
                    backdrop = backdrop,
                    isDark = isDark,
                    blurEnabled = blurEnabled,
                    blurIntensity = blurIntensity,
                    liquidGlassEnabled = liquidGlassEnabled,
                    height = pillHeight.coerceAtMost(32.dp),
                    modifier = Modifier
                        .widthIn(min = 96.dp, max = 188.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .clickable(
                            enabled = tp > 0.5f,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onExpandFromTiny,
                        ),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = if (tab.isIncognito) Icons.Rounded.DarkMode else Icons.Rounded.Search,
                            contentDescription = null,
                            tint = iconTint.copy(alpha = 0.82f),
                            modifier = Modifier.size(13.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = tab.host,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = iconTint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DownloadIconWithProgress(
    isDownloading: Boolean,
    progress: Float?,
    iconTint: Color,
) {
    val accent = colorScheme.primary
    val animatedProgress by animateFloatAsState(
        targetValue = (progress ?: 0f).coerceIn(0f, 1f),
        animationSpec = tween(180),
        label = "dlIconProgress",
    )
    val spinTransition = if (isDownloading && progress == null) {
        rememberInfiniteTransition(label = "dlSpin")
    } else null
    val spinAngle = spinTransition?.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(950, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "dlSpinAngle",
    )?.value ?: 0f

    Box(
        modifier = Modifier.size(30.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (isDownloading) {
            Canvas(modifier = Modifier.size(28.dp)) {
                val stroke = Stroke(width = 2.3.dp.toPx(), cap = StrokeCap.Round)
                drawCircle(
                    color = iconTint.copy(alpha = 0.2f),
                    style = stroke,
                )
                if (progress != null) {
                    drawArc(
                        color = accent,
                        startAngle = -90f,
                        sweepAngle = (360f * animatedProgress).coerceAtLeast(6f),
                        useCenter = false,
                        style = stroke,
                    )
                } else {
                    drawArc(
                        color = accent,
                        startAngle = -90f + spinAngle,
                        sweepAngle = 100f,
                        useCenter = false,
                        style = stroke,
                    )
                }
            }
        }
        Icon(
            imageVector = Icons.Rounded.FileDownload,
            contentDescription = "Downloads",
            tint = if (isDownloading) accent else iconTint,
            modifier = Modifier.size(if (isDownloading) 15.dp else 18.dp),
        )
    }
}

@Composable
private fun DownloadStartedPopup(
    item: DownloadItem,
    isConfirmMode: Boolean,
    morphProgress: Float,
    backdrop: com.kyant.backdrop.Backdrop?,
    isDark: Boolean,
    blurEnabled: Boolean,
    blurIntensity: Int,
    liquidGlassEnabled: Boolean,
    onConfirmDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onClick: () -> Unit,
) {
    val fgTint = if (isDark) Color(0xFFF2F2F7) else Color(0xFF1C1C1E)
    val subTint = if (isDark) Color(0xFFAEAEB2) else Color(0xFF636366)
    val successGreen = Color(0xFF22C55E)
    val isCompleted = !isConfirmMode && item.status == DownloadStatus.COMPLETED
    val knownProgress = if (item.totalBytes > 0L) {
        (item.downloadedBytes.toFloat() / item.totalBytes.toFloat()).coerceIn(0f, 1f)
    } else {
        null
    }
    val pct = knownProgress?.let { (it * 100f).toInt() }
    val hostLabel = remember(item.url) {
        runCatching { Uri.parse(item.url).host?.removePrefix("www.") }.getOrNull().orEmpty()
    }
    val statusLine = when {
        isConfirmMode -> hostLabel.ifBlank { item.mimeType }
        item.status == DownloadStatus.COMPLETED -> "Download complete · ${
            StriderDownloader.formatBytes(
                if (item.totalBytes > 0L) item.totalBytes else item.downloadedBytes,
            )
        }"
        item.status == DownloadStatus.FAILED -> item.errorMessage.ifBlank { "Download failed" }
        item.status == DownloadStatus.CANCELLED -> "Cancelled"
        else -> buildString {
            append(if (item.downloadedBytes > 0L) "Downloading · " else "Starting download…")
            if (item.downloadedBytes > 0L) {
                append(StriderDownloader.formatBytes(item.downloadedBytes))
                if (item.totalBytes > 0L) {
                    append(" / ")
                    append(StriderDownloader.formatBytes(item.totalBytes))
                }
            }
        }
    }
    val contentReveal = ((morphProgress - 0.25f) / 0.55f).coerceIn(0f, 1f)
    val p = morphProgress.coerceAtLeast(0f)
    val targetH = if (isConfirmMode) 104f else 56f
    val cornerDp = if (isConfirmMode) (17f + 7f * p.coerceIn(0f, 1f)).dp else ((34f + 22f * p.coerceIn(0f, 1f)) / 2f).dp
    val surfaceTint = if (isDark) {
        Color(0xFF1C1C1E).copy(alpha = if (blurEnabled) 0.72f else 0.96f)
    } else {
        Color(0xFFF6F6F8).copy(alpha = if (blurEnabled) 0.78f else 0.96f)
    }
    val blurRadius = (blurIntensity * 2.5f).coerceIn(10f, 24f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .layout { measurable, constraints ->
                val fullW = constraints.maxWidth.coerceAtLeast(1)
                val minW = 34.dp.roundToPx().coerceAtMost(fullW)
                val curW = (minW + (fullW - minW) * p)
                    .roundToInt()
                    .coerceIn(minW, (fullW * 1.02f).roundToInt())
                val minH = 34.dp.roundToPx()
                val fullH = targetH.dp.roundToPx()
                val curH = (minH + (fullH - minH) * p)
                    .roundToInt()
                    .coerceIn(minH, (fullH * 1.04f).roundToInt())
                val placeable = measurable.measure(
                    constraints.copy(minWidth = curW, maxWidth = curW, minHeight = curH, maxHeight = curH),
                )
                layout(fullW, fullH) {
                    placeable.placeRelative(
                        x = (fullW - placeable.width) / 2,
                        y = (fullH - placeable.height) / 2,
                    )
                }
            },
    ) {
        val cardContent: @Composable () -> Unit = {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = if (isConfirmMode) 14.dp else 10.dp, vertical = if (isConfirmMode) 10.dp else 0.dp),
                verticalArrangement = if (isConfirmMode) Arrangement.SpaceBetween else Arrangement.Center,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (isCompleted) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(successGreen.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Download complete",
                                tint = successGreen,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    } else {
                        DownloadIconWithProgress(
                            isDownloading = !isConfirmMode && (item.status == DownloadStatus.DOWNLOADING || item.status == DownloadStatus.QUEUED),
                            progress = knownProgress,
                            iconTint = fgTint,
                        )
                    }
                    if (morphProgress > 0.22f) {
                        Spacer(Modifier.width(10.dp))
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .graphicsLayer { alpha = contentReveal },
                        ) {
                            Text(
                                text = item.fileName,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = fgTint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = statusLine,
                                fontSize = 11.5.sp,
                                color = subTint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (!isConfirmMode) {
                            if (isCompleted) {
                                Box(
                                    modifier = Modifier
                                        .graphicsLayer { alpha = contentReveal }
                                        .padding(start = 8.dp)
                                        .clip(CircleShape)
                                        .background(successGreen)
                                        .clickable(
                                            enabled = morphProgress > 0.4f,
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null,
                                            onClick = onClick,
                                        )
                                        .padding(horizontal = 13.dp, vertical = 6.dp),
                                ) {
                                    Text(
                                        text = "Open",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White,
                                    )
                                }
                            } else {
                                if (pct != null) {
                                    Text(
                                        text = "$pct%",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colorScheme.primary,
                                        modifier = Modifier
                                            .graphicsLayer { alpha = contentReveal }
                                            .padding(start = 6.dp, end = 2.dp),
                                    )
                                }
                                if (item.status == DownloadStatus.DOWNLOADING || item.status == DownloadStatus.QUEUED) {
                                    IconButton(
                                        onClick = onCancelDownload,
                                        modifier = Modifier
                                            .size(30.dp)
                                            .graphicsLayer { alpha = contentReveal },
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Cancel download",
                                            tint = subTint,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (isConfirmMode && morphProgress > 0.28f) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer { alpha = contentReveal },
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(fgTint.copy(alpha = 0.10f))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = onCancelDownload,
                                )
                                .padding(horizontal = 16.dp, vertical = 7.dp),
                        ) {
                            Text(
                                text = "Cancel",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = fgTint,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colorScheme.primary)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = onConfirmDownload,
                                )
                                .padding(horizontal = 16.dp, vertical = 7.dp),
                        ) {
                            Text(
                                text = "Download",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                            )
                        }
                    }
                }
            }
        }

        if (isConfirmMode) {
            val shapeMod = if (backdrop != null && blurEnabled) {
                Modifier.drawBackdrop(
                    backdrop = backdrop,
                    shape = { RoundedRectangle(cornerDp) },
                    effects = {
                        vibrancy()
                        blur(blurRadius.dp.toPx())
                    },
                    highlight = { Highlight.Default.copy(alpha = 0.16f) },
                    shadow = {
                        Shadow(
                            radius = 18.dp,
                            color = Color.Black.copy(alpha = if (isDark) 0.35f else 0.12f),
                        )
                    },
                    onDrawSurface = { drawRect(surfaceTint) },
                )
            } else {
                Modifier
                    .clip(RoundedCornerShape(cornerDp))
                    .background(surfaceTint)
            }
            Box(modifier = Modifier.fillMaxSize().then(shapeMod)) {
                cardContent()
            }
        } else {
            LiquidGlassPill(
                backdrop = backdrop,
                isDark = isDark,
                blurEnabled = blurEnabled,
                blurIntensity = blurIntensity,
                liquidGlassEnabled = liquidGlassEnabled,
                height = (34f + 22f * p.coerceIn(0f, 1.04f)).dp,
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        enabled = morphProgress > 0.4f,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onClick,
                    ),
            ) {
                cardContent()
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun BrowserWebView(
    tab: TabState,
    viewModel: StriderViewModel,
    isDark: Boolean,
    statusInsetDp: Int,
    onRequestFileChooser: (ValueCallback<Array<Uri>>, Intent) -> Unit,
    onShowCustomView: (View, WebChromeClient.CustomViewCallback) -> Unit,
    onHideCustomView: () -> Unit,
    onSslError: (String, SslErrorHandler) -> Unit,
    onPageVisualReady: (WebView?, String?) -> Unit,
) {
    val context = LocalContext.current
    val latestStatusInsetDp by rememberUpdatedState(statusInsetDp)
    val latestDesktopMode by rememberUpdatedState(tab.desktopMode)
    val latestIsDark by rememberUpdatedState(isDark)
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            val wv = viewModel.getOrTrackWebView(tab.id) {
                WebView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    setLayerType(View.LAYER_TYPE_HARDWARE, null)
                    viewModel.applySettingsToWebView(this, tab.desktopMode)
                    addJavascriptInterface(
                        object {
                            @JavascriptInterface
                            fun isShieldEnabled(pageUrl: String?): Boolean {
                                val s = viewModel.uiState.settings
                                return AdBlocker.isShieldEnabledForUrl(
                                    pageUrl = pageUrl,
                                    enabled = s.adBlockEnabled,
                                    allowlistedHosts = s.allowlistedHosts,
                                )
                            }

                            @JavascriptInterface
                            fun shouldBlock(url: String?, pageUrl: String?, type: String?): Boolean {
                                if (url.isNullOrBlank()) return false
                                val s = viewModel.uiState.settings
                                val blocked = AdBlocker.shouldBlockUrl(
                                    url = url,
                                    pageUrl = pageUrl,
                                    requestType = type ?: "xmlhttprequest",
                                    enabled = s.adBlockEnabled,
                                    allowlistedHosts = s.allowlistedHosts,
                                    customBlockHosts = s.customBlockHosts,
                                )
                                if (blocked) {
                                    post { viewModel.onAdBlocked(tab.id) }
                                }
                                return blocked
                            }
                        },
                        "__webeeShields",
                    )
                    addJavascriptInterface(
                        object {
                            @JavascriptInterface
                            fun fetchScript(url: String?, requestId: String?) {
                                if (url.isNullOrBlank() || requestId.isNullOrBlank()) return
                                post {
                                    viewModel.fetchScriptForDevTools(tab.id, url, requestId)
                                }
                            }

                            @JavascriptInterface
                            fun probeResource(url: String?, includeBody: Boolean, requestId: String?) {
                                if (url.isNullOrBlank() || requestId.isNullOrBlank()) return
                                post {
                                    viewModel.probeResourceForDevTools(tab.id, url, includeBody, requestId)
                                }
                            }

                            @JavascriptInterface
                            fun getNetworkState(): String = DevToolsEngine.getNetworkStateJson(tab.id)

                            @JavascriptInterface
                            fun clearNetworkLog() {
                                DevToolsEngine.clearRequests(tab.id)
                            }

                            @JavascriptInterface
                            fun setThrottle(mode: String?) {
                                if (!mode.isNullOrBlank()) DevToolsEngine.setThrottle(tab.id, mode)
                            }

                            @JavascriptInterface
                            fun addBlockPattern(pattern: String?) {
                                if (!pattern.isNullOrBlank()) DevToolsEngine.addBlockPattern(tab.id, pattern)
                            }

                            @JavascriptInterface
                            fun removeBlockPattern(pattern: String?) {
                                if (!pattern.isNullOrBlank()) DevToolsEngine.removeBlockPattern(tab.id, pattern)
                            }

                            @JavascriptInterface
                            fun getCertificate(): String = viewModel.getTabCertificateJson(tab.id)
                        },
                        "__webeeDevTools",
                    )
                    if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
                        val registered = runCatching {
                            WebViewCompat.addDocumentStartJavaScript(
                                this,
                                AdBlocker.DOCUMENT_START_SHIELD_JS,
                                setOf("*"),
                            )
                        }
                        if (registered.isFailure) { /* fallback runs in onPageStarted */ }
                    }
                    setDownloadListener { url, ua, cd, mime, _ ->
                        viewModel.requestDownloadConfirmation(url, ua, cd, mime, referer = this.url.orEmpty())
                    }
                    setFindListener { activeOrdinal, numberOfMatches, _ ->
                        viewModel.onFindMatches(activeOrdinal, numberOfMatches)
                    }
                    setOnScrollChangeListener { _, _, scrollY, _, oldScrollY ->
                        viewModel.setTabScrollY(tab.id, scrollY)
                        val dy = scrollY - oldScrollY
                        if (dy > 24 && scrollY > 120) {
                            viewModel.setBarsHiddenByScroll(true)
                        } else if (dy < -18 || scrollY < 60) {
                            viewModel.setBarsHiddenByScroll(false)
                        }
                    }
                    webViewClient = object : WebViewClient() {
                        override fun shouldInterceptRequest(
                            view: WebView?,
                            request: WebResourceRequest?,
                        ): WebResourceResponse? {
                            val req = request ?: return null
                            val s = viewModel.uiState.settings
                            val currentTab = viewModel.uiState.tabs.firstOrNull { it.id == tab.id }
                            val result = AdBlocker.interceptRequest(
                                tabId = tab.id,
                                request = req,
                                fallbackPageUrl = currentTab?.url,
                                fallbackPageHost = currentTab?.host,
                                enabled = s.adBlockEnabled,
                                allowlistedHosts = s.allowlistedHosts,
                                customBlockHosts = s.customBlockHosts,
                            )
                            return if (result.blocked) {
                                if (DevToolsEngine.isEnabled(tab.id)) {
                                    DevToolsEngine.recordShieldBlocked(tab.id, req)
                                }
                                view?.post { viewModel.onAdBlocked(tab.id) }
                                result.response ?: AdBlocker.blockedResponse()
                            } else {
                                if (DevToolsEngine.isEnabled(tab.id)) {
                                    DevToolsEngine.interceptIfDevTools(tab.id, req)?.let { return it }
                                }
                                super.shouldInterceptRequest(view, req)
                            }
                        }

                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?,
                        ): Boolean {
                            val uri = request?.url ?: return false
                            val scheme = uri.scheme?.lowercase() ?: return false
                            if (scheme == "http" || scheme == "https" || scheme == "file" || scheme == "about") {
                                if (request.isForMainFrame) {
                                    view?.url?.takeIf { it.isNotBlank() && it != uri.toString() }?.let { prev ->
                                        viewModel.capturePageSnapshot(tab.id, prev)
                                    }
                                }
                                return false
                            }
                            return runCatching {
                                val intent = if (scheme == "intent") {
                                    Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME)
                                } else {
                                    Intent(Intent.ACTION_VIEW, uri)
                                }
                                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                context.startActivity(intent)
                                true
                            }.getOrDefault(true)
                        }

                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                            val u = url ?: return
                            AdBlocker.recordMainFrameUrl(tab.id, u)
                            viewModel.updateTab(tab.id) {
                                it.copy(
                                    url = u,
                                    isLoading = true,
                                    progress = 10,
                                    canGoBack = view?.canGoBack() == true,
                                    canGoForward = view?.canGoForward() == true,
                                )
                            }
                            view?.let { wv ->
                                if (viewModel.uiState.settings.adBlockEnabled) {
                                    wv.evaluateJavascript(AdBlocker.DOCUMENT_START_SHIELD_JS, null)
                                }
                                viewModel.injectEarlyAdBlockCosmetics(wv, u)
                                injectStatusBarTopPadding(wv, latestStatusInsetDp, latestDesktopMode)
                            }
                        }

                        override fun onPageCommitVisible(view: WebView?, url: String?) {
                            super.onPageCommitVisible(view, url)
                            viewModel.markPageCommitted(tab.id, url ?: view?.url)
                            view?.let { injectStatusBarTopPadding(it, latestStatusInsetDp, latestDesktopMode) }
                            onPageVisualReady(view, url)
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            val u = url ?: return
                            val title = view?.title?.takeIf { it.isNotBlank() } ?: u
                            viewModel.markPageCommitted(tab.id, u)
                            viewModel.updateTab(tab.id) {
                                it.copy(
                                    url = u,
                                    title = title,
                                    isLoading = false,
                                    progress = 100,
                                    canGoBack = view?.canGoBack() == true,
                                    canGoForward = view?.canGoForward() == true,
                                )
                            }
                            viewModel.recordHistory(tab.id, title, u)
                            onPageVisualReady(view, u)
                            view?.let {
                                viewModel.updateTabCertificateJson(tab.id, DevToolsEngine.getCertificateJson(it))
                                viewModel.injectScriptsAndStyles(it, u)
                                injectStatusBarTopPadding(it, latestStatusInsetDp, latestDesktopMode)
                                viewModel.injectDevToolsIfEnabled(it, tab.id, latestIsDark)
                            }
                            view?.postDelayed({
                                viewModel.captureTabPreview(tab.id)
                                viewModel.capturePageSnapshot(tab.id, u, requireCommitted = true)
                                injectStatusBarTopPadding(view, latestStatusInsetDp, latestDesktopMode)
                            }, 350L)
                            view?.postDelayed({
                                injectStatusBarTopPadding(view, latestStatusInsetDp, latestDesktopMode)
                            }, 1200L)
                        }

                        override fun doUpdateVisitedHistory(
                            view: WebView?,
                            url: String?,
                            isReload: Boolean,
                        ) {
                            viewModel.updateTab(tab.id) {
                                it.copy(
                                    url = url ?: it.url,
                                    canGoBack = view?.canGoBack() == true,
                                    canGoForward = view?.canGoForward() == true,
                                )
                            }
                            if (!isReload && !url.isNullOrBlank() && !viewModel.isRecentBackNav(tab.id)) {
                                view?.postDelayed({
                                    viewModel.capturePageSnapshot(tab.id, url, requireCommitted = true)
                                }, 350L)
                            }
                        }

                        override fun onReceivedSslError(
                            view: WebView?,
                            handler: SslErrorHandler?,
                            error: SslError?,
                        ) {
                            if (handler == null) return
                            val host = runCatching { Uri.parse(error?.url).host }.getOrNull() ?: "this site"
                            onSslError(host, handler)
                        }
                    }
                    webChromeClient = object : WebChromeClient() {
                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                            viewModel.updateTab(tab.id) {
                                it.copy(progress = newProgress, isLoading = newProgress < 100)
                            }
                        }

                        override fun onReceivedTitle(view: WebView?, title: String?) {
                            if (!title.isNullOrBlank()) {
                                viewModel.updateTab(tab.id) { it.copy(title = title) }
                            }
                        }

                        override fun onShowFileChooser(
                            webView: WebView?,
                            filePathCallback: ValueCallback<Array<Uri>>?,
                            fileChooserParams: FileChooserParams?,
                        ): Boolean {
                            if (filePathCallback == null || fileChooserParams == null) return false
                            val intent = runCatching { fileChooserParams.createIntent() }
                                .getOrElse { Intent(Intent.ACTION_GET_CONTENT).apply { type = "*/*" } }
                            onRequestFileChooser(filePathCallback, intent)
                            return true
                        }

                        override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                            if (view != null && callback != null) {
                                onShowCustomView(view, callback)
                            }
                        }

                        override fun onHideCustomView() {
                            onHideCustomView()
                        }

                        override fun onGeolocationPermissionsShowPrompt(
                            origin: String?,
                            callback: GeolocationPermissions.Callback?,
                        ) {
                            callback?.invoke(origin, false, false)
                        }

                        override fun onPermissionRequest(request: PermissionRequest?) {
                            request?.deny()
                        }
                    }
                    if (tab.url.isNotBlank()) {
                        val headers = if (viewModel.uiState.settings.doNotTrack) mapOf("DNT" to "1") else emptyMap()
                        loadUrl(tab.url, headers)
                    }
                }
            }
            (wv.parent as? ViewGroup)?.removeView(wv)
            wv
        },
        update = { wv ->
            if (tab.url.isNotBlank() && wv.url.isNullOrBlank()) {
                val headers = if (viewModel.uiState.settings.doNotTrack) mapOf("DNT" to "1") else emptyMap()
                wv.loadUrl(tab.url, headers)
            }
            if (!wv.url.isNullOrBlank()) {
                injectStatusBarTopPadding(wv, statusInsetDp, tab.desktopMode)
            }
        },
    )
}

private class CroppedRoundedRectShape(
    private val visibleHeightPx: Float,
    private val cornerRadiusPx: Float,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val r = cornerRadiusPx.coerceAtLeast(0f)
        val h = visibleHeightPx.coerceIn(1f, size.height.coerceAtLeast(1f))
        return Outline.Rounded(
            RoundRect(
                left = 0f,
                top = 0f,
                right = size.width,
                bottom = h,
                cornerRadius = CornerRadius(r, r),
            ),
        )
    }
}

@Composable
private fun PredictiveSlidePage(
    visible: Boolean,
    openProgress: () -> Float,
    coveredProgress: () -> Float = { 0f },
    isDark: Boolean,
    content: @Composable () -> Unit,
) {
    if (!visible) return
    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                val open = openProgress().coerceIn(0f, 1f)
                val cover = coveredProgress().coerceIn(0f, 1f)
                translationX = size.width * (1f - open) - size.width * BackParallaxRatio * cover
            },
    ) {
        content()
        val cover = coveredProgress().coerceIn(0f, 1f)
        if (cover > 0.001f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.28f * cover)),
            )
        }
        val open = openProgress().coerceIn(0f, 1f)
        if (open in 0.001f..0.999f) {
            SlidingLeftEdgeShadow(isDark = isDark)
        }
    }
}

@Composable
private fun SlidingLeftEdgeShadow(isDark: Boolean) {
    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = (-16).dp)
                .width(16.dp)
                .fillMaxHeight()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = if (isDark) 0.42f else 0.20f),
                        ),
                    ),
                ),
        )
        if (isDark) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(0.75.dp)
                    .fillMaxHeight()
                    .background(Color.White.copy(alpha = 0.08f)),
            )
        }
    }
}

/**
 * Leaf composable for the iOS Safari-style status bar overlay over websites.
 * - Reads [StriderViewModel.activeWebScrollY] ONLY inside graphicsLayer (0 recompositions of StriderRoot).
 * - Uses a CONSTANT 4dp Miuix progressiveTextureBlur RenderEffect faded via GPU alpha
 *   (0 RenderEffect reallocations, 0 shader churn on slow scrolls).
 */
@Composable
private fun WebsiteStatusBarOverlay(
    viewModel: StriderViewModel,
    webMiuixBackdrop: LayerBackdrop?,
    blurEnabled: Boolean,
    isDark: Boolean,
    surfaceColor: Color,
    statusInset: Dp,
    statusInsetPx: Float,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val baseTint = if (isDark) Color.Black else surfaceColor
    val topTargetAlpha = if (isDark) 0.56f else 0.62f
    val midTargetAlpha = if (isDark) 0.22f else 0.26f
    val blurRadiusPx = with(density) { 4.dp.toPx() }
    val scrollFraction = { (viewModel.activeWebScrollY.toFloat() / statusInsetPx).coerceIn(0f, 1f) }

    Box(modifier = modifier.fillMaxWidth()) {
        if (webMiuixBackdrop != null && blurEnabled) {
            // Layer 1: Constant 4dp live progressive Gaussian blur, faded in purely on the GPU.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(statusInset + 8.dp)
                    .graphicsLayer { alpha = scrollFraction() }
                    .progressiveTextureBlur(
                        backdrop = webMiuixBackdrop,
                        shape = RectangleShape,
                        blurRadius = blurRadiusPx,
                        gradient = ProgressiveBlur.Top,
                    )
                    .background(
                        Brush.verticalGradient(
                            0f to baseTint.copy(alpha = topTargetAlpha),
                            0.65f to baseTint.copy(alpha = midTargetAlpha),
                            1f to Color.Transparent,
                        ),
                    ),
            )
            // Layer 2: Solid bar at scrollY == 0, faded out purely on the GPU as the page scrolls under.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(statusInset)
                    .graphicsLayer { alpha = 1f - scrollFraction() }
                    .background(baseTint),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(statusInset)
                    .background(baseTint),
            )
        }
    }
}

private fun injectStatusBarTopPadding(
    webView: WebView,
    statusInsetDp: Int,
    desktopMode: Boolean,
) {
    val padPx = if (desktopMode || statusInsetDp <= 0) 0 else statusInsetDp
    val js = """
        (function(){
          var d=document,h=d.documentElement||d.head;
          if(!h)return;
          var id='__webee_status_pad';
          var st=d.getElementById(id);
          var attr='data-webee-fixed-top';
          var css=${padPx}>0?'html{padding-top:${padPx}px!important;}['+attr+'="1"]{top:${padPx}px!important;}':'';
          if(${padPx}===0){
            if(st)st.textContent='';
            var old=d.querySelectorAll('['+attr+']');
            for(var j=0;j<old.length;j++)old[j].removeAttribute(attr);
            return;
          }
          if(!st){st=d.createElement('style');st.id=id;(d.head||h).appendChild(st);}
          if(st.textContent!==css)st.textContent=css;
          var vw=window.innerWidth||d.documentElement.clientWidth||0;
          var els=d.querySelectorAll('ytm-mobile-topbar-renderer,#header-bar,.mobile-topbar-header,header,nav,[role="banner"]');
          for(var i=0;i<els.length;i++){
            var el=els[i];
            if(!el||!el.getBoundingClientRect)continue;
            var cs=window.getComputedStyle(el);
            if(cs.position!=='fixed')continue;
            var r=el.getBoundingClientRect();
            if(r.height>=28&&r.height<=88&&r.width>=vw*0.75&&r.top>=-4&&r.top<=4){
              el.setAttribute(attr,'1');
            }
          }
        })();
    """.trimIndent()
    webView.evaluateJavascript(js, null)
}
