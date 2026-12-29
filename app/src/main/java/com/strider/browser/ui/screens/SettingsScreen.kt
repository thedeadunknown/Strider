package com.strider.browser.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Cookie
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Javascript
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WebAssetOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.strider.browser.BuildConfig
import com.strider.browser.model.BrowserUiState
import com.strider.browser.model.SearchEngine
import com.strider.browser.model.UserAgentPreset
import com.strider.browser.ui.components.NoticeCard
import com.strider.browser.ui.components.StriderGlassDialog
import com.strider.browser.ui.components.overScrollTopAppBar
import com.strider.browser.ui.components.rememberAppHaptics
import com.strider.browser.ui.components.rememberMiuixBlurBackdrop
import com.strider.browser.ui.components.striderCornerRadius
import com.strider.browser.viewmodel.StriderViewModel
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
fun SettingsScreen(
    state: BrowserUiState,
    viewModel: StriderViewModel,
    bottomPadding: Dp,
    onBack: () -> Unit,
    onOpenTheme: () -> Unit,
    onOpenScripts: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
) {
    val s = state.settings
    val haptics = rememberAppHaptics()
    val scrollBehavior = MiuixScrollBehavior()
    val backdrop = rememberMiuixBlurBackdrop(s.blurEnabled)

    var homepageDialogOpen by remember { mutableStateOf(false) }
    var searchUrlDialogOpen by remember { mutableStateOf(false) }
    var customUaDialogOpen by remember { mutableStateOf(false) }
    var blockHostDialogOpen by remember { mutableStateOf(false) }
    var clearDataConfirmOpen by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            GlassTopAppBar(
                expandable = true,
                backdrop = backdrop,
                progressiveBlur = true,
                title = "Settings",
                navigationIcon = {
                    GlassIconButton(
                        onClick = {
                            haptics.tap()
                            onBack()
                        },
                    ) {
                        val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
                        Icon(
                            modifier = Modifier
                                .size(28.dp)
                                .graphicsLayer { if (rtl) scaleX = -1f },
                            imageVector = MiuixIcons.Symbol.ChevronBackward.toImageVector(),
                            contentDescription = "Back",
                            tint = colorScheme.onBackground,
                        )
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
        popupHost = { },
    ) { innerPadding ->
        Box(modifier = if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .scrollEndHaptic()
                .overScrollTopAppBar(scrollBehavior)
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = PaddingValues(
                start = 12.dp,
                end = 12.dp,
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = bottomPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            state.notice?.let { notice ->
                item {
                    NoticeCard(notice = notice, onDismiss = { viewModel.dismissNotice() })
                }
            }

            // Appearance & customization (mirrors TrueColorOS Settings layout)
            item {
                Card(modifier = Modifier.fillMaxWidth(), cornerRadius = striderCornerRadius(16.dp)) {
                    ArrowPreference(
                        title = "Theme",
                        summary = "${s.themeMode.label} · ${if (s.floatingBottomBar) "Liquid pill" else "Glass bar"}",
                        startAction = {
                            Icon(
                                imageVector = Icons.Rounded.Palette,
                                contentDescription = null,
                                modifier = Modifier.padding(end = 6.dp),
                                tint = colorScheme.onBackground,
                            )
                        },
                        onClick = {
                            haptics.tap()
                            onOpenTheme()
                        },
                    )
                    ArrowPreference(
                        title = "Scripts & CSS",
                        summary = "${state.scripts.count { it.enabled }} active · ${state.scripts.size} total",
                        startAction = {
                            Icon(
                                imageVector = Icons.Rounded.Code,
                                contentDescription = null,
                                modifier = Modifier.padding(end = 6.dp),
                                tint = colorScheme.onBackground,
                            )
                        },
                        onClick = {
                            haptics.tap()
                            onOpenScripts()
                        },
                    )
                }
            }

            // Search & homepage
            item {
                Card(modifier = Modifier.fillMaxWidth(), cornerRadius = striderCornerRadius(16.dp)) {
                    val engineIdx = SearchEngine.entries.indexOf(s.searchEngine).coerceAtLeast(0)
                    GlassDropdownPreference(
                        backdrop = backdrop,
                        title = "Search engine",
                        summary = s.searchEngine.label,
                        items = SearchEngine.entries.map { it.label },
                        startAction = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                modifier = Modifier.padding(end = 6.dp),
                                tint = colorScheme.onBackground,
                            )
                        },
                        selectedIndex = engineIdx,
                        onSelectedIndexChange = { idx ->
                            haptics.tick()
                            SearchEngine.entries.getOrNull(idx)?.let { viewModel.setSearchEngine(it) }
                        },
                    )
                    AnimatedVisibility(visible = s.searchEngine == SearchEngine.CUSTOM) {
                        ArrowPreference(
                            title = "Custom search URL",
                            summary = s.customSearchUrl.ifBlank { "Use %s as query placeholder" },
                            onClick = {
                                haptics.tap()
                                searchUrlDialogOpen = true
                            },
                        )
                    }
                    ArrowPreference(
                        title = "Homepage",
                        summary = s.customHomepage.ifBlank { "Strider Start Page" },
                        startAction = {
                            Icon(
                                imageVector = Icons.Rounded.Home,
                                contentDescription = null,
                                modifier = Modifier.padding(end = 6.dp),
                                tint = colorScheme.onBackground,
                            )
                        },
                        onClick = {
                            haptics.tap()
                            homepageDialogOpen = true
                        },
                    )
                    SwitchPreference(
                        title = "Restore previous tabs",
                        summary = "Reopen non-private tabs when Strider restarts.",
                        startAction = {
                            Icon(
                                imageVector = Icons.Rounded.Restore,
                                contentDescription = null,
                                modifier = Modifier.padding(end = 6.dp),
                                tint = colorScheme.onBackground,
                            )
                        },
                        checked = s.restoreTabsOnRestart,
                        onCheckedChange = {
                            haptics.tick()
                            viewModel.setRestoreTabsOnRestart(it)
                        },
                    )
                    SwitchPreference(
                        title = "Predictive gestures",
                        summary = "Follow your finger while swiping back; off plays a slide animation.",
                        startAction = {
                            Icon(
                                imageVector = Icons.Rounded.Gesture,
                                contentDescription = null,
                                modifier = Modifier.padding(end = 6.dp),
                                tint = colorScheme.onBackground,
                            )
                        },
                        checked = s.predictiveGestures,
                        onCheckedChange = {
                            haptics.tick()
                            viewModel.setPredictiveGestures(it)
                        },
                    )
                }
            }

            // Privacy & Ad Blocker
            item {
                Card(modifier = Modifier.fillMaxWidth(), cornerRadius = striderCornerRadius(16.dp)) {
                    SwitchPreference(
                        title = "Ad & tracker blocker",
                        summary = "${s.totalAdsBlocked} blocked · ${viewModel.adBlockStatus}",
                        startAction = {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                modifier = Modifier.padding(end = 6.dp),
                                tint = colorScheme.onBackground,
                            )
                        },
                        checked = s.adBlockEnabled,
                        onCheckedChange = {
                            haptics.tick()
                            viewModel.setAdBlockEnabled(it)
                        },
                    )
                    ArrowPreference(
                        title = "Update filter lists",
                        summary = if (viewModel.adBlockUpdating) "Downloading Brave, AdGuard, EasyList & uBlock…" else "Tap to refresh 11 Brave, AdGuard, EasyList & uBlock lists",
                        startAction = {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                modifier = Modifier.padding(end = 6.dp),
                                tint = colorScheme.onBackground,
                            )
                        },
                        onClick = {
                            haptics.tap()
                            viewModel.updateAdBlockFilters()
                        },
                    )
                    ArrowPreference(
                        title = "Custom blocked domains",
                        summary = if (s.customBlockHosts.isEmpty()) "Add extra domains to block" else "${s.customBlockHosts.size} custom rules",
                        startAction = {
                            Icon(
                                imageVector = Icons.Rounded.Block,
                                contentDescription = null,
                                modifier = Modifier.padding(end = 6.dp),
                                tint = colorScheme.onBackground,
                            )
                        },
                        onClick = {
                            haptics.tap()
                            blockHostDialogOpen = true
                        },
                    )
                    SwitchPreference(
                        title = "Block popups",
                        summary = "Prevent scripts from opening new windows.",
                        startAction = {
                            Icon(
                                imageVector = Icons.Rounded.WebAssetOff,
                                contentDescription = null,
                                modifier = Modifier.padding(end = 6.dp),
                                tint = colorScheme.onBackground,
                            )
                        },
                        checked = s.blockPopups,
                        onCheckedChange = {
                            haptics.tick()
                            viewModel.setBlockPopups(it)
                        },
                    )
                    SwitchPreference(
                        title = "Do Not Track header",
                        summary = "Send DNT: 1 with outgoing requests.",
                        startAction = {
                            Icon(
                                imageVector = Icons.Rounded.VisibilityOff,
                                contentDescription = null,
                                modifier = Modifier.padding(end = 6.dp),
                                tint = colorScheme.onBackground,
                            )
                        },
                        checked = s.doNotTrack,
                        onCheckedChange = {
                            haptics.tick()
                            viewModel.setDoNotTrack(it)
                        },
                    )
                    SwitchPreference(
                        title = "Third-party cookies",
                        summary = "Keep off for stronger cross-site privacy.",
                        startAction = {
                            Icon(
                                imageVector = Icons.Rounded.Cookie,
                                contentDescription = null,
                                modifier = Modifier.padding(end = 6.dp),
                                tint = colorScheme.onBackground,
                            )
                        },
                        checked = s.thirdPartyCookies,
                        onCheckedChange = {
                            haptics.tick()
                            viewModel.setThirdPartyCookies(it)
                        },
                    )
                }
            }

            // Web engine controls
            item {
                Card(modifier = Modifier.fillMaxWidth(), cornerRadius = striderCornerRadius(16.dp)) {
                    val uaIdx = UserAgentPreset.entries.indexOf(s.userAgentPreset).coerceAtLeast(0)
                    GlassDropdownPreference(
                        backdrop = backdrop,
                        title = "User agent",
                        summary = s.userAgentPreset.label,
                        items = UserAgentPreset.entries.map { it.label },
                        startAction = {
                            Icon(
                                imageVector = Icons.Rounded.Devices,
                                contentDescription = null,
                                modifier = Modifier.padding(end = 6.dp),
                                tint = colorScheme.onBackground,
                            )
                        },
                        selectedIndex = uaIdx,
                        onSelectedIndexChange = { idx ->
                            haptics.tick()
                            UserAgentPreset.entries.getOrNull(idx)?.let { viewModel.setUserAgentPreset(it) }
                        },
                    )
                    AnimatedVisibility(visible = s.userAgentPreset == UserAgentPreset.CUSTOM) {
                        ArrowPreference(
                            title = "Custom User-Agent string",
                            summary = s.customUserAgent.ifBlank { "Tap to edit" },
                            onClick = {
                                haptics.tap()
                                customUaDialogOpen = true
                            },
                        )
                    }
                    SwitchPreference(
                        title = "Force dark web pages",
                        summary = "Apply smart dark inversion to websites.",
                        startAction = {
                            Icon(
                                imageVector = Icons.Rounded.DarkMode,
                                contentDescription = null,
                                modifier = Modifier.padding(end = 6.dp),
                                tint = colorScheme.onBackground,
                            )
                        },
                        checked = s.forceDarkWeb,
                        onCheckedChange = {
                            haptics.tick()
                            viewModel.setForceDarkWeb(it)
                        },
                    )
                    SwitchPreference(
                        title = "JavaScript",
                        summary = "Required by most modern sites.",
                        startAction = {
                            Icon(
                                imageVector = Icons.Rounded.Javascript,
                                contentDescription = null,
                                modifier = Modifier.padding(end = 6.dp),
                                tint = colorScheme.onBackground,
                            )
                        },
                        checked = s.javascriptEnabled,
                        onCheckedChange = {
                            haptics.tick()
                            viewModel.setJavascriptEnabled(it)
                        },
                    )
                    SwitchPreference(
                        title = "Load images",
                        summary = "Disable to save mobile data.",
                        startAction = {
                            Icon(
                                imageVector = Icons.Rounded.Image,
                                contentDescription = null,
                                modifier = Modifier.padding(end = 6.dp),
                                tint = colorScheme.onBackground,
                            )
                        },
                        checked = s.loadImages,
                        onCheckedChange = {
                            haptics.tick()
                            viewModel.setLoadImages(it)
                        },
                    )
                    SwitchPreference(
                        title = "Pull to refresh",
                        summary = "Show quick refresh control at top.",
                        startAction = {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                modifier = Modifier.padding(end = 6.dp),
                                tint = colorScheme.onBackground,
                            )
                        },
                        checked = s.pullToRefresh,
                        onCheckedChange = {
                            haptics.tick()
                            viewModel.setPullToRefresh(it)
                        },
                    )
                }
            }

            // Data, backup & about
            item {
                Card(modifier = Modifier.fillMaxWidth(), cornerRadius = striderCornerRadius(16.dp)) {
                    SwitchPreference(
                        title = "Clear data on exit",
                        summary = "Wipe cookies, cache, and history when closing.",
                        checked = s.clearOnExit,
                        onCheckedChange = {
                            haptics.tick()
                            viewModel.setClearOnExit(it)
                        },
                    )
                    ArrowPreference(
                        title = "Clear browsing data now",
                        summary = "Cookies, cache, storage & history.",
                        startAction = {
                            Icon(
                                imageVector = Icons.Rounded.DeleteForever,
                                contentDescription = null,
                                modifier = Modifier.padding(end = 6.dp),
                                tint = colorScheme.onBackground,
                            )
                        },
                        onClick = {
                            haptics.tap()
                            clearDataConfirmOpen = true
                        },
                    )
                    ArrowPreference(
                        title = "Export backup",
                        summary = "Save settings, bookmarks & scripts as JSON.",
                        startAction = {
                            Icon(
                                imageVector = Icons.Rounded.Upload,
                                contentDescription = null,
                                modifier = Modifier.padding(end = 6.dp),
                                tint = colorScheme.onBackground,
                            )
                        },
                        onClick = {
                            haptics.tap()
                            onExportBackup()
                        },
                    )
                    ArrowPreference(
                        title = "Import backup",
                        summary = "Restore from a Strider JSON backup.",
                        startAction = {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                modifier = Modifier.padding(end = 6.dp),
                                tint = colorScheme.onBackground,
                            )
                        },
                        onClick = {
                            haptics.tap()
                            onImportBackup()
                        },
                    )
                    ArrowPreference(
                        title = "About",
                        summary = "Strider ${BuildConfig.VERSION_NAME} · Lightweight WebView browser",
                        startAction = {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                modifier = Modifier.padding(end = 6.dp),
                                tint = colorScheme.onBackground,
                            )
                        },
                        onClick = {},
                    )
                }
            }
        }
        }
    }

    var homepageValue by remember { mutableStateOf(s.customHomepage) }
    LaunchedEffect(homepageDialogOpen) { if (homepageDialogOpen) homepageValue = s.customHomepage }
    StriderGlassDialog(
        show = homepageDialogOpen,
        title = "Custom homepage",
        summary = "Leave blank to use Strider Start Page.",
        backdrop = backdrop,
        onDismissRequest = { homepageDialogOpen = false },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            StriderInputBox(value = homepageValue, onValueChange = { homepageValue = it }, placeholder = "https://example.com")
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TextButton(text = "Cancel", onClick = { homepageDialogOpen = false }, modifier = Modifier.weight(1f))
                TextButton(
                    text = "Save",
                    onClick = {
                        viewModel.setCustomHomepage(homepageValue)
                        homepageDialogOpen = false
                    },
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }

    var searchUrlValue by remember { mutableStateOf(s.customSearchUrl) }
    LaunchedEffect(searchUrlDialogOpen) { if (searchUrlDialogOpen) searchUrlValue = s.customSearchUrl }
    StriderGlassDialog(
        show = searchUrlDialogOpen,
        title = "Custom search URL",
        summary = "Use %s where the search query goes.",
        backdrop = backdrop,
        onDismissRequest = { searchUrlDialogOpen = false },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            StriderInputBox(value = searchUrlValue, onValueChange = { searchUrlValue = it }, placeholder = "https://searx.be/search?q=%s")
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TextButton(text = "Cancel", onClick = { searchUrlDialogOpen = false }, modifier = Modifier.weight(1f))
                TextButton(
                    text = "Save",
                    onClick = {
                        viewModel.setCustomSearchUrl(searchUrlValue)
                        searchUrlDialogOpen = false
                    },
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }

    var customUaValue by remember { mutableStateOf(s.customUserAgent) }
    LaunchedEffect(customUaDialogOpen) { if (customUaDialogOpen) customUaValue = s.customUserAgent }
    StriderGlassDialog(
        show = customUaDialogOpen,
        title = "Custom User-Agent",
        summary = "Sent by WebView when User agent is set to Custom.",
        backdrop = backdrop,
        onDismissRequest = { customUaDialogOpen = false },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            StriderInputBox(value = customUaValue, onValueChange = { customUaValue = it }, placeholder = "Mozilla/5.0 ...", singleLine = false, minHeight = 84.dp)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TextButton(text = "Cancel", onClick = { customUaDialogOpen = false }, modifier = Modifier.weight(1f))
                TextButton(
                    text = "Save",
                    onClick = {
                        viewModel.setCustomUserAgent(customUaValue)
                        customUaDialogOpen = false
                    },
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }

    var blockHostValue by remember { mutableStateOf("") }
    LaunchedEffect(blockHostDialogOpen) { if (blockHostDialogOpen) blockHostValue = "" }
    StriderGlassDialog(
        show = blockHostDialogOpen,
        title = "Custom blocked domains",
        summary = if (s.customBlockHosts.isEmpty()) "Block any extra domain or subdomain." else s.customBlockHosts.joinToString(", "),
        backdrop = backdrop,
        onDismissRequest = { blockHostDialogOpen = false },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            StriderInputBox(value = blockHostValue, onValueChange = { blockHostValue = it }, placeholder = "ads.example.com")
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TextButton(text = "Close", onClick = { blockHostDialogOpen = false }, modifier = Modifier.weight(1f))
                TextButton(
                    text = "Add",
                    onClick = {
                        viewModel.addCustomBlockHost(blockHostValue)
                        blockHostValue = ""
                    },
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }

    StriderGlassDialog(
        show = clearDataConfirmOpen,
        title = "Clear browsing data?",
        summary = "Removes cookies, cache, site storage, and browsing history.",
        backdrop = backdrop,
        onDismissRequest = { clearDataConfirmOpen = false },
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TextButton(text = "Cancel", onClick = { clearDataConfirmOpen = false }, modifier = Modifier.weight(1f))
            TextButton(
                text = "Clear",
                onClick = {
                    haptics.confirm()
                    viewModel.clearBrowsingData(includeHistory = true)
                    clearDataConfirmOpen = false
                },
                colors = ButtonDefaults.textButtonColorsPrimary(),
                modifier = Modifier.weight(1f),
            )
        }
    }
}
