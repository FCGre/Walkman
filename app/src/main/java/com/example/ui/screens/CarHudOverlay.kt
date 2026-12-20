package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CutCornerShape
import com.example.ui.icons.WalkmanIcons
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.AudioTrack
import com.example.ui.components.AnimatedMiniEqBars
import com.example.ui.components.CyberBadge
import com.example.ui.components.CyberMarqueeText
import com.example.ui.components.CyberPixelHeartButton
import com.example.ui.components.formatTimecode
import com.example.ui.components.rememberCyberHaptics
import com.example.ui.theme.BoneWhite
import com.example.ui.theme.CyberYellow
import com.example.ui.theme.KatanaCrimson
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.PanelElevated
import com.example.ui.theme.PanelSlate
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.VoidBlack
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * Minimal High-Contrast Gesture-Driven Car / Cyber HUD Mode.
 * - Swipe Left/Right anywhere in the center zone for Next/Previous track
 * - Swipe Up/Down for Fine Software Volume (-/+5% steps)
 * - Oversized 80dp+ tactile transport targets for eyes-free one-handed driving control
 */
@Composable
fun CarHudOverlay(
    track: AudioTrack?,
    isPlaying: Boolean,
    positionMsFlow: StateFlow<Long>,
    durationMs: Long,
    fineVolumeGain: Float,
    hasActiveLoop: Boolean,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onStepFineVolume: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val haptics = rememberCyberHaptics()
    val positionMs by positionMsFlow.collectAsStateWithLifecycle()
    val safeDuration = durationMs.coerceAtLeast(1L)
    val progress = (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)

    var clockText by remember { mutableStateOf("") }
    var gestureHint by remember { mutableStateOf("SWIPE L/R: TRACK  //  SWIPE U/D: VOL") }

    LaunchedEffect(Unit) {
        val fmt = SimpleDateFormat("HH:mm", Locale.US)
        while (true) {
            clockText = fmt.format(Date())
            delay(15_000L)
        }
    }

    var dragAccumX by remember { mutableFloatStateOf(0f) }
    var dragAccumY by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Minimal Telemetry Strip (Clock + Fine Vol + Close)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = WalkmanIcons.DirectionsCar,
                        contentDescription = null,
                        tint = CyberYellow,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = clockText,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Black
                        ),
                        color = BoneWhite
                    )
                    CyberBadge(
                        label = "VOL ${(fineVolumeGain * 100).toInt()}%",
                        accentColor = NeonCyan
                    )
                    if (hasActiveLoop) {
                        CyberBadge(label = "A-B", accentColor = SignalGreen)
                    }
                }

                IconButton(
                    onClick = {
                        haptics.click()
                        onDismiss()
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CutCornerShape(6.dp))
                        .background(PanelSlate)
                        .border(1.dp, SteelBorder, CutCornerShape(6.dp))
                        .testTag("close_car_hud_button")
                ) {
                    Icon(
                        imageVector = WalkmanIcons.Close,
                        contentDescription = stringResource(R.string.cd_exit_car_hud),
                        tint = BoneWhite
                    )
                }
            }

            // Center Swipe Gesture Deck + Giant Track Info
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 14.dp)
                    .clip(CutCornerShape(topEnd = 20.dp, bottomStart = 20.dp))
                    .background(PanelSlate)
                    .border(
                        width = 2.dp,
                        color = if (isPlaying) CyberYellow.copy(alpha = 0.75f) else SteelBorder,
                        shape = CutCornerShape(topEnd = 20.dp, bottomStart = 20.dp)
                    )
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = {
                                dragAccumX = 0f
                                dragAccumY = 0f
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                dragAccumX += dragAmount.x
                                dragAccumY += dragAmount.y
                            },
                            onDragEnd = {
                                if (abs(dragAccumX) > abs(dragAccumY) && abs(dragAccumX) > 95f) {
                                    haptics.heavyToggle()
                                    if (dragAccumX < 0f) {
                                        gestureHint = ">> NEXT TRACK"
                                        onNext()
                                    } else {
                                        gestureHint = "<< PREVIOUS TRACK"
                                        onPrevious()
                                    }
                                } else if (abs(dragAccumY) > 75f) {
                                    haptics.tick()
                                    val step = if (dragAccumY < 0f) 0.05f else -0.05f
                                    gestureHint = if (step > 0f) "VOLUME +5%" else "VOLUME -5%"
                                    onStepFineVolume(step)
                                }
                            }
                        )
                    }
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = track?.techSpecSummary ?: "STANDBY",
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                        color = NeonCyan
                    )

                    CyberMarqueeText(
                        text = track?.title?.uppercase() ?: "NO TRACK LOADED",
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Black
                        ),
                        color = BoneWhite
                    )

                    CyberMarqueeText(
                        text = track?.artist?.uppercase() ?: "SELECT FROM VAULT",
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp),
                        color = CyberYellow
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CutCornerShape(3.dp)),
                        color = CyberYellow,
                        trackColor = SteelBorder,
                        gapSize = 0.dp,
                        drawStopIndicator = {}
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(22.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AnimatedMiniEqBars(
                            isPlaying = isPlaying,
                            accentColor = if (isPlaying) CyberYellow else MutedSteel
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = formatTimecode(positionMs),
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                            color = BoneWhite
                        )
                        Text(
                            text = formatTimecode(safeDuration),
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                            color = MutedSteel
                        )
                    }

                    Text(
                        text = gestureHint,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = MutedSteel,
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Bottom Oversized Transport Controls (96dp play button, 76dp prev/next)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(78.dp)
                            .clip(CutCornerShape(10.dp))
                            .background(PanelElevated)
                            .border(1.5.dp, SteelBorder, CutCornerShape(10.dp))
                            .clickable {
                                haptics.click()
                                onPrevious()
                            }
                            .testTag("car_hud_prev"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = WalkmanIcons.SkipPrevious,
                            contentDescription = stringResource(R.string.cd_previous),
                            tint = BoneWhite,
                            modifier = Modifier.size(40.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1.35f)
                            .height(88.dp)
                            .clip(CutCornerShape(topEnd = 16.dp, bottomStart = 16.dp))
                            .background(if (isPlaying) CyberYellow else PanelElevated)
                            .border(2.dp, CyberYellow, CutCornerShape(topEnd = 16.dp, bottomStart = 16.dp))
                            .clickable {
                                haptics.heavyToggle()
                                onTogglePlayPause()
                            }
                            .testTag("car_hud_play_pause"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isPlaying) WalkmanIcons.Pause else WalkmanIcons.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = if (isPlaying) VoidBlack else CyberYellow,
                            modifier = Modifier.size(48.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(78.dp)
                            .clip(CutCornerShape(10.dp))
                            .background(PanelElevated)
                            .border(1.5.dp, SteelBorder, CutCornerShape(10.dp))
                            .clickable {
                                haptics.click()
                                onNext()
                            }
                            .testTag("car_hud_next"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = WalkmanIcons.SkipNext,
                            contentDescription = stringResource(R.string.cd_next),
                            tint = BoneWhite,
                            modifier = Modifier.size(40.dp)
                        )
                    }
                }

                // Quick Favorite & Fine Volume Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .clip(CutCornerShape(6.dp))
                            .background(PanelSlate)
                            .border(1.dp, SteelBorder, CutCornerShape(6.dp))
                            .clickable {
                                haptics.tick()
                                onStepFineVolume(-0.05f)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.car_hud_vol_down),
                            style = MaterialTheme.typography.titleMedium,
                            color = BoneWhite
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .clip(CutCornerShape(6.dp))
                            .background(if (track?.isFavorite == true) KatanaCrimson.copy(alpha = 0.25f) else PanelSlate)
                            .border(1.dp, if (track?.isFavorite == true) KatanaCrimson else SteelBorder, CutCornerShape(6.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        CyberPixelHeartButton(
                            isFavorite = track?.isFavorite == true,
                            onClick = { track?.let { onToggleFavorite(it.id) } },
                            heartSize = 26.dp,
                            touchSize = 50.dp,
                            inactiveColor = BoneWhite
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .clip(CutCornerShape(6.dp))
                            .background(PanelSlate)
                            .border(1.dp, SteelBorder, CutCornerShape(6.dp))
                            .clickable {
                                haptics.tick()
                                onStepFineVolume(0.05f)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.car_hud_vol_up),
                            style = MaterialTheme.typography.titleMedium,
                            color = BoneWhite
                        )
                    }
                }
            }
        }
    }
}
