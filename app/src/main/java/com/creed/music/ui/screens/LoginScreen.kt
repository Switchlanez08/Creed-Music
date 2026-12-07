package com.creed.music

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalAutofillManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.creed.music.ui.theme.AppTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException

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
    var serverUrl by remember { mutableStateOf("http://") }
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
        if (savedUrl.isNotBlank()) {
            serverUrl = savedUrl
        }
        scanForServers(autoFillFirst = savedUrl.isBlank())
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .imePadding()
            .padding(horizontal = 28.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(76.dp)
                .shadow(elevation = 12.dp, shape = RoundedCornerShape(20.dp))
                .clip(RoundedCornerShape(20.dp))
                .background(colors.accent)
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_home_emblem),
                contentDescription = "App Logo",
                tint = colors.onAccent,
                modifier = Modifier.size(46.dp)
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = "Connect to Server",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = colors.ink
        )

        Text(
            text = "Sign in to stream your lossless library",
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
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Scan for servers",
                        tint = colors.ink,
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
                Icon(Icons.Filled.Dns, contentDescription = "Server", tint = colors.softInk)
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
            value = username,
            onValueChange = {
                username = it
                errorMessage = ""
            },
            label = { Text("Username") },
            leadingIcon = {
                Icon(Icons.Filled.Person, contentDescription = "Username", tint = colors.softInk)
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
                Icon(Icons.Filled.Lock, contentDescription = "Password", tint = colors.softInk)
            },
            trailingIcon = {
                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                    Icon(
                        imageVector = if (passwordVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                        contentDescription = "Toggle password visibility",
                        tint = colors.softInk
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
                val cleanUrl = serverUrl.trim().removeSuffix("/")
                if (cleanUrl.length <= 7 || username.isBlank()) {
                    errorMessage = "Please enter your Jellyfin server URL and username."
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
                            errorMessage = err.localizedMessage ?: "Could not connect to server."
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
    }
}
@Preview(showBackground = true)
@Composable
fun LoginScreenPreview() {
    LoginScreen()
}