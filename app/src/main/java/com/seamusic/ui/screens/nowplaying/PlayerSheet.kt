package com.seamusic.ui.screens.nowplaying

import android.content.Intent
import android.os.SystemClock
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.util.lerp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.seamusic.BuildConfig
import com.seamusic.R
import com.seamusic.core.util.formatDuration
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import com.seamusic.domain.model.Song
import com.seamusic.domain.model.albumKeyOf
import androidx.media3.common.Player
import com.seamusic.playback.PlaybackUiState
import com.seamusic.ui.components.AddToPlaylistSheet
import com.seamusic.ui.components.AlbumCoverShape
import com.seamusic.ui.components.CoverArt
import com.seamusic.ui.components.PlayPauseIcon
import com.seamusic.ui.components.SongInfoController
import com.seamusic.ui.components.rememberAccentOption
import com.seamusic.data.local.media.AudioProperties
import com.seamusic.data.local.media.AudioPropertiesReader
import com.seamusic.domain.repository.ArtworkRepository
import com.seamusic.ui.components.rememberAlbumArt
import com.seamusic.ui.components.rememberArtworkTint
import com.seamusic.ui.components.rememberTintedPlayer
import com.seamusic.ui.components.rememberAccentFollowsAlbumArt
import com.seamusic.ui.theme.LocalPlayerPalette
import com.seamusic.ui.theme.PlayerPalette
import com.seamusic.ui.theme.SeaMotion
import com.seamusic.ui.theme.SeaSpacing
import com.seamusic.ui.theme.rememberPlayerPalette
import com.seamusic.ui.theme.tabCrossfade
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.snapshotFlow
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject
import java.util.Locale
import kotlin.math.roundToInt
/**
 * The one continuous player surface. Collapsed it is the strip above the bottom
 * bar; expanded it fills the screen; with the panel open it morphs into the
 * compact "Up next / Lyrics" view.
 *
 * [progress] drives the sheet and [tabProgress] drives the panel, and both are
 * read only in layout and draw phases — never in composition — so neither drag
 * ever triggers a recomposition and both track the finger at 60fps.
 *
 * @param expanded settled sheet state, owned by the caller so it survives
 *   rotation and so a [BackHandler] can read a boolean instead of an animation.
 * @param panelOpen settled panel state, owned by the caller for the same reason.
 * @param panelTab which of the two panels is showing.
 */
@Composable
fun PlayerSheet(
    progress: Animatable<Float, AnimationVector1D>,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    panelOpen: Boolean,
    panelTab: PlayerTab,
    onPanelOpenChange: (Boolean) -> Unit,
    onPanelTabChange: (PlayerTab) -> Unit,
    bottomInset: Dp,
    onOpenAlbum: (Long) -> Unit,
    onOpenArtist: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: NowPlayingViewModel = koinViewModel(),
    songInfo: SongInfoController = koinInject(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val song by viewModel.song.collectAsStateWithLifecycle()
    val sleepTimerMinutes by viewModel.sleepTimerMinutes.collectAsStateWithLifecycle()
    val sleepTimerEndMs by viewModel.sleepTimerEndMs.collectAsStateWithLifecycle()
    val equalizerState by viewModel.equalizerState.collectAsStateWithLifecycle()
    val dacPreset by viewModel.dacPreset.collectAsStateWithLifecycle()
    val dacState by viewModel.dacState.collectAsStateWithLifecycle()
    val dacEnabled by viewModel.dacEnabled.collectAsStateWithLifecycle()
    val outputRateOptions by viewModel.outputRateOptions.collectAsStateWithLifecycle()
    val preferSyncedLyrics by viewModel.preferSyncedLyrics.collectAsStateWithLifecycle()
    val lyricsTextScale by viewModel.lyricsTextScale.collectAsStateWithLifecycle()
    val trackInfo by viewModel.trackInfo.collectAsStateWithLifecycle()
    val crossfadeSeconds by viewModel.crossfadeSeconds.collectAsStateWithLifecycle()
    val playlistTargets by viewModel.playlistTargets.collectAsStateWithLifecycle()

    // Whether the carousel should exist at all. Collapsed, its pages would sit
    // over the bottom bar and their pointer nodes would swallow the bar's taps,
    // so the whole overlay is kept out of the composition until the sheet moves.
    val carouselVisible by remember {
        derivedStateOf { progress.value > 0.01f }
    }

    // The cover wash belongs to the expanded Now Playing surface only. The
    // collapsed mini player keeps its neutral look. Reading the drag progress
    // through derivedStateOf crosses the threshold once instead of recomposing
    // on every frame.
    val playerTintVisible by remember {
        derivedStateOf { progress.value > 0.35f }
    }

    val pagerState = rememberPagerState(
        initialPage = state.queueIndex.coerceIn(0, (state.queue.size - 1).coerceAtLeast(0)),
    ) { state.queue.size.coerceAtLeast(1) }

    // The page the carousel is actually showing: the one nearest the viewport
    // centre. The title, artist and format follow this instead of the player, so
    // they turn with the cover the moment it moves, not after the track switch.
    val displayedPage by remember {
        derivedStateOf {
            val page = pagerState.currentPage
            if (pagerState.currentPageOffsetFraction > 0.5f) page + 1 else page
        }
    }
    val displayedItem = state.queue.getOrNull(displayedPage)

    // The playing queue is the single source of truth; the pager is only a view
    // of it. [pendingProgrammaticTarget] marks the one settled page that came
    // from our own scroll rather than from the user, so a fling's final page is
    // never mistaken for a programmatic move.
    var pendingProgrammaticTarget by remember { mutableStateOf<Int?>(null) }
    // Set right after we ask the player to move to a settled page, held until the
    // player reports that index (or a short timeout passes). While it is set, a
    // stale player index must not drag the carousel back.
    var awaitingPlayerIndex by remember { mutableStateOf<Int?>(null) }
    // Tracks whether the carousel was visible on the previous frame, so a sheet
    // that has just been opened snaps instead of animating.
    var carouselVisiblePrev by remember { mutableStateOf(false) }

    // Player -> pager. Never fights a finger or a fling: it waits for the pager
    // to stop, then aligns only if the player moved on its own (next/previous, a
    // list tap, a queue swap) rather than in answer to this very pager.
    LaunchedEffect(state.queueIndex, state.queue.size, carouselVisible) {
        if (state.queue.isEmpty()) return@LaunchedEffect
        val target = state.queueIndex.coerceIn(0, state.queue.lastIndex)
        val justShown = carouselVisible && !carouselVisiblePrev
        carouselVisiblePrev = carouselVisible
        if (carouselVisible) {
            // Wait for the pager's first real measurement at the sheet's full
            // width before snapping, otherwise the page size it snaps against is
            // not the one it will be laid out with and the carousel ends up
            // offset by its own content padding (cover flush to one edge).
            snapshotFlow { pagerState.layoutInfo.visiblePagesInfo.isNotEmpty() }
                .first { it }
        }
        snapshotFlow { pagerState.isScrollInProgress }.first { !it }
        if (awaitingPlayerIndex != null && awaitingPlayerIndex != target) {
            return@LaunchedEffect
        }
        if (pagerState.settledPage == target) {
            awaitingPlayerIndex = null
            pendingProgrammaticTarget = null
            return@LaunchedEffect
        }
        val current = pagerState.settledPage.coerceIn(0, state.queue.lastIndex)
        val distance = kotlin.math.abs(target - current)
        val shouldAnimate = carouselVisible && !justShown && distance in 1..3
        Log.d(
            "SyncPlayer",
            "player_to_pager page=$target current=${pagerState.settledPage} animate=$shouldAnimate",
        )
        pendingProgrammaticTarget = target
        if (shouldAnimate) {
            pagerState.animateScrollToPage(
                target,
                animationSpec = tween(durationMillis = 350, easing = FastOutSlowInEasing),
            )
        } else {
            pagerState.scrollToPage(target)
        }
        awaitingPlayerIndex = null
    }

    // A move asked of the player should come back within a beat. If it does not,
    // stop waiting and align the pager to whatever the player really holds.
    LaunchedEffect(awaitingPlayerIndex) {
        val pending = awaitingPlayerIndex ?: return@LaunchedEffect
        delay(1_000)
        if (awaitingPlayerIndex != pending || state.queueIndex == pending) {
            return@LaunchedEffect
        }
        awaitingPlayerIndex = null
        val target = state.queueIndex.coerceIn(0, state.queue.lastIndex)
        if (state.queue.isNotEmpty() && !pagerState.isScrollInProgress &&
            pagerState.settledPage != target
        ) {
            Log.d(
                "SyncPlayer",
                "player_to_pager page=$target current=${pagerState.settledPage} reason=timeout",
            )
            pendingProgrammaticTarget = target
            pagerState.scrollToPage(target)
        }
    }

    // Pager -> player. Only the page the pager actually settles on counts, and
    // only once the scroll has stopped, so a fast fling that crosses B-E asks
    // the player for F alone. Any settled page that is not our own programmatic
    // target is the user's choice.
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage to pagerState.isScrollInProgress }
            .distinctUntilChanged()
            .collectLatest { (page, scrolling) ->
                if (scrolling) return@collectLatest
                if (page == pendingProgrammaticTarget) {
                    pendingProgrammaticTarget = null
                    return@collectLatest
                }
                if (state.queue.isEmpty() || page !in state.queue.indices) {
                    return@collectLatest
                }
                if (page == state.queueIndex) {
                    awaitingPlayerIndex = null
                    return@collectLatest
                }
                if (awaitingPlayerIndex == page) return@collectLatest
                Log.d(
                    "SyncPlayer",
                    "pager_settled page=$page player=${state.queueIndex} " +
                        "pending=$pendingProgrammaticTarget",
                )
                awaitingPlayerIndex = page
                viewModel.jumpToQueue(page)
            }
    }
    val containingPlaylists by viewModel.containingPlaylists.collectAsStateWithLifecycle()

    var showMenu by remember { mutableStateOf(false) }
    var showSleepTimer by remember { mutableStateOf(false) }
    var showEqualizer by remember { mutableStateOf(false) }
    var showAddToPlaylist by remember { mutableStateOf(false) }
    var showLyricCard by remember { mutableStateOf(false) }
    var showAudioPath by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()

    // The panel morph: nested in the expanded player. 0 = the normal full player,
    // 1 = panel mode. Seeded from the settled state so rotation lands mid-morph
    // free rather than animating on the first frame.
    val tabProgress = remember { Animatable(if (panelOpen) 1f else 0f) }
    val pagerScrollEnabled by remember(panelOpen) {
        derivedStateOf {
            progress.value >= 0.999f && !panelOpen && tabProgress.value <= 0.01f
        }
    }


    // The library row is the richest source of tags; the transport state is the
    // fallback while it is still loading.
    // The tint belongs to the song the player actually holds, never to the page
    // the carousel happens to be resting on mid-swipe.
    val activeItem = state.queue.firstOrNull { it.id == state.currentId }
        ?: state.queue.getOrNull(state.queueIndex)
    val artUrl = rememberAlbumArt(
        albumKey = activeItem?.let { albumKeyOf(it.albumId, it.album) }
            ?: albumKeyOf(state.albumId, state.album),
        albumTitle = activeItem?.album ?: state.album,
        artist = activeItem?.artist ?: state.artist,
        albumId = activeItem?.albumId ?: state.albumId,
    )
    // The app's current brightness. The player follows it: light mode gets a
    // light wash and dark mode the dark one, so the player is never a dark
    // island sitting inside a light app.
    val appIsLight = MaterialTheme.colorScheme.background.luminance() > 0.5f

    // The player's own colour world, built from the cover's wash, the user's
    // accent and the tinted-player toggle, in the app's current brightness. A
    // track change glides between palettes instead of snapping.
    val tintedPlayer = rememberTintedPlayer()
    val accentFollowsAlbumArt = rememberAccentFollowsAlbumArt()
    val tint = rememberArtworkTint(
        mediaId = state.currentId,
        url = artUrl,
        enabled = tintedPlayer && playerTintVisible,
    )
    val palette = rememberPlayerPalette(
        artTint = tint,
        accentSeed = rememberAccentOption().seed,
        tinted = tintedPlayer,
        accentFollowsCover = tintedPlayer && accentFollowsAlbumArt,
        dark = !appIsLight,
    )
    val title = displayedItem?.title?.takeIf { it.isNotBlank() }
        ?: song?.title?.takeIf { it.isNotBlank() }
        ?: state.title
    val artist = displayedItem?.artist?.takeIf { it.isNotBlank() }
        ?: song?.artist?.takeIf { it.isNotBlank() }
    val albumLabel = displayedItem?.album?.takeIf { it.isNotBlank() }
        ?: song?.album?.takeIf { it.isNotBlank() }
        ?: state.album

    val context = LocalContext.current

    // The format line and quality badge belong to the page being shown, not to
    // whatever the player is still finishing.
    val propertiesReader = koinInject<AudioPropertiesReader>()
    val pageInfo by produceState<AudioProperties?>(initialValue = null, displayedItem?.id) {
        val id = displayedItem?.id ?: return@produceState
        value = propertiesReader.read(id)
    }
    val displayInfo = if (displayedItem?.id == state.currentId) trackInfo else pageInfo

    // Warm the covers the carousel is about to show so a fast fling never lands
    // on an empty page. Only the two neighbours on each side, never the library.
    val artworkRepository = koinInject<ArtworkRepository>()
    LaunchedEffect(displayedPage, state.queue) {
        val first = (displayedPage - 2).coerceAtLeast(0)
        val last = (displayedPage + 2).coerceAtMost(state.queue.lastIndex)
        if (last < first) return@LaunchedEffect
        val loader = SingletonImageLoader.get(context)
        for (index in first..last) {
            val item = state.queue.getOrNull(index) ?: continue
            val url = artworkRepository.albumArt(
                albumKey = albumKeyOf(item.albumId, item.album),
                albumTitle = item.album,
                artist = item.artist,
                albumId = item.albumId,
            ).firstOrNull { !it.isNullOrBlank() } ?: continue
            loader.enqueue(ImageRequest.Builder(context).data(url).build())
        }
    }
    var lyricSelectionMode by remember { mutableStateOf(false) }
    var lyricSelectedCount by remember { mutableStateOf(0) }
    val queueListState = rememberLazyListState()
    val lyricsListState = rememberLazyListState()
    // Reads the flow's current value at click time, so the sheet itself never
    // has to subscribe to (or recompose for) the lyrics.
    val shareLyrics: () -> Unit = {
        if (panelTab == PlayerTab.Lyrics) {
            lyricSelectionMode = true
        } else {
        val body = when (val s = viewModel.lyricsState.value) {
            is LyricsUiState.Content -> s.lyrics.plain?.takeIf { it.isNotBlank() }
                ?: s.lyrics.lines.joinToString("\n") { it.text }
                    .takeIf { it.isNotBlank() }
            else -> null
        }
        val text = buildString {
            append(title)
            artist?.let { append(" – ").append(it) }
            if (!body.isNullOrBlank()) append("\n\n").append(body)
        }
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TITLE, title)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(send, null))
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize().clipToBounds()) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }
        val bottomInsetPx = with(density) { bottomInset.toPx() }
        val miniHeightPx = with(density) { SeaSpacing.miniPlayerHeight.toPx() }

        // How far the sheet travels from collapsed to fully open.
        val travelPx = (heightPx - miniHeightPx - bottomInsetPx).coerceAtLeast(1f)

        val gutterPx = with(density) { SeaSpacing.gutter.toPx() }
        val xlPx = with(density) { SeaSpacing.xl.toPx() }
        val miniCoverPx = with(density) { MINI_COVER.toPx() }
        val statusBarPx = with(density) { WindowInsets.statusBars.getTop(this).toFloat() }
        val navBarPx = with(density) { WindowInsets.navigationBars.getBottom(this).toFloat() }
        val headerPx = with(density) { HEADER_HEIGHT.toPx() }
        val chromeSlidePx = with(density) { CHROME_SLIDE.toPx() }
        val chromeRisePx = with(density) { CHROME_PANEL_RISE.toPx() }
        val fixedChromePx = with(density) { FIXED_CHROME.toPx() }
        val tabsHeightPx = with(density) { TABS_HEIGHT.toPx() }
        val compactHeaderPx = with(density) { COMPACT_HEADER.toPx() }
        val thumbPx = with(density) { PANEL_THUMB.toPx() }
        val chevronPx = with(density) { PANEL_CHEVRON.toPx() }
        val gapPx = with(density) { SeaSpacing.sm.toPx() }

        // The big cover can never be taller than the room the chrome leaves it.
        val expandedCoverPx = minOf(
            widthPx - 2 * xlPx,
            heightPx - statusBarPx - navBarPx - fixedChromePx,
        ).coerceAtLeast(miniCoverPx)

        val miniCoverTopPx = (miniHeightPx - miniCoverPx) / 2f

        // The collapsed card is inset from the screen edges, so the shared cover
        // sits inside that inset plus the card's own inner padding.
        val cardMarginPx = with(density) { CARD_MARGIN.toPx() }
        val cardPaddingPx = with(density) { CARD_PADDING.toPx() }
        val cardRadiusPx = with(density) { CARD_RADIUS.toPx() }
        val cardElevationPx = with(density) { CARD_ELEVATION.toPx() }
        val miniCenterXPx = cardMarginPx + cardPaddingPx + miniCoverPx / 2f
        val expandedCoverTopPx = statusBarPx + headerPx
        val expandedCenterXPx = widthPx / 2f

        // Where the tab row sits in the normal full player, and where it lands in
        // panel mode: the content below it rides the whole way with it.
        val panelTopRestPx = heightPx - navBarPx - tabsHeightPx
        val panelTopOpenPx = statusBarPx + compactHeaderPx
        val panelTravelPx = (panelTopRestPx - panelTopOpenPx).coerceAtLeast(1f)

        // The cover thumbnail lands after the compact header's close chevron.
        val thumbTopPx = statusBarPx + (compactHeaderPx - thumbPx) / 2f
        val thumbCenterXPx = gutterPx + chevronPx + gapPx + thumbPx / 2f

        val snap: (Float) -> Unit = { target ->
            scope.launch { progress.snapTo(target.coerceIn(0f, 1f)) }
        }

        // ------------------------------------------------------------------
        // Gesture arbitration: one owner per vertical gesture.
        //
        // The owner is picked once, when a vertical gesture starts, and held
        // until it ends. While the panel is live (tabProgress > 0) it owns every
        // vertical drag, so the outer sheet can never move alongside it — that
        // double-carry was what revealed the Home screen behind the player.
        // ------------------------------------------------------------------
        var gestureOwner by remember { mutableStateOf(GestureOwner.None) }

        // A passive "is a finger anywhere on the player" flag. The observer that
        // writes it never consumes, so it cannot fight the real drags; it is the
        // one signal that also survives a gesture another consumer cancels.
        var pointerDown by remember { mutableStateOf(false) }

        // True while a settle we started is still running, so the safety net can
        // tell "still animating" from "at rest".
        var settling by remember { mutableStateOf(false) }

        // Everything that counts as "the user is interacting": a finger down, or
        // an animation we own still running.
        val isInteracting = pointerDown || settling

        // Drag distances are read through holders so every gesture object below
        // is built once and never swapped mid-gesture (a swap would cancel the
        // drag the finger is already holding).
        val travelState = rememberUpdatedState(travelPx)
        val panelTravelState = rememberUpdatedState(panelTravelPx)

        // The panel callbacks read the settled state through [rememberUpdatedState]
        // holders rather than raw parameters. The tab click handler can outlive the
        // composition that built it, so a plain captured parameter would freeze the
        // value from the first frame and make "tap the selected tab to close" fall
        // into the wrong branch.
        val panelOpenState = rememberUpdatedState(panelOpen)
        val panelTabState = rememberUpdatedState(panelTab)
        val setExpanded = rememberUpdatedState(onExpandedChange)
        val setPanelOpen = rememberUpdatedState(onPanelOpenChange)
        val setPanelTab = rememberUpdatedState(onPanelTabChange)

        // Velocity first, then position. Downward (positive) closes, upward
        // (negative) opens — the same rule for the panel and the outer sheet.
        fun sheetTargetFor(velocityPx: Float): Float = when {
            velocityPx < -FLING_VELOCITY_PX -> 1f
            velocityPx > FLING_VELOCITY_PX -> 0f
            progress.value > 0.5f -> 1f
            else -> 0f
        }

        fun panelTargetFor(velocityPx: Float): Float = when {
            velocityPx < -FLING_VELOCITY_PX -> 1f
            velocityPx > FLING_VELOCITY_PX -> 0f
            tabProgress.value >= PANEL_SETTLE_POSITION -> 1f
            else -> 0f
        }

        // The one place a progress settles. It stops whatever was running so the
        // new animation continues from the current value with no jump, carries
        // the release velocity with it, and keeps the settled boolean in step
        // with the target it is heading to.
        suspend fun settleSheet(velocityPx: Float) {
            val target = sheetTargetFor(velocityPx)
            setExpanded.value(target > 0.5f)
            logGesture("settleSheet", GestureOwner.Sheet, progress.value, tabProgress.value, target)
            progress.stop()
            progress.animateTo(
                targetValue = target,
                animationSpec = tween(durationMillis = SETTLE_MS, easing = FastOutSlowInEasing),
                initialVelocity = -velocityPx / travelState.value,
            )
        }

        suspend fun settlePanel(velocityPx: Float) {
            val target = panelTargetFor(velocityPx)
            setPanelOpen.value(target > 0.5f)
            logGesture("settlePanel", GestureOwner.Panel, progress.value, tabProgress.value, target)
            tabProgress.stop()
            tabProgress.animateTo(
                targetValue = target,
                animationSpec = tween(durationMillis = SETTLE_MS, easing = FastOutSlowInEasing),
                initialVelocity = -velocityPx / panelTravelState.value,
            )
        }

        // Runs a settle on the composable's scope while marking the player busy,
        // so an animation we started is never mistaken for a resting sheet by the
        // safety net below.
        fun launchSettle(block: suspend () -> Unit) {
            settling = true
            scope.launch {
                try {
                    block()
                } finally {
                    settling = false
                }
            }
        }

        fun collapseThen(action: () -> Unit) {
            setPanelOpen.value(false)
            setExpanded.value(false)
            settling = true
            scope.launch {
                try {
                    progress.stop()
                    progress.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = SETTLE_MS, easing = FastOutSlowInEasing),
                    )
                    action()
                } finally {
                    settling = false
                }
            }
        }

        fun openPanel(tab: PlayerTab) {
            setPanelTab.value(tab)
            setPanelOpen.value(true)
            launchSettle {
                tabProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = SETTLE_MS, easing = FastOutSlowInEasing),
                )
            }
        }

        // The single close path: the chevron and the back gesture both land here,
        // so they can never disagree.
        fun closePanel() {
            setPanelOpen.value(false)
            launchSettle {
                tabProgress.stop()
                tabProgress.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = SETTLE_MS, easing = FastOutSlowInEasing),
                )
            }
        }

        fun selectTab(tab: PlayerTab) = when {
            !panelOpenState.value -> openPanel(tab)
            tab == panelTabState.value -> closePanel()
            else -> setPanelTab.value(tab)
        }

        // The sheet's own drag. It only ever runs when the panel is fully closed
        // — while tabProgress > 0 the panel owns every vertical drag, so the
        // outer progress can never move next to it. The node stays attached for
        // as long as the sheet is expanded, so it is never added or removed
        // mid-gesture; only its behaviour is gated.
        val dragModifier = Modifier.draggable(
            orientation = Orientation.Vertical,
            state = rememberDraggableState { delta ->
                if (gestureOwner != GestureOwner.Panel && tabProgress.value <= PANEL_EPS) {
                    snap(progress.value - delta / travelState.value)
                }
            },
            onDragStarted = {
                if (tabProgress.value <= PANEL_EPS) {
                    gestureOwner = GestureOwner.Sheet
                    logGesture("sheet drag start", gestureOwner, progress.value, tabProgress.value, null)
                }
            },
            onDragStopped = { velocity ->
                val owner = gestureOwner
                try {
                    if (owner == GestureOwner.Sheet) launchSettle { settleSheet(velocity) }
                } finally {
                    if (gestureOwner == GestureOwner.Sheet) gestureOwner = GestureOwner.None
                    logGesture("sheet drag end", owner, progress.value, tabProgress.value, null)
                }
            },
        )

        // Dragging the tab row pulls the whole panel with the finger. It is the
        // direct counterpart of the list's nested scroll and follows the same
        // ownership and settle rules.
        val panelDragModifier = Modifier.draggable(
            orientation = Orientation.Vertical,
            state = rememberDraggableState { delta ->
                if (gestureOwner != GestureOwner.Sheet) {
                    val next = (tabProgress.value - delta / panelTravelState.value).coerceIn(0f, 1f)
                    scope.launch { tabProgress.snapTo(next) }
                    setPanelOpen.value(next > 0.5f)
                }
            },
            onDragStarted = {
                if (gestureOwner == GestureOwner.None) gestureOwner = GestureOwner.Panel
                logGesture("panel drag start", gestureOwner, progress.value, tabProgress.value, null)
            },
            onDragStopped = { velocity ->
                val owner = gestureOwner
                try {
                    if (owner == GestureOwner.Panel) launchSettle { settlePanel(velocity) }
                } finally {
                    if (gestureOwner == GestureOwner.Panel) gestureOwner = GestureOwner.None
                    logGesture("panel drag end", owner, progress.value, tabProgress.value, null)
                }
            },
        )

        // ---- Cover gestures (expanded player only) ---------------------------
        // Double-tap seeks by a fixed step and a horizontal drag changes track.
        // Both nodes are only attached while the big cover is actually showing,
        // so collapsed (where the same cover is the mini thumbnail) they can
        // never eat the card's own tap or drag.
        val coverInteractive = expanded && !panelOpen
        val haptics = LocalHapticFeedback.current
        val positionHolder = rememberUpdatedState(state.positionMs)
        var hint by remember { mutableStateOf<SeekHint?>(null) }
        var hintVisible by remember { mutableStateOf(false) }

        // The seek toast self-dismisses. The label is kept after hiding so it
        // does not blank out mid fade-out, and a fresh nonce restarts the timer
        // instead of being ignored as "the same value".
        LaunchedEffect(hint) {
            if (hint != null) {
                hintVisible = true
                delay(HINT_MS)
                hintVisible = false
            }
        }

        val coverGestureModifier = Modifier
            // Double-tap: seek ∓10s, honouring which half of the cover was tapped.
            .pointerInput(coverInteractive) {
                if (!coverInteractive) return@pointerInput
                detectTapGestures(
                    onDoubleTap = { offset ->
                        val forward = offset.x > size.width / 2f
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        viewModel.seekTo(
                            (positionHolder.value + if (forward) SEEK_STEP_MS else -SEEK_STEP_MS)
                                .coerceAtLeast(0L),
                        )
                        hint = SeekHint(if (forward) "+10s" else "−10s", hint?.nonce?.plus(1) ?: 0)
                    },
                )
            }

        // The outer sheet's nested scroll, for content that hands leftover drag
        // back. It moves only [progress], only when the sheet owns the gesture,
        // and never while the panel is live. The connection is built once and
        // sizes are read through holders, so it is never swapped mid-gesture.
        val scrollConnection = remember {
            object : NestedScrollConnection {
                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    if (source == NestedScrollSource.UserInput &&
                        gestureOwner == GestureOwner.None &&
                        tabProgress.value <= PANEL_EPS
                    ) {
                        gestureOwner = GestureOwner.Sheet
                    }
                    return Offset.Zero
                }

                override fun onPostScroll(
                    consumed: Offset,
                    available: Offset,
                    source: NestedScrollSource,
                ): Offset {
                    if (source != NestedScrollSource.UserInput) return Offset.Zero
                    if (gestureOwner != GestureOwner.Sheet) return Offset.Zero
                    if (tabProgress.value > PANEL_EPS) return Offset.Zero
                    if (available.y == 0f) return Offset.Zero
                    val next = (progress.value - available.y / travelState.value).coerceIn(0f, 1f)
                    val applied = (next - progress.value) * travelState.value
                    if (applied == 0f) return Offset.Zero
                    scope.launch { progress.snapTo(next) }
                    return Offset(0f, applied)
                }

                override suspend fun onPreFling(available: Velocity): Velocity {
                    if (gestureOwner != GestureOwner.Sheet) return Velocity.Zero
                    if (tabProgress.value > PANEL_EPS) return Velocity.Zero
                    if (progress.value <= PANEL_EPS || progress.value >= 1f - PANEL_EPS) {
                        return Velocity.Zero
                    }
                    try {
                        settling = true
                        settleSheet(available.y)
                    } finally {
                        gestureOwner = GestureOwner.None
                        settling = false
                    }
                    return available
                }

                override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                    try {
                        if (gestureOwner == GestureOwner.Sheet && tabProgress.value <= PANEL_EPS) {
                            settling = true
                            settleSheet(available.y)
                        }
                    } finally {
                        gestureOwner = GestureOwner.None
                        settling = false
                    }
                    return Velocity.Zero
                }
            }
        }

        // The lyrics / queue list owns its own scroll completely. Its leftover
        // drag is deliberately NOT connected to the panel: reading the lines —
        // or reaching the top and pulling down — must never close the sheet.
        // Closing is owned by the tab-row drag and the compact header tap, and
        // opening by the tab-row drag and the tab buttons, so the two behaviours
        // can never fight for the same finger. The list gets no nested-scroll
        // connection of its own; the sheet's connection above ignores it while
        // the panel is live (it bails out once tabProgress leaves 0).

        // Layer (c): the safety net. Whenever nothing is touching the player and
        // nothing we own is animating, if either progress is stuck strictly
        // between 0 and 1 it is sent to its nearest target. This is what makes a
        // cancelled gesture — or a slow release that produces no fling — settle
        // instead of freezing half-way.
        LaunchedEffect(isInteracting) {
            if (isInteracting) return@LaunchedEffect
            // No gesture and no animation: any owner left over is stale.
            gestureOwner = GestureOwner.None
            if (tabProgress.value > PANEL_EPS && tabProgress.value < 1f - PANEL_EPS) {
                logGesture("safety panel", GestureOwner.Panel, progress.value, tabProgress.value, null)
                launchSettle { settlePanel(0f) }
            }
            if (progress.value > PANEL_EPS && progress.value < 1f - PANEL_EPS) {
                logGesture("safety sheet", GestureOwner.Sheet, progress.value, tabProgress.value, null)
                launchSettle { settleSheet(0f) }
            }
        }

        // Back priority, innermost last: an open panel closes first, then the
        // sheet collapses; only then does the screen pop. Both handlers read the
        // settled booleans, never an animation value, so the gesture can never
        // slip past to the system's own animation.
        BackHandler(enabled = expanded) { collapseThen {} }
        BackHandler(enabled = panelOpen) { closePanel() }

        // With no panel open the chrome has nothing scrollable under the finger,
        // so the sheet itself owns the drag. The node is attached for as long as
        // the sheet is expanded — it must never be added or removed mid-gesture,
        // or the drag the finger is already holding gets cancelled. While the
        // panel is open the drag simply does nothing (see [dragModifier]).
        val sheetDrag = if (expanded) dragModifier else Modifier

        // A passive observer that only records whether a finger is anywhere on
        // the player. It runs in the Initial pass and never consumes, so it can
        // never fight the real drags — but unlike the draggables it also keeps
        // reporting through a gesture some other consumer cancels, which is the
        // one signal the safety net below cannot get from anywhere else.
        //
        // It exists only while the sheet is expanded. A pointer-input node on
        // this full-size overlay swallows the touches meant for the screen
        // behind it (the same reason Material's Surface installs an empty
        // pointerInput), and because it sits outside the layer transform it kept
        // doing so even while the sheet was merely collapsed — leaving the whole
        // app dead except the player. Collapsed, the sheet now carries no
        // pointer-input node at all and the library behind it stays live.
        val pointerObserver = if (expanded) {
            Modifier.pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val pressed = event.changes.any { it.pressed }
                        if (pressed != pointerDown) {
                            pointerDown = pressed
                            logGesture(
                                if (pressed) "pointer down" else "pointer up",
                                gestureOwner,
                                progress.value,
                                tabProgress.value,
                                null,
                            )
                        }
                    }
                }
            }
        } else {
            Modifier
        }

        // Everything below lives inside the player's own colour world: the
        // palette is provided as a composition local and a matching Material
        // colour scheme is installed, of the same brightness as the app, so the
        // player is light inside a light app and dark inside a dark one, and
        // text, icons, chips, the slider and the tabs always resolve to legible
        // colours. The modal sheets further down stay outside, on the app theme.
        PlayerScope(palette) {

        // The sheet's own rectangle, measured and drawn from [progress] alone.
        // Collapsed it is the floating card: inset from the screen edges, rounded
        // and lifted with a soft shadow. As [progress] rises the side margins, the
        // corner radius and the shadow all melt away, so by the top of the travel
        // it is the edge-to-edge sheet with no margin at all. Both reads are in
        // the layout and layer phases, so the drag never recomposes.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layout { measurable, constraints ->
                    val p = progress.value
                    val inset = lerp(cardMarginPx, 0f, p).roundToInt()
                    val top = (travelPx * (1f - p)).roundToInt()
                    val height = lerp(miniHeightPx, constraints.maxHeight.toFloat(), p).roundToInt()
                    val width = (constraints.maxWidth - 2 * inset).coerceAtLeast(0)
                    val placeable = measurable.measure(
                        Constraints.fixed(width, height.coerceAtLeast(0)),
                    )
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        placeable.place(inset, top)
                    }
                }
                .graphicsLayer {
                    shape = RoundedCornerShape(lerp(cardRadiusPx, 0f, progress.value))
                    clip = true
                    shadowElevation = lerp(cardElevationPx, 0f, progress.value)
                }
                // The wash itself. It is the player's own gradient, tied frame
                // for frame to the panel's travel: as the lyrics / queue panel
                // opens, the top stop eases toward the gradient's own darker end
                // so the panel settles onto one calm surface instead of a bright
                // top bleeding through behind the lines. Reading [tabProgress] in
                // the draw-cache phase keeps the change perfectly smooth and
                // drag-linked — it can never snap or lag the finger — and it does
                // not recompose the sheet.
                .drawWithCache {
                    val t = tabProgress.value
                    val wash = Brush.verticalGradient(
                        colors = listOf(
                            lerp(palette.topColor, palette.bottomColor, t),
                            palette.bottomColor,
                        ),
                    )
                    onDrawBehind { drawRect(wash) }
                },
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(pointerObserver)
                .then(sheetDrag)
                .nestedScroll(scrollConnection)
                .graphicsLayer { translationY = travelPx * (1f - progress.value) },
        ) {
            // Carousel overlay for the expanded cover. Fades in near full expansion.
            // The box is grown by [CAROUSEL_SHADOW_PAD] on every side (and moved up
            // by the same amount) so the pager's own bounds leave room for the drop
            // shadow instead of clipping it at the cover's edges.
            //
            // It is composed only once the sheet has actually started to rise.
            // Collapsed, the sheet's content is shifted down rather than removed,
            // which parks this overlay (and the pointer node every page carries)
            // right on top of the bottom bar — the pager pages then swallowed the
            // bar's taps. Below the threshold there is no carousel at all, so the
            // bar stays live whenever the player is collapsed.
            if (carouselVisible) {
            val shadowPadPx = with(density) { CAROUSEL_SHADOW_PAD.toPx() }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset {
                        IntOffset(0, (statusBarPx + headerPx - shadowPadPx).roundToInt())
                    }
                    .height(with(density) { (expandedCoverPx + shadowPadPx * 2).toDp() })
                    .graphicsLayer {
                        alpha = 1f
                    },
            ) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = with(density) { (widthPx * 0.10f).toDp() },
                        end = with(density) { (widthPx * 0.10f).toDp() },
                        top = CAROUSEL_SHADOW_PAD,
                        bottom = CAROUSEL_SHADOW_PAD,
                    ),
                    pageSpacing = with(density) { (widthPx * 0.03f).toDp() },
                    flingBehavior = PagerDefaults.flingBehavior(
                        state = pagerState,
                        snapPositionalThreshold = 0.5f,
                    ),
                    userScrollEnabled = pagerScrollEnabled,
                    key = { page -> state.queue.getOrNull(page)?.id ?: page },
                    beyondViewportPageCount = 1,
                ) { page ->
                    val item = state.queue.getOrNull(page) ?: return@HorizontalPager
                    val artUrl = rememberAlbumArt(
                        albumKey = albumKeyOf(item.albumId, item.album),
                        albumTitle = item.album,
                        artist = item.artist,
                        albumId = item.albumId,
                    )
                    val pageOffset = pagerState.currentPage - page + pagerState.currentPageOffsetFraction
                    val distance = kotlin.math.abs(pageOffset).coerceIn(0f, 1f)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .graphicsLayer {
                                val scale = lerp(1f, 0.92f, distance)
                                scaleX = scale
                                scaleY = scale
                                // This node must stay fully opaque. Any alpha below
                                // 1 makes Compose render it into an offscreen buffer
                                // cropped to the node's bounds, and the hand-drawn
                                // shadow lives outside those bounds — that is what
                                // made the side covers' shadows vanish the moment
                                // the sheet started closing or the lyrics tab
                                // opened. The fades therefore live on the artwork
                                // Box and inside drawBehind, where they cannot crop
                                // anything.
                                alpha = 1f
                                compositingStrategy = CompositingStrategy.ModulateAlpha
                            }
                            // One shared hand-drawn shadow for every cover. Its
                            // strength is continuous — never an on/off boolean —
                            // so it fades with the page instead of blinking out.
                            // Everything here is read in the draw phase, so the
                            // swipe does not trigger a recomposition per frame.
                            .coverShadow {
                                val reveal = ((progress.value - CHROME_FADE_START) /
                                    (1f - CHROME_FADE_START)).coerceIn(0f, 1f)
                                val panelFade =
                                    (1f - (tabProgress.value / 0.5f)).coerceIn(0f, 1f)
                                // Side pages are lighter than the centre one and
                                // fade smoothly with their offset as they slide.
                                val d = distance
                                val pageCurve = (1f - d).let { it * it * (3f - 2f * it) }
                                val pageStrength = pageCurve * lerp(1f, 0.6f, d)
                                // Exactly one node owns the cover's shadow at any
                                // moment. The pager page owns it only while the
                                // sheet is fully open and the panel is closed —
                                // the same state in which this page's artwork is
                                // the visible cover. The weight is continuous so
                                // the handover never blinks, and it mirrors the
                                // artwork swap exactly, so there is no frame with
                                // two shadows or with none. Side pages are always
                                // on screen, so they always keep theirs.
                                val carouselOwns =
                                    smoothstep(0.99f, 1f, progress.value) *
                                        (1f - smoothstep(0f, 0.02f, tabProgress.value))
                                val centred = (1f - d).coerceIn(0f, 1f)
                                val ownership = lerp(1f, carouselOwns, centred)
                                reveal * panelFade * pageStrength * ownership
                            }
                            .clip(AlbumCoverShape)
                            .then(coverGestureModifier),
                    ) {
                        // The per-page dimming rides the artwork alone: putting it
                        // on the shadow node would force that layer offscreen and the
                        // blur would be cropped into a grey rectangle while swiping.
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    val reveal = ((progress.value - CHROME_FADE_START) /
                                        (1f - CHROME_FADE_START)).coerceIn(0f, 1f)
                                    val panelFade =
                                        (1f - (tabProgress.value / 0.5f)).coerceIn(0f, 1f)
                                    val carouselOwnsCover =
                                        progress.value >= 0.999f && tabProgress.value <= 0f
                                    val visible =
                                        if (distance < 0.5f && !carouselOwnsCover) 0f else 1f
                                    alpha = lerp(1f, 0.9f, distance) * reveal * panelFade * visible
                                },
                        ) {
                            CoverArt(
                                label = item.album.ifBlank { item.title },
                                url = artUrl,
                                shape = AlbumCoverShape,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            }

            }
            ExpandedChrome(
                state = state,
                trackInfo = displayInfo,
                song = song,
                title = title,
                artist = artist,
                interactive = expanded && !panelOpen,
                onCollapse = { collapseThen {} },
                onArtist = { id -> collapseThen { onOpenArtist(id) } },
                onSeek = viewModel::seekTo,
                onTogglePlayPause = viewModel::togglePlayPause,
                onNext = viewModel::next,
                onPrevious = viewModel::previous,
                onShuffle = viewModel::toggleShuffle,
                onRepeat = viewModel::cycleRepeat,
                onOpenMenu = { showMenu = true },
                onLike = viewModel::toggleFavorite,
                onAddToPlaylist = { showAddToPlaylist = true },
                onSongInfo = { song?.let(songInfo::show) },
                onSleepTimer = { showSleepTimer = true },
                onAudioPath = { showAudioPath = true },
                sleepTimerMinutes = sleepTimerMinutes,
                sleepTimerEndMs = sleepTimerEndMs,
                onEqualizer = { showEqualizer = true },
                equalizerSupported = equalizerState.supported,
                coverSizePx = expandedCoverPx,
                coverSlidePx = chromeSlidePx,
                chromeRisePx = chromeRisePx,
                progress = progress,
                tabProgress = tabProgress,
            )

            // The collapsed floating card. Its content fades out by a quarter of
            // the way up, then the expanded chrome takes over. The card is inset
            // from the screen edges and rounded to the same rectangle the sheet
            // background draws at rest, so the two read as one surface. Tapping it
            // or dragging it up expands the player exactly as before.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(SeaSpacing.miniPlayerHeight)
                    .graphicsLayer { alpha = (1f - progress.value / MINI_FADE_END).coerceIn(0f, 1f) }
                    .padding(horizontal = CARD_MARGIN)
                    .clip(RoundedCornerShape(CARD_RADIUS))
                    // Expanded, the card is a ghost drawn over the top of the
                    // screen with zero alpha; a pointer node left here would sit
                    // right on the header's close and menu buttons and eat their
                    // taps. So it only ever installs one while it is the real,
                    // collapsed mini player.
                    .then(
                        if (expanded) {
                            Modifier
                        } else {
                            dragModifier.clickable {
                                onExpandedChange(true)
                                scope.launch {
                                    progress.animateTo(
                                        targetValue = 1f,
                                        animationSpec = tween(
                                            durationMillis = SETTLE_MS,
                                            easing = FastOutSlowInEasing,
                                        ),
                                    )
                                }
                            }
                        },
                    ),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = CARD_PADDING),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // The cover is drawn on top of this gap by the shared instance.
                    Spacer(Modifier.width(MINI_COVER + SeaSpacing.md))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = state.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.onPlayer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = state.artist.ifBlank { stringResource(R.string.unknown_artist) },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.onPlayerSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    PlayerIconButton(
                        onClick = viewModel::togglePlayPause,
                        enabled = !expanded,
                    ) {
                        PlayPauseIcon(isPlaying = state.isPlaying && !state.isBuffering)
                    }
                    PlayerIconButton(
                        onClick = viewModel::next,
                        enabled = !expanded && state.hasNext,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = stringResource(R.string.playback_next),
                        )
                    }
                }

                // A hair of progress hugging the card's bottom edge, trimmed by
                // the card's rounded clip.
                LinearProgressIndicator(
                    progress = { playbackFraction(state) },
                    color = palette.seekActive,
                    trackColor = palette.seekInactive,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(2.dp),
                )
            }


            // Exactly one cover for the whole sheet. Its size and position are
            // interpolated from both progresses — mini strip, full-bleed square,
            // and the compact header's thumbnail — so it is never crossfaded.
            Layout(
                content = {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = if (progress.value < 0.999f || tabProgress.value > 0f) 1f else 0f },
                    ) {
                        CoverArt(
                            label = albumLabel.ifBlank { title },
                            url = artUrl,
                            shape = AlbumCoverShape,
                            modifier = Modifier
                                .fillMaxSize()
                                // The single cover that morphs from the mini strip
                                // through the full-bleed square into the header
                                // thumbnail carries the very same hand-drawn shadow.
                                // Its strength is a plain smoothstep of the two
                                // existing progresses: full when the sheet is open
                                // and the panel closed, easing to zero exactly as
                                // the cover lands in the header. No threshold, so
                                // it can never blink out part-way through.
                                .coverShadow {
                                    // This cover is the visible one through every
                                    // transition: opening and closing the sheet,
                                    // and shrinking into the header when the
                                    // Lyrics or Next tab opens. It therefore owns
                                    // the shadow whenever the pager page does not,
                                    // using the exact inverse of the pager's
                                    // ownership weight so the two can never sum to
                                    // more than one shadow.
                                    val sheetStrength = smoothstep(0f, 1f, progress.value)
                                    val tabStrength = smoothstep(0f, 1f, 1f - tabProgress.value)
                                    val carouselOwns =
                                        smoothstep(0.99f, 1f, progress.value) *
                                            (1f - smoothstep(0f, 0.02f, tabProgress.value))
                                    sheetStrength * tabStrength * (1f - carouselOwns)
                                },
                    )
                    }
                },
                modifier = Modifier.fillMaxSize(),
            ) { measurables, constraints ->
                val p = progress.value
                val t = tabProgress.value
                val startSize = widthPx * 0.8f
                val startLeft = (widthPx - startSize) / 2f
                val startTop = statusBarPx + headerPx +
                    ((expandedCoverPx - startSize) / 2f).coerceAtLeast(0f)
                val targetSize = thumbPx
                val targetLeft = thumbCenterXPx - thumbPx / 2f
                val targetTop = thumbTopPx
                val panelSizePx = lerp(startSize, targetSize, t)
                val panelCenterXPx = lerp(startLeft + startSize / 2f, targetLeft + targetSize / 2f, t)
                val panelTopPx = lerp(startTop, targetTop, t)

                val size = lerp(miniCoverPx, panelSizePx, p).toInt()
                val centerX = lerp(miniCenterXPx, panelCenterXPx, p)
                val top = lerp(miniCoverTopPx, panelTopPx, p)
                val placeable = measurables.first().measure(Constraints.fixed(size, size))
                layout(constraints.maxWidth, constraints.maxHeight) {
                    placeable.place((centerX - size / 2f).toInt(), top.toInt())
                }
            }

            // The double-tap seek flashes a small "+10 s / −10 s" pill right on
            // the cover. It only exists in the expanded state, so it can never
            // surface over the mini card, and its fade runs on the draw phase.
            if (coverInteractive) {
                AnimatedVisibility(
                    visible = hintVisible,
                    enter = fadeIn(tween(HINT_FADE_MS)),
                    exit = fadeOut(tween(HINT_FADE_MS)),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .offset { IntOffset(0, expandedCoverTopPx.roundToInt()) }
                        .size(with(density) { expandedCoverPx.toDp() }),
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = hint?.label.orEmpty(),
                            color = Color.White,
                            style = MaterialTheme.typography.headlineSmall,
                            modifier = Modifier
                                .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                                .padding(horizontal = 20.dp, vertical = 10.dp),
                        )
                    }
                }
            }

            // The panel layer: compact header, the sliding tab row, its content
            // and the share pill, all derived from [tabProgress].
            PanelLayer(
                progress = progress,
                tabProgress = tabProgress,
                tabsEnabled = expanded,
                contentEnabled = panelOpen,
                selectedTab = panelTab,
                onSelectTab = ::selectTab,
                onClosePanel = ::closePanel,
                onPlayPause = viewModel::togglePlayPause,
                title = title,
                artist = artist,
                isPlaying = state.isPlaying,
                buffering = state.isBuffering,
                panelTopOpenPx = panelTopOpenPx,
                panelTopRestPx = panelTopRestPx,
                screenHeightPx = heightPx,
                tabRowDrag = panelDragModifier,
                panelSwipe = Modifier,
                onShare = { showLyricCard = true },
                queue = { m ->
                    QueueList(
                        state = state,
                        onJump = viewModel::jumpToQueue,
                        onRemove = { index ->
                            val activeIndex = state.queueIndex
                            if (index != activeIndex) {
                                viewModel.removeFromQueue(index)
                            } else if (state.queue.size <= 1) {
                                viewModel.removeCurrentFromQueue()
                                scope.launch { collapseThen {} }
                            } else {
                                // Remove at once so the next track starts and the
                                // list/carousel follow without waiting on an
                                // animation; the player->pager effect then aligns
                                // the pager to whatever the player reports.
                                viewModel.removeCurrentFromQueue()
                            }
                        },
                        onMove = { from, to ->
                            if (from != to) {
                            val activeId = state.currentId
                            val current = state.queueIndex
                            val newActive = if (activeId == null) current else when {
                                from == current -> to
                                from < current && to >= current -> current - 1
                                from > current && to <= current -> current + 1
                                else -> current
                            }.coerceIn(0, (state.queue.size - 1).coerceAtLeast(0))
                            pendingProgrammaticTarget = newActive
                            viewModel.moveInQueue(from, to)
                            }
                        },
                        listState = queueListState,
                        modifier = m,
                    )
                },
                lyrics = { m ->
                    // Collected only while the Lyrics tab is actually composed,
                    // so the lookup stays lazy.
                    val lyricsState by viewModel.lyricsState.collectAsStateWithLifecycle()
                    LyricsBody(
                        state = lyricsState,
                        positionMs = state.positionMs,
                        preferSynced = preferSyncedLyrics,
                        textScale = lyricsTextScale,
                        onSeek = viewModel::seekTo,
                        onRetry = viewModel::retryLyrics,
                        listState = lyricsListState,
                        modifier = m,
                    )
                },
            )

            // The overflow menu lives above the sheet so it is not clipped.
            val current = song
            if (showMenu) {
                DropdownMenu(expanded = true, onDismissRequest = { showMenu = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_go_to_album)) },
                        enabled = (current?.albumId ?: 0L) != 0L,
                        onClick = {
                            showMenu = false
                            current?.let { collapseThen { onOpenAlbum(it.albumId) } }
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_go_to_artist)) },
                        enabled = (current?.artistId ?: 0L) != 0L,
                        onClick = {
                            showMenu = false
                            current?.let { collapseThen { onOpenArtist(it.artistId) } }
                        },
                    )
                }
            }
        }

        }

        // Modal sheets anchor to the screen bottom, so they stay outside the
        // translated sheet above.
        if (showSleepTimer) {
            // Its own composable so the once-a-second countdown inside the open
            // sheet cannot invalidate this screen.
            SleepTimerSheetHost(
                viewModel = viewModel,
                activeMinutes = sleepTimerMinutes,
                onDismiss = { showSleepTimer = false },
            )
        }

        if (showEqualizer) {
            EqualizerSheet(
                state = equalizerState,
                dacPreset = dacPreset,
                dacEnabled = dacEnabled,
                dacState = dacState,
                outputRateOptions = outputRateOptions,
                dacEvents = viewModel.dacEvents,
                onToggle = viewModel::setEqualizerEnabled,
                onBandChange = viewModel::setEqualizerBand,
                onReset = viewModel::resetEqualizerBands,
                onDacEnabledChange = viewModel::setDacSimulatorEnabled,
                onDacPresetChange = viewModel::setDacPreset,
                onOutputRateChange = viewModel::setOutputRate,
                onDismiss = { showEqualizer = false },
            )
        }

        if (showAudioPath) {
            val pathInfo by viewModel.audioPathInfo.collectAsStateWithLifecycle()
            AudioPathSheet(
                info = pathInfo,
                song = song,
                properties = displayInfo,
                durationMs = state.durationMs,
                equalizer = equalizerState,
                dacPreset = dacPreset,
                dacEnabled = dacEnabled,
                dacConnected = dacState.connected,
                crossfadeSeconds = crossfadeSeconds,
                onDismiss = { showAudioPath = false },
            )
        }

        if (showAddToPlaylist) {
            AddToPlaylistSheet(
                playlists = playlistTargets,
                containingIds = containingPlaylists,
                // The sheet stays open on purpose: the chosen row flips to its
                // accent "Added" note right away, giving the same in-place
                // confirmation the like chip does.
                onPick = viewModel::addCurrentToPlaylist,
                onCreate = viewModel::createPlaylistWithCurrent,
                onDismiss = { showAddToPlaylist = false },
            )
        }

        if (showLyricCard) {
            val lyricCardLyrics by viewModel.lyricsState.collectAsStateWithLifecycle()
            LyricCardScreen(
                song = song,
                lyricsState = lyricCardLyrics,
                positionMs = state.positionMs,
                onDismiss = { showLyricCard = false },
            )
        }
    }
}

/**
 * The fully expanded chrome: header, the space the shared cover occupies, the
 * tags, the action chips, the seek bar and the transport row. Its alpha and
 * position are interpolated from [progress] and [tabProgress] in the draw
 * phase: as the panel opens the whole chrome fades and lifts away.
 */
@Composable
private fun ExpandedChrome(
    state: PlaybackUiState,
    trackInfo: AudioProperties?,
    song: Song?,
    title: String,
    artist: String?,
    interactive: Boolean,
    onCollapse: () -> Unit,
    onArtist: (Long) -> Unit,
    onSeek: (Long) -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onShuffle: () -> Unit,
    onRepeat: () -> Unit,
    onOpenMenu: () -> Unit,
    onLike: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onSongInfo: () -> Unit,
    onSleepTimer: () -> Unit,
    onAudioPath: () -> Unit,
    sleepTimerMinutes: Int?,
    sleepTimerEndMs: Long?,
    onEqualizer: () -> Unit,
    equalizerSupported: Boolean,
    coverSizePx: Float,
    coverSlidePx: Float,
    chromeRisePx: Float,
    progress: Animatable<Float, AnimationVector1D>,
    tabProgress: Animatable<Float, AnimationVector1D>,
) {
    val palette = LocalPlayerPalette.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .graphicsLayer {
                val reveal = ((progress.value - CHROME_FADE_START) / (1f - CHROME_FADE_START))
                    .coerceIn(0f, 1f)
                val panel = (tabProgress.value / CHROME_PANEL_FADE_END).coerceIn(0f, 1f)
                alpha = reveal * (1f - panel)
                translationY = (1f - reveal) * coverSlidePx - panel * chromeRisePx
            }
            .navigationBarsPadding()
            .padding(horizontal = SeaSpacing.xl),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(HEADER_HEIGHT),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 48dp targets that install no pointer node once disabled. While the
            // sheet is collapsed this header is parked over the bottom bar, and a
            // disabled Material IconButton would still swallow the taps meant for
            // the Home and Search icons underneath it.
            PlayerIconButton(onClick = onCollapse, enabled = interactive) {
                Icon(
                    imageVector = Icons.Rounded.ExpandMore,
                    contentDescription = stringResource(R.string.action_back),
                )
            }
            Spacer(Modifier.weight(1f))
            PlayerIconButton(onClick = onOpenMenu, enabled = interactive) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = stringResource(R.string.action_more),
                )
            }
        }

        // Reserved for the shared cover; it is placed by the layout above.
        Spacer(Modifier.height(with(LocalDensity.current) { coverSizePx.toDp() }))

        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth().padding(top = TITLE_TOP_GAP),
        )
        Text(
            text = artist ?: stringResource(R.string.unknown_artist),
            style = MaterialTheme.typography.titleMedium,
            color = palette.onPlayerSecondary,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = SeaSpacing.xs)
                .clickable(
                    enabled = interactive && (song?.artistId ?: 0L) != 0L,
                    onClick = { song?.let { onArtist(it.artistId) } },
                ),
        )

        TrackInfoLine(
            info = trackInfo,
            onInfo = onAudioPath,
            enabled = interactive,
            modifier = Modifier.fillMaxWidth().padding(top = SeaSpacing.sm),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = SeaSpacing.md)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(SeaSpacing.sm),
        ) {
            ActionChip(
                icon = if (song?.isFavorite == true) {
                    Icons.Rounded.Favorite
                } else {
                    Icons.Rounded.FavoriteBorder
                },
                label = stringResource(
                    if (song?.isFavorite == true) R.string.action_unlike else R.string.action_like,
                ),
                selected = song?.isFavorite == true,
                enabled = interactive && song != null,
                onClick = onLike,
            )
            ActionChip(
                icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                label = stringResource(R.string.action_add_to_playlist),
                enabled = interactive && song != null,
                onClick = onAddToPlaylist,
            )
            ActionChip(
                icon = Icons.Rounded.Info,
                label = stringResource(R.string.song_info_title),
                enabled = interactive && song != null,
                onClick = onSongInfo,
            )
            // The sleep-timer chip doubles as a live countdown. The ticking
            // state lives inside this one composable, so only the chip is
            // recomposed each second, never the rest of the player.
            SleepTimerActionChip(
                enabled = interactive,
                endMs = sleepTimerEndMs,
                onClick = onSleepTimer,
            )
            if (equalizerSupported) {
                ActionChip(
                    icon = Icons.Rounded.Equalizer,
                    label = stringResource(R.string.equalizer),
                    enabled = interactive,
                    onClick = onEqualizer,
                )
            }
        }

        SeekBar(
            positionMs = state.positionMs,
            durationMs = state.durationMs,
            onSeek = onSeek,
            enabled = interactive,
            modifier = Modifier.padding(top = SeaSpacing.lg),
        )

        TransportControls(
            isPlaying = state.isPlaying,
            buffering = state.isBuffering,
            shuffle = state.shuffle,
            repeatOne = state.repeatOne,
            repeatOn = state.repeatOn,
            hasNext = state.hasNext,
            hasPrevious = state.hasPrevious,
            enabled = interactive,
            onShuffle = onShuffle,
            onPrevious = onPrevious,
            onPlayPause = onTogglePlayPause,
            onNext = onNext,
            onRepeat = onRepeat,
            modifier = Modifier.padding(vertical = SeaSpacing.xl),
        )

        Spacer(Modifier.weight(1f))

        // Reserved for the tab row, which is drawn (and moved) by the panel layer.
        Spacer(Modifier.height(TABS_HEIGHT))
    }
}

/**
 * The panel: a compact header, the tab row that slides up from the sheet's
 * bottom, the selected tab's content riding with it, and the share pill. Every
 * position, alpha and offset is derived from [tabProgress] in the layout or draw
 * phase, so the morph follows the finger exactly and reverses precisely.
 */
@Composable
private fun PanelLayer(
    progress: Animatable<Float, AnimationVector1D>,
    tabProgress: Animatable<Float, AnimationVector1D>,
    tabsEnabled: Boolean,
    contentEnabled: Boolean,
    selectedTab: PlayerTab,
    onSelectTab: (PlayerTab) -> Unit,
    onClosePanel: () -> Unit,
    onPlayPause: () -> Unit,
    title: String,
    artist: String?,
    isPlaying: Boolean,
    buffering: Boolean,
    panelTopOpenPx: Float,
    panelTopRestPx: Float,
    screenHeightPx: Float,
    tabRowDrag: Modifier,
    panelSwipe: Modifier,
    onShare: () -> Unit,
    queue: @Composable (Modifier) -> Unit,
    lyrics: @Composable (Modifier) -> Unit,
) {
    val palette = LocalPlayerPalette.current
    val density = LocalDensity.current
    val columnHeightPx = (screenHeightPx - panelTopOpenPx).coerceAtLeast(1f)
    val columnHeight = with(density) { columnHeightPx.toDp() }
    val risePx = with(density) { PANEL_CONTENT_RISE.toPx() }

    Box(modifier = Modifier.fillMaxSize()) {
        // Compact header. The cover thumbnail on the left is the shared instance.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(COMPACT_HEADER)
                // Tapping the mini Now Playing header — the shared thumbnail and
                // the title block — is the second way out of the panel, beside
                // the chevron and the back gesture. It only installs a pointer
                // node while the panel is open, so it can never become a dead
                // spot over the main header. The chevron and the play/pause
                // button keep their own nodes and win the hit test.
                .then(
                    if (contentEnabled) Modifier.clickable(onClick = onClosePanel) else Modifier,
                )
                .padding(horizontal = SeaSpacing.gutter)
                .graphicsLayer {
                    alpha = ((tabProgress.value - COMPACT_FADE_START) / (1f - COMPACT_FADE_START))
                        .coerceIn(0f, 1f)
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // The one in-app way out of the panel. It and the back gesture both
            // call closePanel(), so they can never produce different results.
            // While the panel is closed this row is fully transparent but still
            // parked over the main header, so its close and play/pause controls
            // only install a pointer node while the panel is actually open —
            // otherwise they would be the invisible dead spot on top of the
            // header's own close and menu buttons.
            Box(
                modifier = Modifier
                    .size(PANEL_CHEVRON)
                    .clip(CircleShape)
                    .then(
                        if (contentEnabled) Modifier.clickable(onClick = onClosePanel) else Modifier,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.ExpandMore,
                    contentDescription = stringResource(R.string.action_back),
                )
            }
            Spacer(Modifier.width(SeaSpacing.sm))
            Spacer(Modifier.size(PANEL_THUMB))
            Spacer(Modifier.width(SeaSpacing.md))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = artist ?: stringResource(R.string.unknown_artist),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.onPlayerSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            PlayerIconButton(onClick = onPlayPause, enabled = contentEnabled) {
                PlayPauseIcon(isPlaying = isPlaying && !buffering)
            }
        }

        // The tab row and the content ride up together as one block.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(columnHeight)
                .offset {
                    IntOffset(
                        0,
                        lerp(panelTopRestPx, panelTopOpenPx, tabProgress.value).roundToInt(),
                    )
                },
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = ((progress.value - CHROME_FADE_START) / (1f - CHROME_FADE_START))
                            .coerceIn(0f, 1f)
                    },
            ) {
                PanelTabRow(
                    selectedTab = selectedTab,
                    enabled = tabsEnabled,
                    onSelectTab = onSelectTab,
                    panelProgress = tabProgress,
                    // The drag handle is only attached while the sheet is
                    // expanded: collapsed, this row is parked over the bottom
                    // bar and an unattached drag would swallow the bar's taps.
                    modifier = if (tabsEnabled) tabRowDrag else Modifier,
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clipToBounds()
                    // Flicking the content sideways swaps to the other tab. The
                    // node only exists while the panel is open, so on the closed
                    // sheet it can never become a dead strip over the bottom bar.
                    .then(if (contentEnabled) panelSwipe else Modifier)
                    .graphicsLayer {
                        val a = ((tabProgress.value - CONTENT_FADE_START) / (1f - CONTENT_FADE_START))
                            .coerceIn(0f, 1f)
                        alpha = a
                        translationY = (1f - a) * risePx
                    },
            ) {
                AnimatedContent(
                    targetState = selectedTab,
                    transitionSpec = {
                        val forward = targetState.ordinal > initialState.ordinal
                        val enter = if (forward) {
                            slideInHorizontally(
                                animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
                            ) { fullWidth -> fullWidth } +
                                fadeIn(animationSpec = tween(durationMillis = 150))
                        } else {
                            slideInHorizontally(
                                animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
                            ) { fullWidth -> -fullWidth } +
                                fadeIn(animationSpec = tween(durationMillis = 150))
                        }
                        val exit = if (forward) {
                            slideOutHorizontally(
                                animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
                            ) { fullWidth -> -fullWidth } +
                                fadeOut(animationSpec = tween(durationMillis = 150))
                        } else {
                            slideOutHorizontally(
                                animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
                            ) { fullWidth -> fullWidth } +
                                fadeOut(animationSpec = tween(durationMillis = 150))
                        }
                        (enter).togetherWith(exit).using(SizeTransform(clip = true))
                    },
                    label = "panelTab",
                ) { tab ->
                    when (tab) {
                        PlayerTab.UpNext -> queue(Modifier.fillMaxSize())
                        PlayerTab.Lyrics -> lyrics(Modifier.fillMaxSize())
                    }
                }
            }
        }

        if (selectedTab == PlayerTab.Lyrics) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = SeaSpacing.xl)
                    .graphicsLayer {
                        alpha = ((tabProgress.value - SHARE_FADE_START) / (1f - SHARE_FADE_START))
                            .coerceIn(0f, 1f)
                    },
            ) {
                SharePill(onClick = onShare, enabled = contentEnabled)
            }
        }
    }
}

/**
 * A 48dp icon button that installs no pointer node at all while it is disabled.
 *
 * Material's [IconButton] keeps a (non-consuming) pointer node even when
 * disabled, and Compose stops hit-testing anything behind a node that was hit —
 * so a disabled IconButton is still an invisible dead spot. The player draws
 * several of these layers over the library with only their alpha animated away,
 * and that is exactly what made the header's close / menu buttons and the Home
 * and Search tab icons unresponsive. This version simply adds nothing when it is
 * unable to be tapped.
 */
@Composable
private fun PlayerIconButton(
    onClick: () -> Unit,
    enabled: Boolean,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

/**
 * The two panel tabs, each half the width, with a short accent underline that
 * slides between them. The row itself is the drag handle for the whole panel.
 *
 * The underline only means anything once the panel is open, so it is faded in
 * with the panel's own [panelProgress] and stays hidden while the player is at
 * rest — a bare tab row should read as a hint, not as a selected state.
 */
@Composable
private fun PanelTabRow(
    selectedTab: PlayerTab,
    enabled: Boolean,
    onSelectTab: (PlayerTab) -> Unit,
    panelProgress: Animatable<Float, AnimationVector1D>,
    modifier: Modifier = Modifier,
) {
    val underlineFraction by animateFloatAsState(
        targetValue = if (selectedTab == PlayerTab.UpNext) 0f else 1f,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "tabUnderline",
    )

    BoxWithConstraints(modifier = modifier.fillMaxWidth().height(TABS_HEIGHT)) {
        val barWidth = constraints.maxWidth.toFloat()
        val underlinePx = with(LocalDensity.current) { INDICATOR_WIDTH.toPx() }

        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlayerTab.entries.forEach { tab ->
                PanelTabButton(
                    label = stringResource(tab.labelRes),
                    active = selectedTab == tab,
                    enabled = enabled,
                    onClick = { onSelectTab(tab) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                // Read in the layer phase, so the panel drag never recomposes
                // this row: the underline simply fades in as the panel opens.
                .graphicsLayer {
                    alpha = ((panelProgress.value - CONTENT_FADE_START) / (1f - CONTENT_FADE_START))
                        .coerceIn(0f, 1f)
                }
                .offset {
                    IntOffset(
                        (lerp(0.25f, 0.75f, underlineFraction) * barWidth - underlinePx / 2f)
                            .roundToInt(),
                        0,
                    )
                }
                .width(INDICATOR_WIDTH)
                .height(2.dp)
                .clip(CircleShape)
                .background(LocalPlayerPalette.current.accent),
        )
    }
}

@Composable
private fun PanelTabButton(
    label: String,
    active: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalPlayerPalette.current
    val labelColor by animateColorAsState(
        targetValue = if (active) palette.accent else palette.onPlayerDisabled,
        animationSpec = tween(durationMillis = 200),
        label = "tabLabelColor",
    )
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(MaterialTheme.shapes.small)
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = SeaSpacing.sm),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = labelColor,
        )
    }
}

/** The white "Share" pill that hands the track's lyrics to the system share sheet. */
@Composable
private fun SharePill(onClick: () -> Unit, enabled: Boolean, label: String = "") {
    // A plain Box, not a Surface: Material's Surface installs an empty
    // pointerInput that swallows touches even when it is fully transparent, so
    // at rest the pill would eat drags meant for the tab row underneath it.
    val palette = LocalPlayerPalette.current
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(palette.playButtonContainer)
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = SeaSpacing.lg, vertical = SeaSpacing.sm),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.Share,
                contentDescription = null,
                tint = palette.playButtonContent,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(SeaSpacing.sm))
            Text(
                text = if (label.isNotBlank()) label else stringResource(R.string.action_share),
                style = MaterialTheme.typography.labelLarge,
                color = palette.playButtonContent,
            )
        }
    }
}

/**
 * The label for a sleep-timer preset, taken from the same resources as the
 * sheet's rows so the chip and the menu always read identically.
 */
@Composable
private fun sleepTimerPresetLabel(minutes: Int?): String = when {
    minutes == null -> stringResource(R.string.sleep_timer)
    minutes >= 60 -> stringResource(R.string.sleep_timer_one_hour)
    else -> pluralStringResource(R.plurals.sleep_timer_minutes, minutes, minutes)
}

/** "mm:ss" below an hour, "h:mm:ss" above it. */
private fun formatCountdown(remainingMs: Long): String {
    val total = (remainingMs / 1_000L).coerceAtLeast(0L)
    val hours = total / 3_600L
    val minutes = (total % 3_600L) / 60L
    val seconds = total % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

/**
 * The sleep-timer pill. Inactive it reads "Sleep timer"; active it takes the
 * accent fill and counts down to the absolute end time held by the playback
 * connection. Only this node recomposes while it ticks.
 */
@Composable
private fun SleepTimerActionChip(
    enabled: Boolean,
    endMs: Long?,
    onClick: () -> Unit,
) {
    val active = endMs != null
    var nowMs by remember(endMs) { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(endMs) {
        val target = endMs ?: return@LaunchedEffect
        while (true) {
            val now = SystemClock.elapsedRealtime()
            nowMs = now
            val remaining = target - now
            if (remaining <= 0L) break
            // Land on the next whole second rather than a fixed 1s cadence, so
            // the digits stay in step with the clock and never drift.
            kotlinx.coroutines.delay(remaining % 1_000L + 1L)
        }
    }

    val remaining = if (active) (endMs - nowMs).coerceAtLeast(0L) else 0L
    val countdown = if (active) formatCountdown(remaining) else ""
    // Accessibility is refreshed per minute, not per second.
    val spokenMinutes = ((remaining + 59_999L) / 60_000L).toInt().coerceAtLeast(1)
    val description = if (active) {
        stringResource(R.string.sleep_timer_active, sleepTimerPresetLabel(spokenMinutes))
    } else {
        stringResource(R.string.sleep_timer)
    }
    ActionChip(
        icon = Icons.Rounded.Timer,
        label = if (active) countdown else description,
        enabled = enabled,
        selected = active,
        contentDescription = description,
        animateLabel = false,
        labelContent = {
            // Crossfade only between "off" and "on"; the per-second digits swap
            // instantly so the label never appears to slide every tick.
            Crossfade(targetState = active, animationSpec = tween(180), label = "sleepTimerLabel") { isActive ->
                Text(
                    text = if (isActive) countdown else stringResource(R.string.sleep_timer),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFeatureSettings = if (isActive) "tnum" else null,
                    ),
                    maxLines = 1,
                )
            }
        },
        onClick = onClick,
    )
}

/** Collects the sheet's countdown locally so the parent never subscribes to it. */
@Composable
private fun SleepTimerSheetHost(
    viewModel: NowPlayingViewModel,
    activeMinutes: Int?,
    onDismiss: () -> Unit,
) {
    val remainingMs by viewModel.sleepTimerRemainingMs.collectAsStateWithLifecycle()
    SleepTimerSheet(
        remainingMs = remainingMs,
        activeMinutes = activeMinutes,
        onSelect = { minutes ->
            viewModel.startSleepTimer(minutes)
            onDismiss()
        },
        onCancel = {
            viewModel.cancelSleepTimer()
            onDismiss()
        },
        onDismiss = onDismiss,
    )
}

/** A horizontally scrollable pill used for the player's secondary actions. */
@Composable
private fun ActionChip(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    selected: Boolean = false,
    contentDescription: String? = null,
    animateLabel: Boolean = true,
    labelContent: (@Composable () -> Unit)? = null,
) {
    val palette = LocalPlayerPalette.current
    // Container and content colours ease between states instead of snapping, so
    // the whole chip feels like one continuous surface while it resizes.
    val containerColor by animateColorAsState(
        targetValue = if (selected) palette.chipSelectedContainer else palette.chipContainer,
        animationSpec = tween(durationMillis = SeaMotion.FADE_MS),
        label = "chipContainerColor",
    )
    val contentColor by animateColorAsState(
        targetValue = when {
            !enabled -> palette.onPlayerDisabled
            selected -> palette.chipSelectedContent
            else -> palette.onPlayer
        },
        animationSpec = tween(durationMillis = SeaMotion.FADE_MS),
        label = "chipContentColor",
    )
    Surface(
        modifier = Modifier
            .clip(CircleShape)
            .clickable(
                enabled = enabled,
                onClickLabel = contentDescription,
                onClick = onClick,
            )
            .semantics { if (contentDescription != null) this.contentDescription = contentDescription }
            .animateContentSize(animationSpec = SeaMotion.settle()),
        shape = CircleShape,
        color = containerColor,
        contentColor = contentColor,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = SeaSpacing.md, vertical = SeaSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(SeaSpacing.sm))
            // The label changes length between "Like" and "Unlike", which
            // used to make the pill jump to a new width instantly. AnimatedContent
            // animates both the pill's width and slides the label sideways, so the
            // chip grows/shrinks smoothly on every toggle.
            if (labelContent != null) {
                labelContent()
            } else if (animateLabel) {
                AnimatedContent(
                    targetState = label,
                    transitionSpec = {
                        (
                            slideInHorizontally(animationSpec = SeaMotion.enter()) { full -> full } +
                                fadeIn(SeaMotion.fade())
                            ).togetherWith(
                            slideOutHorizontally(animationSpec = SeaMotion.settle()) { full -> -full } +
                                fadeOut(SeaMotion.fade()),
                        )
                    },
                    label = "chipLabel",
                ) { text ->
                    Text(
                        text = text,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                    )
                }
            } else {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * The codec / bit-depth / sample-rate / bitrate line under the title. It fades
 * and pops in as soon as the header is parsed, and collapses away when the
 * format is unknown so the layout never keeps an empty gap.
 */
@Composable
private fun TrackInfoLine(
    info: AudioProperties?,
    onInfo: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val palette = LocalPlayerPalette.current
    val haptics = LocalHapticFeedback.current
    AnimatedContent(
        targetState = info?.let { it.formatLabel() to it.qualityBadge() },
        transitionSpec = {
            (
                fadeIn(SeaMotion.fade()) +
                    scaleIn(initialScale = 0.92f, animationSpec = SeaMotion.enter())
                ).togetherWith(fadeOut(SeaMotion.fade()))
        },
        label = "trackInfo",
        modifier = modifier,
    ) { state ->
        val label = state?.first.orEmpty()
        val quality = state?.second ?: AudioQuality.None
        if (label.isEmpty()) {
            Spacer(Modifier)
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(percent = 50))
                    .clickable(enabled = enabled) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onInfo()
                    }
                    .padding(horizontal = SeaSpacing.sm, vertical = SeaSpacing.xxs),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (quality != AudioQuality.None) {
                    QualityBadge(quality)
                    Spacer(Modifier.width(SeaSpacing.xs))
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.onPlayerSecondary,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(SeaSpacing.xxs))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = stringResource(R.string.audio_path_title),
                    tint = palette.onPlayerSecondary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

/**
 * A small capsule next to the format line. Hi-Res is a soft gold that keeps a
 * dark gold label in light mode and a light gold label in dark mode, so the text
 * always stays above 4.5:1; Lossless is a quiet neutral tint.
 */
@Composable
private fun QualityBadge(quality: AudioQuality) {
    val palette = LocalPlayerPalette.current
    val lightSurface = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    val container: Color
    val content: Color
    when (quality) {
        AudioQuality.HiRes -> {
            container = Color(0xFFF5C542).copy(alpha = 0.18f)
            content = if (lightSurface) Color(0xFF6A4A00) else Color(0xFFF7D774)
        }

        AudioQuality.Lossless -> {
            container = palette.onPlayer.copy(alpha = 0.08f)
            content = palette.onPlayerSecondary
        }

        AudioQuality.Lossy -> {
            container = palette.onPlayer.copy(alpha = 0.06f)
            content = palette.onPlayerSecondary
        }

        AudioQuality.None -> return
    }
    val label = stringResource(
        when (quality) {
            AudioQuality.HiRes -> R.string.quality_hi_res
            AudioQuality.Lossless -> R.string.quality_lossless
            AudioQuality.Lossy -> R.string.quality_lossy
            AudioQuality.None -> return
        },
    )
    Box(
        modifier = Modifier
            .height(20.dp)
            .clip(RoundedCornerShape(percent = 50))
            .background(container)
            .padding(horizontal = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = content,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.3.sp,
            maxLines = 1,
        )
    }
}

/** "FLAC · 24-bit · 96 kHz · Stereo · 2304 kbps", skipping whatever was missing. */
private fun AudioProperties.formatLabel(): String = buildList {
    codec.takeIf { it.isNotBlank() }?.let(::add)
    bitsPerSample.takeIf { it > 0 }?.let { add("$it-bit") }
    sampleRateHz.takeIf { it > 0 }?.let { add(sampleRateLabel(it)) }
    channels.takeIf { it > 0 }?.let { add(channelsLabel(it)) }
    bitrateKbps.takeIf { it > 0 }?.let { add("$it kbps") }
}.joinToString(" · ")

private fun channelsLabel(count: Int): String = when (count) {
    1 -> "Mono"
    2 -> "Stereo"
    else -> "$count ch"
}

private fun sampleRateLabel(hz: Int): String {
    val khz = hz / 1_000.0
    val rounded = kotlin.math.round(khz * 10) / 10
    val text = if (rounded % 1.0 == 0.0) rounded.toInt().toString() else rounded.toString()
    return "$text kHz"
}

@Composable
private fun SeekBar(
    positionMs: Long,
    durationMs: Long,
    onSeek: (Long) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    // While the finger is down the thumb follows the drag, not the ticker.
    var dragMs by remember { mutableStateOf<Float?>(null) }
    val shown = dragMs?.toLong() ?: positionMs
    val live = durationMs > 0L
    val scrubEnabled = live && enabled
    val palette = LocalPlayerPalette.current

    Column(modifier = modifier.fillMaxWidth()) {
        Slider(
            value = if (live) (shown.toFloat() / durationMs).coerceIn(0f, 1f) else 0f,
            onValueChange = { fraction -> if (scrubEnabled) dragMs = fraction * durationMs },
            onValueChangeFinished = {
                dragMs?.let { onSeek(it.toLong()) }
                dragMs = null
            },
            enabled = scrubEnabled,
            colors = SliderDefaults.colors(
                thumbColor = palette.seekActive,
                activeTrackColor = palette.seekActive,
                inactiveTrackColor = palette.seekInactive,
                activeTickColor = Color.Transparent,
                inactiveTickColor = Color.Transparent,
                disabledThumbColor = palette.onPlayerDisabled,
                disabledActiveTrackColor = palette.onPlayerDisabled,
                disabledInactiveTrackColor = palette.seekInactive,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = formatDuration(shown),
                style = MaterialTheme.typography.labelMedium,
                color = palette.onPlayerSecondary,
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = formatDuration(durationMs),
                style = MaterialTheme.typography.labelMedium,
                color = palette.onPlayerSecondary,
            )
        }
    }
}

@Composable
private fun TransportControls(
    isPlaying: Boolean,
    buffering: Boolean,
    shuffle: Boolean,
    repeatOne: Boolean,
    repeatOn: Boolean,
    hasNext: Boolean,
    hasPrevious: Boolean,
    enabled: Boolean,
    onShuffle: () -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onRepeat: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalPlayerPalette.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onShuffle, enabled = enabled) {
            Icon(
                imageVector = Icons.Rounded.Shuffle,
                contentDescription = stringResource(
                    if (shuffle) R.string.playback_shuffle_off else R.string.playback_shuffle_on,
                ),
                tint = if (shuffle) palette.accent else palette.onPlayer,
            )
        }
        IconButton(onClick = onPrevious, enabled = enabled && hasPrevious) {
            Icon(
                imageVector = Icons.Rounded.SkipPrevious,
                contentDescription = stringResource(R.string.playback_previous),
                modifier = Modifier.size(36.dp),
            )
        }
        FilledIconButton(
            onClick = onPlayPause,
            enabled = enabled,
            modifier = Modifier.size(72.dp),
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = palette.playButtonContainer,
                contentColor = palette.playButtonContent,
            ),
        ) {
            PlayPauseIcon(isPlaying = isPlaying && !buffering, iconSize = 36.dp)
        }
        IconButton(onClick = onNext, enabled = enabled && hasNext) {
            Icon(
                imageVector = Icons.Rounded.SkipNext,
                contentDescription = stringResource(R.string.playback_next),
                modifier = Modifier.size(36.dp),
            )
        }
        IconButton(onClick = onRepeat, enabled = enabled) {
            Icon(
                imageVector = if (repeatOne) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                contentDescription = stringResource(
                    when {
                        repeatOne -> R.string.playback_repeat_one
                        repeatOn -> R.string.playback_repeat_off
                        else -> R.string.playback_repeat_all
                    },
                ),
                tint = if (repeatOn) palette.accent else palette.onPlayer,
            )
        }
    }
}

private fun playbackFraction(state: PlaybackUiState): Float =
    if (state.durationMs > 0L) {
        (state.positionMs.toFloat() / state.durationMs).coerceIn(0f, 1f)
    } else {
        0f
    }

/** The two panels the sheet can open. */
enum class PlayerTab(@StringRes val labelRes: Int) {
    UpNext(R.string.queue_title),
    Lyrics(R.string.lyrics_title),
}

/**
 * Runs [content] inside the player's own colour world. The palette is provided
 * as a composition local and a matching dark Material colour scheme is
 * installed, with the default content colour set to the palette's primary text
 * so un-tinted [Icon]s and [Text]s are light on the dark wash.
 */
@Composable
private fun PlayerScope(palette: PlayerPalette, content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalPlayerPalette provides palette,
        LocalContentColor provides palette.onPlayer,
    ) {
        MaterialTheme(colorScheme = palette.scheme, content = content)
    }
}

private val MINI_COVER = 44.dp

/** A thin lift under the expanded cover; kept subtle so it reads as depth. */

// Carousel pages carry their own shadow on the page's layer. The soft, slightly
// low-hanging elevation keeps the centre cover grounded without a hard edge,
// and the pad reserves space so the pager never clips the blur at its bounds.
private val CAROUSEL_SHADOW_PAD = 56.dp

/** Smooth 0..1 ramp with a gentle start and finish, used to fade shadows. */
private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
    val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/**
 * The cover's corner radius, matching [AlbumCoverShape] so a hand-drawn shadow
 * can never peek out from behind a sharper or rounder clip.
 */
private fun DrawScope.coverRadius(widthPx: Float, heightPx: Float): Float {
    val side = minOf(widthPx, heightPx)
    return (side * 0.07f).coerceIn(8.dp.toPx(), 22.dp.toPx())
}

/**
 * The one shadow used by every cover in the sheet: the centre and side pager
 * pages, and the single overlay cover that morphs between the mini strip, the
 * full square and the header thumbnail.
 *
 * It is drawn by hand with [drawBehind] instead of `Modifier.shadow` /
 * `shadowElevation`: a RenderNode elevation blur rasterises into a rectangle
 * while the pager animates, which showed up as a grey band mid-swipe.
 *
 * The shadow is integrated from [COVER_SHADOW_LAYERS] stacked rounded rects
 * whose alpha follows a quadratic ramp: the outermost layer is almost clear and
 * each step adds a little more, summing to [COVER_SHADOW_PEAK] right at the
 * cover edge. That integral reads as one smooth gradient instead of visible
 * steps, and the small spread keeps it thin and soft.
 *
 * The strength is a lambda read in the draw phase, so callers can derive it
 * from the running animations without recomposing per frame. Everything drawn
 * here lives on the cover's own graphics layer, so it follows that layer's
 * scale, offset and rotation for free (the dp sizes scale with it). `strength`
 * is expected to be continuous — there are no on/off switches anywhere.
 */
private fun Modifier.coverShadow(strength: () -> Float): Modifier = drawBehind {
    val s = strength()
    if (s <= 0.001f) return@drawBehind
    val radius = coverRadius(size.width, size.height)
    val spread = COVER_SHADOW_MAX_SPREAD.toPx()
    val drop = COVER_SHADOW_MAX_DROP.toPx()
    for (i in 0 until COVER_SHADOW_LAYERS) {
        val si = COVER_SHADOW_S[i]
        val alpha = COVER_SHADOW_ALPHA[i] * s
        if (alpha <= 0.0001f) continue
        val grow = spread * (1f - si)
        val layerDrop = drop * (1f - si) * 0.8f
        drawRoundRect(
            color = Color.Black.copy(alpha = alpha),
            topLeft = Offset(-grow, -grow + layerDrop),
            size = Size(size.width + grow * 2f, size.height + grow * 2f),
            cornerRadius = CornerRadius(radius + grow, radius + grow),
        )
    }
}

private const val COVER_SHADOW_LAYERS = 16
private const val COVER_SHADOW_PEAK = 0.14f
private val COVER_SHADOW_MAX_SPREAD = 18.dp
private val COVER_SHADOW_MAX_DROP = 8.dp

/** s_i = i / N: 0 at the outermost layer, approaching 1 at the cover edge. */
private val COVER_SHADOW_S = FloatArray(COVER_SHADOW_LAYERS) { i ->
    i / COVER_SHADOW_LAYERS.toFloat()
}

/** peak * (g(s + 1/N) - g(s)) with g(s) = s * s, so the steps sum to peak. */
private val COVER_SHADOW_ALPHA = FloatArray(COVER_SHADOW_LAYERS) { i ->
    val s = i / COVER_SHADOW_LAYERS.toFloat()
    val sNext = (i + 1) / COVER_SHADOW_LAYERS.toFloat()
    COVER_SHADOW_PEAK * (sNext * sNext - s * s)
}

/** The floating mini card: side margins, corner radius, inner padding and lift. */
private val CARD_MARGIN = 12.dp
private val CARD_RADIUS = 18.dp
private val CARD_PADDING = 12.dp
private val CARD_ELEVATION = 8.dp
private val HEADER_HEIGHT = 56.dp
private val TABS_HEIGHT = 56.dp
private val CHROME_SLIDE = 16.dp
private val CHROME_PANEL_RISE = 12.dp
private val PANEL_CONTENT_RISE = 24.dp
private val INDICATOR_WIDTH = 24.dp
private val COMPACT_HEADER = 64.dp
private val PANEL_THUMB = 40.dp
private val PANEL_CHEVRON = 48.dp

/** Breathing room between the cover and the title block below it. */
private val TITLE_TOP_GAP = 16.dp

/**
 * Height the chrome needs beside the cover, so the cover can be sized to fit.
 * It includes [TITLE_TOP_GAP] so the extra gap never pushes the transport row
 * off a short screen: the cover simply gives up that much height instead.
 */
private val FIXED_CHROME = 416.dp

private const val MINI_FADE_END = 0.25f
private const val CHROME_FADE_START = 0.55f
private const val CHROME_PANEL_FADE_END = 0.3f
private const val COMPACT_FADE_START = 0.6f
private const val CONTENT_FADE_START = 0.35f
private const val SHARE_FADE_START = 0.8f
private const val SETTLE_MS = 300
private const val TAB_SWITCH_MS = 200
private const val FLING_VELOCITY_PX = 1_200f

/** Values within this of 0 or 1 count as "settled" for the arbitration. */
private const val PANEL_EPS = 0.001f

/**
 * Release position that decides the panel by position once the release has no
 * meaningful fling: a deliberate slow drag more than about a third of the way
 * down (tabProgress below 0.65) closes it; otherwise it stays open.
 */
private const val PANEL_SETTLE_POSITION = 0.65f

/** How far a double-tap on the cover jumps the playhead. */
private const val SEEK_STEP_MS = 10_000L

/** Fraction of the width a panel swipe must cross to switch tab. */
private const val DRAG_SWIPE_FRACTION = 0.28f

/** How long the double-tap seek pill stays on screen, and its fade. */
private const val HINT_MS = 700L
private const val HINT_FADE_MS = 140

/**
 * The transient "+10 s / −10 s" readout shown over the cover after a double-tap
 * seek. The nonce lets a repeat gesture restart the dismissal timer.
 */
private data class SeekHint(val label: String, val nonce: Int)

/**
 * Who owns the current vertical gesture. Picked once when the gesture starts
 * and held until it ends, so a slow drag that carries the panel past halfway
 * can never also move the outer sheet.
 */
private enum class GestureOwner { None, Sheet, Panel }

/**
 * Debug-only trace of the gesture arbitration: which layer owns the gesture,
 * where both progresses are, and where a settle is heading. Filter logcat by
 * the tag below to watch a drag from start to settle.
 */
private fun logGesture(
    event: String,
    owner: GestureOwner,
    progress: Float,
    tabProgress: Float,
    target: Float?,
) {
    if (!BuildConfig.DEBUG) return
    Log.d(
        "PlayerSheetGesture",
        "$event owner=$owner progress=${progress.fixed3()} " +
            "tabProgress=${tabProgress.fixed3()} target=${target?.fixed3() ?: "-"}",
    )
}

private fun Float.fixed3(): String = "%.3f".format(this)
