package com.reverie.app.features.mindmovie.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.StayCurrentLandscape
import androidx.compose.material.icons.outlined.StayCurrentPortrait
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.reverie.app.core.designsystem.components.AppCard
import com.reverie.app.core.designsystem.theme.ReverieThemeDefaults
import com.reverie.app.domain.models.MindMovieOrientation

/**
 * Editorial orientation chooser shown before launching Mind Movie playback.
 * Lets the user start in either Portrait (9:16) or Landscape (16:9) mode.
 */
@Composable
fun PlaybackOrientationPickerDialog(
    onSelectOrientation: (MindMovieOrientation) -> Unit,
    onDismiss: () -> Unit,
) {
    val extended = ReverieThemeDefaults.colors

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = extended.secondaryBackground,
        shape = MaterialTheme.shapes.large,
        title = {
            Column {
                Text(
                    text = "Choose Playback Mode",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "You can switch orientation anytime while watching.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MindMovieOrientation.entries.forEach { mode ->
                    AppCard(
                        onClick = { onSelectOrientation(mode) },
                        containerColor = extended.cardBackground,
                        shape = RoundedCornerShape(18.dp),
                        elevation = 0.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(extended.secondaryBackground),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = if (mode == MindMovieOrientation.PORTRAIT) {
                                        Icons.Outlined.StayCurrentPortrait
                                    } else {
                                        Icons.Outlined.StayCurrentLandscape
                                    },
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onBackground,
                                    )
                                    Text(
                                        text = mode.aspectLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(extended.secondaryBackground)
                                            .padding(horizontal = 8.dp, vertical = 2.dp),
                                    )
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = mode.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
    )
}
