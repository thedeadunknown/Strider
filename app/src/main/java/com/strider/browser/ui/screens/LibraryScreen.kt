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
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.History
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.strider.browser.ui.theme.LocalIsDarkTheme
import com.strider.browser.viewmodel.StriderViewModel
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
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
import top.yukonga.miuix.kmp.window.WindowDialog

@Composable
fun LibraryScreen(
    state: BrowserUiState,
    viewModel: StriderViewModel,
    bottomPadding: Dp,
    onOpenUrl: (String) -> Unit,
) {
    val haptics = rememberAppHaptics()
    val isDark = LocalIsDarkTheme.current
    val scrollBehavior = MiuixScrollBehavior()
    val surfaceColor = colorScheme.surface
    val contentBackdrop = rememberLayerBackdrop {
        drawRect(surfaceColor)
        drawContent()
    }
    val barColor = if (state.settings.blurEnabled) Color.Transparent else surfaceColor

    var section by remember { mutableIntStateOf(0) } // 0 = Bookmarks, 1 = History
    var query by remember { mutableStateOf("") }
    var addBookmarkOpen by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            BlurredTopBarContainer(contentBackdrop, state.settings.blurEnabled, state.settings.blurIntensity) {
                TopAppBar(
                    color = barColor,
                    title = "Library",
                    actions = {
                        if (section == 0) {
                            IconButton(onClick = {
                                haptics.tap()
                                addBookmarkOpen = true
                            }) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Add bookmark",
                                    tint = colorScheme.onBackground,
                                )
                            }
                        } else if (state.history.isNotEmpty()) {
                            IconButton(onClick = {
                                haptics.confirm()
                                viewModel.clearHistory()
                            }) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteSweep,
                                    contentDescription = "Clear history",
                                    tint = colorScheme.onBackground,
                                )
                            }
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // TrueColorOS-style segmented control
            item {
                val segBorder = if (isDark) Color(0xFF2B2B2E) else Color(0xFFE0E0E5)
                val segActive = if (isDark) Color(0xFF262629) else Color(0xFFFFFFFF)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, segBorder, RoundedCornerShape(14.dp)),
                ) {
                    listOf("Bookmarks (${state.bookmarks.size})", "History (${state.history.size})").forEachIndexed { idx, label ->
                        val active = section == idx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .background(if (active) segActive else Color.Transparent)
                                .clickable {
                                    haptics.tick()
                                    section = idx
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                fontSize = 13.sp,
                                fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
                                color = if (active) colorScheme.onSurface else colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Box(modifier = Modifier.padding(10.dp)) {
                        StriderInputBox(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = if (section == 0) "Filter bookmarks…" else "Filter history…",
                        )
                    }
                }
            }

            if (section == 0) {
                val items = state.bookmarks.filter {
                    query.isBlank() || it.title.contains(query, true) || it.url.contains(query, true)
                }
                if (items.isEmpty()) {
                    item {
                        EmptyLibraryCard(
                            icon = Icons.Rounded.Bookmark,
                            title = if (query.isBlank()) "No bookmarks yet" else "No matching bookmarks",
                            summary = "Tap + or use the page menu to save sites here.",
                        )
                    }
                } else {
                    item {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column {
                                items.forEach { b ->
                                    LibraryRow(
                                        title = b.title,
                                        subtitle = b.url,
                                        icon = Icons.Rounded.Bookmark,
                                        onClick = {
                                            haptics.tap()
                                            onOpenUrl(b.url)
                                        },
                                        onDelete = {
                                            haptics.tick()
                                            viewModel.removeBookmark(b.id)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                val items = state.history.filter {
                    query.isBlank() || it.title.contains(query, true) || it.url.contains(query, true)
                }
                if (items.isEmpty()) {
                    item {
                        EmptyLibraryCard(
                            icon = Icons.Rounded.History,
                            title = if (query.isBlank()) "No history yet" else "No matching history",
                            summary = "Visited pages appear here (never private tabs).",
                        )
                    }
                } else {
                    item {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column {
                                items.forEach { h ->
                                    LibraryRow(
                                        title = h.title,
                                        subtitle = h.url,
                                        icon = Icons.Rounded.History,
                                        onClick = {
                                            haptics.tap()
                                            onOpenUrl(h.url)
                                        },
                                        onDelete = {
                                            haptics.tick()
                                            viewModel.removeHistoryItem(h.id)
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

    if (addBookmarkOpen) {
        var title by remember { mutableStateOf(state.activeTab.title.takeUnless { state.activeTab.isStartPage } ?: "") }
        var url by remember { mutableStateOf(state.activeTab.url) }
        WindowDialog(
            show = true,
            title = "Add bookmark",
            summary = "Save a page to your library.",
            onDismissRequest = { addBookmarkOpen = false },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                StriderInputBox(value = title, onValueChange = { title = it }, placeholder = "Title")
                StriderInputBox(value = url, onValueChange = { url = it }, placeholder = "https://example.com")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TextButton(text = "Cancel", onClick = { addBookmarkOpen = false }, modifier = Modifier.weight(1f))
                    TextButton(
                        text = "Save",
                        onClick = {
                            if (url.isNotBlank()) {
                                haptics.confirm()
                                viewModel.addBookmark(title, url)
                                addBookmarkOpen = false
                            }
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
private fun LibraryRow(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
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
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                fontSize = 12.5.sp,
                color = colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onDelete) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Remove",
                tint = colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun EmptyLibraryCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    summary: String,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colorScheme.onSurfaceVariantSummary.copy(alpha = 0.6f),
                modifier = Modifier.size(32.dp),
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = colorScheme.onSurface,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = summary,
                fontSize = 12.5.sp,
                color = colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}
