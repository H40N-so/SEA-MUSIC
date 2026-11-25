package com.seamusic.playback

import android.content.Context
import android.os.SystemClock
import android.util.Log
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.PlayerMessage
import com.seamusic.domain.repository.SettingsRepository
import com.seamusic.playback.dsp.DacDspEngine
import com.seamusic.playback.dsp.DacRenderersFactory
import com.seamusic.playback.dsp.OutputRateController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Real (overlapping) crossfade on top of the single main [ExoPlayer].
 *
 * The main player remains the only source of truth for the queue / session /
 * notification. This engine only spins up a short-lived helper player for the
 * tail of the outgoing track while the main player moves on to the next one.
 */
internal class CrossfadeEngine(
    private val context: Context,
    private val main: ExoPlayer,
    private val settingsRepo: SettingsRepository,
    private val scope: CoroutineScope,
    private val dacEngine: DacDspEngine,
    private val rateController: OutputRateController,
) {

    private var helper: ExoPlayer? = null
    private var message: PlayerMessage? = null
    private var crossfading = false
    private var crossfadeTransition = false
    private var fadeJob: Job? = null
    private var pauseStartMs: Long = 0L
    private var fadeStartMs: Long = 0L
    private var settingsJob: Job? = null
    private var prefs: com.seamusic.domain.model.AppSettings = com.seamusic.domain.model.AppSettings()

    private val listener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (crossfadeTransition) {
                crossfadeTransition = false
            } else {
                cancelCrossfade(fast = true)
                if (prefs.crossfadeSeconds > 0) {
                    scope.launch {
                        delay(10)
                        fadeInMain(300L)
                    }
                }
            }
            cancelMessage()
            scheduleRegister()
        }

        override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) {
            if (crossfading) {
                val hasNext = main.hasNextMediaItem() || main.repeatMode == Player.REPEAT_MODE_ALL
                if (!hasNext) cancelCrossfade(fast = true)
            }
            scheduleRegister()
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (!crossfading) return
            if (playWhenReady) {
                if (pauseStartMs > 0L) {
                    fadeStartMs += SystemClock.elapsedRealtime() - pauseStartMs
                    pauseStartMs = 0L
                }
                helper?.play()
            } else {
                pauseStartMs = SystemClock.elapsedRealtime()
                helper?.pause()
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (!crossfading) return
            if (isPlaying) helper?.play() else helper?.pause()
        }

        override fun onPositionDiscontinuity(oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int) {
            if (reason == Player.DISCONTINUITY_REASON_SEEK && !crossfadeTransition) {
                cancelCrossfade(fast = true)
                cancelMessage()
                scheduleRegister()
            }
        }
    }

    fun attach() {
        main.addListener(listener)
        settingsJob = scope.launch {
            settingsRepo.settings.collect { newPrefs ->
                prefs = newPrefs
                cancelMessage()
                scheduleRegister()
            }
        }
        scheduleRegister()
    }

    fun release() {
        main.removeListener(listener)
        settingsJob?.cancel()
        settingsJob = null
        cancelMessage()
        cancelCrossfade(fast = true)
        helper?.release()
        helper = null
    }

    private fun scheduleRegister() {
        scope.launch {
            // Wait briefly for duration to become available.
            repeat(20) {
                registerMessage()
                if (message != null || crossfading) return@launch
                delay(100)
            }
        }
    }

    private fun registerMessage() {
        if (crossfading) return
        cancelMessage()
        val prefs = this.prefs
        val cfSec = prefs.crossfadeSeconds
        if (cfSec <= 0) return
        if (main.mediaItemCount == 0) return
        val duration = main.duration
        if (duration == C.TIME_UNSET || duration <= 0L) return
        if (main.repeatMode == Player.REPEAT_MODE_ONE) return
        val hasNext = main.hasNextMediaItem() || main.repeatMode == Player.REPEAT_MODE_ALL
        if (!hasNext) return

        val settingMs = cfSec * 1000L
        val maxByShort = (duration * 0.4).toLong()
        var effective = min(settingMs, maxByShort)
        effective = min(effective, duration / 2)
        if (effective < 500L) return
        if (duration < 2 * effective) return

        // If already past the trigger point, fire now.
        val triggerPos = (duration - effective).coerceAtLeast(0L)
        if (main.currentPosition >= triggerPos) {
            scope.launch { onTrigger(effective) }
            return
        }

        val target = PlayerMessage.Target { _, _ -> onTrigger(effective) }
        message = main.createMessage(target)
            .setType(0)
            .setPosition(triggerPos)
            .setDeleteAfterDelivery(true)
        message?.send()
    }

    private fun cancelMessage() {
        message?.cancel()
        message = null
    }

    private fun onTrigger(fadeMs: Long) {
        if (crossfading) return
        val prefs = this.prefs
        if (prefs.crossfadeSeconds <= 0) return
        if (main.repeatMode == Player.REPEAT_MODE_ONE) return
        val hasNext = main.hasNextMediaItem() || main.repeatMode == Player.REPEAT_MODE_ALL
        if (!hasNext) return

        val duration = main.duration
        if (duration == C.TIME_UNSET || duration <= 0L) return
        var effective = fadeMs
        val maxByShort = (duration * 0.4).toLong()
        effective = min(effective, maxByShort)
        effective = min(effective, duration / 2)
        if (effective < 500L) return
        if (duration < 2 * effective) return


        // Release any stale helper.
        helper?.release()
        helper = null

        val oldItem = main.currentMediaItem ?: return
        val helperPlayer = createHelper()
        helperPlayer.setMediaItem(oldItem)
        helperPlayer.seekTo(main.currentPosition)
        val startVol = main.volume
        helperPlayer.volume = startVol
        helperPlayer.prepare()
        helperPlayer.play()

        crossfadeTransition = true
        main.volume = 0f
        try {
            main.seekToNextMediaItem()
        } catch (t: Throwable) {
            helperPlayer.release()
            helper = null
            main.volume = 1f
            crossfadeTransition = false
            return
        }

        helper = helperPlayer
        crossfading = true
        fadeStartMs = SystemClock.elapsedRealtime()
        pauseStartMs = 0L
        fadeJob = scope.launch {
            while (isActive && crossfading) {
                val elapsed = SystemClock.elapsedRealtime() - fadeStartMs
                val t = (elapsed.toFloat() / effective).coerceIn(0f, 1f)
                val fadeOut = cos(t * Math.PI / 2).toFloat()
                val fadeIn = sin(t * Math.PI / 2).toFloat()
                helperPlayer.volume = (startVol * fadeOut).coerceIn(0f, 1f)
                main.volume = (1f * fadeIn).coerceIn(0f, 1f)
                if (t >= 1f) break
                delay(16)
            }
            helperPlayer.pause()
            helperPlayer.release()
            if (helper === helperPlayer) helper = null
            main.volume = 1f
            crossfading = false
            cancelMessage()
            scheduleRegister()
        }
    }

    private fun cancelCrossfade(fast: Boolean) {
        if (!crossfading) return
        crossfading = false
        fadeJob?.cancel()
        val h = helper
        helper = null
        scope.launch {
            val startVol = main.volume
            val steps = if (fast) 6 else 10
            for (i in 1..steps) {
                delay(if (fast) 16L else 20L)
                val t = i.toFloat() / steps
                main.volume = (startVol + (1f - startVol) * t).coerceIn(0f, 1f)
                h?.volume = (h.volume * (1f - t)).coerceIn(0f, 1f)
            }
            h?.pause()
            h?.release()
            main.volume = 1f
            cancelMessage()
            scheduleRegister()
        }
    }

    private fun fadeInMain(durationMs: Long) {
        scope.launch {
            val steps = (durationMs / 16L).toInt().coerceAtLeast(5)
            main.volume = 0f
            for (i in 1..steps) {
                delay(16)
                main.volume = (i.toFloat() / steps).coerceIn(0f, 1f)
            }
            main.volume = 1f
        }
    }

    private fun createHelper(): ExoPlayer {
        val renderers = DacRenderersFactory(context, dacEngine, rateController)
            .setEnableAudioFloatOutput(true)
        val p = ExoPlayer.Builder(context, renderers)
            .setAudioAttributes(main.audioAttributes, false)
            .setHandleAudioBecomingNoisy(false)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
        p.audioSessionId = main.audioSessionId
        return p
    }
}
