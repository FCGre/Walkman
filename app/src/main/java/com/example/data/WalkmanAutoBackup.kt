package com.example.data

import android.content.Context
import com.example.util.ServiceLifecycleLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Automatic rotating JSON backup manager storing up to [MAX_SNAPSHOTS] snapshots in app-private
 * storage (`filesDir/auto_backups/`) before sensitive operations such as batch deletion or reset.
 */
object WalkmanAutoBackup {
    private const val BACKUP_DIR_NAME = "auto_backups"
    const val MAX_SNAPSHOTS = 5

    fun snapshotDir(context: Context): File =
        File(context.filesDir, BACKUP_DIR_NAME).apply { mkdirs() }

    suspend fun saveSnapshot(
        context: Context,
        payload: WalkmanBackupPayload,
        reason: String
    ): File? = withContext(Dispatchers.IO) {
        try {
            val dir = snapshotDir(context)
            val safeReason = reason.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "auto" }
            val ts = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date(System.currentTimeMillis()))
            val outFile = File(dir, "walkman_${ts}_${safeReason}.json")
            outFile.writeText(WalkmanBackupManager.serialize(payload), Charsets.UTF_8)
            pruneOldSnapshots(dir)
            ServiceLifecycleLog.record("AUTO_BACKUP", "${outFile.name} (${outFile.length()}B)")
            outFile
        } catch (_: Throwable) {
            null
        }
    }

    fun listSnapshots(context: Context): List<File> {
        val dir = snapshotDir(context)
        return dir.listFiles { f -> f.isFile && f.extension.equals("json", ignoreCase = true) }
            ?.sortedByDescending { it.name }
            .orEmpty()
    }

    fun loadPayload(file: File): WalkmanBackupPayload? {
        if (!file.isFile) return null
        return try {
            WalkmanBackupManager.deserialize(file.readText(Charsets.UTF_8))
        } catch (_: Throwable) {
            null
        }
    }

    fun loadLatestPayload(context: Context): WalkmanBackupPayload? {
        val latest = listSnapshots(context).firstOrNull() ?: return null
        return loadPayload(latest)
    }

    internal fun pruneOldSnapshots(dir: File, maxKeep: Int = MAX_SNAPSHOTS) {
        val files = dir.listFiles { f -> f.isFile && f.extension.equals("json", ignoreCase = true) }
            ?.sortedByDescending { it.name }
            .orEmpty()
        if (files.size > maxKeep) {
            files.drop(maxKeep).forEach { old ->
                try {
                    old.delete()
                } catch (_: Throwable) {
                }
            }
        }
    }
}
