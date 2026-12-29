package com.strider.browser.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.strider.browser.model.BrowserUiState
import com.strider.browser.model.SearchEngine
import com.strider.browser.model.Shortcut
import com.strider.browser.ui.components.HeroTone
import com.strider.browser.ui.components.NoticeCard
import androidx.compose.runtime.LaunchedEffect
import com.strider.browser.ui.components.StriderGlassDialog
import com.strider.browser.ui.components.StriderHeroCard
import com.strider.browser.ui.components.overScrollTopAppBar
import com.strider.browser.ui.components.rememberAppHaptics
import com.strider.browser.ui.components.rememberMiuixBlurBackdrop
import com.strider.browser.viewmodel.StriderViewModel
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassDropdownPopup
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassPopupDefaults
import top.yukonga.miuix.kmp.glass.GlassPopupSizing
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StartPageScreen(
    state: BrowserUiState,
    viewModel: StriderViewModel,
    topPadding: Dp,
    bottomPadding: Dp,
    onOpenBookmarks: () -> Unit = {},
    onOpenHistory: () -> Unit = {},
) {
    val tab = state.activeTab
    val settings = state.settings
    val haptics = rememberAppHaptics()
    val scrollBehavior = MiuixScrollBehavior()
    val backdrop = rememberMiuixBlurBackdrop(settings.blurEnabled)

    var addDialogOpen by remember { mutableStateOf(false) }
    var deleteCandidate by remember { mutableStateOf<Shortcut?>(null) }
    var engineMenuOpen by remember { mutableStateOf(false) }
    var engineAnchorBounds by remember { mutableStateOf(Rect.Zero) }
    val dialogBottomPad = 82.dp

    Box(modifier = Modifier.fillMaxSize()) {
    Scaffold(
        topBar = {
            GlassTopAppBar(
                expandable = true,
                backdrop = backdrop,
                progressiveBlur = true,
                title = if (tab.isIncognito) "Private tab" else "Strider",
                actions = {
                    GlassIconButton(onClick = {
                        haptics.tap()
                        addDialogOpen = true
                    }) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Add shortcut",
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
                .scrollEndHaptic()
                .overScrollTopAppBar(scrollBehavior)
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = PaddingValues(
                start = 12.dp,
                end = 12.dp,
                top = innerPadding.calculateTopPadding() + topPadding + 8.dp,
                bottom = bottomPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            state.notice?.let { notice ->
                item {
                    NoticeCard(notice = notice, onDismiss = { viewModel.dismissNotice() })
                }
            }

            // Hero status card matching TrueColorOS KernelHeroCard
            item {
                val (title, subtitle, tag, footer, tone, icon) = if (tab.isIncognito) {
                    HeroData(
                        title = "Private browsing",
                        subtitle = "History & cache discarded on close",
                        tag = "Incognito",
                        footer = if (settings.adBlockEnabled) "${settings.totalAdsBlocked} trackers blocked overall" else "Shield paused",
                        tone = HeroTone.PURPLE,
                        icon = Icons.Rounded.DarkMode,
                    )
                } else if (settings.adBlockEnabled) {
                    HeroData(
                        title = "Shields active",
                        subtitle = "${settings.totalAdsBlocked} ads & trackers blocked",
                        tag = "Protected",
                        footer = "Search engine · ${settings.searchEngine.label}",
                        tone = HeroTone.BLUE,
                        icon = Icons.Rounded.Shield,
                    )
                } else {
                    HeroData(
                        title = "Shields paused",
                        subtitle = "Tap to turn ad blocking back on",
                        tag = "Off",
                        footer = "Search engine · ${settings.searchEngine.label}",
                        tone = HeroTone.NEUTRAL,
                        icon = Icons.Rounded.Shield,
                    )
                }

                StriderHeroCard(
                    title = title,
                    subtitle = subtitle,
                    tag = tag,
                    footer = footer,
                    icon = icon,
                    tone = tone,
                    onClick = {
                        haptics.confirm()
                        if (tab.isIncognito) {
                            viewModel.newTab(incognito = false)
                        } else {
                            viewModel.setAdBlockEnabled(!settings.adBlockEnabled)
                        }
                    },
                    footerContent = if (!tab.isIncognito) {
                        {
                            Row(
                                modifier = Modifier
                                    .onGloballyPositioned { coords ->
                                        val b = coords.boundsInRoot()
                                        if (!b.isEmpty) engineAnchorBounds = b
                                    }
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                    ) {
                                        haptics.tap()
                                        engineMenuOpen = true
                                    }
                                    .padding(horizontal = 2.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Search engine · ${settings.searchEngine.label}",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                                Spacer(Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = "Change search engine",
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    } else {
                        null
                    },
                )
            }

            // Quick search bar trigger card (optional via Customization -> Navigation -> Homepage search bar)
            if (settings.showHomepageSearchBar) {
                item(key = "home_search_bar") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            haptics.tap()
                            viewModel.setAddressEditorOpen(true)
                        },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = "Search with ${settings.searchEngine.label} or enter URL",
                                fontSize = 15.sp,
                                color = colorScheme.onSurfaceVariantSummary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // Quick access buttons: Bookmarks & History
            item(key = "home_library_buttons") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Card(
                        modifier = Modifier.weight(1f),
                        onClick = {
                            haptics.tap()
                            onOpenBookmarks()
                        },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colorScheme.primary.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Bookmark,
                                    contentDescription = null,
                                    tint = colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Bookmarks",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${state.bookmarks.size} saved",
                                    fontSize = 11.5.sp,
                                    color = colorScheme.onSurfaceVariantSummary,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                    Card(
                        modifier = Modifier.weight(1f),
                        onClick = {
                            haptics.tap()
                            onOpenHistory()
                        },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colorScheme.primary.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.History,
                                    contentDescription = null,
                                    tint = colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "History",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${state.history.size} visited",
                                    fontSize = 11.5.sp,
                                    color = colorScheme.onSurfaceVariantSummary,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }

            // Speed dial shortcuts card (3-column grid inside TrueColorOS card)
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Shortcuts",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = colorScheme.onSurfaceVariantSummary,
                            )
                            Spacer(Modifier.weight(1f))
                            Text(
                                text = "Hold to remove",
                                fontSize = 11.5.sp,
                                color = colorScheme.onSurfaceVariantSummary.copy(alpha = 0.7f),
                            )
                        }
                        val rows = state.shortcuts.chunked(3)
                        rows.forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                rowItems.forEach { shortcut ->
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(colorScheme.surface)
                                            .combinedClickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null,
                                                onClick = {
                                                    haptics.tap()
                                                    viewModel.navigate(shortcut.url)
                                                },
                                                onLongClick = {
                                                    haptics.confirm()
                                                    deleteCandidate = shortcut
                                                },
                                            )
                                            .padding(vertical = 12.dp, horizontal = 6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .background(colorScheme.primary.copy(alpha = 0.16f)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = shortcut.title.take(1).uppercase(),
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = colorScheme.primary,
                                            )
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = shortcut.title,
                                            fontSize = 12.sp,
                                            color = colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                repeat(3 - rowItems.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                        if (state.shortcuts.isEmpty()) {
                            Text(
                                text = "Tap + above to pin your favorite sites.",
                                fontSize = 13.sp,
                                color = colorScheme.onSurfaceVariantSummary,
                                modifier = Modifier.padding(vertical = 8.dp),
                            )
                        }
                    }
                }
            }
        }
        }
    }

    if (!engineAnchorBounds.isEmpty) {
        GlassDropdownPopup(
            show = engineMenuOpen,
            onDismissRequest = { engineMenuOpen = false },
            anchorBounds = engineAnchorBounds,
            backdrop = backdrop,
            sizing = GlassPopupSizing(
                minWidth = 196.dp,
                maxWidth = 240.dp,
                maxHeight = 420.dp,
                safeMargin = 16.dp,
            ),
            visuals = GlassPopupDefaults.visuals(
                containerColor = colorScheme.surfaceContainer,
            ),
            cornerRadius = 22.dp,
            contentPadding = PaddingValues(vertical = 6.dp),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                SearchEngine.entries.forEach { engine ->
                    val selected = engine == settings.searchEngine
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) colorScheme.primary.copy(alpha = 0.16f) else Color.Transparent)
                            .clickable {
                                haptics.tick()
                                viewModel.setSearchEngine(engine)
                                engineMenuOpen = false
                            }
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = engine.label,
                            fontSize = 15.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) colorScheme.primary else colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    AddShortcutDialog(
        show = addDialogOpen,
        backdrop = backdrop,
        bottomPadding = dialogBottomPad,
        onDismiss = { addDialogOpen = false },
        onAdd = { title, url ->
            viewModel.addShortcut(title, url)
            addDialogOpen = false
        },
    )

    var lastDeleteCandidate by remember { mutableStateOf<Shortcut?>(null) }
    LaunchedEffect(deleteCandidate) { if (deleteCandidate != null) lastDeleteCandidate = deleteCandidate }
    StriderGlassDialog(
        show = deleteCandidate != null,
        title = "Remove shortcut?",
        summary = lastDeleteCandidate?.let { "${it.title} (${it.url})" },
        backdrop = backdrop,
        bottomPadding = dialogBottomPad,
        onDismissRequest = { deleteCandidate = null },
    ) {
        val target = lastDeleteCandidate
        if (target != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TextButton(
                    text = "Cancel",
                    onClick = { deleteCandidate = null },
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    text = "Remove",
                    onClick = {
                        haptics.confirm()
                        viewModel.removeShortcut(target.id)
                        deleteCandidate = null
                    },
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
    }
}

@Composable
private fun AddShortcutDialog(
    show: Boolean,
    backdrop: LayerBackdrop?,
    bottomPadding: Dp,
    onDismiss: () -> Unit,
    onAdd: (title: String, url: String) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    LaunchedEffect(show) {
        if (show) {
            title = ""
            url = ""
        }
    }

    StriderGlassDialog(
        show = show,
        title = "Add shortcut",
        summary = "Pin a website to Strider's start page.",
        backdrop = backdrop,
        bottomPadding = bottomPadding,
        onDismissRequest = onDismiss,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            StriderInputBox(
                value = title,
                onValueChange = { title = it },
                placeholder = "Title (e.g. GitHub)",
            )
            StriderInputBox(
                value = url,
                onValueChange = { url = it },
                placeholder = "URL (e.g. github.com)",
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TextButton(
                    text = "Cancel",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    text = "Add",
                    onClick = {
                        if (url.isNotBlank()) onAdd(title, url)
                    },
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
fun StriderInputBox(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    singleLine: Boolean = true,
    minHeight: Dp = 44.dp,
    autoFocus: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    if (autoFocus) {
        LaunchedEffect(Unit) {
            kotlinx.coroutines.delay(80L)
            runCatching { focusRequester.requestFocus() }
            keyboard?.show()
        }
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colorScheme.surface)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart,
    ) {
        if (value.isEmpty()) {
            Text(
                text = placeholder,
                fontSize = 14.sp,
                color = colorScheme.onSurfaceVariantSummary.copy(alpha = 0.7f),
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            textStyle = TextStyle(
                color = colorScheme.onSurface,
                fontSize = 14.sp,
            ),
            cursorBrush = SolidColor(colorScheme.primary),
            modifier = Modifier
                .fillMaxWidth()
                .height(if (singleLine) Dp.Unspecified else minHeight)
                .then(if (autoFocus) Modifier.focusRequester(focusRequester) else Modifier),
        )
    }
}

private data class HeroData(
    val title: String,
    val subtitle: String,
    val tag: String?,
    val footer: String,
    val tone: HeroTone,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
)
