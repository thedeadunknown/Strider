package com.strider.browser.ui.screens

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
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
import com.strider.browser.viewmodel.StriderViewModel
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
fun TabsScreen(
    state: BrowserUiState,
    viewModel: StriderViewModel,
    bottomPadding: Dp,
    onJumpToBrowse: () -> Unit,
    onTabCardBounds: (tabId: String, bounds: Rect) -> Unit = { _, _ -> },
    onSelectTab: ((tabId: String, bounds: Rect?) -> Unit)? = null,
) {
    val haptics = rememberAppHaptics()
    val scrollBehavior = MiuixScrollBehavior()
    val backdrop = rememberMiuixBlurBackdrop(state.settings.blurEnabled)
    var rootLeft by remember { mutableFloatStateOf(0f) }
    var rootTop by remember { mutableFloatStateOf(0f) }
    // Observe preview updates so thumbnails appear immediately once captured.
    @Suppress("UNUSED_VARIABLE")
    val previewTick = viewModel.previewVersion

    Scaffold(
        modifier = Modifier.onGloballyPositioned { coords ->
            val b = coords.boundsInRoot()
            if (!b.isEmpty) {
                rootLeft = b.left
                rootTop = b.top
            }
        },
        topBar = {
            GlassTopAppBar(
                expandable = true,
                backdrop = backdrop,
                progressiveBlur = true,
                title = "Tabs (${state.tabs.size})",
                actions = {
                    GlassIconButton(onClick = {
                        haptics.confirm()
                        viewModel.closeAllTabs()
                        onJumpToBrowse()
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
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TextButton(
                        text = "New tab",
                        onClick = {
                            haptics.tap()
                            viewModel.newTab(incognito = false)
                            onJumpToBrowse()
                        },
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        text = "Private tab",
                        onClick = {
                            haptics.tap()
                            viewModel.newTab(incognito = true)
                            onJumpToBrowse()
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            state.tabs.chunked(2).forEach { pair ->
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        pair.forEach { tab ->
                            val active = tab.id == state.activeTabId
                            val borderColor = if (active) colorScheme.primary else Color.Transparent
                            val cardBg = if (tab.isIncognito) {
                                colorScheme.tertiaryContainer.copy(alpha = 0.6f)
                            } else {
                                colorScheme.surfaceContainer
                            }
                            val preview = viewModel.getTabPreview(tab.id)
                            var thumbBounds by remember(tab.id) { mutableStateOf<Rect?>(null) }
                            Card(
                                modifier = Modifier
                                    .weight(1f)
                                    .border(if (active) 1.5.dp else 0.dp, borderColor, RoundedCornerShape(16.dp)),
                                colors = CardDefaults.defaultColors(color = cardBg),
                                onClick = {
                                    haptics.tick()
                                    if (onSelectTab != null) {
                                        onSelectTab(tab.id, thumbBounds)
                                    } else {
                                        viewModel.selectTab(tab.id)
                                        onJumpToBrowse()
                                    }
                                },
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = if (tab.isIncognito) Icons.Rounded.DarkMode else Icons.Rounded.Public,
                                            contentDescription = null,
                                            tint = if (active) colorScheme.primary else colorScheme.onSurfaceVariantSummary,
                                            modifier = Modifier.size(15.dp),
                                        )
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            text = tab.host,
                                            fontSize = 11.5.sp,
                                            color = colorScheme.onSurfaceVariantSummary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(22.dp)
                                                .clip(RoundedCornerShape(7.dp))
                                                .clickable {
                                                    haptics.tap()
                                                    viewModel.closeTab(tab.id)
                                                },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Close tab",
                                                tint = colorScheme.onSurfaceVariantSummary,
                                                modifier = Modifier.size(14.dp),
                                            )
                                        }
                                    }

                                    // Website preview thumbnail
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(136.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(colorScheme.surface)
                                            .onGloballyPositioned { coords ->
                                                val b = coords.boundsInRoot()
                                                if (!b.isEmpty) {
                                                    val normalized = Rect(
                                                        left = b.left - rootLeft,
                                                        top = b.top - rootTop,
                                                        right = b.right - rootLeft,
                                                        bottom = b.bottom - rootTop,
                                                    )
                                                    thumbBounds = normalized
                                                    onTabCardBounds(tab.id, normalized)
                                                }
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (preview != null) {
                                            Image(
                                                bitmap = preview,
                                                contentDescription = tab.title,
                                                contentScale = ContentScale.Crop,
                                                alignment = Alignment.TopCenter,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        } else {
                                            Icon(
                                                imageVector = if (tab.isIncognito) Icons.Rounded.DarkMode else Icons.Rounded.Public,
                                                contentDescription = null,
                                                tint = colorScheme.onSurfaceVariantSummary.copy(alpha = 0.28f),
                                                modifier = Modifier.size(38.dp),
                                            )
                                        }
                                        if (tab.blockedCount > 0) {
                                            Row(
                                                modifier = Modifier
                                                    .align(Alignment.BottomEnd)
                                                    .padding(6.dp)
                                                    .clip(RoundedCornerShape(8.dp))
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

                                    Text(
                                        text = tab.title.ifBlank { tab.host },
                                        fontSize = 13.sp,
                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                        color = colorScheme.onSurface,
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
