package com.creed.music

import android.graphics.Color
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.Coil
import coil.ImageLoader
import coil.decode.ImageDecoderDecoder
import com.creed.music.ui.screens.MainScreen
import com.creed.music.ui.theme.AppTheme
import com.creed.music.ui.theme.MyApplicationTheme
import kotlinx.coroutines.delay

private object NoIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode {
        return object : Modifier.Node(), DrawModifierNode {
            override fun ContentDrawScope.draw() {
                drawContent()
            }
        }
    }

    override fun equals(other: Any?): Boolean = other === this
    override fun hashCode(): Int = System.identityHashCode(this)
}

class MainActivity : ComponentActivity() {
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (PcCastManager.isConnected) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_VOLUME_UP -> {
                    if (event.action == KeyEvent.ACTION_DOWN) {
                        PcCastManager.stepVolume(+0.10f)
                    }
                    return true
                }
                KeyEvent.KEYCODE_VOLUME_DOWN -> {
                    if (event.action == KeyEvent.ACTION_DOWN) {
                        PcCastManager.stepVolume(-0.10f)
                    }
                    return true
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                lightScrim = Color.TRANSPARENT,
                darkScrim = Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.auto(
                lightScrim = Color.TRANSPARENT,
                darkScrim = Color.TRANSPARENT
            )
        )
        super.onCreate(savedInstanceState)

        setContent {
            val disableLandscape = AppSettingsManager.disableLandscapeMode
            androidx.compose.runtime.LaunchedEffect(disableLandscape) {
                requestedOrientation = if (disableLandscape) {
                    android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                } else {
                    android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                }
            }
            val context = LocalContext.current
            var isReady by remember { mutableStateOf(false) }
            var isLoggedIn by remember { mutableStateOf(false) }
            var showLaunchOverlay by remember { mutableStateOf(true) }

            LaunchedEffect(Unit) {
                val restored = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    AppSettingsManager.init(context)
                    val imageLoader = ImageLoader.Builder(context)
                        .components {
                            add(ImageDecoderDecoder.Factory())
                        }
                        .memoryCache {
                            coil.memory.MemoryCache.Builder(context)
                                .maxSizePercent(0.25)
                                .build()
                        }
                        .diskCache {
                            coil.disk.DiskCache.Builder()
                                .directory(context.filesDir.resolve("jellyfin_image_cache"))
                                .maxSizeBytes(100L * 1024 * 1024 * 1024)
                                .build()
                        }
                        .respectCacheHeaders(false)
                        .build()
                    Coil.setImageLoader(imageLoader)
                    JellyfinManager.restoreSavedSession(context)
                }
                isLoggedIn = restored
                isReady = true
                delay(300L)
                showLaunchOverlay = false
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(androidx.compose.ui.graphics.Color.Black)
            ) {
                if (isReady) {
                    MyApplicationTheme {
                        CompositionLocalProvider(LocalIndication provides NoIndication) {
                            if (isLoggedIn) {
                                MainScreen()
                            } else {
                                LoginScreen(
                                    onLoginSuccess = { _, _, _ ->
                                        isLoggedIn = true
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
