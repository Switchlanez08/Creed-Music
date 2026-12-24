package com.switchlanez08.lunarmusic

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.switchlanez08.lunarmusic.ui.theme.AppTheme
import kotlinx.coroutines.launch

object ArtistMenuManager {
    var selectedArtist by mutableStateOf<JellyfinArtist?>(null)

    fun open(artist: JellyfinArtist) {
        selectedArtist = artist
    }

    fun dismiss() {
        selectedArtist = null
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlobalArtistOptionsSheet() {
    val artist = ArtistMenuManager.selectedArtist ?: return
    val colors = AppTheme.colors
    val context = LocalContext.current

    var detail by remember(artist.id, artist.name) { mutableStateOf<JellyfinArtistDetail?>(null) }
    var isFavorite by remember(artist.id, artist.name) {
        mutableStateOf(JellyfinManager.isTrackFavorite(artist.id))
    }
    var isLoadingState by remember(artist.id, artist.name) { mutableStateOf(true) }

    LaunchedEffect(artist.id, artist.name) {
        isLoadingState = true
        val localInstant = JellyfinManager.getInstantLocalArtistDetail(artist.id, artist.name)
        if (localInstant != null) {
            detail = localInstant
            isFavorite = localInstant.isFavorite || JellyfinManager.isTrackFavorite(localInstant.id)
        }
        val coreDetail = JellyfinManager.getArtistCoreDetails(artist.id, artist.name)
        if (coreDetail != null) {
            detail = coreDetail
            isFavorite = coreDetail.isFavorite
        }
        isLoadingState = false
    }

    ModalBottomSheet(
        onDismissRequest = { ArtistMenuManager.dismiss() },
        containerColor = colors.surfaceCard,
        dragHandle = null,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 28.dp)
        ) {
            // Header: Circular Artist Photo + Artist Name
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(colors.pillFill)
                ) {
                    if (artist.imageUrl != null) {
                        StaticOriginalImage(
                            imageUrl = artist.imageUrl,
                            contentDescription = artist.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        PackableIcon(
                            iconKey = "nav_account",
                            contentDescription = null,
                            tint = colors.softInk,
                            fallbackVector = Icons.Filled.Person,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }

                Text(
                    text = artist.name,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 16.dp)
                )
            }

            HorizontalDivider(color = colors.divider, thickness = 0.8.dp)

            ArtistOptionMenuItem(
                iconKey = "action_share",
                icon = Icons.Outlined.Share,
                label = "Share Artist",
                onClick = {
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        putExtra(Intent.EXTRA_TEXT, artist.name)
                        type = "text/plain"
                    }
                    context.startActivity(Intent.createChooser(sendIntent, "Share Artist"))
                    ArtistMenuManager.dismiss()
                }
            )
            ArtistOptionMenuItem(
                iconKey = if (isFavorite) "rating_star_filled" else "rating_star",
                icon = if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                label = if (isFavorite) "Favourited" else "Favourite",
                iconTint = colors.ink,
                onClick = {
                    val currentDetail = detail
                    val targetId = currentDetail?.id ?: artist.id
                    val newState = !isFavorite
                    isFavorite = newState
                    val updatedDetail = currentDetail?.copy(isFavorite = newState)
                    detail = updatedDetail
                    val appContext = context.applicationContext

                    JellyfinManager.appScope.launch(kotlinx.coroutines.Dispatchers.Main) {
                        val success = JellyfinManager.setFavorite(targetId, newState)
                        if (success) {
                            updatedDetail?.let { updated ->
                                LocalSnapshotCache.write("artist_detail_v4_${updated.id}", updated)
                                LocalSnapshotCache.write(
                                    "artist_detail_v4_${updated.name.lowercase().trim()}",
                                    updated
                                )
                            }
                        } else {
                            Toast.makeText(
                                appContext,
                                "Could not update favourite on server",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                    ArtistMenuManager.dismiss()
                }
            )
        }
    }
}

@Composable
private fun ArtistOptionMenuItem(
    iconKey: String,
    icon: ImageVector,
    label: String,
    iconTint: Color = Color.Unspecified,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val colors = AppTheme.colors
    val actualIconTint = if (iconTint == Color.Unspecified) colors.ink else iconTint
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 22.dp, vertical = 14.dp)
    ) {
        PackableIcon(
            iconKey = iconKey,
            contentDescription = label,
            tint = if (enabled) actualIconTint else actualIconTint.copy(alpha = 0.4f),
            fallbackVector = icon,
            modifier = Modifier.size(23.dp)
        )
        Spacer(modifier = Modifier.width(18.dp))
        Text(
            text = label,
            fontSize = 16.sp,
            color = if (enabled) AppTheme.colors.ink else AppTheme.colors.ink.copy(alpha = 0.4f)
        )
    }
}
