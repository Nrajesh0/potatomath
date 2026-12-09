package com.example.ui.screens

import android.Manifest
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.data.backup.PotatoMathBackupCodec
import com.example.data.local.UserProfileEntity
import com.example.data.model.GameCatalog
import com.example.notifications.DailyReminderScheduler
import com.example.ui.components.BackupRestoreSheetContent
import com.example.ui.components.ChunkyButton
import com.example.ui.components.ThemeAtmosphereBackdrop
import com.example.ui.components.MascotAvatar2D
import com.example.ui.components.PipMood
import com.example.ui.theme.AccentColorPreset
import com.example.ui.theme.AppThemeAtmosphere
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNumSparkPalette
import com.example.ui.theme.NunitoFontFamily
import com.example.ui.theme.SurfaceThemePreset
import com.example.viewmodel.BackupUiState
import kotlin.math.roundToInt

private enum class SettingsSheet {
    SURFACE_THEME,
    ACCENT_COLOR,
    SOUND_AND_VOICES,
    DAILY_GOAL,
    BACKUP_RESTORE,
    REDEEM_CODE
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    profile: UserProfileEntity,
    backupState: BackupUiState = BackupUiState(),
    onOpenBackupSheet: () -> Unit = {},
    onExportBackupToUri: (Uri) -> Unit = {},
    onInspectBackupFromUri: (Uri) -> Unit = {},
    onConfirmRestoreBackup: (onRestored: () -> Unit) -> Unit = {},
    onCancelPendingImport: () -> Unit = {},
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
    onRedeemCode: (String) -> Unit,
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

    var activeSheet by remember { mutableStateOf<SettingsSheet?>(null) }
    var showPrivacyPage by remember { mutableStateOf(false) }
    var codeDraft by remember { mutableStateOf("") }
    var reminderNotice by remember { mutableStateOf<String?>(null) }
    var sfxVolDraft by remember(profile.sfxVolume) { mutableStateOf(profile.sfxVolume) }
    var previewIndex by remember { mutableIntStateOf(0) }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = remember {
            object : ActivityResultContracts.CreateDocument("application/json") {
                override fun createIntent(context: Context, input: String): Intent =
                    super.createIntent(context, input).putExtra(Intent.EXTRA_LOCAL_ONLY, true)
            }
        }
    ) { uri ->
        if (uri != null) {
            onExportBackupToUri(uri)
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = remember {
            object : ActivityResultContracts.OpenDocument() {
                override fun createIntent(context: Context, input: Array<String>): Intent =
                    super.createIntent(context, input).putExtra(Intent.EXTRA_LOCAL_ONLY, true)
            }
        }
    ) { uri ->
        if (uri != null) {
            onInspectBackupFromUri(uri)
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            DailyReminderScheduler.scheduleDailyReminder(context, profile.reminderHour, profile.reminderMinute)
            onUpdateReminderSettings(true, profile.reminderHour, profile.reminderMinute)
            reminderNotice = null
        } else {
            DailyReminderScheduler.cancelDailyReminder(context)
            onUpdateReminderSettings(false, profile.reminderHour, profile.reminderMinute)
            reminderNotice = "Notification permission denied — enable in Android Settings."
        }
    }

    val openReminderTimePicker = {
        SoundEffectEngine.playTap()
        TimePickerDialog(
            context,
            { _, pickedHour, pickedMinute ->
                DailyReminderScheduler.scheduleDailyReminder(context, pickedHour, pickedMinute)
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
                                        DailyReminderScheduler.scheduleDailyReminder(
                                            context,
                                            profile.reminderHour,
                                            profile.reminderMinute
                                        )
                                        onUpdateReminderSettings(true, profile.reminderHour, profile.reminderMinute)
                                        reminderNotice = null
                                    } else {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                } else {
                                    DailyReminderScheduler.scheduleDailyReminder(
                                        context,
                                        profile.reminderHour,
                                        profile.reminderMinute
                                    )
                                    onUpdateReminderSettings(true, profile.reminderHour, profile.reminderMinute)
                                    reminderNotice = null
                                }
                            } else {
                                DailyReminderScheduler.cancelDailyReminder(context)
                                onUpdateReminderSettings(false, profile.reminderHour, profile.reminderMinute)
                                reminderNotice = null
                            }
                        },
                        testTag = "setting_daily_reminder"
                    )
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
                    SettingsSectionHeading("APP")
                }

                item {
                    SettingsValueRow(
                        icon = Icons.Rounded.Backup,
                        title = "Backup & Restore",
                        value = "Export / Import",
                        onClick = {
                            SoundEffectEngine.playTap()
                            onOpenBackupSheet()
                            activeSheet = SettingsSheet.BACKUP_RESTORE
                        },
                        testTag = "setting_backup_restore"
                    )
                    HorizontalDivider(color = dividerColor, thickness = 0.8.dp)
                }

                if (BuildConfig.DEBUG) {
                    item {
                        SettingsValueRow(
                            icon = Icons.Rounded.CardGiftcard,
                            title = "Redeem Code",
                            value = "",
                            onClick = {
                                SoundEffectEngine.playTap()
                                activeSheet = SettingsSheet.REDEEM_CODE
                            },
                            testTag = "toggle_redeem_section"
                        )
                        HorizontalDivider(color = dividerColor, thickness = 0.8.dp)
                    }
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
                    SettingsValueRow(
                        icon = Icons.Rounded.VerifiedUser,
                        title = "Privacy Policy",
                        value = "",
                        onClick = {
                            SoundEffectEngine.playTap()
                            showPrivacyPage = true
                        },
                        testTag = "setting_privacy_policy"
                    )
                }

                item {
                    Text(
                        text = "By Rj · Potato Math v${BuildConfig.VERSION_NAME}",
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
                    if (activeSheet == SettingsSheet.BACKUP_RESTORE) {
                        onCancelPendingImport()
                    }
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
                                .navigationBarsPadding()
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
                                        .clickable {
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
                                            contentDescription = "Selected",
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
                                .navigationBarsPadding()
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
                                        .clickable {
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
                                            contentDescription = "Selected",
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
                                .navigationBarsPadding()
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
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Sound Effects",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Switch(
                                    checked = profile.soundEnabled,
                                    onCheckedChange = onToggleSound,
                                    modifier = Modifier.testTag("setting_sound")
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
                                            .clickable { onSelectSoundPack(preset.id) }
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
                                                contentDescription = "Selected",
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
                                        onCheckedChange = onToggleMascotVoices,
                                        modifier = Modifier.testTag("setting_mascot_voices")
                                    )
                                }

                                HorizontalDivider(color = dividerColor, thickness = 0.8.dp)
                                Row(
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
                                .navigationBarsPadding()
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
                                        .clickable {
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
                                            contentDescription = "Selected",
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

                    SettingsSheet.BACKUP_RESTORE -> {
                        BackupRestoreSheetContent(
                            backupState = backupState,
                            onSaveBackupFile = {
                                exportBackupLauncher.launch(PotatoMathBackupCodec.suggestedFileName())
                            },
                            onPickImportFile = {
                                importBackupLauncher.launch(arrayOf("*/*"))
                            },
                            onConfirmRestore = {
                                onConfirmRestoreBackup {
                                    activeSheet = null
                                }
                            },
                            onCancelPendingImport = onCancelPendingImport
                        )
                    }

                    SettingsSheet.REDEEM_CODE -> {
                        if (BuildConfig.DEBUG) {
                            val submitCode = {
                                val trimmed = codeDraft.trim()
                                if (trimmed.isNotEmpty()) {
                                    focusManager.clearFocus()
                                    keyboardController?.hide()
                                    onRedeemCode(trimmed)
                                    codeDraft = ""
                                    activeSheet = null
                                }
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .navigationBarsPadding()
                                    .padding(horizontal = 24.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "Redeem Promo Code",
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontFamily = NunitoFontFamily,
                                        fontWeight = FontWeight.ExtraBold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Enter a developer or early tester code.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedTextField(
                                    value = codeDraft,
                                    onValueChange = { if (it.length <= 24) codeDraft = it },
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

        if (showPrivacyPage) {
            MascotPrivacyFullScreenPage(
                onBack = { showPrivacyPage = false },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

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
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (leadingValueDotColor != null) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(leadingValueDotColor)
                )
            }
            if (value.isNotEmpty()) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun SettingsToggleRow(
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
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (actionText != null && onActionClick != null) {
                Text(
                    text = actionText,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = palette.emeraldDeep,
                    modifier = Modifier
                        .clickable(onClick = onActionClick)
                        .padding(horizontal = 4.dp, vertical = 6.dp)
                        .testTag("setting_time_custom")
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.testTag(testTag)
            )
        }
    }
}

private data class EditorialPrivacySection(
    val number: String,
    val mascotId: String,
    val title: String,
    val body: String
)

private val editorialPrivacySections = listOf(
    EditorialPrivacySection(
        number = "01",
        mascotId = "mascot_pip",
        title = "About this policy",
        body = "This privacy policy applies to Potato Math, developed and published by By Rj. Potato Math is a mental maths practice app for students preparing for competitive exams, including banking and government exams. It combines practice drills, games, and progress rewards. This policy explains how the Android app, package com.byrj.potato, handles information and how to contact the developer."
    ),
    EditorialPrivacySection(
        number = "02",
        mascotId = "mascot_kibo",
        title = "Information stored on your device",
        body = "The app stores your chosen display name, practice dates and history, scores, accuracy, speed, mistakes saved for review, learning and quest progress, streaks, rewards, companion selections, and preferences on your device. Preferences include practice goals, reminder times, sound, and appearance. This information runs the app, personalises practice, and shows your progress. You can use a nickname. No account or sign-in is required."
    ),
    EditorialPrivacySection(
        number = "03",
        mascotId = "mascot_astro",
        title = "Collection and sharing by By Rj",
        body = "Potato Math does not send your practice data to By Rj. It has no advertising, analytics, tracking, or automatic crash-reporting SDKs. By Rj does not sell or share your app data for advertising. The app does not request access to your location, contacts, camera, or microphone. Core practice and games work offline. Bot Arena opponents are simulated on your device, and Split Duel is played on one device."
    ),
    EditorialPrivacySection(
        number = "04",
        mascotId = "mascot_bloop",
        title = "Optional permissions and audio",
        body = "Notifications are used for practice reminders that you enable. On Android versions that require notification permission, you can decline it and continue practising. You can turn reminders off in Settings or manage notification permission in Android settings. Vibration provides optional haptic feedback, which you can turn off in the app.\n\nAudio Drill passes generated maths questions to the Android text-to-speech engine on your device so they can be read aloud. The speech engine and selected voice may process text online under their provider’s privacy policy. You can choose an offline voice in your device’s speech settings. Audio Drill does not record your voice."
    ),
    EditorialPrivacySection(
        number = "05",
        mascotId = "mascot_mochi",
        title = "Local backups and security",
        body = "You can export or restore a JSON backup through Settings using Android’s file picker, which requests local files. A backup contains your profile, practice history, progress, rewards, and settings. The app reads or writes only the file you choose and does not request broad storage access. It has no built-in cloud backup or sync. Its Android backup configuration disables automatic cloud backup and device-transfer backup.\n\nApp data is held in Android’s app-private storage. Exported JSON backups are readable files and are not encrypted by Potato Math. Keep them in a location you trust and protect your device. A backup integrity check detects accidental corruption or changes, but does not encrypt the file. Any copies you move, sync, or share through another service are subject to that service’s handling."
    ),
    EditorialPrivacySection(
        number = "06",
        mascotId = "mascot_pip",
        title = "Sharing results and other services",
        body = "Sharing a result is optional. When you choose Share, Android passes the result text to the app you select. Shared text can include scores, performance statistics, and the player names entered for Split Duel. Review it before sending. The receiving app handles that information under its own policy. Google Play, your device manufacturer, and Android service providers may separately process information under their own policies. They do not provide By Rj with your in-app practice database."
    ),
    EditorialPrivacySection(
        number = "07",
        mascotId = "mascot_kibo",
        title = "Retention and deletion",
        body = "Your progress stays on your device until you clear the app’s storage or uninstall it. To delete the app’s stored data, open Android Settings, select Potato Math, and use the option to clear its storage, or uninstall the app. Clearing storage resets your progress and preferences.\n\nExported backup files remain wherever you saved them. Delete those files and any copies separately using your file manager or the service holding the copy. Restoring an old backup restores its saved data. There is no server account to delete, and By Rj cannot remotely access or erase your device’s practice data."
    ),
    EditorialPrivacySection(
        number = "08",
        mascotId = "mascot_astro",
        title = "Children and younger users",
        body = "Potato Math stores younger users’ practice data on their device, using the same privacy practices described above. Parents and guardians can help younger users choose a nickname and manage permissions, optional score sharing, and local backups."
    ),
    EditorialPrivacySection(
        number = "09",
        mascotId = "mascot_bloop",
        title = "Contact and support emails",
        body = "By Rj is responsible for Potato Math. For privacy questions, data requests, or support, email byrj.dev@gmail.com. If you email us, we receive your email address, message, and any attachments you choose to send. We use this information to respond and resolve your request, and retain it only as long as needed for that purpose or to meet legal obligations. Email is processed by our email provider under its own privacy and security practices. You can request deletion of your support correspondence at the same address. Avoid sending backup files or other personal information unless needed to resolve your request."
    ),
    EditorialPrivacySection(
        number = "10",
        mascotId = "mascot_mochi",
        title = "Changes to this policy",
        body = "We will update this policy when the app’s data practices change and revise the date above. The current policy is available in the app’s Settings and on the published privacy policy page. Changes that require a new permission or consent will be presented through the relevant app or Android prompt."
    )
)

@Composable
private fun MascotPrivacyFullScreenPage(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current
    androidx.activity.compose.BackHandler(onBack = onBack)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("privacy_policy_page"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 580.dp)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Minimalist Unboxed Top Navigation Row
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
                        .testTag("privacy_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to Settings",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 26.dp, end = 26.dp, top = 4.dp, bottom = 52.dp)
            ) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 26.dp)
                    ) {
                        Text(
                            text = "PRIVACY POLICY",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.6.sp
                            ),
                            color = palette.emeraldDeep
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Potato Math keeps your practice data on your device.",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = NunitoFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                lineHeight = 34.sp
                            ),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Last updated December 9, 2026",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                lineHeight = 22.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                items(editorialPrivacySections.size) { index ->
                    val section = editorialPrivacySections[index]
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("privacy_pledge_${section.number}")
                    ) {
                        HorizontalDivider(
                            color = palette.border.copy(alpha = 0.45f),
                            thickness = 0.8.dp
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 22.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            MascotAvatar2D(
                                mascotId = section.mascotId,
                                mood = PipMood.IDLE,
                                size = 50.dp,
                                animated = false,
                                modifier = Modifier.padding(top = 2.dp)
                            )

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = section.number,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.ExtraBold
                                        ),
                                        color = palette.emeraldDeep
                                    )
                                    Text(
                                        text = section.title,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = NunitoFontFamily,
                                            fontWeight = FontWeight.ExtraBold
                                        ),
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                }
                                Text(
                                    text = section.body,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        lineHeight = 21.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                item {
                    Column(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        HorizontalDivider(
                            color = palette.border.copy(alpha = 0.45f),
                            thickness = 0.8.dp
                        )
                        Spacer(Modifier.height(22.dp))
                        Text(
                            text = "Potato Math v${BuildConfig.VERSION_NAME} · By Rj",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = NunitoFontFamily,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                        )
                    }
                }
            }
        }
    }
}



