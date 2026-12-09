package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.SoundEffectEngine
import com.example.data.local.UserProfileEntity
import com.example.data.model.GameCatalog
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNumSparkPalette
import com.example.ui.theme.NunitoFontFamily

private data class ThemeTourStop(
    val title: String,
    val description: String
)

private val themeTourStops = listOf(
    ThemeTourStop(
        title = "Themes Tab",
        description = "Full-app themes now live in Studio → Themes! Celebrating our first limited buddy Freya, both themes are free gifts."
    ),
    ThemeTourStop(
        title = "Try & Apply",
        description = "Preview Aurora Night UI or Prism Glass UI below — or apply any style right from the gallery."
    ),
    ThemeTourStop(
        title = "Switch Anytime",
        description = "You can swap back to Standard UI or switch between your gifted themes anytime here in Studio."
    )
)

/**
 * Compact onboarding-style guided tour matching [GuidedAppTourOverlay]:
 * anchored above the bottom dock, explains that Themes now have their own Studio tab
 * and are free gifts for our first limited character Freya, and lets the user apply them in 1 tap.
 */
@Composable
fun FrostThemeTourOverlay(
    visible: Boolean,
    profile: UserProfileEntity,
    onOpenThemesTab: () -> Unit,
    onApplyTheme: (String) -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current
    var stepIndex by remember(visible) { mutableIntStateOf(0) }

    LaunchedEffect(visible, stepIndex) {
        if (visible && stepIndex >= 1) {
            onOpenThemesTab()
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(220)),
        exit = fadeOut(tween(180))
    ) {
        BackHandler {
            SoundEffectEngine.playTap()
            if (stepIndex > 0) {
                stepIndex--
            } else {
                onFinish()
            }
        }

        val current = themeTourStops[stepIndex]
        val isLast = stepIndex == themeTourStops.lastIndex

        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.56f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .navigationBarsPadding()
                .padding(start = 18.dp, end = 18.dp, bottom = 92.dp)
                .testTag("frost_theme_tour_overlay"),
            contentAlignment = Alignment.BottomCenter
        ) {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.4.dp, palette.emerald.copy(alpha = 0.65f)),
                shadowElevation = 10.dp,
                modifier = Modifier.widthIn(max = 520.dp)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(palette.emeraldSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            MascotAvatar2D(
                                mascotId = GameCatalog.FROST_QUEEN_MASCOT_ID,
                                mood = if (isLast) PipMood.VICTORY else PipMood.CHEER,
                                hatId = "hat_frost_tiara",
                                colorId = "color_default",
                                fxId = if (stepIndex == 1 && profile.equippedThemeId != GameCatalog.DEFAULT_THEME_ID) {
                                    profile.equippedThemeId
                                } else {
                                    GameCatalog.FROST_THEME_BOREALIS_ID
                                },
                                size = 58.dp,
                                reactionNonce = stepIndex + 1
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = current.title,
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontFamily = NunitoFontFamily,
                                        fontWeight = FontWeight.ExtraBold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${stepIndex + 1}/${themeTourStops.size}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = palette.emeraldDeep
                                )
                            }
                            Text(
                                text = current.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Compact 1-tap apply chips only on Step 2 ("Try & Apply")
                    if (stepIndex == 1) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            QuickThemeChip(
                                label = "Aurora Night",
                                isActive = profile.equippedThemeId == GameCatalog.FROST_THEME_BOREALIS_ID,
                                onClick = { onApplyTheme(GameCatalog.FROST_THEME_BOREALIS_ID) },
                                testTag = "frost_theme_tour_apply_borealis",
                                modifier = Modifier.weight(1f)
                            )
                            QuickThemeChip(
                                label = "Prism Glass",
                                isActive = profile.equippedThemeId == GameCatalog.FROST_THEME_GLACIER_ID,
                                onClick = { onApplyTheme(GameCatalog.FROST_THEME_GLACIER_ID) },
                                testTag = "frost_theme_tour_apply_glacier",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            themeTourStops.forEachIndexed { idx, _ ->
                                val active = idx == stepIndex
                                Box(
                                    modifier = Modifier
                                        .height(7.dp)
                                        .width(if (active) 20.dp else 7.dp)
                                        .clip(CircleShape)
                                        .background(if (active) palette.emerald else palette.border)
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (stepIndex > 0) {
                                IconButton(
                                    onClick = {
                                        SoundEffectEngine.playTap()
                                        stepIndex--
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("frost_theme_tour_back")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Back",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            } else {
                                Surface(
                                    onClick = {
                                        SoundEffectEngine.playTap()
                                        onFinish()
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color.Transparent,
                                    modifier = Modifier.testTag("frost_theme_tour_later")
                                ) {
                                    Text(
                                        text = "Skip",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                    )
                                }
                            }

                            ChunkyButton(
                                text = if (isLast) "Done" else "Next",
                                leadingIcon = if (isLast) Icons.Rounded.Check else Icons.AutoMirrored.Rounded.ArrowForward,
                                height = 40.dp,
                                onClick = {
                                    if (isLast) {
                                        SoundEffectEngine.playVictory()
                                        onFinish()
                                    } else {
                                        SoundEffectEngine.playLessonStep()
                                        if (stepIndex == 0) {
                                            onOpenThemesTab()
                                        }
                                        stepIndex++
                                    }
                                },
                                testTag = if (isLast) "frost_theme_tour_done" else "frost_theme_tour_next",
                                modifier = Modifier.width(108.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickThemeChip(
    label: String,
    isActive: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (isActive) palette.emeraldSoft else palette.subtleSurface,
        border = BorderStroke(
            width = if (isActive) 1.3.dp else 0.9.dp,
            color = if (isActive) palette.emerald else palette.border
        ),
        modifier = modifier
            .height(48.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = if (isActive) Icons.Rounded.Check else Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = if (isActive) palette.emeraldDeep else palette.skyDeep,
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.SemiBold,
                    fontSize = 12.sp
                ),
                color = if (isActive) palette.emeraldDeep else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
