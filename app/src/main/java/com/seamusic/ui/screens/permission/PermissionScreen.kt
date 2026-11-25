package com.seamusic.ui.screens.permission

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import com.seamusic.R
import com.seamusic.core.permission.appSettingsIntent
import com.seamusic.core.permission.audioReadPermissions
import com.seamusic.ui.components.SeaWordmark
import com.seamusic.ui.theme.SeaSpacing

/**
 * The one screen shown before the library is reachable. It asks for the audio
 * permission appropriate to the platform, and after a refusal it explains the
 * situation and offers the system settings instead of asking again.
 */
@Composable
fun PermissionScreen(
    onGranted: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var denied by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        if (result.values.all { it }) onGranted() else denied = true
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = SeaSpacing.xxl, vertical = SeaSpacing.xxxl),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SeaWordmark(style = MaterialTheme.typography.displaySmall)
        Text(
            text = stringResource(
                if (denied) R.string.permission_denied_title else R.string.permission_title,
            ),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = SeaSpacing.xxl),
        )
        Text(
            text = stringResource(
                if (denied) R.string.permission_denied_body else R.string.permission_body,
            ),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = SeaSpacing.md),
        )
        Button(
            onClick = {
                if (denied) {
                    context.startActivity(context.appSettingsIntent())
                } else {
                    launcher.launch(audioReadPermissions())
                }
            },
            modifier = Modifier.padding(top = SeaSpacing.xxl),
        ) {
            Text(
                stringResource(
                    if (denied) R.string.permission_open_settings else R.string.permission_action,
                ),
            )
        }
    }
}
