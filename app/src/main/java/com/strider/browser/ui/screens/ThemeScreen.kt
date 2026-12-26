package com.strider.browser.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material.icons.rounded.VerticalAlignBottom
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.runtime.Composable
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
import com.strider.browser.model.BrowserSettings
import com.strider.browser.model.KeyColorOptions
import com.strider.browser.model.ThemeMode
import com.strider.browser.model.ToolbarPosition
import com.strider.browser.ui.components.rememberAppHaptics
import com.strider.browser.ui.theme.LocalIsDarkTheme
import com.strider.browser.viewmodel.StriderViewModel
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import kotlin.math.roundToInt

/** Exact port of TrueColorOS ThemeScreen with Strider's toolbar placement toggles. */
@Composable
fun ThemeScreen(
    settings: BrowserSettings,
    viewModel: StriderViewModel,
    onBack: () -> Unit,
) {
    val scrollBehavior = MiuixScrollBehavior()
    val isDark = LocalIsDarkTheme.current
    val haptics = rememberAppHaptics()

    Scaffold(
        topBar = {
            TopAppBar(
                color = colorScheme.surface,
                title = "Theme",
                navigationIcon = {
                    IconButton(onClick = {
                        haptics.tap()
                        onBack()
                    }) {
                        val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
                        Icon(
                            modifier = Modifier.graphicsLayer { if (rtl) scaleX = -1f },
                            imageVector = MiuixIcons.Back,
                            contentDescription = "Back",
                            tint = colorScheme.onBackground,
                        )
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .scrollEndHaptic()
                .overScrollVertical()
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = PaddingValues(
                start = 12.dp,
                end = 12.dp,
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = 28.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Mini phone wireframe preview (exact TrueColorOS layout)
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val wireBorder = if (isDark) Color(0xFF3A3A3E) else Color(0xFFC8C8CE)
                    val heroColor = if (isDark) Color(0xFF142A42) else Color(0xFFE3F0FF)
                    Column(
                        modifier = Modifier
                            .width(126.dp)
                            .height(204.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(colorScheme.surface)
                            .border(1.5.dp, wireBorder, RoundedCornerShape(20.dp))
                            .padding(8.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Spacer(Modifier.height(4.dp))
                            if (settings.toolbarPosition == ToolbarPosition.TOP) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(16.dp)
                                        .clip(RoundedCornerShape(99.dp))
                                        .background(colorScheme.surfaceContainer)
                                        .border(1.dp, wireBorder, RoundedCornerShape(99.dp)),
                                )
                            } else {
                                Text(
                                    text = "Strider",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = colorScheme.onSurface,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(28.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(heroColor),
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(if (settings.toolbarPosition == ToolbarPosition.BOTTOM) 62.dp else 78.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(colorScheme.surfaceContainer),
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (settings.toolbarPosition == ToolbarPosition.BOTTOM) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(14.dp)
                                        .clip(RoundedCornerShape(99.dp))
                                        .background(colorScheme.surfaceContainer)
                                        .border(1.dp, wireBorder, RoundedCornerShape(99.dp)),
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(22.dp)
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(colorScheme.surfaceContainer)
                                    .border(1.dp, wireBorder, RoundedCornerShape(99.dp))
                                    .padding(horizontal = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                repeat(4) { idx ->
                                    Box(
                                        modifier = Modifier
                                            .size(9.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(
                                                if (idx == 0) colorScheme.primary
                                                else colorScheme.onSurface.copy(alpha = 0.7f),
                                            ),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Follow system | Light | Dark segmented control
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
                    ThemeMode.entries.forEach { mode ->
                        val active = settings.themeMode == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .background(if (active) segActive else Color.Transparent)
                                .clickable {
                                    haptics.tick()
                                    viewModel.setThemeMode(mode)
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = mode.label,
                                fontSize = 13.sp,
                                fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
                                color = if (active) colorScheme.onSurface else colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                }
            }

            // Monet card
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    SwitchPreference(
                        title = "Enable Monet",
                        startAction = {
                            Icon(
                                imageVector = Icons.Rounded.Wallpaper,
                                contentDescription = null,
                                modifier = Modifier.padding(end = 6.dp),
                                tint = colorScheme.onBackground,
                            )
                        },
                        checked = settings.monetEnabled,
                        onCheckedChange = {
                            haptics.tick()
                            viewModel.setMonetEnabled(it)
                        },
                    )
                    AnimatedVisibility(visible = settings.monetEnabled) {
                        val selectedIdx = KeyColorOptions.indexOfFirst { it.argb == settings.keyColor }.coerceAtLeast(0)
                        OverlayDropdownPreference(
                            title = "Key color",
                            items = KeyColorOptions.map { it.name },
                            startAction = {
                                Icon(
                                    imageVector = Icons.Rounded.Colorize,
                                    contentDescription = null,
                                    modifier = Modifier.padding(end = 6.dp),
                                    tint = colorScheme.onBackground,
                                )
                            },
                            selectedIndex = selectedIdx,
                            onSelectedIndexChange = { idx ->
                                haptics.tick()
                                KeyColorOptions.getOrNull(idx)?.let { viewModel.setKeyColor(it.argb) }
                            },
                        )
                    }
                }
            }

            // Blur / Liquid glass card (exact TrueColorOS layout)
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    SwitchPreference(
                        title = "Blur",
                        summary = "Enable blur effect for top and bottom bars.",
                        startAction = {
                            Icon(
                                imageVector = Icons.Rounded.BlurOn,
                                contentDescription = null,
                                modifier = Modifier.padding(end = 6.dp),
                                tint = colorScheme.onBackground,
                            )
                        },
                        checked = settings.blurEnabled,
                        onCheckedChange = {
                            haptics.tick()
                            viewModel.setBlurEnabled(it)
                        },
                    )
                    BlurIntensitySlider(
                        enabled = settings.blurEnabled,
                        value = settings.blurIntensity,
                        onChange = { viewModel.setBlurIntensity(it) },
                    )
                    SwitchPreference(
                        title = "Liquid glass",
                        summary = "Enable reflective liquid glass effect for the bottom bar.",
                        startAction = {
                            Icon(
                                imageVector = Icons.Rounded.WaterDrop,
                                contentDescription = null,
                                modifier = Modifier.padding(end = 6.dp),
                                tint = colorScheme.onBackground,
                            )
                        },
                        checked = settings.liquidGlassEnabled,
                        onCheckedChange = {
                            haptics.tick()
                            viewModel.setLiquidGlassEnabled(it)
                        },
                    )
                }
            }

            // Browser bar placement card
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    val posIdx = ToolbarPosition.entries.indexOf(settings.toolbarPosition).coerceAtLeast(0)
                    OverlayDropdownPreference(
                        title = "Address bar position",
                        summary = "Float the search pill at the bottom or top.",
                        items = ToolbarPosition.entries.map { it.label },
                        startAction = {
                            Icon(
                                imageVector = Icons.Rounded.VerticalAlignBottom,
                                contentDescription = null,
                                modifier = Modifier.padding(end = 6.dp),
                                tint = colorScheme.onBackground,
                            )
                        },
                        selectedIndex = posIdx,
                        onSelectedIndexChange = { idx ->
                            haptics.tick()
                            ToolbarPosition.entries.getOrNull(idx)?.let { viewModel.setToolbarPosition(it) }
                        },
                    )
                    SwitchPreference(
                        title = "Auto-hide bars on scroll",
                        summary = "Hide floating bars while reading long pages.",
                        startAction = {
                            Icon(
                                imageVector = Icons.Rounded.VisibilityOff,
                                contentDescription = null,
                                modifier = Modifier.padding(end = 6.dp),
                                tint = colorScheme.onBackground,
                            )
                        },
                        checked = settings.autoHideBars,
                        onCheckedChange = {
                            haptics.tick()
                            viewModel.setAutoHideBars(it)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun BlurIntensitySlider(
    enabled: Boolean,
    value: Int,
    onChange: (Int) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Blur intensity",
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = if (enabled) colorScheme.onSurface else colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = "$value dp",
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = if (enabled) colorScheme.primary else colorScheme.onSurfaceVariantSummary,
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = if (enabled) {
                "Radius used by the top bar and the floating bottom bar."
            } else {
                "Turn Blur on to use this."
            },
            fontSize = 12.sp,
            color = colorScheme.onSurfaceVariantSummary,
        )
        Slider(
            value.toFloat(),
            { onChange(it.roundToInt()) },
            Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            enabled,
            2f..20f,
            17,
        )
    }
}
