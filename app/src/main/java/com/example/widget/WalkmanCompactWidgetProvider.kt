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
import com.example.MainActivity
import com.example.R
import com.example.audio.CyberPlaybackService
import java.io.File

/**
 * Compact 4x1 Walkman Home Screen Widget with Album Cover Art, Favorite toggle,
 * and Prev / Play-Pause / Next transport controls.
 */
class WalkmanCompactWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val prefs = context.getSharedPreferences(WIDGET_PREFS, Context.MODE_PRIVATE)
        val title = prefs.getString(KEY_TITLE, "WALKMAN") ?: "WALKMAN"
        val artist = prefs.getString(KEY_ARTIST, "TAP DECK TO LOAD") ?: "TAP DECK TO LOAD"
        val artworkUri = prefs.getString(KEY_ARTWORK_URI, null)
        val isPlaying = prefs.getBoolean(KEY_PLAYING, false)
        val isFavorite = prefs.getBoolean(KEY_FAVORITE, false)

        for (appWidgetId in appWidgetIds) {
            appWidgetManager.updateAppWidget(
                appWidgetId,
                buildRemoteViews(context, title, artist, artworkUri, isPlaying, isFavorite)
            )
        }
    }

    companion object {
        private const val WIDGET_PREFS = "walkman_compact_widget_state"
        private const val KEY_TITLE = "title"
        private const val KEY_ARTIST = "artist"
        private const val KEY_ARTWORK_URI = "artwork_uri"
        private const val KEY_PLAYING = "is_playing"
        private const val KEY_FAVORITE = "is_favorite"

        fun updateAllWidgets(
            context: Context,
            title: String,
            artist: String,
            artworkUri: String?,
            isPlaying: Boolean,
            isFavorite: Boolean
        ) {
            try {
                context.getSharedPreferences(WIDGET_PREFS, Context.MODE_PRIVATE).edit {
                    putString(KEY_TITLE, title)
                    putString(KEY_ARTIST, artist)
                    putString(KEY_ARTWORK_URI, artworkUri)
                    putBoolean(KEY_PLAYING, isPlaying)
                    putBoolean(KEY_FAVORITE, isFavorite)
                }

                val manager = AppWidgetManager.getInstance(context)
                val component = ComponentName(context, WalkmanCompactWidgetProvider::class.java)
                val ids = manager.getAppWidgetIds(component)
                if (ids.isNotEmpty()) {
                    val views = buildRemoteViews(context, title, artist, artworkUri, isPlaying, isFavorite)
                    manager.updateAppWidget(ids, views)
                }
            } catch (_: Throwable) {
            }
        }

        private fun buildRemoteViews(
            context: Context,
            title: String,
            artist: String,
            artworkUri: String?,
            isPlaying: Boolean,
            isFavorite: Boolean
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_walkman_compact)
            views.setTextViewText(R.id.compact_widget_title, title.uppercase())
            views.setTextViewText(R.id.compact_widget_artist, artist.uppercase())
            views.setImageViewResource(
                R.id.compact_widget_btn_play_pause,
                if (isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play
            )
            views.setImageViewResource(
                R.id.compact_widget_btn_fav,
                if (isFavorite) R.drawable.ic_widget_fav_on else R.drawable.ic_widget_fav_off
            )

            val bitmap = decodeWidgetThumb(context, artworkUri)
            if (bitmap != null) {
                views.setImageViewBitmap(R.id.compact_widget_art, bitmap)
            } else {
                views.setImageViewResource(R.id.compact_widget_art, R.drawable.img_walkman_cover_thumb)
            }

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val openPending = PendingIntent.getActivity(
                context,
                200,
                launchIntent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            views.setOnClickPendingIntent(R.id.compact_widget_root, openPending)
            views.setOnClickPendingIntent(
                R.id.compact_widget_btn_fav,
                serviceActionPendingIntent(context, CyberPlaybackService.ACTION_WIDGET_FAVORITE, 204)
            )
            views.setOnClickPendingIntent(
                R.id.compact_widget_btn_prev,
                serviceActionPendingIntent(context, CyberPlaybackService.ACTION_WIDGET_PREV, 201)
            )
            views.setOnClickPendingIntent(
                R.id.compact_widget_btn_play_pause,
                serviceActionPendingIntent(context, CyberPlaybackService.ACTION_WIDGET_PLAY_PAUSE, 202)
            )
            views.setOnClickPendingIntent(
                R.id.compact_widget_btn_next,
                serviceActionPendingIntent(context, CyberPlaybackService.ACTION_WIDGET_NEXT, 203)
            )
            return views
        }

        private val artworkCache = object : LruCache<String, Bitmap>(6) {
            override fun sizeOf(key: String, value: Bitmap): Int = 1
        }

        private fun decodeWidgetThumb(context: Context, uriString: String?): Bitmap? {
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
                while ((rawW / sample) > 192 && (rawH / sample) > 192) {
                    sample *= 2
                }
                val optsDecode = BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.RGB_565
                }
                val decoded = openUriStream(context, uri)?.use {
                    BitmapFactory.decodeStream(it, null, optsDecode)
                } ?: return null
                val finalBmp = if (decoded.width > 144 || decoded.height > 144) {
                    Bitmap.createScaledBitmap(decoded, 128, 128, true).also {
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
