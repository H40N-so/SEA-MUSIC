package com.seamusic.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.ui.graphics.vector.ImageVector
import com.seamusic.R
import kotlinx.serialization.Serializable

/**
 * Type-safe navigation routes. Every destination is a serializable object or
 * data class so the navigation graph never relies on stringly-typed paths.
 */

/** The shell destination holding the swipeable top-level pages. */
@Serializable
data object MainRoute

@Serializable
data object ArtistsRoute

@Serializable
data object LikedSongsRoute

@Serializable
data object SettingsRoute

@Serializable
data object RecapRoute

@Serializable
data class AlbumDetailRoute(val albumId: Long)

@Serializable
data class ArtistDetailRoute(val artistId: Long)

@Serializable
data class PlaylistDetailRoute(val playlistId: Long)

/** The five pages of the main pager, in display order. */
enum class TopLevelDestination(
    @param:StringRes val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    Home(R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home),
    Songs(R.string.nav_songs, Icons.Rounded.LibraryMusic, Icons.Outlined.LibraryMusic),
    Albums(R.string.nav_albums, Icons.Rounded.Album, Icons.Outlined.Album),
    Playlists(
        R.string.nav_playlists,
        Icons.AutoMirrored.Rounded.QueueMusic,
        Icons.AutoMirrored.Outlined.QueueMusic,
    ),
    Search(R.string.nav_search, Icons.Rounded.Search, Icons.Outlined.Search),
}
