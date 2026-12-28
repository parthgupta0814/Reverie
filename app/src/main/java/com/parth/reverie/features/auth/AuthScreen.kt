package com.parth.reverie.features.auth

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
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.parth.reverie.core.designsystem.components.AppCard
import com.parth.reverie.core.designsystem.components.PrimaryButton
import com.parth.reverie.core.designsystem.theme.ReverieSpacing
import com.parth.reverie.core.designsystem.theme.ReverieThemeDefaults

@Composable
fun AuthRoute(
    onBack: () -> Unit,
    onAuthenticated: () -> Unit,
    viewModel: AuthViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.authCompleted) {
        if (uiState.authCompleted) onAuthenticated()
    }

    AuthScreen(
        uiState = uiState,
        onBack = onBack,
        onSelectMode = viewModel::selectMode,
        onDisplayNameChanged = viewModel::onDisplayNameChanged,
        onEmailChanged = viewModel::onEmailChanged,
        onPasswordChanged = viewModel::onPasswordChanged,
        onSubmit = viewModel::submit,
    )
}

@Composable
fun AuthScreen(
    uiState: AuthUiState,
    onBack: () -> Unit,
    onSelectMode: (AuthMode) -> Unit,
    onDisplayNameChanged: (String) -> Unit,
    onEmailChanged: (String) -> Unit,
    onPasswordChanged: (String) -> Unit,
    onSubmit: () -> Unit,
) {
    val extended = ReverieThemeDefaults.colors
    var passwordVisible by rememberSaveable { mutableStateOf(false) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = extended.secondaryBackground,
        unfocusedContainerColor = extended.secondaryBackground,
        focusedBorderColor = extended.accent,
        unfocusedBorderColor = extended.subtleBorderStrong,
        cursorColor = MaterialTheme.colorScheme.onBackground,
    )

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
                .padding(top = ReverieSpacing.sm, bottom = ReverieSpacing.xxl),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Text(
                    text = when (uiState.mode) {
                        AuthMode.REGISTER -> "Create Account"
                        AuthMode.SIGN_IN -> "Sign In"
                        AuthMode.RESET_PASSWORD -> "Reset Password"
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.md))

            // Mode switcher pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(AuthMode.REGISTER to "Create Account", AuthMode.SIGN_IN to "Sign In").forEach { (mode, label) ->
                    val selected = uiState.mode == mode
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .background(if (selected) MaterialTheme.colorScheme.onBackground else extended.secondaryBackground)
                            .border(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.onBackground else extended.subtleBorderStrong,
                                CircleShape,
                            )
                            .clickable { onSelectMode(mode) }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.md))

            if (uiState.accountState.isGuest && uiState.mode == AuthMode.REGISTER) {
                AppCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = extended.cardBackground.copy(alpha = 0.78f),
                    shape = RoundedCornerShape(18.dp),
                    elevation = 0.dp,
                    contentPadding = PaddingValues(14.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.CloudDone,
                            contentDescription = null,
                            tint = extended.accent,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Upgrading from Guest preserves all existing local data — journals, rituals, Mind Movies, Time Capsules, and progress — with zero duplication.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(ReverieSpacing.md))
            }

            if (uiState.mode == AuthMode.REGISTER) {
                OutlinedTextField(
                    value = uiState.displayName,
                    onValueChange = onDisplayNameChanged,
                    label = { Text("Name (optional)") },
                    singleLine = true,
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

            if (uiState.errorMessage != null) {
                Spacer(modifier = Modifier.height(ReverieSpacing.sm))
                Text(
                    text = uiState.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            if (uiState.infoMessage != null) {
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
                    AuthMode.REGISTER -> if (uiState.accountState.isAuthenticated && uiState.accountState.isAnonymous) {
                        "LINK & BACK UP ACCOUNT"
                    } else {
                        "CREATE ACCOUNT"
                    }
                    AuthMode.SIGN_IN -> "SIGN IN"
                    AuthMode.RESET_PASSWORD -> "SEND RESET EMAIL"
                },
                isLoading = uiState.isLoading,
                onClick = onSubmit,
                modifier = Modifier.fillMaxWidth(),
            )

            if (uiState.mode == AuthMode.SIGN_IN) {
                Spacer(modifier = Modifier.height(ReverieSpacing.xs))
                TextButton(
                    onClick = { onSelectMode(AuthMode.RESET_PASSWORD) },
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    Text("Forgot password?", color = MaterialTheme.colorScheme.secondary)
                }
            } else if (uiState.mode == AuthMode.RESET_PASSWORD) {
                Spacer(modifier = Modifier.height(ReverieSpacing.xs))
                TextButton(
                    onClick = { onSelectMode(AuthMode.SIGN_IN) },
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    Text("Back to Sign In", color = MaterialTheme.colorScheme.secondary)
                }
            }
        }
    }
}
