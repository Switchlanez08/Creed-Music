@file:Suppress("PackageDirectoryMismatch")

package com.switchlanez08.lunarmusic

import android.content.Intent
import android.media.audiofx.AudioEffect
import android.widget.Toast
import androidx.annotation.OptIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.key
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.util.UnstableApi
import com.switchlanez08.lunarmusic.playback.equalizer.AutoEqManager
import com.switchlanez08.lunarmusic.playback.equalizer.AutoEqSearchResult
import com.switchlanez08.lunarmusic.playback.equalizer.EqFilterType
import com.switchlanez08.lunarmusic.playback.equalizer.EqualizerEngine
import com.switchlanez08.lunarmusic.ui.theme.AppTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

// ---- Dynamic theme-aware tokens ----
private val EqBlack: Color
    @Composable get() = AppTheme.colors.background
private val EqWhite: Color
    @Composable get() = AppTheme.colors.ink
private val EqOnAccent: Color
    @Composable get() = AppTheme.colors.onAccent
private val EqCard: Color
    @Composable get() = AppTheme.colors.surfaceCard
private val EqField: Color
    @Composable get() = AppTheme.colors.pillFill
private val EqGray: Color
    @Composable get() = AppTheme.colors.faintInk
private val EqGray2: Color
    @Composable get() = AppTheme.colors.softInk

private val EqAccent: Color
    @Composable get() = AppTheme.colors.accent

private fun Modifier.groupCard(color: Color): Modifier =
    fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(color).padding(horizontal = 16.dp)

private fun signedDb(value: Float): String =
    String.format(Locale.US, "%+.1f", value).replace('-', '−')

@OptIn(UnstableApi::class)
@Composable
internal fun EqualizerSubScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    AutoEqManager.init(context)

    val eqEngine = AutoEqManager.engine
    val isAppEq = eqEngine == EqualizerEngine.APP
    val eqEnabled = AutoEqManager.enabled
    val preampDb = AutoEqManager.preampDb
    val profileName = AutoEqManager.activeProfileName
    val bands = AutoEqManager.bands

    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<AutoEqSearchResult>>(emptyList()) }
    var isSearching by remember { mutableStateOf(value = false) }
    var applyingPath by remember { mutableStateOf<String?>(null) }
    var showPasteDialog by remember { mutableStateOf(value = false) }
    var showProfileSearch by remember { mutableStateOf(value = false) }

    LaunchedEffect(searchQuery) {
        val clean = searchQuery.trim()
        if (clean.length < 2) {
            searchResults = emptyList()
            isSearching = false
            return@LaunchedEffect
        }
        isSearching = true
        delay(350.milliseconds)
        searchResults = AutoEqManager.searchAutoEqProfiles(clean)
        isSearching = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(EqBlack)
            .statusBarsPadding(),
    ) {
        val hideBackButton = AppSettingsManager.hideBackAndEditButtons
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (hideBackButton) 16.dp else 56.dp)
                .padding(horizontal = 10.dp),
        ) {
            if (!hideBackButton) {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .size(44.dp),
                ) {
                    com.switchlanez08.lunarmusic.PackableIcon(
                        iconKey = "nav_back",
                        contentDescription = "Back",
                        tint = EqWhite,
                        fallbackVector = Icons.AutoMirrored.Filled.ArrowBack,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 0.dp, bottom = 170.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            // Large title
            item(key = "eq_title") {
                Box(
                    contentAlignment = Alignment.CenterStart,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                ) {
                    Text(
                        text = "Equaliser",
                        fontSize = 34.sp,
                        fontWeight = FontWeight.Bold,
                        color = EqWhite,
                    )
                }
            }

            // Enable toggle + active profile
            if (isAppEq) {
                item(key = "eq_master") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .padding(top = 8.dp)
                            .groupCard(EqCard)
                            .height(72.dp)
                            .clickable { AutoEqManager.setEqEnabled(!eqEnabled) }
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                            Text(text = "Enable Equaliser", fontSize = 17.sp, color = EqWhite)
                            Text(
                                text = profileName,
                                fontSize = 13.sp,
                                color = EqGray,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }
                        Switch(
                            checked = eqEnabled,
                            onCheckedChange = { AutoEqManager.setEqEnabled(it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = EqOnAccent,
                                checkedTrackColor = EqWhite,
                                checkedBorderColor = Color.Transparent,
                                uncheckedThumbColor = EqGray2,
                                uncheckedTrackColor = EqField,
                                uncheckedBorderColor = Color.Transparent
                            )
                        )
                    }
                }
            }

            // Engine switcher
            item(key = "eq_engine_picker") {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .padding(top = 16.dp)
                        .fillMaxWidth()
                        .height(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(EqCard)
                        .padding(3.dp)
                ) {
                    EqualizerEngine.entries.forEach { option ->
                        val selected = eqEngine == option
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) EqWhite else Color.Transparent)
                                .clickable {
                                    val sid = PlayerManager.exoPlayer?.audioSessionId ?: 0
                                    AutoEqManager.setEngine(option, sid)
                                }
                        ) {
                            Text(
                                text = if (option == EqualizerEngine.APP) "AutoEq" else "System",
                                fontSize = 15.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (selected) EqBlack else EqGray2
                            )
                        }
                    }
                }
            }

            if (!isAppEq) {
                item(key = "eq_system_panel") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .padding(top = 16.dp)
                            .groupCard(EqCard)
                            .height(56.dp)
                            .clickable {
                                val sessionId = PlayerManager.exoPlayer?.audioSessionId ?: 0
                                val intent =
                                    Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL).apply {
                                        putExtra(AudioEffect.EXTRA_AUDIO_SESSION, sessionId)
                                        putExtra(AudioEffect.EXTRA_PACKAGE_NAME, context.packageName)
                                        putExtra(
                                            AudioEffect.EXTRA_CONTENT_TYPE,
                                            AudioEffect.CONTENT_TYPE_MUSIC
                                        )
                                    }
                                runCatching {
                                    context.startActivity(intent)
                                }.onFailure {
                                    Toast.makeText(
                                        context,
                                        "System equaliser not available on this device",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                    ) {
                        Text(
                            text = "Open System Equaliser",
                            fontSize = 17.sp,
                            color = EqAccent,
                            modifier = Modifier.weight(1f)
                        )
                        com.switchlanez08.lunarmusic.PackableIcon(
                            iconKey = "nav_chevron_right",
                            contentDescription = null,
                            tint = EqGray2,
                            fallbackVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            if (isAppEq) {
                // Headphone profile row (tap to search)
                item(key = "eq_profile_row") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .padding(top = 16.dp, bottom = 8.dp)
                            .groupCard(EqCard)
                            .height(56.dp)
                            .clickable { showProfileSearch = !showProfileSearch }
                    ) {
                        Text(
                            text = "Headphone Profile",
                            fontSize = 17.sp,
                            color = EqWhite,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = profileName,
                            fontSize = 17.sp,
                            color = EqGray2,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.width(150.dp),
                            textAlign = TextAlign.End
                        )
                        com.switchlanez08.lunarmusic.PackableIcon(
                            iconKey = "nav_chevron_right",
                            contentDescription = null,
                            tint = EqGray2,
                            fallbackVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            modifier = Modifier.padding(start = 4.dp).size(20.dp)
                        )
                    }
                }

                if (showProfileSearch) {
                    item(key = "eq_search_field") {
                        @Suppress("DEPRECATION")
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = TextStyle(fontSize = 17.sp, color = EqWhite),
                            cursorBrush = SolidColor(EqWhite),
                            decorationBox = { innerTextField ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(44.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(EqCard)
                                        .padding(horizontal = 12.dp)
                                ) {
                                    com.switchlanez08.lunarmusic.PackableIcon(
                                        iconKey = "nav_search",
                                        contentDescription = null,
                                        tint = EqGray,
                                        fallbackVector = Icons.Filled.Search,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Box(modifier = Modifier.weight(1f)) {
                                        if (searchQuery.isEmpty()) {
                                            Text(
                                                text = "Search headphones, e.g. AirPods Pro",
                                                fontSize = 17.sp,
                                                color = EqGray,
                                                maxLines = 1
                                            )
                                        }
                                        innerTextField()
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (isSearching) {
                        item(key = "eq_searching") {
                            Text(
                                text = "Searching AutoEq database…",
                                fontSize = 14.sp,
                                color = EqGray,
                                modifier = Modifier.padding(vertical = 14.dp)
                            )
                        }
                    } else {
                        items(searchResults.take(25), key = { (_, _, path) -> path }) { item ->
                            val isApplying = applyingPath == item.path
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp)
                                    .clickable(enabled = !isApplying) {
                                        applyingPath = item.path
                                        scope.launch {
                                            val ok = AutoEqManager.fetchAndApplyProfile(item)
                                            applyingPath = null
                                            if (ok) {
                                                searchQuery = ""
                                                searchResults = emptyList()
                                                showProfileSearch = false
                                                Toast.makeText(
                                                    context,
                                                    "Applied ${item.name}",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            } else {
                                                Toast.makeText(
                                                    context,
                                                    "Could not load AutoEq profile",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        }
                                    }
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                    Text(
                                        text = item.name,
                                        fontSize = 17.sp,
                                        color = EqWhite,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(text = item.source, fontSize = 13.sp, color = EqGray)
                                }
                                if (isApplying) {
                                    Text("Applying…", fontSize = 13.sp, color = EqGray2)
                                }
                            }
                        }
                    }
                }

                // Bands header
                item(key = "eq_bands_header") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .padding(top = 24.dp)
                            .fillMaxWidth()
                            .height(40.dp)
                    ) {
                        Text(
                            text = "Bands",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = EqWhite
                        )
                        Text(
                            text = "Reset",
                            fontSize = 17.sp,
                            color = EqAccent,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    AutoEqManager.resetToFlat()
                                    Toast.makeText(context, "Reset to Flat", Toast.LENGTH_SHORT).show()
                                }
                                .padding(horizontal = 8.dp, vertical = 12.dp)
                        )
                    }
                }

                item(key = "eq_bands") {
                    // Bands sorted low to high frequency (indices kept for updates)
                    val sortedBands = bands.withIndex().sortedBy { (_, band) -> band.freqHz }
                    Column(modifier = Modifier.groupCard(EqCard)) {
                        EqBandRow(
                            label = "Preamp",
                            valueText = signedDb(preampDb),
                            value = preampDb,
                            min = -20f,
                            max = 12f,
                            centerFill = false
                        ) { AutoEqManager.setPreamp(it) }
                        sortedBands.forEach { (index, band) ->
                            key(index) {
                                HorizontalDivider(color = EqField, thickness = 0.7.dp)
                                val freqLabel = if (band.freqHz >= 1000f) {
                                    val khz = band.freqHz / 1000f
                                    if ((band.freqHz % 1000f) == 0f) "${band.freqHz.toInt() / 1000} kHz"
                                    else String.format(Locale.US, "%.1f kHz", khz)
                                } else {
                                    "${band.freqHz.toInt()} Hz"
                                }
                                val typeSuffix = if (band.type != EqFilterType.PK) " ${band.type.name}" else ""
                                EqBandRow(
                                    label = "$freqLabel$typeSuffix",
                                    valueText = signedDb(band.gainDb),
                                    value = band.gainDb,
                                    min = -15f,
                                    max = 15f,
                                    centerFill = true
                                ) { AutoEqManager.updateBandGain(index, it) }
                            }
                        }
                    }
                }

                item(key = "eq_paste") {
                    Text(
                        text = "Paste AutoEq Text",
                        fontSize = 17.sp,
                        color = EqAccent,
                        modifier = Modifier
                            .padding(top = 16.dp)
                            .groupCard(EqCard)
                            .clickable { showPasteDialog = true }
                            .padding(vertical = 16.dp)
                    )
                }
            }
        }
    }

    if (showPasteDialog) {
        var nameInput by remember { mutableStateOf("") }
        var rawInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPasteDialog = false },
            containerColor = EqCard,
            shape = RoundedCornerShape(22.dp),
            title = {
                Text("Import AutoEq ParametricEQ", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = EqWhite)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val fieldColors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                        focusedTextColor = EqWhite,
                        unfocusedTextColor = EqWhite,
                        focusedLabelColor = EqWhite,
                        unfocusedLabelColor = EqGray2,
                        cursorColor = EqWhite,
                        focusedBorderColor = EqWhite,
                        unfocusedBorderColor = EqGray
                    )
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        singleLine = true,
                        colors = fieldColors,
                        label = { Text("Profile Name (optional)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = rawInput,
                        onValueChange = { rawInput = it },
                        minLines = 5,
                        maxLines = 8,
                        colors = fieldColors,
                        label = { Text("Paste ParametricEQ.txt contents") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val applied = AutoEqManager.applyParametricEqText(
                            profileName = nameInput.ifBlank { "Imported AutoEq" },
                            rawText = rawInput
                        )
                        if (applied) {
                            showPasteDialog = false
                            Toast.makeText(context, "AutoEq profile applied", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "Could not parse ParametricEQ format", Toast.LENGTH_SHORT).show()
                        }
                    }
                ) {
                    Text("Apply", color = EqAccent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPasteDialog = false }) {
                    Text("Cancel", color = EqGray2)
                }
            }
        )
    }
}

@Composable
private fun EqBandRow(
    label: String,
    valueText: String,
    value: Float,
    min: Float,
    max: Float,
    centerFill: Boolean,
    onValueChange: (Float) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
    ) {
        Text(
            text = label,
            fontSize = 15.sp,
            color = EqWhite,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(88.dp)
        )
        EqFloatSlider(
            value = value,
            min = min,
            max = max,
            centerFill = centerFill,
            onValueChange = onValueChange,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 6.dp)
        )
        Text(
            text = valueText,
            fontSize = 15.sp,
            color = EqGray,
            textAlign = TextAlign.End,
            maxLines = 1,
            modifier = Modifier.width(52.dp)
        )
    }
}

@Composable
private fun EqFloatSlider(
    value: Float,
    min: Float,
    max: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    centerFill: Boolean = false
) {
    val density = LocalDensity.current
    val trackColor = EqField
    val fillColor = EqAccent
    val thumbSizeDp = 20.dp
    val thumbSizePx = with(density) { thumbSizeDp.toPx() }
    var widthPx by remember { mutableIntStateOf(0) }

    val range = (max - min).coerceAtLeast(0.01f)
    val fraction = ((value - min) / range).coerceIn(0f, 1f)
    val zeroFraction = ((0f - min) / range).coerceIn(0f, 1f)
    val usableWidthPx = (widthPx - thumbSizePx).coerceAtLeast(1f)

    fun offsetToValue(xPx: Float): Float {
        val clamped = (xPx - (thumbSizePx / 2f)).coerceIn(0f, usableWidthPx)
        val pct = clamped / usableWidthPx
        val raw = min + (pct * range)
        return ((raw * 10f).roundToInt() / 10f).coerceIn(min, max)
    }

    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = modifier
            .height(44.dp)
            .onSizeChanged { widthPx = it.width }
            .pointerInput(widthPx, min, max) {
                detectTapGestures { offset ->
                    onValueChange(offsetToValue(offset.x))
                }
            }
            .pointerInput(widthPx, min, max) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    onValueChange(offsetToValue(change.position.x))
                }
            }
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
        ) {
            val h = size.height
            drawRoundRect(
                color = trackColor,
                size = size,
                cornerRadius = CornerRadius(h / 2f, h / 2f)
            )
            val half = thumbSizePx / 2f
            val x1 = if (centerFill) half + (zeroFraction * usableWidthPx) else 0f
            val x2 = half + (fraction * usableWidthPx)
            drawRect(
                color = fillColor,
                topLeft = Offset(minOf(x1, x2), 0f),
                size = Size(abs(x2 - x1), h)
            )
        }
        Box(
            modifier = Modifier
                .offset { IntOffset((fraction * usableWidthPx).roundToInt(), 0) }
                .size(thumbSizeDp)
                .shadow(3.dp, CircleShape)
                .background(Color.White)
        )
    }
}
