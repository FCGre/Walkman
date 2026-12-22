package com.example.audio

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.annotation.RequiresApi
import com.example.MainActivity
import com.example.R

/**
 * Android Quick Settings Tile (Notification Shade) for one-tap Walkman Play/Pause.
 * Displays the active track title in subtitle on Android 10+ and launches MainActivity
 * if no track is loaded yet. Zero special permissions required (standard BIND_QUICK_SETTINGS_TILE).
 */
@RequiresApi(Build.VERSION_CODES.N)
class WalkmanQuickTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        syncTileVisualState()
    }

    override fun onClick() {
        super.onClick()
        val hasTrack = !AudioEngineBus.lastWidgetTrackId.isNullOrBlank() ||
            AudioEngineBus.lastWidgetTitle != "WALKMAN"
        if (!hasTrack && !AudioEngineBus.lastWidgetIsPlaying) {
            val launchIntent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    val pi = android.app.PendingIntent.getActivity(
                        this,
                        409,
                        launchIntent,
                        android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT
                    )
                    startActivityAndCollapse(pi)
                } else {
                    @Suppress("DEPRECATION")
                    startActivityAndCollapse(launchIntent)
                }
            } catch (_: Throwable) {
            }
            return
        }

        val toggleIntent = Intent(this, CyberPlaybackService::class.java).apply {
            action = CyberPlaybackService.ACTION_WIDGET_PLAY_PAUSE
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(toggleIntent)
            } else {
                startService(toggleIntent)
            }
        } catch (_: Throwable) {
        }
        syncTileVisualState(optimisticPlaying = !AudioEngineBus.lastWidgetIsPlaying)
    }

    private fun syncTileVisualState(optimisticPlaying: Boolean? = null) {
        val tile = qsTile ?: return
        val isPlaying = optimisticPlaying ?: AudioEngineBus.lastWidgetIsPlaying
        val title = AudioEngineBus.lastWidgetTitle.takeIf { it.isNotBlank() && it != "WALKMAN" }

        tile.state = if (isPlaying) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = getString(R.string.quick_tile_label)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = when {
                isPlaying && title != null -> title
                title != null -> "Paused · $title"
                else -> "Tap to open"
            }
        }
        tile.icon = Icon.createWithResource(
            this,
            if (isPlaying) R.drawable.ic_walkman_notif_pause else R.drawable.ic_walkman_notif_play
        )
        try { tile.updateTile() } catch (_: Throwable) {}
    }

    companion object {
        fun requestTileUpdate(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                try {
                    requestListeningState(
                        context.applicationContext,
                        ComponentName(context.applicationContext, WalkmanQuickTileService::class.java)
                    )
                } catch (_: Throwable) {
                }
            }
        }
    }
}
