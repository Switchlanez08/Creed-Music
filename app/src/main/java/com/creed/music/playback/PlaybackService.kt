package com.creed.music

import android.app.PendingIntent
import android.content.Intent
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture

@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null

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

        mediaSession = MediaSession.Builder(this, createSessionPlayer(rawPlayer))
            .setSessionActivity(pendingIntent)
            .setCallback(MediaSessionCallback())
            .setCustomLayout(buildCustomButtons())
            .build()

        activeInstance = this
    }

    private fun buildCustomButtons(): List<CommandButton> {
        val currentId = PlayerManager.currentTrack?.id
        val isFav = currentId != null && JellyfinManager.isTrackFavorite(currentId)
        val isShuffled = PlayerManager.isShuffleEnabled

        val favoriteButton = CommandButton.Builder(
            if (isFav) CommandButton.ICON_STAR_FILLED else CommandButton.ICON_STAR_UNFILLED
        )
            .setDisplayName(if (isFav) "Unfavorite" else "Favorite")
            .setSessionCommand(SessionCommand(CMD_TOGGLE_FAVORITE, Bundle.EMPTY))
            .build()

        val shuffleButton = CommandButton.Builder(
            if (isShuffled) CommandButton.ICON_SHUFFLE_ON else CommandButton.ICON_SHUFFLE_OFF
        )
            .setDisplayName(if (isShuffled) "Shuffle On" else "Shuffle Off")
            .setSessionCommand(SessionCommand(CMD_TOGGLE_SHUFFLE, Bundle.EMPTY))
            .build()

        return listOf(favoriteButton, shuffleButton)
    }

    fun updateCustomButtonsLayout() {
        val session = mediaSession ?: return
        session.setCustomLayout(buildCustomButtons())
        onUpdateNotification(session, true)
    }


    private inner class MediaSessionCallback : MediaSession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo
        ): MediaSession.ConnectionResult {
            val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                .add(SessionCommand(CMD_TOGGLE_FAVORITE, Bundle.EMPTY))
                .add(SessionCommand(CMD_TOGGLE_SHUFFLE, Bundle.EMPTY))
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
            }
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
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
                    .add(Player.COMMAND_GET_DEVICE_VOLUME)
                    .add(Player.COMMAND_SET_DEVICE_VOLUME)
                    .add(Player.COMMAND_SET_DEVICE_VOLUME_WITH_FLAGS)
                    .add(Player.COMMAND_ADJUST_DEVICE_VOLUME)
                    .add(Player.COMMAND_ADJUST_DEVICE_VOLUME_WITH_FLAGS)
                    .build()
            }

            override fun isCommandAvailable(command: Int): Boolean {
                return when (command) {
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

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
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
        mediaSession?.run {
            release()
            mediaSession = null
        }
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "creed_playback_channel"
        private const val CMD_TOGGLE_FAVORITE = "com.example.myapplication.TOGGLE_FAVORITE"
        private const val CMD_TOGGLE_SHUFFLE = "com.example.myapplication.TOGGLE_SHUFFLE"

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
