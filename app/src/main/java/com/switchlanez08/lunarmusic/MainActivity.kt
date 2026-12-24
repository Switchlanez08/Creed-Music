package com.switchlanez08.lunarmusic

import android.graphics.Color
import android.os.Bundle
import kotlinx.coroutines.launch
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.platform.LocalContext
import coil.Coil
import coil.ImageLoader
import coil.decode.ImageDecoderDecoder
import com.switchlanez08.lunarmusic.ui.screens.MainScreen
import com.switchlanez08.lunarmusic.ui.theme.MyApplicationTheme
import kotlin.time.Duration.Companion.milliseconds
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

val LocalCutoutTopPadding = androidx.compose.runtime.compositionLocalOf { 0.dp }

class MainActivity : ComponentActivity() {
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (PcCastManager.isConnected) {
            when (keyCode) {
                KeyEvent.KEYCODE_VOLUME_UP -> {
                    PcCastManager.stepVolume(+0.10f)
                    return true
                }
                KeyEvent.KEYCODE_VOLUME_DOWN -> {
                    PcCastManager.stepVolume(-0.10f)
                    return true
                }
            }
        }
        return super.onKeyDown(keyCode, event)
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
        AppSettingsManager.init(this)

        setContent {
            val disableLandscape = AppSettingsManager.disableLandscapeMode
            androidx.compose.runtime.LaunchedEffect(disableLandscape) {
                requestedOrientation = if (disableLandscape) {
                    android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                } else {
                    android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                }
            }
            val hideStatusBar = AppSettingsManager.hideStatusBar
            val cameraCutoutPadding = AppSettingsManager.cameraCutoutPadding
            val view = androidx.compose.ui.platform.LocalView.current
            androidx.compose.runtime.LaunchedEffect(hideStatusBar, cameraCutoutPadding) {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                    window.attributes = window.attributes.apply {
                        layoutInDisplayCutoutMode = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                            android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                        } else {
                            android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                        }
                    }
                }

                androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(window.decorView) { v, insets ->
                    val base = androidx.core.view.ViewCompat.onApplyWindowInsets(v, insets)
                    if (hideStatusBar && cameraCutoutPadding) {
                        val cutout = base.getInsets(androidx.core.view.WindowInsetsCompat.Type.displayCutout())
                        val fallbackPx = (18f * v.resources.displayMetrics.density).toInt()
                        val topPx = if (cutout.top > 0) minOf(cutout.top, fallbackPx) else fallbackPx
                        val patched = androidx.core.graphics.Insets.of(cutout.left, topPx, cutout.right, 0)
                        androidx.core.view.WindowInsetsCompat.Builder(base)
                            .setInsets(androidx.core.view.WindowInsetsCompat.Type.statusBars(), patched)
                            .setInsetsIgnoringVisibility(androidx.core.view.WindowInsetsCompat.Type.statusBars(), patched)
                            .build()
                    } else {
                        base
                    }
                }

                val controller = androidx.core.view.WindowInsetsControllerCompat(window, view)
                if (hideStatusBar) {
                    controller.hide(androidx.core.view.WindowInsetsCompat.Type.statusBars())
                    controller.systemBarsBehavior =
                        androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                } else {
                    controller.show(androidx.core.view.WindowInsetsCompat.Type.statusBars())
                }
                androidx.core.view.ViewCompat.requestApplyInsets(window.decorView)
            }
            val context = LocalContext.current
            var isReady by remember { mutableStateOf(false) }
            var isLoggedIn by remember { mutableStateOf(false) }
            var showSyncSetup by remember { mutableStateOf(false) }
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
                        .apply {
                            if (AppSettingsManager.persistentImageCache) {
                                diskCache {
                                    coil.disk.DiskCache.Builder()
                                        .directory(context.filesDir.resolve("jellyfin_image_cache"))
                                        .maxSizeBytes(100L * 1024 * 1024 * 1024)
                                        .build()
                                }
                            } else {
                                diskCachePolicy(coil.request.CachePolicy.DISABLED)
                            }
                        }
                        .respectCacheHeaders(false)
                        .build()
                    Coil.setImageLoader(imageLoader)
                    LibrarySyncManager.init(context)
                    DownloadManager.init(context)
                    JellyfinManager.restoreSavedSession(context)
                }
                isLoggedIn = restored
                isReady = true
                if (restored) {
                    JellyfinManager.appScope.launch {
                        LibrarySyncManager.syncSmartStartup()
                    }
                }
                delay(300.milliseconds)
                showLaunchOverlay = false
            }

            val appLifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
            androidx.compose.runtime.DisposableEffect(appLifecycleOwner, isReady) {
                var lastAutoDeltaMs = System.currentTimeMillis()
                val obs = androidx.lifecycle.LifecycleEventObserver { _, event ->
                    if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME && isReady && AppSettingsManager.syncOnEveryStartup) {
                        val now = System.currentTimeMillis()
                        if (now - lastAutoDeltaMs > 120_000L) {
                            lastAutoDeltaMs = now
                            JellyfinManager.appScope.launch {
                                LibrarySyncManager.syncRecentDelta()
                            }
                        }
                    }
                }
                appLifecycleOwner.lifecycle.addObserver(obs)
                onDispose { appLifecycleOwner.lifecycle.removeObserver(obs) }
            }

            val extraCutoutTop = if (hideStatusBar && cameraCutoutPadding) {
                maxOf(
                    WindowInsets.displayCutout.asPaddingValues().calculateTopPadding(),
                    24.dp
                )
            } else {
                0.dp
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(androidx.compose.ui.graphics.Color.Black)
            ) {
                if (isReady) {
                    MyApplicationTheme {
                        CompositionLocalProvider(
                            LocalIndication provides NoIndication,
                            LocalCutoutTopPadding provides extraCutoutTop
                        ) {
                            if (isLoggedIn && showSyncSetup) {
                                com.switchlanez08.lunarmusic.ui.screens.auth.SyncSetupScreen(
                                    onSetupComplete = {
                                        showSyncSetup = false
                                    }
                                )
                            } else if (isLoggedIn) {
                                MainScreen()
                            } else {
                                LoginScreen(
                                    onLoginSuccess = { _, _, _ ->
                                        showSyncSetup = true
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
