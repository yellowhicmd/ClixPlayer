package com.clix.player

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import androidx.compose.runtime.mutableIntStateOf
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.DeviceInfo
import androidx.media3.common.Player
import androidx.media3.cast.CastPlayer
import androidx.media3.cast.RemoteCastPlayer
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture

@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private var exoPlayer: ExoPlayer? = null
    private var castPlayer: CastPlayer? = null
    private var sessionPlayer: Player? = null
    private var castMediaServer: ClixCastMediaServer? = null
    private var castMediaItemConverter: ClixCastMediaItemConverter? = null
    private var audioManager: AudioManager? = null
    private var audioDeviceCallback: AudioDeviceCallback? = null
    private var pausedBecauseOutputDisconnected = false
    private val stopNotificationCommand = SessionCommand(ACTION_STOP_NOTIFICATION, Bundle.EMPTY)
    private val listeningStatsHandler = Handler(Looper.getMainLooper())
    private var listeningStatsSongId: Long? = null
    private var listeningStatsLastTickElapsed = 0L
    private val listeningStatsTicker = object : Runnable {
        override fun run() {
            if (sessionPlayer?.isPlaying == true) {
                flushListeningStatsTime()
                listeningStatsHandler.postDelayed(this, LISTENING_STATS_INTERVAL_MS)
            } else {
                stopListeningStatsTracking()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()

        val prefs = getSharedPreferences("clix_player_settings", MODE_PRIVATE)
        val hiFiEnabled = prefs.getBoolean("hi_fi_mode", false)
        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(androidx.media3.common.C.AUDIO_CONTENT_TYPE_MUSIC)
                    .setUsage(androidx.media3.common.C.USAGE_MEDIA)
                    .build(),
                true
            )
            .setHandleAudioBecomingNoisy(true)
            .build()
        exoPlayer = player
        audioSessionId.intValue = player.audioSessionId
        // Keep actual renderer diagnostics available to the Device Capabilities page.
        prefs.edit()
            .putInt("exoplayer_renderer_count", player.rendererCount)
            .putInt("exoplayer_audio_renderer_count", (0 until player.rendererCount).count { index ->
                player.getRendererType(index) == C.TRACK_TYPE_AUDIO
            })
            .apply()

            applyHiFiPreferences(player, hiFiEnabled)

        player.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                Companion.audioSessionId.intValue = audioSessionId
            }
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                if (!playWhenReady) {
                    pausedBecauseOutputDisconnected = reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY &&
                        getSharedPreferences("clix_player_settings", MODE_PRIVATE).getBoolean("resume_on_headphones", false)
                }
            }
        })

        val playerForSession = createSessionPlayer(player)
        sessionPlayer = playerForSession
        playerForSession.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) syncListeningStatsTracking() else stopListeningStatsTracking()
            }
            override fun onMediaItemTransition(mediaItem: androidx.media3.common.MediaItem?, reason: Int) {
                if (playerForSession.isPlaying) syncListeningStatsTracking()
            }
            override fun onDeviceInfoChanged(deviceInfo: DeviceInfo) {
                if (deviceInfo.playbackType == DeviceInfo.PLAYBACK_TYPE_LOCAL) {
                    // The CastPlayer has completed its transfer back to ExoPlayer.
                    // Drop the previous session's LAN URLs and URI references.
                    castMediaServer?.clearRegisteredMedia()
                    castMediaItemConverter?.clearSessionMappings()
                } else {
                    // Headphone reconnect logic is only relevant to local output.
                    pausedBecauseOutputDisconnected = false
                }
            }
        })

        mediaSession = MediaSession.Builder(this, playerForSession)
            .setCallback(object : MediaSession.Callback {
                override fun onConnect(session: MediaSession, controller: MediaSession.ControllerInfo): MediaSession.ConnectionResult {
                    return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                        .setAvailableSessionCommands(
                            MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                                .add(stopNotificationCommand)
                                .build()
                        )
                        .build()
                }

                override fun onCustomCommand(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo,
                    customCommand: SessionCommand,
                    args: Bundle
                ): ListenableFuture<SessionResult> {
                    if (customCommand.customAction == ACTION_STOP_NOTIFICATION) {
                        sessionPlayer?.stop()
                        sessionPlayer?.clearMediaItems()
                        stopSelf()
                        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                    }
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_ERROR_NOT_SUPPORTED))
                }
            })
            .build()
        mediaSession?.setMediaButtonPreferences(buildNotificationButtons())
        registerAudioDeviceObserver()
    }

    private fun createSessionPlayer(localPlayer: ExoPlayer): Player {
        var server: ClixCastMediaServer? = null
        var remotePlayer: RemoteCastPlayer? = null
        return try {
            val castServer = ClixCastMediaServer(this)
            server = castServer
            val converter = ClixCastMediaItemConverter(contentResolver, castServer)
            castMediaItemConverter = converter
            val remote = RemoteCastPlayer.Builder(this)
                .setMediaItemConverter(converter)
                .build()
            remotePlayer = remote
            CastPlayer.Builder(this)
                .setLocalPlayer(localPlayer)
                .setRemotePlayer(remote)
                .build()
                .also {
                    castMediaServer = server
                    castPlayer = it
                }
        } catch (error: Exception) {
            android.util.Log.e("ClixPlayerCast", "Cast player could not be initialized; continuing with local playback", error)
            runCatching { remotePlayer?.release() }
            runCatching { server?.close() }
            castMediaItemConverter = null
            localPlayer
        }
    }

    private fun syncListeningStatsTracking() {
        val player = sessionPlayer ?: exoPlayer ?: return
        if (!player.isPlaying) {
            stopListeningStatsTracking()
            return
        }
        val songId = player.currentMediaItem?.mediaId?.toLongOrNull()?.takeIf { it > 0L }
        if (songId == null) {
            stopListeningStatsTracking()
            return
        }
        if (listeningStatsSongId != songId) {
            flushListeningStatsTime()
            listeningStatsSongId = songId
            listeningStatsLastTickElapsed = SystemClock.elapsedRealtime()
        }
        ListeningStatsStore.recordPlay(this, songId)
        listeningStatsHandler.removeCallbacks(listeningStatsTicker)
        listeningStatsHandler.postDelayed(listeningStatsTicker, LISTENING_STATS_INTERVAL_MS)
    }

    private fun flushListeningStatsTime() {
        val songId = listeningStatsSongId ?: run {
            listeningStatsLastTickElapsed = SystemClock.elapsedRealtime()
            return
        }
        val now = SystemClock.elapsedRealtime()
        val elapsed = (now - listeningStatsLastTickElapsed).coerceAtLeast(0L)
        listeningStatsLastTickElapsed = now
        if (elapsed > 0L) ListeningStatsStore.addListeningTime(this, songId, elapsed)
    }

    private fun stopListeningStatsTracking() {
        listeningStatsHandler.removeCallbacks(listeningStatsTicker)
        if (listeningStatsSongId != null) flushListeningStatsTime()
        listeningStatsSongId = null
        listeningStatsLastTickElapsed = 0L
    }

    private fun applyHiFiPreferences(player: ExoPlayer, enabled: Boolean) {
        val base = player.trackSelectionParameters
        val offload = TrackSelectionParameters.AudioOffloadPreferences.Builder()
            .setAudioOffloadMode(
                if (enabled) TrackSelectionParameters.AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_ENABLED
                else TrackSelectionParameters.AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_DISABLED
            )
            .setIsGaplessSupportRequired(true)
            .setIsSpeedChangeSupportRequired(true)
            .build()
        player.trackSelectionParameters = base.buildUpon()
            .setForceHighestSupportedBitrate(enabled)
            .setAudioOffloadPreferences(offload)
            .build()
    }

    private fun buildNotificationButtons(): List<CommandButton> {
        val stop = CommandButton.Builder(CommandButton.ICON_UNDEFINED)
            .setCustomIconResId(R.drawable.ic_notification_close)
            .setDisplayName("Stop")
            .setSessionCommand(stopNotificationCommand)
            .setSlots(CommandButton.SLOT_FORWARD_SECONDARY)
            .build()
        val repeatOff = CommandButton.Builder(CommandButton.ICON_REPEAT_OFF)
            .setDisplayName("Repeat off")
            .setPlayerCommand(Player.COMMAND_SET_REPEAT_MODE, Player.REPEAT_MODE_OFF)
            .setSlots(CommandButton.SLOT_OVERFLOW)
            .build()
        val repeatOne = CommandButton.Builder(CommandButton.ICON_REPEAT_ONE)
            .setDisplayName("Repeat current")
            .setPlayerCommand(Player.COMMAND_SET_REPEAT_MODE, Player.REPEAT_MODE_ONE)
            .setSlots(CommandButton.SLOT_OVERFLOW)
            .build()
        val repeatAll = CommandButton.Builder(CommandButton.ICON_REPEAT_ALL)
            .setDisplayName("Repeat all")
            .setPlayerCommand(Player.COMMAND_SET_REPEAT_MODE, Player.REPEAT_MODE_ALL)
            .setSlots(CommandButton.SLOT_OVERFLOW)
            .build()
        val shuffle = CommandButton.Builder(CommandButton.ICON_SHUFFLE_ON)
            .setDisplayName("Toggle shuffle")
            .setPlayerCommand(Player.COMMAND_SET_SHUFFLE_MODE)
            .setSlots(CommandButton.SLOT_OVERFLOW)
            .build()
        return listOf(stop, repeatOff, repeatOne, repeatAll, shuffle)
    }

    private fun registerAudioDeviceObserver() {
        val manager = getSystemService(AUDIO_SERVICE) as AudioManager
        audioManager = manager
        val callback = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
                if (!getSharedPreferences("clix_player_settings", MODE_PRIVATE).getBoolean("resume_on_headphones", false)) return
                if (!pausedBecauseOutputDisconnected) return
                val relevant = addedDevices.any { it.isSink && isHeadphoneLike(it.type) }
                if (relevant) {
                    sessionPlayer?.play()
                    pausedBecauseOutputDisconnected = false
                }
            }
            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
                val localOutputActive = sessionPlayer?.deviceInfo?.playbackType == DeviceInfo.PLAYBACK_TYPE_LOCAL
                if (localOutputActive && sessionPlayer?.isPlaying == true &&
                    removedDevices.any { it.isSink && isHeadphoneLike(it.type) }
                ) {
                    pausedBecauseOutputDisconnected = true
                }
            }
        }
        audioDeviceCallback = callback
        manager.registerAudioDeviceCallback(callback, null)
    }

    private fun isHeadphoneLike(type: Int): Boolean = when (type) {
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
        AudioDeviceInfo.TYPE_WIRED_HEADSET,
        AudioDeviceInfo.TYPE_USB_HEADSET,
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> true
        else -> false
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val prefs = getSharedPreferences("clix_player_settings", MODE_PRIVATE)
        if (!prefs.getBoolean("keep_playing_after_close", true)) {
            sessionPlayer?.stop()
            sessionPlayer?.clearMediaItems()
            stopSelf()
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        stopListeningStatsTracking()
        audioDeviceCallback?.let { callback -> audioManager?.unregisterAudioDeviceCallback(callback) }
        audioDeviceCallback = null
        audioManager = null
        ClixEqualizerEffect.release()
        ClixAuxiliaryAudioEffects.release()
        mediaSession?.release()
        mediaSession = null
        if (castPlayer != null) {
            castPlayer?.release()
            castPlayer = null
        } else {
            exoPlayer?.release()
        }
        sessionPlayer = null
        exoPlayer = null
        castMediaItemConverter?.clearSessionMappings()
        castMediaItemConverter = null
        castMediaServer?.close()
        castMediaServer = null
        audioSessionId.intValue = 0
        super.onDestroy()
    }

    companion object {
        private const val LISTENING_STATS_INTERVAL_MS = 30_000L
        const val ACTION_STOP_NOTIFICATION = "com.clix.player.STOP_NOTIFICATION"
        val audioSessionId = mutableIntStateOf(0)
    }
}
