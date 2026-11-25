package com.seamusic.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import com.seamusic.R

/**
 * The SEA MUSIC wordmark: the app name set in the display family with wide
 * tracking. Used on the splash, the permission screen and About so the name is
 * always rendered the same way.
 */
@Composable
fun SeaWordmark(
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.headlineMedium,
    color: Color = MaterialTheme.colorScheme.onSurface,
) {
    Text(
        text = stringResource(R.string.app_name),
        style = style.copy(letterSpacing = 2.5.sp),
        color = color,
        maxLines = 1,
        modifier = modifier,
    )
}
