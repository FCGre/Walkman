package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.util.LruCache
import android.widget.RemoteViews
import androidx.core.content.edit
import androidx.media3.common.Player
import com.example.MainActivity
import com.example.R
import com.example.audio.AudioEngineBus
import com.example.audio.CyberPlaybackService
import java.io.File

/**
 * Expanded 4x2 Walkman Home Screen Widget with large Cover Art, Codec telemetry,
 * live active Lyric line, Shuffle / Prev / Play-Pause / Next / Repeat / Favorite controls.
 */
class WalkmanExpandedWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val prefs = context.getSharedPreferences(WIDGET_PREFS, Context.MODE_PRIVATE)
        val title = prefs.getString(KEY_TITLE, "WALKMAN") ?: "WALKMAN"
        val artist = prefs.getString(KEY_ARTIST, "TAP DECK TO LOAD") ?: "TAP DECK TO LOAD"
        val spec = prefs.getString(KEY_SPEC, "FLOAT32 DSP") ?: "FLOAT32 DSP"
        val lyric = prefs.getString(KEY_LYRIC, "") ?: ""
        val artworkUri = prefs.getString(KEY_ARTWORK_URI, null)
        val isPlaying = prefs.getBoolean(KEY_PLAYING, false)
        val isFavorite = prefs.getBoolean(KEY_FAVORITE, false)
        val shuffleEnabled = prefs.getBoolean(KEY_SHUFFLE, false)
        val repeatMode = prefs.getInt(KEY_REPEAT, Player.REPEAT_MODE_OFF)
        val isRawBypass = prefs.getBoolean(KEY_RAW_BYPASS, false)

        for (appWidgetId in appWidgetIds) {
            appWidgetManager.updateAppWidget(
                appWidgetId,
                buildRemoteViews(
                    context = context,
                    title = title,
                    artist = artist,
                    spec = spec,
                    lyricLine = lyric,
                    artworkUri = artworkUri,
                    isPlaying = isPlaying,
                    isFavorite = isFavorite,
                    shuffleEnabled = shuffleEnabled,
                    repeatMode = repeatMode,
                    isRawBypass = isRawBypass
                )
            )
        }
    }

    companion object {
        private const val WIDGET_PREFS = "walkman_expanded_widget_state"
        private const val KEY_TITLE = "title"
        private const val KEY_ARTIST = "artist"
        private const val KEY_SPEC = "spec"
        private const val KEY_LYRIC = "lyric"
        private const val KEY_ARTWORK_URI = "artwork_uri"
        private const val KEY_PLAYING = "is_playing"
        private const val KEY_FAVORITE = "is_favorite"
        private const val KEY_SHUFFLE = "shuffle"
        private const val KEY_REPEAT = "repeat"

        fun updateAllWidgets(
            context: Context,
            title: String,
            artist: String,
            spec: String,
            lyricLine: String,
            artworkUri: String?,
            isPlaying: Boolean,
            isFavorite: Boolean,
            shuffleEnabled: Boolean,
            repeatMode: Int,
            isRawBypass: Boolean = AudioEngineBus.currentConfigSnapshot.pureDirectBypass
        ) {
            try {
                context.getSharedPreferences(WIDGET_PREFS, Context.MODE_PRIVATE).edit {
                    putString(KEY_TITLE, title)
                    putString(KEY_ARTIST, artist)
                    putString(KEY_SPEC, spec)
                    putString(KEY_LYRIC, lyricLine)
                    putString(KEY_ARTWORK_URI, artworkUri)
                    putBoolean(KEY_PLAYING, isPlaying)
                    putBoolean(KEY_FAVORITE, isFavorite)
                    putBoolean(KEY_SHUFFLE, shuffleEnabled)
                    putInt(KEY_REPEAT, repeatMode)
                    putBoolean(KEY_RAW_BYPASS, isRawBypass)
                }

                val manager = AppWidgetManager.getInstance(context)
                val component = ComponentName(context, WalkmanExpandedWidgetProvider::class.java)
                val ids = manager.getAppWidgetIds(component)
                if (ids.isNotEmpty()) {
                    val views = buildRemoteViews(
                        context = context,
                        title = title,
                        artist = artist,
                        spec = spec,
                        lyricLine = lyricLine,
                        artworkUri = artworkUri,
                        isPlaying = isPlaying,
                        isFavorite = isFavorite,
                        shuffleEnabled = shuffleEnabled,
                        repeatMode = repeatMode,
                        isRawBypass = isRawBypass
                    )
                    manager.updateAppWidget(ids, views)
                }
            } catch (_: Throwable) {
            }
        }

        private const val KEY_RAW_BYPASS = "is_raw_bypass"

        private fun buildRemoteViews(
            context: Context,
            title: String,
            artist: String,
            spec: String,
            lyricLine: String,
            artworkUri: String?,
            isPlaying: Boolean,
            isFavorite: Boolean,
            shuffleEnabled: Boolean,
            repeatMode: Int,
            isRawBypass: Boolean = AudioEngineBus.currentConfigSnapshot.pureDirectBypass
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_walkman_expanded)
            views.setTextViewText(R.id.expanded_widget_title, title.uppercase())
            views.setTextViewText(R.id.expanded_widget_artist, artist.uppercase())
            views.setTextViewText(R.id.expanded_widget_spec, spec.uppercase())
            views.setTextViewText(R.id.expanded_widget_signal_badge, if (isRawBypass) "RAW" else "DSP")
            views.setTextColor(
                R.id.expanded_widget_signal_badge,
                if (isRawBypass) 0xFF00E5FF.toInt() else 0xFFFFD600.toInt()
            )
            val lyricDisplay = if (lyricLine.isNotBlank()) "♪ $lyricLine" else "♪ ${spec.uppercase()}"
            views.setTextViewText(R.id.expanded_widget_lyric, lyricDisplay)

            views.setImageViewResource(
                R.id.expanded_widget_btn_play_pause,
                if (isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play
            )
            views.setImageViewResource(
                R.id.expanded_widget_btn_fav,
                if (isFavorite) R.drawable.ic_widget_fav_on else R.drawable.ic_widget_fav_off
            )
            views.setImageViewResource(
                R.id.expanded_widget_btn_shuffle,
                if (shuffleEnabled) R.drawable.ic_walkman_notif_shuffle_on else R.drawable.ic_walkman_notif_shuffle_off
            )
            views.setImageViewResource(
                R.id.expanded_widget_btn_repeat,
                when (repeatMode) {
                    Player.REPEAT_MODE_ONE -> R.drawable.ic_walkman_notif_repeat_one
                    Player.REPEAT_MODE_ALL -> R.drawable.ic_walkman_notif_repeat_all
                    else -> R.drawable.ic_walkman_notif_repeat_off
                }
            )

            val bitmap = decodeWidgetArt(context, artworkUri)
            if (bitmap != null) {
                views.setImageViewBitmap(R.id.expanded_widget_art, bitmap)
            } else {
                views.setImageViewResource(R.id.expanded_widget_art, R.drawable.img_walkman_cover_thumb)
            }

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val openPending = PendingIntent.getActivity(
                context,
                300,
                launchIntent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            views.setOnClickPendingIntent(R.id.expanded_widget_root, openPending)
            views.setOnClickPendingIntent(
                R.id.expanded_widget_btn_shuffle,
                serviceActionPendingIntent(context, CyberPlaybackService.ACTION_WIDGET_SHUFFLE, 305)
            )
            views.setOnClickPendingIntent(
                R.id.expanded_widget_btn_prev,
                serviceActionPendingIntent(context, CyberPlaybackService.ACTION_WIDGET_PREV, 301)
            )
            views.setOnClickPendingIntent(
                R.id.expanded_widget_btn_play_pause,
                serviceActionPendingIntent(context, CyberPlaybackService.ACTION_WIDGET_PLAY_PAUSE, 302)
            )
            views.setOnClickPendingIntent(
                R.id.expanded_widget_btn_next,
                serviceActionPendingIntent(context, CyberPlaybackService.ACTION_WIDGET_NEXT, 303)
            )
            views.setOnClickPendingIntent(
                R.id.expanded_widget_btn_repeat,
                serviceActionPendingIntent(context, CyberPlaybackService.ACTION_WIDGET_REPEAT, 306)
            )
            views.setOnClickPendingIntent(
                R.id.expanded_widget_btn_fav,
                serviceActionPendingIntent(context, CyberPlaybackService.ACTION_WIDGET_FAVORITE, 304)
            )
            return views
        }

        private val artworkCache = object : LruCache<String, Bitmap>(6) {
            override fun sizeOf(key: String, value: Bitmap): Int = 1
        }

        private fun decodeWidgetArt(context: Context, uriString: String?): Bitmap? {
            if (uriString.isNullOrBlank()) return null
            artworkCache.get(uriString)?.takeIf { !it.isRecycled }?.let { return it }
            return runCatching {
                val uri = Uri.parse(uriString)
                val optsBounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                openUriStream(context, uri)?.use { BitmapFactory.decodeStream(it, null, optsBounds) }
                val rawW = optsBounds.outWidth
                val rawH = optsBounds.outHeight
                if (rawW <= 0 || rawH <= 0) return null

                var sample = 1
                while ((rawW / sample) > 256 && (rawH / sample) > 256) {
                    sample *= 2
                }
                val optsDecode = BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.RGB_565
                }
                val decoded = openUriStream(context, uri)?.use {
                    BitmapFactory.decodeStream(it, null, optsDecode)
                } ?: return null
                val finalBmp = if (decoded.width > 224 || decoded.height > 224) {
                    Bitmap.createScaledBitmap(decoded, 192, 192, true).also {
                        if (it != decoded) decoded.recycle()
                    }
                } else {
                    decoded
                }
                artworkCache.put(uriString, finalBmp)
                finalBmp
            }.getOrNull()
        }

        private fun openUriStream(context: Context, uri: Uri) = when (uri.scheme?.lowercase()) {
            "file" -> uri.path?.let { File(it) }?.takeIf { it.exists() }?.inputStream()
            "content" -> context.contentResolver.openInputStream(uri)
            else -> null
        }

        private fun serviceActionPendingIntent(
            context: Context,
            action: String,
            requestCode: Int
        ): PendingIntent {
            val intent = Intent(context, CyberPlaybackService::class.java).apply {
                this.action = action
            }
            val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                PendingIntent.getForegroundService(context, requestCode, intent, flags)
            } else {
                PendingIntent.getService(context, requestCode, intent, flags)
            }
        }
    }
}
