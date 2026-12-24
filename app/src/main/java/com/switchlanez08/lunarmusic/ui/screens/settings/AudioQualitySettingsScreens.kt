package com.switchlanez08.lunarmusic

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.switchlanez08.lunarmusic.ui.theme.AppTheme

@Composable
internal fun AudioQualityScreen(
    onBackClick: () -> Unit,
    onOpenMobileStreaming: () -> Unit,
    onOpenWifiStreaming: () -> Unit,
    onOpenDownloadQuality: () -> Unit
) {
    val context = LocalContext.current
    val losslessOn = AppSettingsManager.losslessEnabled

    fun displayTierLabel(tier: AudioQualityTier): String {
        return if (!losslessOn && (tier == AudioQualityTier.LOSSLESS || tier == AudioQualityTier.HI_RES_LOSSLESS)) {
            AudioQualityTier.HIGH_QUALITY.title
        } else {
            tier.title
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ScreenBg)
            .statusBarsPadding()
    ) {
        SettingsTopBar(
            title = "Audio Quality",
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
                title = "Lossless Audio",
                subtitle = "Lossless files preserve every detail of the original audio. Turning this on will consume significantly more data.",
                checked = losslessOn,
                onCheckedChange = { AppSettingsManager.updateLosslessEnabled(context, it) }
            )
            SettingsRowDivider()
            SettingsNavRow(
                title = "Mobile Data Streaming",
                subtitle = displayTierLabel(AppSettingsManager.mobileDataQuality),
                showChevron = false,
                onClick = onOpenMobileStreaming
            )
            SettingsRowDivider()
            SettingsNavRow(
                title = "Wi-Fi Streaming",
                subtitle = displayTierLabel(AppSettingsManager.wifiStreamingQuality),
                showChevron = false,
                onClick = onOpenWifiStreaming
            )
            SettingsRowDivider()
            SettingsNavRow(
                title = "Downloads",
                subtitle = displayTierLabel(AppSettingsManager.downloadQuality),
                showChevron = false,
                onClick = onOpenDownloadQuality
            )
        }
    }
}

@Composable
internal fun QualityPickerSubScreen(
    title: String,
    options: List<AudioQualityTier>,
    selectedOption: AudioQualityTier,
    isDownloadPicker: Boolean,
    warnOnMobileData: Boolean,
    onSelect: (AudioQualityTier) -> Unit,
    onBackClick: () -> Unit
) {
    val context = LocalContext.current
    var pendingDataWarningTier by remember { mutableStateOf<AudioQualityTier?>(null) }
    var pendingDacWarningTier by remember { mutableStateOf<AudioQualityTier?>(null) }
    var showAboutLosslessDialog by remember { mutableStateOf(false) }

    fun handleTierTap(tier: AudioQualityTier) {
        if (tier == selectedOption) return
        if ((tier == AudioQualityTier.LOSSLESS || tier == AudioQualityTier.HI_RES_LOSSLESS) &&
            !AppSettingsManager.losslessEnabled
        ) {
            AppSettingsManager.updateLosslessEnabled(context, true)
        }
        val needsDataWarning = warnOnMobileData &&
                (tier == AudioQualityTier.LOSSLESS || tier == AudioQualityTier.HI_RES_LOSSLESS)
        if (needsDataWarning) {
            pendingDataWarningTier = tier
        } else if (tier == AudioQualityTier.HI_RES_LOSSLESS) {
            pendingDacWarningTier = tier
        } else {
            onSelect(tier)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ScreenBg)
            .statusBarsPadding()
    ) {
        SettingsTopBar(
            title = title,
            onBackClick = onBackClick,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 170.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(GroupCardBg)
                ) {
                    options.forEachIndexed { index, option ->
                        if (index > 0) SettingsRowDivider()
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { handleTierTap(option) }
                                .padding(start = 18.dp, end = 10.dp, top = 14.dp, bottom = 14.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(
                                    text = option.title,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = InkColor
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = option.subtitle,
                                    fontSize = 14.sp,
                                    color = SubInkColor
                                )
                            }
                            RadioButton(
                                selected = selectedOption == option,
                                onClick = { handleTierTap(option) },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = AccentBlue,
                                    unselectedColor = AppTheme.colors.faintInk
                                )
                            )
                        }
                    }
                }
            }
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    if (isDownloadPicker) {
                        Text(
                            text = "Lossless files will use significantly more space on your device.",
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            color = SubInkColor
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "10 GB of space could store approximately:\n" +
                                    "- 3,000 songs at High Quality\n" +
                                    "- 1,000 songs with Lossless\n" +
                                    "- 200 songs with Hi-Res Lossless",
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = SubInkColor
                        )
                    } else {
                        Text(
                            text = "Lossless streaming will consume significantly more data.",
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            color = SubInkColor
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        val estimates = buildString {
                            append("A 3-minute song will be approximately:\n")
                            if (AudioQualityTier.HIGH_EFFICIENCY in options) {
                                append("- 1.5 MB with High Efficiency\n")
                            }
                            append("- 6 MB with High Quality at 256 kbps\n")
                            append("- 36 MB with Lossless at 24-bit/48 kHz\n")
                            append("- 145 MB with Hi-Res Lossless at 24-bit/192 kHz")
                        }
                        Text(
                            text = estimates,
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = SubInkColor
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Support varies and depends on song availability, network conditions, and connected speaker or headphone capability.",
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            color = SubInkColor
                        )
                    }
                }
            }
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(GroupCardBg)
                        .clickable { showAboutLosslessDialog = true }
                        .padding(horizontal = 18.dp, vertical = 16.dp)
                ) {
                    Text(
                        text = "About Lossless Audio",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Medium,
                        color = InkColor,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "↗",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = AccentBlue
                    )
                }
            }
        }
    }

    val dataTier = pendingDataWarningTier
    if (dataTier != null) {
        val isHiRes = dataTier == AudioQualityTier.HI_RES_LOSSLESS
        val dialogTitle = when {
            isDownloadPicker -> "Confirm Hi-Res Downloads"
            isHiRes -> "Confirm Hi-Res Lossless Streaming"
            else -> "Confirm Lossless Streaming"
        }
        val dialogBody = when {
            isDownloadPicker ->
                "Mobile Data Downloads are turned on. Hi-Res Lossless files are very large and will consume significantly more data. It's not recommended to download Hi-Res Lossless using a mobile data connection."
            isHiRes ->
                "Hi-Res Lossless streaming will consume significantly more data than High Quality and is not recommended for mobile data connections."
            else ->
                "Lossless streaming will consume significantly more data than High Quality and is not recommended for mobile data connections."
        }
        val confirmText = when {
            isDownloadPicker -> "Turn on Hi-Res Downloads"
            isHiRes -> "Stream Hi-Res Lossless"
            else -> "Stream Lossless"
        }
        AlertDialog(
            onDismissRequest = { pendingDataWarningTier = null },
            containerColor = GroupCardBg,
            shape = RoundedCornerShape(22.dp),
            title = {
                Text(
                    text = dialogTitle,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = InkColor
                )
            },
            text = {
                Text(
                    text = dialogBody,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = SubInkColor
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDataWarningTier = null
                        if (isHiRes && !isDownloadPicker) {
                            pendingDacWarningTier = dataTier
                        } else {
                            onSelect(dataTier)
                        }
                    }
                ) {
                    Text(confirmText, color = AccentBlue, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDataWarningTier = null }) {
                    Text("Cancel", color = AccentBlue, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }

    val dacTier = pendingDacWarningTier
    if (dacTier != null) {
        AlertDialog(
            onDismissRequest = { pendingDacWarningTier = null },
            containerColor = GroupCardBg,
            shape = RoundedCornerShape(22.dp),
            title = {
                Text(
                    text = "External Hardware Suggested",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = InkColor
                )
            },
            text = {
                Text(
                    text = "To play content in Hi-Res Lossless at full resolution, you will need an external digital-to-analog converter.",
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = SubInkColor
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDacWarningTier = null
                        onSelect(dacTier)
                    }
                ) {
                    Text("OK", color = AccentBlue, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDacWarningTier = null }) {
                    Text("Cancel", color = AccentBlue, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }

    if (showAboutLosslessDialog) {
        AlertDialog(
            onDismissRequest = { showAboutLosslessDialog = false },
            containerColor = GroupCardBg,
            shape = RoundedCornerShape(22.dp),
            title = {
                Text("About Lossless Audio", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = InkColor)
            },
            text = {
                Text(
                    text = "Lossless audio streams the original uncompressed/lossless files (such as FLAC or ALAC) directly from your Jellyfin server without transcoding. High Quality and High Efficiency transcode audio to AAC to save bandwidth.",
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = SubInkColor
                )
            },
            confirmButton = {
                TextButton(onClick = { showAboutLosslessDialog = false }) {
                    Text("OK", color = AccentBlue, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }
}
