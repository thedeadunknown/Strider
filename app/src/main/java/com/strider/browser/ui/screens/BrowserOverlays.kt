package com.strider.browser.ui.screens

import android.app.DownloadManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddBox
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.Shadow
import com.kyant.shapes.RoundedRectangle
import com.strider.browser.model.BrowserUiState
import com.strider.browser.ui.components.rememberAppHaptics
import com.strider.browser.ui.theme.LocalIsDarkTheme
import com.strider.browser.viewmodel.StriderViewModel
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassMotion
import top.yukonga.miuix.kmp.icon.MiuixIcons
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.icon.symbol.AppSettings
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme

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

private data class MenuRowItem(
    val icon: ImageVector,
    val label: String,
    val active: Boolean = false,
    val onClick: () -> Unit,
)

/**
 * Right-anchored frosted-blur popup menu anchored above the bottom-right Menu button.
 * Uses clean blur (no liquid lens refraction) and Miuix GlassMotion arc open/close animation
 * matching Settings GlassDropdownPreference.
 */
@Composable
fun BrowserMenuSheet(
    state: BrowserUiState,
    viewModel: StriderViewModel,
    backdrop: Backdrop?,
    blurEnabled: Boolean,
    blurIntensity: Int,
    menuBounds: Float = 1f,
    menuPosition: Float = 1f,
    menuFade: Float = 1f,
    menuExitBlur: Float = 0f,
    onDismiss: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenScripts: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenTheme: () -> Unit,
) {
    val ctx = LocalContext.current
    val haptics = rememberAppHaptics()
    val isDark = LocalIsDarkTheme.current
    val isLightTheme = !isDark
    val tab = state.activeTab
    val bookmarked = viewModel.isBookmarked(tab.url)
    val blurRadius = (blurIntensity * 2.5f).coerceIn(10f, 24f)
    val containerColor = when {
        backdrop == null || !blurEnabled -> if (isLightTheme) Color(0xFFFFFFFF) else Color(0xFF1C1C1E)
        isLightTheme -> Color(0xFFF6F6F8).copy(alpha = 0.78f)
        else -> Color(0xFF18181B).copy(alpha = 0.80f)
    }
    val fgTint = if (isLightTheme) Color(0xFF1C1C1E) else Color(0xFFF2F2F7)
    val dividerColor = if (isLightTheme) Color.Black.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.12f)

    val openDownloads = {
        haptics.tap()
        onDismiss()
        runCatching {
            ctx.startActivity(Intent(DownloadManager.ACTION_VIEW_DOWNLOADS))
        }.onFailure {
            viewModel.showNotice("No downloads app found", isError = true)
        }
        Unit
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
            onClick = {
                haptics.tap()
                onDismiss()
                onOpenScripts()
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
            icon = MiuixIcons.Symbol.AppSettings.toImageVector(),
            label = "Settings",
            onClick = {
                haptics.tap()
                onDismiss()
                onOpenSettings()
            },
        ),
    )

    val panelModifier = if (backdrop != null && blurEnabled) {
        Modifier.drawBackdrop(
            backdrop = backdrop,
            shape = { RoundedRectangle(28.dp) },
            effects = {
                vibrancy()
                blur(blurRadius.dp.toPx())
            },
            highlight = { Highlight.Default.copy(alpha = 0.14f) },
            shadow = {
                Shadow(
                    radius = 20.dp,
                    color = Color.Black.copy(alpha = if (isLightTheme) 0.14f else 0.45f),
                )
            },
            onDrawSurface = { drawRect(containerColor) },
        )
    } else {
        Modifier
            .clip(RoundedCornerShape(28.dp))
            .background(containerColor)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Dimmed backdrop (scales + dims background, no background blur)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = (if (isLightTheme) 0.22f else 0.40f) * menuBounds.coerceIn(0f, 1f)))
                .clickable(
                    enabled = state.menuSheetOpen,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
        )

        // Anchored right above the Menu circle button; morphs like Miuix GlassDropdownPopup
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 16.dp, bottom = 88.dp)
                .graphicsLayer {
                    val pos = menuPosition
                    translationY = (1f - pos) * 44.dp.toPx()
                    translationX = (1f - pos) * 6.dp.toPx()
                    alpha = menuFade.coerceIn(0f, 1f)
                }
                .then(panelModifier)
                .clip(RoundedCornerShape(28.dp))
                .layout { measurable, constraints ->
                    val fullWidthPx = 260.dp.roundToPx()
                    val childConstraints = constraints.copy(
                        minWidth = fullWidthPx,
                        maxWidth = fullWidthPx,
                    )
                    val placeable = measurable.measure(childConstraints)
                    val fullW = placeable.width.toFloat()
                    val fullH = placeable.height.toFloat()
                    val p = menuBounds.coerceAtLeast(0f)
                    val startW = fullW * GlassMotion.ARC_START_WIDTH
                    val startH = startW * GlassMotion.ARC_START_RATIO
                    val curW = (startW + (fullW - startW) * p).roundToInt().coerceAtLeast(1)
                    val curH = (startH + (fullH - startH) * p).roundToInt().coerceAtLeast(1)
                    layout(curW, curH) {
                        placeable.placeRelative(
                            x = curW - placeable.width,
                            y = curH - placeable.height,
                        )
                    }
                },
        ) {
            Column(
                modifier = Modifier
                    .width(260.dp)
                    .graphicsLayer {
                        if (menuExitBlur > 0.01f && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            val blurPx = (GlassMotion.ARC_EXIT_BLUR_DP * menuExitBlur.coerceIn(0f, 1f)).dp.toPx()
                            if (blurPx > 0.5f) {
                                renderEffect = RenderEffect.createBlurEffect(
                                    blurPx,
                                    blurPx,
                                    Shader.TileMode.CLAMP,
                                ).asComposeRenderEffect()
                            }
                        }
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .padding(top = 6.dp, bottom = 10.dp),
            ) {
            // Top 4-icon action bar: Forward | Bookmark | Downloads | Reload
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = {
                        haptics.tap()
                        viewModel.goForward()
                    },
                    enabled = tab.canGoForward,
                    modifier = Modifier.size(44.dp),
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
                    modifier = Modifier.size(44.dp),
                ) {
                    Icon(
                        imageVector = if (bookmarked) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                        contentDescription = if (bookmarked) "Remove bookmark" else "Add bookmark",
                        tint = if (bookmarked) colorScheme.primary else fgTint,
                        modifier = Modifier.size(22.dp),
                    )
                }
                IconButton(
                    onClick = openDownloads,
                    modifier = Modifier.size(44.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FileDownload,
                        contentDescription = "Downloads",
                        tint = fgTint,
                        modifier = Modifier.size(22.dp),
                    )
                }
                IconButton(
                    onClick = {
                        haptics.tap()
                        viewModel.reloadOrStop()
                        onDismiss()
                    },
                    modifier = Modifier.size(44.dp),
                ) {
                    Icon(
                        imageVector = if (tab.isLoading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                        contentDescription = if (tab.isLoading) "Stop" else "Reload",
                        tint = fgTint,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .height(0.5.dp)
                    .background(dividerColor),
            )

            // Vertical icon + label action rows
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                rows.forEach { item ->
                    val tint = if (item.active) colorScheme.primary else fgTint
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = item.onClick)
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.label,
                            tint = tint,
                            modifier = Modifier.size(21.dp),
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
                }
            }
        }
        }
    }
}
