package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.SoundEffectEngine
import com.example.data.backup.BackupSummary
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNumSparkPalette
import com.example.ui.theme.NunitoFontFamily
import com.example.viewmodel.BackupUiState
import com.example.viewmodel.PendingBackupImport
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun BackupRestoreSheetContent(
    backupState: BackupUiState,
    onSaveBackupFile: () -> Unit,
    onPickImportFile: () -> Unit,
    onConfirmRestore: () -> Unit,
    onCancelPendingImport: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current
    val pending = backupState.pendingImport

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = palette.emerald.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, palette.emerald.copy(alpha = 0.35f)),
                modifier = Modifier.size(42.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Save,
                    contentDescription = null,
                    tint = palette.emerald,
                    modifier = Modifier.padding(9.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (pending == null) "Backup & Restore" else "Preview Backup",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = NunitoFontFamily,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (pending == null) {
                        "Transfer or safeguard all progress, companions, quests & settings."
                    } else {
                        "Integrity verified. Review what will be restored below."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (backupState.isBusy) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp),
                color = palette.emerald
            )
        }

        // Error feedback banner
        backupState.errorMessage?.let { error ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = palette.coral.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, palette.coral.copy(alpha = 0.40f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("backup_error_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = palette.coral,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // Success status banner
        backupState.statusMessage?.let { status ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = palette.emerald.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, palette.emerald.copy(alpha = 0.40f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("backup_status_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = palette.emerald,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = status,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        if (pending != null) {
            PendingRestoreSection(
                pending = pending,
                isBusy = backupState.isBusy,
                onSaveCurrentFirst = onSaveBackupFile,
                onConfirmRestore = onConfirmRestore,
                onCancel = onCancelPendingImport
            )
        } else {
            // Current device snapshot summary
            backupState.currentSummary?.let { summary ->
                BackupSummaryCard(
                    title = "ON THIS DEVICE",
                    summary = summary,
                    accentColor = palette.skyDeep
                )
            }

            // Export actions
            ChunkyButton(
                text = "Save Backup File (.json)",
                height = 52.dp,
                enabled = !backupState.isBusy,
                onClick = {
                    SoundEffectEngine.playTap()
                    onSaveBackupFile()
                },
                testTag = "backup_export_save_button",
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedButton(
                onClick = {
                    SoundEffectEngine.playTap()
                    onPickImportFile()
                },
                enabled = !backupState.isBusy,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, palette.emerald.copy(alpha = 0.65f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("backup_import_pick_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Restore,
                    contentDescription = null,
                    tint = palette.emerald,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    text = "Import File",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = palette.emerald,
                    maxLines = 1
                )
            }

            // Quiet integrity & privacy reassurance
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.VerifiedUser,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "SHA-256 verified · Stored offline wherever you choose · Preview before restoring",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.80f)
                )
            }
        }

        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun PendingRestoreSection(
    pending: PendingBackupImport,
    isBusy: Boolean,
    onSaveCurrentFirst: () -> Unit,
    onConfirmRestore: () -> Unit,
    onCancel: () -> Unit
) {
    val palette = LocalNumSparkPalette.current
    val formattedDate = remember(pending.summary.exportedAtMillis) {
        SimpleDateFormat("MMM d, yyyy · h:mm a", Locale.getDefault())
            .format(Date(pending.summary.exportedAtMillis))
    }

    BackupSummaryCard(
        title = "VERIFIED BACKUP · v${pending.summary.appVersionName}",
        subtitle = buildString {
            pending.fileName?.let { append("$it · ") }
            append(formattedDate)
        },
        summary = pending.summary,
        accentColor = palette.emerald
    )

    // Caution banner with optional safety export
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.amber.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, palette.amber.copy(alpha = 0.42f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = palette.amber,
                    modifier = Modifier.size(19.dp)
                )
                Text(
                    text = "Restoring replaces all current progress on this device.",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            TextButton(
                onClick = {
                    SoundEffectEngine.playTap()
                    onSaveCurrentFirst()
                },
                enabled = !isBusy,
                modifier = Modifier.testTag("backup_save_current_first_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Download,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = "Save Current Progress First",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                )
            }
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedButton(
            onClick = {
                SoundEffectEngine.playTap()
                onCancel()
            },
            enabled = !isBusy,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .height(52.dp)
                .testTag("backup_cancel_restore_button")
        ) {
            Text(
                text = "Cancel",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
            )
        }

        ChunkyButton(
            text = "Restore Backup",
            containerColor = palette.emerald,
            height = 52.dp,
            enabled = !isBusy,
            onClick = {
                SoundEffectEngine.playTap()
                onConfirmRestore()
            },
            testTag = "backup_confirm_restore_button",
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun BackupSummaryCard(
    title: String,
    summary: BackupSummary,
    accentColor: Color,
    subtitle: String? = null
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.30f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.8.sp
                    ),
                    color = accentColor
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = summary.displayName,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = NunitoFontFamily,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "Lv ${summary.level} · ${"%,d".format(summary.sparkCoins)}c",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                thickness = 0.8.dp
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SnapshotStat(label = "Streak", value = "${summary.currentStreak}d")
                SnapshotStat(label = "Buddies", value = "${summary.mascotCount}")
                SnapshotStat(label = "Stars", value = "${summary.totalQuestStars}")
                SnapshotStat(label = "Runs", value = "${summary.sessionCount}")
                SnapshotStat(label = "Unlocks", value = "${summary.unlockedItemCount}")
            }
        }
    }
}

@Composable
private fun SnapshotStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.ExtraBold
            ),
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
