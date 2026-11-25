package com.seamusic.ui.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.seamusic.R
import com.seamusic.ui.theme.SeaSpacing

/** Shown by every library screen while the scan has found nothing yet. */
@Composable
fun LibraryEmptyState(
    onRescan: () -> Unit,
    modifier: Modifier = Modifier,
) {
    EmptyState(
        icon = Icons.Rounded.LibraryMusic,
        title = stringResource(R.string.empty_library_title),
        body = stringResource(R.string.empty_library_body),
        modifier = modifier,
        action = {
            Button(onClick = onRescan) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(SeaSpacing.sm))
                Text(stringResource(R.string.action_rescan))
            }
        },
    )
}
