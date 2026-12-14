package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.audio.SoundEffectEngine
import com.example.cloud.CloudConflictSnapshot
import com.example.cloud.CloudRestoreStrategy
import com.example.ui.theme.BricolageFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNumSparkPalette

@Composable
fun CloudBackupConflictDialog(
    conflict: CloudConflictSnapshot,
    resolvingStrategy: CloudRestoreStrategy?,
    errorMessage: String?,
    onSignOut: () -> Unit,
    onResolve: (CloudRestoreStrategy) -> Unit,
    onLater: () -> Unit = {}
) {
    val palette = LocalNumSparkPalette.current
    val isBusy = resolvingStrategy != null
    var replacement by remember(conflict, resolvingStrategy) { mutableStateOf<CloudRestoreStrategy?>(null) }
    val choice = replacement
    if (choice != null && !isBusy) {
        val useCloud = choice == CloudRestoreStrategy.USE_CLOUD
        val phone = conflict.localProfile
        val cloud = conflict.cloudBackup
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { replacement = null },
            title = { Text(if (useCloud) "Replace this phone’s save?" else "Replace the cloud save?") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(if (useCloud) "Keep the cloud save at level ${cloud.level} with ${cloud.xp} XP."
                        else "Keep this phone’s save at level ${phone.level} with ${phone.xp} XP.")
                    Text(if (useCloud) "You’ll lose any progress on this phone that hasn’t synced, including pending rewards."
                        else "You’ll lose progress saved only in the cloud, including changes from another phone.")
                    Text("You can’t undo this.", fontWeight = FontWeight.Bold)
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    modifier = Modifier.testTag("confirm_replace_save"),
                    onClick = {
                        if (replacement == choice) {
                            replacement = null
                            onResolve(choice)
                        }
                    }
                ) {
                    Text(if (useCloud) "Replace phone save" else "Replace cloud save",
                        color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { replacement = null }) { Text("Go back") }
            }
        )
        return
    }

    Dialog(
        onDismissRequest = { if (!isBusy) onLater() },
        properties = DialogProperties(
            dismissOnBackPress = !isBusy,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, palette.border.copy(alpha = 0.7f)),
            tonalElevation = 6.dp,
            shadowElevation = 14.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .widthIn(max = 440.dp)
                .testTag("dialog_backup_conflict")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.emeraldSoft)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Sync,
                            contentDescription = null,
                            tint = palette.emeraldDeep,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Which progress should we keep?",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = BricolageFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = (-0.3).sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "These saves differ. Coins and gems are checked separately. The two balances won’t be added together.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (conflict.lastSyncMillis > 0) {
                    val stamp = java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM,
                        java.text.DateFormat.SHORT).format(java.util.Date(conflict.lastSyncMillis))
                    Text("Last backup on this phone · $stamp", style = MaterialTheme.typography.bodySmall)
                }
                // Side-by-side comparison cards
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SnapshotComparisonCard(
                        badgeLabel = "THIS PHONE",
                        badgeBg = palette.skySoft,
                        badgeTint = palette.skyDeep,
                        level = conflict.localProfile.level,
                        xp = conflict.localProfile.xp,
                        bestStreak = conflict.localProfile.bestStreak,
                        coins = conflict.localProfile.sparkCoins,
                        gems = conflict.localProfile.sparkGems,
                        modifier = Modifier.weight(1f)
                    )
                    SnapshotComparisonCard(
                        badgeLabel = "CLOUD",
                        badgeBg = palette.emeraldSoft,
                        badgeTint = palette.emeraldDeep,
                        level = conflict.cloudBackup.level.toInt(),
                        xp = conflict.cloudBackup.xp.toInt(),
                        bestStreak = conflict.cloudBackup.bestStreak.toInt(),
                        coins = conflict.cloudBackup.sparkCoins.toInt(),
                        gems = conflict.cloudBackup.sparkGems.toInt(),
                        modifier = Modifier.weight(1f)
                    )
                }

                AnimatedVisibility(
                    visible = isBusy,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = palette.emeraldSoft.copy(alpha = 0.7f),
                        border = BorderStroke(1.dp, palette.emerald.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("conflict_sync_progress")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = palette.emeraldDeep
                                )
                                Text(
                                    text = when (resolvingStrategy) {
                                        CloudRestoreStrategy.MERGE_BOTH -> "Merging device & cloud saves..."
                                        CloudRestoreStrategy.USE_CLOUD -> "Downloading cloud backup..."
                                        CloudRestoreStrategy.OVERWRITE_CLOUD_WITH_LOCAL -> "Uploading device progress..."
                                        null -> "Syncing..."
                                    },
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = palette.emeraldDeep
                                )
                            }
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(CircleShape),
                                color = palette.emerald,
                                trackColor = palette.emerald.copy(alpha = 0.2f)
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = !isBusy && !errorMessage.isNullOrBlank(),
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = palette.coralSoft,
                        border = BorderStroke(1.dp, palette.coralDeep.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = palette.coralDeep,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                }

                // Clear full-width action choices
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    ConflictActionOption(
                        title = "Combine progress",
                        subtitle = "Keep the higher XP and combine your practice history. XP doesn’t add together.",
                        icon = Icons.Rounded.AutoAwesome,
                        highlighted = true,
                        isLoading = resolvingStrategy == CloudRestoreStrategy.MERGE_BOTH,
                        enabled = !isBusy,
                        onClick = {
                            SoundEffectEngine.playTap()
                            onResolve(CloudRestoreStrategy.MERGE_BOTH)
                        }
                    )
                    ConflictActionOption(
                        title = "Use the cloud save",
                        subtitle = "Replace this phone’s progress. You’ll lose unsynced changes.",
                        icon = Icons.Rounded.CloudDone,
                        highlighted = false,
                        isLoading = resolvingStrategy == CloudRestoreStrategy.USE_CLOUD,
                        enabled = !isBusy,
                        onClick = {
                            SoundEffectEngine.playTap()
                            replacement = CloudRestoreStrategy.USE_CLOUD
                        }
                    )
                    ConflictActionOption(
                        title = "Use this phone’s save",
                        subtitle = "Replace the cloud save. You’ll lose progress that’s only in the cloud.",
                        icon = Icons.Rounded.Backup,
                        highlighted = false,
                        isLoading = resolvingStrategy == CloudRestoreStrategy.OVERWRITE_CLOUD_WITH_LOCAL,
                        enabled = !isBusy,
                        onClick = {
                            SoundEffectEngine.playTap()
                            replacement = CloudRestoreStrategy.OVERWRITE_CLOUD_WITH_LOCAL
                        }
                    )
                    androidx.compose.material3.FilledTonalButton(
                        onClick = onLater, enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth().testTag("conflict_later")
                    ) { Text("Decide later · Keep playing here") }
                    Text("Backup and purchases will pause until you review both saves.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    androidx.compose.material3.TextButton(
                        onClick = onSignOut,
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth().testTag("conflict_sign_out")
                    ) { Text("Sign out without choosing") }
                }
            }
        }
    }
}

@Composable
private fun SnapshotComparisonCard(
    badgeLabel: String,
    badgeBg: Color,
    badgeTint: Color,
    level: Int,
    xp: Int,
    bestStreak: Int,
    coins: Int,
    gems: Int,
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.subtleSurface,
        border = BorderStroke(1.dp, palette.border.copy(alpha = 0.55f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(badgeBg)
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            ) {
                Text(
                    text = badgeLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.4.sp
                    ),
                    color = badgeTint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = "Lv $level",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = BricolageFontFamily,
                    fontWeight = FontWeight.ExtraBold
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "$xp XP\nBest streak · ${bestStreak}d",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.SemiBold
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "$coins coins · $gems gems",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ConflictActionOption(
    title: String,
    subtitle: String,
    icon: ImageVector,
    highlighted: Boolean,
    isLoading: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalNumSparkPalette.current
    val bgColor = when {
        highlighted -> palette.emerald
        else -> palette.subtleSurface
    }
    val contentColor = when {
        highlighted -> palette.onAccent
        else -> MaterialTheme.colorScheme.onSurface
    }
    val subColor = when {
        highlighted -> palette.onAccent.copy(alpha = 0.88f)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val border = if (highlighted) null else BorderStroke(1.dp, palette.border.copy(alpha = 0.65f))

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (enabled || isLoading) bgColor else bgColor.copy(alpha = 0.55f),
        border = border,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.2.dp,
                    color = contentColor
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (enabled) contentColor else contentColor.copy(alpha = 0.6f),
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = if (enabled || isLoading) contentColor else contentColor.copy(alpha = 0.6f)
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (enabled || isLoading) subColor else subColor.copy(alpha = 0.6f)
                )
            }
        }
    }
}
