package com.strider.browser.ui.screens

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.strider.browser.model.BrowserUiState
import com.strider.browser.ui.components.BlurredTopBarContainer
import com.strider.browser.ui.components.rememberAppHaptics
import com.strider.browser.viewmodel.StriderViewModel
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
fun TabsScreen(
    state: BrowserUiState,
    viewModel: StriderViewModel,
    bottomPadding: Dp,
    onJumpToBrowse: () -> Unit,
) {
    val haptics = rememberAppHaptics()
    val scrollBehavior = MiuixScrollBehavior()
    val surfaceColor = colorScheme.surface
    val contentBackdrop = rememberLayerBackdrop {
        drawRect(surfaceColor)
        drawContent()
    }
    val barColor = if (state.settings.blurEnabled) Color.Transparent else surfaceColor

    Scaffold(
        topBar = {
            BlurredTopBarContainer(contentBackdrop, state.settings.blurEnabled, state.settings.blurIntensity) {
                TopAppBar(
                    color = barColor,
                    title = "Tabs (${state.tabs.size})",
                    actions = {
                        IconButton(onClick = {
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
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(contentBackdrop)
                .scrollEndHaptic()
                .overScrollVertical()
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
                            Card(
                                modifier = Modifier
                                    .weight(1f)
                                    .border(if (active) 1.5.dp else 0.dp, borderColor, RoundedCornerShape(16.dp)),
                                colors = CardDefaults.defaultColors(color = cardBg),
                                onClick = {
                                    haptics.tick()
                                    viewModel.selectTab(tab.id)
                                    onJumpToBrowse()
                                },
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(116.dp)
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = if (tab.isIncognito) Icons.Rounded.DarkMode else Icons.Rounded.Public,
                                            contentDescription = null,
                                            tint = if (active) colorScheme.primary else colorScheme.onSurfaceVariantSummary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(6.dp))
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
                                                .size(24.dp)
                                                .clip(RoundedCornerShape(8.dp))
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
                                                modifier = Modifier.size(15.dp),
                                            )
                                        }
                                    }
                                    Text(
                                        text = tab.title.ifBlank { tab.host },
                                        fontSize = 14.5.sp,
                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                        color = colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (tab.blockedCount > 0) {
                                            Icon(
                                                imageVector = Icons.Rounded.Shield,
                                                contentDescription = null,
                                                tint = colorScheme.primary,
                                                modifier = Modifier.size(12.dp),
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = "${tab.blockedCount} blocked",
                                                fontSize = 11.sp,
                                                color = colorScheme.primary,
                                            )
                                        } else {
                                            Text(
                                                text = if (tab.isIncognito) "Private" else if (active) "Active" else "Tap to open",
                                                fontSize = 11.sp,
                                                color = colorScheme.onSurfaceVariantSummary.copy(alpha = 0.75f),
                                            )
                                        }
                                    }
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
