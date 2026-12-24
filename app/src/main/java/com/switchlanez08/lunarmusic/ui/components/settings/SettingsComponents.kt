package com.switchlanez08.lunarmusic

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.switchlanez08.lunarmusic.ui.theme.AppTheme
import java.util.Locale

internal val ScreenBg: Color
    @Composable get() = AppTheme.colors.background
internal val GroupCardBg: Color
    @Composable get() = AppTheme.colors.surfaceCard
internal val CardBorder: Color
    @Composable get() = AppTheme.colors.border
internal val InkColor: Color
    @Composable get() = AppTheme.colors.ink
internal val SubInkColor: Color
    @Composable get() = AppTheme.colors.softInk
internal val DividerInk: Color
    @Composable get() = AppTheme.colors.divider
internal val AccentBlue: Color
    @Composable get() = AppTheme.colors.accent
internal val AccentRed: Color
    @Composable get() = AppTheme.colors.accent

internal fun formatStorageSize(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format(Locale.getDefault(), "%.2f GB", gb)
        mb >= 0.1 -> String.format(Locale.getDefault(), "%.2f MB", mb)
        else -> String.format(Locale.getDefault(), "%.0f KB", kb.coerceAtLeast(1.0))
    }
}

@Composable
internal fun SettingsTopBar(
    title: String,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    hasTrailingAction: Boolean = false,
    titleHorizontalPaddingDp: Int = 0,
    trailingContent: @Composable RowScope.() -> Unit = {}
) {
    val hideBackButton = AppSettingsManager.hideBackAndEditButtons
    val hasHeaderButtons = !hideBackButton || hasTrailingAction
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = if (hasHeaderButtons) 10.dp else 16.dp)
    ) {
        if (!hideBackButton) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .size(38.dp)
            ) {
                PackableIcon(
                    iconKey = "nav_back",
                    contentDescription = "Back",
                    tint = InkColor,
                    fallbackVector = Icons.AutoMirrored.Filled.ArrowBack,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Text(
            text = title,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = InkColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.Center)
                .then(
                    if (titleHorizontalPaddingDp > 0) {
                        Modifier.padding(horizontal = titleHorizontalPaddingDp.dp)
                    } else {
                        Modifier
                    }
                )
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.align(Alignment.CenterEnd),
            content = trailingContent
        )
    }
}

@Composable
internal fun SettingsSection(
    header: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = header,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.4.sp,
            color = SubInkColor,
            modifier = Modifier.padding(start = 16.dp, bottom = 8.dp)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(GroupCardBg),
            content = content
        )
    }
}

@Composable
internal fun SettingsRowDivider() {
    HorizontalDivider(
        thickness = 0.7.dp,
        color = DividerInk,
        modifier = Modifier.padding(start = 18.dp)
    )
}

@Composable
internal fun SettingsNavRow(
    title: String,
    subtitle: String? = null,
    showChevron: Boolean = true,
    enabled: Boolean = true,
    onLockedClick: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled || onLockedClick != null) {
                if (enabled) onClick() else onLockedClick?.invoke()
            }
            .padding(horizontal = 18.dp, vertical = 15.dp)
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                fontSize = 17.sp,
                fontWeight = FontWeight.Medium,
                color = if (enabled) InkColor else AppTheme.colors.faintInk
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontSize = 14.sp,
                    lineHeight = 18.sp,
                    color = if (enabled) SubInkColor else AppTheme.colors.faintInk.copy(alpha = 0.75f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (showChevron) {
            PackableIcon(
                iconKey = "nav_chevron_right",
                contentDescription = null,
                tint = AppTheme.colors.faintInk,
                fallbackVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
internal fun SettingsToggleRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    enabled: Boolean = true,
    onLockedClick: (() -> Unit)? = null,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                enabled = enabled || onLockedClick != null,
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                if (enabled) onCheckedChange(!checked) else onLockedClick?.invoke()
            }
            .padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
            Text(
                text = title,
                fontSize = 17.sp,
                fontWeight = FontWeight.Medium,
                color = if (enabled) InkColor else AppTheme.colors.faintInk
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontSize = 14.sp,
                    lineHeight = 18.sp,
                    color = if (enabled) SubInkColor else AppTheme.colors.faintInk.copy(alpha = 0.75f)
                )
            }
        }
        Switch(
            checked = if (enabled) checked else false,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = AppTheme.colors.onAccent,
                checkedTrackColor = AccentBlue,
                uncheckedThumbColor = InkColor,
                uncheckedTrackColor = AppTheme.colors.pillFill,
                uncheckedBorderColor = Color.Transparent,
                disabledUncheckedThumbColor = AppTheme.colors.faintInk,
                disabledUncheckedTrackColor = AppTheme.colors.pillFill,
                disabledUncheckedBorderColor = Color.Transparent
            )
        )
    }
}

@Composable
internal fun LunarSquareCheckbox(checked: Boolean) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(22.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(if (checked) InkColor else Color.Transparent)
            .border(
                width = 1.5.dp,
                color = if (checked) InkColor else CardBorder,
                shape = RoundedCornerShape(5.dp)
            )
    ) {
        if (checked) {
            PackableIcon(
                iconKey = "action_check",
                contentDescription = null,
                tint = ScreenBg,
                fallbackVector = Icons.Filled.Check,
                modifier = Modifier.size(15.dp)
            )
        }
    }
}
