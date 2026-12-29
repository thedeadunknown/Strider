package com.strider.browser.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.strider.browser.model.BrowserUiState
import com.strider.browser.ui.components.overScrollTopAppBar
import com.strider.browser.ui.components.rememberAppHaptics
import com.strider.browser.ui.components.rememberMiuixBlurBackdrop
import com.strider.browser.ui.components.striderShape
import com.strider.browser.ui.theme.LocalIsDarkTheme
import com.strider.browser.viewmodel.StriderViewModel
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

internal const val SafariTabCardAspect = 0.68f
internal val SafariTabCardCorner = 18.dp

@Composable
fun TabsScreen(
    state: BrowserUiState,
    viewModel: StriderViewModel,
    bottomPadding: Dp,
    onJumpToBrowse: () -> Unit,
    onTabCardBounds: (tabId: String, bounds: Rect) -> Unit = { _, _ -> },
    onSelectTab: ((tabId: String, bounds: Rect?) -> Unit)? = null,
    onNewTab: ((incognito: Boolean, buttonBounds: Rect?) -> Unit)? = null,
    onCloseAllTabs: ((freshTabId: String) -> Unit)? = null,
    flyingTabId: String? = null,
    flyingTabProgress: () -> Float = { 1f },
    listState: LazyListState = rememberLazyListState(),
    scrollBehavior: ScrollBehavior = MiuixScrollBehavior(),
) {
    val haptics = rememberAppHaptics()
    val isDark = LocalIsDarkTheme.current
    val backdrop = rememberMiuixBlurBackdrop(state.settings.blurEnabled)
    // Non-state origin & per-card bounds refs so scrolling never triggers extra recompositions.
    val rootOrigin = remember { FloatArray(2) }
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    val filteredTabs = remember(state.tabs, searchOpen, searchQuery) {
        val q = searchQuery.trim()
        if (!searchOpen || q.isEmpty()) state.tabs
        else state.tabs.filter {
            it.title.contains(q, ignoreCase = true) ||
                it.url.contains(q, ignoreCase = true) ||
                it.host.contains(q, ignoreCase = true)
        }
    }

    LaunchedEffect(searchOpen) {
        if (searchOpen) listState.animateScrollToItem(0)
    }

    // Observe preview updates so thumbnails appear immediately once captured.
    @Suppress("UNUSED_VARIABLE")
    val previewTick = viewModel.previewVersion

    Scaffold(
        modifier = Modifier.onGloballyPositioned { coords ->
            val b = coords.boundsInRoot()
            if (!b.isEmpty) {
                rootOrigin[0] = b.left
                rootOrigin[1] = b.top
            }
        },
        topBar = {
            GlassTopAppBar(
                expandable = false,
                backdrop = backdrop,
                progressiveBlur = true,
                title = "Tabs (${state.tabs.size})",
                actions = {
                    GlassIconButton(
                        onClick = {
                            haptics.tap()
                            if (searchOpen) {
                                searchOpen = false
                                searchQuery = ""
                            } else {
                                searchOpen = true
                            }
                        },
                    ) {
                        Icon(
                            imageVector = if (searchOpen) Icons.Rounded.Close else Icons.Rounded.Search,
                            contentDescription = if (searchOpen) "Close search" else "Search tabs",
                            tint = colorScheme.onBackground,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                    GlassIconButton(onClick = {
                        haptics.confirm()
                        val freshId = viewModel.closeAllTabs()
                        if (onCloseAllTabs != null) {
                            onCloseAllTabs(freshId)
                        } else {
                            onJumpToBrowse()
                        }
                    }) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = "Close all tabs",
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
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .scrollEndHaptic()
                    .overScrollTopAppBar(scrollBehavior)
                    .nestedScroll(scrollBehavior.nestedScrollConnection),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    end = 12.dp,
                    top = innerPadding.calculateTopPadding() + 8.dp,
                    bottom = bottomPadding,
                ),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                item(key = "tabs_actions") {
                    val newTabBoundsRef = remember { arrayOfNulls<Rect>(1) }
                    val privateTabBoundsRef = remember { arrayOfNulls<Rect>(1) }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        TextButton(
                            text = "New tab",
                            onClick = {
                                haptics.tap()
                                if (onNewTab != null) {
                                    onNewTab(false, newTabBoundsRef[0])
                                } else {
                                    viewModel.newTab(incognito = false)
                                    onJumpToBrowse()
                                }
                            },
                            colors = ButtonDefaults.textButtonColorsPrimary(),
                            modifier = Modifier
                                .weight(1f)
                                .onGloballyPositioned { coords ->
                                    val b = coords.boundsInRoot()
                                    if (!b.isEmpty) {
                                        newTabBoundsRef[0] = Rect(
                                            left = b.left - rootOrigin[0],
                                            top = b.top - rootOrigin[1],
                                            right = b.right - rootOrigin[0],
                                            bottom = b.bottom - rootOrigin[1],
                                        )
                                    }
                                },
                        )
                        TextButton(
                            text = "Private tab",
                            onClick = {
                                haptics.tap()
                                if (onNewTab != null) {
                                    onNewTab(true, privateTabBoundsRef[0])
                                } else {
                                    viewModel.newTab(incognito = true)
                                    onJumpToBrowse()
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .onGloballyPositioned { coords ->
                                    val b = coords.boundsInRoot()
                                    if (!b.isEmpty) {
                                        privateTabBoundsRef[0] = Rect(
                                            left = b.left - rootOrigin[0],
                                            top = b.top - rootOrigin[1],
                                            right = b.right - rootOrigin[0],
                                            bottom = b.bottom - rootOrigin[1],
                                        )
                                    }
                                },
                        )
                    }
                }

                if (searchOpen) {
                    item(key = "tabs_search_bar") {
                        StriderInputBox(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = "Search open tabs...",
                            autoFocus = true,
                        )
                    }
                }

                if (filteredTabs.isEmpty() && searchOpen && searchQuery.isNotBlank()) {
                    item(key = "tabs_search_empty") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 36.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "No matching tabs",
                                fontSize = 14.sp,
                                color = colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                }

                filteredTabs.chunked(2).forEach { pair ->
                    item(key = pair.joinToString("|") { it.id }) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            pair.forEach { tab ->
                                val active = tab.id == state.activeTabId
                                val isFlying = tab.id == flyingTabId
                                val preview = viewModel.getTabPreview(tab.id)
                                    ?: if (tab.isStartPage && !tab.isIncognito) viewModel.getStartPagePreview() else null
                                val cardBoundsRef = remember(tab.id) { arrayOfNulls<Rect>(1) }
                                val targetBorderColor = when {
                                    active -> colorScheme.primary.copy(alpha = 0.90f)
                                    isDark -> Color.White.copy(alpha = 0.09f)
                                    else -> Color.Black.copy(alpha = 0.08f)
                                }
                                val animatedBorderColor by animateColorAsState(
                                    targetValue = targetBorderColor,
                                    animationSpec = tween(durationMillis = 280),
                                    label = "tabBorderColor",
                                )
                                val animatedBorderWidth by animateDpAsState(
                                    targetValue = if (active) 2.dp else 0.75.dp,
                                    animationSpec = tween(durationMillis = 280),
                                    label = "tabBorderWidth",
                                )
                                val labelIcon = when {
                                    tab.isIncognito -> Icons.Rounded.DarkMode
                                    tab.isStartPage -> Icons.Rounded.GridView
                                    else -> Icons.Rounded.Public
                                }
                                val labelText = when {
                                    tab.isStartPage -> "Start page"
                                    else -> tab.title.ifBlank { tab.host }
                                }

                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable {
                                            haptics.tick()
                                            if (onSelectTab != null) {
                                                onSelectTab(tab.id, cardBoundsRef[0])
                                            } else {
                                                viewModel.selectTab(tab.id)
                                                onJumpToBrowse()
                                            }
                                        },
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(7.dp),
                                ) {
                                    // Safari-style full-bleed card: the website itself IS the card.
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(SafariTabCardAspect)
                                            .onGloballyPositioned { coords ->
                                                val b = coords.boundsInRoot()
                                                if (!b.isEmpty) {
                                                    val normalized = Rect(
                                                        left = b.left - rootOrigin[0],
                                                        top = b.top - rootOrigin[1],
                                                        right = b.right - rootOrigin[0],
                                                        bottom = b.bottom - rootOrigin[1],
                                                    )
                                                    cardBoundsRef[0] = normalized
                                                    onTabCardBounds(tab.id, normalized)
                                                }
                                            },
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .graphicsLayer {
                                                    // Hide the resting card while its live tab is flying over it (no ghost double).
                                                    alpha = if (isFlying) {
                                                        val p = flyingTabProgress().coerceIn(0f, 1f)
                                                        if (p < 0.86f) 0f else ((p - 0.86f) / 0.14f).coerceIn(0f, 1f)
                                                    } else {
                                                        1f
                                                    }
                                                }
                                                .clip(striderShape(SafariTabCardCorner))
                                                .background(colorScheme.surface),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (preview != null) {
                                                Image(
                                                    bitmap = preview,
                                                    contentDescription = labelText,
                                                    contentScale = ContentScale.FillWidth,
                                                    alignment = Alignment.TopCenter,
                                                    modifier = Modifier.fillMaxSize(),
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = labelIcon,
                                                    contentDescription = null,
                                                    tint = colorScheme.onSurfaceVariantSummary.copy(alpha = 0.28f),
                                                    modifier = Modifier.size(42.dp),
                                                )
                                            }

                                            // Translucent circular close button overlaid in top-right corner
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(8.dp)
                                                    .graphicsLayer {
                                                        alpha = if (isFlying) {
                                                            val p = flyingTabProgress().coerceIn(0f, 1f)
                                                            ((p - 0.55f) / 0.45f).coerceIn(0f, 1f)
                                                        } else {
                                                            1f
                                                        }
                                                    }
                                                    .size(26.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (isDark) Color.Black.copy(alpha = 0.55f)
                                                        else Color.White.copy(alpha = 0.78f),
                                                    )
                                                    .clickable {
                                                        haptics.tap()
                                                        viewModel.closeTab(tab.id)
                                                    },
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Close,
                                                    contentDescription = "Close tab",
                                                    tint = if (isDark) Color.White.copy(alpha = 0.92f) else Color.Black.copy(alpha = 0.78f),
                                                    modifier = Modifier.size(15.dp),
                                                )
                                            }

                                            if (tab.blockedCount > 0) {
                                                Row(
                                                    modifier = Modifier
                                                        .align(Alignment.BottomEnd)
                                                        .padding(8.dp)
                                                        .clip(striderShape(8.dp))
                                                        .background(Color.Black.copy(alpha = 0.65f))
                                                        .padding(horizontal = 6.dp, vertical = 3.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Shield,
                                                        contentDescription = null,
                                                        tint = colorScheme.primary,
                                                        modifier = Modifier.size(11.dp),
                                                    )
                                                    Spacer(Modifier.width(3.dp))
                                                    Text(
                                                        text = "${tab.blockedCount}",
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = Color.White,
                                                    )
                                                }
                                            }
                                        }

                                        // Smoothly animated active/inactive border ring (FlyingTabCard owns the ring while flying)
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .graphicsLayer {
                                                    alpha = if (isFlying) {
                                                        val p = flyingTabProgress().coerceIn(0f, 1f)
                                                        if (p < 0.96f) 0f else ((p - 0.96f) / 0.04f).coerceIn(0f, 1f)
                                                    } else {
                                                        1f
                                                    }
                                                }
                                                .border(
                                                    width = animatedBorderWidth,
                                                    color = animatedBorderColor,
                                                    shape = striderShape(SafariTabCardCorner),
                                                ),
                                        )
                                    }

                                    // Website icon + name displayed cleanly below the card (Safari-style)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 4.dp)
                                            .graphicsLayer {
                                                alpha = if (isFlying) {
                                                    val p = flyingTabProgress().coerceIn(0f, 1f)
                                                    ((p - 0.45f) / 0.50f).coerceIn(0f, 1f)
                                                } else {
                                                    1f
                                                }
                                            },
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = labelIcon,
                                            contentDescription = null,
                                            tint = if (active) colorScheme.primary else colorScheme.onSurfaceVariantSummary,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            text = labelText,
                                            fontSize = 13.sp,
                                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                            color = if (active) colorScheme.onBackground else colorScheme.onSurfaceVariantSummary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                            if (pair.size == 1) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}
