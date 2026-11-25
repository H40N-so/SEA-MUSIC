package com.seamusic.ui.screens.nowplaying

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import com.seamusic.R
import com.seamusic.domain.model.Song
import com.seamusic.ui.components.rememberAlbumArt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

private enum class RenderAction { Share, Save }

data class CardState(
    val selected: Set<Int> = emptySet(),
    val backgroundStyle: Int = 0,
    val backgroundColor: Color = Color(0xFF121212),
    val gradient: Boolean = true,
    val textColor: Color = Color.White,
    val textColorCustom: Boolean = false,
    val fontFamily: Int = 0,
    val bold: Boolean = true,
    val italic: Boolean = false,
    val textSize: Float = 28f,
    val textAlign: Int = 0,
    val lineSpacing: Float = 1.25f,
    val showCover: Boolean = true,
    val showTitle: Boolean = true,
    val showArtist: Boolean = true,
    val showWatermark: Boolean = true,
    val coverShape: Int = 0,
    val cornerRadius: Float = 24f,
)

@Composable
fun LyricCardScreen(
    song: Song?,
    lyricsState: LyricsUiState,
    positionMs: Long,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val coverUrl = if (song != null) rememberAlbumArt(song) else null
    var coverBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var coverLoading by remember { mutableStateOf(false) }
    LaunchedEffect(coverUrl) {
        val url = coverUrl ?: return@LaunchedEffect
        coverLoading = true
        try {
            coverBitmap = withContext(Dispatchers.IO) {
                runCatching {
                    val loader = SingletonImageLoader.get(context)
                    val request = ImageRequest.Builder(context).data(url).build()
                    val result = loader.execute(request)
                    val image = (result as? SuccessResult)?.image
                    val raw = (image as? coil3.BitmapImage)?.bitmap
                    raw?.let { if (it.config == Bitmap.Config.HARDWARE) it.copy(Bitmap.Config.ARGB_8888, false) else it }
                }.onFailure {
                    android.util.Log.e("KartuLirik", "muat cover gagal: $url", it)
                }.getOrNull()
            }
        } finally {
            coverLoading = false
        }
    }
    val themePrimary = MaterialTheme.colorScheme.primary
    val coverSource = coverBitmap
    val coverImage = remember(coverSource) { coverSource?.asImageBitmap() }
    val dominantColor = remember(coverSource, themePrimary) {
        dominantColorOf(coverSource) ?: themePrimary
    }
    val prefs = remember { context.getSharedPreferences("lyric_card", Context.MODE_PRIVATE) }
    var state by remember { mutableStateOf(CardState()) }
    var loaded by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        state = state.copy(
            backgroundStyle = prefs.getInt("bgStyle", 0),
            backgroundColor = Color(prefs.getInt("bgColor", Color(0xFF121212).toArgb())),
            gradient = prefs.getBoolean("gradient", true),
            textSize = prefs.getFloat("textSize", 28f),
            textAlign = prefs.getInt("textAlign", 0),
            lineSpacing = prefs.getFloat("lineSpacing", 1.25f),
            bold = prefs.getBoolean("bold", true),
            italic = prefs.getBoolean("italic", false),
            coverShape = prefs.getInt("coverShape", 0),
            cornerRadius = prefs.getFloat("cornerRadius", 24f),
            showCover = prefs.getBoolean("showCover", true),
            showTitle = prefs.getBoolean("showTitle", true),
            showArtist = prefs.getBoolean("showArtist", true),
            showWatermark = prefs.getBoolean("showWatermark", true),
            fontFamily = prefs.getInt("fontFamily", 0),
            textColor = Color(prefs.getInt("textColor", Color.White.toArgb())),
            textColorCustom = prefs.getBoolean("textColorCustom", false),
        )
        loaded = true
    }
    fun persist(s: CardState) {
        prefs.edit().apply {
            putInt("bgStyle", s.backgroundStyle)
            putInt("bgColor", s.backgroundColor.toArgb())
            putBoolean("gradient", s.gradient)
            putFloat("textSize", s.textSize)
            putInt("textAlign", s.textAlign)
            putFloat("lineSpacing", s.lineSpacing)
            putBoolean("bold", s.bold)
            putBoolean("italic", s.italic)
            putInt("coverShape", s.coverShape)
            putFloat("cornerRadius", s.cornerRadius)
            putBoolean("showCover", s.showCover)
            putBoolean("showTitle", s.showTitle)
            putBoolean("showArtist", s.showArtist)
            putBoolean("showWatermark", s.showWatermark)
            putInt("fontFamily", s.fontFamily)
            putInt("textColor", s.textColor.toArgb())
            putBoolean("textColorCustom", s.textColorCustom)
            apply()
        }
    }
    fun update(next: CardState) {
        val backgroundChanged = next.backgroundStyle != state.backgroundStyle ||
            next.backgroundColor != state.backgroundColor
        val adjusted = if (backgroundChanged) next.copy(textColorCustom = false) else next
        state = adjusted
        persist(adjusted)
    }

    val allLines = remember(lyricsState) {
        when (val s = lyricsState) {
            is LyricsUiState.Content ->
                if (s.lyrics.hasSynced) s.lyrics.lines.map { it.text }
                else s.lyrics.plain.orEmpty().split('\n')
            else -> emptyList()
        }
    }
    val selectableLines = remember(allLines) {
        allLines.map { it.trim() }.filter { it.isNotEmpty() && it != "♪" }
    }
    val currentIndex = remember(lyricsState, positionMs, selectableLines) {
        when (val s = lyricsState) {
            is LyricsUiState.Content -> if (s.lyrics.hasSynced) {
                val active = s.lyrics.lines.indexOfLast { it.startMs <= positionMs }.coerceAtLeast(0)
                var result = 0
                var filtered = -1
                s.lyrics.lines.forEachIndexed { i, line ->
                    val text = line.text.trim()
                    if (text.isNotEmpty() && text != "♪") {
                        filtered++
                        if (i <= active) result = filtered
                    }
                }
                result.coerceIn(0, (selectableLines.size - 1).coerceAtLeast(0))
            } else 0
            else -> 0
        }
    }
    var selectionInitialized by remember { mutableStateOf(false) }
    LaunchedEffect(selectableLines, currentIndex, loaded) {
        if (!selectionInitialized && loaded && selectableLines.isNotEmpty()) {
            state = state.copy(selected = setOf(currentIndex.coerceIn(0, selectableLines.lastIndex)))
            selectionInitialized = true
        }
    }

    var editedLines by remember { mutableStateOf<Map<Int, String>>(emptyMap()) }
    val effectiveLines = remember(selectableLines, editedLines) {
        selectableLines.mapIndexed { index, line -> editedLines[index] ?: line }
    }

    var loading by remember { mutableStateOf(false) }
    var tab by remember { mutableStateOf(0) }
    var overflow by remember { mutableStateOf(false) }
    var editingIndex by remember { mutableStateOf<Int?>(null) }
    var editingText by remember { mutableStateOf("") }

    var pendingRender by remember { mutableStateOf<RenderAction?>(null) }
    val renderLayer = rememberGraphicsLayer()

    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val screenHeightPx = with(density) { configuration.screenHeightDp.dp.toPx() }
    val offsetY = remember { Animatable(screenHeightPx) }
    val scope = rememberCoroutineScope()
    var closing by remember { mutableStateOf(false) }

    fun requestClose() {
        if (closing || loading) return
        closing = true
        scope.launch {
            offsetY.animateTo(screenHeightPx, tween(260, easing = FastOutLinearInEasing))
            onDismiss()
        }
    }

    LaunchedEffect(Unit) {
        offsetY.animateTo(0f, tween(320, easing = FastOutSlowInEasing))
    }

    BackHandler { requestClose() }

    val dragEnabled = !loading && !closing
    val dragModifier = Modifier.draggable(
        state = rememberDraggableState { delta ->
            if (dragEnabled) {
                scope.launch {
                    offsetY.snapTo((offsetY.value + delta).coerceIn(0f, screenHeightPx))
                }
            }
        },
        orientation = Orientation.Vertical,
        enabled = dragEnabled,
        onDragStopped = { velocity ->
            if (!dragEnabled) return@draggable
            if (offsetY.value > screenHeightPx * 0.25f || velocity > 1000f) {
                requestClose()
            } else {
                scope.launch {
                    offsetY.animateTo(
                        0f,
                        spring(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow),
                    )
                }
            }
        },
    )

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = (0.4f * (1f - offsetY.value / screenHeightPx)).coerceIn(0f, 0.4f) }
                .background(Color.Black),
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { translationY = offsetY.value }
                .background(MaterialTheme.colorScheme.surface),
        ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .padding(horizontal = 4.dp)
                    .then(dragModifier),
            ) {
                IconButton(
                    modifier = Modifier.align(Alignment.CenterStart),
                    onClick = { requestClose() },
                ) {
                    Icon(Icons.Rounded.ExpandMore, contentDescription = stringResource(R.string.lyric_card_close))
                }
                Text(
                    text = stringResource(R.string.lyric_card_title),
                    modifier = Modifier.align(Alignment.Center),
                    style = MaterialTheme.typography.titleMedium,
                )
            }

            PreviewArea(
                modifier = Modifier.fillMaxWidth().then(dragModifier),
                state = state,
                song = song,
                coverBitmap = coverImage,
                lines = effectiveLines,
                dominantColor = dominantColor,
                renderLayer = renderLayer,
                onOverflow = { overflow = it },
            )

            if (overflow) {
                Text(
                    text = stringResource(R.string.lyric_card_too_many_lines),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                )
            }

            Column(modifier = Modifier.fillMaxWidth().weight(1f).clipToBounds()) {
                TabRow(selectedTabIndex = tab) {
                    listOf(
                        R.string.lyric_card_tab_lyrics,
                        R.string.lyric_card_tab_style,
                        R.string.lyric_card_tab_text,
                        R.string.lyric_card_tab_display,
                    ).forEachIndexed { index, res ->
                        Tab(selected = tab == index, onClick = { tab = index }) {
                            Text(
                                text = stringResource(res),
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 10.dp),
                            )
                        }
                    }
                }
                Box(modifier = Modifier.fillMaxWidth().weight(1f).clipToBounds()) {
                    when (tab) {
                        0 -> LyricsTab(
                            lines = effectiveLines,
                            state = state,
                            currentIndex = currentIndex,
                            onChange = ::update,
                            onEdit = { index ->
                                editingIndex = index
                                editingText = effectiveLines.getOrNull(index).orEmpty()
                            },
                        )
                        1 -> StyleTab(state, dominantColor, ::update)
                        2 -> TextTab(state, dominantColor, ::update)
                        else -> DisplayTab(state, ::update)
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val enabled = state.selected.isNotEmpty() && !loading && !coverLoading
                Button(
                    modifier = Modifier.weight(1f).height(52.dp),
                    enabled = enabled,
                    onClick = { pendingRender = RenderAction.Share },
                ) { Text(stringResource(R.string.lyric_card_share)) }
                Button(
                    modifier = Modifier.weight(1f).height(52.dp),
                    enabled = enabled,
                    onClick = { pendingRender = RenderAction.Save },
                ) { Text(stringResource(R.string.lyric_card_save)) }
            }
        }

        if (loading) {
            Box(
                modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.lyric_card_processing), color = Color.White)
                }
            }
        }
        }
    }

    LaunchedEffect(pendingRender) {
        val action = pendingRender ?: return@LaunchedEffect
        loading = true
        try {
            withFrameNanos { }
            val raw = runCatching {
                renderLayer.toImageBitmap().asAndroidBitmap()
            }.onFailure {
                android.util.Log.e("KartuLirik", "render gagal: toImageBitmap", it)
            }.getOrNull()
            val bitmap = raw?.let { src ->
                withContext(Dispatchers.IO) {
                    runCatching {
                        val software = src.toSoftwareBitmap()
                        if (software.width == 1080 && software.height == 1350) software
                        else Bitmap.createScaledBitmap(software, 1080, 1350, true)
                    }.onFailure {
                        android.util.Log.e(
                            "KartuLirik",
                            "render gagal: scale ${src.width}x${src.height} config=${src.config}",
                            it,
                        )
                    }.getOrNull()
                }
            }
            if (action == RenderAction.Share) {
                val uri = if (bitmap != null) withContext(Dispatchers.IO) { savePng(context, bitmap) } else null
                if (uri != null) {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "image/png"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    val chooser = Intent.createChooser(send, null)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(chooser)
                } else {
                    android.util.Log.e("KartuLirik", "share gagal: uri null (bitmap=$bitmap)")
                    Toast.makeText(context, R.string.lyric_card_error, Toast.LENGTH_SHORT).show()
                }
            } else {
                val saved = if (bitmap != null) saveToGallery(context, bitmap) else false
                Toast.makeText(
                    context,
                    if (saved) R.string.lyric_card_saved else R.string.lyric_card_error,
                    Toast.LENGTH_SHORT,
                ).show()
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.e("KartuLirik", "render/simpan gagal", e)
            Toast.makeText(context, R.string.lyric_card_error, Toast.LENGTH_SHORT).show()
        } finally {
            loading = false
            pendingRender = null
        }
    }

    val index = editingIndex
    if (index != null) {
        AlertDialog(
            onDismissRequest = { editingIndex = null },
            title = { Text(stringResource(R.string.lyric_card_edit_title)) },
            text = {
                OutlinedTextField(
                    value = editingText,
                    onValueChange = { editingText = it },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    editedLines = editedLines + (index to editingText)
                    editingIndex = null
                }) { Text(stringResource(R.string.lyric_card_save_edit)) }
            },
            dismissButton = {
                TextButton(onClick = { editingIndex = null }) {
                    Text(stringResource(R.string.lyric_card_cancel))
                }
            },
        )
    }
}

@Composable
private fun PreviewArea(
    modifier: Modifier,
    state: CardState,
    song: Song?,
    coverBitmap: ImageBitmap?,
    lines: List<String>,
    dominantColor: Color,
    renderLayer: androidx.compose.ui.graphics.layer.GraphicsLayer,
    onOverflow: (Boolean) -> Unit,
) {
    BoxWithConstraints(modifier = modifier, contentAlignment = Alignment.Center) {
        val cardHeight = minOf(400.dp, (maxWidth - 32.dp) * 1.25f).coerceAtLeast(1.dp)
        val cardWidth = cardHeight * 0.8f
        LyricCard(
            state = state,
            song = song,
            coverBitmap = coverBitmap,
            allLines = lines,
            dominantColor = dominantColor,
            modifier = Modifier
                .size(width = cardWidth, height = cardHeight)
                .shadow(8.dp, RoundedCornerShape(state.cornerRadius.dp), clip = false)
                .clip(RoundedCornerShape(state.cornerRadius.dp))
                .clipToBounds()
                .drawWithContent {
                    renderLayer.record { this@drawWithContent.drawContent() }
                    drawLayer(renderLayer)
                },
            onOverflow = onOverflow,
        )
    }
}

@Composable
fun LyricCard(
    state: CardState,
    song: Song?,
    coverBitmap: ImageBitmap?,
    allLines: List<String>,
    dominantColor: Color,
    modifier: Modifier = Modifier,
    onOverflow: (Boolean) -> Unit = {},
) {
    val density = LocalDensity.current
    val palette = cardPalette(state, dominantColor)
    val textColor = if (state.textColorCustom) state.textColor else palette.text
    val selected = state.selected.sorted().mapNotNull { allLines.getOrNull(it) }
    val measurer = rememberTextMeasurer()

    BoxWithConstraints(modifier = modifier) {
        val cardWidthDp = maxWidth
        val cardWidthPx = with(density) { cardWidthDp.toPx() }
        val cardHeightPx = with(density) { maxHeight.toPx() }
        val u = cardWidthPx / 360f
        val densityPx = density.density

        fun uDp(v: Float): Dp = (v * u / densityPx).dp
        fun uSp(v: Float) = (v * u / densityPx).sp

        val radius = state.cornerRadius * u / densityPx
        val brush = if (state.gradient) {
            Brush.verticalGradient(listOf(palette.top, palette.bottom))
        } else {
            SolidColor(palette.top)
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(radius.dp))
                .background(brush),
        ) {
            val paddingPx = 24f * u
            val hasHeader = state.showCover || state.showTitle || state.showArtist
            val headerHeightPx = if (hasHeader) (56f + 16f) * u else 0f
            val footerHeightPx = if (state.showWatermark) (10f * 1.25f + 8f) * u else 0f
            val lyricsWidthPx = cardWidthPx - paddingPx * 2f
            val lyricsHeightPx = (cardHeightPx - paddingPx * 2f - headerHeightPx - footerHeightPx)
                .coerceAtLeast(24f * u)
            val gapPx = 12f * u

            val baseStyle = TextStyle(
                fontFamily = fontFamilyOf(state.fontFamily),
                fontWeight = if (state.bold) FontWeight.Bold else FontWeight.Normal,
                fontStyle = if (state.italic) FontStyle.Italic else FontStyle.Normal,
                textAlign = textAlignOf(state.textAlign),
            )
            val fit = remember(
                selected, cardWidthPx, cardHeightPx, u, densityPx,
                state.fontFamily, state.bold, state.italic, state.textAlign, state.textSize,
                state.lineSpacing, state.showCover, state.showTitle, state.showArtist,
                state.showWatermark,
            ) {
                computeFittedSize(
                    measurer = measurer,
                    lines = selected,
                    maxWidthPx = lyricsWidthPx.toInt(),
                    availableHeightPx = lyricsHeightPx.toInt(),
                    gapPx = gapPx.toInt(),
                    baseStyle = baseStyle,
                    maxSize = state.textSize,
                    lineSpacing = state.lineSpacing,
                )
            }
            val fitted = fit.first
            val overflow = fit.second
            LaunchedEffect(overflow) { onOverflow(overflow) }

            Column(modifier = Modifier.fillMaxSize().padding(uDp(24f))) {
                if (hasHeader) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (state.showCover) {
                            CoverBox(
                                bitmap = coverBitmap,
                                fallback = MaterialTheme.colorScheme.primary,
                                shape = state.coverShape,
                                size = uDp(56f),
                                radius = uDp(10f),
                                iconSize = uDp(24f),
                            )
                            Spacer(Modifier.width(uDp(12f)))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            if (state.showTitle && song != null) {
                                Text(
                                    text = song.title,
                                    color = textColor,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = uSp(16f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (state.showArtist && song != null) {
                                Text(
                                    text = song.artist,
                                    color = textColor.copy(alpha = 0.85f),
                                    fontSize = uSp(13f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(uDp(16f)))
                }

                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth().clipToBounds(),
                    verticalArrangement = Arrangement.Center,
                ) {
                    selected.forEachIndexed { index, line ->
                        Text(
                            text = line,
                            color = textColor,
                            fontFamily = fontFamilyOf(state.fontFamily),
                            fontWeight = if (state.bold) FontWeight.Bold else FontWeight.Normal,
                            fontStyle = if (state.italic) FontStyle.Italic else FontStyle.Normal,
                            fontSize = uSp(fitted),
                            lineHeight = (fitted * state.lineSpacing * u / densityPx).sp,
                            textAlign = textAlignOf(state.textAlign),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (index < selected.lastIndex) {
                            Spacer(Modifier.height(uDp(12f)))
                        }
                    }
                }

                if (state.showWatermark) {
                    Spacer(Modifier.height(uDp(8f)))
                    Text(
                        text = stringResource(R.string.lyric_card_watermark),
                        color = textColor.copy(alpha = 0.55f),
                        fontSize = uSp(10f),
                    )
                }
            }
        }
    }
}

@Composable
private fun CoverBox(
    bitmap: ImageBitmap?,
    fallback: Color,
    shape: Int,
    size: Dp,
    radius: Dp,
    iconSize: Dp,
) {
    val clipShape = when (shape) {
        1 -> CircleShape
        2 -> RoundedCornerShape(0.dp)
        else -> RoundedCornerShape(radius)
    }
    Box(
        modifier = Modifier.size(size).clip(clipShape).background(fallback),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Icon(
                Icons.Default.MusicNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

@Composable
private fun LyricsTab(
    lines: List<String>,
    state: CardState,
    currentIndex: Int,
    onChange: (CardState) -> Unit,
    onEdit: (Int) -> Unit,
) {
    val listState = rememberLazyListState()
    var showLimit by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (lines.isNotEmpty()) {
            listState.scrollToItem((currentIndex - 2).coerceAtLeast(0))
        }
    }
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.lyric_card_selected_count, state.selected.size),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
            )
            TextButton(onClick = { onChange(state.copy(selected = emptySet())) }) {
                Text(stringResource(R.string.lyric_card_clear_all))
            }
        }
        if (showLimit) {
            Text(
                text = stringResource(R.string.lyrics_share_limit),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
            )
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxWidth().weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(vertical = 6.dp),
        ) {
            itemsIndexed(lines) { index, line ->
                val checked = state.selected.contains(index)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (checked) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                            else Color.Transparent,
                        )
                        .clickable {
                            val next = if (checked) {
                                showLimit = false
                                state.selected - index
                            } else if (state.selected.size >= 6) {
                                showLimit = true
                                state.selected
                            } else {
                                showLimit = false
                                state.selected + index
                            }
                            if (next != state.selected) onChange(state.copy(selected = next))
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = null,
                        modifier = Modifier.size(24.dp),
                    )
                    Spacer(Modifier.width(14.dp))
                    Text(
                        text = line,
                        modifier = Modifier.weight(1f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (checked) {
                        Spacer(Modifier.width(8.dp))
                        IconButton(
                            onClick = { onEdit(index) },
                            modifier = Modifier.size(40.dp),
                        ) {
                            Icon(
                                Icons.Default.Edit,
                                contentDescription = stringResource(R.string.lyric_card_edit_line),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StyleTab(
    state: CardState,
    dominantColor: Color,
    onChange: (CardState) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(stringResource(R.string.lyric_card_background), style = MaterialTheme.typography.labelLarge)
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            listOf(
                R.string.lyric_card_preset_cover to 0,
                R.string.lyric_card_preset_dark to 1,
                R.string.lyric_card_preset_light to 2,
                R.string.lyric_card_preset_black to 3,
                R.string.lyric_card_preset_white to 4,
            ).forEach { (label, style) ->
                TextButton(onClick = {
                    onChange(
                        state.copy(
                            backgroundStyle = style,
                            backgroundColor = when (style) {
                                1 -> Color(0xFF1B1B1B)
                                2 -> Color(0xFFF7F7F7)
                                3 -> Color.Black
                                4 -> Color.White
                                else -> dominantColor
                            },
                            textColorCustom = false,
                        ),
                    )
                }) { Text(stringResource(label)) }
            }
        }
        Text(stringResource(R.string.lyric_card_background), style = MaterialTheme.typography.labelLarge)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                Color(0xFF1F2937), Color(0xFF7F1D1D), Color(0xFF14532D), Color(0xFF1E3A8A),
                Color(0xFF581C87), Color(0xFF78350F), Color(0xFF374151), Color(0xFF831843),
            ).forEach { color ->
                val selected = state.backgroundStyle == 5 && state.backgroundColor == color
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(color)
                        .border(
                            2.dp,
                            if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                            CircleShape,
                        )
                        .clickable {
                            onChange(
                                state.copy(
                                    backgroundStyle = 5,
                                    backgroundColor = color,
                                    textColorCustom = false,
                                ),
                            )
                        },
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.lyric_card_gradient), modifier = Modifier.weight(1f))
            Switch(checked = state.gradient, onCheckedChange = { onChange(state.copy(gradient = it)) })
        }
    }
}

@Composable
private fun TextTab(
    state: CardState,
    dominantColor: Color,
    onChange: (CardState) -> Unit,
) {
    val palette = cardPalette(state, dominantColor)
    val actualText = if (state.textColorCustom) state.textColor else palette.text
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(stringResource(R.string.lyric_card_font), style = MaterialTheme.typography.labelLarge)
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            listOf(
                R.string.lyric_card_font_default to 0,
                R.string.lyric_card_font_serif to 1,
                R.string.lyric_card_font_mono to 2,
                R.string.lyric_card_font_cursive to 3,
            ).forEach { (label, index) ->
                TextButton(onClick = { onChange(state.copy(fontFamily = index)) }) {
                    Text(stringResource(label))
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.lyric_card_bold), modifier = Modifier.weight(1f))
            Switch(checked = state.bold, onCheckedChange = { onChange(state.copy(bold = it)) })
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.lyric_card_italic), modifier = Modifier.weight(1f))
            Switch(checked = state.italic, onCheckedChange = { onChange(state.copy(italic = it)) })
        }
        Text(stringResource(R.string.lyric_card_size))
        Slider(
            value = state.textSize,
            onValueChange = { onChange(state.copy(textSize = it)) },
            valueRange = 16f..48f,
        )
        Text(stringResource(R.string.lyric_card_align))
        Row {
            TextButton(onClick = { onChange(state.copy(textAlign = 0)) }) {
                Text(stringResource(R.string.lyric_card_align_left))
            }
            TextButton(onClick = { onChange(state.copy(textAlign = 1)) }) {
                Text(stringResource(R.string.lyric_card_align_center))
            }
            TextButton(onClick = { onChange(state.copy(textAlign = 2)) }) {
                Text(stringResource(R.string.lyric_card_align_right))
            }
        }
        Text(stringResource(R.string.lyric_card_line_spacing))
        Slider(
            value = state.lineSpacing,
            onValueChange = { onChange(state.copy(lineSpacing = it)) },
            valueRange = 1f..2f,
        )
        Text(stringResource(R.string.lyric_card_text_color))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(Color.White, Color.Black, Color(0xFFFDE047), Color(0xFF67E8F9), Color(0xFFFCA5A5)).forEach { color ->
                val selected = state.textColorCustom && state.textColor == color
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(color)
                        .border(
                            2.dp,
                            if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                            CircleShape,
                        )
                        .clickable {
                            onChange(state.copy(textColor = color, textColorCustom = true))
                        },
                )
            }
        }
        if (contrastRatio(actualText, palette.top) < 4.5f) {
            Text(
                text = stringResource(R.string.lyric_card_contrast_warning),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun DisplayTab(state: CardState, onChange: (CardState) -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ToggleRow(R.string.lyric_card_show_cover, state.showCover) { onChange(state.copy(showCover = it)) }
        ToggleRow(R.string.lyric_card_show_title, state.showTitle) { onChange(state.copy(showTitle = it)) }
        ToggleRow(R.string.lyric_card_show_artist, state.showArtist) { onChange(state.copy(showArtist = it)) }
        ToggleRow(R.string.lyric_card_show_watermark, state.showWatermark) { onChange(state.copy(showWatermark = it)) }
        Text(stringResource(R.string.lyric_card_cover_shape), style = MaterialTheme.typography.labelLarge)
        Row {
            listOf(
                R.string.lyric_card_shape_rounded to 0,
                R.string.lyric_card_shape_circle to 1,
                R.string.lyric_card_shape_square to 2,
            ).forEach { (label, index) ->
                TextButton(onClick = { onChange(state.copy(coverShape = index)) }) {
                    Text(stringResource(label))
                }
            }
        }
        Text(stringResource(R.string.lyric_card_corner_radius))
        Slider(
            value = state.cornerRadius,
            onValueChange = { onChange(state.copy(cornerRadius = it)) },
            valueRange = 0f..48f,
        )
    }
}

@Composable
private fun ToggleRow(label: Int, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(label), modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

private data class CardPalette(val top: Color, val bottom: Color, val text: Color)

private fun cardPalette(state: CardState, dominantColor: Color): CardPalette {
    val top = when (state.backgroundStyle) {
        1 -> Color(0xFF1B1B1B)
        2 -> Color(0xFFF7F7F7)
        3 -> Color(0xFF050505)
        4 -> Color.White
        0 -> adjustValue(dominantColor, 0.60f)
        else -> state.backgroundColor
    }
    val bottom = when (state.backgroundStyle) {
        1 -> Color(0xFF0C0C0C)
        2 -> Color(0xFFE2E2E2)
        3 -> Color.Black
        4 -> Color(0xFFEDEDED)
        0 -> adjustValue(dominantColor, 0.38f)
        else -> lerp(state.backgroundColor, Color.Black, 0.30f)
    }
    return CardPalette(top, bottom, autoTextColor(top))
}

private fun autoTextColor(background: Color): Color =
    if (contrastRatio(Color.White, background) >= contrastRatio(Color.Black, background)) {
        Color.White
    } else {
        Color.Black
    }

private fun adjustValue(color: Color, value: Float): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(color.toArgb(), hsv)
    hsv[2] = value.coerceIn(0f, 1f)
    return Color(android.graphics.Color.HSVToColor(hsv))
}

private fun computeFittedSize(
    measurer: TextMeasurer,
    lines: List<String>,
    maxWidthPx: Int,
    availableHeightPx: Int,
    gapPx: Int,
    baseStyle: TextStyle,
    maxSize: Float,
    lineSpacing: Float,
): Pair<Float, Boolean> {
    if (lines.isEmpty()) return 16f to false

    fun fits(size: Float): Boolean {
        val style = baseStyle.copy(
            fontSize = size.sp,
            lineHeight = (size * lineSpacing).sp,
        )
        var total = 0
        lines.forEachIndexed { index, line ->
            val result = measurer.measure(
                text = AnnotatedString(line),
                style = style,
                constraints = Constraints(maxWidth = maxWidthPx),
            )
            total += result.size.height
            if (index < lines.lastIndex) total += gapPx
        }
        return total <= availableHeightPx
    }

    if (!fits(16f)) return 16f to true
    var low = 16f
    var high = maxSize.coerceIn(16f, 48f)
    repeat(8) {
        val mid = (low + high) / 2f
        if (fits(mid)) low = mid else high = mid
    }
    return low to false
}

private fun fontFamilyOf(index: Int): FontFamily = when (index) {
    1 -> FontFamily.Serif
    2 -> FontFamily.Monospace
    3 -> FontFamily.Cursive
    else -> FontFamily.Default
}

private fun textAlignOf(index: Int): TextAlign = when (index) {
    1 -> TextAlign.Center
    2 -> TextAlign.End
    else -> TextAlign.Start
}

private fun contrastRatio(a: Color, b: Color): Float {
    val first = a.luminance() + 0.05f
    val second = b.luminance() + 0.05f
    return if (first > second) first / second else second / first
}

private fun dominantColorOf(bitmap: Bitmap?): Color? {
    if (bitmap == null) return null
    val small = Bitmap.createScaledBitmap(bitmap, 16, 16, true)
    var filteredRed = 0
    var filteredGreen = 0
    var filteredBlue = 0
    var filteredCount = 0
    var allRed = 0
    var allGreen = 0
    var allBlue = 0
    var allCount = 0
    val hsv = FloatArray(3)
    for (x in 0 until small.width) {
        for (y in 0 until small.height) {
            val color = small.getPixel(x, y)
            val r = android.graphics.Color.red(color)
            val g = android.graphics.Color.green(color)
            val b = android.graphics.Color.blue(color)
            allRed += r
            allGreen += g
            allBlue += b
            allCount++
            android.graphics.Color.RGBToHSV(r, g, b, hsv)
            if (hsv[1] >= 0.18f && hsv[2] in 0.12f..0.92f) {
                filteredRed += r
                filteredGreen += g
                filteredBlue += b
                filteredCount++
            }
        }
    }
    if (allCount == 0) return null
    val useFiltered = filteredCount > 0
    val count = if (useFiltered) filteredCount else allCount
    val red = if (useFiltered) filteredRed else allRed
    val green = if (useFiltered) filteredGreen else allGreen
    val blue = if (useFiltered) filteredBlue else allBlue
    return Color(red / count, green / count, blue / count)
}

private fun Bitmap.toSoftwareBitmap(): Bitmap {
    if (config == Bitmap.Config.ARGB_8888) return this
    val copy = copy(Bitmap.Config.ARGB_8888, false)
    return copy ?: Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also {
        android.graphics.Canvas(it).drawBitmap(this, 0f, 0f, null)
    }
}

private fun savePng(context: Context, bitmap: Bitmap): Uri? = runCatching {
    val dir = File(context.cacheDir, "share").apply { mkdirs() }
    dir.listFiles()?.forEach { it.delete() }
    val file = File(dir, "lyric_card.png")
    FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}.onFailure {
    android.util.Log.e("KartuLirik", "simpan file share gagal: ${bitmap.width}x${bitmap.height}", it)
}.getOrNull()

private suspend fun saveToGallery(context: Context, bitmap: Bitmap): Boolean = withContext(Dispatchers.IO) {
    runCatching {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "SEA_MUSIC_${System.currentTimeMillis()}.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/SEA MUSIC")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IllegalStateException("insert MediaStore mengembalikan null")
        try {
            resolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            } ?: throw IllegalStateException("openOutputStream null untuk $uri")
            val update = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
            resolver.update(uri, update, null, null)
            android.util.Log.d("KartuLirik", "galeri ok: $uri ${bitmap.width}x${bitmap.height}")
            true
        } catch (t: Throwable) {
            runCatching { resolver.delete(uri, null, null) }
            throw t
        }
    }.onFailure {
        android.util.Log.e("KartuLirik", "simpan galeri gagal: ${bitmap.width}x${bitmap.height}", it)
    }.getOrDefault(false)
}
