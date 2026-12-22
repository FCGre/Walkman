package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.audio.AudioEngineBus
import com.example.ui.theme.CyberYellow
import com.example.ui.theme.DimSteel
import com.example.ui.theme.KatanaCrimson
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.PanelElevated
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.VoidBlack
import java.util.Locale

/**
 * Compact real-time stereo L/R Phase Correlation Meter (-1.0 .. +1.0).
 * Reads directly from [AudioEngineBus.phaseCorrelation] so only this small widget recomposes.
 */
@Composable
fun PhaseCorrelationMeter(
    modifier: Modifier = Modifier,
    overrideCorrelation: Float? = null
) {
    val liveCorr by AudioEngineBus.phaseCorrelation.collectAsStateWithLifecycle()
    val corr = (overrideCorrelation ?: liveCorr).coerceIn(-1f, 1f)
    val accent = when {
        corr < -0.15f -> KatanaCrimson
        corr < 0.2f -> CyberYellow
        else -> SignalGreen
    }
    val statusRes = when {
        corr < -0.15f -> R.string.dsp_phase_out
        corr < 0.2f -> R.string.dsp_phase_wide
        else -> R.string.dsp_phase_ok
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(CutCornerShape(6.dp))
            .background(PanelElevated)
            .border(1.dp, SteelBorder, CutCornerShape(6.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp)
            .testTag("phase_correlation_meter"),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.dsp_phase_title),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                color = NeonCyan
            )
            Text(
                text = "${String.format(Locale.US, "%+.2f", corr)} · ${stringResource(statusRes)}",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                color = accent,
                modifier = Modifier.testTag("phase_correlation_value")
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(CutCornerShape(2.dp))
                .background(VoidBlack)
        ) {
            val mid = size.width * 0.5f
            // Subtle danger zone shading on negative side
            drawRect(
                color = KatanaCrimson.copy(alpha = 0.16f),
                topLeft = Offset.Zero,
                size = Size(mid, size.height)
            )
            // Positive zone shading
            drawRect(
                color = SignalGreen.copy(alpha = 0.10f),
                topLeft = Offset(mid, 0f),
                size = Size(mid, size.height)
            )
            // Active correlation bar from center
            val barWidth = (kotlin.math.abs(corr) * mid).coerceAtLeast(2f)
            val startX = if (corr >= 0f) mid else mid - barWidth
            drawRect(
                color = accent,
                topLeft = Offset(startX, 1f),
                size = Size(barWidth, (size.height - 2f).coerceAtLeast(1f))
            )
            // Center tick (0.0)
            drawRect(
                color = MutedSteel,
                topLeft = Offset(mid - 1f, 0f),
                size = Size(2f, size.height)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("-1", style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp), color = KatanaCrimson.copy(alpha = 0.8f))
            Text("0", style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp), color = DimSteel)
            Text("+1", style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp), color = SignalGreen.copy(alpha = 0.8f))
        }
    }
}
