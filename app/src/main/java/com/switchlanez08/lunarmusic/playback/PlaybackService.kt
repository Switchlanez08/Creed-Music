package com.switchlanez08.lunarmusic

import android.app.PendingIntent
import android.content.Intent
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.MediaItem
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaLibraryService.MediaLibrarySession
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
class PlaybackService : MediaLibraryService() {

    private var mediaSession: MediaLibrarySession? = null
    private val libraryScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        AppSettingsManager.init(applicationContext)
        PlayerManager.init(applicationContext)

        val rawPlayer = PlayerManager.exoPlayer
        if (rawPlayer == null) {
            stopSelf()
            return
        }

        val notificationProvider = DefaultMediaNotificationProvider.Builder(this)
            .setChannelId(CHANNEL_ID)
            .setChannelName(R.string.app_name)
            .build().apply {
                setSmallIcon(android.R.drawable.ic_media_play)
            }
        setMediaNotificationProvider(notificationProvider)


        val sessionIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            sessionIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        mediaSession = MediaLibrarySession.Builder(this, createSessionPlayer(rawPlayer), MediaSessionCallback())
            .setSessionActivity(pendingIntent)
            .setCustomLayout(buildCustomButtons())
            .build()

        activeInstance = this
    }

    private fun buildCustomButtons(): List<CommandButton> {
        val currentId = PlayerManager.currentTrack?.id
        val isFav = currentId != null && JellyfinManager.isTrackFavorite(currentId)
        val isShuffled = PlayerManager.isShuffleEnabled

        val favoriteResId = if (isFav) R.drawable.ic_auto_star_filled else R.drawable.ic_auto_star_outline
        val favoriteButton = CommandButton.Builder(CommandButton.ICON_UNDEFINED)
            .setCustomIconResId(favoriteResId)
            .setIconUri(
                android.net.Uri.parse(
                    "${android.content.ContentResolver.SCHEME_ANDROID_RESOURCE}://$packageName/$favoriteResId"
                )
            )
            .setDisplayName(if (isFav) "Unfavorite" else "Favorite")
            .setSessionCommand(SessionCommand(CMD_TOGGLE_FAVORITE, Bundle.EMPTY))
            .build()

        val shuffleResId = if (isShuffled) R.drawable.ic_auto_shuffle_on else R.drawable.ic_auto_shuffle_off
        val shuffleButton = CommandButton.Builder(CommandButton.ICON_UNDEFINED)
            .setCustomIconResId(shuffleResId)
            .setIconUri(
                android.net.Uri.parse(
                    "${android.content.ContentResolver.SCHEME_ANDROID_RESOURCE}://$packageName/$shuffleResId"
                )
            )
            .setDisplayName(if (isShuffled) "Shuffle On" else "Shuffle Off")
            .setSessionCommand(SessionCommand(CMD_TOGGLE_SHUFFLE, Bundle.EMPTY))
            .build()

        val autoplayResId = if (PlayerManager.isAutoplayEnabled) {
            R.drawable.ic_auto_infinity
        } else {
            R.drawable.ic_auto_infinity_off
        }
        val autoplayButton = CommandButton.Builder(CommandButton.ICON_UNDEFINED)
            .setCustomIconResId(autoplayResId)
            .setIconUri(
                android.net.Uri.parse(
                    "${android.content.ContentResolver.SCHEME_ANDROID_RESOURCE}://$packageName/$autoplayResId"
                )
            )
            .setDisplayName(if (PlayerManager.isAutoplayEnabled) "Autoplay On" else "Autoplay Off")
            .setSessionCommand(SessionCommand(CMD_TOGGLE_AUTOPLAY, Bundle.EMPTY))
            .build()

        val repeatResId = when (PlayerManager.repeatMode) {
            RepeatMode.OFF -> R.drawable.ic_auto_repeat_off
            RepeatMode.ALL -> R.drawable.ic_auto_repeat_all
            RepeatMode.ONE -> R.drawable.ic_auto_repeat_one
        }
        val repeatLabel = when (PlayerManager.repeatMode) {
            RepeatMode.OFF -> "Repeat Off"
            RepeatMode.ALL -> "Repeat Queue"
            RepeatMode.ONE -> "Repeat Song"
        }
        val repeatButton = CommandButton.Builder(CommandButton.ICON_UNDEFINED)
            .setCustomIconResId(repeatResId)
            .setIconUri(
                android.net.Uri.parse(
                    "${android.content.ContentResolver.SCHEME_ANDROID_RESOURCE}://$packageName/$repeatResId"
                )
            )
            .setDisplayName(repeatLabel)
            .setSessionCommand(SessionCommand(CMD_CYCLE_REPEAT, Bundle.EMPTY))
            .build()

        return listOf(favoriteButton, autoplayButton, shuffleButton, repeatButton)
    }

    fun updateCustomButtonsLayout() {
        val session = mediaSession ?: return
        session.setCustomLayout(buildCustomButtons())
        onUpdateNotification(session, true)
    }


    private inner class MediaSessionCallback : MediaLibrarySession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo
        ): MediaSession.ConnectionResult {
            val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_AND_LIBRARY_COMMANDS.buildUpon()
                .add(SessionCommand(CMD_TOGGLE_FAVORITE, Bundle.EMPTY))
                .add(SessionCommand(CMD_TOGGLE_SHUFFLE, Bundle.EMPTY))
                .add(SessionCommand(CMD_TOGGLE_AUTOPLAY, Bundle.EMPTY))
                .add(SessionCommand(CMD_CYCLE_REPEAT, Bundle.EMPTY))
                .build()

            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(sessionCommands)
                .setCustomLayout(buildCustomButtons())
                .build()
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle
        ): ListenableFuture<SessionResult> {
            when (customCommand.customAction) {
                CMD_TOGGLE_FAVORITE -> PlayerManager.toggleCurrentTrackFavorite()
                CMD_TOGGLE_SHUFFLE -> PlayerManager.toggleShuffle()
                CMD_TOGGLE_AUTOPLAY -> PlayerManager.toggleAutoplay()
                CMD_CYCLE_REPEAT -> PlayerManager.cycleRepeatMode()
            }
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }

        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val extras = Bundle(params?.extras ?: Bundle.EMPTY).apply {
                putInt(
                    androidx.media3.session.MediaConstants.EXTRAS_KEY_CONTENT_STYLE_BROWSABLE,
                    androidx.media3.session.MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM
                )
                putInt(
                    androidx.media3.session.MediaConstants.EXTRAS_KEY_CONTENT_STYLE_PLAYABLE,
                    androidx.media3.session.MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM
                )
                putBoolean(
                    "android.media.browse.CONTENT_STYLE_SINGLE_ITEM_HINT",
                    true
                )
                putBoolean(
                    "com.google.android.gms.car.media.ALWAYS_RESERVE_SPACE_FOR.ACTION_SKIP_TO_NEXT",
                    true
                )
                putBoolean(
                    "com.google.android.gms.car.media.ALWAYS_RESERVE_SPACE_FOR.ACTION_SKIP_TO_PREVIOUS",
                    true
                )
            }
            val styledParams = LibraryParams.Builder().setExtras(extras).build()
            return Futures.immediateFuture(
                LibraryResult.ofItem(AndroidAutoMediaItems.rootItem(), styledParams)
            )
        }

        override fun onSubscribe(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<Void>> {
            libraryScope.launch {
                val items = AndroidAutoBrowser.getChildren(applicationContext, parentId)
                session.notifyChildrenChanged(browser, parentId, items.size, params)
            }
            return Futures.immediateFuture(LibraryResult.ofVoid(params))
        }

        override fun onUnsubscribe(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String
        ): ListenableFuture<LibraryResult<Void>> {
            return Futures.immediateFuture(LibraryResult.ofVoid())
        }

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            val future = SettableFuture.create<LibraryResult<ImmutableList<MediaItem>>>()
            libraryScope.launch {
                val items = AndroidAutoBrowser.getChildren(applicationContext, parentId)
                future.set(LibraryResult.ofItemList(ImmutableList.copyOf(pageOf(items, page, pageSize)), params))
            }
            return future
        }

        private fun pageOf(items: List<MediaItem>, page: Int, pageSize: Int): List<MediaItem> {
            val from = (page.toLong() * pageSize).coerceIn(0L, items.size.toLong())
            val to = (from + pageSize).coerceAtMost(items.size.toLong())
            return items.subList(from.toInt(), to.toInt())
        }

        override fun onSearch(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<Void>> {
            libraryScope.launch {
                val results = AndroidAutoSearch.search(applicationContext, query)
                session.notifySearchResultChanged(browser, query, results.size, params)
            }
            return Futures.immediateFuture(LibraryResult.ofVoid(params))
        }

        override fun onGetSearchResult(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            val future = SettableFuture.create<LibraryResult<ImmutableList<MediaItem>>>()
            libraryScope.launch {
                val results = AndroidAutoSearch.search(applicationContext, query)
                future.set(LibraryResult.ofItemList(ImmutableList.copyOf(pageOf(results, page, pageSize)), params))
            }
            return future
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>
        ): ListenableFuture<MutableList<MediaItem>> {
            val future = SettableFuture.create<MutableList<MediaItem>>()
            libraryScope.launch {
                val resolved = AndroidAutoResolver.resolvePlayableItems(applicationContext, mediaItems)
                future.set(resolved.toMutableList())
            }
            return future
        }

        override fun onPlaybackResumption(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            val future = SettableFuture.create<MediaSession.MediaItemsWithStartPosition>()
            libraryScope.launch(Dispatchers.Main) {
                val saved = PlayerManager.resumptionItems()
                if (saved != null) future.set(saved)
                else future.setException(UnsupportedOperationException("Nothing to resume"))
            }
            return future
        }

        override fun onSetMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
            startIndex: Int,
            startPositionMs: Long
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            val future = SettableFuture.create<MediaSession.MediaItemsWithStartPosition>()
            libraryScope.launch {
                val result = AndroidAutoResolver.resolveWithAlbumQueue(
                    applicationContext,
                    mediaItems,
                    startIndex,
                    startPositionMs
                )
                val fromCar = mediaItems.any {
                    it.mediaId.startsWith("auto_") || it.requestMetadata.searchQuery != null
                }
                future.set(
                    if (fromCar) {
                        kotlinx.coroutines.withContext(Dispatchers.Main) {
                            PlayerManager.adoptCarQueue(result.mediaItems, result.startIndex, result.startPositionMs)
                        }
                    } else result
                )
            }
            return future
        }
    }

    private fun createSessionPlayer(basePlayer: Player): Player {
        return object : ForwardingPlayer(basePlayer) {
            override fun getAvailableCommands(): Player.Commands {
                return super.getAvailableCommands().buildUpon()
                    .add(Player.COMMAND_SEEK_TO_NEXT)
                    .add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                    .add(Player.COMMAND_SEEK_TO_PREVIOUS)
                    .add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                    .apply {
                        if (PcCastManager.isConnected) {
                            add(Player.COMMAND_GET_DEVICE_VOLUME)
                            add(Player.COMMAND_SET_DEVICE_VOLUME)
                            add(Player.COMMAND_SET_DEVICE_VOLUME_WITH_FLAGS)
                            add(Player.COMMAND_ADJUST_DEVICE_VOLUME)
                            add(Player.COMMAND_ADJUST_DEVICE_VOLUME_WITH_FLAGS)
                        }
                    }
                    .build()
            }

            override fun isCommandAvailable(command: Int): Boolean {
                val isRadio = PlayerManager.currentTrack?.albumTitle.equals("Radio", ignoreCase = true)
                return when (command) {
                    Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
                    Player.COMMAND_SEEK_BACK,
                    Player.COMMAND_SEEK_FORWARD -> !isRadio && super.isCommandAvailable(command)
                    Player.COMMAND_SEEK_TO_NEXT,
                    Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                    Player.COMMAND_SEEK_TO_PREVIOUS,
                    Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM -> PlayerManager.queue.isNotEmpty()
                    Player.COMMAND_GET_DEVICE_VOLUME,
                    Player.COMMAND_SET_DEVICE_VOLUME,
                    Player.COMMAND_SET_DEVICE_VOLUME_WITH_FLAGS,
                    Player.COMMAND_ADJUST_DEVICE_VOLUME,
                    Player.COMMAND_ADJUST_DEVICE_VOLUME_WITH_FLAGS -> PcCastManager.isConnected
                    else -> super.isCommandAvailable(command)
                }
            }

            override fun seekTo(positionMs: Long) {
                if (PlayerManager.currentTrack?.albumTitle.equals("Radio", ignoreCase = true)) return
                super.seekTo(positionMs)
            }

            override fun seekTo(mediaItemIndex: Int, positionMs: Long) {
                if (PlayerManager.currentTrack?.albumTitle.equals("Radio", ignoreCase = true)) return
                super.seekTo(mediaItemIndex, positionMs)
            }

            override fun seekBack() {
                if (PlayerManager.currentTrack?.albumTitle.equals("Radio", ignoreCase = true)) return
                super.seekBack()
            }

            override fun seekForward() {
                if (PlayerManager.currentTrack?.albumTitle.equals("Radio", ignoreCase = true)) return
                super.seekForward()
            }

            override fun getDeviceInfo(): androidx.media3.common.DeviceInfo {
                return if (PcCastManager.isConnected) {
                    androidx.media3.common.DeviceInfo.Builder(
                        androidx.media3.common.DeviceInfo.PLAYBACK_TYPE_REMOTE
                    )
                        .setMinVolume(0)
                        .setMaxVolume(10)
                        .build()
                } else {
                    super.getDeviceInfo()
                }
            }

            override fun getDeviceVolume(): Int {
                return if (PcCastManager.isConnected) {
                    (PcCastManager.remoteVolume * 10f).toInt().coerceIn(0, 10)
                } else {
                    super.getDeviceVolume()
                }
            }

            override fun setDeviceVolume(volume: Int) {
                if (PcCastManager.isConnected) {
                    PcCastManager.sendVolume((volume.coerceIn(0, 10)) / 10f)
                } else {
                    super.setDeviceVolume(volume)
                }
            }

            override fun setDeviceVolume(volume: Int, flags: Int) {
                if (PcCastManager.isConnected) {
                    PcCastManager.sendVolume((volume.coerceIn(0, 10)) / 10f)
                } else {
                    super.setDeviceVolume(volume, flags)
                }
            }

            override fun increaseDeviceVolume() {
                if (PcCastManager.isConnected) {
                    PcCastManager.stepVolume(+0.10f)
                } else {
                    super.increaseDeviceVolume()
                }
            }

            override fun increaseDeviceVolume(flags: Int) {
                if (PcCastManager.isConnected) {
                    PcCastManager.stepVolume(+0.10f)
                } else {
                    super.increaseDeviceVolume(flags)
                }
            }

            override fun decreaseDeviceVolume() {
                if (PcCastManager.isConnected) {
                    PcCastManager.stepVolume(-0.10f)
                } else {
                    super.decreaseDeviceVolume()
                }
            }

            override fun decreaseDeviceVolume(flags: Int) {
                if (PcCastManager.isConnected) {
                    PcCastManager.stepVolume(-0.10f)
                } else {
                    super.decreaseDeviceVolume(flags)
                }
            }

            override fun seekToNext() {
                PlayerManager.skipNext()
            }

            override fun seekToNextMediaItem() {
                PlayerManager.skipNext()
            }

            override fun seekToPrevious() {
                PlayerManager.skipPrevious()
            }

            override fun seekToPreviousMediaItem() {
                PlayerManager.skipPrevious()
            }
        }
    }

    fun swapSessionPlayer(newPlayer: Player) {
        mediaSession?.player = createSessionPlayer(newPlayer)
        updateCustomButtonsLayout()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.playbackState == Player.STATE_ENDED || player.playbackState == Player.STATE_IDLE) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        activeInstance = null
        libraryScope.cancel()
        mediaSession?.run {
            release()
            mediaSession = null
        }
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "lunar_playback_channel"
        private const val CMD_TOGGLE_FAVORITE = "com.example.myapplication.TOGGLE_FAVORITE"
        private const val CMD_TOGGLE_SHUFFLE = "com.example.myapplication.TOGGLE_SHUFFLE"
        private const val CMD_TOGGLE_AUTOPLAY = "com.example.myapplication.TOGGLE_AUTOPLAY"
        private const val CMD_CYCLE_REPEAT = "com.example.myapplication.CYCLE_REPEAT"

        @Volatile
        private var activeInstance: PlaybackService? = null

        fun updateSessionPlayer(newPlayer: Player) {
            activeInstance?.swapSessionPlayer(newPlayer)
        }

        fun refreshCustomLayout() {
            activeInstance?.updateCustomButtonsLayout()
        }
    }
}
