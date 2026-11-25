package com.seamusic

import android.content.ContentResolver
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.res.Configuration
import android.content.res.Resources
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.seamusic.core.permission.hasAudioPermission
import com.seamusic.core.permission.hasNotificationPermission
import com.seamusic.core.permission.notificationPermission
import com.seamusic.data.cache.CacheController
import com.seamusic.data.sync.LibrarySyncCoordinator
import com.seamusic.domain.model.AppLanguage
import com.seamusic.domain.model.AppSettings
import com.seamusic.domain.repository.LibraryRepository
import com.seamusic.domain.repository.SettingsRepository
import com.seamusic.playback.PlaybackConnection
import com.seamusic.ui.components.LogoLoading
import com.seamusic.ui.navigation.SeaMusicNavHost
import com.seamusic.ui.screens.permission.PermissionScreen
import com.seamusic.ui.theme.SeaMusicTheme
import com.seamusic.ui.theme.toAccentOption
import com.seamusic.ui.theme.toThemeMode
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

class MainActivity : ComponentActivity(), KoinComponent {

    private val sync: LibrarySyncCoordinator by inject()
    private val cache: CacheController by inject()
    private val library: LibraryRepository by inject()
    private val playback: PlaybackConnection by inject()

    /**
     * The audio file another app asked us to open, held until the library
     * permission is in hand so the request survives the permission screen.
     */
    private val requestedAudio = MutableStateFlow<Uri?>(null)

    /**
     * A cold start (no saved instance state) is the only launch that shows the
     * logo screen: returning from the background or a configuration change
     * must not replay it.
     */
    private val showLaunchLogo = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        showLaunchLogo.value = savedInstanceState == null
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestedAudio.value = audioUriFrom(intent)
        setContent {
            val settingsRepo: SettingsRepository = koinInject()
            val settings by settingsRepo.settings
                .collectAsStateWithLifecycle(initialValue = AppSettings())

            ProvideAppLocale(settings.language) {
                SeaMusicTheme(
                    themeMode = settings.theme.toThemeMode(),
                    accent = settings.accent.toAccentOption(),
                    dynamicColor = settings.dynamicColor,
                ) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background,
                    ) {
                        val context = LocalContext.current
                        var hasAccess by remember { mutableStateOf(context.hasAudioPermission()) }
                        val requested by requestedAudio.collectAsStateWithLifecycle()

                        val notificationLauncher = rememberLauncherForActivityResult(
                            ActivityResultContracts.RequestPermission(),
                        ) {
                            // Playback works either way; the notification is
                            // the only thing that needs this, so it is ignored.
                        }

                        // Covers the path where the user grants access from
                        // system settings and returns to the app.
                        LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
                            hasAccess = context.hasAudioPermission()
                        }

                        if (hasAccess) {
                            // Warm-up and sync are started only after the first
                            // frame is on screen, so the opening composition and
                            // the home entrance are never competing with the
                            // disk work the scan kicks off.
                            LaunchedEffect(Unit) {
                                withFrameNanos { }
                                cache.ensureArtworkFresh()
                                sync.ensureScanned()
                            }
                            LaunchedEffect(Unit) {
                                val permission = notificationPermission()
                                if (permission != null && !context.hasNotificationPermission()) {
                                    notificationLauncher.launch(permission)
                                }
                            }
                            // A file opened from another app starts playing as
                            // soon as the library is readable. The flag is
                            // cleared last so this effect is not cancelled
                            // before playback starts.
                            LaunchedEffect(requested) {
                                val uri = requested ?: return@LaunchedEffect
                                playOpenedFile(uri)
                                requestedAudio.value = null
                            }

                            LaunchGate(
                                showLogo = showLaunchLogo.value,
                                onLogoShown = { showLaunchLogo.value = false },
                            ) {
                                SeaMusicNavHost()
                            }
                        } else {
                            PermissionScreen(onGranted = { hasAccess = true })
                        }
                    }
                }
            }
        }
    }

    /** A second file opened while the app is already up is handled the same way. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        requestedAudio.value = audioUriFrom(intent)
    }

    /**
     * Resolves the tapped file to a library row and starts it. Anything the
     * library does not know about yet is scanned in once, so a freshly
     * downloaded track still plays. A URI we cannot place is ignored, leaving
     * the app on its normal screen.
     */
    private suspend fun playOpenedFile(uri: Uri) {
        val id = withContext(Dispatchers.IO) { resolveAudioId(uri) } ?: return
        var song = library.observeSong(id).first()
        if (song == null) {
            sync.rescan()
            song = library.observeSong(id).first()
        }
        song?.let { playback.play(listOf(it), it) }
    }

    private fun audioUriFrom(intent: Intent?): Uri? =
        intent?.takeIf { it.action == Intent.ACTION_VIEW }?.data

    /** Maps an opened URI to its MediaStore audio id, or null when unknown. */
    private fun resolveAudioId(uri: Uri): Long? = try {
        when {
            uri.authority == MediaStore.AUTHORITY -> uri.lastPathSegment?.toLongOrNull()
            uri.scheme == ContentResolver.SCHEME_FILE -> uri.path?.let(::idForPath)
            else -> null
        }
    } catch (@Suppress("TooGenericExceptionCaught") failure: Exception) {
        null
    }

    /** Looks a row up by path, for the file:// URIs file managers send. */
    private fun idForPath(path: String): Long? {
        // The library stores absolute paths, while some file managers hand over
        // the /sdcard alias, so the real path is tried before the file name.
        val absolute = path.replaceFirst(SDCARD_ALIAS, PRIMARY_STORAGE)
        return queryId("${MediaStore.Audio.Media.DATA} = ?", arrayOf(absolute))
            ?: queryId("${MediaStore.Audio.Media.DISPLAY_NAME} = ?", arrayOf(path.substringAfterLast('/')))
    }

    private fun queryId(selection: String, args: Array<String>): Long? = contentResolver.query(
        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
        arrayOf(MediaStore.Audio.Media._ID),
        selection,
        args,
        null,
    )?.use { cursor -> if (cursor.moveToFirst()) cursor.getLong(0) else null }
}

/**
 * Shows the launch logo for a fixed beat, then cross-fades to the home screen and
 * drops the logo from the composition entirely so it can never swallow a tap
 * meant for the bottom bar. The library scan deliberately does NOT gate this: a
 * cold start of a large library used to leave the user staring at the logo for
 * seconds, so the app now opens as soon as the first frame can be drawn.
 */
@Composable
private fun LaunchGate(
    showLogo: Boolean,
    onLogoShown: () -> Unit,
    content: @Composable () -> Unit,
) {
    var showing by remember { mutableStateOf(showLogo) }
    val startedAt = remember { SystemClock.elapsedRealtime() }

    LaunchedEffect(showLogo) {
        if (!showLogo) showing = false
    }

    LaunchedEffect(Unit) {
        if (!showing) return@LaunchedEffect
        val remaining = LOGO_MIN_MS - (SystemClock.elapsedRealtime() - startedAt)
        if (remaining > 0) delay(remaining)
        showing = false
        onLogoShown()
    }

    Crossfade(targetState = showing, animationSpec = tween(LOGO_FADE_MS), label = "launchLogo") { logo ->
        if (logo) LogoLoading() else content()
    }
}

private const val LOGO_MIN_MS = 500L
private const val LOGO_FADE_MS = 250

/**
 * Re-resolves every string resource against [language] without recreating the
 * activity: the UI is composed against a context whose resources carry the
 * chosen locale, so the language flips the moment the preference changes.
 * [AppLanguage.System] follows the device and is left untouched.
 */
@Composable
private fun ProvideAppLocale(language: AppLanguage, content: @Composable () -> Unit) {
    val locale = language.fixedLocale
    if (locale == null) {
        content()
        return
    }
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val localized = remember(context, configuration, locale) {
        LocalizedContext(context, configuration, locale)
    }
    CompositionLocalProvider(
        LocalContext provides localized,
        LocalConfiguration provides localized.resources.configuration,
    ) {
        content()
    }
}

/** The [Locale] a pinned language maps to, or null to follow the device. */
private val AppLanguage.fixedLocale: Locale?
    get() = when (this) {
        AppLanguage.System -> null
        AppLanguage.English -> Locale("en")
        AppLanguage.Indonesian -> Locale("in")
    }

/**
 * A context whose resources are configured for one locale. It stays a
 * [ContextWrapper] so anything unwrapping towards the activity still finds it.
 */
private class LocalizedContext(
    base: Context,
    configuration: Configuration,
    locale: Locale,
) : ContextWrapper(base) {

    private val localizedResources = base
        .createConfigurationContext(Configuration(configuration).apply { setLocale(locale) })
        .resources

    override fun getResources(): Resources = localizedResources
}

/** The path aliases a file manager may use, and the path the library stores. */
private const val SDCARD_ALIAS = "/sdcard/"
private const val PRIMARY_STORAGE = "/storage/emulated/0/"
