package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import com.example.R
import com.example.audio.EqResponseCurveMath
import com.example.model.AudioTrack
import com.example.model.DspConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

/**
 * Generates a high-resolution 1080x1350 themed "Now Playing" Poster Card PNG via Android Canvas
 * featuring large album artwork, RTL-safe track metadata, codec telemetry, live 20Hz–20kHz
 * EQ + AutoEQ response curve, and shares it via [FileProvider] with zero storage permissions.
 */
object NowPlayingCardRenderer {

    private const val CARD_WIDTH = 1080
    private const val CARD_HEIGHT = 1350

    data class PosterPalette(
        val bg: Color,
        val panel: Color,
        val primary: Color,
        val secondary: Color,
        val text: Color,
        val muted: Color,
        val border: Color,
        val idroidStyle: Boolean = false
    )

    suspend fun renderAndSharePoster(
        context: Context,
        track: AudioTrack,
        dspConfig: DspConfig,
        momentaryLufs: Float,
        palette: PosterPalette
    ): Boolean {
        val pngFile = withContext(Dispatchers.IO) {
            try {
                val bitmap = renderBitmap(context, track, dspConfig, momentaryLufs, palette)
                val outDir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
                val outFile = File(outDir, "walkman_now_playing.png")
                FileOutputStream(outFile).use { fos ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 96, fos)
                }
                bitmap.recycle()
                outFile
            } catch (_: Exception) {
                null
            }
        } ?: return false

        return try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                pngFile
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, "${track.title} — ${track.artist}")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(shareIntent, "Share Now Playing Poster").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }

    internal fun renderBitmap(
        context: Context,
        track: AudioTrack,
        dspConfig: DspConfig,
        momentaryLufs: Float,
        palette: PosterPalette
    ): Bitmap {
        val bmp = Bitmap.createBitmap(CARD_WIDTH, CARD_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val bgArgb = palette.bg.toArgb()
        val panelArgb = palette.panel.toArgb()
        val primaryArgb = palette.primary.toArgb()
        val secondaryArgb = palette.secondary.toArgb()
        val textArgb = palette.text.toArgb()
        val mutedArgb = palette.muted.toArgb()
        val borderArgb = palette.border.toArgb()

        // 1. Atmospheric gradient backdrop + subtle CRT grid
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, CARD_WIDTH.toFloat(), CARD_HEIGHT.toFloat(),
                intArrayOf(bgArgb, panelArgb, bgArgb),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, CARD_WIDTH.toFloat(), CARD_HEIGHT.toFloat(), bgPaint)

        val gridPaint = Paint().apply {
            color = borderArgb
            alpha = 32
            strokeWidth = 1.5f
        }
        var gx = 60f
        while (gx < CARD_WIDTH) {
            canvas.drawLine(gx, 0f, gx, CARD_HEIGHT.toFloat(), gridPaint)
            gx += 60f
        }
        var gy = 60f
        while (gy < CARD_HEIGHT) {
            canvas.drawLine(0f, gy, CARD_WIDTH.toFloat(), gy, gridPaint)
            gy += 60f
        }

        // 2. Chamfered outer chassis panel
        val framePath = chamferedRectPath(52f, 52f, CARD_WIDTH - 52f, CARD_HEIGHT - 52f, 40f)
        canvas.drawPath(
            framePath,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = panelArgb
                alpha = 236
                style = Paint.Style.FILL
            }
        )
        canvas.drawPath(
            framePath,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = primaryArgb
                alpha = 195
                style = Paint.Style.STROKE
                strokeWidth = 3.5f
            }
        )

        if (palette.idroidStyle) {
            drawCornerReticles(canvas, 34f, 34f, CARD_WIDTH - 34f, CARD_HEIGHT - 34f, 44f, primaryArgb, secondaryArgb, 5f)
        }

        // Header strip
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryArgb
            textSize = 26f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            letterSpacing = 0.14f
        }
        val headerTitle = if (palette.idroidStyle) "iDROID // AUDIO LOG" else "WALKMAN // NOW PLAYING"
        canvas.drawText(headerTitle, 98f, 122f, headerPaint)

        val dspModeLabel = if (dspConfig.pureDirectBypass) "PURE DIRECT" else "CUSTOM DSP"
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (dspConfig.pureDirectBypass) secondaryArgb else primaryArgb
            textSize = 22f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(dspModeLabel, CARD_WIDTH - 98f, 122f, badgePaint)

        val divPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryArgb
            alpha = 115
            strokeWidth = 2.5f
        }
        canvas.drawLine(98f, 146f, CARD_WIDTH - 98f, 146f, divPaint)

        // 3. Large centered chamfered album artwork
        val artSize = 560f
        val artLeft = (CARD_WIDTH - artSize) / 2f
        val artTop = 186f
        val artRect = RectF(artLeft, artTop, artLeft + artSize, artTop + artSize)
        val artClipPath = chamferedRectPath(artRect.left, artRect.top, artRect.right, artRect.bottom, 30f)

        val coverBmp = loadCoverBitmap(context, track.artworkUri)
        canvas.save()
        canvas.clipPath(artClipPath)
        if (coverBmp != null) {
            canvas.drawBitmap(
                coverBmp,
                centerCropRect(coverBmp.width, coverBmp.height),
                artRect,
                Paint(Paint.FILTER_BITMAP_FLAG)
            )
            coverBmp.recycle()
        } else {
            canvas.drawRect(artRect, Paint().apply { color = bgArgb })
        }
        canvas.restore()

        canvas.drawPath(
            artClipPath,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = primaryArgb
                style = Paint.Style.STROKE
                strokeWidth = 4f
            }
        )
        if (palette.idroidStyle) {
            drawCornerReticles(
                canvas,
                artRect.left - 14f, artRect.top - 14f,
                artRect.right + 14f, artRect.bottom + 14f,
                32f, primaryArgb, secondaryArgb, 4f
            )
        }

        // 4. Track Title, Artist & Album (StaticLayout handles RTL/Persian cleanly)
        val textWidth = CARD_WIDTH - 196
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textArgb
            textSize = 52f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val titleText = track.title.ifBlank { "UNTITLED" }
        val titleLayout = StaticLayout.Builder.obtain(
            titleText, 0, titleText.length, titlePaint, textWidth
        ).setAlignment(Layout.Alignment.ALIGN_CENTER).setMaxLines(2).build()

        canvas.save()
        canvas.translate(98f, 782f)
        titleLayout.draw(canvas)
        canvas.restore()

        val afterTitleY = 782f + titleLayout.height + 16f
        val artistPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = secondaryArgb
            textSize = 32f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val artistText = track.artist.ifBlank { "UNKNOWN ARTIST" }
        val artistLayout = StaticLayout.Builder.obtain(
            artistText, 0, artistText.length, artistPaint, textWidth
        ).setAlignment(Layout.Alignment.ALIGN_CENTER).setMaxLines(1).build()
        canvas.save()
        canvas.translate(98f, afterTitleY)
        artistLayout.draw(canvas)
        canvas.restore()

        val afterArtistY = afterTitleY + artistLayout.height + 8f
        val albumPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedArgb
            textSize = 24f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }
        val albumText = track.album.ifBlank { "INTERNAL ARCHIVE" }.take(46)
        val albumLayout = StaticLayout.Builder.obtain(
            albumText, 0, albumText.length, albumPaint, textWidth
        ).setAlignment(Layout.Alignment.ALIGN_CENTER).setMaxLines(1).build()
        canvas.save()
        canvas.translate(98f, afterArtistY)
        albumLayout.draw(canvas)
        canvas.restore()

        // 5. Codec Telemetry Pills
        val pillY = 982f
        val rateKhz = String.format(Locale.US, "%.1f kHz", track.sampleRateHz / 1000f)
        val bitLabel = if (track.bitDepth > 0) "${track.bitDepth}-BIT" else "${track.bitrateKbps} kbps"
        val speedLabel = String.format(Locale.US, "SPD %.2fx", dspConfig.playbackSpeed)
        val lufsLabel = String.format(Locale.US, "%.1f LUFS", momentaryLufs)
        val pills = listOf(track.formatLabel, rateKhz, bitLabel, speedLabel, lufsLabel)

        val pillTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textArgb
            textSize = 20f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val pillWidths = pills.map { (pillTextPaint.measureText(it) + 34f).coerceAtLeast(110f) }
        val pillGap = 14f
        val totalPillsW = pillWidths.sum() + pillGap * (pills.size - 1)
        var px = (CARD_WIDTH - totalPillsW) / 2f
        pills.forEachIndexed { idx, label ->
            val pw = pillWidths[idx]
            val rect = RectF(px, pillY, px + pw, pillY + 46f)
            val pPath = chamferedRectPath(rect.left, rect.top, rect.right, rect.bottom, 10f)
            canvas.drawPath(
                pPath,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = bgArgb
                    alpha = 215
                }
            )
            canvas.drawPath(
                pPath,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (idx == 0) primaryArgb else borderArgb
                    style = Paint.Style.STROKE
                    strokeWidth = 2f
                }
            )
            canvas.drawText(label, rect.centerX(), rect.centerY() + 7f, pillTextPaint)
            px += pw + pillGap
        }

        // 6. Miniature 20Hz–20kHz EQ + AutoEQ Response Curve Box
        val eqLeft = 98f
        val eqRight = CARD_WIDTH - 98f
        val eqTop = 1058f
        val eqBottom = 1196f
        val eqPathBox = chamferedRectPath(eqLeft, eqTop, eqRight, eqBottom, 16f)
        canvas.drawPath(
            eqPathBox,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = bgArgb
                alpha = 225
            }
        )
        canvas.drawPath(
            eqPathBox,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = borderArgb
                style = Paint.Style.STROKE
                strokeWidth = 2f
            }
        )
        // Zero-dB center line
        val eqMidY = (eqTop + eqBottom) / 2f
        canvas.drawLine(
            eqLeft + 18f, eqMidY, eqRight - 18f, eqMidY,
            Paint().apply {
                color = mutedArgb
                alpha = 90
                strokeWidth = 1.5f
            }
        )

        val eqCurve = Path()
        val samples = 72
        val eqSpanW = (eqRight - eqLeft) - 36f
        val eqMaxHalfH = (eqBottom - eqTop) * 0.40f
        for (i in 0..samples) {
            val normX = i.toFloat() / samples.toFloat()
            val freq = EqResponseCurveMath.normToFreqHz(normX)
            val db = if (dspConfig.pureDirectBypass) {
                0f
            } else {
                EqResponseCurveMath.evaluateCombinedDb(
                    freqHz = freq,
                    bandGainsDb = dspConfig.bandGainsDb,
                    eqEnabled = dspConfig.eqEnabled,
                    parametricBands = dspConfig.parametricBands,
                    parametricEnabled = dspConfig.parametricEnabled
                )
            }
            val cx = eqLeft + 18f + normX * eqSpanW
            val cy = eqMidY - (db / 14f).coerceIn(-1f, 1f) * eqMaxHalfH
            if (i == 0) eqCurve.moveTo(cx, cy) else eqCurve.lineTo(cx, cy)
        }
        canvas.drawPath(
            eqCurve,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (dspConfig.pureDirectBypass) secondaryArgb else primaryArgb
                style = Paint.Style.STROKE
                strokeWidth = 4f
                strokeJoin = Paint.Join.ROUND
            }
        )
        val eqLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedArgb
            textSize = 18f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText("EQ 20HZ — 20KHZ", eqLeft + 20f, eqTop + 26f, eqLabelPaint)

        // 7. Footer stamp
        canvas.drawLine(98f, 1226f, CARD_WIDTH - 98f, 1226f, divPaint)
        val footerLeft = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryArgb
            textSize = 24f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            letterSpacing = 0.12f
        }
        canvas.drawText(
            if (palette.idroidStyle) "MOTHER BASE // iDROID OS" else "WALKMAN AUDIO ENGINE",
            98f, 1272f, footerLeft
        )

        val footerRight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedArgb
            textSize = 20f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(
            if (palette.idroidStyle) "TAPE LOG // 32-BIT FLOAT DSP" else "32-BIT FLOAT DSP // HI-RES TAPE",
            CARD_WIDTH - 98f, 1272f, footerRight
        )

        return bmp
    }

    private fun loadCoverBitmap(context: Context, artworkUri: String?): Bitmap? {
        if (!artworkUri.isNullOrBlank()) {
            val loaded = try {
                val uri = Uri.parse(artworkUri)
                if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
                    BitmapFactory.decodeFile(uri.path)
                } else {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream)
                    }
                }
            } catch (_: Exception) {
                null
            }
            if (loaded != null) return loaded
        }
        return try {
            BitmapFactory.decodeResource(context.resources, R.drawable.img_walkman_cover_hd)
        } catch (_: Exception) {
            null
        }
    }

    private fun centerCropRect(width: Int, height: Int): Rect {
        val side = minOf(width, height)
        val left = (width - side) / 2
        val top = (height - side) / 2
        return Rect(left, top, left + side, top + side)
    }

    private fun chamferedRectPath(left: Float, top: Float, right: Float, bottom: Float, cut: Float): Path {
        return Path().apply {
            moveTo(left, top)
            lineTo(right - cut, top)
            lineTo(right, top + cut)
            lineTo(right, bottom)
            lineTo(left + cut, bottom)
            lineTo(left, bottom - cut)
            close()
        }
    }

    private fun drawCornerReticles(
        canvas: Canvas,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        length: Float,
        tlColor: Int,
        brColor: Int,
        strokeWidth: Float
    ) {
        val p1 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = tlColor
            style = Paint.Style.STROKE
            this.strokeWidth = strokeWidth
        }
        val p2 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = brColor
            style = Paint.Style.STROKE
            this.strokeWidth = strokeWidth
        }
        canvas.drawLine(left, top, left + length, top, p1)
        canvas.drawLine(left, top, left, top + length, p1)
        canvas.drawLine(right - length, top, right, top, p1)
        canvas.drawLine(right, top, right, top + length, p1)
        canvas.drawLine(left, bottom - length, left, bottom, p2)
        canvas.drawLine(left, bottom, left + length, bottom, p2)
        canvas.drawLine(right - length, bottom, right, bottom, p2)
        canvas.drawLine(right, bottom - length, right, bottom, p2)
    }
}
