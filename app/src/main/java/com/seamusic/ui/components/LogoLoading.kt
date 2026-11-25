package com.seamusic.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.seamusic.R

/**
 * The first screen of a cold start: the app mark inside a circle, centred on the
 * app background. Deliberately static — no spinner and no looping animation — so
 * it reads as the brand rather than as a wait. It is swapped out for the real
 * content once the first frame is ready.
 */
@Composable
fun LogoLoading(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.logo_splash),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(LogoSize)
                .clip(CircleShape),
        )
    }
}

private val LogoSize = 160.dp
