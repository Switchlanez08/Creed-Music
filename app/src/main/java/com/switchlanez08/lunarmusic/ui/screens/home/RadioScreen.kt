package com.switchlanez08.lunarmusic

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import android.content.res.Configuration
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.switchlanez08.lunarmusic.ui.theme.AppTheme

@Composable
fun RadioScreen() {
    val colors = AppTheme.colors
    var stations by remember { mutableStateOf<List<PlayingTrack>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(LibrarySyncManager.syncVersion) {
        stations = JellyfinManager.getRadioStations()
        isLoading = false
    }

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val horizontalPad = if (isLandscape) 24.dp else 16.dp
    val gridColumns = if (isLandscape) 4 else 2

    LazyColumn(
        contentPadding = PaddingValues(
            start = horizontalPad,
            end = horizontalPad,
            top = statusTop + 6.dp,
            bottom = 170.dp
        ),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        item(key = "radios_header") {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            ) {
                Text(
                    text = "Radios",
                    fontSize = 20.sp,
                    fontWeight = FontWeight(900),
                    color = colors.ink
                )
            }
        }

        if (isLoading) {
            item(key = "radios_loading") {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 64.dp)
                ) {
                    CircularProgressIndicator(color = colors.ink)
                }
            }
        } else if (stations.isEmpty()) {
            item(key = "radios_empty") {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 64.dp)
                ) {
                    Text(
                        text = "No stations found.\nAdd the \"Radio\" tag to any station in Jellyfin.",
                        fontSize = 15.sp,
                        color = colors.softInk
                    )
                }
            }
        } else {
            items(stations.chunked(gridColumns)) { rowStations ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    rowStations.forEach { station ->
                        val index = stations.indexOf(station)
                        RadioGridCard(
                            station = station,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                PlayerManager.playTracks(stations, index.coerceAtLeast(0))
                            }
                        )
                    }
                    repeat(gridColumns - rowStations.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun RadioGridCard(
    station: PlayingTrack,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = AppTheme.colors
    Column(
        modifier = modifier.clickable { onClick() }
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surfaceCard)
        ) {
            if (station.imageUrl != null) {
                StaticOriginalImage(
                    imageUrl = station.imageUrl,
                    contentDescription = station.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                com.switchlanez08.lunarmusic.PackableIcon(
                    iconKey = "nav_radio",
                    contentDescription = null,
                    tint = colors.softInk,
                    fallbackVector = Icons.Filled.Radio,
                    modifier = Modifier.size(40.dp)
                )
            }
        }
        Text(
            text = station.title,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            color = colors.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp)
        )
        Text(
            text = station.artist,
            fontSize = 14.sp,
            color = colors.softInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
