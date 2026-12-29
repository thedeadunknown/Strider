package com.strider.browser.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.strider.browser.data.StriderDownloader
import com.strider.browser.model.BrowserUiState
import com.strider.browser.model.DownloadItem
import com.strider.browser.model.DownloadStatus
import androidx.compose.runtime.LaunchedEffect
import com.strider.browser.ui.components.NoticeCard
import com.strider.browser.ui.components.StriderGlassDialog
import com.strider.browser.ui.components.overScrollTopAppBar
import com.strider.browser.ui.components.rememberAppHaptics
import com.strider.browser.ui.components.rememberMiuixBlurBackdrop
import com.strider.browser.ui.components.striderCornerRadius
import com.strider.browser.ui.components.striderShape
import com.strider.browser.viewmodel.StriderViewModel
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
fun DownloadsScreen(
    state: BrowserUiState,
    viewModel: StriderViewModel,
    bottomPadding: Dp,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val haptics = rememberAppHaptics()
    val scrollBehavior = MiuixScrollBehavior()
    val backdrop = rememberMiuixBlurBackdrop(state.settings.blurEnabled)

    var addUrlDialogOpen by remember { mutableStateOf(false) }
    var locationDialogOpen by remember { mutableStateOf(false) }
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<DownloadItem?>(null) }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            runCatching { context.contentResolver.takePersistableUriPermission(uri, flags) }
            val label = StriderDownloader.formatTreeUriLabel(uri)
            viewModel.setDownloadFolder(uri.toString(), label)
        }
    }

    val folderLabel = state.settings.downloadFolderLabel.ifBlank { StriderDownloader.DEFAULT_FOLDER_LABEL }
    val hasCustomFolder = state.settings.downloadFolderUri.isNotBlank()

    val downloads = state.downloads
    val filteredDownloads = remember(downloads, searchOpen, searchQuery) {
        val q = searchQuery.trim()
        if (!searchOpen || q.isEmpty()) downloads
        else downloads.filter {
            it.fileName.contains(q, ignoreCase = true) || it.url.contains(q, ignoreCase = true)
        }
    }
    val activeCount = downloads.count { it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED }
    val completedCount = downloads.count { it.status == DownloadStatus.COMPLETED }

    Scaffold(
        topBar = {
            GlassTopAppBar(
                expandable = true,
                backdrop = backdrop,
                progressiveBlur = true,
                title = "Downloads",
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
                            contentDescription = if (searchOpen) "Close search" else "Search downloads",
                            tint = colorScheme.onBackground,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                    GlassIconButton(
                        onClick = {
                            haptics.tap()
                            addUrlDialogOpen = true
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "New download",
                            tint = colorScheme.onBackground,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    if (downloads.any { it.status != DownloadStatus.DOWNLOADING && it.status != DownloadStatus.QUEUED }) {
                        GlassIconButton(
                            onClick = {
                                haptics.confirm()
                                viewModel.clearFinishedDownloads()
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = "Clear finished",
                                tint = colorScheme.onBackground,
                                modifier = Modifier.size(21.dp),
                            )
                        }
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
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                state.notice?.let { notice ->
                    item {
                        NoticeCard(notice = notice, onDismiss = { viewModel.dismissNotice() })
                    }
                }

                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                haptics.tap()
                                locationDialogOpen = true
                            },
                        cornerRadius = striderCornerRadius(16.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(striderShape(10.dp))
                                    .background(colorScheme.primary.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FolderOpen,
                                    contentDescription = null,
                                    tint = colorScheme.primary,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Download location",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = colorScheme.onSurface,
                                )
                                Text(
                                    text = folderLabel,
                                    fontSize = 12.sp,
                                    color = colorScheme.onSurfaceVariantSummary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = "Change",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = colorScheme.primary,
                            )
                        }
                    }
                }

                if (searchOpen) {
                    item(key = "downloads_search_bar") {
                        StriderInputBox(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = "Search downloads...",
                            autoFocus = true,
                        )
                    }
                }

                if (filteredDownloads.isNotEmpty()) {
                    item {
                        Text(
                            text = buildString {
                                if (searchQuery.isNotBlank() && searchOpen) {
                                    append("${filteredDownloads.size} matching")
                                } else {
                                    if (activeCount > 0) append("$activeCount active")
                                    if (activeCount > 0 && completedCount > 0) append(" · ")
                                    if (completedCount > 0) append("$completedCount completed")
                                    if (activeCount == 0 && completedCount == 0) append("${downloads.size} items")
                                }
                                append(" · Saved to $folderLabel")
                            },
                            fontSize = 12.5.sp,
                            color = colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }

                    items(filteredDownloads, key = { it.id }) { item ->
                        DownloadRowCard(
                            item = item,
                            onOpen = {
                                haptics.tap()
                                viewModel.openDownload(item)
                            },
                            onPause = {
                                haptics.tick()
                                viewModel.pauseDownload(item.id)
                            },
                            onResume = {
                                haptics.tick()
                                viewModel.resumeDownload(item.id)
                            },
                            onCancel = {
                                haptics.tick()
                                viewModel.cancelDownload(item.id)
                            },
                            onShare = {
                                haptics.tap()
                                viewModel.shareDownload(item)
                            },
                            onDelete = {
                                haptics.tap()
                                deleteTarget = item
                            },
                        )
                    }
                } else {
                    item {
                        Card(modifier = Modifier.fillMaxWidth(), cornerRadius = striderCornerRadius(16.dp)) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 36.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .background(colorScheme.primary.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.FileDownload,
                                        contentDescription = null,
                                        tint = colorScheme.primary,
                                        modifier = Modifier.size(28.dp),
                                    )
                                }
                                Text(
                                    text = if (searchOpen && searchQuery.isNotBlank()) "No matching downloads" else "No downloads yet",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colorScheme.onSurface,
                                )
                                Text(
                                    text = if (searchOpen && searchQuery.isNotBlank()) {
                                        "Try a different file name or URL keyword."
                                    } else {
                                        "Files you download from sites or add with + appear here with pause and resume."
                                    },
                                    fontSize = 13.sp,
                                    color = colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    StriderGlassDialog(
        show = locationDialogOpen,
        title = "Download location",
        summary = "Currently saving to: $folderLabel",
        backdrop = backdrop,
        onDismissRequest = { locationDialogOpen = false },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TextButton(
                    text = "Cancel",
                    onClick = { locationDialogOpen = false },
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    text = "Choose folder",
                    onClick = {
                        locationDialogOpen = false
                        folderPickerLauncher.launch(null)
                    },
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    modifier = Modifier.weight(1f),
                )
            }
            if (hasCustomFolder) {
                TextButton(
                    text = "Reset to Downloads",
                    onClick = {
                        haptics.tick()
                        viewModel.resetDownloadFolder()
                        locationDialogOpen = false
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    var urlText by remember { mutableStateOf("") }
    LaunchedEffect(addUrlDialogOpen) { if (addUrlDialogOpen) urlText = "" }
    StriderGlassDialog(
        show = addUrlDialogOpen,
        title = "New download",
        backdrop = backdrop,
        onDismissRequest = { addUrlDialogOpen = false },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            StriderInputBox(
                value = urlText,
                onValueChange = { urlText = it },
                placeholder = "https://example.com/file.zip",
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TextButton(
                    text = "Cancel",
                    onClick = { addUrlDialogOpen = false },
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    text = "Download",
                    onClick = {
                        val trimmed = urlText.trim()
                        if (trimmed.isNotEmpty()) {
                            haptics.confirm()
                            viewModel.startDownloadFromUrl(trimmed)
                        }
                        addUrlDialogOpen = false
                    },
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }

    var lastDeleteTarget by remember { mutableStateOf<DownloadItem?>(null) }
    LaunchedEffect(deleteTarget) { if (deleteTarget != null) lastDeleteTarget = deleteTarget }
    StriderGlassDialog(
        show = deleteTarget != null,
        title = "Remove download?",
        summary = lastDeleteTarget?.fileName,
        backdrop = backdrop,
        onDismissRequest = { deleteTarget = null },
    ) {
        val target = lastDeleteTarget
        if (target != null) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TextButton(
                        text = "Cancel",
                        onClick = { deleteTarget = null },
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        text = "Remove item",
                        onClick = {
                            haptics.tick()
                            viewModel.deleteDownload(target.id, deleteFile = false)
                            deleteTarget = null
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (target.status == DownloadStatus.COMPLETED && target.uriString.isNotBlank()) {
                    TextButton(
                        text = "Delete file from device",
                        onClick = {
                            haptics.confirm()
                            viewModel.deleteDownload(target.id, deleteFile = true)
                            deleteTarget = null
                        },
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun DownloadRowCard(
    item: DownloadItem,
    onOpen: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    val isActive = item.status == DownloadStatus.DOWNLOADING || item.status == DownloadStatus.QUEUED
    val isCompleted = item.status == DownloadStatus.COMPLETED
    val isFailed = item.status == DownloadStatus.FAILED
    val progress = if (item.totalBytes > 0L) {
        (item.downloadedBytes.toFloat() / item.totalBytes.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    val iconTint = when {
        isFailed -> Color(0xFFE5484D)
        isCompleted -> colorScheme.primary
        else -> colorScheme.onSurface
    }

    val subtitle = when (item.status) {
        DownloadStatus.DOWNLOADING -> buildString {
            append(StriderDownloader.formatBytes(item.downloadedBytes))
            if (item.totalBytes > 0L) {
                append(" / ")
                append(StriderDownloader.formatBytes(item.totalBytes))
            }
            if (item.speedBytesPerSec > 0L) {
                append(" · ")
                append(StriderDownloader.formatSpeed(item.speedBytesPerSec))
            }
        }
        DownloadStatus.QUEUED -> "Starting…"
        DownloadStatus.PAUSED -> buildString {
            append("Paused · ")
            append(StriderDownloader.formatBytes(item.downloadedBytes))
            if (item.totalBytes > 0L) {
                append(" / ")
                append(StriderDownloader.formatBytes(item.totalBytes))
            }
        }
        DownloadStatus.COMPLETED -> StriderDownloader.formatBytes(
            if (item.totalBytes > 0L) item.totalBytes else item.downloadedBytes,
        )
        DownloadStatus.FAILED -> item.errorMessage.ifBlank { "Download failed" }
        DownloadStatus.CANCELLED -> "Cancelled"
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (isCompleted) Modifier.clickable(onClick = onOpen) else Modifier),
        cornerRadius = striderCornerRadius(16.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier.size(44.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(striderShape(12.dp))
                            .background(iconTint.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = iconForDownload(item.fileName, item.mimeType),
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                    if (isCompleted) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(17.dp)
                                .clip(CircleShape)
                                .background(colorScheme.surfaceContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Completed",
                                tint = Color(0xFF22C55E),
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.fileName,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        fontSize = 12.sp,
                        color = if (isFailed) Color(0xFFE5484D) else colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                when {
                    isActive -> {
                        IconButton(onClick = onPause, modifier = Modifier.size(36.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.Pause,
                                contentDescription = "Pause",
                                tint = colorScheme.onSurface,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        IconButton(onClick = onCancel, modifier = Modifier.size(36.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Cancel",
                                tint = colorScheme.onSurfaceVariantSummary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    item.status == DownloadStatus.PAUSED -> {
                        IconButton(onClick = onResume, modifier = Modifier.size(36.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Resume",
                                tint = colorScheme.primary,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete",
                                tint = colorScheme.onSurfaceVariantSummary,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }
                    item.status == DownloadStatus.FAILED || item.status == DownloadStatus.CANCELLED -> {
                        IconButton(onClick = onResume, modifier = Modifier.size(36.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Retry",
                                tint = colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete",
                                tint = colorScheme.onSurfaceVariantSummary,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }
                    isCompleted -> {
                        IconButton(onClick = onShare, modifier = Modifier.size(36.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = "Share",
                                tint = colorScheme.onSurfaceVariantSummary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete",
                                tint = colorScheme.onSurfaceVariantSummary,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }
                }
            }

            if (isActive || item.status == DownloadStatus.PAUSED) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(colorScheme.onSurface.copy(alpha = 0.12f)),
                ) {
                    val fraction = if (item.totalBytes > 0L) progress else if (isActive) 0.35f else 0f
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(fraction)
                            .clip(CircleShape)
                            .background(
                                if (item.status == DownloadStatus.PAUSED) {
                                    colorScheme.onSurfaceVariantSummary
                                } else {
                                    colorScheme.primary
                                },
                            ),
                    )
                }
            }
        }
    }
}

private fun iconForDownload(fileName: String, mimeType: String): ImageVector {
    val ext = fileName.substringAfterLast('.', "").lowercase()
    val mime = mimeType.lowercase()
    return when {
        ext == "apk" || mime.contains("android.package-archive") -> Icons.Rounded.Android
        mime.startsWith("image/") || ext in setOf("jpg", "jpeg", "png", "webp", "gif", "svg") -> Icons.Rounded.Image
        mime.startsWith("video/") || ext in setOf("mp4", "mkv", "webm", "mov", "avi") -> Icons.Rounded.VideoFile
        mime.startsWith("audio/") || ext in setOf("mp3", "wav", "m4a", "flac", "ogg", "aac") -> Icons.Rounded.AudioFile
        ext in setOf("zip", "rar", "7z", "tar", "gz", "xz") -> Icons.Rounded.FolderZip
        mime == "application/pdf" || ext in setOf("pdf", "doc", "docx", "txt", "md", "csv") -> Icons.Rounded.Description
        else -> Icons.Rounded.InsertDriveFile
    }
}
