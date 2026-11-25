package com.seamusic.core.di

import com.seamusic.playback.ActiveSessionStore
import com.seamusic.playback.AudioPathMonitor
import com.seamusic.playback.Clock
import com.seamusic.playback.ExternalDacMonitor
import com.seamusic.playback.EqualizerController
import com.seamusic.playback.ListeningTracker
import com.seamusic.playback.PlaybackConnection
import com.seamusic.playback.PlaybackStateStore
import com.seamusic.playback.SharedPreferencesSessionStore
import com.seamusic.playback.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.dsl.module

/** Playback graph: one controller connection and tracker shared by the whole app. */
val playbackModule: Module = module {
    single { EqualizerController(androidContext()) }
    single { PlaybackStateStore(androidContext()) }
    single { ExternalDacMonitor(androidContext()) }
    single { AudioPathMonitor(androidContext()) }
    single<ActiveSessionStore> { SharedPreferencesSessionStore(androidContext()) }
    single<Clock> { SystemClock() }
    single {
        ListeningTracker(
            statsDao = get(),
            clock = get(),
            sessionStore = get(),
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
            songDao = get(),
        )
    }
    single { PlaybackConnection(androidContext(), get(), get(), get(), get()) }
}
