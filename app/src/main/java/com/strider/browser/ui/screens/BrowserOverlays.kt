package com.strider.browser.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.FindInPage
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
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

@Composable
fun BrowserMenuDialog(
    state: BrowserUiState,
    viewModel: StriderViewModel,
    onDismiss: () -> Unit,
    onOpenScripts: () -> Unit,
) {
    val ctx = LocalContext.current
    val haptics = rememberAppHaptics()
    val tab = state.activeTab
    val bookmarked = viewModel.isBookmarked(tab.url)
    val host = AdBlocker.normalizeHost(tab.host)
    val hostAllowed = host.isNotEmpty() && state.settings.allowlistedHosts.contains(host)

    WindowDialog(
        show = true,
        title = if (tab.isStartPage) "Strider" else tab.host,
        summary = if (tab.isStartPage) "Quick actions" else "${tab.blockedCount} blocked on this tab",
        onDismissRequest = onDismiss,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MenuTile(
                    icon = Icons.Rounded.Add,
                    label = "New tab",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        haptics.tap()
                        viewModel.newTab(incognito = false)
                        onDismiss()
                    },
                )
                MenuTile(
                    icon = Icons.Rounded.DarkMode,
                    label = "Private",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        haptics.tap()
                        viewModel.newTab(incognito = true)
                        onDismiss()
                    },
                )
                MenuTile(
                    icon = Icons.Rounded.Home,
                    label = "Home",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        haptics.tap()
                        viewModel.goHome()
                        onDismiss()
                    },
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MenuTile(
                    icon = if (bookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                    label = if (bookmarked) "Saved" else "Bookmark",
                    active = bookmarked,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        haptics.confirm()
                        viewModel.toggleCurrentBookmark()
                        onDismiss()
                    },
                )
                MenuTile(
                    icon = Icons.Rounded.DesktopWindows,
                    label = "Desktop",
                    active = tab.desktopMode,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        haptics.tick()
                        viewModel.toggleDesktopMode()
                        onDismiss()
                    },
                )
                MenuTile(
                    icon = Icons.Rounded.FindInPage,
                    label = "Find",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        haptics.tap()
                        viewModel.openFind()
                    },
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MenuTile(
                    icon = Icons.Rounded.Shield,
                    label = if (hostAllowed) "Shield off" else "Shield on",
                    active = !hostAllowed && state.settings.adBlockEnabled,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        haptics.confirm()
                        viewModel.toggleAllowlistForCurrentHost()
                        onDismiss()
                    },
                )
                MenuTile(
                    icon = Icons.Rounded.Code,
                    label = "Scripts",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        haptics.tap()
                        onDismiss()
                        onOpenScripts()
                    },
                )
                MenuTile(
                    icon = Icons.Rounded.Refresh,
                    label = "Reload",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        haptics.tap()
                        viewModel.reloadOrStop()
                        onDismiss()
                    },
                )
            }
            if (!tab.isStartPage) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MenuTile(
                        icon = Icons.Rounded.ContentCopy,
                        label = "Copy URL",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("URL", tab.url))
                            viewModel.showNotice("URL copied")
                            onDismiss()
                        },
                    )
                    MenuTile(
                        icon = Icons.Rounded.Share,
                        label = "Share",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, tab.url)
                                putExtra(Intent.EXTRA_SUBJECT, tab.title)
                            }
                            ctx.startActivity(Intent.createChooser(intent, "Share page"))
                            onDismiss()
                        },
                    )
                    MenuTile(
                        icon = Icons.Rounded.DarkMode,
                        label = "Site dark",
                        active = state.settings.forceDarkWeb,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            haptics.tick()
                            viewModel.setForceDarkWeb(!state.settings.forceDarkWeb)
                            onDismiss()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun MenuTile(
    icon: ImageVector,
    label: String,
    active: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val bg = if (active) colorScheme.primary.copy(alpha = 0.18f) else colorScheme.surface
    val tint = if (active) colorScheme.primary else colorScheme.onSurface
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(5.dp))
        Text(
            text = label,
            fontSize = 11.5.sp,
            fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
