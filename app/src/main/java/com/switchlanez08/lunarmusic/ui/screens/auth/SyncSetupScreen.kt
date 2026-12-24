package com.switchlanez08.lunarmusic.ui.screens.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.switchlanez08.lunarmusic.AppSettingsManager
import com.switchlanez08.lunarmusic.LibrarySyncManager
import com.switchlanez08.lunarmusic.ui.theme.AppTheme
import kotlinx.coroutines.launch

@Composable
fun SyncSetupScreen(
    onSetupComplete: () -> Unit
) {
    val colors = AppTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var syncOnStartup by remember {
        mutableStateOf(AppSettingsManager.syncOnEveryStartup)
    }
    var persistentCache by remember {
        mutableStateOf(AppSettingsManager.persistentImageCache)
    }
    var includeArtistImages by remember {
        mutableStateOf(AppSettingsManager.syncArtistImages)
    }
    var includeMp4Covers by remember {
        mutableStateOf(AppSettingsManager.syncMp4Covers)
    }
    var isSyncing by remember { mutableStateOf(false) }

    Column(
        verticalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                text = "Library Sync Setup",
                fontSize = 32.sp,
                fontWeight = FontWeight(900),
                color = colors.ink,
                modifier = Modifier.padding(top = 12.dp)
            )
            Text(
                text = "Choose what media to cache on your device when syncing with Jellyfin. You can change these anytime in Settings.",
                fontSize = 15.sp,
                lineHeight = 21.sp,
                color = colors.softInk,
                modifier = Modifier.padding(top = 8.dp, bottom = 24.dp)
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.surfaceCard)
                    .border(1.dp, colors.border, RoundedCornerShape(16.dp))
            ) {
                SyncSetupToggleRow(
                    title = "Sync on Every Startup",
                    subtitle = "Automatically check for newly added or updated music every time you open the app.",
                    checked = syncOnStartup,
                    enabled = !isSyncing,
                    onCheckedChange = {
                        syncOnStartup = it
                        AppSettingsManager.updateSyncOnEveryStartup(context, it)
                    }
                )

                HorizontalDivider(
                    color = colors.divider,
                    thickness = 0.8.dp,
                    modifier = Modifier.padding(start = 18.dp)
                )

                SyncSetupToggleRow(
                    title = "Persistent Image Cache",
                    subtitle = "Keep synced album, playlist, and artist artwork stored on disk for offline browsing.",
                    checked = persistentCache,
                    enabled = !isSyncing,
                    onCheckedChange = {
                        persistentCache = it
                        AppSettingsManager.updatePersistentImageCache(context, it)
                    }
                )

                HorizontalDivider(
                    color = colors.divider,
                    thickness = 0.8.dp,
                    modifier = Modifier.padding(start = 18.dp)
                )

                SyncSetupToggleRow(
                    title = "Sync Artist Images",
                    subtitle = "Cache artist portraits and backdrop banners locally for offline browsing.",
                    checked = includeArtistImages,
                    enabled = !isSyncing && persistentCache,
                    onCheckedChange = {
                        includeArtistImages = it
                        AppSettingsManager.updateSyncArtistImages(context, it)
                    }
                )

                HorizontalDivider(
                    color = colors.divider,
                    thickness = 0.8.dp,
                    modifier = Modifier.padding(start = 18.dp)
                )

                SyncSetupToggleRow(
                    title = "Sync MP4 Animated Covers",
                    subtitle = "Pre-download animated motion cover videos during sync so they play offline (uses extra storage).",
                    checked = includeMp4Covers,
                    enabled = !isSyncing,
                    onCheckedChange = {
                        includeMp4Covers = it
                        AppSettingsManager.updateSyncMp4Covers(context, it)
                    }
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp)
        ) {
            Button(
                onClick = {
                    if (!isSyncing) {
                        isSyncing = true
                        scope.launch {
                            LibrarySyncManager.syncFullLibrary()
                            isSyncing = false
                            onSetupComplete()
                        }
                    }
                },
                enabled = !isSyncing,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accent,
                    contentColor = colors.onAccent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                if (isSyncing) {
                    CircularProgressIndicator(
                        color = colors.onAccent,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Syncing Library...",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 10.dp)
                    )
                } else {
                    Text(
                        text = "Sync & Continue",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (!isSyncing) {
                TextButton(
                    onClick = {
                        scope.launch {
                            LibrarySyncManager.syncSmartStartup()
                        }
                        onSetupComplete()
                    },
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    Text(
                        text = "Skip for now",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.softInk
                    )
                }
            }
        }
    }
}

@Composable
private fun SyncSetupToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = AppTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 18.dp, vertical = 16.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (enabled) colors.ink else colors.faintInk
            )
            Text(
                text = subtitle,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = if (enabled) colors.softInk else colors.faintInk,
                modifier = Modifier.padding(top = 3.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.onAccent,
                checkedTrackColor = colors.accent
            )
        )
    }
}
