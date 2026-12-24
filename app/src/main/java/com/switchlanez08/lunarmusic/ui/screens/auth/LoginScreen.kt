package com.switchlanez08.lunarmusic

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SecureTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalAutofillManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.switchlanez08.lunarmusic.ui.theme.AppTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.net.URL

private suspend fun verifyJellyfinServer(rawUrl: String): Result<Pair<String, String>> =
    withContext(Dispatchers.IO) {
        val trimmed = rawUrl.trim().removeSuffix("/")
        val normalizedUrl = if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "http://$trimmed"
        }

        runCatching {
            val conn = (URL("$normalizedUrl/System/Info/Public").openConnection() as HttpURLConnection).apply {
                connectTimeout = 6_000
                readTimeout = 6_000
                requestMethod = "GET"
                setRequestProperty("Accept", "application/json")
            }
            val code = conn.responseCode
            val body = if (code in 200..299) {
                conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } else {
                null
            }
            conn.disconnect()

            if (code !in 200..299 || body.isNullOrBlank()) {
                throw Exception("Server unreachable (HTTP $code)")
            }
            val serverName = JSONObject(body).optString("ServerName", "").ifBlank { "Jellyfin Server" }
            normalizedUrl to serverName
        }
    }

data class DiscoveredJellyfinServer(
    val id: String,
    val name: String,
    val address: String
)

private suspend fun discoverLocalJellyfinServers(timeoutMs: Int = 1800): List<DiscoveredJellyfinServer> =
    withContext(Dispatchers.IO) {
        val found = LinkedHashMap<String, DiscoveredJellyfinServer>()
        runCatching {
            DatagramSocket().use { socket ->
                socket.broadcast = true
                socket.soTimeout = 450

                val probe = "who is JellyfinServer?".toByteArray(Charsets.UTF_8)
                val packet = DatagramPacket(
                    probe,
                    probe.size,
                    InetAddress.getByName("255.255.255.255"),
                    7359
                )
                socket.send(packet)

                val deadline = System.currentTimeMillis() + timeoutMs
                val buf = ByteArray(2048)
                while (System.currentTimeMillis() < deadline) {
                    try {
                        val reply = DatagramPacket(buf, buf.size)
                        socket.receive(reply)
                        val jsonStr = String(reply.data, 0, reply.length, Charsets.UTF_8)
                        val obj = JSONObject(jsonStr)
                        val id = obj.optString("Id", reply.address.hostAddress ?: "")
                        val name = obj.optString("Name", "Jellyfin Server")
                        val rawAddr = obj.optString("Address", "")
                            .ifBlank { "http://${reply.address.hostAddress}:8096" }
                            .trimEnd('/')
                        if (rawAddr.isNotBlank()) {
                            found[id] = DiscoveredJellyfinServer(
                                id = id,
                                name = name,
                                address = rawAddr
                            )
                        }
                    } catch (_: SocketTimeoutException) {
                        // Keep listening until overall deadline expires
                    }
                }
            }
        }
        found.values.toList()
    }

@Composable
fun LoginScreen(
    onLoginSuccess: (serverUrl: String, username: String, password: String) -> Unit = { _, _, _ -> }
) {
    val colors = AppTheme.colors
    var step by remember { mutableIntStateOf(0) } // 0 = Connect to Server, 1 = Login
    var serverUrl by remember { mutableStateOf("http://") }
    var remoteServerUrl by remember { mutableStateOf("") }
    var activeLoginUrl by remember { mutableStateOf("") }
    var connectedServerName by remember { mutableStateOf("Jellyfin Server") }
    var username by remember { mutableStateOf("") }
    val passwordState = rememberTextFieldState()
    var passwordVisible by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }
    val context = LocalContext.current
    val autofillManager = LocalAutofillManager.current
    val scope = rememberCoroutineScope()
    var isLoading by remember { mutableStateOf(false) }

    var discoveredServers by remember { mutableStateOf<List<DiscoveredJellyfinServer>>(emptyList()) }
    var isScanning by remember { mutableStateOf(false) }

    BackHandler(enabled = step == 1 && !isLoading) {
        errorMessage = ""
        step = 0
    }

    fun scanForServers(autoFillFirst: Boolean = false) {
        if (isScanning) return
        isScanning = true
        scope.launch {
            val results = discoverLocalJellyfinServers()
            discoveredServers = results
            if (autoFillFirst && results.isNotEmpty() && serverUrl.trim() == "http://") {
                serverUrl = results.first().address
            }
            isScanning = false
        }
    }

    LaunchedEffect(Unit) {
        JellyfinManager.init(context)
        val savedUrl = JellyfinManager.getPrimaryServerUrl()
        val savedFallbackUrl = JellyfinManager.getFallbackServerUrl()
        if (savedUrl.isNotBlank()) {
            serverUrl = savedUrl
        }
        if (savedFallbackUrl.isNotBlank()) {
            remoteServerUrl = savedFallbackUrl
        }
        scanForServers(autoFillFirst = savedUrl.isBlank())
    }

    AnimatedContent(
        targetState = step,
        transitionSpec = {
            if (targetState > initialState) {
                (slideInHorizontally { it / 3 } + fadeIn()).togetherWith(slideOutHorizontally { -it / 3 } + fadeOut())
            } else {
                (slideInHorizontally { -it / 3 } + fadeIn()).togetherWith(slideOutHorizontally { it / 3 } + fadeOut())
            }
        },
        label = "login_steps",
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) { currentStep ->
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding()
                .padding(horizontal = 28.dp)
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_home_emblem),
                contentDescription = "App Logo",
                tint = colors.ink,
                modifier = Modifier.size(64.dp)
            )

            Spacer(modifier = Modifier.height(20.dp))

            if (currentStep == 0) {
                // ── STEP 1: CONNECT TO SERVER ──
                Text(
                    text = "Connect to Server",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.ink
                )

                Text(
                    text = "Choose a local server or enter your Jellyfin address",
                    fontSize = 15.sp,
                    color = colors.softInk,
                    modifier = Modifier.padding(top = 6.dp, bottom = 22.dp)
                )

                // Local Server Auto-Scan Bar
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                ) {
                    Text(
                        text = when {
                            isScanning -> "Scanning local network…"
                            discoveredServers.isNotEmpty() -> "Local Servers Found"
                            else -> "No local servers found"
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.softInk
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(enabled = !isScanning) { scanForServers(autoFillFirst = false) }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        if (isScanning) {
                            CircularProgressIndicator(
                                color = colors.ink,
                                strokeWidth = 1.8.dp,
                                modifier = Modifier.size(13.dp)
                            )
                        } else {
                            com.switchlanez08.lunarmusic.PackableIcon(
                                iconKey = "action_refresh",
                                contentDescription = "Scan for servers",
                                tint = colors.ink,
                                fallbackVector = Icons.Filled.Refresh,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Scan",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.ink
                        )
                    }
                }

                if (discoveredServers.isNotEmpty()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(bottom = 12.dp)
                    ) {
                        discoveredServers.forEach { server ->
                            val selected = serverUrl.trim().removeSuffix("/") == server.address
                            Column(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) colors.accent else colors.surfaceCard)
                                    .border(
                                        width = 1.dp,
                                        color = if (selected) colors.accent else colors.border,
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .clickable {
                                        serverUrl = server.address
                                        connectedServerName = server.name
                                        errorMessage = ""
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = server.name,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) colors.onAccent else colors.ink
                                )
                                Text(
                                    text = server.address,
                                    fontSize = 11.sp,
                                    color = if (selected) colors.onAccent.copy(alpha = 0.8f) else colors.softInk
                                )
                            }
                        }
                    }
                }

                TextField(
                    value = serverUrl,
                    onValueChange = {
                        serverUrl = it
                        errorMessage = ""
                    },
                    label = { Text("Server Address") },
                    placeholder = { Text("http://192.168.1.100:8096", color = colors.softInk) },
                    leadingIcon = {
                        com.switchlanez08.lunarmusic.PackableIcon(iconKey = "auth_server", contentDescription = "Server", tint = colors.softInk, fallbackVector = Icons.Filled.Dns)
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Next
                    ),
                    shape = RoundedCornerShape(14.dp),
                    colors = TextFieldDefaults.colors(
                        focusedTextColor = colors.ink,
                        unfocusedTextColor = colors.ink,
                        cursorColor = colors.ink,
                        focusedContainerColor = colors.surfaceCard,
                        unfocusedContainerColor = colors.surfaceCard,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        focusedLabelColor = colors.ink,
                        unfocusedLabelColor = colors.softInk
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                TextField(
                    value = remoteServerUrl,
                    onValueChange = {
                        remoteServerUrl = it
                        errorMessage = ""
                    },
                    label = { Text("Remote Access URL (Optional)") },
                    placeholder = { Text("https://example.com", color = colors.softInk) },
                    leadingIcon = {
                        com.switchlanez08.lunarmusic.PackableIcon(iconKey = "auth_server", contentDescription = "Remote Server", tint = colors.softInk, fallbackVector = Icons.Filled.Dns)
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Done
                    ),
                    shape = RoundedCornerShape(14.dp),
                    colors = TextFieldDefaults.colors(
                        focusedTextColor = colors.ink,
                        unfocusedTextColor = colors.ink,
                        cursorColor = colors.ink,
                        focusedContainerColor = colors.surfaceCard,
                        unfocusedContainerColor = colors.surfaceCard,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        focusedLabelColor = colors.ink,
                        unfocusedLabelColor = colors.softInk
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                if (errorMessage.isNotEmpty()) {
                    Text(
                        text = errorMessage,
                        fontSize = 13.sp,
                        color = colors.ink,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(top = 10.dp)
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    enabled = !isLoading,
                    onClick = {
                        val cleanPrimary = serverUrl.trim().removeSuffix("/")
                        val cleanRemote = remoteServerUrl.trim().removeSuffix("/")
                        val hasPrimary = cleanPrimary.isNotBlank() &&
                                !cleanPrimary.equals("http://", true) &&
                                !cleanPrimary.equals("https://", true)
                        val hasRemote = cleanRemote.isNotBlank() &&
                                !cleanRemote.equals("http://", true) &&
                                !cleanRemote.equals("https://", true)

                        if (!hasPrimary && !hasRemote) {
                            errorMessage = "Please enter your Jellyfin server URL."
                        } else {
                            isLoading = true
                            errorMessage = ""
                            scope.launch {
                                val primaryResult = if (hasPrimary) verifyJellyfinServer(cleanPrimary) else null
                                val remoteResult = if (primaryResult?.isSuccess != true && hasRemote) {
                                    verifyJellyfinServer(cleanRemote)
                                } else null

                                isLoading = false

                                when {
                                    primaryResult?.isSuccess == true -> {
                                        val (normalizedPrimary, resolvedName) = primaryResult.getOrThrow()
                                        serverUrl = normalizedPrimary
                                        activeLoginUrl = normalizedPrimary
                                        connectedServerName = resolvedName
                                        JellyfinManager.setFallbackServerUrl(if (hasRemote) cleanRemote else "")
                                        errorMessage = ""
                                        step = 1
                                    }
                                    remoteResult?.isSuccess == true -> {
                                        val (normalizedRemote, resolvedName) = remoteResult.getOrThrow()
                                        remoteServerUrl = normalizedRemote
                                        activeLoginUrl = normalizedRemote
                                        connectedServerName = resolvedName
                                        if (!hasPrimary) {
                                            serverUrl = normalizedRemote
                                            JellyfinManager.setFallbackServerUrl("")
                                        } else {
                                            JellyfinManager.setFallbackServerUrl(normalizedRemote)
                                        }
                                        errorMessage = ""
                                        step = 1
                                    }
                                    else -> {
                                        val err = remoteResult?.exceptionOrNull() ?: primaryResult?.exceptionOrNull()
                                        errorMessage = err?.localizedMessage ?: "Could not reach Jellyfin server."
                                    }
                                }
                            }
                        }
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = colors.onAccent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            color = colors.onAccent,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(24.dp)
                        )
                    } else {
                        Text(
                            text = "Connect",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            } else {
                // ── STEP 2: SIGN IN ──
                Text(
                    text = "Sign In",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.ink
                )

                Text(
                    text = "Sign in to stream your Music library",
                    fontSize = 15.sp,
                    color = colors.softInk,
                    modifier = Modifier.padding(top = 6.dp, bottom = 22.dp)
                )

                TextField(
                    value = username,
                    onValueChange = {
                        username = it
                        errorMessage = ""
                    },
                    label = { Text("Username") },
                    leadingIcon = {
                        com.switchlanez08.lunarmusic.PackableIcon(iconKey = "nav_account", contentDescription = "Username", tint = colors.softInk, fallbackVector = Icons.Filled.Person)
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Next
                    ),
                    shape = RoundedCornerShape(14.dp),
                    colors = TextFieldDefaults.colors(
                        focusedTextColor = colors.ink,
                        unfocusedTextColor = colors.ink,
                        cursorColor = colors.ink,
                        focusedContainerColor = colors.surfaceCard,
                        unfocusedContainerColor = colors.surfaceCard,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        focusedLabelColor = colors.ink,
                        unfocusedLabelColor = colors.softInk
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics {
                            contentType = ContentType.Username
                        }
                )

                Spacer(modifier = Modifier.height(12.dp))

                SecureTextField(
                    state = passwordState,
                    label = { Text("Password") },
                    leadingIcon = {
                        com.switchlanez08.lunarmusic.PackableIcon(iconKey = "auth_lock", contentDescription = "Password", tint = colors.softInk, fallbackVector = Icons.Filled.Lock)
                    },
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            com.switchlanez08.lunarmusic.PackableIcon(
                                iconKey = if (passwordVisible) "auth_visibility" else "auth_visibility_off",
                                contentDescription = "Toggle password visibility",
                                tint = colors.softInk,
                                fallbackVector = if (passwordVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff
                            )
                        }
                    },
                    textObfuscationMode = if (passwordVisible) {
                        TextObfuscationMode.Visible
                    } else {
                        TextObfuscationMode.RevealLastTyped
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    shape = RoundedCornerShape(14.dp),
                    colors = TextFieldDefaults.colors(
                        focusedTextColor = colors.ink,
                        unfocusedTextColor = colors.ink,
                        cursorColor = colors.ink,
                        focusedContainerColor = colors.surfaceCard,
                        unfocusedContainerColor = colors.surfaceCard,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        focusedLabelColor = colors.ink,
                        unfocusedLabelColor = colors.softInk
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics {
                            contentType = ContentType.Password
                        }
                )

                if (errorMessage.isNotEmpty()) {
                    Text(
                        text = errorMessage,
                        fontSize = 13.sp,
                        color = colors.ink,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(top = 10.dp)
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    enabled = !isLoading,
                    onClick = {
                        val cleanUrl = activeLoginUrl.ifBlank { serverUrl }.trim().removeSuffix("/")
                        if (username.isBlank()) {
                            errorMessage = "Please enter your username."
                        } else {
                            isLoading = true
                            errorMessage = ""
                            scope.launch {
                                val result = JellyfinManager.login(cleanUrl, username.trim(), passwordState.text.toString())
                                isLoading = false
                                result.onSuccess {
                                    autofillManager?.commit()
                                    onLoginSuccess(cleanUrl, username.trim(), passwordState.text.toString())
                                }.onFailure { err ->
                                    errorMessage = err.localizedMessage ?: "Sign in failed. Check your credentials."
                                }
                            }
                        }
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = colors.onAccent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            color = colors.onAccent,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(24.dp)
                        )
                    } else {
                        Text(
                            text = "Sign In",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
@Preview(showBackground = true)
@Composable
fun LoginScreenPreview() {
    LoginScreen()
}