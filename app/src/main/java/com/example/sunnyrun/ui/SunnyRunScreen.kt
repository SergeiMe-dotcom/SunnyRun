package com.example.sunnyrun.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.sunnyrun.game.BannerEvent
import com.example.sunnyrun.game.GamePhase
import com.example.sunnyrun.gl.SunnyGlSurfaceView
import com.example.ui.theme.CoinGold
import com.example.ui.theme.EspressoInk
import com.example.ui.theme.MeadowGreen
import com.example.ui.theme.MeadowGreenSoft
import com.example.ui.theme.MutedTimber
import com.example.ui.theme.SkyCerulean
import com.example.ui.theme.SkyTintSoft
import com.example.ui.theme.SoftParchment
import com.example.ui.theme.SunnyAmber
import com.example.ui.theme.SunnyAmberDark
import com.example.ui.theme.SunnyGoldLight
import com.example.ui.theme.TerracottaRed
import com.example.ui.theme.TerracottaSoft
import com.example.ui.theme.WarmBorder
import com.example.ui.theme.WarmIvory
import com.example.ui.theme.WarmScrim

@Composable
fun SunnyRunScreen(
    uiState: HudUiState,
    glSurfaceView: SunnyGlSurfaceView,
    onPlay: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onReturnHome: () -> Unit,
    onToggleSound: () -> Unit
) {
    // Handle Android Back button cleanly during gameplay and pause
    BackHandler(enabled = uiState.phase == GamePhase.RUNNING || uiState.phase == GamePhase.PAUSED) {
        when (uiState.phase) {
            GamePhase.RUNNING -> onPause()
            GamePhase.PAUSED -> onResume()
            else -> Unit
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Full-bleed OpenGL ES 3.0 3D countryside viewport
        AndroidView(
            factory = { glSurfaceView },
            modifier = Modifier
                .fillMaxSize()
                .testTag("gl_game_canvas")
        )

        // Live Title Screen Overlay
        AnimatedVisibility(
            visible = uiState.phase == GamePhase.TITLE,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            TitleOverlay(
                bestScore = uiState.bestScore,
                lifetimeCoins = uiState.lifetimeCoins,
                soundEnabled = uiState.soundEnabled,
                onPlay = onPlay,
                onToggleSound = onToggleSound
            )
        }

        // Active Gameplay HUD
        AnimatedVisibility(
            visible = uiState.phase == GamePhase.RUNNING || uiState.phase == GamePhase.CRASHING,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            ActiveHudOverlay(
                uiState = uiState,
                onPause = onPause,
                onToggleSound = onToggleSound
            )
        }

        // Pause Modal Overlay
        AnimatedVisibility(
            visible = uiState.phase == GamePhase.PAUSED,
            enter = fadeIn() + scaleIn(
                initialScale = 0.92f,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
            ),
            exit = fadeOut() + scaleOut(targetScale = 0.95f)
        ) {
            PauseOverlay(
                soundEnabled = uiState.soundEnabled,
                onResume = onResume,
                onRestart = onRestart,
                onReturnHome = onReturnHome,
                onToggleSound = onToggleSound
            )
        }

        // Game Over Summary Overlay
        AnimatedVisibility(
            visible = uiState.phase == GamePhase.GAME_OVER,
            enter = fadeIn() + scaleIn(
                initialScale = 0.90f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ),
            exit = fadeOut()
        ) {
            GameOverOverlay(
                uiState = uiState,
                onRestart = onRestart,
                onReturnHome = onReturnHome
            )
        }
    }
}

@Composable
private fun TitleOverlay(
    bestScore: Int,
    lifetimeCoins: Int,
    soundEnabled: Boolean,
    onPlay: () -> Unit,
    onToggleSound: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top utility row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (bestScore > 0 || lifetimeCoins > 0) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = WarmIvory.copy(alpha = 0.92f),
                    border = BorderStroke(1.5.dp, WarmBorder),
                    shadowElevation = 4.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = stringResource(R.string.cd_trophy_icon),
                                tint = SunnyAmberDark,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = bestScore.toString(),
                                style = MaterialTheme.typography.titleMedium,
                                color = EspressoInk
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.MonetizationOn,
                                contentDescription = stringResource(R.string.cd_coin_icon),
                                tint = CoinGold,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = lifetimeCoins.toString(),
                                style = MaterialTheme.typography.titleMedium,
                                color = EspressoInk
                            )
                        }
                    }
                }
            } else {
                Spacer(modifier = Modifier.width(48.dp))
            }

            CircularHudIconButton(
                icon = if (soundEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                contentDescription = stringResource(
                    if (soundEnabled) R.string.cd_sound_on else R.string.cd_sound_off
                ),
                onClick = onToggleSound,
                modifier = Modifier.testTag("title_sound_button")
            )
        }

        Spacer(modifier = Modifier.height(28.dp))

        // Crisp sunlit title emblem floating in the blue sky
        Surface(
            shape = RoundedCornerShape(32.dp),
            color = WarmIvory.copy(alpha = 0.90f),
            border = BorderStroke(2.dp, SunnyAmber),
            shadowElevation = 8.dp
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 28.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.displayLarge,
                    color = EspressoInk,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(2.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MeadowGreenSoft
                ) {
                    Text(
                        text = stringResource(R.string.tagline),
                        style = MaterialTheme.typography.labelMedium,
                        color = MeadowGreen,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        // Primary golden Play button
        Button(
            onClick = onPlay,
            shape = RoundedCornerShape(30.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = SunnyAmber,
                contentColor = EspressoInk
            ),
            border = BorderStroke(2.dp, WarmIvory),
            contentPadding = PaddingValues(horizontal = 36.dp, vertical = 16.dp),
            elevation = ButtonDefaults.buttonElevation(
                defaultElevation = 8.dp,
                pressedElevation = 2.dp
            ),
            modifier = Modifier
                .widthIn(min = 220.dp, max = 300.dp)
                .height(62.dp)
                .testTag("play_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(30.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.action_play),
                style = MaterialTheme.typography.headlineMedium,
                color = EspressoInk
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Compact swipe gesture hints
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = WarmIvory.copy(alpha = 0.88f),
            border = BorderStroke(1.dp, WarmBorder)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Swipe,
                    contentDescription = null,
                    tint = MeadowGreen,
                    modifier = Modifier.size(20.dp)
                )
                Column {
                    Text(
                        text = stringResource(R.string.hint_swipe_lanes),
                        style = MaterialTheme.typography.labelMedium,
                        color = EspressoInk
                    )
                    Text(
                        text = stringResource(R.string.hint_swipe_vertical),
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedTimber
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
    }
}

@Composable
private fun ActiveHudOverlay(
    uiState: HudUiState,
    onPause: () -> Unit,
    onToggleSound: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        // Top HUD bar: Score pill on left, Coins & Controls on right
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            // Live Score + Distance + Speed pill
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = WarmIvory.copy(alpha = 0.92f),
                border = BorderStroke(
                    width = if (uiState.multiplierFraction > 0f) 2.dp else 1.5.dp,
                    color = if (uiState.multiplierFraction > 0f) SunnyAmber else WarmBorder
                ),
                shadowElevation = 4.dp,
                modifier = Modifier.testTag("hud_score_card")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = uiState.score.toString().padStart(5, '0'),
                            style = MaterialTheme.typography.headlineMedium,
                            color = EspressoInk
                        )
                        if (uiState.multiplierFraction > 0f) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = SunnyAmber
                            ) {
                                Text(
                                    text = "2X",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EspressoInk,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.label_meters, uiState.distanceMeters),
                            style = MaterialTheme.typography.labelSmall,
                            color = MeadowGreen
                        )
                        Text(
                            text = stringResource(R.string.label_speed_badge, uiState.speedMultiplier),
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedTimber
                        )
                    }
                }
            }

            // Right side: Coins pill + Sound + Pause
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = WarmIvory.copy(alpha = 0.92f),
                    border = BorderStroke(1.5.dp, WarmBorder),
                    shadowElevation = 4.dp,
                    modifier = Modifier.testTag("hud_coins_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MonetizationOn,
                            contentDescription = stringResource(R.string.cd_coin_icon),
                            tint = CoinGold,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = uiState.runCoins.toString(),
                            style = MaterialTheme.typography.titleMedium,
                            color = EspressoInk
                        )
                    }
                }

                CircularHudIconButton(
                    icon = if (uiState.soundEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                    contentDescription = stringResource(
                        if (uiState.soundEnabled) R.string.cd_sound_on else R.string.cd_sound_off
                    ),
                    onClick = onToggleSound,
                    modifier = Modifier.testTag("hud_sound_button")
                )

                CircularHudIconButton(
                    icon = Icons.Rounded.Pause,
                    contentDescription = stringResource(R.string.cd_pause),
                    onClick = onPause,
                    modifier = Modifier.testTag("hud_pause_button")
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Active Power-Up Status Pills
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AnimatedVisibility(
                visible = uiState.hasShield,
                enter = scaleIn() + fadeIn(),
                exit = scaleOut() + fadeOut()
            ) {
                PowerUpStatusPill(
                    icon = Icons.Rounded.Shield,
                    label = stringResource(R.string.powerup_shield),
                    accentColor = SkyCerulean,
                    containerColor = SkyTintSoft,
                    progress = null,
                    contentDesc = stringResource(R.string.cd_shield_icon)
                )
            }

            AnimatedVisibility(
                visible = uiState.magnetFraction > 0f,
                enter = scaleIn() + fadeIn(),
                exit = scaleOut() + fadeOut()
            ) {
                PowerUpStatusPill(
                    icon = Icons.Rounded.Bolt,
                    label = stringResource(R.string.powerup_magnet),
                    accentColor = TerracottaRed,
                    containerColor = TerracottaSoft,
                    progress = uiState.magnetFraction,
                    contentDesc = stringResource(R.string.cd_magnet_icon)
                )
            }

            AnimatedVisibility(
                visible = uiState.multiplierFraction > 0f,
                enter = scaleIn() + fadeIn(),
                exit = scaleOut() + fadeOut()
            ) {
                PowerUpStatusPill(
                    icon = Icons.Rounded.AutoAwesome,
                    label = stringResource(R.string.powerup_multiplier),
                    accentColor = SunnyAmberDark,
                    containerColor = SunnyGoldLight,
                    progress = uiState.multiplierFraction,
                    contentDesc = stringResource(R.string.cd_multiplier_icon)
                )
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        // Floating celebratory banner callout
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            androidx.compose.animation.AnimatedVisibility(
                visible = uiState.activeBanner != null,
                enter = slideInVertically(initialOffsetY = { -it / 2 }) + fadeIn() + scaleIn(initialScale = 0.85f),
                exit = slideOutVertically(targetOffsetY = { -it / 2 }) + fadeOut()
            ) {
                val banner = uiState.activeBanner
                if (banner != null) {
                    val (textRes, bgColor, textColor) = when (banner) {
                        BannerEvent.SHIELD_SAVED -> Triple(R.string.banner_shield_saved, SkyCerulean, Color.White)
                        BannerEvent.SHIELD_ON -> Triple(R.string.banner_shield_on, SkyCerulean, Color.White)
                        BannerEvent.MAGNET_ON -> Triple(R.string.banner_magnet_on, TerracottaRed, Color.White)
                        BannerEvent.MULTIPLIER_ON -> Triple(R.string.banner_multiplier_on, SunnyAmber, EspressoInk)
                    }
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = bgColor,
                        border = BorderStroke(2.dp, WarmIvory),
                        shadowElevation = 6.dp
                    ) {
                        Text(
                            text = stringResource(textRes),
                            style = MaterialTheme.typography.titleLarge,
                            color = textColor,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PowerUpStatusPill(
    icon: ImageVector,
    label: String,
    accentColor: Color,
    containerColor: Color,
    progress: Float?,
    contentDesc: String
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = containerColor.copy(alpha = 0.94f),
        border = BorderStroke(1.5.dp, accentColor),
        shadowElevation = 3.dp
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDesc,
                    tint = accentColor,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = EspressoInk
                )
            }
            if (progress != null) {
                Spacer(modifier = Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    color = accentColor,
                    trackColor = WarmIvory,
                    strokeCap = StrokeCap.Round,
                    modifier = Modifier
                        .width(74.dp)
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                )
            }
        }
    }
}

@Composable
private fun PauseOverlay(
    soundEnabled: Boolean,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onReturnHome: () -> Unit,
    onToggleSound: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmScrim)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = WarmIvory,
            border = BorderStroke(2.dp, WarmBorder),
            shadowElevation = 12.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 340.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.label_paused),
                    style = MaterialTheme.typography.displayMedium,
                    color = EspressoInk
                )

                Spacer(modifier = Modifier.height(20.dp))

                Button(
                    onClick = onResume,
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SunnyAmber,
                        contentColor = EspressoInk
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("resume_button")
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.action_resume),
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedButton(
                    onClick = onRestart,
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.5.dp, MeadowGreen),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MeadowGreen),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("pause_restart_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.action_restart),
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onToggleSound,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("pause_sound_button")
                    ) {
                        Icon(
                            imageVector = if (soundEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                            contentDescription = null,
                            tint = EspressoInk
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (soundEnabled) "Sound On" else "Muted",
                            style = MaterialTheme.typography.bodyMedium,
                            color = EspressoInk
                        )
                    }

                    TextButton(
                        onClick = onReturnHome,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("pause_home_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Home,
                            contentDescription = null,
                            tint = MutedTimber
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_title_menu),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedTimber
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GameOverOverlay(
    uiState: HudUiState,
    onRestart: () -> Unit,
    onReturnHome: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmScrim)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(30.dp),
            color = WarmIvory,
            border = BorderStroke(2.dp, if (uiState.isNewBest) SunnyAmber else WarmBorder),
            shadowElevation = 14.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 360.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (uiState.isNewBest) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = SunnyAmber,
                        modifier = Modifier.shadow(4.dp, RoundedCornerShape(50))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = null,
                                tint = EspressoInk,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.label_new_best),
                                style = MaterialTheme.typography.labelLarge,
                                color = EspressoInk
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                Text(
                    text = stringResource(R.string.label_game_over),
                    style = MaterialTheme.typography.labelMedium,
                    color = MutedTimber
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = uiState.score.toString(),
                    style = MaterialTheme.typography.displayLarge,
                    color = EspressoInk,
                    modifier = Modifier.testTag("gameover_score_text")
                )

                Spacer(modifier = Modifier.height(18.dp))

                // 3-stat breakdown cards
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatTile(
                        label = stringResource(R.string.label_best),
                        value = maxOf(uiState.bestScore, uiState.score).toString(),
                        accent = SunnyAmberDark,
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        label = stringResource(R.string.label_distance),
                        value = stringResource(R.string.label_meters, uiState.distanceMeters),
                        accent = MeadowGreen,
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        label = stringResource(R.string.label_coins),
                        value = "+${uiState.runCoins}",
                        accent = CoinGold,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(22.dp))

                Button(
                    onClick = onRestart,
                    shape = RoundedCornerShape(26.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SunnyAmber,
                        contentColor = EspressoInk
                    ),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("run_again_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.action_run_again),
                        style = MaterialTheme.typography.titleLarge,
                        color = EspressoInk
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                TextButton(
                    onClick = onReturnHome,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("home_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Home,
                        contentDescription = null,
                        tint = MutedTimber,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.action_title_menu),
                        style = MaterialTheme.typography.labelLarge,
                        color = MutedTimber
                    )
                }
            }
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = SoftParchment,
        border = BorderStroke(1.dp, WarmBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MutedTimber,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = accent,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CircularHudIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = WarmIvory.copy(alpha = 0.92f),
        border = BorderStroke(1.5.dp, WarmBorder),
        shadowElevation = 4.dp,
        modifier = modifier.size(48.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = EspressoInk,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}
