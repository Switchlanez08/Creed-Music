package com.switchlanez08.lunarmusic

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.switchlanez08.lunarmusic.ui.theme.AppTheme
import kotlin.math.roundToInt

@Composable
internal fun CrossfadeScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val selectedMode = AppSettingsManager.crossfadeMode
    val manualSeconds = AppSettingsManager.crossfadeManualSeconds

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ScreenBg)
            .statusBarsPadding()
    ) {
        SettingsTopBar(
            title = "Crossfade",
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { AppSettingsManager.updateCrossfadeMode(context, CrossfadeMode.AUTOMATIC) }
                    .padding(start = 18.dp, end = 10.dp, top = 14.dp, bottom = 14.dp)
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = "Automatic",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Medium,
                        color = InkColor
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Set crossfade length automatically based on what's playing",
                        fontSize = 14.sp,
                        lineHeight = 18.sp,
                        color = SubInkColor
                    )
                }
                RadioButton(
                    selected = selectedMode == CrossfadeMode.AUTOMATIC,
                    onClick = { AppSettingsManager.updateCrossfadeMode(context, CrossfadeMode.AUTOMATIC) },
                    colors = RadioButtonDefaults.colors(
                        selectedColor = AccentBlue,
                        unselectedColor = AppTheme.colors.faintInk
                    )
                )
            }
            SettingsRowDivider()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { AppSettingsManager.updateCrossfadeMode(context, CrossfadeMode.MANUAL) }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 10.dp, top = 14.dp, bottom = 14.dp)
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = "Manual",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Medium,
                            color = InkColor
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        val manualSub = if (selectedMode == CrossfadeMode.MANUAL) {
                            if (manualSeconds == 1) "1 Second" else "$manualSeconds Seconds"
                        } else {
                            "Set the same crossfade length for all songs"
                        }
                        Text(
                            text = manualSub,
                            fontSize = 14.sp,
                            lineHeight = 18.sp,
                            color = SubInkColor
                        )
                    }
                    RadioButton(
                        selected = selectedMode == CrossfadeMode.MANUAL,
                        onClick = { AppSettingsManager.updateCrossfadeMode(context, CrossfadeMode.MANUAL) },
                        colors = RadioButtonDefaults.colors(
                            selectedColor = AccentBlue,
                            unselectedColor = AppTheme.colors.faintInk
                        )
                    )
                }
                AnimatedVisibility(
                    visible = selectedMode == CrossfadeMode.MANUAL,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 14.dp)
                    ) {
                        Text(
                            text = "1s",
                            fontSize = 13.sp,
                            color = SubInkColor
                        )
                        CrossfadeSlider(
                            value = manualSeconds,
                            onValueChange = { AppSettingsManager.updateCrossfadeManualSeconds(context, it) },
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "12s",
                            fontSize = 13.sp,
                            color = SubInkColor
                        )
                    }
                }
            }
            SettingsRowDivider()
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { AppSettingsManager.updateCrossfadeMode(context, CrossfadeMode.OFF) }
                    .padding(start = 18.dp, end = 10.dp, top = 14.dp, bottom = 14.dp)
            ) {
                Text(
                    text = "Off",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Medium,
                    color = InkColor,
                    modifier = Modifier.weight(1f)
                )
                RadioButton(
                    selected = selectedMode == CrossfadeMode.OFF,
                    onClick = { AppSettingsManager.updateCrossfadeMode(context, CrossfadeMode.OFF) },
                    colors = RadioButtonDefaults.colors(
                        selectedColor = AccentBlue,
                        unselectedColor = AppTheme.colors.faintInk
                    )
                )
            }
        }
    }
}

@Composable
private fun CrossfadeSlider(
    value: Int,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val thumbSizeDp = 18.dp
    val thumbSizePx = with(density) { thumbSizeDp.toPx() }
    var widthPx by remember { mutableIntStateOf(0) }

    val fraction = ((value - 1).coerceIn(0, 11)) / 11f
    val usableWidthPx = (widthPx - thumbSizePx).coerceAtLeast(1f)

    fun offsetToValue(xPx: Float): Int {
        val clamped = (xPx - thumbSizePx / 2f).coerceIn(0f, usableWidthPx)
        val pct = clamped / usableWidthPx
        return (1 + (pct * 11f).roundToInt()).coerceIn(1, 12)
    }

    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = modifier
            .height(28.dp)
            .onSizeChanged { widthPx = it.width }
            .pointerInput(widthPx) {
                detectTapGestures { offset ->
                    onValueChange(offsetToValue(offset.x))
                }
            }
            .pointerInput(widthPx) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    onValueChange(offsetToValue(change.position.x))
                }
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(CircleShape)
                .background(AppTheme.colors.pillFill)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .fillMaxHeight()
                    .background(AccentBlue)
            )
        }

        Box(
            modifier = Modifier
                .offset { IntOffset((fraction * usableWidthPx).roundToInt(), 0) }
                .size(thumbSizeDp)
                .clip(CircleShape)
                .background(AccentBlue)
        )
    }
}
