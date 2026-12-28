package com.parth.reverie.features.settings

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.parth.reverie.core.designsystem.theme.ReverieSpacing
import com.parth.reverie.core.designsystem.theme.ReverieThemeDefaults
import com.parth.reverie.core.firebase.ProfileAvatar

@Composable
internal fun FullAvatarViewerDialog(
    displayName: String,
    localPath: String,
    remoteUrl: String,
    onDismiss: () -> Unit,
    onChangePhoto: () -> Unit,
) {
    val extended = ReverieThemeDefaults.colors
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF111116))
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp)
                    .align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Close profile photo",
                        tint = Color(0xFFFFF9F2),
                    )
                }
                Text(
                    text = displayName.ifBlank { "Profile Photo" },
                    style = MaterialTheme.typography.titleMedium,
                    color = Color(0xFFFFF9F2),
                )
                TextButton(
                    onClick = {
                        onDismiss()
                        onChangePhoto()
                    },
                ) {
                    Text(
                        text = if (localPath.isNotBlank() || remoteUrl.isNotBlank()) "Change Photo" else "Add Photo",
                        color = extended.gold,
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp, vertical = 96.dp),
                contentAlignment = Alignment.Center,
            ) {
                val hasPhoto = localPath.isNotBlank() || remoteUrl.isNotBlank()
                val fullLocalBitmap = remember(localPath) {
                    if (localPath.isNotBlank()) {
                        runCatching { BitmapFactory.decodeFile(localPath) }.getOrNull()
                    } else {
                        null
                    }
                }
                if (fullLocalBitmap != null) {
                    Image(
                        bitmap = fullLocalBitmap.asImageBitmap(),
                        contentDescription = "Full profile photo",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(16.dp)),
                    )
                } else if (hasPhoto) {
                    ProfileAvatar(
                        localPath = localPath.takeIf { it.isNotBlank() },
                        remoteUrl = remoteUrl.takeIf { it.isNotBlank() },
                        displayName = displayName,
                        size = 260.dp,
                    )
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        ProfileAvatar(
                            localPath = null,
                            remoteUrl = null,
                            displayName = displayName,
                            size = 180.dp,
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "No profile photo added yet",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFB3A99E),
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun AvatarCropPreviewDialog(
    previewPath: String,
    isSaving: Boolean,
    onSave: (zoom: Float, offsetXFrac: Float, offsetYFrac: Float) -> Unit,
    onCancel: () -> Unit,
) {
    val extended = ReverieThemeDefaults.colors
    val previewBitmap = remember(previewPath) {
        runCatching { BitmapFactory.decodeFile(previewPath) }.getOrNull()
    }
    var cropZoom by remember(previewPath) { mutableFloatStateOf(1f) }
    var cropOffsetX by remember(previewPath) { mutableFloatStateOf(0f) }
    var cropOffsetY by remember(previewPath) { mutableFloatStateOf(0f) }

    AlertDialog(
        onDismissRequest = onCancel,
        containerColor = extended.secondaryBackground,
        shape = MaterialTheme.shapes.large,
        title = {
            Text(
                text = "Crop & preview photo",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(200.dp)
                        .clip(CircleShape)
                        .background(extended.cardBackground)
                        .border(2.dp, extended.accent, CircleShape)
                        .pointerInput(previewPath) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                val sensitivity = 1f / 160f
                                cropOffsetX = (cropOffsetX + dragAmount.x * sensitivity).coerceIn(-1f, 1f)
                                cropOffsetY = (cropOffsetY + dragAmount.y * sensitivity).coerceIn(-1f, 1f)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (previewBitmap != null) {
                        Image(
                            bitmap = previewBitmap.asImageBitmap(),
                            contentDescription = "Crop profile photo preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer(
                                    scaleX = cropZoom,
                                    scaleY = cropZoom,
                                    translationX = cropOffsetX * 80f,
                                    translationY = cropOffsetY * 80f,
                                ),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(ReverieSpacing.sm))
                Text(
                    text = "Drag to reposition · Zoom ${"%.1f".format(cropZoom)}×",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Slider(
                    value = cropZoom,
                    onValueChange = { cropZoom = it },
                    valueRange = 1f..2.5f,
                    colors = SliderDefaults.colors(
                        thumbColor = extended.accent,
                        activeTrackColor = extended.gold,
                        inactiveTrackColor = extended.progressTrack,
                    ),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(cropZoom, cropOffsetX, cropOffsetY) },
                enabled = !isSaving,
            ) {
                Text("Save photo", color = MaterialTheme.colorScheme.onBackground)
            }
        },
        dismissButton = {
            TextButton(onClick = onCancel) {
                Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
    )
}

@Composable
internal fun DeleteAccountConfirmDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val extended = ReverieThemeDefaults.colors
    var understood by rememberSaveable { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = extended.secondaryBackground,
        shape = MaterialTheme.shapes.large,
        title = {
            Text(
                text = "Delete your account?",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(ReverieSpacing.sm)) {
                Text(
                    text = "This permanently deletes your Reverie account, profile, journal entries, rituals, Mind Movie metadata, time capsules, and uploaded cloud files. This action cannot be undone.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = understood,
                        onCheckedChange = { understood = it },
                        colors = CheckboxDefaults.colors(
                            checkedColor = MaterialTheme.colorScheme.error,
                        ),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "I understand this permanently removes my account and all cloud data.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = understood,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = Color.White,
                ),
            ) {
                Text("Delete Account")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
    )
}

@Composable
internal fun ReauthenticateForDeletionDialog(
    email: String?,
    hasPasswordProvider: Boolean,
    hasGoogleProvider: Boolean,
    isRunning: Boolean,
    errorMessage: String?,
    onReauthWithEmail: (String) -> Unit,
    onReauthWithGoogle: () -> Unit,
    onDismiss: () -> Unit,
) {
    val extended = ReverieThemeDefaults.colors
    var password by rememberSaveable { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { if (!isRunning) onDismiss() },
        containerColor = extended.secondaryBackground,
        shape = MaterialTheme.shapes.large,
        title = {
            Text(
                text = "Confirm your identity",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(ReverieSpacing.sm)) {
                Text(
                    text = "For your security, verify your identity before we permanently delete your account${if (!email.isNullOrBlank()) " ($email)" else ""} and cloud data.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (hasPasswordProvider) {
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Password") },
                        placeholder = { Text("Enter your current password") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = extended.secondaryBackground,
                            unfocusedContainerColor = extended.secondaryBackground,
                            focusedBorderColor = extended.accent,
                            unfocusedBorderColor = extended.subtleBorder,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = { onReauthWithEmail(password) },
                        enabled = !isRunning && password.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = Color.White,
                        ),
                    ) {
                        if (isRunning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = Color.White,
                            )
                        } else {
                            Text("Verify & Delete Account")
                        }
                    }
                }

                if (hasGoogleProvider) {
                    OutlinedButton(
                        onClick = onReauthWithGoogle,
                        enabled = !isRunning,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Verify with Google & Delete",
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }

                if (!hasPasswordProvider && !hasGoogleProvider) {
                    Text(
                        text = "Please sign out and sign back in, then try deleting your account again.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isRunning,
            ) {
                Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
    )
}
