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
import androidx.compose.material3.RadioButton
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.semantics.Role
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
    waitingForProvider: Boolean = false,
    stayingGuest: Boolean = false,
    stayGuest: () -> Unit = {},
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
    backupPending: Boolean = false,
    cloudReady: Boolean = true,
    reviewSaves: Boolean = false,
    switchRequired: Boolean = false,
    emailBusy: Boolean = false,
    deletionCheck: (@Composable () -> Unit)? = null,
    hasPreviewRewards: Boolean = false,
    onSyncAndSignOut: () -> Unit = {},
    hasSavedGuestProgress: Boolean? = null,
    onRetryGuestCheck: (() -> Unit)? = null,
    weeklyLeaderboardEnabled: Boolean = false,
    onDeleteCloudAccount: (eraseLocalData: Boolean, replaceExistingGuest: Boolean) -> Unit = { _, _ -> },
    onShowToast: (String) -> Unit = {},
    onBack: () -> Unit,
    initialMode: AuthMode = AuthMode.LOGIN,
    onboarding: Boolean = false,
    returnToGame: Boolean = false,
    modifier: Modifier = Modifier
) {
    var welcome by rememberSaveable { mutableStateOf(onboarding) }
    fun back() {
        if (isSigningIn && !stayingGuest) return
        if (onboarding && currentUser == null && !welcome) welcome = true else onBack()
    }
    BackHandler { back() }
    androidx.compose.runtime.LaunchedEffect(currentUser?.uid, emailVerified, isSigningIn) {
        if ((onboarding || returnToGame) && currentUser != null && emailVerified == true && !isSigningIn) onBack()
    }
    val palette = LocalNumSparkPalette.current
    val focusManager = LocalFocusManager.current

    var mode by rememberSaveable(initialMode) { mutableStateOf(initialMode) }
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }
    var showSignOutConfirm by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember(currentUser?.uid) { mutableStateOf(false) }
    var keepAccountSave by remember(currentUser?.uid, hasSavedGuestProgress) { mutableStateOf<Boolean?>(null) }
    var showResetDialog by remember { mutableStateOf(false) }
    var resetEmail by remember { mutableStateOf("") }
    var activeLegalDoc by remember { mutableStateOf<LegalDocumentKind?>(null) }
    val primaryTabs = remember { listOf(AuthMode.LOGIN, AuthMode.SIGN_UP) }
    val displayedError = if (stayingGuest) "Finishing the previous request. You can keep playing as Guest." else localError ?: authError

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

    @Composable
    fun GoogleButton() {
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
                text = "Continue with Google",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )
        }
    }

    if (welcome && currentUser == null) {
        val blue = Color(0xFF2650D9)
        LazyColumn(
            modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
                .statusBarsPadding().navigationBarsPadding().testTag("onboarding_account"),
            contentPadding = PaddingValues(horizontal = 22.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f).height(6.dp).clip(CircleShape).background(blue))
                    Spacer(Modifier.width(16.dp))
                    TextButton(onClick = { back() }, enabled = !isSigningIn,
                        modifier = Modifier.testTag("onboarding_skip")) { Text("Skip") }
                }
                Box(Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(28.dp))
                    .background(Brush.radialGradient(listOf(Color(0xFF355BA2), Color(0xFF101D42)))),
                    contentAlignment = Alignment.Center) {
                    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                        for (i in 1..23) drawCircle(Color.White.copy(alpha = 0.55f),
                            radius = (if (i % 4 == 0) 1.6.dp else 0.8.dp).toPx(),
                            center = androidx.compose.ui.geometry.Offset(
                                size.width * (i * 47 % 101) / 101, size.height * (i * 31 % 97) / 97))
                        drawCircle(Color(0x5585EDFF), radius = size.height * 0.43f,
                            style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
                    }
                    MascotAvatar2D(mascotId = com.example.data.model.GameCatalog.FROST_QUEEN_MASCOT_ID,
                        mood = PipMood.CHEER, hatId = "hat_none", colorId = "color_default",
                        fxId = "fx_none", size = 190.dp, animated = true)
                }
                Spacer(Modifier.height(10.dp))
                Text("Play 15 days in a row to unlock me!", color = Color(0xFF1D40C4),
                    fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFFDCE7FF)).padding(10.dp))
                val night = profile.level == 2
                val fg = if (night) Color.White else MaterialTheme.colorScheme.onBackground
                val secondary = if (night) Color(0xFFC2CFE9) else MaterialTheme.colorScheme.onSurfaceVariant
                val link = if (night) Color(0xFF9FEAFF) else blue
                Spacer(Modifier.height(24.dp))
                Column(modifier = if (night) Modifier.fillMaxWidth().clip(RoundedCornerShape(30.dp))
                    .background(Brush.verticalGradient(listOf(Color(0xFF1B3062),Color(0xFF0D1834))))
                    .padding(horizontal = 20.dp, vertical = 20.dp) else Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    if (night) {
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.CloudDone, null, tint = link, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("CLOUD SAVE", color = link, fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 12.sp, letterSpacing = 1.6.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(14.dp))
                        Text("Keep your progress", color = fg, fontFamily = BricolageFontFamily,
                            fontWeight = FontWeight.ExtraBold, fontSize = 29.sp)
                        Spacer(Modifier.height(8.dp))
                        Text("Save your streak and companions across devices.", color = secondary,
                            fontSize = 16.sp, lineHeight = 22.sp, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(26.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            for (google in listOf(true, false)) {
                                Surface(onClick = {
                                    if (google) onGoogleSignIn() else { mode = AuthMode.SIGN_UP; welcome = false }
                                }, modifier = Modifier.weight(1f), color = if (google) Color.White else Color(0xFF355CFF),
                                    shape = RoundedCornerShape(22.dp)) {
                                    Column(Modifier.padding(vertical = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                        if (google) {
                                            Box(Modifier.size(42.dp).clip(CircleShape).background(palette.emeraldSoft),
                                                contentAlignment = Alignment.Center) {
                                                Text("G", fontWeight = FontWeight.Black, fontSize = 26.sp, color = blue)
                                            }
                                        } else {
                                            Box(Modifier.size(42.dp).clip(CircleShape).background(Color.White.copy(alpha = .16f)),
                                                contentAlignment = Alignment.Center) {
                                                Icon(Icons.Rounded.Email, null, tint = Color.White, modifier = Modifier.size(26.dp))
                                            }
                                        }
                                        Spacer(Modifier.height(12.dp))
                                        Text(if (google) "Google" else "Email", fontSize = 18.sp, fontWeight = FontWeight.Bold,
                                            color = if (google) Color(0xFF132040) else Color.White)
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(18.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Already have an account?", color = secondary, fontSize = 14.sp)
                            TextButton(onClick = { mode = AuthMode.LOGIN; welcome = false }) {
                                Text("Sign in", color = link, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            }
                        }
                    } else {
                        SegmentedControl(options = listOf("Create account","Sign in"), selected = "Create account",
                            labelFor = { it }, onSelect = { if (it == "Sign in") { mode = AuthMode.LOGIN; welcome = false } })
                        Spacer(Modifier.height(26.dp))
                        Column(Modifier.fillMaxWidth()) {
                            Text("Save your progress", color = fg, fontSize = 28.sp, fontFamily = BricolageFontFamily,
                                fontWeight = FontWeight.ExtraBold)
                            Spacer(Modifier.height(6.dp))
                            Text("Keep your streak and play Rivals with friends.",color = secondary, fontSize = 15.sp)
                        }
                        Spacer(Modifier.height(20.dp))
                        OutlinedTextField(value = email, onValueChange = {email = it}, singleLine = true,
                            modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = Color.White,
                                unfocusedBorderColor = palette.border),
                            placeholder = { Text("Email address") },
                            leadingIcon = { Icon(Icons.Rounded.Email,null) })
                        Spacer(Modifier.height(14.dp))
                        ChunkyButton(text = "Continue with email", onClick = { mode = AuthMode.SIGN_UP; welcome = false },
                            height = 56.dp, modifier = Modifier.fillMaxWidth())
                        Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                            HorizontalDivider(Modifier.weight(1f),color = palette.border)
                            Text("or", Modifier.padding(horizontal = 14.dp), color = secondary, fontSize = 14.sp)
                            HorizontalDivider(Modifier.weight(1f),color = palette.border)
                        }
                        GoogleButton()
                    }
                }
                Spacer(Modifier.height(28.dp))
                Text("By continuing, you agree to our", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { activeLegalDoc = LegalDocumentKind.TERMS_OF_SERVICE }) { Text("Terms of Service") }
                    TextButton(onClick = { activeLegalDoc = LegalDocumentKind.PRIVACY_POLICY }) { Text("Privacy Policy") }
                }
            }
        }
    } else Box(modifier = modifier.fillMaxSize()) {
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
                            back()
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

            if (currentUser == null && deletionCheck != null) item { deletionCheck() }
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
                            text = "Manage your backup and sign-in details.",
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
                                        text = "SIGNED IN",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 1.1.sp
                                        ),
                                        color = palette.heroAccent
                                    )
                                    Text(
                                        text = profile.displayName,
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
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Lv ${profile.level} · ${profile.xp} XP · ${profile.currentStreak}d streak",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = palette.heroInk
                                    )
                                    Text(
                                        text = lastSyncLabel ?: if (backupPending) "Backup pending" else "Waiting for a confirmed backup",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.heroMutedInk
                                    )
                                }
                                Icon(
                                    imageVector = if (backupPending) Icons.Rounded.Sync else Icons.Rounded.CloudDone,
                                    contentDescription = null,
                                    tint = palette.heroAccent,
                                    modifier = Modifier.size(22.dp)
                                )
                            }

                            if (hasPreviewRewards) {
                                Text(
                                    text = "Preview companions belong to this account. Signing out hides them. They stay hidden in the Play app until release.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.heroMutedInk
                                )
                            }

                            ChunkyButton(
                                text = if (isSyncing) "Syncing..." else if (switchRequired) "Review device switch" else if (reviewSaves) "Review saves" else if (!cloudReady) "Check connection" else "Sync Backup Now",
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
                                                "Open the link sent to ${currentUser.email ?: "your inbox"}, then tap “I’ve verified”."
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
                                            enabled = !isDeletingAccount && !emailBusy,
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
                                            enabled = !isDeletingAccount && !emailBusy,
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

                            if (onRetryGuestCheck != null) {
                                Text("Couldn’t check Guest progress. Check again before deleting your account.")
                                TextButton(onClick = onRetryGuestCheck, modifier = Modifier.testTag("auth_retry_guest_check")) {
                                    Text("Check again")
                                }
                            } else TextButton(
                                onClick = {
                                    SoundEffectEngine.playTap()
                                    keepAccountSave = null
                                    showDeleteConfirm = true
                                },
                                enabled = cloudReady && !reviewSaves && !isDeletingAccount && !isSyncing && hasSavedGuestProgress != null,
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
                                    text = when {
                                        isDeletingAccount -> "Requesting deletion…"
                                        reviewSaves -> "Review saves before deleting"
                                        !cloudReady -> "Reconnect to delete account"
                                        hasSavedGuestProgress == null -> "Checking Guest save…"
                                        else -> "Delete cloud account"
                                    },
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
                            text = if (mode == AuthMode.LOGIN) "Welcome back" else "Create your account",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = BricolageFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = (-0.4).sp
                            ),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = if (mode == AuthMode.LOGIN) {
                                "Use the same email or Google account you used to back up your progress."
                            } else {
                                "Back up your streak, quests and companions so you can pick up on another device."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "One active device per account. Only a new save can take Guest progress. Existing account and Guest saves stay separate." +
                                if (com.example.BuildConfig.DEVELOPER_FEATURES) " Use a test account for developer codes. Preview items can sync to that account." else "",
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
                            passwordVisible = false
                            confirmPassword = ""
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
                                            text = "${profile.currentStreak}d streak · ${profile.xp} XP on this phone",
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
                                GoogleButton()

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
                                        text = "Sync your progress when you’re online",
                                        tint = palette.emeraldDeep
                                    )
                                    AuthBenefitLine(
                                        icon = Icons.Rounded.Leaderboard,
                                        text = if (weeklyLeaderboardEnabled) {
                                            "Join a weekly math league"
                                        } else {
                                            "Weekly leagues coming soon"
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

                if (!onboarding) item {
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

    if (isSigningIn && !stayingGuest && currentUser == null) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text(if (mode == AuthMode.SIGN_UP) "Creating your account" else "Signing in") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text("Please wait while we confirm your account. Your Guest progress stays on this phone.")
                    if (waitingForProvider && mode == AuthMode.SIGN_UP) Text("If you leave now, the account may still be created. You’ll stay signed out.")
                }
            },
            confirmButton = {
                if (waitingForProvider) TextButton(onClick = stayGuest) { Text("Stay in Guest") }
            }
        )
    }

    if (showSignOutConfirm && currentUser != null) {
        SignOutChoice(backupPending || isSyncing, isSyncing, hasSavedGuestProgress, canSync = cloudReady && !reviewSaves,
            onSync = { showSignOutConfirm = false; onSyncAndSignOut() },
            onLeave = { showSignOutConfirm = false; onSignOut() },
            onStay = { showSignOutConfirm = false })
    }

    if (cloudReady && !reviewSaves && showDeleteConfirm && currentUser != null && hasSavedGuestProgress != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete cloud account?", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    currentUser.email?.let { Text(it, fontWeight = FontWeight.Bold) }
                    Text("You can’t undo deletion. Once accepted, your account is locked while we remove cloud data. Cleanup may take several attempts. Local copies and limited records may remain as described in the Privacy Policy. If deletion fails or you need help, email support@potatomath.net.")
                    Text("Which progress should stay on this phone?", fontWeight = FontWeight.SemiBold)
                    Column(Modifier.selectableGroup()) {
                        for (keep in listOf(!hasSavedGuestProgress, hasSavedGuestProgress)) {
                            val tag = when {
                                !keep -> "auth_delete_erase_local_row"
                                hasSavedGuestProgress -> "auth_delete_replace_guest_row"
                                else -> "auth_delete_keep_local_row"
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .selectable(
                                        selected = keepAccountSave == keep,
                                        role = Role.RadioButton,
                                        onClick = { keepAccountSave = keep }
                                    )
                                    .testTag(tag)
                                    .padding(vertical = 12.dp, horizontal = 6.dp)
                            ) {
                                RadioButton(selected = keepAccountSave == keep, onClick = null)
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(
                                        when {
                                            keep && hasSavedGuestProgress -> "Replace Guest progress"
                                            keep -> "Keep playing as Guest"
                                            hasSavedGuestProgress -> "Keep existing Guest progress"
                                            else -> "Start fresh"
                                        },
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        when {
                                            keep && hasSavedGuestProgress -> "Erase the current Guest save and use this account’s local progress instead."
                                            keep -> "Save this account’s local progress offline on this phone."
                                            else -> "Erase this account’s progress from this phone, including unsynced changes."
                                        },
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = keepAccountSave != null && !isDeletingAccount && !isSyncing,
                    modifier = Modifier.testTag("auth_delete_confirm_button"),
                    onClick = {
                        val keep = keepAccountSave ?: return@TextButton
                        showDeleteConfirm = false
                        onDeleteCloudAccount(!keep, keep && hasSavedGuestProgress)
                    }
                ) {
                    Text("Delete forever", color = if (keepAccountSave != null) palette.coralDeep else Color.Unspecified,
                        fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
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
                        text = "Enter the email you used to sign up. If it has a password, check your inbox for a reset link."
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

@Composable
internal fun SignOutChoice(
    pending: Boolean, busy: Boolean, hasGuest: Boolean?,
    onSync: () -> Unit, onLeave: () -> Unit, onStay: () -> Unit, canSync: Boolean = true
) {
    AlertDialog(
        onDismissRequest = onStay,
        title = { Text(if (pending && canSync) "Sync before signing out?" else "Sign out?") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(if (pending && !canSync) "Backup is paused. Unsynced progress stays on this phone. Sign back in with the same account to recover it."
                    else if (pending) "Some progress may only be on this phone. Sync first to bring it to another device."
                    else "Your last backup is up to date. Sign in with the same account to play again.")
                Text(when (hasGuest) {
                    true -> "You’ll return to the separate Guest save on this phone."
                    false -> "Guest starts fresh. Your account’s companions and balances stay with your account."
                    null -> "Guest play stays separate from this account."
                })
                if (pending && canSync) {
                    Button(enabled = !busy, onClick = onSync,
                        modifier = Modifier.fillMaxWidth().testTag("auth_sync_sign_out")) {
                        Text(if (busy) "Syncing…" else "Sync and sign out")
                    }
                }
                TextButton(onClick = onLeave,
                    modifier = Modifier.fillMaxWidth().testTag("auth_sign_out_confirm_button")) {
                    Text(if (pending) "Sign out anyway" else "Sign out")
                }
            }
        },
        confirmButton = { TextButton(onClick = onStay) { Text("Stay signed in") } }
    )
}
