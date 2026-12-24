package com.switchlanez08.lunarmusic

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import com.switchlanez08.lunarmusic.ui.theme.AppTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jellyfin.sdk.api.client.extensions.get
import org.jellyfin.sdk.model.api.UserDto

@Composable
fun AccountScreen(
    onBackClick: () -> Unit,
    onLoggedOut: () -> Unit = {}
) {
    val colors = AppTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember {
        context.applicationContext.getSharedPreferences("account_profile_prefs", Context.MODE_PRIVATE)
    }

    var displayName by remember {
        mutableStateOf(prefs.getString("custom_display_name", null) ?: "Jellyfin User")
    }
    var jellyfinUsername by remember {
        mutableStateOf(prefs.getString("cached_jf_username", null) ?: "")
    }
    val serverUrl = remember {
        JellyfinManager.api?.baseUrl ?: "Connected Server"
    }
    var fallbackUrl by remember { mutableStateOf(JellyfinManager.getFallbackServerUrl()) }
    var showFallbackDialog by remember { mutableStateOf(false) }
    var fallbackDraft by remember { mutableStateOf("") }

    var showEditNameDialog by remember { mutableStateOf(false) }
    var editedNameDraft by remember { mutableStateOf("") }
    var showAppsDialog by remember { mutableStateOf(false) }
    var showSignOutDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val currentApi = JellyfinManager.api ?: return@LaunchedEffect
        val uid = JellyfinManager.userId ?: return@LaunchedEffect
        withContext(Dispatchers.IO) {
            runCatching {
                val userDto = currentApi.get<UserDto>(pathTemplate = "/Users/$uid").content
                val realName = userDto.name?.takeIf { it.isNotBlank() }
                if (realName != null) {
                    jellyfinUsername = realName
                    prefs.edit { putString("cached_jf_username", realName) }
                    if (prefs.getString("custom_display_name", null) == null) {
                        displayName = realName
                    }
                }
            }
        }
    }

    val initials = remember(displayName) {
        val parts = displayName.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        when {
            parts.size >= 2 -> "${parts[0].first().uppercaseChar()}${parts[1].first().uppercaseChar()}"
            parts.size == 1 -> parts[0].take(2).uppercase()
            else -> "JF"
        }
    }

    BackHandler(onBack = onBackClick)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
    ) {
        // Top Bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceCard)
            ) {
                com.switchlanez08.lunarmusic.PackableIcon(
                    iconKey = "nav_back",
                    contentDescription = "Back",
                    tint = colors.ink,
                    fallbackVector = Icons.AutoMirrored.Filled.ArrowBack,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = "Account",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = colors.ink,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 170.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // ── 1. Profile Header Card ──
            item(key = "account_profile_card") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.surfaceCard)
                        .padding(horizontal = 18.dp, vertical = 16.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(colors.ink)
                    ) {
                        Text(
                            text = initials,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.background
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Text(
                        text = displayName,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 12.dp)
                    )
                    Text(
                        text = "Edit",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.ink,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                editedNameDraft = displayName
                                showEditNameDialog = true
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }
            }

            // ── 2. Apps with Access & Sign Out Card ──
            item(key = "account_actions_card") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.surfaceCard)
                ) {
                    // Apps with Access
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showAppsDialog = true }
                            .padding(horizontal = 18.dp, vertical = 15.dp)
                    ) {
                        Text(
                            text = "Apps with Access",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.ink
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "One server connected",
                            fontSize = 14.sp,
                            color = colors.softInk
                        )
                    }

                    HorizontalDivider(
                        thickness = 0.7.dp,
                        color = colors.divider,
                        modifier = Modifier.padding(start = 18.dp)
                    )

                    // Secondary Fallback URL
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                fallbackDraft = fallbackUrl
                                showFallbackDialog = true
                            }
                            .padding(horizontal = 18.dp, vertical = 15.dp)
                    ) {
                        Text(
                            text = "Secondary Fallback URL",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.ink
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = fallbackUrl.ifBlank { "Not configured" },
                            fontSize = 14.sp,
                            color = colors.softInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    HorizontalDivider(
                        thickness = 0.7.dp,
                        color = colors.divider,
                        modifier = Modifier.padding(start = 18.dp)
                    )
// Sign Out
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showSignOutDialog = true }
                            .padding(horizontal = 18.dp, vertical = 15.dp)
                    ) {
                        Text(
                            text = "Sign Out",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.ink
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        val accountSubtitle = if (jellyfinUsername.isNotBlank()) {
                            "$jellyfinUsername • $serverUrl"
                        } else {
                            serverUrl
                        }
                        Text(
                            text = accountSubtitle,
                            fontSize = 14.sp,
                            color = colors.softInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
// Edit Display Name Dialog
    if (showEditNameDialog) {
        AlertDialog(
            onDismissRequest = { showEditNameDialog = false },
            containerColor = colors.surfaceCard,
            shape = RoundedCornerShape(22.dp),
            title = {
                Text(
                    text = "Edit Name",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.ink
                )
            },
            text = {
                OutlinedTextField(
                    value = editedNameDraft,
                    onValueChange = { editedNameDraft = it },
                    singleLine = true,
                    label = { Text("Display Name") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = colors.ink,
                        unfocusedTextColor = colors.ink,
                        focusedBorderColor = colors.ink,
                        unfocusedBorderColor = colors.border,
                        focusedLabelColor = colors.ink,
                        unfocusedLabelColor = colors.softInk,
                        cursorColor = colors.ink
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = editedNameDraft.trim()
                        if (trimmed.isNotEmpty()) {
                            displayName = trimmed
                            prefs.edit { putString("custom_display_name", trimmed) }
                        }
                        showEditNameDialog = false
                    }
                ) {
                    Text("Save", color = colors.ink, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditNameDialog = false }) {
                    Text("Cancel", color = colors.ink, fontWeight = FontWeight.Medium)
                }
            }
        )
    }
// Apps / Server Connection Info Dialog
    if (showAppsDialog) {
        AlertDialog(
            onDismissRequest = { showAppsDialog = false },
            containerColor = colors.surfaceCard,
            shape = RoundedCornerShape(22.dp),
            title = {
                Text(
                    text = "Apps with Access",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.ink
                )
            },
            text = {
                Text(
                    text = "Connected to Jellyfin Server:\n$serverUrl",
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = colors.softInk
                )
            },
            confirmButton = {
                TextButton(onClick = { showAppsDialog = false }) {
                    Text("OK", color = colors.ink, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }
// Sign Out Confirmation Dialog
    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            containerColor = colors.surfaceCard,
            shape = RoundedCornerShape(22.dp),
            title = {
                Text(
                    text = "Are you sure you want to sign out?",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.ink
                )
            },
            text = {
                Text(
                    text = "Downloaded music will be removed from this device.",
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = colors.softInk
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSignOutDialog = false
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                DownloadManager.deleteDownloads(DownloadManager.getDownloadedTrackIds())
                                JellyfinManager.logout()
                            }
                            Toast.makeText(context, "Signed out", Toast.LENGTH_SHORT).show()
                            onLoggedOut()
                        }
                    }
                ) {
                    Text("Sign Out", color = colors.ink, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }) {
                    Text("Cancel", color = colors.ink, fontWeight = FontWeight.Medium)
                }
            }
        )
    }
    if (showFallbackDialog) {
        AlertDialog(
            onDismissRequest = { showFallbackDialog = false },
            containerColor = colors.surfaceCard,
            shape = RoundedCornerShape(22.dp),
            title = {
                Text(
                    text = "Secondary Fallback URL",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.ink
                )
            },
            text = {
                OutlinedTextField(
                    value = fallbackDraft,
                    onValueChange = { fallbackDraft = it },
                    singleLine = true,
                    placeholder = { Text("https://example.com") },
                    label = { Text("Fallback Server Address") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = colors.ink,
                        unfocusedTextColor = colors.ink,
                        focusedBorderColor = colors.ink,
                        unfocusedBorderColor = colors.border,
                        focusedLabelColor = colors.ink,
                        unfocusedLabelColor = colors.softInk,
                        cursorColor = colors.ink
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        JellyfinManager.setFallbackServerUrl(fallbackDraft)
                        fallbackUrl = JellyfinManager.getFallbackServerUrl()
                        showFallbackDialog = false
                    }
                ) {
                    Text("Save", color = colors.ink, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showFallbackDialog = false }) {
                    Text("Cancel", color = colors.ink, fontWeight = FontWeight.Medium)
                }
            }
        )
    }
}
