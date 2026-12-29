package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import com.example.model.AudioTelemetry
import com.example.ui.theme.CyberYellow
import com.example.ui.theme.KatanaCrimson
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeoThemeState
import com.example.ui.theme.SteelBorderBright
import com.example.ui.theme.VoidBlack
import kotlinx.coroutines.flow.StateFlow

/**
 * Retro CRT scrolling Waterfall Spectrogram Canvas driven by live [AudioTelemetry.spectrumBands].
 * Uses a fixed pre-allocated ring buffer (zero per-frame allocations) for silky 60fps rendering.
 */
@Composable
fun WaterfallSpectrogramCanvas(
    telemetryFlow: StateFlow<AudioTelemetry>,
    frozen: Boolean,
    accentColor: Color = NeonCyan,
    modifier: Modifier = Modifier
) {
    val rows = 42
    val cols = 32
    val ringBuffer = remember { Array(rows) { FloatArray(cols) } }
    var headRow by remember { mutableLongStateOf(0L) }
    var tick by remember { mutableLongStateOf(0L) }

    LaunchedEffect(telemetryFlow, frozen) {
        if (frozen) return@LaunchedEffect
        telemetryFlow.collect { tel ->
            val bands = tel.spectrumBands
            val target = ringBuffer[(headRow % rows).toInt()]
            for (c in 0 until cols) {
                val raw = if (c < bands.size && bands[c].isFinite()) bands[c] else 0f
                target[c] = raw.coerceIn(0f, 1f)
            }
            headRow++
            tick = headRow
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .testTag("crt_waterfall_canvas")
    ) {
        // Read tick so Compose redraws only when a new spectrum slice arrives
        val currentHead = tick
        drawRect(color = VoidBlack)
        val cellW = size.width / cols.toFloat()
        val cellH = size.height / rows.toFloat()

        for (r in 0 until rows) {
            val bufIdx = (((currentHead - 1L - r) % rows) + rows) % rows
            val slice = ringBuffer[bufIdx.toInt()]
            val y = r * cellH
            for (c in 0 until cols) {
                val v = slice[c]
                if (v < 0.03f) continue
                val color = if (NeoThemeState.isIdroidMode) {
                    when {
                        v < 0.34f -> lerp(VoidBlack, SteelBorderBright, v / 0.34f)
                        v < 0.72f -> lerp(SteelBorderBright, CyberYellow, (v - 0.34f) / 0.38f)
                        v < 0.90f -> lerp(CyberYellow, NeonCyan, (v - 0.72f) / 0.18f)
                        else -> lerp(NeonCyan, KatanaCrimson, ((v - 0.90f) / 0.10f).coerceIn(0f, 1f))
                    }
                } else {
                    when {
                        v < 0.35f -> lerp(VoidBlack, accentColor, v / 0.35f)
                        v < 0.72f -> lerp(accentColor, CyberYellow, (v - 0.35f) / 0.37f)
                        else -> lerp(CyberYellow, KatanaCrimson, ((v - 0.72f) / 0.28f).coerceIn(0f, 1f))
                    }
                }
                drawRect(
                    color = color,
                    topLeft = Offset(c * cellW, y),
                    size = Size((cellW - 1f).coerceAtLeast(1f), (cellH - 0.6f).coerceAtLeast(1f))
                )
            }
        }
    }
}
