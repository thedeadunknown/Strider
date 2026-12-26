package com.strider.browser.ui.screens

import android.app.DownloadManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import com.strider.browser.ui.components.StatusTagMiuix
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.squircle.squircleBorder
import top.yukonga.miuix.kmp.squircle.squircleClip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FindInPage
import androidx.compose.material.icons.rounded.HideImage
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.ui.text.style.TextAlign
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.AppSettings
import top.yukonga.miuix.kmp.symbol.toImageVector
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.strider.browser.data.AdBlocker
import com.strider.browser.model.BrowserUiState
import com.strider.browser.ui.components.rememberAppHaptics
import com.strider.browser.viewmodel.StriderViewModel
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.window.WindowDialog

@Composable
fun AddressEditorOverlay(
    state: BrowserUiState,
    viewModel: StriderViewModel,
    onDismiss: () -> Unit,
) {
    val haptics = rememberAppHaptics()
    val focusRequester = remember { FocusRequester() }
    val initialText = state.activeTab.url
    var field by remember {
        mutableStateOf(
            TextFieldValue(
                text = initialText,
                selection = TextRange(0, initialText.length),
            ),
        )
    }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    val query = field.text.trim()
    val bookmarkSuggestions = remember(query, state.bookmarks) {
        if (query.isEmpty()) state.bookmarks.take(4)
        else state.bookmarks.filter { it.title.contains(query, true) || it.url.contains(query, true) }.take(4)
    }
    val historySuggestions = remember(query, state.history) {
        if (query.isEmpty()) state.history.take(5)
        else state.history.filter { it.title.contains(query, true) || it.url.contains(query, true) }.take(5)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colorScheme.surface)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = colorScheme.primary,
                    modifier = Modifier.padding(start = 6.dp, end = 8.dp).size(20.dp),
                )
                Box(modifier = Modifier.weight(1f)) {
                    if (field.text.isEmpty()) {
                        Text(
                            text = "Search or type URL…",
                            fontSize = 15.sp,
                            color = colorScheme.onSurfaceVariantSummary.copy(alpha = 0.7f),
                        )
                    }
                    BasicTextField(
                        value = field,
                        onValueChange = { field = it },
                        singleLine = true,
                        textStyle = TextStyle(color = colorScheme.onSurface, fontSize = 15.sp),
                        cursorBrush = SolidColor(colorScheme.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(
                            onGo = {
                                haptics.confirm()
                                viewModel.navigate(field.text)
                            },
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester),
                    )
                }
                if (field.text.isNotEmpty()) {
                    IconButton(onClick = { field = TextFieldValue("") }) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear",
                            tint = colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                IconButton(onClick = {
                    if (field.text.isNotBlank()) {
                        haptics.confirm()
                        viewModel.navigate(field.text)
                    } else {
                        onDismiss()
                    }
                }) {
                    Icon(
                        imageVector = if (field.text.isNotBlank()) Icons.Rounded.ArrowForward else Icons.Rounded.Close,
                        contentDescription = if (field.text.isNotBlank()) "Go" else "Close",
                        tint = colorScheme.primary,
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (bookmarkSuggestions.isNotEmpty()) {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column {
                            bookmarkSuggestions.forEach { b ->
                                SuggestionRow(
                                    icon = Icons.Rounded.Bookmark,
                                    title = b.title,
                                    url = b.url,
                                    onClick = {
                                        haptics.tap()
                                        viewModel.navigate(b.url)
                                    },
                                )
                            }
                        }
                    }
                }
            }
            if (historySuggestions.isNotEmpty()) {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column {
                            historySuggestions.forEach { h ->
                                SuggestionRow(
                                    icon = Icons.Rounded.History,
                                    title = h.title,
                                    url = h.url,
                                    onClick = {
                                        haptics.tap()
                                        viewModel.navigate(h.url)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SuggestionRow(
    icon: ImageVector,
    title: String,
    url: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colorScheme.primary,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium,
                color = colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = url,
                fontSize = 12.sp,
                color = colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun FindInPageBar(
    state: BrowserUiState,
    viewModel: StriderViewModel,
    modifier: Modifier = Modifier,
) {
    val find = state.findState
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicTextField(
                value = find.query,
                onValueChange = { viewModel.updateFindQuery(it) },
                singleLine = true,
                textStyle = TextStyle(color = colorScheme.onSurface, fontSize = 14.sp),
                cursorBrush = SolidColor(colorScheme.primary),
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    if (find.query.isEmpty()) {
                        Text(
                            text = "Find in page…",
                            fontSize = 14.sp,
                            color = colorScheme.onSurfaceVariantSummary,
                        )
                    }
                    inner()
                },
            )
            if (find.query.isNotEmpty()) {
                Text(
                    text = "${find.currentMatch}/${find.totalMatches}",
                    fontSize = 12.sp,
                    color = colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(horizontal = 6.dp),
                )
            }
            IconButton(onClick = { viewModel.findNext(false) }) {
                Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Previous", tint = colorScheme.onBackground)
            }
            IconButton(onClick = { viewModel.findNext(true) }) {
                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Next", tint = colorScheme.onBackground)
            }
            IconButton(onClick = { viewModel.closeFind() }) {
                Icon(Icons.Rounded.Close, contentDescription = "Close find", tint = colorScheme.onBackground)
            }
        }
    }
}

private data class MenuActionItem(
    val icon: ImageVector,
    val label: String,
    val active: Boolean = false,
    val onClick: () -> Unit,
)

/** Via-browser style rounded bottom Menu sheet with 5x2 swipeable icon grid + Exit/Collapse row. */
@Composable
fun BrowserMenuSheet(
    state: BrowserUiState,
    viewModel: StriderViewModel,
    onDismiss: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenScripts: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenTheme: () -> Unit,
    onExitApp: () -> Unit,
) {
    val ctx = LocalContext.current
    val haptics = rememberAppHaptics()
    val isDark = com.strider.browser.ui.theme.LocalIsDarkTheme.current
    val tab = state.activeTab
    val bookmarked = viewModel.isBookmarked(tab.url)
    val host = AdBlocker.normalizeHost(tab.host)
    val hostAllowed = host.isNotEmpty() && state.settings.allowlistedHosts.contains(host)
    val menuPager = rememberPagerState(initialPage = 0, pageCount = { 2 })

    val page1 = listOf(
        MenuActionItem(
            icon = if (isDark) Icons.Rounded.WbSunny else Icons.Rounded.DarkMode,
            label = if (isDark) "Day mode" else "Night mode",
            onClick = {
                haptics.tick()
                viewModel.setThemeMode(
                    if (isDark) com.strider.browser.model.ThemeMode.LIGHT
                    else com.strider.browser.model.ThemeMode.DARK,
                )
            },
        ),
        MenuActionItem(
            icon = Icons.Rounded.StarOutline,
            label = "Bookmarks",
            onClick = {
                haptics.tap()
                onDismiss()
                onOpenBookmarks()
            },
        ),
        MenuActionItem(
            icon = Icons.Rounded.History,
            label = "History",
            onClick = {
                haptics.tap()
                onDismiss()
                onOpenHistory()
            },
        ),
        MenuActionItem(
            icon = Icons.Rounded.FileDownload,
            label = "Downloads",
            onClick = {
                haptics.tap()
                onDismiss()
                runCatching {
                    ctx.startActivity(Intent(DownloadManager.ACTION_VIEW_DOWNLOADS))
                }.onFailure {
                    viewModel.showNotice("No downloads app found", isError = true)
                }
            },
        ),
        MenuActionItem(
            icon = Icons.Rounded.VisibilityOff,
            label = "Incognito\nmode",
            active = tab.isIncognito,
            onClick = {
                haptics.tap()
                viewModel.newTab(incognito = true)
                onDismiss()
            },
        ),
        MenuActionItem(
            icon = Icons.Rounded.Share,
            label = "Share",
            onClick = {
                haptics.tap()
                onDismiss()
                if (!tab.isStartPage) {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, tab.url)
                        putExtra(Intent.EXTRA_SUBJECT, tab.title)
                    }
                    ctx.startActivity(Intent.createChooser(intent, "Share page"))
                } else {
                    viewModel.showNotice("Open a website to share")
                }
            },
        ),
        MenuActionItem(
            icon = if (bookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkAdd,
            label = if (bookmarked) "Bookmarked" else "Add bookmark",
            active = bookmarked,
            onClick = {
                haptics.confirm()
                if (!tab.isStartPage) {
                    viewModel.toggleCurrentBookmark()
                } else {
                    viewModel.showNotice("Open a website to bookmark")
                }
                onDismiss()
            },
        ),
        MenuActionItem(
            icon = Icons.Rounded.DesktopWindows,
            label = "Desktop site",
            active = tab.desktopMode,
            onClick = {
                haptics.tick()
                viewModel.toggleDesktopMode()
                onDismiss()
            },
        ),
        MenuActionItem(
            icon = Icons.Rounded.Build,
            label = "Tools",
            onClick = {
                haptics.tap()
                onDismiss()
                onOpenScripts()
            },
        ),
        MenuActionItem(
            icon = MiuixIcons.Symbol.AppSettings.toImageVector(),
            label = "Settings",
            onClick = {
                haptics.tap()
                onDismiss()
                onOpenSettings()
            },
        ),
    )

    val page2 = listOf(
        MenuActionItem(
            icon = Icons.Rounded.FindInPage,
            label = "Find in page",
            onClick = {
                haptics.tap()
                onDismiss()
                viewModel.openFind()
            },
        ),
        MenuActionItem(
            icon = Icons.Rounded.Contrast,
            label = "Force dark",
            active = state.settings.forceDarkWeb,
            onClick = {
                haptics.tick()
                viewModel.setForceDarkWeb(!state.settings.forceDarkWeb)
                onDismiss()
            },
        ),
        MenuActionItem(
            icon = Icons.Rounded.Shield,
            label = if (hostAllowed) "Shield off" else "Ad shield",
            active = !hostAllowed && state.settings.adBlockEnabled,
            onClick = {
                haptics.confirm()
                if (!tab.isStartPage) viewModel.toggleAllowlistForCurrentHost()
                else viewModel.setAdBlockEnabled(!state.settings.adBlockEnabled)
                onDismiss()
            },
        ),
        MenuActionItem(
            icon = Icons.Rounded.ContentCopy,
            label = "Copy URL",
            onClick = {
                haptics.tap()
                if (!tab.isStartPage) {
                    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("URL", tab.url))
                    viewModel.showNotice("URL copied")
                } else {
                    viewModel.showNotice("Open a website first")
                }
                onDismiss()
            },
        ),
        MenuActionItem(
            icon = Icons.Rounded.Refresh,
            label = "Reload",
            onClick = {
                haptics.tap()
                viewModel.reloadOrStop()
                onDismiss()
            },
        ),
        MenuActionItem(
            icon = Icons.Rounded.Add,
            label = "New tab",
            onClick = {
                haptics.tap()
                viewModel.newTab(incognito = false)
                onDismiss()
            },
        ),
        MenuActionItem(
            icon = Icons.Rounded.Palette,
            label = "Theme",
            onClick = {
                haptics.tap()
                onDismiss()
                onOpenTheme()
            },
        ),
        MenuActionItem(
            icon = Icons.Rounded.HideImage,
            label = "No images",
            active = !state.settings.loadImages,
            onClick = {
                haptics.tick()
                viewModel.setLoadImages(!state.settings.loadImages)
                onDismiss()
            },
        ),
        MenuActionItem(
            icon = Icons.Rounded.DeleteOutline,
            label = "Clear data",
            onClick = {
                haptics.confirm()
                viewModel.clearBrowsingData(includeHistory = true)
                onDismiss()
            },
        ),
        MenuActionItem(
            icon = Icons.Rounded.Home,
            label = "Start page",
            onClick = {
                haptics.tap()
                viewModel.goHome()
                onDismiss()
            },
        ),
    )

    val pages = listOf(page1, page2)
    val rimColor = if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f)

    Box(modifier = Modifier.fillMaxSize()) {
        // Dimmed backdrop tap-to-dismiss
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
        )

        // Floating Miuix / KernelSU v3.3.2 squircle bottom sheet
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .squircleClip(32.dp)
                .background(colorScheme.surfaceContainer)
                .squircleBorder(1.dp, rimColor, 32.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Subtle drag handle
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(colorScheme.onSurfaceVariantSummary.copy(alpha = 0.28f)),
            )

            // TrueColorOS / KSU style header row with StatusTagMiuix + GlassIconButtons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (tab.isStartPage) "Strider" else tab.host,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Spacer(Modifier.width(8.dp))
                        val (tagLabel, tagBg, tagFg) = when {
                            tab.isIncognito -> Triple("Private", colorScheme.tertiaryContainer, colorScheme.onTertiaryContainer)
                            hostAllowed -> Triple("Paused", colorScheme.surfaceVariant, colorScheme.onSurfaceVariantSummary)
                            state.settings.adBlockEnabled -> Triple("Shielded", colorScheme.primary.copy(alpha = 0.16f), colorScheme.primary)
                            else -> Triple("Off", colorScheme.surfaceVariant, colorScheme.onSurfaceVariantSummary)
                        }
                        StatusTagMiuix(
                            label = tagLabel,
                            backgroundColor = tagBg,
                            contentColor = tagFg,
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (tab.isStartPage) {
                            "${state.settings.totalAdsBlocked} ads & trackers blocked overall"
                        } else {
                            "${tab.blockedCount} blocked on this tab"
                        },
                        fontSize = 12.5.sp,
                        color = colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                GlassIconButton(
                    onClick = {
                        haptics.confirm()
                        onDismiss()
                        onExitApp()
                    },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PowerSettingsNew,
                        contentDescription = "Exit Strider",
                        tint = colorScheme.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(Modifier.width(8.dp))
                GlassIconButton(
                    onClick = {
                        haptics.tap()
                        onDismiss()
                    },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Close menu",
                        tint = colorScheme.onSurface,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            // Grouped Miuix squircle action card with 2-page swipeable 5x2 grid
            Card(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 24.dp,
                colors = CardDefaults.defaultColors(
                    color = colorScheme.surface.copy(alpha = if (isDark) 0.58f else 0.72f),
                ),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 14.dp),
                ) {
                    HorizontalPager(
                        state = menuPager,
                        modifier = Modifier.fillMaxWidth(),
                    ) { pageIndex ->
                        val items = pages[pageIndex]
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items.chunked(5).forEach { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                ) {
                                    rowItems.forEach { item ->
                                        MiuixMenuTile(
                                            item = item,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    repeat(5 - rowItems.size) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    // Animated pill pager indicator
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        repeat(pages.size) { idx ->
                            val selected = menuPager.currentPage == idx
                            val pillWidth by animateDpAsState(if (selected) 18.dp else 6.dp)
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 3.dp)
                                    .size(width = pillWidth, height = 5.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (selected) colorScheme.primary
                                        else colorScheme.onSurfaceVariantSummary.copy(alpha = 0.28f),
                                    ),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiuixMenuTile(
    item: MenuActionItem,
    modifier: Modifier = Modifier,
) {
    val iconBg = if (item.active) {
        colorScheme.primary.copy(alpha = 0.16f)
    } else {
        colorScheme.surfaceContainer
    }
    val iconBorder = if (item.active) {
        colorScheme.primary.copy(alpha = 0.45f)
    } else {
        Color.Transparent
    }
    val tint = if (item.active) colorScheme.primary else colorScheme.onSurface
    Column(
        modifier = modifier
            .squircleClip(16.dp)
            .clickable(onClick = item.onClick)
            .padding(vertical = 4.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .squircleClip(15.dp)
                .background(iconBg)
                .squircleBorder(1.dp, iconBorder, 15.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = item.icon,
                contentDescription = item.label,
                tint = tint,
                modifier = Modifier.size(21.dp),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = item.label,
            fontSize = 10.5.sp,
            lineHeight = 12.5.sp,
            fontWeight = if (item.active) FontWeight.SemiBold else FontWeight.Medium,
            color = if (item.active) colorScheme.primary else colorScheme.onSurfaceVariantSummary,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
