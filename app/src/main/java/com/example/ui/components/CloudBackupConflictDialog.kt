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
    onResolve: (CloudRestoreStrategy) -> Unit
) {
    val palette = LocalNumSparkPalette.current
    val isBusy = resolvingStrategy != null

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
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
                            text = "Choose Backup to Keep",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = BricolageFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = (-0.3).sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Both this phone and your cloud account have saved progress.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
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
                        title = "Merge Best (Recommended)",
                        subtitle = "Keep your highest level, XP, quests & rewards from both.",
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
                        title = "Use Cloud Backup",
                        subtitle = "Replace this phone's progress with your Firebase backup.",
                        icon = Icons.Rounded.CloudDone,
                        highlighted = false,
                        isLoading = resolvingStrategy == CloudRestoreStrategy.USE_CLOUD,
                        enabled = !isBusy,
                        onClick = {
                            SoundEffectEngine.playTap()
                            onResolve(CloudRestoreStrategy.USE_CLOUD)
                        }
                    )
                    ConflictActionOption(
                        title = "Keep Device & Upload",
                        subtitle = "Keep this phone's progress & stats and upload them to the cloud.",
                        icon = Icons.Rounded.Backup,
                        highlighted = false,
                        isLoading = resolvingStrategy == CloudRestoreStrategy.OVERWRITE_CLOUD_WITH_LOCAL,
                        enabled = !isBusy,
                        onClick = {
                            SoundEffectEngine.playTap()
                            onResolve(CloudRestoreStrategy.OVERWRITE_CLOUD_WITH_LOCAL)
                        }
                    )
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
                text = "$xp XP · ${bestStreak}d",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.SemiBold
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "$coins coins",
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
