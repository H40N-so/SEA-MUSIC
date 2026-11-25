package com.seamusic.playback

import android.app.PendingIntent
import android.content.Intent
import android.util.Log
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.seamusic.MainActivity
import com.seamusic.domain.model.DacSimulator
import com.seamusic.domain.model.DacState
import com.seamusic.domain.repository.SettingsRepository
import com.seamusic.playback.dsp.DacDspEngine
import com.seamusic.playback.dsp.DacProfile
import com.seamusic.playback.dsp.DacRenderersFactory
import com.seamusic.playback.dsp.OutputRateController
import com.seamusic.playback.dsp.toProfile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import org.koin.core.context.GlobalContext
import android.os.SystemClock

/**
 * Hosts the single [ExoPlayer] and its [MediaSession]. The service is what makes
 * playback survive the activity: the session drives the foreground notification,
 * lock-screen controls and hardware transport buttons, and ExoPlayer's audio
 * attributes give us audio focus (pause on call, duck on notification) and the
 * becoming-noisy pause for free.
 */
@UnstableApi
class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private var tracker: ListeningTracker? = null
    private var player: ExoPlayer? = null
    private var audioPathMonitor: AudioPathMonitor? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** Lives as long as the player it voices, so the two are always in step. */
    private val dacEngine = DacDspEngine()

    /** The output rate the user asked for; read by the sink on every configure. */
    private val rateController = OutputRateController()

    /** The recipe currently pushed to the sink; re-applied on session/track changes. */
    @Volatile private var dacProfile: DacProfile? = null

    /** Underrun bookkeeping for the "resampler cannot keep up" safety valve. */
    private var underrunWindowStartMs = 0L
    private var underrunCount = 0

    private var dacMonitorRef: ExternalDacMonitor? = null
    private var settingsRef: SettingsRepository? = null
    private var crossfadeEngine: CrossfadeEngine? = null

    override fun onCreate() {
        super.onCreate()

        val koin = GlobalContext.getOrNull()
        val equalizer = koin?.getOrNull<EqualizerController>()

        // Hi-res playback needs the 32-bit float PCM path: with it on, the
        // decoder's output keeps its full bit depth and each track is rendered
        // at its own sample rate instead of being flattened to 16-bit / 48 kHz.
        // The sink then asks AudioTrack for the source format, so 24-bit / 96
        // kHz FLAC reaches the device's DAC untouched wherever the hardware
        // supports it (and downsamples gracefully where it does not). The DAC
        // voicing rides along inside that sink, which is why it survives the
        // float path that bypasses the audio-processor chain.
        val renderers = DacRenderersFactory(this, dacEngine, rateController)
            .setEnableAudioFloatOutput(true)

        val player = ExoPlayer.Builder(this, renderers)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus = */ true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
        this.player = player

        // Read-only telemetry for the "Audio output" screen. It observes the
        // decoder and AudioTrack allocations and never touches the stream.
        audioPathMonitor = koin?.getOrNull<AudioPathMonitor>()?.also { it.attach(player) }

        // Render on the session the equalizer is bound to, so the effect applies
        // to playback without touching the rest of the system's audio.
        equalizer?.let { player.audioSessionId = it.audioSessionId }

        tracker = koin?.getOrNull<ListeningTracker>()
        tracker?.attachPlayer(player)

        // The sink is rebuilt/rebound across sessions and track changes; push
        // the current recipe again so the voicing never silently disappears.
        player.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                dacEngine.setProfile(activeDacProfile())
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                dacEngine.setProfile(activeDacProfile())
            }

            override fun onTracksChanged(tracks: androidx.media3.common.Tracks) {
            }
        })

        // Safety valve: if resampling cannot keep up, repeat underruns turn it
        // back off and the user is told, rather than getting permanent stutter.
        player.addAnalyticsListener(object : AnalyticsListener {
            override fun onAudioUnderrun(
                eventTime: AnalyticsListener.EventTime,
                bufferSize: Int,
                bufferSizeMs: Long,
                elapsedSinceLastFeedMs: Long,
            ) {
                val now = SystemClock.elapsedRealtime()
                if (now - underrunWindowStartMs > UNDERRUN_WINDOW_MS) {
                    underrunWindowStartMs = now
                    underrunCount = 0
                }
                underrunCount++
                if (rateController.targetRateHz != null &&
                    underrunCount >= UNDERRUN_LIMIT
                ) {
                    underrunCount = 0
                    rateController.targetRateHz = null
                    dacMonitorRef?.notifyResamplerDisabled()
                    scope.launch { settingsRef?.setDacOutputRateHz(null) }
                }
            }
        })

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivity())
            .build()

        // Gapless lives on ExoPlayer itself, which a MediaController cannot
        // reach, so the service applies the preference directly and keeps it in
        // sync as the user flips it. The DAC voicing is pushed the same way:
        // the sink owns no preference of its own, it only ever follows the
        // settings stream, and the DAC-only presets additionally follow whether
        // an external converter is actually plugged in. Everything else is
        // driven from the connection.
        val dacMonitor = koin?.getOrNull<ExternalDacMonitor>()
        dacMonitorRef = dacMonitor
        val dacState = dacMonitor?.state ?: MutableStateFlow(DacState())
        koin?.getOrNull<SettingsRepository>()?.let { settings ->
            settingsRef = settings
            val engine = CrossfadeEngine(this@PlaybackService, player, settings, scope, dacEngine, rateController)
            crossfadeEngine = engine
            engine.attach()
            scope.launch {
                var lastEnabled = false
                var lastConnected = dacState.value.connected
                var lastRate: Int? = null
                combine(settings.settings, dacState) { prefs, dac -> prefs to dac }
                    .collect { (prefs, dac) ->
                        // Without a DAC the stored switch must not stay on, or
                        // plugging one in later would look auto-enabled. Only
                        // an actual unplug while active raises the snackbar.
                        if (DacSimulator.shouldForceOff(prefs.dacSimulatorEnabled, dac.connected)) {
                            if (DacSimulator.shouldDisableOnUnplug(
                                    lastEnabled,
                                    lastConnected,
                                    dac.connected,
                                )
                            ) {
                                dacMonitor?.notifyUnpluggedWhileActive()
                            }
                            settings.setDacSimulatorEnabled(false)
                        }
                        player.setPauseAtEndOfMediaItems(!prefs.gapless)
                        val active = DacSimulator.isEffectActive(
                            prefs.dacSimulatorEnabled,
                            dac.connected,
                        )
                        val profile = if (active) prefs.dacPreset.toProfile() else null
                        dacProfile = profile
                        dacEngine.setProfile(activeDacProfile())

                        // Output rate is independent of the voicing switch: the
                        // sink picks it up on the next configure. A change while
                        // a track is loaded needs a nudge to re-run configure.
                        val rate = prefs.dacOutputRateHz
                        if (rate != lastRate) {
                            val hadMedia = player.mediaItemCount > 0
                            rateController.targetRateHz = rate
                            lastRate = rate
                            if (hadMedia) player.seekTo(player.currentPosition)
                        }

                        lastEnabled = prefs.dacSimulatorEnabled
                        lastConnected = dac.connected
                    }
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    private fun activeDacProfile(): DacProfile? = dacProfile

    /**
     * Swiping the app off the recents list stops the service only when nothing
     * is actually playing, so a paused-but-queued track keeps its session.
     */
    override fun onTaskRemoved(rootIntent: Intent?) {
        scope.launch { tracker?.flushNow() }
        val player = mediaSession?.player ?: return
        val idle = !player.playWhenReady ||
            player.mediaItemCount == 0 ||
            player.playbackState == Player.STATE_ENDED
        if (idle) stopSelf()
    }

    override fun onDestroy() {
        crossfadeEngine?.release()
        crossfadeEngine = null
        tracker?.detachPlayer()
        tracker = null
        player?.let { audioPathMonitor?.detach(it) }
        audioPathMonitor = null
        player = null
        scope.cancel()
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        super.onDestroy()
    }

    private fun sessionActivity(): PendingIntent = PendingIntent.getActivity(
        this,
        0,
        Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private companion object {
        const val UNDERRUN_WINDOW_MS = 8_000L
        const val UNDERRUN_LIMIT = 4
    }
}
