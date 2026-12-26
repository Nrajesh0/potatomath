package com.example.ui.screens

import android.Manifest
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.os.Build
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.example.audio.SoundEffectEngine
import com.example.audio.SoundPackPreset
import com.example.data.local.UserProfileEntity
import com.example.data.model.GameCatalog
import com.example.notifications.DailyReminderScheduler
import com.example.ui.components.ChunkyButton
import com.example.ui.components.CleanCard
import com.example.ui.components.LegalDocumentFullScreenPage
import com.example.ui.components.LegalDocumentKind
import com.example.ui.components.MascotAvatar2D
import com.example.ui.components.ObsidianHeroCard
import com.example.ui.components.PipMood
import com.example.ui.components.ThemeAtmosphereBackdrop
import com.example.ui.components.rememberIsLifecycleStarted
import com.example.ui.theme.AccentColorPreset
import com.example.ui.theme.AppThemeAtmosphere
import com.example.ui.theme.BricolageFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNumSparkPalette
import com.example.ui.theme.NunitoFontFamily
import com.example.ui.theme.SurfaceThemePreset
import com.google.firebase.auth.FirebaseUser
import kotlin.math.roundToInt

internal fun settingsSyncLabel(
    signedIn: Boolean, manualBackup: Boolean, accountActionRequired: Boolean, reviewSaves: Boolean
): String = when {
    !signedIn -> "Sign In"
    manualBackup -> "Syncing..."
    accountActionRequired -> "Account"
    reviewSaves -> "Review saves"
    else -> "Sync Now"
}

private enum class SettingsSheet {
    SURFACE_THEME,
    ACCENT_COLOR,
    SOUND_AND_VOICES,
    DAILY_GOAL,
    PUBLIC_CODE,
    DEVELOPER_CODE
}

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    profile: UserProfileEntity,
    onSelectSurfaceTheme: (String) -> Unit,
    onSelectAccentColor: (String) -> Unit,
    onToggleAutoSubmit: (Boolean) -> Unit,
    onToggleNumpadCalculatorLayout: (Boolean) -> Unit = {},
    onToggleSound: (Boolean) -> Unit,
    onUpdateSfxVolume: (Float) -> Unit,
    onToggleMascotVoices: (Boolean) -> Unit,
    onSelectSoundPack: (String) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onUpdateDailyGoalMinutes: (Int) -> Unit,
    onUpdateReminderSettings: (enabled: Boolean, hour: Int, minute: Int) -> Unit,
    onStartAppTour: () -> Unit,
    onReplayGuidedTour: () -> Unit,
    onGiftInbox: () -> Unit,
    giftCount: Int,
    onDeveloperCode: (String) -> Unit,
    onPublicCode: (String) -> Unit,
    redemptionReady: Boolean,
    currentUser: FirebaseUser? = null,
    backupPending: Boolean = false,
    checkingBackup: Boolean = false,
    accountActionRequired: Boolean = false,
    reviewSaves: Boolean = false,
    isSyncing: Boolean = false,
    manualBackup: Boolean = false,
    emailVerified: Boolean? = true,
    onRewardHistory: () -> Unit = {},
    onSyncNow: () -> Unit = {},
    onOpenAuth: () -> Unit = {},
    onOpenSignUp: () -> Unit = onOpenAuth,
    onOpenEmailVerification: () -> Unit = onOpenAuth,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val activeSurface = SurfaceThemePreset.fromId(profile.surfaceThemeId, fallbackDark = profile.darkThemeEnabled)
    val activeAccent = AccentColorPreset.fromId(profile.accentColorId)
    val activePack = SoundPackPreset.fromId(profile.soundPackId)
    val activeMascot = remember(profile.equippedMascotId) {
        GameCatalog.getMascotById(profile.equippedMascotId)
    }

    var showBanners by remember(currentUser?.uid) { mutableStateOf(false) }
    if (BuildConfig.DEVELOPER_FEATURES && showBanners) {
        DeveloperBanners(modifier) { showBanners = false }
        return
    }
    var activeSheet by remember(currentUser?.uid) { mutableStateOf<SettingsSheet?>(null) }
    var activeLegalDoc by remember { mutableStateOf<LegalDocumentKind?>(null) }
    var codeDraft by remember(currentUser?.uid, activeSheet) { mutableStateOf("") }
    var reminderNotice by remember { mutableStateOf<String?>(null) }
    var sfxVolDraft by remember(profile.sfxVolume) { mutableStateOf(profile.sfxVolume) }
    var previewIndex by remember { mutableIntStateOf(0) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onUpdateReminderSettings(true, profile.reminderHour, profile.reminderMinute)
            reminderNotice = null
        } else {
            onUpdateReminderSettings(false, profile.reminderHour, profile.reminderMinute)
            reminderNotice = "Notification permission denied — enable in Android Settings."
        }
    }

    val openReminderTimePicker = {
        SoundEffectEngine.playTap()
        TimePickerDialog(
            context,
            { _, pickedHour, pickedMinute ->
                onUpdateReminderSettings(true, pickedHour, pickedMinute)
            },
            profile.reminderHour,
            profile.reminderMinute,
            DateFormat.is24HourFormat(context)
        ).show()
    }

    val dividerColor = palette.border.copy(alpha = 0.45f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        if (palette.atmosphere != AppThemeAtmosphere.NONE) {
            ThemeAtmosphereBackdrop(atmosphere = palette.atmosphere)
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 580.dp)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Clean Unboxed Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        SoundEffectEngine.playTap()
                        onBack()
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("settings_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = NunitoFontFamily,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 4.dp, bottom = 32.dp)
            ) {
                item {
                    ObsidianHeroCard(
                        glowColor = palette.heroAccent,
                        cornerRadius = 26.dp,
                        contentPadding = PaddingValues(18.dp),
                        onClick = {
                            SoundEffectEngine.playTap()
                            onOpenAuth()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp, bottom = 18.dp)
                            .testTag("settings_auth_top_card")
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
                                        .size(56.dp)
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
                                    Surface(
                                        shape = CircleShape,
                                        color = Color.Transparent,
                                        border = BorderStroke(1.25.dp, palette.heroAccent.copy(alpha = 0.45f)),
                                        modifier = Modifier.fillMaxSize()
                                    ) {}
                                    MascotAvatar2D(
                                        mascotId = profile.equippedMascotId,
                                        mood = PipMood.CHEER,
                                        hatId = profile.equippedHatId,
                                        colorId = profile.equippedColorId,
                                        fxId = profile.equippedFxId,
                                        size = 46.dp,
                                        animated = true
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = if (currentUser == null) "GUEST · ON THIS DEVICE" else "SIGNED IN",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 1.2.sp
                                        ),
                                        color = palette.heroAccent
                                    )
                                    Text(
                                        text = profile.displayName,
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            fontFamily = BricolageFontFamily,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 20.sp
                                        ),
                                        color = palette.heroInk,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (currentUser != null) {
                                            "${currentUser.email ?: "Google"} · Lv ${profile.level} · ${profile.currentStreak}d"
                                        } else {
                                            "Lv ${profile.level} · ${profile.currentStreak}d streak · Sync across devices"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.heroMutedInk,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (currentUser != null && emailVerified == false) {
                                        Surface(
                                            onClick = {
                                                SoundEffectEngine.playTap()
                                                onOpenEmailVerification()
                                            },
                                            shape = RoundedCornerShape(50),
                                            color = Color(0xFFF59E0B).copy(alpha = 0.22f),
                                            border = BorderStroke(0.9.dp, Color(0xFFFBBF24).copy(alpha = 0.6f)),
                                            modifier = Modifier
                                                .padding(top = 4.dp)
                                                .minimumInteractiveComponentSize()
                                                .testTag("settings_unverified_email_badge")
                                        ) {
                                            Text(
                                                text = "Unverified email — tap to verify",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 11.sp
                                                ),
                                                color = Color(0xFFFDE68A),
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            FlowRow(
                                maxItemsInEachRow = if (androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.2f) 1 else 2,
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ChunkyButton(
                                    text = settingsSyncLabel(currentUser != null, manualBackup, accountActionRequired, reviewSaves),
                                    enabled = !isSyncing,
                                    containerColor = palette.heroAccent,
                                    contentColor = palette.onHeroAccent,
                                    height = 48.dp,
                                    wrapLabel = true,
                                    horizontalPadding = 12.dp,
                                    onClick = {
                                        SoundEffectEngine.playTap()
                                        if (currentUser != null) onSyncNow() else onOpenAuth()
                                    },
                                    modifier = Modifier.weight(1f),
                                    testTag = "settings_sign_in_btn"
                                )
                                val createInteraction = remember { MutableInteractionSource() }
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = palette.heroSurfaceElevated,
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(50))
                                        .clickable(
                                            interactionSource = createInteraction,
                                            indication = ripple(color = Color.White),
                                            onClick = {
                                                SoundEffectEngine.playTap()
                                                if (currentUser != null) onOpenAuth() else onOpenSignUp()
                                            }
                                        )
                                        .testTag("settings_sign_up_btn")
                                ) {
                                    Box(
                                        modifier = Modifier.fillMaxWidth().padding(6.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (currentUser != null) "Account" else "Create Account",
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontFamily = BricolageFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp
                                            ),
                                            color = palette.heroInk,
                                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    SettingsSectionHeading("APPEARANCE & AUDIO")
                }

                item {
                    SettingsValueRow(
                        icon = Icons.Rounded.Palette,
                        title = "Surface Theme",
                        value = if (palette.atmosphere == AppThemeAtmosphere.NONE) activeSurface.label else palette.atmosphere.label,
                        onClick = {
                            SoundEffectEngine.playTap()
                            activeSheet = SettingsSheet.SURFACE_THEME
                        },
                        testTag = "toggle_surface_theme_section"
                    )
                    HorizontalDivider(color = dividerColor, thickness = 0.8.dp)
                }

                item {
                    SettingsValueRow(
                        icon = Icons.Rounded.ColorLens,
                        title = "Accent Color",
                        value = activeAccent.label,
                        leadingValueDotColor = palette.emerald,
                        onClick = {
                            SoundEffectEngine.playTap()
                            activeSheet = SettingsSheet.ACCENT_COLOR
                        },
                        testTag = "toggle_accent_color_section"
                    )
                    HorizontalDivider(color = dividerColor, thickness = 0.8.dp)
                }

                item {
                    val audioSummary = if (profile.soundEnabled) {
                        "${activePack.label} · ${(sfxVolDraft * 100f).roundToInt()}%"
                    } else {
                        "Muted"
                    }
                    SettingsValueRow(
                        icon = Icons.AutoMirrored.Rounded.VolumeUp,
                        title = "Sound & Voices",
                        value = audioSummary,
                        onClick = {
                            SoundEffectEngine.playTap()
                            activeSheet = SettingsSheet.SOUND_AND_VOICES
                        },
                        testTag = "toggle_sfx_section"
                    )
                    HorizontalDivider(color = dividerColor, thickness = 0.8.dp)
                }

                item {
                    SettingsToggleRow(
                        icon = Icons.Rounded.Vibration,
                        title = "Haptic Feedback",
                        checked = profile.hapticsEnabled,
                        onCheckedChange = onToggleHaptics,
                        testTag = "setting_haptics"
                    )
                }

                item {
                    Spacer(Modifier.height(18.dp))
                    SettingsSectionHeading("PRACTICE")
                }

                item {
                    val goalMinutes = if (profile.dailyGoalMinutes in listOf(5, 10, 15, 25)) profile.dailyGoalMinutes else 10
                    SettingsValueRow(
                        icon = Icons.Rounded.LocalFireDepartment,
                        title = "Daily Goal",
                        value = "${goalMinutes} min · ${GameCatalog.dailyGoalSolvedTarget(goalMinutes)} / day",
                        onClick = {
                            SoundEffectEngine.playTap()
                            activeSheet = SettingsSheet.DAILY_GOAL
                        },
                        testTag = "toggle_daily_goal_section"
                    )
                    HorizontalDivider(color = dividerColor, thickness = 0.8.dp)
                }

                item {
                    val lifecycleStarted = rememberIsLifecycleStarted()
                    val needsNotificationPermission = profile.reminderEnabled &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        lifecycleStarted.let {
                            ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.POST_NOTIFICATIONS
                            ) != PackageManager.PERMISSION_GRANTED
                        }
                    SettingsToggleRow(
                        icon = Icons.Rounded.NotificationsActive,
                        title = "Daily Reminder",
                        actionText = if (profile.reminderEnabled) {
                            DailyReminderScheduler.formatTimeLabel(profile.reminderHour, profile.reminderMinute)
                        } else {
                            null
                        },
                        onActionClick = openReminderTimePicker,
                        checked = profile.reminderEnabled,
                        onCheckedChange = { wantEnable ->
                            SoundEffectEngine.playTap()
                            if (wantEnable) {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.POST_NOTIFICATIONS
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        onUpdateReminderSettings(true, profile.reminderHour, profile.reminderMinute)
                                        reminderNotice = null
                                    } else {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                } else {
                                    onUpdateReminderSettings(true, profile.reminderHour, profile.reminderMinute)
                                    reminderNotice = null
                                }
                            } else {
                                onUpdateReminderSettings(false, profile.reminderHour, profile.reminderMinute)
                                reminderNotice = null
                            }
                        },
                        testTag = "setting_daily_reminder"
                    )
                    if (needsNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        androidx.compose.material3.TextButton(
                            onClick = {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            },
                            modifier = Modifier.padding(start = 26.dp, bottom = 4.dp)
                        ) {
                            Text(
                                text = "Notifications blocked — tap to grant permission",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.coralDeep
                            )
                        }
                    }
                    reminderNotice?.let { notice ->
                        Text(
                            text = notice,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.skyDeep,
                            modifier = Modifier.padding(start = 34.dp, bottom = 8.dp)
                        )
                    }
                    HorizontalDivider(color = dividerColor, thickness = 0.8.dp)
                }

                item {
                    SettingsToggleRow(
                        icon = Icons.Rounded.AutoMode,
                        title = "Auto-Submit Answers",
                        checked = profile.autoSubmitEnabled,
                        onCheckedChange = onToggleAutoSubmit,
                        testTag = "setting_auto_submit"
                    )
                    HorizontalDivider(color = dividerColor, thickness = 0.8.dp)
                }

                item {
                    SettingsToggleRow(
                        icon = Icons.Rounded.Dialpad,
                        title = "Calculator Numpad (7-8-9 Top)",
                        checked = profile.numpadCalculatorLayout,
                        onCheckedChange = onToggleNumpadCalculatorLayout,
                        testTag = "setting_numpad_layout"
                    )
                }

                item {
                    Spacer(Modifier.height(18.dp))
                    SettingsSectionHeading("ACCOUNT & REWARDS")
                }

                item {
                    val cloudValue = when {
                        currentUser == null -> "Sign in to sync"
                        reviewSaves -> "Review saves"
                        accountActionRequired -> "Review account"
                        checkingBackup -> "Checking…"
                        backupPending -> "Saved on device"
                        else -> "Up to date"
                    }
                    SettingsValueRow(
                        icon = Icons.Rounded.Backup,
                        title = "Cloud Sync",
                        value = cloudValue,
                        leadingValueDotColor = if (currentUser != null && !backupPending) palette.emerald else null,
                        onClick = {
                            SoundEffectEngine.playTap()
                            onOpenAuth()
                        },
                        testTag = "setting_cloud_backup_row"
                    )
                    HorizontalDivider(color = dividerColor, thickness = 0.8.dp)
                }

                if (currentUser != null) item {
                    SettingsValueRow(
                        icon = Icons.Rounded.CardGiftcard,
                        title = "Reward history",
                        value = "View activity",
                        onClick = onRewardHistory,
                        testTag = "reward_history"
                    )
                    HorizontalDivider(color = dividerColor, thickness = 0.8.dp)
                }

                item {
                    SettingsValueRow(
                        icon = Icons.Rounded.CardGiftcard,
                        title = "Gift Inbox",
                        value = when {
                            currentUser == null -> "Sign in"
                            emailVerified == false -> "Verify email"
                            giftCount > 0 -> "$giftCount ready"
                            else -> ""
                        },
                        onClick = onGiftInbox,
                        testTag = "gift_inbox"
                    )
                    HorizontalDivider(color = dividerColor, thickness = 0.8.dp)
                }

                item {
                    SettingsValueRow(
                        icon = Icons.Rounded.CardGiftcard,
                        title = "Redeem Code",
                        value = when {
                            currentUser == null -> "Sign in"
                            emailVerified == false -> "Verify email"
                            !redemptionReady && !isSyncing -> "Sync first"
                            else -> ""
                        },
                        onClick = {
                            SoundEffectEngine.playTap()
                            when {
                                currentUser == null || accountActionRequired -> onOpenAuth()
                                emailVerified == false -> onOpenEmailVerification()
                                !redemptionReady && !isSyncing -> onSyncNow()
                                else -> activeSheet = SettingsSheet.PUBLIC_CODE
                            }
                        },
                        testTag = "toggle_redeem_section"
                    )
                    HorizontalDivider(color = dividerColor, thickness = 0.8.dp)
                }

                if (BuildConfig.DEVELOPER_FEATURES) {
                    item {
                        SettingsValueRow(
                            icon = Icons.Rounded.AutoAwesome,
                            title = "Banner gallery",
                            value = "Preview",
                            onClick = { showBanners = true },
                            testTag = "developer_banners"
                        )
                        HorizontalDivider(color = dividerColor, thickness = 0.8.dp)
                    }
                    item {
                        SettingsValueRow(
                            icon = Icons.Rounded.CardGiftcard,
                            title = "Developer Code",
                            value = "",
                            onClick = {
                                SoundEffectEngine.playTap()
                                activeSheet = SettingsSheet.DEVELOPER_CODE
                            },
                            testTag = "developer_code_section"
                        )
                        HorizontalDivider(color = dividerColor, thickness = 0.8.dp)
                    }
                }

                item {
                    Spacer(Modifier.height(18.dp))
                    SettingsSectionHeading("HELP & SETUP")
                }

                item {
                    SettingsValueRow(
                        icon = Icons.Rounded.AutoAwesome,
                        title = "App Walkthrough",
                        value = "",
                        onClick = {
                            SoundEffectEngine.playTap()
                            onStartAppTour()
                        },
                        testTag = "setting_app_tour"
                    )
                    HorizontalDivider(color = dividerColor, thickness = 0.8.dp)
                }

                item {
                    SettingsValueRow(
                        icon = Icons.Rounded.Tune,
                        title = "Redo Initial Setup",
                        value = "",
                        onClick = {
                            SoundEffectEngine.playTap()
                            onReplayGuidedTour()
                        },
                        testTag = "setting_replay_tour"
                    )
                    HorizontalDivider(color = dividerColor, thickness = 0.8.dp)
                }

                item {
                    Spacer(Modifier.height(18.dp))
                    SettingsSectionHeading("PRIVACY & LEGAL")
                }

                if (!BuildConfig.DEBUG) {
                    item(key = "device_diagnostics") {
                        var sharing by remember { mutableStateOf(com.example.CrashPreference.enabled(context)) }
                        SettingsToggleRow(
                            icon = Icons.Rounded.Backup,
                            title = "Share crash reports",
                            checked = sharing,
                            onCheckedChange = {
                                com.example.CrashPreference.set(context, it)
                                sharing = it
                            },
                            testTag = "setting_crash_reports"
                        )
                        var details by remember { mutableStateOf(false) }
                        Text(
                            "Share diagnostics with Firebase for all users on this device from next launch.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(onClick = { details = !details }) {
                            Text(if (details) "Hide details" else "What’s shared?")
                        }
                        if (details) Text(
                            "Google Firebase receives saved crash and freeze reports, save and account recovery errors, Rivals connection issues, device details and installation IDs.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 12.dp)
                        )
                        HorizontalDivider(color = dividerColor, thickness = 0.8.dp)
                    }
                }

                item {
                    SettingsValueRow(
                        icon = Icons.Rounded.VerifiedUser,
                        title = "Privacy Policy",
                        value = "",
                        onClick = {
                            SoundEffectEngine.playTap()
                            activeLegalDoc = LegalDocumentKind.PRIVACY_POLICY
                        },
                        testTag = "setting_privacy_policy"
                    )
                    HorizontalDivider(color = dividerColor, thickness = 0.8.dp)
                    SettingsValueRow(
                        icon = Icons.Rounded.Description,
                        title = "Terms of Service",
                        value = "",
                        onClick = {
                            SoundEffectEngine.playTap()
                            activeLegalDoc = LegalDocumentKind.TERMS_OF_SERVICE
                        },
                        testTag = "setting_terms_of_service"
                    )
                }

                item {
                    Text(
                        text = "Crafted by RuN labs and Ny · Potato Math v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = NunitoFontFamily
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 24.dp, bottom = 8.dp)
                            .testTag("creator_footer")
                    )
                }
            }
        }

        // Clean Picker Bottom Sheets (spacious, full-size controls without cluttering main Settings)
        if (activeSheet != null) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = {
                    activeSheet = null
                },
                sheetState = sheetState,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface
            ) {
                when (activeSheet) {
                    SettingsSheet.SURFACE_THEME -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .settingsSheetScroll()
                                .padding(horizontal = 24.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = "Surface Theme",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = NunitoFontFamily,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(12.dp))
                            SurfaceThemePreset.entries.forEachIndexed { index, preset ->
                                val isSelected = activeSurface == preset
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .selectable(selected = isSelected, role = Role.RadioButton) {
                                            SoundEffectEngine.playTap()
                                            onSelectSurfaceTheme(preset.id)
                                            activeSheet = null
                                        }
                                        .padding(vertical = 13.dp)
                                        .testTag("surface_theme_${preset.id}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = preset.background,
                                            border = BorderStroke(1.2.dp, preset.border),
                                            modifier = Modifier.size(26.dp)
                                        ) {}
                                        Column {
                                            Text(
                                                text = preset.label,
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                                ),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = preset.subtitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = palette.emerald,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                                if (index < SurfaceThemePreset.entries.lastIndex) {
                                    HorizontalDivider(color = dividerColor, thickness = 0.8.dp)
                                }
                            }
                            Spacer(Modifier.height(16.dp))
                        }
                    }

                    SettingsSheet.ACCENT_COLOR -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .settingsSheetScroll()
                                .padding(horizontal = 24.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = "Accent Color",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = NunitoFontFamily,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(12.dp))
                            AccentColorPreset.entries.forEachIndexed { index, preset ->
                                val isSelected = activeAccent == preset
                                val swatchColor = if (palette.isDark) preset.darkPrimary else preset.lightPrimary
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .selectable(selected = isSelected, role = Role.RadioButton) {
                                            SoundEffectEngine.playTap()
                                            onSelectAccentColor(preset.id)
                                            activeSheet = null
                                        }
                                        .padding(vertical = 13.dp)
                                        .testTag("accent_${preset.id}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(22.dp)
                                                .clip(CircleShape)
                                                .background(swatchColor)
                                        )
                                        Text(
                                            text = preset.label,
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = swatchColor,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                                if (index < AccentColorPreset.entries.lastIndex) {
                                    HorizontalDivider(color = dividerColor, thickness = 0.8.dp)
                                }
                            }
                            Spacer(Modifier.height(16.dp))
                        }
                    }

                    SettingsSheet.SOUND_AND_VOICES -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .settingsSheetScroll()
                                .padding(horizontal = 24.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = "Sound & Voices",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = NunitoFontFamily,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(10.dp))

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("setting_sound")
                                    .toggleable(profile.soundEnabled, role = Role.Switch, onValueChange = onToggleSound)
                                    .heightIn(min = 48.dp)
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Sound Effects",
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Switch(
                                    checked = profile.soundEnabled,
                                    onCheckedChange = null
                                )
                            }

                            if (profile.soundEnabled) {
                                HorizontalDivider(color = dividerColor, thickness = 0.8.dp)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text(
                                        text = "Volume",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Slider(
                                        value = sfxVolDraft,
                                        onValueChange = {
                                            sfxVolDraft = it
                                            SoundEffectEngine.sfxVolume = it
                                        },
                                        onValueChangeFinished = {
                                            onUpdateSfxVolume(sfxVolDraft)
                                            SoundEffectEngine.playCorrect(3)
                                        },
                                        valueRange = 0.1f..1f,
                                        colors = SliderDefaults.colors(
                                            thumbColor = palette.emerald,
                                            activeTrackColor = palette.emerald,
                                            inactiveTrackColor = palette.border
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("setting_sfx_volume")
                                    )
                                    Text(
                                        text = "${(sfxVolDraft * 100f).roundToInt()}%",
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                HorizontalDivider(color = dividerColor, thickness = 0.8.dp)
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    text = "SOUND STYLE",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.1.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(4.dp))

                                SoundPackPreset.entries.forEachIndexed { index, preset ->
                                    val selected = activePack == preset
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .selectable(selected = selected, role = Role.RadioButton) { onSelectSoundPack(preset.id) }
                                            .padding(vertical = 11.dp)
                                            .testTag("sound_pack_${preset.id}"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = preset.label,
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                ),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = preset.subtitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (selected) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = palette.emerald,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                    if (index < SoundPackPreset.entries.lastIndex) {
                                        HorizontalDivider(color = dividerColor, thickness = 0.8.dp)
                                    }
                                }

                                HorizontalDivider(color = dividerColor, thickness = 0.8.dp)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("setting_mascot_voices")
                                        .toggleable(profile.mascotVoicesEnabled, role = Role.Switch, onValueChange = onToggleMascotVoices)
                                        .heightIn(min = 48.dp)
                                        .padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Mascot Voices",
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Signature cheers for ${activeMascot.name} & friends",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = profile.mascotVoicesEnabled,
                                        onCheckedChange = null
                                    )
                                }

                                HorizontalDivider(color = dividerColor, thickness = 0.8.dp)
                                FlowRow(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceEvenly
                                ) {
                                    TextButton(
                                        onClick = {
                                            previewIndex = (previewIndex % 8) + 1
                                            SoundEffectEngine.playCorrect(previewIndex)
                                        },
                                        modifier = Modifier.testTag("setting_preview_pack_chime")
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Chime")
                                    }
                                    TextButton(
                                        onClick = { SoundEffectEngine.playChestOpen() },
                                        modifier = Modifier.testTag("setting_preview_pack_secret")
                                    ) {
                                        Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Secret")
                                    }
                                    TextButton(
                                        onClick = {
                                            previewIndex++
                                            SoundEffectEngine.playMascotJoy(
                                                variant = previewIndex,
                                                mascotId = profile.equippedMascotId
                                            )
                                        },
                                        modifier = Modifier.testTag("setting_preview_mascot_voice")
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(activeMascot.name)
                                    }
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                        }
                    }

                    SettingsSheet.DAILY_GOAL -> {
                        val goalOptions = listOf(5, 10, 15, 25)
                        val selectedGoal = if (profile.dailyGoalMinutes in goalOptions) profile.dailyGoalMinutes else 10
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .settingsSheetScroll()
                                .padding(horizontal = 24.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = "Daily Speed Goal",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = NunitoFontFamily,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(12.dp))
                            goalOptions.forEachIndexed { index, mins ->
                                val isSel = selectedGoal == mins
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .selectable(selected = isSel, role = Role.RadioButton) {
                                            SoundEffectEngine.playTap()
                                            onUpdateDailyGoalMinutes(mins)
                                            activeSheet = null
                                        }
                                        .padding(vertical = 14.dp)
                                        .testTag("setting_goal_$mins"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text(
                                            text = "$mins minutes a day",
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${GameCatalog.dailyGoalSolvedTarget(mins)} problems / day",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (isSel) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = palette.emerald,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                                if (index < goalOptions.lastIndex) {
                                    HorizontalDivider(color = dividerColor, thickness = 0.8.dp)
                                }
                            }
                            Spacer(Modifier.height(16.dp))
                        }
                    }

                    SettingsSheet.PUBLIC_CODE, SettingsSheet.DEVELOPER_CODE -> {
                        val developer = activeSheet == SettingsSheet.DEVELOPER_CODE
                        if ((developer && BuildConfig.DEVELOPER_FEATURES) || (!developer && currentUser != null)) {
                            val normalized = if (developer) GameCatalog.normalizeDeveloperCode(codeDraft) else codeDraft.trim()
                            val serverCode = normalized.startsWith("DEV-") || normalized == "TESTGEMS"
                            val ready = if (developer) !serverCode || !isSyncing
                                else redemptionReady && !isSyncing && emailVerified == true

                            val submitCode = {
                                val trimmed = normalized
                                if (trimmed.isNotEmpty() && ready) {
                                    focusManager.clearFocus()
                                    keyboardController?.hide()
                                    if (developer) onDeveloperCode(trimmed) else onPublicCode(trimmed)
                                    codeDraft = ""
                                    activeSheet = null
                                }
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .settingsSheetScroll()
                                    .padding(horizontal = 24.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = if (developer) "Redeem developer code" else "Redeem a gift code",
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontFamily = NunitoFontFamily,
                                        fontWeight = FontWeight.ExtraBold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (!developer) {
                                        if (ready) "Claim once on ${currentUser?.email ?: "this account"}. An internet connection is required."
                                        else "Finish cloud sync before redeeming."
                                    } else if (currentUser == null) "Built-in codes work locally. Sign in for Firebase character codes and test gems."
                                    else "Rewards go to ${currentUser.email ?: "this account"} and sync only for approved testers. Test companions stay in developer builds.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (developer) {
                                    Text(
                                        "GETALLMASCOTS includes future built-ins and their gear as you update. Approved tester companions unlock on sync.",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    FlowRow {
                                        TextButton(onClick = { codeDraft = "GETALLMASCOTS" }) {
                                            Text("All mascots · GETALLMASCOTS")
                                        }
                                        TextButton(onClick = { codeDraft = GameCatalog.LIMITED_5_PROMO_CODE }) {
                                            Text("Akari · ${GameCatalog.LIMITED_5_PROMO_CODE}")
                                        }
                                        TextButton(onClick = { codeDraft = GameCatalog.LIMITED_6_PROMO_CODE }) {
                                            Text("Rio · ${GameCatalog.LIMITED_6_PROMO_CODE}")
                                        }
                                    }
                                }
                                OutlinedTextField(
                                    value = codeDraft,
                                    onValueChange = { if (it.length <= (if (developer) 64 else 24)) codeDraft = it },
                                    singleLine = true,
                                    placeholder = { Text("Enter code") },
                                    keyboardOptions = KeyboardOptions(
                                        capitalization = KeyboardCapitalization.Characters,
                                        imeAction = ImeAction.Done
                                    ),
                                    keyboardActions = KeyboardActions(onDone = { submitCode() }),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("redeem_code_input")
                                )
                                ChunkyButton(
                                    text = "Redeem Code",
                                    height = 50.dp,
                                    enabled = ready && normalized.isNotBlank(),
                                    onClick = submitCode,
                                    testTag = "redeem_code_button",
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(12.dp))
                            }
                        }
                    }

                    null -> Unit
                }
            }
        }

        activeLegalDoc?.let { docKind ->
            LegalDocumentFullScreenPage(
                kind = docKind,
                backContentDescription = "Back to Settings",
                onBack = { activeLegalDoc = null },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
internal fun Modifier.settingsSheetScroll(): Modifier =
    navigationBarsPadding().verticalScroll(rememberScrollState())

@Composable
private fun SettingsSectionHeading(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelMedium.copy(
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.2.sp
        ),
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
        modifier = Modifier.padding(top = 6.dp, bottom = 4.dp)
    )
}

@Composable
private fun SettingsValueRow(
    icon: ImageVector,
    title: String,
    value: String,
    onClick: () -> Unit,
    testTag: String,
    leadingValueDotColor: Color? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 13.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp))
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onBackground
            )
            if (value.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (leadingValueDotColor != null) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(leadingValueDotColor))
                    }
                    Text(value, style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
internal fun SettingsToggleRow(
    icon: ImageVector,
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
    actionText: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    val palette = LocalNumSparkPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
            .toggleable(checked, role = Role.Switch, onValueChange = onCheckedChange)
            .heightIn(min = 48.dp)
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp))
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onBackground
        )
        Switch(checked = checked, onCheckedChange = null)
    }
    if (actionText != null && onActionClick != null) {
        TextButton(
            onClick = onActionClick,
            modifier = Modifier.testTag("setting_time_custom")
        ) {
            Text("Change time · $actionText", color = palette.emeraldDeep)
        }
    }
}
