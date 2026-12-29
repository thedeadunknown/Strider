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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteOutline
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
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.strider.browser.model.ScriptType
import com.strider.browser.model.UserScript
import androidx.compose.runtime.LaunchedEffect
import com.strider.browser.ui.components.StriderGlassDialog
import com.strider.browser.ui.components.overScrollTopAppBar
import com.strider.browser.ui.components.rememberAppHaptics
import com.strider.browser.ui.components.rememberMiuixBlurBackdrop
import com.strider.browser.ui.components.striderCornerRadius
import com.strider.browser.ui.components.striderShape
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
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
fun ScriptsScreen(
    scripts: List<UserScript>,
    viewModel: StriderViewModel,
    onBack: () -> Unit,
) {
    val haptics = rememberAppHaptics()
    val scrollBehavior = MiuixScrollBehavior()
    val backdrop = rememberMiuixBlurBackdrop(viewModel.uiState.settings.blurEnabled)
    var editing by remember { mutableStateOf<UserScript?>(null) }
    var dialogOpen by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            GlassTopAppBar(
                expandable = true,
                backdrop = backdrop,
                progressiveBlur = true,
                title = "Scripts & CSS",
                navigationIcon = {
                    GlassIconButton(onClick = {
                        haptics.tap()
                        onBack()
                    }) {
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
                    GlassIconButton(onClick = {
                        haptics.tap()
                        editing = null
                        dialogOpen = true
                    }) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Add script",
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
                .navigationBarsPadding()
                .scrollEndHaptic()
                .overScrollTopAppBar(scrollBehavior)
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = PaddingValues(
                start = 12.dp,
                end = 12.dp,
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = 28.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (scripts.isEmpty()) {
                item {
                    Card(modifier = Modifier.fillMaxWidth(), cornerRadius = striderCornerRadius(16.dp)) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Code,
                                contentDescription = null,
                                tint = colorScheme.onSurfaceVariantSummary.copy(alpha = 0.6f),
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "No custom CSS or JS yet",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                color = colorScheme.onSurface,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Tap + to inject custom styles or userscripts on any site (use * for all sites).",
                                fontSize = 12.5.sp,
                                color = colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                }
            } else {
                scripts.forEach { script ->
                    item(key = script.id) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = striderCornerRadius(16.dp),
                            onClick = {
                                haptics.tap()
                                editing = script
                                dialogOpen = true
                            },
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(modifier = Modifier.weight(1f)) {
                                    SwitchPreference(
                                        title = script.name,
                                        summary = "${script.type.label} · ${script.hostPattern}",
                                        checked = script.enabled,
                                        onCheckedChange = {
                                            haptics.tick()
                                            viewModel.toggleScript(script.id, it)
                                        },
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        haptics.confirm()
                                        viewModel.deleteScript(script.id)
                                    },
                                    modifier = Modifier.padding(end = 6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete",
                                        tint = colorScheme.onSurfaceVariantSummary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }

    ScriptEditorDialog(
        show = dialogOpen,
        initial = editing,
        backdrop = backdrop,
        onDismiss = { dialogOpen = false },
        onSave = {
            haptics.confirm()
            viewModel.saveScript(it)
            dialogOpen = false
        },
    )
}

@Composable
private fun ScriptEditorDialog(
    show: Boolean,
    initial: UserScript?,
    backdrop: LayerBackdrop?,
    onDismiss: () -> Unit,
    onSave: (UserScript) -> Unit,
) {
    val isDark = LocalIsDarkTheme.current
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var host by remember { mutableStateOf(initial?.hostPattern ?: "*") }
    var type by remember { mutableStateOf(initial?.type ?: ScriptType.CSS) }
    var code by remember { mutableStateOf(initial?.code ?: "") }
    LaunchedEffect(show, initial?.id) {
        if (show) {
            name = initial?.name ?: ""
            host = initial?.hostPattern ?: "*"
            type = initial?.type ?: ScriptType.CSS
            code = initial?.code ?: ""
        }
    }

    StriderGlassDialog(
        show = show,
        title = if (initial == null) "New script" else "Edit script",
        summary = "Matches subdomains too. Use * to run everywhere.",
        backdrop = backdrop,
        onDismissRequest = onDismiss,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val segBorder = if (isDark) Color(0xFF2B2B2E) else Color(0xFFE0E0E5)
            val segActive = if (isDark) Color(0xFF262629) else Color(0xFFFFFFFF)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
                    .clip(striderShape(10.dp))
                    .border(1.dp, segBorder, striderShape(10.dp)),
            ) {
                ScriptType.entries.forEach { entry ->
                    val active = type == entry
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .background(if (active) segActive else Color.Transparent)
                            .clickable { type = entry },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = entry.label,
                            fontSize = 13.sp,
                            fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
                            color = if (active) colorScheme.onSurface else colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
            }
            StriderInputBox(value = name, onValueChange = { name = it }, placeholder = "Name")
            StriderInputBox(value = host, onValueChange = { host = it }, placeholder = "Host pattern (e.g. * or reddit.com)")
            StriderInputBox(
                value = code,
                onValueChange = { code = it },
                placeholder = if (type == ScriptType.CSS) "body { font-size: 16px; }" else "console.log('Strider');",
                singleLine = false,
                minHeight = 110.dp,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TextButton(text = "Cancel", onClick = onDismiss, modifier = Modifier.weight(1f))
                TextButton(
                    text = "Save",
                    onClick = {
                        if (code.isNotBlank()) {
                            onSave(
                                (initial ?: UserScript(name = "", type = type, code = "")).copy(
                                    name = name.ifBlank { "${type.label} snippet" },
                                    type = type,
                                    hostPattern = host.ifBlank { "*" },
                                    code = code,
                                ),
                            )
                        }
                    },
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
