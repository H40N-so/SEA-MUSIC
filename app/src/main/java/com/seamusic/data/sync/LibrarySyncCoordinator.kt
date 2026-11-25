package com.seamusic.data.sync

import android.content.Context
import android.os.Build
import android.provider.MediaStore
import com.seamusic.core.permission.hasAudioPermission
import com.seamusic.domain.repository.ArtworkRepository
import com.seamusic.domain.repository.LibraryRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Owns the MediaStore sync. Being a singleton means the automatic scan happens
 * once per process no matter which screen opens first, while the explicit
 * "Rescan library" action stays available on demand.
 *
 * A scan is never attempted without audio permission: the mirror would come
 * back empty and the reconciliation would treat the whole library as deleted.
 */
class LibrarySyncCoordinator(
    private val context: Context,
    private val library: LibraryRepository,
    private val artwork: ArtworkRepository,
) {

    sealed interface State {
        data object Idle : State
        data object Scanning : State
        data class Complete(val songCount: Int) : State
        data class Failed(val reason: String?) : State
        data object PermissionRequired : State
    }

    private val mutex = Mutex()
    private var hasScanned = false

    private val _state = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = _state.asStateFlow()

    /** Scans once per process, then becomes a no-op. */
    suspend fun ensureScanned() = scan(onlyIfNeverScanned = true)

    /** Always scans; backs the user-facing rescan action. */
    suspend fun rescan() = scan(onlyIfNeverScanned = false)

    private suspend fun scan(onlyIfNeverScanned: Boolean) {
        mutex.withLock {
            if (onlyIfNeverScanned && hasScanned) return
            if (!context.hasAudioPermission()) {
                _state.value = State.PermissionRequired
                return
            }
            // The automatic start-up scan is skipped when MediaStore has not
            // changed since the last successful mirror. Reading our own database
            // and re-querying every audio row on each cold start is what made the
            // app feel like it scanned forever, and it is pure waste when nothing
            // was added or removed since. An explicit rescan always runs.
            if (onlyIfNeverScanned && mirrorIsCurrent()) {
                hasScanned = true
                _state.value = State.Complete(library.songCount.first())
                return
            }
            hasScanned = true
            _state.value = State.Scanning
            // Put every cover we already know about into memory before any list
            // renders, so scrolling resolves from a map instead of querying per row.
            artwork.warmCache()
            library.refresh()
                .onSuccess { count ->
                    rememberGeneration()
                    _state.value = State.Complete(count)
                    // Newly added albums get their cover fetched (and kept on
                    // disk) right away, so the UI never pays for it later.
                    artwork.prefetchAlbumArt()
                }
                .onFailure { _state.value = State.Failed(it.message) }
        }
    }

    /**
     * True when the device still holds songs and MediaStore's generation counter
     * matches the one stored after the last scan. A generation bump is the
     * system's own signal that something was added, updated or removed, so it is
     * cheaper and more accurate than diffing the tables ourselves. Below API 30
     * the counter does not exist, so the scan simply runs as before.
     */
    private suspend fun mirrorIsCurrent(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        if (library.songCount.first() == 0) return false
        val stored = prefs().getString(KEY_GENERATION, null) ?: return false
        val current = runCatching {
            MediaStore.getGeneration(context, MediaStore.VOLUME_EXTERNAL)
        }.getOrNull() ?: return false
        return stored == current.toString()
    }

    /** Records the generation the mirror now reflects, for the next cold start. */
    private fun rememberGeneration() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        val current = runCatching {
            MediaStore.getGeneration(context, MediaStore.VOLUME_EXTERNAL)
        }.getOrNull() ?: return
        prefs().edit().putString(KEY_GENERATION, current.toString()).apply()
    }

    private fun prefs() = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private companion object {
        const val PREFS = "library_sync"
        const val KEY_GENERATION = "media_store_generation"
    }
}
