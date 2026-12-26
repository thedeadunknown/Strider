package com.strider.browser.ui

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.view.View
import android.view.ViewGroup
import android.webkit.GeolocationPermissions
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
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.kyant.backdrop.backdrops.layerBackdrop as kyantLayerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop as rememberKyantLayerBackdrop
import com.strider.browser.data.AdBlocker
import com.strider.browser.model.TabState
import com.strider.browser.model.ToolbarPosition
import com.strider.browser.ui.components.LiquidGlassPill
import com.strider.browser.ui.components.LocalPageBackdrop
import com.strider.browser.ui.components.rememberAppHaptics
import com.strider.browser.ui.components.rememberMiuixBlurBackdrop
import com.strider.browser.ui.liquid.LiquidBottomTab
import com.strider.browser.ui.liquid.LiquidBottomTabs
import com.strider.browser.ui.screens.AddressEditorOverlay
import com.strider.browser.ui.screens.BrowserMenuSheet
import com.strider.browser.ui.screens.FindInPageBar
import com.strider.browser.ui.screens.LibraryScreen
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
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.layerBackdrop as miuixLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.window.WindowDialog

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
    StriderMiuixTheme(settings = viewModel.uiState.settings) {
        StriderRoot(
            viewModel = viewModel,
            onRequestFileChooser = onRequestFileChooser,
            onExportBackup = onExportBackup,
            onImportBackup = onImportBackup,
        )
    }
}

private data class PendingSslError(
    val host: String,
    val handler: SslErrorHandler,
)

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
        NavTab("Home", Icons.Filled.Public),
        NavTab(if (state.tabs.size > 1) "Tabs (${state.tabs.size})" else "Tabs", Icons.Filled.Layers),
        NavTab("Library", Icons.Filled.Bookmark),
        NavTab("Menu", Icons.Filled.Menu),
    )
    // Pager has 3 real pages (Home=0, Tabs=1, Library=2); Menu (index 3) opens the Via-style bottom sheet.
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 3 })

    var librarySection by rememberSaveable { mutableStateOf(0) }
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    var themeOpen by rememberSaveable { mutableStateOf(false) }
    var scriptsOpen by rememberSaveable { mutableStateOf(false) }
    var customVideoView by remember { mutableStateOf<View?>(null) }
    var customVideoCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }
    var pendingSsl by remember { mutableStateOf<PendingSslError?>(null) }

    BackHandler(enabled = customVideoView != null) {
        customVideoCallback?.onCustomViewHidden()
        customVideoView = null
        customVideoCallback = null
    }
    BackHandler(enabled = customVideoView == null && state.menuSheetOpen) {
        viewModel.setMenuSheetOpen(false)
    }
    BackHandler(enabled = customVideoView == null && !state.menuSheetOpen && state.addressEditorOpen) {
        viewModel.setAddressEditorOpen(false)
    }
    BackHandler(enabled = customVideoView == null && !state.menuSheetOpen && !state.addressEditorOpen && state.findState.active) {
        viewModel.closeFind()
    }
    BackHandler(enabled = customVideoView == null && !state.menuSheetOpen && !state.addressEditorOpen && !state.findState.active && themeOpen) {
        themeOpen = false
    }
    BackHandler(enabled = customVideoView == null && !state.menuSheetOpen && !state.addressEditorOpen && !state.findState.active && !themeOpen && scriptsOpen) {
        scriptsOpen = false
    }
    BackHandler(enabled = customVideoView == null && !state.menuSheetOpen && !state.addressEditorOpen && !state.findState.active && !themeOpen && !scriptsOpen && settingsOpen) {
        settingsOpen = false
    }
    BackHandler(enabled = customVideoView == null && !state.menuSheetOpen && !state.addressEditorOpen && !state.findState.active && !themeOpen && !scriptsOpen && !settingsOpen && pagerState.currentPage != 0) {
        scope.launch { pagerState.animateScrollToPage(0) }
    }
    BackHandler(
        enabled = customVideoView == null &&
            !state.menuSheetOpen &&
            !state.addressEditorOpen &&
            !state.findState.active &&
            !themeOpen &&
            !scriptsOpen &&
            !settingsOpen &&
            pagerState.currentPage == 0 &&
            !state.activeTab.isStartPage,
    ) {
        viewModel.goBack()
    }

    val surfaceColor = colorScheme.surface
    val miuixBlurBackdrop = rememberMiuixBlurBackdrop(s.blurEnabled && !s.floatingBottomBar)
    val webMiuixBackdrop = rememberMiuixBlurBackdrop(s.blurEnabled && !s.floatingBottomBar)
    val pageBackdrop = rememberMiuixBlurBackdrop(s.blurEnabled)
    val rootBackdrop = rememberKyantLayerBackdrop {
        drawRect(surfaceColor)
        drawContent()
    }
    val webBackdrop = rememberKyantLayerBackdrop {
        drawRect(surfaceColor)
        drawContent()
    }

    val statusInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val showAddressPillOnBrowse = pagerState.currentPage == 0 && !state.activeTab.isStartPage
    val activeGlassBackdrop = if (showAddressPillOnBrowse) webBackdrop else rootBackdrop
    val activeMiuixBackdrop = (if (showAddressPillOnBrowse) webMiuixBackdrop else miuixBlurBackdrop)
        .takeIf { isRuntimeShaderSupported() }
    val bottomChromePad = navBarInset + if (showAddressPillOnBrowse && s.toolbarPosition == ToolbarPosition.BOTTOM) 144.dp else 88.dp
    val barsVisible = !state.barsHiddenByScroll || pagerState.currentPage != 0 || state.activeTab.isStartPage

    Scaffold {
    CompositionLocalProvider(LocalPageBackdrop provides pageBackdrop) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(surfaceColor),
    ) {
        // 1. Single backdrop container wrapping HorizontalPager — exact TrueColorOS KSU v3.3.2 pattern.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (miuixBlurBackdrop != null) Modifier.miuixLayerBackdrop(miuixBlurBackdrop) else Modifier)
                .then(if (pageBackdrop != null) Modifier.miuixLayerBackdrop(pageBackdrop) else Modifier)
                .then(if (s.floatingBottomBar) Modifier.kyantLayerBackdrop(rootBackdrop) else Modifier),
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                userScrollEnabled = !showAddressPillOnBrowse,
                beyondViewportPageCount = 1,
            ) { page ->
                when (page) {
                    0 -> {
                        if (state.activeTab.isStartPage) {
                            StartPageScreen(
                                state = state,
                                viewModel = viewModel,
                                topPadding = 0.dp,
                                bottomPadding = bottomChromePad,
                            )
                        } else {
                            Spacer(modifier = Modifier.fillMaxSize())
                        }
                    }
                    1 -> TabsScreen(
                        state = state,
                        viewModel = viewModel,
                        bottomPadding = navBarInset + 88.dp,
                        onJumpToBrowse = { scope.launch { pagerState.animateScrollToPage(0) } },
                    )
                    2 -> LibraryScreen(
                        state = state,
                        viewModel = viewModel,
                        initialSection = librarySection,
                        bottomPadding = navBarInset + 88.dp,
                        onOpenUrl = { url ->
                            viewModel.navigate(url)
                            scope.launch { pagerState.animateScrollToPage(0) }
                        },
                    )
                }
            }
        }

        // 2. Live hardware WebView rendered into a single offscreen GPU texture (CompositingStrategy.Offscreen)
        // so Kyant0 Liquid Glass samples a finished GPU texture at 60–120fps with 0ms lag.
        if (showAddressPillOnBrowse) {
            val activeTab = state.activeTab
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = statusInset)
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .then(if (webMiuixBackdrop != null) Modifier.miuixLayerBackdrop(webMiuixBackdrop) else Modifier)
                    .kyantLayerBackdrop(webBackdrop),
            ) {
                key(activeTab.id) {
                    BrowserWebView(
                        tab = activeTab,
                        viewModel = viewModel,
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
                onBack = {
                    haptics.tap()
                    viewModel.goBack()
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
                onMenu = {
                    haptics.tap()
                    viewModel.setMenuSheetOpen(true)
                },
            )
        }

        // Find-in-page bar floating above bottom chrome
        AnimatedVisibility(
            visible = state.findState.active && pagerState.currentPage == 0,
            enter = fadeIn(tween(140)),
            exit = fadeOut(tween(120)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = if (showAddressPillOnBrowse && s.toolbarPosition == ToolbarPosition.BOTTOM) 144.dp else 88.dp),
        ) {
            FindInPageBar(state = state, viewModel = viewModel)
        }

        // Bottom-position floating address pill when browsing a site
        AnimatedVisibility(
            visible = showAddressPillOnBrowse && s.toolbarPosition == ToolbarPosition.BOTTOM && barsVisible,
            enter = slideInVertically(tween(200)) { it } + fadeIn(tween(150)),
            exit = slideOutVertically(tween(180)) { it } + fadeOut(tween(120)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = 18.dp, end = 18.dp, bottom = 86.dp),
        ) {
            FloatingAddressPill(
                tab = state.activeTab,
                backdrop = activeGlassBackdrop,
                isDark = isDark,
                blurEnabled = s.blurEnabled,
                blurIntensity = s.blurIntensity,
                liquidGlassEnabled = s.liquidGlassEnabled,
                adBlockEnabled = s.adBlockEnabled,
                onBack = {
                    haptics.tap()
                    viewModel.goBack()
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
                onMenu = {
                    haptics.tap()
                    viewModel.setMenuSheetOpen(true)
                },
            )
        }

        // KernelSU v3.3.2 default GlassNavigationBar OR optional Kyant0 draggable Liquid pill
        AnimatedVisibility(
            visible = barsVisible,
            enter = slideInVertically(tween(220)) { it } + fadeIn(tween(160)),
            exit = slideOutVertically(tween(180)) { it } + fadeOut(tween(120)),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            if (!s.floatingBottomBar) {
                GlassNavigationBar(
                    items = navTabs.map { tab ->
                        GlassNavigationItem(
                            icon = tab.icon,
                            label = tab.label,
                        )
                    },
                    selectedIndex = if (state.menuSheetOpen) 3 else pagerState.targetPage,
                    onSelect = { idx ->
                        haptics.tick()
                        if (idx == 3) {
                            viewModel.setMenuSheetOpen(!state.menuSheetOpen)
                        } else {
                            if (pagerState.currentPage == 0 && idx != 0) {
                                viewModel.captureTabPreview()
                            }
                            scope.launch { pagerState.animateScrollToPage(idx) }
                        }
                    },
                    backdrop = activeMiuixBackdrop,
                    modifier = Modifier
                        .pointerInput(Unit) { detectTapGestures { } }
                        .padding(horizontal = 24.dp)
                        .widthIn(max = 400.dp),
                )
            } else {
                val inactiveColor = if (isDark) Color(0xFFD8D8DC) else Color(0xFF3A3A40)
                val accentColor = colorScheme.primary

                LiquidBottomTabs(
                    selectedTabIndex = { if (state.menuSheetOpen) 3 else pagerState.targetPage },
                    onTabSelected = { idx ->
                        if (idx == 3) {
                            viewModel.setMenuSheetOpen(true)
                        } else {
                            scope.launch { pagerState.animateScrollToPage(idx) }
                        }
                    },
                    backdrop = activeGlassBackdrop,
                    tabsCount = navTabs.size,
                    isDark = isDark,
                    accentColor = accentColor,
                    blurEnabled = s.blurEnabled,
                    blurIntensity = s.blurIntensity,
                    liquidGlassEnabled = s.liquidGlassEnabled,
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(horizontal = 22.dp, vertical = 14.dp),
                ) {
                    navTabs.forEachIndexed { idx, tab ->
                        val selected = if (state.menuSheetOpen) idx == 3 else pagerState.currentPage == idx
                        val tint = if (selected) accentColor else inactiveColor
                        LiquidBottomTab(
                            onClick = {
                                haptics.tick()
                                if (idx == 3) {
                                    viewModel.setMenuSheetOpen(!state.menuSheetOpen)
                                } else {
                                    if (pagerState.currentPage == 0 && idx != 0) {
                                        viewModel.captureTabPreview()
                                    }
                                    scope.launch { pagerState.animateScrollToPage(idx) }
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
            }
        }

        // Slide-in Settings subpage (opened from Menu sheet)
        AnimatedVisibility(
            visible = settingsOpen,
            enter = slideInHorizontally(animationSpec = tween(260)) { it },
            exit = slideOutHorizontally(animationSpec = tween(240)) { it },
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

        // Slide-in Theme subpage (exact TrueColorOS animation)
        AnimatedVisibility(
            visible = themeOpen,
            enter = slideInHorizontally(animationSpec = tween(260)) { it },
            exit = slideOutHorizontally(animationSpec = tween(240)) { it },
        ) {
            ThemeScreen(
                settings = s,
                viewModel = viewModel,
                onBack = { themeOpen = false },
            )
        }

        // Slide-in Scripts & CSS subpage
        AnimatedVisibility(
            visible = scriptsOpen,
            enter = slideInHorizontally(animationSpec = tween(260)) { it },
            exit = slideOutHorizontally(animationSpec = tween(240)) { it },
        ) {
            ScriptsScreen(
                scripts = state.scripts,
                viewModel = viewModel,
                onBack = { scriptsOpen = false },
            )
        }

        // Fullscreen address / search editor overlay
        AnimatedVisibility(
            visible = state.addressEditorOpen,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(120)),
        ) {
            AddressEditorOverlay(
                state = state,
                viewModel = viewModel,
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
        // Via-style rounded bottom Menu sheet
        AnimatedVisibility(
            visible = state.menuSheetOpen,
            enter = fadeIn(tween(150)) + slideInVertically(tween(220)) { it / 2 },
            exit = fadeOut(tween(130)) + slideOutVertically(tween(180)) { it / 2 },
        ) {
            BrowserMenuSheet(
                state = state,
                viewModel = viewModel,
                onDismiss = { viewModel.setMenuSheetOpen(false) },
                onOpenBookmarks = {
                    if (pagerState.currentPage == 0) viewModel.captureTabPreview()
                    librarySection = 0
                    scope.launch { pagerState.animateScrollToPage(2) }
                },
                onOpenHistory = {
                    if (pagerState.currentPage == 0) viewModel.captureTabPreview()
                    librarySection = 1
                    scope.launch { pagerState.animateScrollToPage(2) }
                },
                onOpenScripts = { scriptsOpen = true },
                onOpenSettings = { settingsOpen = true },
                onOpenTheme = { themeOpen = true },
                onExitApp = {
                    viewModel.onAppExit()
                    (context as? Activity)?.finishAndRemoveTask()
                },
            )
        }
    }

    pendingSsl?.let { ssl ->
        WindowDialog(
            show = true,
            title = "Connection not private",
            summary = "The SSL certificate for ${ssl.host} could not be verified. Continuing may expose your data.",
            onDismissRequest = {
                ssl.handler.cancel()
                pendingSsl = null
            },
        ) {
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
private fun FloatingAddressPill(
    tab: TabState,
    backdrop: com.kyant.backdrop.Backdrop?,
    isDark: Boolean,
    blurEnabled: Boolean,
    blurIntensity: Int,
    liquidGlassEnabled: Boolean,
    adBlockEnabled: Boolean,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onOpenEditor: () -> Unit,
    onReload: () -> Unit,
    onMenu: () -> Unit,
) {
    val iconTint = if (isDark) Color(0xFFE5E5EA) else Color(0xFF2C2C2E)
    LiquidGlassPill(
        backdrop = backdrop,
        isDark = isDark,
        blurEnabled = blurEnabled,
        blurIntensity = blurIntensity,
        liquidGlassEnabled = liquidGlassEnabled,
        height = 48.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(34.dp)) {
            Icon(
                imageVector = Icons.Rounded.ArrowBackIosNew,
                contentDescription = "Back",
                tint = iconTint,
                modifier = Modifier.size(16.dp),
            )
        }
        IconButton(
            onClick = onForward,
            enabled = tab.canGoForward,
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
                .clickable(onClick = onOpenEditor)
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
        IconButton(onClick = onReload, modifier = Modifier.size(34.dp)) {
            Icon(
                imageVector = if (tab.isLoading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                contentDescription = if (tab.isLoading) "Stop" else "Reload",
                tint = iconTint,
                modifier = Modifier.size(18.dp),
            )
        }
        IconButton(onClick = onMenu, modifier = Modifier.size(34.dp)) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = "Menu",
                tint = iconTint,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun BrowserWebView(
    tab: TabState,
    viewModel: StriderViewModel,
    onRequestFileChooser: (ValueCallback<Array<Uri>>, Intent) -> Unit,
    onShowCustomView: (View, WebChromeClient.CustomViewCallback) -> Unit,
    onHideCustomView: () -> Unit,
    onSslError: (String, SslErrorHandler) -> Unit,
) {
    val context = LocalContext.current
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
                    setDownloadListener { url, ua, cd, mime, _ ->
                        viewModel.enqueueDownload(url, ua, cd, mime)
                    }
                    setFindListener { activeOrdinal, numberOfMatches, _ ->
                        viewModel.onFindMatches(activeOrdinal, numberOfMatches)
                    }
                    setOnScrollChangeListener { _, _, scrollY, _, oldScrollY ->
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
                            val reqUrl = request?.url ?: return null
                            val s = viewModel.uiState.settings
                            val currentTab = viewModel.uiState.tabs.firstOrNull { it.id == tab.id }
                            val blocked = AdBlocker.isBlocked(
                                requestUrl = reqUrl,
                                pageHost = currentTab?.host,
                                enabled = s.adBlockEnabled,
                                allowlistedHosts = s.allowlistedHosts,
                                customBlockHosts = s.customBlockHosts,
                            )
                            return if (blocked) {
                                view?.post { viewModel.onAdBlocked(tab.id) }
                                AdBlocker.emptyResponse()
                            } else {
                                super.shouldInterceptRequest(view, request)
                            }
                        }

                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?,
                        ): Boolean {
                            val uri = request?.url ?: return false
                            val scheme = uri.scheme?.lowercase() ?: return false
                            if (scheme == "http" || scheme == "https" || scheme == "file" || scheme == "about") {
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
                            viewModel.updateTab(tab.id) {
                                it.copy(
                                    url = u,
                                    isLoading = true,
                                    progress = 10,
                                    canGoBack = view?.canGoBack() == true,
                                    canGoForward = view?.canGoForward() == true,
                                )
                            }
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            val u = url ?: return
                            val title = view?.title?.takeIf { it.isNotBlank() } ?: u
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
                            view?.let { viewModel.injectScriptsAndStyles(it, u) }
                            view?.postDelayed({ viewModel.captureTabPreview(tab.id) }, 350L)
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
        },
    )
}
