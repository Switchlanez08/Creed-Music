package com.switchlanez08.lunarmusic

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.switchlanez08.lunarmusic.ui.theme.AppTheme
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
internal fun ThemeSubScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val selectedTheme = AppSettingsManager.themeMode
    val selectedPackPkg = CustomIconPackManager.selectedPackageName

    LaunchedEffect(Unit) {
        CustomIconPackManager.init(context)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ScreenBg)
            .statusBarsPadding()
    ) {
        SettingsTopBar(
            title = "Theme",
            onBackClick = onBackClick,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 170.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item(key = "theme_appearance") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    SettingsSection(header = "APPEARANCE") {
                        ThemeMode.entries.forEachIndexed { index, mode ->
                            if (index > 0) SettingsRowDivider()
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { AppSettingsManager.updateThemeMode(context, mode) }
                                    .padding(start = 18.dp, end = 10.dp, top = 14.dp, bottom = 14.dp)
                            ) {
                                Text(
                                    text = mode.title,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = InkColor,
                                    modifier = Modifier.weight(1f)
                                )
                                RadioButton(
                                    selected = selectedTheme == mode,
                                    onClick = { AppSettingsManager.updateThemeMode(context, mode) },
                                    colors = RadioButtonDefaults.colors(
                                        selectedColor = AccentBlue,
                                        unselectedColor = AppTheme.colors.faintInk
                                    )
                                )
                            }
                        }
                    }
                    Text(
                        text = "Choose Light or Dark, or follow the System Appearance.",
                        fontSize = 13.sp,
                        color = SubInkColor,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }

            item(key = "theme_icon_pack") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    SettingsSection(header = "ICON PACK") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { CustomIconPackManager.selectPack(null) }
                                .padding(start = 18.dp, end = 10.dp, top = 14.dp, bottom = 14.dp)
                        ) {
                            Text(
                                text = "Default",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Medium,
                                color = InkColor,
                                modifier = Modifier.weight(1f)
                            )
                            RadioButton(
                                selected = selectedPackPkg == null,
                                onClick = { CustomIconPackManager.selectPack(null) },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = AccentBlue,
                                    unselectedColor = AppTheme.colors.faintInk
                                )
                            )
                        }

                        CustomIconPackManager.installedPacks.forEach { pack ->
                            SettingsRowDivider()
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { CustomIconPackManager.selectPack(pack.packageName) }
                                    .padding(start = 18.dp, end = 10.dp, top = 14.dp, bottom = 14.dp)
                            ) {
                                Text(
                                    text = pack.label,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = InkColor,
                                    modifier = Modifier.weight(1f)
                                )
                                RadioButton(
                                    selected = selectedPackPkg == pack.packageName,
                                    onClick = { CustomIconPackManager.selectPack(pack.packageName) },
                                    colors = RadioButtonDefaults.colors(
                                        selectedColor = AccentBlue,
                                        unselectedColor = AppTheme.colors.faintInk
                                    )
                                )
                            }
                        }
                    }
                    Text(
                        text = if (CustomIconPackManager.installedPacks.isEmpty()) {
                            "Install any compatible Lunar Music icon pack APK on your device to customize app icons."
                        } else {
                            "Select an installed icon pack to replace default navigation, playback, and audio badge icons."
                        },
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        color = SubInkColor,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun MotionSubScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ScreenBg)
            .statusBarsPadding()
    ) {
        SettingsTopBar(
            title = "Motion",
            onBackClick = onBackClick,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(GroupCardBg)
        ) {
            SettingsToggleRow(
                title = "Animated Art",
                subtitle = "Playlist, album, artist pages and other artwork will automatically play.",
                checked = AppSettingsManager.animatedArtEnabled,
                onCheckedChange = { AppSettingsManager.updateAnimatedArtEnabled(context, it) }
            )
            SettingsRowDivider()
            SettingsToggleRow(
                title = "Reduce Now Playing Motion",
                subtitle = "Slow down the animated backdrop in Now Playing.",
                checked = AppSettingsManager.reduceNowPlayingMotion,
                onCheckedChange = { AppSettingsManager.updateReduceNowPlayingMotion(context, it) }
            )
        }
    }
}

@Composable
internal fun InterfaceSubScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp + statusTop, bottom = 170.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
        modifier = Modifier
            .fillMaxSize()
            .background(ScreenBg)
    ) {
        item(key = "interface_header") {
            SettingsTopBar(
                title = "Interface",
                onBackClick = onBackClick
            )
        }
        item(key = "interface_mini_player") {
                SettingsSection(header = "MINI PLAYER") {
                    SettingsToggleRow(
                        title = "Swipe to Skip Tracks",
                        subtitle = "Swipe left or right on the mini player to change tracks.",
                        checked = AppSettingsManager.miniPlayerSwipeEnabled,
                        onCheckedChange = { AppSettingsManager.updateMiniPlayerSwipeEnabled(context, it) }
                    )
                    SettingsRowDivider()
                    SettingsToggleRow(
                        title = "Hide Next Button",
                        subtitle = "Remove the skip next button from the mini player.",
                        checked = AppSettingsManager.miniPlayerHideNextButton,
                        onCheckedChange = { AppSettingsManager.updateMiniPlayerHideNextButton(context, it) }
                    )
                    SettingsRowDivider()
                    SettingsToggleRow(
                        title = "Hide Previous Button",
                        subtitle = "Remove the previous track button from the mini player.",
                        checked = AppSettingsManager.miniPlayerHidePreviousButton,
                        onCheckedChange = { AppSettingsManager.updateMiniPlayerHidePreviousButton(context, it) }
                    )
                }
            }
            item(key = "interface_nav_bar") {
                val orderedTabs = AppSettingsManager.navTabOrder
                val haptics = LocalHapticFeedback.current
                val scope = rememberCoroutineScope()
                val density = LocalDensity.current
                val dividerHeightPx = with(density) { 0.7.dp.toPx() }
                var rowHeightPx by remember { mutableFloatStateOf(with(density) { 58.dp.toPx() }) }
                val slotPitchPx = rowHeightPx + dividerHeightPx
                var draggedTab by remember { mutableStateOf<MainNavTab?>(null) }
                var draggedFromIndex by remember { mutableIntStateOf(-1) }
                var targetIndex by remember { mutableIntStateOf(-1) }
                val dragOffsetY = remember { Animatable(0f) }

                Column(modifier = Modifier.fillMaxWidth()) {
                    SettingsSection(header = "NAVIGATION BAR") {
                        orderedTabs.forEachIndexed { index, tab ->
                            key(tab) {
                                if (index > 0) SettingsRowDivider()
                                val isVisible = AppSettingsManager.isNavTabVisible(tab)
                                val isDragging = draggedTab == tab

                                val shiftSlots = when {
                                    draggedTab == null || isDragging -> 0
                                    draggedFromIndex < targetIndex && index in (draggedFromIndex + 1)..targetIndex -> -1
                                    draggedFromIndex > targetIndex && index in targetIndex until draggedFromIndex -> 1
                                    else -> 0
                                }

                                val animatedShiftY by animateFloatAsState(
                                    targetValue = if (draggedTab != null) shiftSlots * slotPitchPx else 0f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMedium
                                    ),
                                    label = "nav_tab_shift"
                                )

                                val animatedElevationScale by animateFloatAsState(
                                    targetValue = if (isDragging) 1.02f else 1f,
                                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                    label = "nav_tab_scale"
                                )

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .onSizeChanged { size ->
                                            if (size.height > 0) {
                                                rowHeightPx = size.height.toFloat()
                                            }
                                        }
                                        .zIndex(if (isDragging) 2f else 0f)
                                        .graphicsLayer {
                                            translationY = when {
                                                isDragging -> dragOffsetY.value
                                                draggedTab != null -> animatedShiftY
                                                else -> 0f
                                            }
                                            scaleX = animatedElevationScale
                                            scaleY = animatedElevationScale
                                        }
                                        .padding(start = 14.dp, end = 16.dp, top = 10.dp, bottom = 10.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(36.dp)
                                            .pointerInput(tab) {
                                                detectVerticalDragGestures(
                                                    onDragStart = {
                                                        val startIdx = AppSettingsManager.navTabOrder.indexOf(tab)
                                                        if (startIdx != -1) {
                                                            scope.launch { dragOffsetY.snapTo(0f) }
                                                            draggedFromIndex = startIdx
                                                            targetIndex = startIdx
                                                            draggedTab = tab
                                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        }
                                                    },
                                                    onVerticalDrag = { change, dragAmount ->
                                                        change.consume()
                                                        if (draggedTab == tab) {
                                                            val maxDown = (AppSettingsManager.navTabOrder.lastIndex - draggedFromIndex) * slotPitchPx
                                                            val maxUp = -draggedFromIndex * slotPitchPx
                                                            val nextY = (dragOffsetY.value + dragAmount).coerceIn(maxUp, maxDown)
                                                            scope.launch { dragOffsetY.snapTo(nextY) }

                                                            val deltaSlots = (nextY / slotPitchPx).roundToInt()
                                                            val nextTarget = (draggedFromIndex + deltaSlots)
                                                                .coerceIn(0, AppSettingsManager.navTabOrder.lastIndex)
                                                            if (nextTarget != targetIndex) {
                                                                targetIndex = nextTarget
                                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            }
                                                        }
                                                    },
                                                    onDragEnd = {
                                                        val from = draggedFromIndex
                                                        val to = targetIndex
                                                        val currentDragY = dragOffsetY.value
                                                        val residualOffset = currentDragY - ((to - from) * slotPitchPx)
                                                        if (from != -1 && to != -1 && from != to) {
                                                            AppSettingsManager.moveNavTab(context, from, to)
                                                        }
                                                        draggedFromIndex = -1
                                                        targetIndex = -1
                                                        scope.launch {
                                                            dragOffsetY.snapTo(residualOffset)
                                                            dragOffsetY.animateTo(
                                                                targetValue = 0f,
                                                                animationSpec = spring(
                                                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                                                    stiffness = Spring.StiffnessMedium
                                                                )
                                                            )
                                                            draggedTab = null
                                                        }
                                                    },
                                                    onDragCancel = {
                                                        draggedFromIndex = -1
                                                        targetIndex = -1
                                                        scope.launch {
                                                            dragOffsetY.animateTo(0f)
                                                            draggedTab = null
                                                        }
                                                    }
                                                )
                                            }
                                    ) {
                                        PackableIcon(
                                            iconKey = "action_drag",
                                            contentDescription = "Reorder ${tab.label}",
                                            tint = if (isDragging) InkColor else SubInkColor,
                                            fallbackVector = Icons.Filled.DragHandle,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = tab.label,
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = if (isVisible) InkColor else AppTheme.colors.faintInk,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Switch(
                                        checked = isVisible,
                                        enabled = tab.canHide,
                                        onCheckedChange = { AppSettingsManager.setNavTabVisible(context, tab, it) },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = AppTheme.colors.onAccent,
                                            checkedTrackColor = AccentBlue,
                                            uncheckedThumbColor = InkColor,
                                            uncheckedTrackColor = AppTheme.colors.pillFill,
                                            uncheckedBorderColor = Color.Transparent,
                                            disabledCheckedThumbColor = AppTheme.colors.onAccent,
                                            disabledCheckedTrackColor = AppTheme.colors.faintInk,
                                            disabledUncheckedThumbColor = AppTheme.colors.faintInk,
                                            disabledUncheckedTrackColor = AppTheme.colors.pillFill,
                                            disabledUncheckedBorderColor = Color.Transparent
                                        )
                                    )
                                }
                            }
                        }
                        SettingsRowDivider()
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { AppSettingsManager.resetNavTabs(context) }
                                .padding(horizontal = 18.dp, vertical = 14.dp)
                        ) {
                            Text(
                                text = "Reset Navigation Bar",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium,
                                color = AccentBlue
                            )
                        }
                    }
                    Text(
                        text = "Drag handles to reorder or toggle switches to show and hide tabs. Home is always visible.",
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        color = SubInkColor,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }
            item(key = "interface_header_controls") {
                SettingsSection(header = "HEADER & CONTROLS") {
                    SettingsToggleRow(
                        title = "Hide Back & Edit Buttons",
                        subtitle = "Hide top back buttons across screens and the edit button on playlists.",
                        checked = AppSettingsManager.hideBackAndEditButtons,
                        onCheckedChange = {
                            AppSettingsManager.updateHideBackAndEditButtons(context, it)
                        }
                    )
                    SettingsRowDivider()
                    SettingsToggleRow(
                        title = "Disable Landscape Mode",
                        subtitle = "Lock the app interface to portrait orientation.",
                        checked = AppSettingsManager.disableLandscapeMode,
                        onCheckedChange = {
                            AppSettingsManager.updateDisableLandscapeMode(context, it)
                        }
                    )
                    SettingsRowDivider()
                    SettingsToggleRow(
                        title = "Hide Status Bar",
                        subtitle = "Hide clock, battery, and network icons at the top of the screen.",
                        checked = AppSettingsManager.hideStatusBar,
                        onCheckedChange = {
                            AppSettingsManager.updateHideStatusBar(context, it)
                        }
                    )
                    SettingsRowDivider()
                    SettingsToggleRow(
                        title = "Camera Cutout Padding",
                        subtitle = "Add top padding so headers clear the front camera punch-hole.",
                        checked = AppSettingsManager.cameraCutoutPadding,
                        enabled = AppSettingsManager.hideStatusBar,
                        onCheckedChange = {
                            AppSettingsManager.updateCameraCutoutPadding(context, it)
                        }
                    )
                }
            }
    }
}
