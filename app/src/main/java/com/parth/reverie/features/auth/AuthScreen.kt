package com.parth.reverie.features.auth

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.parth.reverie.core.designsystem.components.PrimaryButton
import com.parth.reverie.core.designsystem.components.SecondaryButton
import com.parth.reverie.core.designsystem.illustrations.CelestialCrescentIllustration
import com.parth.reverie.core.designsystem.theme.ReverieSpacing
import com.parth.reverie.core.designsystem.theme.ReverieThemeDefaults

@Composable
fun AuthRoute(
    viewModel: AuthViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    AuthScreen(
        uiState = uiState,
        onContinueWithGoogle = { viewModel.continueWithGoogle(context) },
        onSelectMode = viewModel::selectMode,
        onDisplayNameChanged = viewModel::onDisplayNameChanged,
        onEmailChanged = viewModel::onEmailChanged,
        onPasswordChanged = viewModel::onPasswordChanged,
        onSubmitEmail = viewModel::submitEmailForm,
    )
}

@Composable
fun AuthScreen(
    uiState: AuthUiState,
    onContinueWithGoogle: () -> Unit,
    onSelectMode: (AuthMode) -> Unit,
    onDisplayNameChanged: (String) -> Unit,
    onEmailChanged: (String) -> Unit,
    onPasswordChanged: (String) -> Unit,
    onSubmitEmail: () -> Unit,
) {
    val extended = ReverieThemeDefaults.colors
    var legalDialog by rememberSaveable { mutableStateOf<LegalDocType?>(null) }

    legalDialog?.let { doc ->
        LegalDocumentDialog(
            type = doc,
            onDismiss = { legalDialog = null },
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = ReverieSpacing.MaxContentWidth)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ReverieSpacing.ScreenHorizontal)
                .padding(top = ReverieSpacing.md, bottom = ReverieSpacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AnimatedContent(
                targetState = uiState.mode,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                modifier = Modifier.weight(1f, fill = true),
                label = "authModeContent",
            ) { mode ->
                when (mode) {
                    AuthMode.WELCOME -> AuthWelcomeContent(
                        uiState = uiState,
                        onContinueWithGoogle = onContinueWithGoogle,
                        onOpenEmailSignUp = { onSelectMode(AuthMode.REGISTER) },
                        onOpenEmailSignIn = { onSelectMode(AuthMode.SIGN_IN) },
                    )
                    AuthMode.REGISTER,
                    AuthMode.SIGN_IN,
                    AuthMode.RESET_PASSWORD,
                    -> EmailAuthContent(
                        uiState = uiState,
                        onBack = { onSelectMode(AuthMode.WELCOME) },
                        onSelectMode = onSelectMode,
                        onDisplayNameChanged = onDisplayNameChanged,
                        onEmailChanged = onEmailChanged,
                        onPasswordChanged = onPasswordChanged,
                        onSubmit = onSubmitEmail,
                        onContinueWithGoogle = onContinueWithGoogle,
                    )
                }
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.md))

            // Privacy Policy & Terms of Service
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(bottom = ReverieSpacing.xs),
            ) {
                Text(
                    text = "Privacy Policy",
                    style = MaterialTheme.typography.labelSmall.copy(textDecoration = TextDecoration.Underline),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { legalDialog = LegalDocType.PRIVACY }
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                )
                Text(
                    text = "·",
                    style = MaterialTheme.typography.labelSmall,
                    color = extended.subtleBorderStrong,
                )
                Text(
                    text = "Terms of Service",
                    style = MaterialTheme.typography.labelSmall.copy(textDecoration = TextDecoration.Underline),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { legalDialog = LegalDocType.TERMS }
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun AuthWelcomeContent(
    uiState: AuthUiState,
    onContinueWithGoogle: () -> Unit,
    onOpenEmailSignUp: () -> Unit,
    onOpenEmailSignIn: () -> Unit,
) {
    val extended = ReverieThemeDefaults.colors
    val busy = uiState.isLoading || uiState.isGoogleLoading

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(modifier = Modifier.height(ReverieSpacing.xl))

        // Reverie brand emblem
        CelestialCrescentIllustration(size = 148.dp)

        Spacer(modifier = Modifier.height(ReverieSpacing.md))

        Text(
            text = "REVERIE",
            style = MaterialTheme.typography.labelMedium.copy(
                letterSpacing = MaterialTheme.typography.labelMedium.letterSpacing * 2.2f,
            ),
            color = extended.accent,
        )

        Spacer(modifier = Modifier.height(ReverieSpacing.sm))

        Text(
            text = "A quieter space to become who you want to be.",
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .widthIn(max = 320.dp)
                .semantics { heading() },
        )

        Spacer(modifier = Modifier.height(ReverieSpacing.sm))

        Text(
            text = "Shape your daily rituals, visualize your future, reflect with intention, and keep your journey with you everywhere.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 300.dp),
        )

        if (!uiState.errorMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(ReverieSpacing.md))
            Text(
                text = uiState.errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 300.dp),
            )
        }

        Spacer(modifier = Modifier.height(ReverieSpacing.xxl))

        // Continue with Google
        GoogleSignInButton(
            isLoading = uiState.isGoogleLoading,
            enabled = !busy,
            onClick = onContinueWithGoogle,
        )

        Spacer(modifier = Modifier.height(ReverieSpacing.md))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        ) {
            HorizontalDivider(modifier = Modifier.weight(1f), color = extended.divider)
            Text(
                text = "or",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp),
            )
            HorizontalDivider(modifier = Modifier.weight(1f), color = extended.divider)
        }

        Spacer(modifier = Modifier.height(ReverieSpacing.md))

        PrimaryButton(
            text = "Continue with Email",
            enabled = !busy,
            onClick = onOpenEmailSignUp,
        )

        Spacer(modifier = Modifier.height(ReverieSpacing.sm))

        TextButton(
            onClick = onOpenEmailSignIn,
            enabled = !busy,
        ) {
            Text(
                text = "Already have an account? Sign in",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
    }
}

@Composable
private fun EmailAuthContent(
    uiState: AuthUiState,
    onBack: () -> Unit,
    onSelectMode: (AuthMode) -> Unit,
    onDisplayNameChanged: (String) -> Unit,
    onEmailChanged: (String) -> Unit,
    onPasswordChanged: (String) -> Unit,
    onSubmit: () -> Unit,
    onContinueWithGoogle: () -> Unit,
) {
    val extended = ReverieThemeDefaults.colors
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    val busy = uiState.isLoading || uiState.isGoogleLoading

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = extended.secondaryBackground,
        unfocusedContainerColor = extended.secondaryBackground,
        focusedBorderColor = extended.accent,
        unfocusedBorderColor = extended.subtleBorderStrong,
        cursorColor = MaterialTheme.colorScheme.onBackground,
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, enabled = !busy) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
            Text(
                text = when (uiState.mode) {
                    AuthMode.REGISTER -> "Create your account"
                    AuthMode.SIGN_IN -> "Welcome back"
                    AuthMode.RESET_PASSWORD -> "Reset password"
                    AuthMode.WELCOME -> ""
                },
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() },
            )
        }

        Spacer(modifier = Modifier.height(ReverieSpacing.md))

        if (uiState.mode != AuthMode.RESET_PASSWORD) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    AuthMode.REGISTER to "Create Account",
                    AuthMode.SIGN_IN to "Sign In",
                ).forEach { (mode, label) ->
                    val selected = uiState.mode == mode
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .background(
                                if (selected) MaterialTheme.colorScheme.onBackground
                                else extended.secondaryBackground,
                            )
                            .border(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.onBackground
                                else extended.subtleBorderStrong,
                                CircleShape,
                            )
                            .clickable(enabled = !busy) { onSelectMode(mode) }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) MaterialTheme.colorScheme.background
                            else MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(ReverieSpacing.lg))
        } else {
            Text(
                text = "Enter the email associated with your account and we'll send you a link to reset your password.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(ReverieSpacing.lg))
        }

        if (uiState.mode == AuthMode.REGISTER) {
            OutlinedTextField(
                value = uiState.displayName,
                onValueChange = onDisplayNameChanged,
                label = { Text("Name (optional)") },
                singleLine = true,
                enabled = !busy,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                shape = RoundedCornerShape(16.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(ReverieSpacing.sm))
        }

        OutlinedTextField(
            value = uiState.email,
            onValueChange = onEmailChanged,
            label = { Text("Email address") },
            singleLine = true,
            enabled = !busy,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            shape = RoundedCornerShape(16.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth(),
        )

        if (uiState.mode != AuthMode.RESET_PASSWORD) {
            Spacer(modifier = Modifier.height(ReverieSpacing.sm))
            OutlinedTextField(
                value = uiState.password,
                onValueChange = onPasswordChanged,
                label = { Text("Password") },
                singleLine = true,
                enabled = !busy,
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                trailingIcon = {
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = if (passwordVisible) "Hide password" else "Show password",
                        )
                    }
                },
                shape = RoundedCornerShape(16.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (!uiState.errorMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(ReverieSpacing.sm))
            Text(
                text = uiState.errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }

        if (!uiState.infoMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(ReverieSpacing.sm))
            Text(
                text = uiState.infoMessage,
                style = MaterialTheme.typography.bodySmall,
                color = extended.accent,
            )
        }

        Spacer(modifier = Modifier.height(ReverieSpacing.lg))

        PrimaryButton(
            text = when (uiState.mode) {
                AuthMode.REGISTER -> "Create Account"
                AuthMode.SIGN_IN -> "Sign In"
                AuthMode.RESET_PASSWORD -> "Send Reset Link"
                AuthMode.WELCOME -> "Continue"
            },
            isLoading = uiState.isLoading,
            enabled = !busy,
            onClick = onSubmit,
        )

        if (uiState.mode == AuthMode.SIGN_IN) {
            Spacer(modifier = Modifier.height(ReverieSpacing.xs))
            TextButton(
                onClick = { onSelectMode(AuthMode.RESET_PASSWORD) },
                enabled = !busy,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                Text("Forgot password?", color = MaterialTheme.colorScheme.secondary)
            }
        } else if (uiState.mode == AuthMode.RESET_PASSWORD) {
            Spacer(modifier = Modifier.height(ReverieSpacing.xs))
            TextButton(
                onClick = { onSelectMode(AuthMode.SIGN_IN) },
                enabled = !busy,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                Text("Back to Sign In", color = MaterialTheme.colorScheme.secondary)
            }
        }

        if (uiState.mode != AuthMode.RESET_PASSWORD) {
            Spacer(modifier = Modifier.height(ReverieSpacing.md))
            SecondaryButton(
                text = "Continue with Google",
                enabled = !busy,
                onClick = onContinueWithGoogle,
            )
        }
    }
}

@Composable
private fun GoogleSignInButton(
    isLoading: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val extended = ReverieThemeDefaults.colors
    OutlinedButton(
        onClick = onClick,
        enabled = enabled && !isLoading,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = ReverieSpacing.ButtonHeight),
        shape = CircleShape,
        border = BorderStroke(1.dp, extended.subtleBorderStrong),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = extended.secondaryBackground,
            contentColor = MaterialTheme.colorScheme.onBackground,
        ),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
                color = extended.accent,
            )
        } else {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFFFFFFF))
                    .border(0.8.dp, extended.subtleBorderStrong, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "G",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color(0xFF4285F4),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = "Continue with Google",
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

private enum class LegalDocType(val title: String, val body: String) {
    PRIVACY(
        title = "Privacy Policy",
        body = "Your reflections, rituals, affirmations, goals, profile photo, and time capsules belong strictly to your account and are accessible only when you are signed in.\n\n" +
            "Your account data is protected per user and never shared with other users or sold to third parties. Vision board photos and voice recordings remain on your device unless otherwise stated.\n\n" +
            "You can update your profile or permanently delete your account and all associated data anytime from Settings.",
    ),
    TERMS(
        title = "Terms of Service",
        body = "Reverie is designed for personal mindfulness, journaling, and daily reflection. It is not a medical, psychological, or therapeutic substitute.\n\n" +
            "By creating an account, you agree to keep your sign-in credentials secure and use Reverie responsibly for personal growth.\n\n" +
            "You retain full ownership of the content you write and may delete your account at any time.",
    ),
}

@Composable
private fun LegalDocumentDialog(
    type: LegalDocType,
    onDismiss: () -> Unit,
) {
    val extended = ReverieThemeDefaults.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = extended.secondaryBackground,
        shape = MaterialTheme.shapes.large,
        title = {
            Text(
                text = type.title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = type.body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "Close",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
        },
    )
}
