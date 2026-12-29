package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import com.example.ui.icons.WalkmanIcons
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.audio.AudioEngineBus
import com.example.model.AudioTelemetry
import com.example.model.AudioTrack
import com.example.ui.components.CrtScanlineOverlay
import com.example.ui.components.CyberBadge
import com.example.ui.components.CyberMarqueeText
import com.example.ui.components.PixelLedSpectrumVisualizer
import com.example.ui.components.rememberCyberHaptics
import com.example.ui.theme.BoneWhite
import com.example.ui.theme.ChassisDark
import com.example.ui.theme.CyberYellow
import com.example.ui.theme.DimSteel
import com.example.ui.theme.KatanaCrimson
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.PanelSlate
import com.example.ui.theme.PhosphorAmber
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.VoidBlack
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

private enum class ScopeMode(val label: String) {
    WAVEFORM("WAVE"),
    VECTORSCOPE("M-S PHASE"),
    LISSAJOUS("X-Y LISSAJOUS"),
    WATERFALL("WATERFALL")
}

private enum class ScopeGain(val label: String, val fixedMultiplier: Float?) {
    AUTO("AUTO", null),
    X1("1X", 1.0f),
    X2("2X", 2.0f),
    X4("4X", 4.0f);

    fun next(): ScopeGain {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }
}

private data class ScopeHeaderMeta(
    val activeCodec: String,
    val activeSampleRateHz: Int,
    val outputDeviceLabel: String,
    val activeReplayGainDb: Float
)

/**
 * Full-Screen CRT Phosphor Oscilloscope & Stereo Lissajous Vectorscope Visualizer Mode.
 * Driven directly at 60-120fps VSync via lock-free AudioEngineBus stereo oscilloscope buffers
 * with multi-frame phosphor persistence trails, auto-gain, and freeze-frame hold.
 */
@Composable
fun CrtScopeOverlay(
    track: AudioTrack?,
    telemetryFlow: StateFlow<AudioTelemetry>,
    isPlaying: Boolean,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onDismiss: () -> Unit
) {
    val haptics = rememberCyberHaptics()

    DisposableEffect(Unit) {
        AudioEngineBus.oscilloscopeActive = true
        onDispose {
            AudioEngineBus.oscilloscopeActive = false
        }
    }

    // Observe only slow-changing metadata here so the overlay shell NEVER recomposes on 60-120fps ticks
    val headerMeta by remember(telemetryFlow) {
        telemetryFlow
            .map {
                ScopeHeaderMeta(
                    activeCodec = it.activeCodec,
                    activeSampleRateHz = it.activeSampleRateHz,
                    outputDeviceLabel = it.outputDeviceLabel,
                    activeReplayGainDb = it.activeReplayGainDb
                )
            }
            .distinctUntilChanged()
    }.collectAsStateWithLifecycle(
        initialValue = ScopeHeaderMeta(
            activeCodec = telemetryFlow.value.activeCodec,
            activeSampleRateHz = telemetryFlow.value.activeSampleRateHz,
            outputDeviceLabel = telemetryFlow.value.outputDeviceLabel,
            activeReplayGainDb = telemetryFlow.value.activeReplayGainDb
        )
    )
    val vizStyle by AudioEngineBus.visualizerStyle.collectAsStateWithLifecycle()

    var scopeMode by remember { mutableStateOf(ScopeMode.WAVEFORM) }
    var scopeGain by remember { mutableStateOf(ScopeGain.AUTO) }
    var isFrozen by remember { mutableStateOf(false) }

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
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Row 1: Track Title + Live Indicator + Close Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val isIdroidScope = com.example.ui.theme.NeoThemeState.isIdroidMode
                        val frozenTint = if (isIdroidScope) NeonCyan else PhosphorAmber
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isFrozen -> frozenTint
                                        isPlaying -> SignalGreen
                                        else -> DimSteel
                                    }
                                )
                        )
                        Text(
                            text = if (isIdroidScope) {
                                when {
                                    isFrozen -> stringResource(R.string.idroid_scope_frozen)
                                    isPlaying -> stringResource(R.string.idroid_scope_live)
                                    else -> stringResource(R.string.idroid_scope_standby)
                                }
                            } else {
                                when {
                                    isFrozen -> "CRT OSCILLOSCOPE // HOLD FROZEN"
                                    isPlaying -> "CRT OSCILLOSCOPE // LIVE PCM"
                                    else -> "CRT OSCILLOSCOPE // STANDBY"
                                }
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                            color = if (isFrozen) frozenTint else CyberYellow,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    CyberMarqueeText(
                        text = track?.title?.uppercase() ?: "NO SIGNAL",
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                        color = BoneWhite
                    )
                }

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clickable(onClick = onDismiss)
                        .testTag("close_scope_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CutCornerShape(4.dp))
                            .background(PanelSlate)
                            .border(1.dp, SteelBorder, CutCornerShape(4.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = WalkmanIcons.Close,
                            contentDescription = stringResource(R.string.cd_close_scope),
                            tint = BoneWhite
                        )
                    }
                }
            }

            // Row 2: Mode Selector + Gain + Hold Controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ScopeMode.entries.forEach { mode ->
                    val active = scopeMode == mode
                    Box(
                        modifier = Modifier
                            .clip(CutCornerShape(4.dp))
                            .background(if (active) CyberYellow else PanelSlate)
                            .border(1.dp, if (active) CyberYellow else SteelBorder, CutCornerShape(4.dp))
                            .clickable {
                                haptics.tick()
                                scopeMode = mode
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("scope_mode_${mode.name.lowercase()}")
                    ) {
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (active) VoidBlack else MutedSteel,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                // Gain Selector (AUTO / 1X / 2X / 4X)
                Box(
                    modifier = Modifier
                        .clip(CutCornerShape(4.dp))
                        .background(NeonCyan.copy(alpha = 0.14f))
                        .border(1.dp, NeonCyan.copy(alpha = 0.7f), CutCornerShape(4.dp))
                        .clickable {
                            haptics.tick()
                            scopeGain = scopeGain.next()
                        }
                        .padding(horizontal = 9.dp, vertical = 6.dp)
                        .testTag("scope_gain_button")
                ) {
                    Text(
                        text = "GAIN:${scopeGain.label}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = NeonCyan,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                // Hold / Freeze Trace Toggle
                Box(
                    modifier = Modifier
                        .clip(CutCornerShape(4.dp))
                        .background(if (isFrozen) KatanaCrimson else PanelSlate)
                        .border(1.dp, if (isFrozen) KatanaCrimson else SteelBorder, CutCornerShape(4.dp))
                        .clickable {
                            haptics.click()
                            isFrozen = !isFrozen
                        }
                        .padding(horizontal = 9.dp, vertical = 6.dp)
                        .testTag("scope_hold_button")
                ) {
                    Text(
                        text = if (isFrozen) "HELD" else "HOLD",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (isFrozen) BoneWhite else MutedSteel,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            // Row 3: Scrollable Telemetry Badges + Live Stereo Phase & VU Readout
            ScopeLiveTelemetryRow(
                meta = headerMeta,
                telemetryFlow = telemetryFlow
            )

            // Main 60-120fps CRT Phosphor Oscilloscope Tube
            CrtOscilloscopeTube(
                scopeMode = scopeMode,
                scopeGain = scopeGain,
                isPlaying = isPlaying,
                isFrozen = isFrozen,
                telemetryFlow = telemetryFlow,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )

            // 32-Band Live VSync Mini Spectrum Strip (Tap to cycle visualizer style!)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(CutCornerShape(4.dp))
                    .background(PanelSlate)
                    .border(1.dp, SteelBorder, CutCornerShape(4.dp))
                    .clickable {
                        haptics.tick()
                        AudioEngineBus.cycleVisualizerStyle()
                    }
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .testTag("scope_mini_spectrum")
            ) {
                PixelLedSpectrumVisualizer(
                    bands = emptyList(),
                    peaks = emptyList(),
                    chronosActive = false,
                    barHeight = 44.dp,
                    isPlaying = isPlaying,
                    useLiveBus = true,
                    style = vizStyle
                )
            }

            // Minimal Transport HUD
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onSkipPrevious,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CutCornerShape(6.dp))
                        .background(PanelSlate)
                        .border(1.dp, SteelBorder, CutCornerShape(6.dp))
                ) {
                    Icon(
                        imageVector = WalkmanIcons.SkipPrevious,
                        contentDescription = stringResource(R.string.cd_previous),
                        tint = BoneWhite
                    )
                }

                Box(
                    modifier = Modifier
                        .size(width = 88.dp, height = 52.dp)
                        .clip(CutCornerShape(topEnd = 12.dp, bottomStart = 12.dp))
                        .background(if (isPlaying) CyberYellow else PanelSlate)
                        .border(1.5.dp, CyberYellow, CutCornerShape(topEnd = 12.dp, bottomStart = 12.dp))
                        .clickable(onClick = onTogglePlayPause)
                        .testTag("scope_play_pause"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) WalkmanIcons.Pause else WalkmanIcons.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = if (isPlaying) VoidBlack else CyberYellow,
                        modifier = Modifier.size(28.dp)
                    )
                }

                IconButton(
                    onClick = onSkipNext,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CutCornerShape(6.dp))
                        .background(PanelSlate)
                        .border(1.dp, SteelBorder, CutCornerShape(6.dp))
                ) {
                    Icon(
                        imageVector = WalkmanIcons.SkipNext,
                        contentDescription = stringResource(R.string.cd_next),
                        tint = BoneWhite
                    )
                }
            }
        }
    }
}

@Composable
private fun ScopeLiveTelemetryRow(
    meta: ScopeHeaderMeta,
    telemetryFlow: StateFlow<AudioTelemetry>
) {
    // Isolate lightweight badge updates (20Hz) to this tiny row only
    val meters by remember(telemetryFlow) {
        telemetryFlow
            .map { Triple(it.phaseCorrelation, (it.vuLeft * 99).toInt(), (it.vuRight * 99).toInt()) }
            .distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = Triple(1f, 0, 0))

    val corr = meters.first.coerceIn(-1f, 1f)
    val corrColor = when {
        corr < 0f -> KatanaCrimson
        corr < 0.35f -> NeonCyan
        else -> SignalGreen
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CyberBadge(
            label = "${meta.activeCodec} ${String.format(Locale.US, "%.1fK", meta.activeSampleRateHz / 1000f)}",
            accentColor = NeonCyan
        )
        CyberBadge(
            label = String.format(Locale.US, "PHASE %+.2f", corr),
            accentColor = corrColor
        )
        CyberBadge(
            label = String.format(Locale.US, "L:%02d R:%02d", meters.second, meters.third),
            accentColor = BoneWhite
        )
        CyberBadge(
            label = meta.outputDeviceLabel,
            accentColor = CyberYellow
        )
        val safeRg = if (meta.activeReplayGainDb.isFinite()) meta.activeReplayGainDb else 0f
        if (abs(safeRg) > 0.05f) {
            CyberBadge(
                label = String.format(Locale.US, "RG %+.1f dB", safeRg),
                accentColor = SignalGreen
            )
        }
    }
}

@Composable
private fun CrtOscilloscopeTube(
    scopeMode: ScopeMode,
    scopeGain: ScopeGain,
    isPlaying: Boolean,
    isFrozen: Boolean,
    telemetryFlow: StateFlow<AudioTelemetry>,
    modifier: Modifier = Modifier
) {
    val sampleCount = AudioEngineBus.LIVE_OSC_SAMPLES
    val trailDepth = 3

    // Pre-allocated 3-frame phosphor persistence history buffers (zero per-frame allocations!)
    val histL = remember { Array(trailDepth) { FloatArray(sampleCount) } }
    val histR = remember { Array(trailDepth) { FloatArray(sampleCount) } }
    val curL = remember { FloatArray(sampleCount) }
    val curR = remember { FloatArray(sampleCount) }
    val pathL = remember { Path() }
    val pathR = remember { Path() }
    val trailPathL = remember { Path() }
    val trailPathR = remember { Path() }

    val frameTick = remember { mutableLongStateOf(0L) }
    val smoothGainRef = remember { floatArrayOf(1.6f) }
    val smoothCorrRef = remember { floatArrayOf(1.0f) }
    var hasLiveSignal by remember { mutableStateOf(false) }
    val isAudioStreaming by AudioEngineBus.audioStreamingFlow.collectAsStateWithLifecycle()
    val effectiveLive = isPlaying || isAudioStreaming

    LaunchedEffect(effectiveLive, isFrozen, scopeGain) {
        var lastOscSeq = -1L
        while (isActive) {
            var keepRunning = false
            withFrameNanos { _ ->
                val signalLive = effectiveLive || AudioEngineBus.isLiveSignalFresh(windowMs = 300L)
                if (hasLiveSignal != signalLive) {
                    hasLiveSignal = signalLive
                }

                if (!isFrozen) {
                    val seq = AudioEngineBus.liveOscSequence
                    val srcL = AudioEngineBus.liveOscLeft
                    val srcR = AudioEngineBus.liveOscRight

                    // Shift phosphor persistence trails when a fresh PCM scope frame arrives
                    if (seq != lastOscSeq) {
                        lastOscSeq = seq
                        for (t in trailDepth - 1 downTo 1) {
                            System.arraycopy(histL[t - 1], 0, histL[t], 0, sampleCount)
                            System.arraycopy(histR[t - 1], 0, histR[t], 0, sampleCount)
                        }
                        System.arraycopy(curL, 0, histL[0], 0, sampleCount)
                        System.arraycopy(curR, 0, histR[0], 0, sampleCount)
                    }

                    var framePeak = 0f
                    for (i in 0 until sampleCount) {
                        val targetL = if (signalLive) srcL[i].coerceIn(-1f, 1f) else 0f
                        val targetR = if (signalLive) srcR[i].coerceIn(-1f, 1f) else 0f
                        // Smooth phosphor response on live trace
                        val nl = curL[i] + (targetL - curL[i]) * (if (signalLive) 0.72f else 0.18f)
                        val nr = curR[i] + (targetR - curR[i]) * (if (signalLive) 0.72f else 0.18f)
                        curL[i] = if (abs(nl) < 0.0015f) 0f else nl
                        curR[i] = if (abs(nr) < 0.0015f) 0f else nr
                        val p = max(abs(curL[i]), abs(curR[i]))
                        if (p > framePeak) framePeak = p
                    }

                    if (!signalLive) {
                        // Decay phosphor afterglow cleanly to zero when paused
                        for (t in 0 until trailDepth) {
                            for (i in 0 until sampleCount) {
                                histL[t][i] *= 0.80f
                                histR[t][i] *= 0.80f
                                if (abs(histL[t][i]) < 0.002f) histL[t][i] = 0f
                                if (abs(histR[t][i]) < 0.002f) histR[t][i] = 0f
                            }
                        }
                    }

                    // Smooth auto-gain so quiet tracks fill the CRT phosphor tube vividly
                    val targetGain = scopeGain.fixedMultiplier ?: run {
                        if (framePeak > 0.02f) {
                            (0.74f / framePeak).coerceIn(1.0f, 4.2f)
                        } else {
                            2.0f
                        }
                    }
                    smoothGainRef[0] += (targetGain - smoothGainRef[0]) * 0.12f
                    val targetCorr = AudioEngineBus.liveOscPhaseCorrelation.coerceIn(-1f, 1f)
                    smoothCorrRef[0] += (targetCorr - smoothCorrRef[0]) * 0.22f

                    frameTick.longValue = frameTick.longValue + 1L
                    keepRunning = signalLive || framePeak > 0.003f
                } else {
                    keepRunning = false
                }
            }
            if (!keepRunning) break
        }
    }

    val primaryColor = CyberYellow
    val secondaryColor = NeonCyan
    val crimsonColor = KatanaCrimson
    val greenColor = SignalGreen
    val boneColor = BoneWhite
    val borderCol = SteelBorder

    val isIdroidScopeTube = com.example.ui.theme.NeoThemeState.isIdroidMode
    Box(
        modifier = modifier
            .clip(CutCornerShape(topEnd = 16.dp, bottomStart = 16.dp))
            .background(
                Brush.radialGradient(
                    colors = listOf(ChassisDark, VoidBlack)
                )
            )
            .border(
                width = 1.5.dp,
                color = (if (isFrozen) (if (isIdroidScopeTube) secondaryColor else PhosphorAmber) else primaryColor).copy(alpha = 0.68f),
                shape = CutCornerShape(topEnd = 16.dp, bottomStart = 16.dp)
            )
    ) {
        if (scopeMode == ScopeMode.WATERFALL) {
            com.example.ui.components.WaterfallSpectrogramCanvas(
                telemetryFlow = telemetryFlow,
                frozen = isFrozen,
                accentColor = secondaryColor,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(10.dp)
            )
        } else {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp)
        ) {
            // Observable non-dead branch guarantees R8 release minifier preserves Snapshot state read
            val epoch = frameTick.longValue
            if (epoch < 0L) return@Canvas

            val w = size.width
            val h = size.height
            val midY = h * 0.5f
            val midX = w * 0.5f
            val gain = smoothGainRef[0]
            val corr = smoothCorrRef[0].coerceIn(-1f, 1f)
            val corrColor = when {
                corr < 0f -> crimsonColor
                corr < 0.35f -> secondaryColor
                else -> greenColor
            }

            // Authentic Tektronix / Sony CRT Graticule with center subdivision ticks
            val gridCols = 10
            val gridRows = 8
            for (c in 0..gridCols) {
                val x = (w / gridCols) * c
                val isCenter = c == gridCols / 2
                drawLine(
                    color = borderCol.copy(alpha = if (isCenter) 0.55f else 0.20f),
                    start = Offset(x, 0f),
                    end = Offset(x, h),
                    strokeWidth = if (isCenter) 1.5f else 1f
                )
            }
            for (r in 0..gridRows) {
                val y = (h / gridRows) * r
                val isCenter = r == gridRows / 2
                drawLine(
                    color = borderCol.copy(alpha = if (isCenter) 0.55f else 0.20f),
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = if (isCenter) 1.5f else 1f
                )
            }
            // Fine crosshair ticks along center X & Y axes
            val tickLen = 4.dp.toPx()
            for (t in 1 until 40) {
                val tx = (w / 40f) * t
                drawLine(
                    color = borderCol.copy(alpha = 0.36f),
                    start = Offset(tx, midY - tickLen),
                    end = Offset(tx, midY + tickLen),
                    strokeWidth = 1f
                )
            }
            for (t in 1 until 32) {
                val ty = (h / 32f) * t
                drawLine(
                    color = borderCol.copy(alpha = 0.36f),
                    start = Offset(midX - tickLen, ty),
                    end = Offset(midX + tickLen, ty),
                    strokeWidth = 1f
                )
            }

            when (scopeMode) {
                ScopeMode.WATERFALL -> Unit
                ScopeMode.WAVEFORM -> {
                    val stepX = w / (sampleCount - 1).toFloat()
                    val ampScale = h * 0.34f
                    val channelSep = h * 0.08f

                    // Draw phosphor persistence afterglow trails (oldest -> newest)
                    for (t in trailDepth - 1 downTo 0) {
                        val trailAlpha = when (t) {
                            2 -> 0.11f
                            1 -> 0.20f
                            else -> 0.32f
                        }
                        val tL = histL[t]
                        val tR = histR[t]
                        trailPathL.reset()
                        trailPathR.reset()
                        for (i in 0 until sampleCount) {
                            val x = i * stepX
                            val yL = midY - (tL[i] * gain).coerceIn(-1f, 1f) * ampScale - channelSep
                            val yR = midY - (tR[i] * gain).coerceIn(-1f, 1f) * ampScale + channelSep
                            if (i == 0) {
                                trailPathL.moveTo(x, yL)
                                trailPathR.moveTo(x, yR)
                            } else {
                                trailPathL.lineTo(x, yL)
                                trailPathR.lineTo(x, yR)
                            }
                        }
                        drawPath(
                            path = trailPathR,
                            color = secondaryColor.copy(alpha = trailAlpha * 0.85f),
                            style = Stroke(width = 2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                        drawPath(
                            path = trailPathL,
                            color = primaryColor.copy(alpha = trailAlpha),
                            style = Stroke(width = 2.6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }

                    // Live CH1 (Left) & CH2 (Right) phosphor beam with bloom + hot white core
                    pathL.reset()
                    pathR.reset()
                    for (i in 0 until sampleCount) {
                        val x = i * stepX
                        val yL = midY - (curL[i] * gain).coerceIn(-1f, 1f) * ampScale - channelSep
                        val yR = midY - (curR[i] * gain).coerceIn(-1f, 1f) * ampScale + channelSep
                        if (i == 0) {
                            pathL.moveTo(x, yL)
                            pathR.moveTo(x, yR)
                        } else {
                            pathL.lineTo(x, yL)
                            pathR.lineTo(x, yR)
                        }
                    }

                    // CH2 (Right - Cyan)
                    drawPath(
                        path = pathR,
                        color = secondaryColor.copy(alpha = 0.24f),
                        style = Stroke(width = 11f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    drawPath(
                        path = pathR,
                        color = secondaryColor,
                        style = Stroke(width = 2.8f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )

                    // CH1 (Left - Primary + White Hot Core)
                    drawPath(
                        path = pathL,
                        color = primaryColor.copy(alpha = 0.30f),
                        style = Stroke(width = 13f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    drawPath(
                        path = pathL,
                        color = primaryColor,
                        style = Stroke(width = 3.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    drawPath(
                        path = pathL,
                        color = boneColor.copy(alpha = 0.52f),
                        style = Stroke(width = 1.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }

                ScopeMode.VECTORSCOPE -> {
                    val radius = minOf(w, h) * 0.43f
                    drawCircle(
                        color = borderCol.copy(alpha = 0.34f),
                        radius = radius,
                        center = Offset(midX, midY),
                        style = Stroke(width = 1.4f)
                    )
                    drawCircle(
                        color = borderCol.copy(alpha = 0.20f),
                        radius = radius * 0.5f,
                        center = Offset(midX, midY),
                        style = Stroke(width = 1f)
                    )
                    drawLine(
                        color = borderCol.copy(alpha = 0.28f),
                        start = Offset(midX - radius * 0.72f, midY - radius * 0.72f),
                        end = Offset(midX + radius * 0.72f, midY + radius * 0.72f),
                        strokeWidth = 1f
                    )
                    drawLine(
                        color = borderCol.copy(alpha = 0.28f),
                        start = Offset(midX - radius * 0.72f, midY + radius * 0.72f),
                        end = Offset(midX + radius * 0.72f, midY - radius * 0.72f),
                        strokeWidth = 1f
                    )

                    // Phosphor persistence afterglow clouds
                    for (t in trailDepth - 1 downTo 0) {
                        val trailAlpha = when (t) {
                            2 -> 0.12f
                            1 -> 0.22f
                            else -> 0.34f
                        }
                        val tL = histL[t]
                        val tR = histR[t]
                        trailPathL.reset()
                        for (i in 0 until sampleCount) {
                            val l = (tL[i] * gain).coerceIn(-1f, 1f)
                            val r = (tR[i] * gain).coerceIn(-1f, 1f)
                            val x = midX + ((l - r) * 0.66f * radius)
                            val y = midY - ((l + r) * 0.66f * radius)
                            if (i == 0) trailPathL.moveTo(x, y) else trailPathL.lineTo(x, y)
                        }
                        drawPath(
                            path = trailPathL,
                            color = primaryColor.copy(alpha = trailAlpha),
                            style = Stroke(width = 2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }

                    // Live M-S Stereo Vector
                    pathL.reset()
                    for (i in 0 until sampleCount) {
                        val l = (curL[i] * gain).coerceIn(-1f, 1f)
                        val r = (curR[i] * gain).coerceIn(-1f, 1f)
                        val x = midX + ((l - r) * 0.66f * radius)
                        val y = midY - ((l + r) * 0.66f * radius)
                        if (i == 0) pathL.moveTo(x, y) else pathL.lineTo(x, y)
                        if (i and 1 == 0) {
                            drawCircle(
                                color = if (abs(l) > 0.88f || abs(r) > 0.88f) crimsonColor else primaryColor.copy(alpha = 0.85f),
                                radius = 2.4f,
                                center = Offset(x, y)
                            )
                        }
                    }
                    drawPath(
                        path = pathL,
                        color = primaryColor.copy(alpha = 0.28f),
                        style = Stroke(width = 10f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    drawPath(
                        path = pathL,
                        color = secondaryColor.copy(alpha = 0.94f),
                        style = Stroke(width = 2.4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }

                ScopeMode.LISSAJOUS -> {
                    val radius = minOf(w, h) * 0.41f
                    drawCircle(
                        color = borderCol.copy(alpha = 0.35f),
                        radius = radius,
                        center = Offset(midX, midY),
                        style = Stroke(width = 1.4f)
                    )
                    drawCircle(
                        color = borderCol.copy(alpha = 0.20f),
                        radius = radius * 0.55f,
                        center = Offset(midX, midY),
                        style = Stroke(width = 1f)
                    )
                    // +45 deg (Mono L=R) and -45 deg (Out-of-phase L=-R) guide axes
                    drawLine(
                        color = greenColor.copy(alpha = 0.30f),
                        start = Offset(midX - radius * 0.75f, midY + radius * 0.75f),
                        end = Offset(midX + radius * 0.75f, midY - radius * 0.75f),
                        strokeWidth = 1.2f
                    )
                    drawLine(
                        color = crimsonColor.copy(alpha = 0.24f),
                        start = Offset(midX - radius * 0.75f, midY - radius * 0.75f),
                        end = Offset(midX + radius * 0.75f, midY + radius * 0.75f),
                        strokeWidth = 1.2f
                    )

                    // Phosphor persistence afterglow trails
                    for (t in trailDepth - 1 downTo 0) {
                        val trailAlpha = when (t) {
                            2 -> 0.12f
                            1 -> 0.22f
                            else -> 0.35f
                        }
                        val tL = histL[t]
                        val tR = histR[t]
                        trailPathL.reset()
                        for (i in 0 until sampleCount) {
                            val l = (tL[i] * gain).coerceIn(-1f, 1f)
                            val r = (tR[i] * gain).coerceIn(-1f, 1f)
                            val x = midX + (l * radius * 0.92f)
                            val y = midY - (r * radius * 0.92f)
                            if (i == 0) trailPathL.moveTo(x, y) else trailPathL.lineTo(x, y)
                        }
                        drawPath(
                            path = trailPathL,
                            color = primaryColor.copy(alpha = trailAlpha),
                            style = Stroke(width = 2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }

                    // Live XY Lissajous figure
                    pathL.reset()
                    for (i in 0 until sampleCount) {
                        val l = (curL[i] * gain).coerceIn(-1f, 1f)
                        val r = (curR[i] * gain).coerceIn(-1f, 1f)
                        val x = midX + (l * radius * 0.92f)
                        val y = midY - (r * radius * 0.92f)
                        if (i == 0) pathL.moveTo(x, y) else pathL.lineTo(x, y)

                        if (i and 1 == 0) {
                            val ageAlpha = ((i + 1).toFloat() / sampleCount.toFloat()).coerceIn(0.22f, 1f)
                            val dotColor = if (abs(l) > 0.88f || abs(r) > 0.88f) crimsonColor else primaryColor
                            drawCircle(
                                color = dotColor.copy(alpha = ageAlpha * 0.85f),
                                radius = 1.8f + ageAlpha * 2.2f,
                                center = Offset(x, y)
                            )
                        }
                    }
                    drawPath(
                        path = pathL,
                        color = primaryColor.copy(alpha = 0.26f),
                        style = Stroke(width = 11f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    drawPath(
                        path = pathL,
                        color = secondaryColor.copy(alpha = 0.94f),
                        style = Stroke(width = 2.4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )

                    // Live Stereo Phase Correlation Bar (-1 .. 0 .. +1) along bottom edge of CRT tube
                    val barW = w * 0.68f
                    val barH = 8f
                    val barLeft = (w - barW) * 0.5f
                    val barTop = h - 18f
                    drawRect(
                        color = borderCol.copy(alpha = 0.45f),
                        topLeft = Offset(barLeft, barTop),
                        size = Size(barW, barH)
                    )
                    val centerBarX = barLeft + barW * 0.5f
                    val markerX = centerBarX + (corr * (barW * 0.5f))
                    val fillStart = minOf(centerBarX, markerX)
                    val fillW = abs(markerX - centerBarX).coerceAtLeast(3f)
                    drawRect(
                        color = corrColor,
                        topLeft = Offset(fillStart, barTop),
                        size = Size(fillW, barH)
                    )
                    drawLine(
                        color = boneColor,
                        start = Offset(centerBarX, barTop - 3f),
                        end = Offset(centerBarX, barTop + barH + 3f),
                        strokeWidth = 2f
                    )
                }
            }
        }
        }

        if (isIdroidScopeTube) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val inset = 6.dp.toPx()
                val len = 18.dp.toPx()
                val stroke = 1.8.dp.toPx()
                drawLine(primaryColor, Offset(inset, inset), Offset(inset + len, inset), stroke)
                drawLine(primaryColor, Offset(inset, inset), Offset(inset, inset + len), stroke)
                val rx = size.width - inset
                val ry = size.height - inset
                drawLine(secondaryColor, Offset(rx - len, ry), Offset(rx, ry), stroke)
                drawLine(secondaryColor, Offset(rx, ry - len), Offset(rx, ry), stroke)
            }
        }
        CrtScanlineOverlay(chronosActive = false, bassEnergy = AudioEngineBus.liveBassEnergy)

        Text(
            text = when (scopeMode) {
                ScopeMode.WAVEFORM -> "CH1:L / CH2:R // HYSTERESIS 0-CROSS TRIG"
                ScopeMode.VECTORSCOPE -> "MID-SIDE STEREO VECTOR // PHOSPHOR TRAIL"
                ScopeMode.LISSAJOUS -> "X:LEFT / Y:RIGHT // PHASE CORRELATION"
                ScopeMode.WATERFALL -> "32-BAND FFT WATERFALL // REAL-TIME SPECTROGRAM"
            },
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
            color = DimSteel,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
        )

        if (!hasLiveSignal && !isFrozen) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(CutCornerShape(4.dp))
                    .background(VoidBlack.copy(alpha = 0.72f))
                    .border(1.dp, SteelBorder.copy(alpha = 0.65f), CutCornerShape(4.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = stringResource(R.string.scope_no_signal),
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedSteel
                )
            }
        }
    }
}
