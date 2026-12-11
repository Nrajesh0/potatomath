package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.SoundEffectEngine
import com.example.data.local.UserProfileEntity
import com.example.ui.components.AtmosphericScreenCanvas
import com.example.ui.components.CleanCard
import com.example.ui.components.SegmentedControl
import com.example.ui.theme.BricolageFontFamily
import com.example.ui.theme.LocalNumSparkPalette

enum class AuthMode(val label: String) {
    LOGIN("Sign In"),
    SIGN_UP("Sign Up"),
    FORGOT_PASSWORD("Reset")
}

@Composable
fun AuthScreen(
    profile: UserProfileEntity,
    onUpdateDisplayName: (String) -> Unit,
    onShowToast: (String) -> Unit,
    onBack: () -> Unit,
    initialMode: AuthMode = AuthMode.LOGIN,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val palette = LocalNumSparkPalette.current

    var mode by rememberSaveable(initialMode) { mutableStateOf(initialMode) }
    var displayName by rememberSaveable { mutableStateOf(profile.displayName) }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val primaryTabs = remember { listOf(AuthMode.LOGIN, AuthMode.SIGN_UP) }

    AtmosphericScreenCanvas(modifier = modifier, auraColor = palette.emerald) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp)
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("auth_screen"),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Minimal Back Top Bar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            SoundEffectEngine.playTap()
                            onBack()
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("auth_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }

            // Editorial Header Title & Subtitle
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = when (mode) {
                            AuthMode.LOGIN -> "Welcome back"
                            AuthMode.SIGN_UP -> "Create account"
                            AuthMode.FORGOT_PASSWORD -> "Reset password"
                        },
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = BricolageFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.4).sp
                        ),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = when (mode) {
                            AuthMode.LOGIN -> "Sign in to back up your streak, companions, and progress across devices."
                            AuthMode.SIGN_UP -> "Set up your cloud account for cross-device backup and seasonal leaderboards."
                            AuthMode.FORGOT_PASSWORD -> "Enter your account email and we'll send a password recovery link."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Mode Segmented Switcher (Sign In | Sign Up)
            if (mode != AuthMode.FORGOT_PASSWORD) {
                item {
                    SegmentedControl(
                        options = primaryTabs,
                        selected = mode,
                        labelFor = { it.label },
                        tagFor = { "auth_tab_${it.name.lowercase()}" },
                        onSelect = { selected ->
                            SoundEffectEngine.playTap()
                            mode = selected
                            errorMessage = null
                            statusBanner = null
                        }
                    )
                }
            }

            // Main 2026 Auth Card
            item {
                CleanCard(
                    contentPadding = PaddingValues(20.dp)
                ) {
                    AnimatedContent(
                        targetState = mode,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "auth_mode_transition"
                    ) { activeMode ->
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            if (activeMode != AuthMode.FORGOT_PASSWORD) {
                                OutlinedButton(
                                    onClick = {
                                        SoundEffectEngine.playTap()
                                        errorMessage = null
                                        statusBanner = "Google Cloud Sync is rolling out in the next update. Your offline progress is safely stored on this device."
                                        onShowToast("Google Cloud Sync launching soon")
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("auth_google_button"),
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.dp, palette.border.copy(alpha = 0.75f)),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = palette.subtleSurface,
                                        contentColor = MaterialTheme.colorScheme.onSurface
                                    )
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = palette.emeraldSoft,
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = "G",
                                                fontFamily = BricolageFontFamily,
                                                fontWeight = FontWeight.Black,
                                                fontSize = 13.sp,
                                                color = palette.emeraldDeep
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = if (activeMode == AuthMode.LOGIN) "Continue with Google" else "Sign up with Google",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    HorizontalDivider(
                                        modifier = Modifier.weight(1f),
                                        color = palette.border.copy(alpha = 0.5f)
                                    )
                                    Text(
                                        text = "or email",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    HorizontalDivider(
                                        modifier = Modifier.weight(1f),
                                        color = palette.border.copy(alpha = 0.5f)
                                    )
                                }
                            }

                            if (activeMode == AuthMode.SIGN_UP) {
                                OutlinedTextField(
                                    value = displayName,
                                    onValueChange = {
                                        displayName = it
                                        errorMessage = null
                                    },
                                    label = { Text("Player Nickname") },
                                    placeholder = { Text("e.g. SpeedSolver") },
                                    singleLine = true,
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.PersonOutline,
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Text,
                                        imeAction = ImeAction.Next
                                    ),
                                    colors = authTextFieldColors(palette.emerald, palette.border),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("auth_name_input")
                                )
                            }

                            OutlinedTextField(
                                value = email,
                                onValueChange = {
                                    email = it.trim()
                                    errorMessage = null
                                },
                                label = { Text("Email address") },
                                placeholder = { Text("you@example.com") },
                                singleLine = true,
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.MailOutline,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp)
                                    )
                                },
                                shape = RoundedCornerShape(16.dp),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Email,
                                    imeAction = if (activeMode == AuthMode.FORGOT_PASSWORD) ImeAction.Done else ImeAction.Next
                                ),
                                colors = authTextFieldColors(palette.emerald, palette.border),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_email_input")
                            )

                            if (activeMode != AuthMode.FORGOT_PASSWORD) {
                                OutlinedTextField(
                                    value = password,
                                    onValueChange = {
                                        password = it
                                        errorMessage = null
                                    },
                                    label = { Text("Password") },
                                    placeholder = { Text("Minimum 6 characters") },
                                    singleLine = true,
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Lock,
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    },
                                    trailingIcon = {
                                        IconButton(
                                            onClick = { passwordVisible = !passwordVisible },
                                            modifier = Modifier.testTag("auth_toggle_password")
                                        ) {
                                            Icon(
                                                imageVector = if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                contentDescription = if (passwordVisible) "Hide password" else "Show password",
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    },
                                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                    shape = RoundedCornerShape(16.dp),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Password,
                                        imeAction = ImeAction.Done
                                    ),
                                    colors = authTextFieldColors(palette.emerald, palette.border),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("auth_password_input")
                                )
                            }

                            if (activeMode == AuthMode.LOGIN) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    Text(
                                        text = "Forgot password?",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = palette.emeraldDeep,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                SoundEffectEngine.playTap()
                                                mode = AuthMode.FORGOT_PASSWORD
                                                errorMessage = null
                                                statusBanner = null
                                            }
                                            .padding(horizontal = 6.dp, vertical = 4.dp)
                                            .testTag("auth_forgot_password_link")
                                    )
                                }
                            }

                            if (errorMessage != null) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = palette.coralSoft,
                                    border = BorderStroke(1.dp, palette.coral.copy(alpha = 0.35f))
                                ) {
                                    Text(
                                        text = errorMessage.orEmpty(),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.coralDeep,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    )
                                }
                            }

                            if (statusBanner != null) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = palette.emeraldSoft,
                                    border = BorderStroke(1.dp, palette.emerald.copy(alpha = 0.35f))
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = palette.emeraldDeep,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = statusBanner.orEmpty(),
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }

                            Button(
                                onClick = {
                                    SoundEffectEngine.playTap()
                                    val cleanEmail = email.trim()
                                    if (cleanEmail.isBlank() || !cleanEmail.contains("@")) {
                                        errorMessage = "Please enter a valid email address."
                                        return@Button
                                    }
                                    if (activeMode != AuthMode.FORGOT_PASSWORD && password.length < 6) {
                                        errorMessage = "Password must be at least 6 characters."
                                        return@Button
                                    }
                                    errorMessage = null
                                    when (activeMode) {
                                        AuthMode.LOGIN -> {
                                            statusBanner = "Cloud sync is launching soon. Your local profile (${profile.displayName}) remains active."
                                            onShowToast("Firebase Cloud Sync launching soon")
                                        }
                                        AuthMode.SIGN_UP -> {
                                            val cleanName = displayName.trim()
                                            if (cleanName.isNotEmpty() && cleanName != profile.displayName) {
                                                onUpdateDisplayName(cleanName)
                                            }
                                            statusBanner = "Profile name saved! Firebase Cloud Sync is launching in the next update."
                                            onShowToast("Profile saved · Cloud sync launching soon")
                                        }
                                        AuthMode.FORGOT_PASSWORD -> {
                                            statusBanner = "If an account matches $cleanEmail, a reset link will be sent once Cloud Auth goes live."
                                            onShowToast("Password reset queued")
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("auth_submit_button"),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.emerald,
                                    contentColor = palette.contentColorFor(palette.emerald)
                                )
                            ) {
                                Text(
                                    text = when (activeMode) {
                                        AuthMode.LOGIN -> "Sign In"
                                        AuthMode.SIGN_UP -> "Create Account"
                                        AuthMode.FORGOT_PASSWORD -> "Send Reset Link"
                                    },
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold)
                                )
                            }

                            if (activeMode == AuthMode.FORGOT_PASSWORD) {
                                TextButton(
                                    onClick = {
                                        SoundEffectEngine.playTap()
                                        mode = AuthMode.LOGIN
                                        errorMessage = null
                                        statusBanner = null
                                    },
                                    modifier = Modifier
                                        .align(Alignment.CenterHorizontally)
                                        .testTag("auth_back_to_login_button")
                                ) {
                                    Text(
                                        text = "Back to Sign In",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = palette.emeraldDeep
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Subtle plain text action instead of pill/offline banner boxes
            item {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    TextButton(
                        onClick = {
                            SoundEffectEngine.playTap()
                            onBack()
                        },
                        modifier = Modifier.testTag("auth_continue_offline_button")
                    ) {
                        Text(
                            text = "Continue without an account",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun authTextFieldColors(focusColor: Color, borderColor: Color) = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = focusColor,
    unfocusedBorderColor = borderColor.copy(alpha = 0.75f),
    focusedContainerColor = MaterialTheme.colorScheme.surface,
    unfocusedContainerColor = MaterialTheme.colorScheme.surface
)
