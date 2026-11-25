package com.seamusic.ui.navigation

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.seamusic.R
import com.seamusic.domain.model.Song
import com.seamusic.playback.PlaybackConnection
import com.seamusic.ui.components.SongInfoController
import com.seamusic.ui.components.SongInfoSheet
import com.seamusic.ui.screens.library.AlbumDetailScreen
import com.seamusic.ui.screens.library.AlbumsScreen
import com.seamusic.ui.screens.library.ArtistDetailScreen
import com.seamusic.ui.screens.library.ArtistsScreen
import com.seamusic.ui.screens.library.HomeScreen
import com.seamusic.ui.screens.library.LikedSongsScreen
import com.seamusic.ui.screens.library.SongsScreen
import com.seamusic.ui.screens.nowplaying.PlayerSheet
import com.seamusic.ui.screens.nowplaying.PlayerTab
import com.seamusic.ui.screens.playlist.PlaylistDetailScreen
import com.seamusic.ui.screens.playlist.PlaylistsScreen
import com.seamusic.ui.screens.recap.RecapScreen
import com.seamusic.ui.screens.search.SearchScreen
import com.seamusic.ui.screens.settings.SettingsScreen
import com.seamusic.ui.theme.LocalBottomOverlayPadding
import com.seamusic.ui.theme.SeaSpacing
import com.seamusic.ui.theme.albumBehindEnter
import com.seamusic.ui.theme.albumBehindExit
import com.seamusic.ui.theme.albumEnter
import com.seamusic.ui.theme.albumExit
import com.seamusic.ui.theme.drillEnter
import com.seamusic.ui.theme.drillExit
import com.seamusic.ui.theme.drillPopEnter
import com.seamusic.ui.theme.drillPopExit
import com.seamusic.ui.theme.tabCrossfade
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

@Composable
fun SeaMusicNavHost(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
    playback: PlaybackConnection = koinInject(),
    songInfo: SongInfoController = koinInject(),
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val onMain = currentDestination?.hierarchy?.any { it.hasRoute(MainRoute::class) } == true
    // Settings is a full-page list with no player context, so the floating card
    // is kept out of it entirely rather than hovering over the preferences.
    val onSettings = currentDestination?.hierarchy?.any { it.hasRoute(SettingsRoute::class) } == true
    val playbackState by playback.state.collectAsStateWithLifecycle()
    val hasCurrent = playbackState.hasCurrent

    // The player is an overlay rather than a route: one shared 0..1 progress is
    // the single source of truth for the sheet's position, the artwork, the
    // chrome and the bottom bar, so they can never drift apart. Its settled state
    // is saved so rotation keeps it exactly where the user left it.
    var expanded by rememberSaveable { mutableStateOf(false) }
    val progress = remember { Animatable(if (expanded) 1f else 0f) }

    // Whether the Up next / Lyrics panel is open inside the sheet, and which of
    // the two tabs it is showing. Held next to [expanded] so both survive
    // rotation together, and so back handling has a settled boolean to read
    // instead of an animation value.
    var panelOpen by rememberSaveable { mutableStateOf(false) }
    var panelTabIndex by rememberSaveable { mutableStateOf(0) }

    // Which library page the bottom bar is showing. Tabs are switched by a plain
    // crossfade (below), never by navigation, so a tab change can never overlap
    // with a drill-down slide.
    var selectedTab by rememberSaveable { mutableStateOf(0) }

    // The album grid's scroll position lives here, above the nav graph, instead
    // of inside AlbumsScreen. The grid screen is disposed while an album detail
    // is open, so a state that dies with it would come back late — after the
    // first frame — and the returning cover would have no cell to fly into. Held
    // here, the recreated grid measures at the right offset on frame one.
    val albumsGridState = rememberLazyGridState()

    // A sheet owned by a screen (the song picker, for one) is composed inside
    // the shell, so the floating player card — which is drawn above the shell —
    // would sit right on top of it. The current screen reports here, and the card
    // tucks itself away for as long as a sheet is up.
    var sheetOpen by remember { mutableStateOf(false) }

    // Where the floating card rests: a gap above the bottom bar on the tabs, and
    // the same gap above the system bar on the detail screens where the bar is
    // gone, so it never touches the screen edge. [bottomInset] is the distance
    // from the screen bottom to the card's bottom edge, which is the only thing
    // the sheet needs to know to place itself at rest.
    val cardGap = 8.dp
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    // The card's resting distance from the screen bottom grows by the bottom
    // bar's height on the tab pages and drops back once a detail screen takes
    // the bar away. It is animated so the mini player glides down/up with the
    // bar instead of snapping to its new spot when the destination changes.
    val bottomInset by animateDpAsState(
        targetValue = navInset + cardGap + if (onMain) SeaBottomBarHeight else 0.dp,
        animationSpec = tween(BAR_ANIM_MS),
        label = "bottom-inset",
    )

    // The room the floating card takes up, published to every scrolling screen so
    // its last row can always clear the card. It is zero while nothing is
    // playing, so a list is only ever padded by exactly what covers it, and it is
    // animated so the content rides up with the card instead of jumping.
    val overlayHeight by animateDpAsState(
        targetValue = if (hasCurrent && !onSettings) cardGap + SeaSpacing.miniPlayerHeight else 0.dp,
        animationSpec = tween(PLAYER_ANIM_MS),
        label = "bottom-overlay",
    )

    // Nothing to play means no sheet: snap it shut so it cannot reappear open.
    LaunchedEffect(hasCurrent) {
        if (!hasCurrent) {
            expanded = false
            panelOpen = false
            progress.snapTo(0f)
        }
    }

    // The panel can only exist while the sheet is expanded; if the sheet
    // collapses, drop the panel with it so no layer is ever left behind.
    LaunchedEffect(expanded) {
        if (!expanded) panelOpen = false
    }

    val play: (List<Song>, Song) -> Unit = { queue, start -> playback.play(queue, start) }

    val playerVisible = hasCurrent && !sheetOpen && !onSettings

    // The shell is the root of the graph: once the system has nothing left to
    // pop, back is ours to handle. A press on any other tab steps back to
    // Home; a press already there arms the exit, and a second press within
    // the window actually leaves — so a stray tap never closes the app outright.
    // The sheet's own handlers are composed after this one, so a back with the
    // player or a panel open is still consumed there first.
    val activity = LocalContext.current.findActivity()
    val exitMessage = stringResource(R.string.back_press_again)
    val snackbarHostState = remember { SnackbarHostState() }
    val backScope = rememberCoroutineScope()
    var lastBackAt by remember { mutableStateOf(0L) }

    BackHandler {
        when {
            selectedTab != HOME_TAB -> {
                selectedTab = HOME_TAB
                lastBackAt = 0L
            }

            System.currentTimeMillis() - lastBackAt < DOUBLE_BACK_MS -> activity?.finish()

            else -> {
                lastBackAt = System.currentTimeMillis()
                backScope.launch {
                    // Replace any notice still on screen so the prompt always
                    // lands the instant the first press is made.
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar(
                        message = exitMessage,
                        duration = SnackbarDuration.Short,
                    )
                }
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            bottomBar = {
                // The bar is kept in the tree and slides down/up instead of being
                // added and removed outright. Because AnimatedVisibility also
                // animates its own height, the shell's bottom inset shrinks and
                // grows in step, so nothing flickers when a detail screen takes
                // the bar away or hands it back.
                AnimatedVisibility(
                    visible = onMain,
                    enter = slideInVertically(animationSpec = tween(BAR_ANIM_MS)) { it } +
                        fadeIn(animationSpec = tween(BAR_ANIM_MS)),
                    exit = slideOutVertically(animationSpec = tween(BAR_ANIM_MS)) { it } +
                        fadeOut(animationSpec = tween(BAR_ANIM_MS)),
                    label = "bottom-bar",
                ) {
                    val selected = TopLevelDestination.entries[selectedTab]
                    SeaBottomBar(
                        destinations = TopLevelDestination.entries,
                        isSelected = { it == selected },
                        onSelect = { tab -> selectedTab = TopLevelDestination.entries.indexOf(tab) },
                        // The bar slides down off screen as the sheet rises. The
                        // read is in the layer phase, so it never recomposes.
                        modifier = Modifier.graphicsLayer {
                            translationY = progress.value * size.height
                        },
                    )
                }
            },
        ) { innerPadding ->
            // Every scrolling screen reads the floating card's height from here
            // and pads its own content by it, so the last row can always scroll
            // clear of the card no matter which screen is showing.
            CompositionLocalProvider(LocalBottomOverlayPadding provides overlayHeight) {
                NavHost(
                    navController = navController,
                    startDestination = MainRoute,
                    // Screens own their top inset through their own app bar; the
                    // shell reserves room for the bars only — the card's room is
                    // added by each screen through [LocalBottomOverlayPadding].
                    modifier = Modifier.padding(
                        bottom = innerPadding.calculateBottomPadding(),
                    ),
                    // One drill-down system for every destination: pushing slides
                    // the new screen in from the right, going back is the exact
                    // mirror. The album detail is the one destination with its own
                    // flavour: it slides in at full width over an opaque surface
                    // while the screen it covers drifts and dims behind it, then
                    // reverses on the way back. Everything else keeps the mirror.
                    enterTransition = {
                        if (targetState.destination.hasRoute(AlbumDetailRoute::class)) {
                            albumEnter()
                        } else {
                            drillEnter()
                        }
                    },
                    exitTransition = {
                        if (targetState.destination.hasRoute(AlbumDetailRoute::class)) {
                            albumBehindExit()
                        } else {
                            drillExit()
                        }
                    },
                    popEnterTransition = {
                        if (initialState.destination.hasRoute(AlbumDetailRoute::class)) {
                            if (targetState.destination.hasRoute(MainRoute::class)) {
                                albumBehindEnter()
                            } else {
                                drillPopEnter()
                            }
                        } else {
                            drillPopEnter()
                        }
                    },
                    popExitTransition = {
                        if (initialState.destination.hasRoute(AlbumDetailRoute::class)) {
                            albumExit()
                        } else {
                            drillPopExit()
                        }
                    },
                ) {
                    composable<MainRoute> {
                        MainTabs(
                            selectedTab = selectedTab,
                            navController = navController,
                            play = play,
                            albumsGridState = albumsGridState,
                        )
                    }
                    composable<SettingsRoute> {
                        SettingsScreen(onBack = { navController.backGuarded() })
                    }
                    composable<RecapRoute> {
                        RecapScreen(
                            onBack = { navController.backGuarded() },
                            onPlay = play,
                            onOpenAlbum = { navController.navigateGuarded(AlbumDetailRoute(it)) },
                            onOpenArtist = { navController.navigateGuarded(ArtistDetailRoute(it)) },
                        )
                    }
                    composable<ArtistsRoute> {
                        ArtistsScreen(
                            onArtistClick = { navController.navigateGuarded(ArtistDetailRoute(it)) },
                            onBack = { navController.backGuarded() },
                        )
                    }
                    composable<LikedSongsRoute> {
                        LikedSongsScreen(
                            onBack = { navController.backGuarded() },
                            onPlay = play,
                            onOpenAlbum = { navController.navigateGuarded(AlbumDetailRoute(it)) },
                            onOpenArtist = { navController.navigateGuarded(ArtistDetailRoute(it)) },
                        )
                    }
                    composable<AlbumDetailRoute> { entry ->
                        val route = entry.toRoute<AlbumDetailRoute>()
                        AlbumDetailScreen(
                            albumId = route.albumId,
                            onBack = { navController.backGuarded() },
                            onPlay = play,
                            onOpenArtist = { navController.navigateGuarded(ArtistDetailRoute(it)) },
                        )
                    }
                    composable<ArtistDetailRoute> { entry ->
                        val route = entry.toRoute<ArtistDetailRoute>()
                        ArtistDetailScreen(
                            artistId = route.artistId,
                            onBack = { navController.backGuarded() },
                            onPlay = play,
                            onOpenAlbum = { navController.navigateGuarded(AlbumDetailRoute(it)) },
                        )
                    }
                    composable<PlaylistDetailRoute> { entry ->
                        val route = entry.toRoute<PlaylistDetailRoute>()
                        PlaylistDetailScreen(
                            playlistId = route.playlistId,
                            onBack = { navController.backGuarded() },
                            onPlay = play,
                            onOpenAlbum = { navController.navigateGuarded(AlbumDetailRoute(it)) },
                            onOpenArtist = { navController.navigateGuarded(ArtistDetailRoute(it)) },
                            onSheetOpenChange = { sheetOpen = it },
                        )
                    }
                }
            }
        }

        // The one player surface, drawn on top of both the pages and the bar. It
        // rises into view the moment a track is loaded and eases back down when
        // the queue empties; because it stays an overlay, the screens keep
        // sliding underneath it while it is on screen.
        AnimatedVisibility(
            visible = playerVisible,
            enter = slideInVertically(animationSpec = tween(PLAYER_ANIM_MS)) { it },
            exit = slideOutVertically(animationSpec = tween(PLAYER_ANIM_MS)) { it },
            label = "player-surface",
        ) {
            PlayerSheet(
                progress = progress,
                expanded = expanded,
                onExpandedChange = { expanded = it },
                panelOpen = panelOpen,
                panelTab = PlayerTab.entries[panelTabIndex],
                onPanelOpenChange = { panelOpen = it },
                onPanelTabChange = { panelTabIndex = it.ordinal },
                bottomInset = bottomInset,
                onOpenAlbum = { navController.navigateGuarded(AlbumDetailRoute(it)) },
                onOpenArtist = { navController.navigateGuarded(ArtistDetailRoute(it)) },
            )
        }

        // One host for the Song Info sheet so any row can open it.
        songInfo.song.collectAsStateWithLifecycle().value?.let { song ->
            SongInfoSheet(song = song, onDismiss = songInfo::hide)
        }

        // The exit prompt is the last child, so it paints above the player card
        // and the bar. It is lifted clear of whatever rests at the bottom — the
        // bar, and the floating card when one is showing — so the notice is
        // never hidden behind them.
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = SeaSpacing.gutter)
                .padding(
                    bottom = bottomInset +
                        if (playerVisible) SeaSpacing.miniPlayerHeight + cardGap else 0.dp,
                ),
        )
    }
}

/**
 * The five library pages, switched by a short crossfade. Each page keeps its own
 * scroll position while off screen.
 */
@Composable
private fun MainTabs(
    selectedTab: Int,
    navController: NavHostController,
    play: (List<Song>, Song) -> Unit,
    albumsGridState: LazyGridState,
) {
    val stateHolder = rememberSaveableStateHolder()

    Crossfade(
        targetState = selectedTab,
        animationSpec = tabCrossfade(),
        label = "main-tab",
    ) { page ->
        stateHolder.SaveableStateProvider(page) {
            when (TopLevelDestination.entries[page]) {
                TopLevelDestination.Home -> HomeScreen(
                    onOpenLikedSongs = { navController.navigateGuarded(LikedSongsRoute) },
                    onOpenArtists = { navController.navigateGuarded(ArtistsRoute) },
                    onOpenSettings = { navController.navigateGuarded(SettingsRoute) },
                    onOpenRecap = { navController.navigateGuarded(RecapRoute) },
                    onPlay = play,
                    onOpenAlbum = { navController.navigateGuarded(AlbumDetailRoute(it)) },
                    onOpenArtist = { navController.navigateGuarded(ArtistDetailRoute(it)) },
                )

                TopLevelDestination.Songs -> SongsScreen(
                    onPlay = play,
                    onOpenAlbum = { navController.navigateGuarded(AlbumDetailRoute(it)) },
                    onOpenArtist = { navController.navigateGuarded(ArtistDetailRoute(it)) },
                )

                TopLevelDestination.Albums -> AlbumsScreen(
                    onAlbumClick = { navController.navigateGuarded(AlbumDetailRoute(it)) },
                    gridState = albumsGridState,
                )

                TopLevelDestination.Playlists -> PlaylistsScreen(
                    onPlaylistClick = { navController.navigateGuarded(PlaylistDetailRoute(it)) },
                )

                TopLevelDestination.Search -> SearchScreen(
                    onPlay = play,
                    onOpenAlbum = { navController.navigateGuarded(AlbumDetailRoute(it)) },
                    onOpenArtist = { navController.navigateGuarded(ArtistDetailRoute(it)) },
                )
            }
        }
    }
}

/**
 * Navigation is only allowed once the current screen has settled. During a
 * transition the current entry is not yet RESUMED, so a fast double tap can
 * never stack a second transition on top of the first.
 */
private fun NavHostController.navigateGuarded(route: Any) {
    if (currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED) {
        navigate(route)
    }
}

/** Back is guarded the same way so a double tap cannot pop two screens. */
private fun NavHostController.backGuarded() {
    if (currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED) {
        popBackStack()
    }
}

/** How long the floating card takes to slide in or out when playback starts or stops. */
private const val PLAYER_ANIM_MS = 300

/**
 * How long the bottom bar takes to slide away/hand back when entering or leaving
 * a detail screen, and how long the floating card takes to follow it. Matched to
 * the drill-down navigation timing so the bar and the card move with the screen.
 */
private const val BAR_ANIM_MS = 300

/** The Home tab, which back always steps the shell towards. */
private const val HOME_TAB = 0

/** How long the exit stays armed after the first back press at Home. */
private const val DOUBLE_BACK_MS = 2_000L

/**
 * Walks a context back to the activity that owns it. The app wraps the UI in a
 * locale-aware context, so a plain `as? Activity` cast would miss it.
 */
private fun Context.findActivity(): Activity? {
    var context: Context? = this
    while (context is ContextWrapper) {
        if (context is Activity) return context
        context = context.baseContext
    }
    return null
}
