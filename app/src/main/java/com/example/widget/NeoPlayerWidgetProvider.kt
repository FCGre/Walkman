package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.RemoteViews
import androidx.core.content.edit
import com.example.MainActivity
import com.example.R
import com.example.audio.CyberPlaybackService

/**
 * Mechanical Cassette Android Home Screen Widget for Walkman.
 * Displays active track metadata, codec/sample-rate spec, and wired Prev / Play-Pause / Next controls.
 */
class NeoPlayerWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val prefs = context.getSharedPreferences(WIDGET_PREFS, Context.MODE_PRIVATE)
        val title = prefs.getString(KEY_TITLE, "WALKMAN") ?: "WALKMAN"
        val artist = prefs.getString(KEY_ARTIST, "TAP DECK TO LOAD") ?: "TAP DECK TO LOAD"
        val spec = prefs.getString(KEY_SPEC, "FLOAT32 DSP") ?: "FLOAT32 DSP"
        val isPlaying = prefs.getBoolean(KEY_PLAYING, false)

        for (appWidgetId in appWidgetIds) {
            appWidgetManager.updateAppWidget(
                appWidgetId,
                buildRemoteViews(context, title, artist, spec, isPlaying)
            )
        }
    }

    companion object {
        private const val WIDGET_PREFS = "neo_player_widget_state"
        private const val KEY_TITLE = "title"
        private const val KEY_ARTIST = "artist"
        private const val KEY_SPEC = "spec"
        private const val KEY_PLAYING = "is_playing"

        fun updateAllWidgets(
            context: Context,
            title: String,
            artist: String,
            spec: String,
            isPlaying: Boolean
        ) {
            try {
                context.getSharedPreferences(WIDGET_PREFS, Context.MODE_PRIVATE).edit {
                    putString(KEY_TITLE, title)
                    putString(KEY_ARTIST, artist)
                    putString(KEY_SPEC, spec)
                    putBoolean(KEY_PLAYING, isPlaying)
                }

                val manager = AppWidgetManager.getInstance(context)
                val component = ComponentName(context, NeoPlayerWidgetProvider::class.java)
                val ids = manager.getAppWidgetIds(component)
                if (ids.isNotEmpty()) {
                    val views = buildRemoteViews(context, title, artist, spec, isPlaying)
                    manager.updateAppWidget(ids, views)
                }
            } catch (_: Throwable) {
            }
        }

        private fun buildRemoteViews(
            context: Context,
            title: String,
            artist: String,
            spec: String,
            isPlaying: Boolean
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_neo_player)
            views.setTextViewText(R.id.widget_track_title, title.uppercase())
            views.setTextViewText(R.id.widget_track_artist, artist.uppercase())
            views.setTextViewText(R.id.widget_codec_spec, spec.uppercase())
            views.setImageViewResource(
                R.id.widget_btn_play_pause,
                if (isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play
            )

            // Tap cassette shell -> open Neo Player
            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val openPending = PendingIntent.getActivity(
                context,
                100,
                launchIntent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            views.setOnClickPendingIntent(R.id.widget_root, openPending)

            views.setOnClickPendingIntent(
                R.id.widget_btn_prev,
                serviceActionPendingIntent(context, CyberPlaybackService.ACTION_WIDGET_PREV, 101)
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_play_pause,
                serviceActionPendingIntent(context, CyberPlaybackService.ACTION_WIDGET_PLAY_PAUSE, 102)
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_next,
                serviceActionPendingIntent(context, CyberPlaybackService.ACTION_WIDGET_NEXT, 103)
            )
            return views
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
