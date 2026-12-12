package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.SoundEffectEngine
import com.example.cloud.isValidEmailFormat
import com.example.data.local.UserProfileEntity
import com.example.ui.components.AtmosphericScreenCanvas
import com.example.ui.components.ChunkyButton
import com.example.ui.components.CleanCard
import com.example.ui.components.LegalDocumentFullScreenPage
import com.example.ui.components.LegalDocumentKind
import com.example.ui.components.MascotAvatar2D
import com.example.ui.components.ObsidianHeroCard
import com.example.ui.components.PipMood
import com.example.ui.components.SegmentedControl
import com.example.ui.theme.BricolageFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNumSparkPalette
import com.google.firebase.auth.FirebaseUser

enum class AuthMode(val label: String) {
    LOGIN("Sign In"),
    SIGN_UP("Create Account")
}

@Composable
fun AuthScreen(
    profile: UserProfileEntity,
    currentUser: FirebaseUser? = null,
    isSyncing: Boolean = false,
    isSigningIn: Boolean = false,
    isDeletingAccount: Boolean = false,
    emailVerified: Boolean? = true,
    authError: String? = null,
    authNotice: String? = null,
    lastSyncLabel: String? = null,
    onGoogleSignIn: () -> Unit = {},
    onEmailSignIn: (String, String) -> Unit = { _, _ -> },
    onEmailSignUp: (String, String) -> Unit = { _, _ -> },
    onPasswordReset: (String) -> Unit = {},
    onResendVerificationEmail: () -> Unit = {},
    onRefreshEmailVerification: () -> Unit = {},
    onClearAuthError: () -> Unit = {},
    onSyncNow: () -> Unit = {},
    onSignOut: () -> Unit = {},
    hasSavedGuestProgress: Boolean = false,
    weeklyLeaderboardEnabled: Boolean = false,
    onDeleteCloudAccount: (eraseLocalData: Boolean, replaceExistingGuest: Boolean) -> Unit = { _, _ -> },
    onShowToast: (String) -> Unit = {},
    onBack: () -> Unit,
    initialMode: AuthMode = AuthMode.LOGIN,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val palette = LocalNumSparkPalette.current
    val focusManager = LocalFocusManager.current

    var mode by rememberSaveable(initialMode) { mutableStateOf(initialMode) }
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }
    var showSignOutConfirm by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var eraseLocalProgressOnDelete by remember { mutableStateOf(false) }
    var replaceExistingGuestOnDelete by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }
    var resetEmail by remember { mutableStateOf("") }
    var activeLegalDoc by remember { mutableStateOf<LegalDocumentKind?>(null) }
    val primaryTabs = remember { listOf(AuthMode.LOGIN, AuthMode.SIGN_UP) }
    val displayedError = localError ?: authError

    fun submitEmailAuth(activeMode: AuthMode) {
        val cleanEmail = email.trim()
        if (!isValidEmailFormat(cleanEmail)) {
            localError = "Please enter a valid email address."
            return
        }
        if (activeMode == AuthMode.SIGN_UP) {
            if (password.length < 6) {
                localError = "Password must be at least 6 characters."
                return
            }
            if (password != confirmPassword) {
                localError = "Passwords do not match."
                return
            }
            localError = null
            focusManager.clearFocus()
            onEmailSignUp(cleanEmail, password)
        } else {
            if (password.isEmpty()) {
                localError = "Please enter your password."
                return
            }
            localError = null
            focusManager.clearFocus()
            onEmailSignIn(cleanEmail, password)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        AtmosphericScreenCanvas(modifier = Modifier.fillMaxSize(), auraColor = palette.emerald) {
            LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .testTag("auth_screen"),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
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

            if (currentUser != null) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Cloud Account",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = BricolageFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = (-0.4).sp
                            ),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Your progress and companions sync with this account.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                item {
                    ObsidianHeroCard(
                        glowColor = palette.heroAccent,
                        cornerRadius = 26.dp,
                        contentPadding = PaddingValues(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_signed_in_hero")
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(60.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.radialGradient(
                                                colors = listOf(
                                                    palette.heroAccent.copy(alpha = 0.28f),
                                                    palette.heroSurfaceElevated
                                                )
                                            )
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    MascotAvatar2D(
                                        mascotId = profile.equippedMascotId,
                                        mood = PipMood.CHEER,
                                        hatId = profile.equippedHatId,
                                        colorId = profile.equippedColorId,
                                        fxId = profile.equippedFxId,
                                        size = 48.dp,
                                        animated = true
                                    )
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = "CLOUD SYNC ACTIVE",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 1.1.sp
                                        ),
                                        color = palette.heroAccent
                                    )
                                    Text(
                                        text = currentUser.displayName?.takeIf { it.isNotBlank() }
                                            ?: profile.displayName,
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            fontFamily = BricolageFontFamily,
                                            fontWeight = FontWeight.ExtraBold
                                        ),
                                        color = palette.heroInk,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = currentUser.email ?: "Signed in with Google",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.heroMutedInk,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            HorizontalDivider(color = Color.White.copy(alpha = 0.1f))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Lv ${profile.level} · ${profile.xp} XP · ${profile.currentStreak}d streak",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = palette.heroInk
                                    )
                                    Text(
                                        text = lastSyncLabel ?: "Automatic cloud sync enabled",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.heroMutedInk
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.CloudDone,
                                    contentDescription = "Synced",
                                    tint = palette.heroAccent,
                                    modifier = Modifier.size(22.dp)
                                )
                            }

                            ChunkyButton(
                                text = if (isSyncing) "Syncing..." else "Sync Backup Now",
                                leadingIcon = Icons.Rounded.Sync,
                                enabled = !isSyncing && !isDeletingAccount,
                                containerColor = palette.heroAccent,
                                contentColor = palette.onHeroAccent,
                                height = 48.dp,
                                onClick = {
                                    SoundEffectEngine.playTap()
                                    onSyncNow()
                                },
                                testTag = "auth_sync_now_button",
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                val usesPasswordAuth = currentUser.providerData.any { it.providerId == "password" }
                if (usesPasswordAuth) {
                    item {
                        val isVerified = emailVerified == true
                        CleanCard(
                            borderColor = if (isVerified) palette.emerald.copy(alpha = 0.5f) else palette.amber.copy(alpha = 0.7f),
                            contentPadding = PaddingValues(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_email_verification_card")
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isVerified) Icons.Rounded.CheckCircle else Icons.Rounded.Email,
                                        contentDescription = if (isVerified) "Email verified" else "Email verification pending",
                                        tint = if (isVerified) palette.emeraldDeep else palette.amberDeep,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (isVerified) "Email Verified" else "Verify Your Email",
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontFamily = BricolageFontFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = if (isVerified) {
                                                "${currentUser.email ?: "Email"} is verified for account recovery and cloud backup."
                                            } else {
                                                "Check ${currentUser.email ?: "your inbox"} for a verification link so password reset and billing stay protected."
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (!isVerified) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                SoundEffectEngine.playTap()
                                                onResendVerificationEmail()
                                            },
                                            enabled = !isDeletingAccount,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("auth_resend_verification_button"),
                                            shape = RoundedCornerShape(14.dp),
                                            border = BorderStroke(1.dp, palette.border.copy(alpha = 0.7f))
                                        ) {
                                            Text(
                                                text = "Resend Email",
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Button(
                                            onClick = {
                                                SoundEffectEngine.playTap()
                                                onRefreshEmailVerification()
                                            },
                                            enabled = !isDeletingAccount,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("auth_refresh_verification_button"),
                                            shape = RoundedCornerShape(14.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = palette.emerald,
                                                contentColor = palette.contentColorFor(palette.emerald)
                                            )
                                        ) {
                                            Text(
                                                text = "I've Verified",
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (displayedError != null || authNotice != null) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (displayedError != null) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = palette.coralSoft,
                                    border = BorderStroke(1.dp, palette.coral.copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = displayedError,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.coralDeep,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                    )
                                }
                            }
                            if (authNotice != null) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = palette.emeraldSoft,
                                    border = BorderStroke(1.dp, palette.emerald.copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = authNotice,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.emeraldDeep,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    CleanCard(contentPadding = PaddingValues(18.dp)) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    SoundEffectEngine.playTap()
                                    showSignOutConfirm = true
                                },
                                enabled = !isDeletingAccount,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("auth_sign_out_button"),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, palette.border.copy(alpha = 0.7f))
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Sign Out",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                            }

                            TextButton(
                                onClick = {
                                    SoundEffectEngine.playTap()
                                    eraseLocalProgressOnDelete = false
                                    replaceExistingGuestOnDelete = false
                                    showDeleteConfirm = true
                                },
                                enabled = !isDeletingAccount,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("auth_delete_account_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteForever,
                                    contentDescription = null,
                                    tint = palette.coralDeep,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (isDeletingAccount) "Deleting Account..." else "Delete Cloud Account & Data",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = palette.coralDeep
                                )
                            }
                        }
                    }
                }
            } else {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (mode == AuthMode.LOGIN) "Welcome back" else "Create cloud profile",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = BricolageFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = (-0.4).sp
                            ),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = if (weeklyLeaderboardEnabled) {
                                "Sign in with Email or Google to back up your streak, companions, and join the Weekly Global League."
                            } else {
                                "Sign in with Email or Google to back up your streak, quests, and companions across devices."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "The first account on this device takes over your original offline save. After sign-out, guest progress stays separate.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                item {
                    SegmentedControl(
                        options = primaryTabs,
                        selected = mode,
                        labelFor = { it.label },
                        tagFor = { "auth_tab_${it.name.lowercase()}" },
                        onSelect = { selected ->
                            SoundEffectEngine.playTap()
                            mode = selected
                            localError = null
                            onClearAuthError()
                        }
                    )
                }

                item {
                    val fieldColors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.emerald,
                        unfocusedBorderColor = palette.border.copy(alpha = 0.7f),
                        focusedLabelColor = palette.emerald,
                        cursorColor = palette.emerald
                    )
                    CleanCard(contentPadding = PaddingValues(20.dp)) {
                        AnimatedContent(
                            targetState = mode,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "auth_mode_transition"
                        ) { activeMode ->
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    MascotAvatar2D(
                                        mascotId = profile.equippedMascotId,
                                        mood = PipMood.CHEER,
                                        hatId = profile.equippedHatId,
                                        colorId = profile.equippedColorId,
                                        fxId = profile.equippedFxId,
                                        size = 52.dp,
                                        animated = true
                                    )
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = "${profile.displayName} · Lv ${profile.level}",
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontFamily = BricolageFontFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${profile.currentStreak}d streak · ${profile.xp} XP ready to sync",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                if (displayedError != null) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = palette.coralSoft,
                                        border = BorderStroke(1.dp, palette.coral.copy(alpha = 0.35f))
                                    ) {
                                        Text(
                                            text = displayedError,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.coralDeep,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                        )
                                    }
                                }

                                if (authNotice != null) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = palette.emeraldSoft,
                                        border = BorderStroke(1.dp, palette.emerald.copy(alpha = 0.35f))
                                    ) {
                                        Text(
                                            text = authNotice,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.emeraldDeep,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                        )
                                    }
                                }

                                OutlinedTextField(
                                    value = email,
                                    onValueChange = {
                                        email = it
                                        if (localError != null) localError = null
                                        if (authError != null) onClearAuthError()
                                    },
                                    enabled = !isSigningIn,
                                    singleLine = true,
                                    label = { Text("Email address") },
                                    placeholder = { Text("you@example.com") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Email,
                                            contentDescription = null
                                        )
                                    },
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Email,
                                        imeAction = ImeAction.Next,
                                        autoCorrectEnabled = false
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onNext = { focusManager.moveFocus(FocusDirection.Down) }
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = fieldColors,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("auth_email_input")
                                )

                                OutlinedTextField(
                                    value = password,
                                    onValueChange = {
                                        password = it
                                        if (localError != null) localError = null
                                        if (authError != null) onClearAuthError()
                                    },
                                    enabled = !isSigningIn,
                                    singleLine = true,
                                    label = { Text("Password") },
                                    placeholder = {
                                        Text(
                                            if (activeMode == AuthMode.SIGN_UP) "At least 6 characters"
                                            else "Enter your password"
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Lock,
                                            contentDescription = null
                                        )
                                    },
                                    trailingIcon = {
                                        IconButton(
                                            onClick = { passwordVisible = !passwordVisible },
                                            modifier = Modifier.testTag("auth_toggle_password_visibility")
                                        ) {
                                            Icon(
                                                imageVector = if (passwordVisible) {
                                                    Icons.Rounded.VisibilityOff
                                                } else {
                                                    Icons.Rounded.Visibility
                                                },
                                                contentDescription = if (passwordVisible) {
                                                    "Hide password"
                                                } else {
                                                    "Show password"
                                                }
                                            )
                                        }
                                    },
                                    visualTransformation = if (passwordVisible) {
                                        VisualTransformation.None
                                    } else {
                                        PasswordVisualTransformation()
                                    },
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Password,
                                        imeAction = if (activeMode == AuthMode.SIGN_UP) ImeAction.Next else ImeAction.Done,
                                        autoCorrectEnabled = false
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onNext = { focusManager.moveFocus(FocusDirection.Down) },
                                        onDone = { submitEmailAuth(activeMode) }
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = fieldColors,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("auth_password_input")
                                )

                                if (activeMode == AuthMode.SIGN_UP) {
                                    OutlinedTextField(
                                        value = confirmPassword,
                                        onValueChange = {
                                            confirmPassword = it
                                            if (localError != null) localError = null
                                        },
                                        enabled = !isSigningIn,
                                        singleLine = true,
                                        label = { Text("Confirm password") },
                                        placeholder = { Text("Re-enter password") },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Rounded.Lock,
                                                contentDescription = null
                                            )
                                        },
                                        isError = confirmPassword.isNotEmpty() && confirmPassword != password,
                                        supportingText = if (confirmPassword.isNotEmpty() && confirmPassword != password) {
                                            { Text("Passwords do not match") }
                                        } else null,
                                        visualTransformation = if (passwordVisible) {
                                            VisualTransformation.None
                                        } else {
                                            PasswordVisualTransformation()
                                        },
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Password,
                                            imeAction = ImeAction.Done,
                                            autoCorrectEnabled = false
                                        ),
                                        keyboardActions = KeyboardActions(
                                            onDone = { submitEmailAuth(activeMode) }
                                        ),
                                        shape = RoundedCornerShape(14.dp),
                                        colors = fieldColors,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("auth_confirm_password_input")
                                    )
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        TextButton(
                                            onClick = {
                                                SoundEffectEngine.playTap()
                                                resetEmail = email.trim()
                                                showResetDialog = true
                                            },
                                            enabled = !isSigningIn,
                                            modifier = Modifier.testTag("auth_forgot_password_button")
                                        ) {
                                            Text(
                                                text = "Forgot password?",
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                                color = palette.emeraldDeep
                                            )
                                        }
                                    }
                                }

                                Button(
                                    onClick = {
                                        SoundEffectEngine.playTap()
                                        submitEmailAuth(activeMode)
                                    },
                                    enabled = !isSigningIn,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("auth_email_submit_button"),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = palette.emerald,
                                        contentColor = palette.contentColorFor(palette.emerald)
                                    )
                                ) {
                                    if (isSigningIn) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            strokeWidth = 2.4.dp,
                                            color = palette.contentColorFor(palette.emerald)
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            text = "Connecting...",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold)
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.Email,
                                            contentDescription = null,
                                            modifier = Modifier.size(19.dp)
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            text = if (activeMode == AuthMode.LOGIN) {
                                                "Sign In with Email"
                                            } else {
                                                "Create Account with Email"
                                            },
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold)
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    HorizontalDivider(
                                        modifier = Modifier.weight(1f),
                                        color = palette.border.copy(alpha = 0.5f)
                                    )
                                    Text(
                                        text = "OR",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 1.sp
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    HorizontalDivider(
                                        modifier = Modifier.weight(1f),
                                        color = palette.border.copy(alpha = 0.5f)
                                    )
                                }

                                OutlinedButton(
                                    onClick = {
                                        SoundEffectEngine.playTap()
                                        localError = null
                                        onGoogleSignIn()
                                    },
                                    enabled = !isSigningIn,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("auth_google_button"),
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.2.dp, palette.border.copy(alpha = 0.8f)),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = MaterialTheme.colorScheme.surface,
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
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = if (activeMode == AuthMode.LOGIN) {
                                            "Continue with Google"
                                        } else {
                                            "Create Account with Google"
                                        },
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                }

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("auth_legal_notice"),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "By signing in or creating an account, you agree to our",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Terms of Service",
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                textDecoration = TextDecoration.Underline
                                            ),
                                            color = palette.emeraldDeep,
                                            modifier = Modifier
                                                .clickable {
                                                    SoundEffectEngine.playTap()
                                                    activeLegalDoc = LegalDocumentKind.TERMS_OF_SERVICE
                                                }
                                                .padding(vertical = 4.dp, horizontal = 2.dp)
                                                .testTag("auth_terms_link")
                                        )
                                        Text(
                                            text = "·",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "Privacy Policy",
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                textDecoration = TextDecoration.Underline
                                            ),
                                            color = palette.emeraldDeep,
                                            modifier = Modifier
                                                .clickable {
                                                    SoundEffectEngine.playTap()
                                                    activeLegalDoc = LegalDocumentKind.PRIVACY_POLICY
                                                }
                                                .padding(vertical = 4.dp, horizontal = 2.dp)
                                                .testTag("auth_privacy_link")
                                        )
                                    }
                                }

                                HorizontalDivider(color = palette.border.copy(alpha = 0.4f))

                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    AuthBenefitLine(
                                        icon = Icons.Rounded.CloudDone,
                                        text = "Encrypted Firebase backup & cross-device restore",
                                        tint = palette.emeraldDeep
                                    )
                                    AuthBenefitLine(
                                        icon = Icons.Rounded.Leaderboard,
                                        text = if (weeklyLeaderboardEnabled) {
                                            "Compete in live Weekly Global Leagues"
                                        } else {
                                            "Weekly Global Leagues — Coming soon"
                                        },
                                        tint = palette.skyDeep
                                    )
                                    AuthBenefitLine(
                                        icon = Icons.Rounded.CheckCircle,
                                        text = "Offline drills & quests always stay unlocked without sign-in",
                                        tint = palette.amberDeep
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        TextButton(
                            onClick = {
                                SoundEffectEngine.playTap()
                                onShowToast("Continuing offline")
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

        activeLegalDoc?.let { docKind ->
            LegalDocumentFullScreenPage(
                kind = docKind,
                backContentDescription = "Back to Account",
                onBack = { activeLegalDoc = null },
                modifier = Modifier.fillMaxSize()
            )
        }
    }

    if (showSignOutConfirm) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirm = false },
            title = {
                Text(
                    text = "Sign Out?",
                    fontFamily = BricolageFontFamily,
                    fontWeight = FontWeight.ExtraBold
                )
            },
            text = {
                Text(
                    text = "Your local save stays on this device. Sync before signing out if you need it on another device. Guest play stays separate when you sign back in."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSignOutConfirm = false
                        onSignOut()
                    },
                    modifier = Modifier.testTag("auth_sign_out_confirm_button")
                ) {
                    Text(
                        text = "Sign Out",
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = {
                Text(
                    text = "Delete Cloud Account?",
                    fontFamily = BricolageFontFamily,
                    fontWeight = FontWeight.ExtraBold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "This permanently deletes your cloud account, cloud backup, session records, and leaderboard rank from Firebase."
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { eraseLocalProgressOnDelete = !eraseLocalProgressOnDelete }
                            .padding(vertical = 4.dp)
                            .testTag("auth_delete_erase_local_row")
                    ) {
                        Checkbox(
                            checked = eraseLocalProgressOnDelete,
                            onCheckedChange = { eraseLocalProgressOnDelete = it }
                        )
                        Spacer(Modifier.width(6.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Also erase local progress on this phone",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Text(
                                text = if (eraseLocalProgressOnDelete) {
                                    if (hasSavedGuestProgress) {
                                        "Clears this account's local copy; your existing offline Guest save stays untouched."
                                    } else {
                                        "Device progress will be reset to a fresh start."
                                    }
                                } else if (hasSavedGuestProgress) {
                                    "This account’s local save will be erased unless you choose to replace the guest save below."
                                } else {
                                    "Off: local progress stays on this phone as your offline Guest save."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (!eraseLocalProgressOnDelete && hasSavedGuestProgress) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { replaceExistingGuestOnDelete = !replaceExistingGuestOnDelete }
                                .padding(vertical = 4.dp)
                                .testTag("auth_delete_replace_guest_row")
                        ) {
                            Checkbox(
                                checked = replaceExistingGuestOnDelete,
                                onCheckedChange = { replaceExistingGuestOnDelete = it }
                            )
                            Spacer(Modifier.width(6.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Replace existing Guest save with this account's progress",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                                )
                                Text(
                                    text = if (replaceExistingGuestOnDelete) {
                                        "Overwrites the offline Guest save with this account's offline progress."
                                    } else {
                                        "Keep the existing guest save and erase this account’s local copy."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val eraseLocal = eraseLocalProgressOnDelete
                        val replaceGuest = !eraseLocal && replaceExistingGuestOnDelete
                        showDeleteConfirm = false
                        onDeleteCloudAccount(eraseLocal, replaceGuest)
                    }
                ) {
                    Text(
                        text = "Delete Forever",
                        color = palette.coralDeep,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = {
                Text(
                    text = "Reset Password",
                    fontFamily = BricolageFontFamily,
                    fontWeight = FontWeight.ExtraBold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Enter your account email and we will send a Firebase password reset link."
                    )
                    OutlinedTextField(
                        value = resetEmail,
                        onValueChange = { resetEmail = it },
                        singleLine = true,
                        label = { Text("Email address") },
                        placeholder = { Text("you@example.com") },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Done,
                            autoCorrectEnabled = false
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_reset_email_input")
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val target = resetEmail.trim()
                        showResetDialog = false
                        onPasswordReset(target)
                    },
                    modifier = Modifier.testTag("auth_reset_confirm_button")
                ) {
                    Text(
                        text = "Send Link",
                        color = palette.emeraldDeep,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun AuthBenefitLine(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    tint: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
