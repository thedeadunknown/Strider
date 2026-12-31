package com.strider.browser.ui.screens

import android.app.DownloadManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddBox
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FindInPage
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.VisibilityOff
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import kotlin.math.roundToInt
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop as KyantBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.Shadow
import com.kyant.shapes.RoundedRectangle
import com.strider.browser.model.BrowserUiState
import com.strider.browser.ui.components.LiquidGlassPill
import com.strider.browser.ui.components.rememberAppHaptics
import com.strider.browser.ui.theme.LocalIsDarkTheme
import com.strider.browser.viewmodel.StriderViewModel
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop as MiuixBackdrop
import top.yukonga.miuix.kmp.glass.GlassDropdownPopup
import top.yukonga.miuix.kmp.glass.GlassPopupDefaults
import top.yukonga.miuix.kmp.glass.GlassPopupSizing
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.AppSettings
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme

@Composable
fun AddressEditorOverlay(
    state: BrowserUiState,
    viewModel: StriderViewModel,
    backdrop: KyantBackdrop?,
    isDark: Boolean,
    blurEnabled: Boolean,
    blurIntensity: Int,
    liquidGlassEnabled: Boolean,
    searchMorph: Float = 1f,
    onDismiss: () -> Unit,
) {
    val haptics = rememberAppHaptics()
    val keyboard = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    val initialText = if (state.activeTab.isStartPage) "" else state.activeTab.url
    var field by remember {
        mutableStateOf(
            TextFieldValue(
                text = initialText,
                selection = TextRange(0, initialText.length),
            ),
        )
    }

    val canFocusField = state.addressEditorOpen && searchMorph > 0.08f
    LaunchedEffect(canFocusField, state.addressEditorOpen) {
        if (canFocusField) {
            runCatching { focusRequester.requestFocus() }
            keyboard?.show()
        } else if (!state.addressEditorOpen) {
            keyboard?.hide()
        }
    }

    val dismissWithKeyboard = {
        keyboard?.hide()
        onDismiss()
    }
    val submitQuery: (String) -> Unit = { raw ->
        keyboard?.hide()
        haptics.confirm()
        viewModel.navigate(raw)
    }

    val query = field.text.trim()
    val bookmarkSuggestions = remember(query, state.bookmarks) {
        if (query.isEmpty()) emptyList()
        else state.bookmarks.filter { it.title.contains(query, true) || it.url.contains(query, true) }.take(4)
    }
    val historySuggestions = remember(query, state.history) {
        if (query.isEmpty()) emptyList()
        else state.history.filter { it.title.contains(query, true) || it.url.contains(query, true) }.take(5)
    }
    val hasSuggestions = bookmarkSuggestions.isNotEmpty() || historySuggestions.isNotEmpty()
    val iconTint = if (isDark) Color(0xFFE5E5EA) else Color(0xFF2C2C2E)
    val morph = searchMorph.coerceIn(0f, 1.04f)
    val morphAlpha = (searchMorph * 1.45f).coerceIn(0f, 1f)
    val textRevealAlpha = ((searchMorph - 0.16f) / 0.55f).coerceIn(0f, 1f)
    val closePop = ((searchMorph - 0.15f) / 0.85f).coerceIn(0f, 1.04f)
    val blurRadius = (blurIntensity * 2.5f).coerceIn(10f, 24f)
    val suggestionSurface = if (backdrop != null && blurEnabled) {
        colorScheme.surfaceContainer.copy(alpha = if (isDark) 0.72f else 0.76f)
    } else {
        colorScheme.surfaceContainer.copy(alpha = 0.94f)
    }
    val suggestionModifier = if (backdrop != null && blurEnabled) {
        Modifier.drawBackdrop(
            backdrop = backdrop,
            shape = { RoundedRectangle(24.dp) },
            effects = {
                vibrancy()
                blur(blurRadius.dp.toPx())
            },
            highlight = { Highlight.Default.copy(alpha = 0.14f) },
            shadow = {
                Shadow(
                    radius = 18.dp,
                    color = Color.Black.copy(alpha = if (isDark) 0.35f else 0.12f),
                )
            },
            onDrawSurface = { drawRect(suggestionSurface) },
        )
    } else {
        Modifier
            .clip(RoundedCornerShape(24.dp))
            .background(suggestionSurface)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
            .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 2.dp),
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (hasSuggestions) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp)
                        .graphicsLayer {
                            alpha = morphAlpha
                            translationY = (1f - morph) * 18.dp.toPx()
                        }
                        .then(suggestionModifier)
                        .clip(RoundedCornerShape(24.dp)),
                ) {
                    LazyColumn(modifier = Modifier.fillMaxWidth()) {
                        if (bookmarkSuggestions.isNotEmpty()) {
                            item {
                                Column {
                                    bookmarkSuggestions.forEach { b ->
                                        SuggestionRow(
                                            icon = Icons.Rounded.Bookmark,
                                            title = b.title,
                                            url = b.url,
                                            onClick = { submitQuery(b.url) },
                                        )
                                    }
                                }
                            }
                        }
                        if (historySuggestions.isNotEmpty()) {
                            item {
                                Column {
                                    historySuggestions.forEach { h ->
                                        SuggestionRow(
                                            icon = Icons.Rounded.History,
                                            title = h.title,
                                            url = h.url,
                                            onClick = { submitQuery(h.url) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Safari-style bottom row: [ Search circle -> pill ]  [ × ]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        translationY = (1f - morph) * 6.dp.toPx()
                    },
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .graphicsLayer { alpha = morphAlpha }
                        .layout { measurable, constraints ->
                            val fullW = constraints.maxWidth.coerceAtLeast(1)
                            val minW = 50.dp.roundToPx().coerceAtMost(fullW)
                            val curW = (minW + (fullW - minW) * searchMorph.coerceAtLeast(0f))
                                .roundToInt()
                                .coerceIn(minW, (fullW * 1.02f).roundToInt())
                            val placeable = measurable.measure(
                                constraints.copy(minWidth = curW, maxWidth = curW),
                            )
                            layout(fullW, placeable.height) {
                                placeable.placeRelative(0, 0)
                            }
                        },
                ) {
                    LiquidGlassPill(
                        backdrop = backdrop,
                        isDark = isDark,
                        blurEnabled = blurEnabled,
                        blurIntensity = blurIntensity,
                        liquidGlassEnabled = liquidGlassEnabled,
                        height = 50.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Spacer(Modifier.width(if (searchMorph < 0.25f) 0.dp else 6.dp))
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = iconTint.copy(alpha = 0.72f),
                            modifier = Modifier.size(18.dp),
                        )
                        if (searchMorph > 0.08f) {
                            Spacer(Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .graphicsLayer { alpha = textRevealAlpha },
                            ) {
                                if (field.text.isEmpty()) {
                                    Text(
                                        text = "Search or enter website",
                                        fontSize = 15.sp,
                                        color = iconTint.copy(alpha = 0.55f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                BasicTextField(
                                    value = field,
                                    onValueChange = { field = it },
                                    singleLine = true,
                                    textStyle = TextStyle(color = iconTint, fontSize = 15.sp),
                                    cursorBrush = SolidColor(colorScheme.primary),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                                    keyboardActions = KeyboardActions(
                                        onGo = {
                                            if (field.text.isNotBlank()) submitQuery(field.text)
                                            else dismissWithKeyboard()
                                        },
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(focusRequester),
                                )
                            }
                            if (field.text.isNotEmpty() && textRevealAlpha > 0.2f) {
                                IconButton(
                                    onClick = { field = TextFieldValue("") },
                                    modifier = Modifier
                                        .size(32.dp)
                                        .graphicsLayer { alpha = textRevealAlpha },
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear",
                                        tint = iconTint.copy(alpha = 0.7f),
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                IconButton(
                                    onClick = { submitQuery(field.text) },
                                    modifier = Modifier
                                        .size(32.dp)
                                        .graphicsLayer { alpha = textRevealAlpha },
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ArrowForward,
                                        contentDescription = "Go",
                                        tint = colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                // Right circular cancel × button (pops in smoothly as Search bar expands)
                LiquidGlassPill(
                    backdrop = backdrop,
                    isDark = isDark,
                    blurEnabled = blurEnabled,
                    blurIntensity = blurIntensity,
                    liquidGlassEnabled = liquidGlassEnabled,
                    height = 50.dp,
                    modifier = Modifier
                        .size(50.dp)
                        .graphicsLayer {
                            val s = 0.4f + 0.6f * closePop
                            scaleX = s
                            scaleY = s
                            alpha = closePop.coerceIn(0f, 1f)
                        }
                        .clip(CircleShape)
                        .clickable(enabled = state.addressEditorOpen) {
                            haptics.tick()
                            dismissWithKeyboard()
                        },
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close search",
                            tint = iconTint,
                            modifier = Modifier.size(20.dp),
                        )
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

private data class MenuRowItem(
    val icon: ImageVector,
    val label: String,
    val active: Boolean = false,
    val dividerAfter: Boolean = false,
    val onClick: () -> Unit,
)

/**
 * Overflow Menu using Miuix's real GlassDropdownPopup so its opening/closing morph animation,
 * corner radius, stroke, blur, shadow, and Monet surfaceContainer color match Settings & Theme
 * dropdowns exactly.
 */
@Composable
fun BoxScope.BrowserMenuSheet(
    state: BrowserUiState,
    viewModel: StriderViewModel,
    anchorBounds: Rect,
    backdrop: MiuixBackdrop?,
    onDismiss: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenScripts: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenTheme: () -> Unit,
) {
    val ctx = LocalContext.current
    val haptics = rememberAppHaptics()
    val isDark = LocalIsDarkTheme.current
    val tab = state.activeTab
    val bookmarked = viewModel.isBookmarked(tab.url)
    val fgTint = colorScheme.onSurface
    val dividerColor = if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.10f)

    val openDownloads = {
        haptics.tap()
        onDismiss()
        onOpenDownloads()
    }

    val rows = listOf(
        MenuRowItem(
            icon = Icons.Rounded.AddBox,
            label = "New tab",
            onClick = {
                haptics.tap()
                viewModel.newTab(incognito = false)
                onDismiss()
            },
        ),
        MenuRowItem(
            icon = Icons.Rounded.VisibilityOff,
            label = "New Incognito tab",
            active = tab.isIncognito,
            dividerAfter = true,
            onClick = {
                haptics.tap()
                viewModel.newTab(incognito = true)
                onDismiss()
            },
        ),
        MenuRowItem(
            icon = Icons.Rounded.Bookmarks,
            label = "Bookmarks",
            onClick = {
                haptics.tap()
                onDismiss()
                onOpenBookmarks()
            },
        ),
        MenuRowItem(
            icon = Icons.Rounded.History,
            label = "History",
            onClick = {
                haptics.tap()
                onDismiss()
                onOpenHistory()
            },
        ),
        MenuRowItem(
            icon = Icons.Rounded.FileDownload,
            label = "Downloads",
            onClick = openDownloads,
        ),
        MenuRowItem(
            icon = Icons.Rounded.Extension,
            label = "Scripts & CSS",
            dividerAfter = true,
            onClick = {
                haptics.tap()
                onDismiss()
                onOpenScripts()
            },
        ),
        MenuRowItem(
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
        MenuRowItem(
            icon = Icons.Rounded.FindInPage,
            label = "Find in page",
            onClick = {
                haptics.tap()
                onDismiss()
                viewModel.openFind()
            },
        ),
        MenuRowItem(
            icon = Icons.Rounded.DesktopWindows,
            label = "Desktop site",
            active = tab.desktopMode,
            onClick = {
                haptics.tick()
                viewModel.toggleDesktopMode()
                onDismiss()
            },
        ),
        MenuRowItem(
            icon = Icons.Rounded.Code,
            label = "DevTools",
            active = tab.devToolsEnabled,
            dividerAfter = true,
            onClick = {
                haptics.tick()
                viewModel.toggleDevTools(isDark)
                onDismiss()
            },
        ),
        MenuRowItem(
            icon = Icons.Rounded.Palette,
            label = "Customize",
            onClick = {
                haptics.tap()
                onDismiss()
                onOpenTheme()
            },
        ),
        MenuRowItem(
            icon = MiuixIcons.Symbol.AppSettings.toImageVector(),
            label = "Settings",
            onClick = {
                haptics.tap()
                onDismiss()
                onOpenSettings()
            },
        ),
    )

    GlassDropdownPopup(
        show = state.menuSheetOpen,
        onDismissRequest = onDismiss,
        anchorBounds = anchorBounds,
        backdrop = backdrop,
        sizing = GlassPopupSizing(
            minWidth = 248.dp,
            maxWidth = 264.dp,
            maxHeight = 680.dp,
            safeMargin = 16.dp,
        ),
        visuals = GlassPopupDefaults.visuals(
            containerColor = colorScheme.surfaceContainer,
        ),
        cornerRadius = 28.dp,
        contentPadding = PaddingValues(top = 6.dp, bottom = 8.dp),
    ) {
        // Single non-scrolling Column so PopupColumnMeasurePolicy.probeHeight measures ALL rows
        // (Miuix caps direct child probing at 8 items otherwise).
        Column(modifier = Modifier.fillMaxWidth()) {
        // Top 4-icon action bar: Forward | Bookmark | Downloads | Reload
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
                IconButton(
                    onClick = {
                        haptics.tap()
                        viewModel.goForward()
                    },
                    enabled = tab.canGoForward,
                    modifier = Modifier.size(40.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ArrowBackIosNew,
                        contentDescription = "Forward",
                        tint = fgTint.copy(alpha = if (tab.canGoForward) 1f else 0.35f),
                        modifier = Modifier
                            .size(18.dp)
                            .graphicsLayer { scaleX = -1f },
                    )
                }
                IconButton(
                    onClick = {
                        haptics.confirm()
                        if (!tab.isStartPage) {
                            viewModel.toggleCurrentBookmark()
                        } else {
                            viewModel.showNotice("Open a website to bookmark")
                        }
                    },
                    modifier = Modifier.size(40.dp),
                ) {
                    Icon(
                        imageVector = if (bookmarked) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                        contentDescription = if (bookmarked) "Remove bookmark" else "Add bookmark",
                        tint = if (bookmarked) colorScheme.primary else fgTint,
                        modifier = Modifier.size(21.dp),
                    )
                }
                IconButton(
                    onClick = openDownloads,
                    modifier = Modifier.size(40.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FileDownload,
                        contentDescription = "Downloads",
                        tint = fgTint,
                        modifier = Modifier.size(21.dp),
                    )
                }
                IconButton(
                    onClick = {
                        haptics.tap()
                        viewModel.reloadOrStop()
                        onDismiss()
                    },
                    modifier = Modifier.size(40.dp),
                ) {
                    Icon(
                        imageVector = if (tab.isLoading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                        contentDescription = if (tab.isLoading) "Stop" else "Reload",
                        tint = fgTint,
                        modifier = Modifier.size(21.dp),
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 3.dp)
                    .height(0.5.dp)
                    .background(dividerColor),
            )

            // Vertical icon + label action rows grouped with thin category dividers
            rows.forEach { item ->
                val tint = if (item.active) colorScheme.primary else fgTint
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (item.active) colorScheme.primary.copy(alpha = 0.14f) else Color.Transparent)
                        .clickable(onClick = item.onClick)
                        .padding(horizontal = 12.dp, vertical = 9.5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = item.label,
                        tint = tint,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(16.dp))
                    Text(
                        text = item.label,
                        fontSize = 15.sp,
                        fontWeight = if (item.active) FontWeight.SemiBold else FontWeight.Normal,
                        color = tint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (item.dividerAfter) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 3.dp)
                            .height(0.5.dp)
                            .background(dividerColor),
                    )
                }
            }
        }
    }
}
