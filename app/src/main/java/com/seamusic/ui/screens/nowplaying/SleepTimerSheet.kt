package com.seamusic.ui.screens.nowplaying

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.seamusic.R
import com.seamusic.core.util.formatDuration
import com.seamusic.ui.components.SeaBottomSheet
import com.seamusic.ui.theme.SeaSpacing

private val SLEEP_OPTIONS = listOf(5, 10, 15, 30, 45, 60)

/**
 * Preset sleep-timer durations. While a timer runs, the sheet shows the
 * countdown and offers a single cancel action in place of the presets.
 */
@Composable
fun SleepTimerSheet(
    remainingMs: Long?,
    activeMinutes: Int? = null,
    onSelect: (Int) -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
) {
    SeaBottomSheet(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = SeaSpacing.xxl),
        ) {
            Text(
                text = stringResource(R.string.sleep_timer_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = SeaSpacing.gutter, vertical = SeaSpacing.md),
            )
            Text(
                text = if (remainingMs != null) {
                    stringResource(R.string.sleep_timer_pauses_in, formatDuration(remainingMs))
                } else {
                    stringResource(R.string.sleep_timer_hint)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = SeaSpacing.gutter),
            )

            if (remainingMs != null) {
                Spacer(Modifier.height(SeaSpacing.sm))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SleepRow(
                    label = stringResource(R.string.sleep_timer_turn_off),
                    onClick = onCancel,
                    selected = false,
                )
                return@Column
            }

            Spacer(Modifier.height(SeaSpacing.md))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SLEEP_OPTIONS.forEach { minutes ->
                SleepRow(
                    label = if (minutes == 60) {
                        stringResource(R.string.sleep_timer_one_hour)
                    } else {
                        pluralStringResource(R.plurals.sleep_timer_minutes, minutes, minutes)
                    },
                    onClick = { onSelect(minutes) },
                    selected = minutes == activeMinutes,
                )
            }
        }
    }
}

@Composable
private fun SleepRow(label: String, onClick: () -> Unit, selected: Boolean = false) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                role = Role.Button,
                onClickLabel = label,
                onClick = onClick,
            )
            .padding(horizontal = SeaSpacing.gutter, vertical = SeaSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = if (selected) Icons.Rounded.Check else Icons.Rounded.Timer,
            contentDescription = null,
            tint = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            modifier = Modifier.padding(start = SeaSpacing.md),
        )
    }
}
