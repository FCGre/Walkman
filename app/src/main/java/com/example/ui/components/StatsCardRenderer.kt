package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.FileProvider
import com.example.data.ListeningStatsCalculator
import com.example.data.StatsSummary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Renders a 1080×1350 cyberpunk Walkman Listening Telemetry PNG card offscreen
 * and shares it via FileProvider with zero storage permissions.
 */
object StatsCardRenderer {

    private const val CARD_W = 1080
    private const val CARD_H = 1350

    suspend fun renderAndShare(
        context: Context,
        summary: StatsSummary
    ): Boolean {
        val file = withContext(Dispatchers.Default) {
            try {
                val bmp = Bitmap.createBitmap(CARD_W, CARD_H, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bmp)
                drawCard(canvas, summary)

                val outDir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
                val target = File(outDir, "walkman_stats_${summary.range.name.lowercase()}.png")
                FileOutputStream(target).use { out ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 95, out)
                }
                bmp.recycle()
                target
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        } ?: return false

        return try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Walkman Telemetry // ${summary.range.label}")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(
                Intent.createChooser(intent, "Share Stats Card")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            true
        } catch (_: Exception) {
            false
        }
    }

    internal fun drawCard(canvas: Canvas, summary: StatsSummary) {
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, CARD_W.toFloat(), CARD_H.toFloat(),
                intArrayOf(Color.parseColor("#0A0C10"), Color.parseColor("#111722"), Color.parseColor("#08090C")),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, CARD_W.toFloat(), CARD_H.toFloat(), bgPaint)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f
            color = Color.parseColor("#FCEE09")
        }
        canvas.drawRoundRect(RectF(36f, 36f, CARD_W - 36f, CARD_H - 36f), 28f, 28f, borderPaint)

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#00F0FF")
            textSize = 30f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText("WALKMAN // TELEMETRY REPORT (${summary.range.label})", 78f, 118f, labelPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FCEE09")
            textSize = 72f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText("LISTENING LOG", 78f, 206f, titlePaint)

        // KPI Tiles
        val kpiValues = listOf(
            "LISTEN TIME" to ListeningStatsCalculator.formatTotalDuration(summary.totalMs),
            "PLAYS" to summary.totalPlays.toString(),
            "LOSSLESS" to "${summary.losslessPct}%"
        )
        val kpiColors = listOf("#FCEE09", "#00F0FF", "#2EF28A")
        val tileW = 296f
        kpiValues.forEachIndexed { idx, (k, v) ->
            val left = 78f + idx * (tileW + 18f)
            val rect = RectF(left, 250f, left + tileW, 385f)
            val tileBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#181E29") }
            val tileStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2.5f
                color = Color.parseColor(kpiColors[idx])
            }
            canvas.drawRoundRect(rect, 18f, 18f, tileBg)
            canvas.drawRoundRect(rect, 18f, 18f, tileStroke)

            val kPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#8D99AE")
                textSize = 24f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }
            val vPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor(kpiColors[idx])
                textSize = 48f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            canvas.drawText(k, left + 22f, 300f, kPaint)
            canvas.drawText(v, left + 22f, 358f, vPaint)
        }

        // Top Artists
        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#00F0FF")
            textSize = 32f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val rowText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F1F5F9")
            textSize = 34f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val rowMeta = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FCEE09")
            textSize = 26f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }

        var y = 456f
        canvas.drawText("TOP ARTISTS", 78f, y, sectionPaint)
        y += 46f
        summary.topArtists.take(4).forEachIndexed { idx, entry ->
            canvas.drawText("${idx + 1}. ${entry.name.take(26).uppercase()}", 84f, y, rowText)
            canvas.drawText("${entry.playCount}X • ${ListeningStatsCalculator.formatTotalDuration(entry.totalListenedMs)}", 720f, y, rowMeta)
            y += 58f
        }

        // Top Albums
        y += 32f
        canvas.drawText("TOP ALBUMS", 78f, y, sectionPaint)
        y += 46f
        summary.topAlbums.take(4).forEachIndexed { idx, entry ->
            canvas.drawText("${idx + 1}. ${entry.name.take(26).uppercase()}", 84f, y, rowText)
            canvas.drawText("${entry.playCount}X • ${ListeningStatsCalculator.formatTotalDuration(entry.totalListenedMs)}", 720f, y, rowMeta)
            y += 58f
        }

        // Top Tracks
        y += 32f
        canvas.drawText("MOST PLAYED TRACKS", 78f, y, sectionPaint)
        y += 46f
        summary.topTracks.take(4).forEachIndexed { idx, (track, stat) ->
            canvas.drawText("${idx + 1}. ${track.title.take(28).uppercase()}", 84f, y, rowText)
            canvas.drawText("${stat.playCount}X", 920f, y, rowMeta)
            y += 54f
        }

        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 26f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText("WALKMAN AUDIO DECK // v2.0.0", 78f, CARD_H - 72f, footerPaint)
    }
}
