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
import androidx.compose.ui.unit.dp
import com.example.audio.SoundEffectEngine
import com.example.data.local.UserProfileEntity
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNumSparkPalette
import com.example.ui.theme.NunitoFontFamily

private data class TourStop(
    val route: String,
    val title: String,
    val description: String
)

private val tourStops = listOf(
    TourStop(
        route = "home",
        title = "Train",
        description = "Speed sprints, Exam Dojo shortcuts, and Custom Lab drills live here."
    ),
    TourStop(
        route = "quests",
        title = "Quests",
        description = "Conquer 170 stages across 20 chapters, learn shortcuts, and unlock chests."
    ),
    TourStop(
        route = "games",
        title = "Games",
        description = "5 fast arcade modes, ranked bots, and 2-Player Split Duel."
    ),
    TourStop(
        route = "stats",
        title = "Stats",
        description = "Track your Speed Index, operation radar, and progress chart."
    ),
    TourStop(
        route = "vault",
        title = "Studio",
        description = "Unlock new buddies, hats, trails, and streak shields with coins."
    )
)

@Composable
fun GuidedAppTourOverlay(
    visible: Boolean,
    profile: UserProfileEntity,
    onNavigateTab: (String) -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current
    var stepIndex by remember(visible) { mutableIntStateOf(0) }

    LaunchedEffect(visible, stepIndex) {
        if (visible) {
            onNavigateTab(tourStops[stepIndex].route)
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(220)),
        exit = fadeOut(tween(180))
    ) {
        BackHandler {
            if (stepIndex > 0) {
                stepIndex--
            } else {
                onFinish()
            }
        }

        val current = tourStops[stepIndex]
        val isLast = stepIndex == tourStops.lastIndex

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
                .testTag("guided_app_tour_overlay"),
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
                                mascotId = profile.equippedMascotId,
                                mood = if (isLast) PipMood.VICTORY else PipMood.CHEER,
                                hatId = profile.equippedHatId,
                                colorId = profile.equippedColorId,
                                fxId = profile.equippedFxId,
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
                                    text = "${stepIndex + 1}/${tourStops.size}",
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

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            tourStops.forEachIndexed { idx, _ ->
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
                                        .size(40.dp)
                                        .testTag("app_tour_back")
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
                                    modifier = Modifier.testTag("app_tour_skip")
                                ) {
                                    Text(
                                        text = "Skip",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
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
                                        stepIndex++
                                    }
                                },
                                testTag = if (isLast) "app_tour_done" else "app_tour_next",
                                modifier = Modifier.width(108.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
