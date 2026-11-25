package com.seamusic.core.util

import android.content.ContentUris
import android.net.Uri
import android.os.Build
import android.provider.MediaStore

/**
 * Playable content URI for a MediaStore audio row. The volume-scoped collection
 * only exists from Q onward; older versions still publish the flat one.
 */
fun audioContentUri(id: Long): Uri = ContentUris.withAppendedId(audioCollection(), id)

private fun audioCollection(): Uri =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
    } else {
        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
    }
