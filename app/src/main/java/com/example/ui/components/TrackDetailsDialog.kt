package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.example.R
import com.example.audio.AudioEngineBus
import com.example.audio.DualCrossfadeEngine
import com.example.model.AudioTrack
import com.example.model.TrackPlayStat
import com.example.ui.theme.BoneWhite
import com.example.ui.theme.ChassisDark
import com.example.ui.theme.CyberYellow
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.PanelElevated
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.VoidBlack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date
import java.util.Locale

data class DetailedTrackSpecs(
    val mimeType: String = "",
    val fileName: String = "",
    val filePath: String = "",
    val fileSizeBytes: Long = 0L,
    val exactSampleRateHz: Int = 0,
    val exactBitrateKbps: Int = 0,
    val exactBitDepth: Int = 0,
    val exactChannels: Int = 0,
    val exactDurationMs: Long = 0L,
    val artDimensions: String = "",
    val writerInfo: String = "",
    val discNumber: String = "",
    val hasEmbeddedArt: Boolean = false,
    val dateAddedSec: Long = 0L
)

private suspend fun inspectDetailedTrackSpecs(
    context: Context,
    track: AudioTrack
): DetailedTrackSpecs = withContext(Dispatchers.IO) {
    val uri = runCatching { Uri.parse(track.uri) }.getOrNull() ?: return@withContext DetailedTrackSpecs()
    var mimeType = ""
    var fileName = ""
    var filePath = ""
    var fileSize = 0L
    var dateAdded = 0L
    var sampleRate = track.sampleRateHz
    var bitrateKbps = track.bitrateKbps
    var bitDepth = track.bitDepth
    var channels = track.channels
    var durationMs = track.durationMs
    var artDims = ""
    var writer = ""
    var disc = ""
    var hasEmbedded = false

    // 1. ContentResolver metadata (size, display name, MIME, relative path / DATA)
    try {
        val projection = arrayOf(
            OpenableColumns.DISPLAY_NAME,
            OpenableColumns.SIZE,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.RELATIVE_PATH,
            MediaStore.Audio.Media.DATE_ADDED
        )
        context.contentResolver.query(uri, projection, null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val nIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nIdx >= 0 && !c.isNull(nIdx)) fileName = c.getString(nIdx).orEmpty()
                val sIdx = c.getColumnIndex(OpenableColumns.SIZE)
                if (sIdx >= 0 && !c.isNull(sIdx)) fileSize = c.getLong(sIdx)
                val mIdx = c.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
                if (mIdx >= 0 && !c.isNull(mIdx)) mimeType = c.getString(mIdx).orEmpty()
                val pIdx = c.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                if (pIdx >= 0 && !c.isNull(pIdx)) filePath = c.getString(pIdx).orEmpty()
                val dIdx = c.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
                if (dIdx >= 0 && !c.isNull(dIdx)) dateAdded = c.getLong(dIdx)
            }
        }
    } catch (_: Exception) {
    }
    if (fileSize <= 0L) {
        try {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                if (pfd.statSize > 0L) fileSize = pfd.statSize
            }
        } catch (_: Exception) {
        }
    }
    if (mimeType.isBlank()) {
        mimeType = runCatching { context.contentResolver.getType(uri).orEmpty() }.getOrDefault("")
    }

    // 2. MediaMetadataRetriever (bitrate, sample rate, duration, writer, disc, cover resolution)
    val retriever = MediaMetadataRetriever()
    try {
        retriever.setDataSource(context, uri)
        if (mimeType.isBlank()) {
            mimeType = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE).orEmpty()
        }
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)?.toIntOrNull()?.let {
            if (it > 0) sampleRate = it
        }
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull()?.let {
            if (it > 0) bitrateKbps = it / 1000
        }
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?.let {
            if (it > 0L) durationMs = it
        }
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITS_PER_SAMPLE)?.toIntOrNull()?.let {
            if (it > 0) bitDepth = it
        }
        writer = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_WRITER).orEmpty()
        disc = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DISC_NUMBER).orEmpty()
        val pic = retriever.embeddedPicture
        if (pic != null && pic.isNotEmpty()) {
            hasEmbedded = true
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(pic, 0, pic.size, opts)
            if (opts.outWidth > 0 && opts.outHeight > 0) {
                artDims = "${opts.outWidth}×${opts.outHeight} px"
            }
        }
    } catch (_: Exception) {
    } finally {
        try {
            retriever.release()
        } catch (_: Exception) {
        }
    }

    // 3. MediaExtractor (exact codec MIME, channels, sample rate fallback)
    val extractor = MediaExtractor()
    try {
        extractor.setDataSource(context, uri, null)
        for (i in 0 until extractor.trackCount) {
            val f = extractor.getTrackFormat(i)
            val m = f.getString(MediaFormat.KEY_MIME).orEmpty()
            if (m.startsWith("audio/")) {
                if (mimeType.isBlank()) mimeType = m
                if (f.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                    val sr = f.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    if (sr > 0) sampleRate = sr
                }
                if (f.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                    val ch = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    if (ch > 0) channels = ch
                }
                if (f.containsKey(MediaFormat.KEY_BIT_RATE)) {
                    val br = f.getInteger(MediaFormat.KEY_BIT_RATE)
                    if (br > 0) bitrateKbps = br / 1000
                }
                break
            }
        }
    } catch (_: Exception) {
    } finally {
        try {
            extractor.release()
        } catch (_: Exception) {
        }
    }

    DetailedTrackSpecs(
        mimeType = mimeType,
        fileName = fileName,
        filePath = (filePath + fileName).ifBlank { track.folderName },
        fileSizeBytes = fileSize,
        exactSampleRateHz = sampleRate,
        exactBitrateKbps = bitrateKbps,
        exactBitDepth = bitDepth,
        exactChannels = channels,
        exactDurationMs = durationMs,
        artDimensions = artDims,
        writerInfo = writer,
        discNumber = disc,
        hasEmbeddedArt = hasEmbedded,
        dateAddedSec = dateAdded
    )
}

/**
 * Rich, theme-matched frosted modal displaying complete, verified audio telemetry,
 * codec metrics, file metadata, tags, cover art dimensions, and listening statistics.
 */
@Composable
fun TrackDetailsDialog(
    track: AudioTrack,
    playStat: TrackPlayStat? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var specs by remember(track.id) { mutableStateOf<DetailedTrackSpecs?>(null) }
    var copiedNotice by remember { mutableStateOf(false) }

    LaunchedEffect(track.id) {
        specs = inspectDetailedTrackSpecs(context, track)
    }

    val srHz = (specs?.exactSampleRateHz ?: track.sampleRateHz).takeIf { it > 0 } ?: track.sampleRateHz
    val brKbps = (specs?.exactBitrateKbps ?: track.bitrateKbps).takeIf { it > 0 } ?: track.bitrateKbps
    val bitDepth = (specs?.exactBitDepth ?: track.bitDepth).takeIf { it > 0 } ?: track.bitDepth
    val chCount = (specs?.exactChannels ?: track.channels).takeIf { it > 0 } ?: track.channels
    val durMs = (specs?.exactDurationMs ?: track.durationMs).takeIf { it > 0L } ?: track.durationMs
    val totalFrames = if (srHz > 0 && durMs > 0L) (srHz.toLong() * durMs) / 1000L else 0L
    val fileSizeText = specs?.fileSizeBytes?.takeIf { it > 0L }?.let { formatBytesReadable(it) } ?: "—"
    val channelLabel = when (chCount) {
        1 -> stringResource(R.string.details_channel_mono)
        2 -> stringResource(R.string.details_channel_stereo)
        6 -> "5.1 Surround"
        8 -> "7.1 Surround"
        else -> "${chCount} CH"
    }
    val qualityTier = when {
        track.isLossless && (srHz > 48000 || bitDepth > 16) -> stringResource(R.string.details_tier_hires)
        track.isLossless -> stringResource(R.string.details_tier_lossless)
        brKbps >= 256 -> stringResource(R.string.details_tier_high_lossy)
        else -> stringResource(R.string.details_tier_standard)
    }

    fun buildCopyableSummary(): String = buildString {
        appendLine("Title: ${track.title}")
        appendLine("Artist: ${track.artist}")
        appendLine("Album: ${track.album}")
        if (track.albumArtist.isNotBlank()) appendLine("Album Artist: ${track.albumArtist}")
        if (track.genre.isNotBlank()) appendLine("Genre: ${track.genre}")
        if (track.year.isNotBlank()) appendLine("Year: ${track.year}")
        appendLine("Format: ${track.formatLabel} ($qualityTier)")
        if (!specs?.mimeType.isNullOrBlank()) appendLine("MIME: ${specs?.mimeType}")
        appendLine("Sample Rate: ${String.format(Locale.US, "%,d Hz", srHz)}")
        appendLine("Bit Depth: ${bitDepth}-bit")
        appendLine("Bitrate: ${brKbps} kbps")
        appendLine("Channels: $channelLabel")
        appendLine("Duration: ${formatExactDurationMs(durMs)}")
        if (totalFrames > 0L) appendLine("Total Frames: ${String.format(Locale.US, "%,d", totalFrames)}")
        appendLine("File Size: $fileSizeText")
        track.replayGainDb?.let { appendLine(String.format(Locale.US, "ReplayGain: %+.2f dB", it)) }
        if (!specs?.artDimensions.isNullOrBlank()) appendLine("Cover Art: ${specs?.artDimensions}")
        appendLine("Path: ${specs?.filePath?.ifBlank { track.folderName } ?: track.folderName}")
    }.trimEnd()

    CyberModalDialog(
        onDismissRequest = onDismiss,
        accentColor = NeonCyan,
        secondaryAccent = CyberYellow,
        maxWidth = 460.dp,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.details_modal_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = NeonCyan
                )
                Box(
                    modifier = Modifier
                        .background(
                            if (track.isLossless) SignalGreen.copy(alpha = 0.16f) else CyberYellow.copy(alpha = 0.14f),
                            CutCornerShape(4.dp)
                        )
                        .border(
                            0.8.dp,
                            if (track.isLossless) SignalGreen.copy(alpha = 0.75f) else CyberYellow.copy(alpha = 0.7f),
                            CutCornerShape(4.dp)
                        )
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = qualityTier,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = if (track.isLossless) SignalGreen else CyberYellow,
                        maxLines = 1
                    )
                }
            }
        },
        content = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Hero artwork + primary identity
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PanelElevated, CutCornerShape(6.dp))
                        .border(1.dp, SteelBorder, CutCornerShape(6.dp))
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(76.dp)
                            .clip(CutCornerShape(6.dp))
                            .border(1.dp, CyberYellow.copy(alpha = 0.75f), CutCornerShape(6.dp))
                    ) {
                        if (track.artworkUri != null) {
                            val req = remember(track.artworkUri) {
                                ImageRequest.Builder(context)
                                    .data(track.artworkUri)
                                    .size(256)
                                    .build()
                            }
                            AsyncImage(
                                model = req,
                                contentDescription = stringResource(R.string.cd_album_art),
                                error = painterResource(id = R.drawable.img_walkman_cover_thumb),
                                placeholder = painterResource(id = R.drawable.img_walkman_cover_thumb),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Image(
                                painter = painterResource(id = R.drawable.img_walkman_cover_thumb),
                                contentDescription = stringResource(R.string.cd_album_art),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = BoneWhite,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = track.artist,
                            style = MaterialTheme.typography.labelMedium,
                            color = CyberYellow,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = track.album,
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSteel,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            DetailPill(label = track.formatLabel.uppercase(), color = NeonCyan)
                            if (bitDepth > 0) DetailPill(label = "${bitDepth}B", color = BoneWhite)
                            DetailPill(
                                label = String.format(Locale.US, "%.1fkHz", srHz / 1000.0),
                                color = SignalGreen
                            )
                        }
                    }
                }

                // Core Audio Specs Grid
                DetailsSectionCard(title = stringResource(R.string.details_section_audio), accent = NeonCyan) {
                    if (specs == null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = NeonCyan,
                                strokeWidth = 2.dp
                            )
                            Text(
                                text = stringResource(R.string.details_scanning),
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedSteel
                            )
                        }
                    }
                    DetailRow(stringResource(R.string.details_codec_mime), specs?.mimeType?.ifBlank { track.formatLabel } ?: track.formatLabel)
                    DetailRow(stringResource(R.string.details_sample_rate), String.format(Locale.US, "%,d Hz", srHz))
                    DetailRow(stringResource(R.string.details_bit_depth), if (bitDepth > 0) "${bitDepth}-bit PCM" else "—")
                    DetailRow(stringResource(R.string.details_bitrate), if (brKbps > 0) "$brKbps kbps" else "—")
                    DetailRow(stringResource(R.string.details_channels), channelLabel)
                    DetailRow(stringResource(R.string.details_duration), formatExactDurationMs(durMs))
                    if (totalFrames > 0L) {
                        DetailRow(stringResource(R.string.details_total_frames), String.format(Locale.US, "%,d", totalFrames))
                    }
                    DetailRow(
                        stringResource(R.string.details_replaygain),
                        track.replayGainDb?.let { String.format(Locale.US, "%+.2f dB", it) }
                            ?: stringResource(R.string.details_not_scanned)
                    )
                    val albumKey = "${track.albumArtist.ifBlank { track.artist }}::${track.album}".lowercase(Locale.ROOT)
                    val albumGainDb = remember(albumKey) { AudioEngineBus.albumReplayGainMap[albumKey] }
                    if (albumGainDb != null) {
                        DetailRow(
                            stringResource(R.string.details_album_gain),
                            String.format(Locale.US, "%+.2f dB", albumGainDb)
                        )
                    }
                }

                // Mini Waveform & Dynamics (Crest Factor / Live K-Weighted LUFS)
                val crestDb = remember(track.waveformPeaks) {
                    DualCrossfadeEngine.estimateCrestFactorDb(track.waveformPeaks)
                }
                val liveLufs by AudioEngineBus.momentaryLufs.collectAsStateWithLifecycle()
                if (track.waveformPeaks.isNotEmpty() || crestDb != null || liveLufs > -59f) {
                    DetailsSectionCard(title = stringResource(R.string.details_waveform_title), accent = SignalGreen) {
                        if (track.waveformPeaks.isNotEmpty()) {
                            val peaks = track.waveformPeaks
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                                    .background(VoidBlack.copy(alpha = 0.5f), CutCornerShape(4.dp))
                                    .padding(horizontal = 4.dp, vertical = 4.dp)
                            ) {
                                val count = peaks.size.coerceAtMost(96)
                                if (count <= 0) return@Canvas
                                val step = size.width / count.toFloat()
                                val barW = (step * 0.68f).coerceAtLeast(1.5f)
                                val midY = size.height * 0.5f
                                val stride = peaks.size.toFloat() / count.toFloat()
                                for (i in 0 until count) {
                                    val p = peaks[(i * stride).toInt().coerceIn(0, peaks.lastIndex)].coerceIn(0.04f, 1f)
                                    val halfH = (p * size.height * 0.46f).coerceAtLeast(1.5f)
                                    val barColor = if (p > 0.90f) CyberYellow else NeonCyan
                                    drawRoundRect(
                                        color = barColor.copy(alpha = 0.85f),
                                        topLeft = Offset(i * step, midY - halfH),
                                        size = Size(barW, halfH * 2f),
                                        cornerRadius = CornerRadius(1.5f, 1.5f)
                                    )
                                }
                            }
                        }
                        if (crestDb != null) {
                            DetailRow(
                                stringResource(R.string.details_crest_factor),
                                String.format(Locale.US, "%.1f dB (DR~%d)", crestDb, crestDb.toInt().coerceIn(1, 20))
                            )
                        }
                        if (liveLufs > -59f) {
                            DetailRow(
                                stringResource(R.string.details_live_lufs),
                                String.format(Locale.US, "%.1f LUFS", liveLufs)
                            )
                        }
                    }
                }

                // File & Artwork Details
                DetailsSectionCard(title = stringResource(R.string.details_section_file), accent = CyberYellow) {
                    DetailRow(stringResource(R.string.details_file_size), fileSizeText)
                    DetailRow(stringResource(R.string.details_folder), track.folderName.ifBlank { "—" })
                    DetailRow(
                        stringResource(R.string.details_path),
                        specs?.filePath?.ifBlank { track.folderName } ?: track.folderName,
                        maxLines = 2
                    )
                    if (!specs?.artDimensions.isNullOrBlank()) {
                        DetailRow(stringResource(R.string.details_cover_res), specs?.artDimensions ?: "—")
                    }
                    DetailRow(
                        stringResource(R.string.details_embedded_art),
                        if (specs?.hasEmbeddedArt == true) stringResource(R.string.details_yes) else stringResource(R.string.details_no)
                    )
                    if ((specs?.dateAddedSec ?: 0L) > 0L) {
                        val dateStr = remember(specs?.dateAddedSec) {
                            DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                                .format(Date((specs?.dateAddedSec ?: 0L) * 1000L))
                        }
                        DetailRow(stringResource(R.string.details_date_added), dateStr)
                    }
                }

                // Extended Metadata Tags
                val hasTags = track.albumArtist.isNotBlank() ||
                    track.genre.isNotBlank() ||
                    track.year.isNotBlank() ||
                    track.trackNumber.isNotBlank() ||
                    track.composer.isNotBlank() ||
                    track.comment.isNotBlank() ||
                    !specs?.writerInfo.isNullOrBlank() ||
                    !specs?.discNumber.isNullOrBlank()
                if (hasTags) {
                    DetailsSectionCard(title = stringResource(R.string.details_section_tags), accent = SignalGreen) {
                        if (track.albumArtist.isNotBlank()) DetailRow(stringResource(R.string.details_album_artist), track.albumArtist)
                        if (track.genre.isNotBlank()) DetailRow(stringResource(R.string.details_genre), track.genre)
                        if (track.year.isNotBlank()) DetailRow(stringResource(R.string.details_year), track.year)
                        if (track.trackNumber.isNotBlank()) DetailRow(stringResource(R.string.details_track_no), track.trackNumber)
                        if (!specs?.discNumber.isNullOrBlank()) DetailRow(stringResource(R.string.details_disc_no), specs?.discNumber.orEmpty())
                        if (track.composer.isNotBlank()) DetailRow(stringResource(R.string.details_composer), track.composer)
                        if (!specs?.writerInfo.isNullOrBlank()) DetailRow(stringResource(R.string.details_encoder), specs?.writerInfo.orEmpty())
                        if (track.comment.isNotBlank()) DetailRow(stringResource(R.string.details_comment), track.comment, maxLines = 3)
                    }
                }

                // Listening Stats
                if (playStat != null && (playStat.playCount > 0 || playStat.totalListenedMs > 0L)) {
                    DetailsSectionCard(title = stringResource(R.string.details_section_stats), accent = NeonCyan) {
                        DetailRow(stringResource(R.string.details_play_count), "${playStat.playCount}")
                        DetailRow(stringResource(R.string.details_total_listened), formatExactDurationMs(playStat.totalListenedMs))
                        if (playStat.lastPlayedEpochMs > 0L) {
                            val lastStr = remember(playStat.lastPlayedEpochMs) {
                                DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                                    .format(Date(playStat.lastPlayedEpochMs))
                            }
                            DetailRow(stringResource(R.string.details_last_played), lastStr)
                        }
                    }
                }

                Spacer(Modifier.height(2.dp))
            }
        },
        dismissButton = {
            CyberTacticalButton(
                onClick = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cm?.setPrimaryClip(ClipData.newPlainText("Track Specs", buildCopyableSummary()))
                    copiedNotice = true
                },
                modifier = Modifier
                    .height(44.dp)
                    .widthIn(min = 112.dp),
                containerColor = PanelElevated,
                borderColor = if (copiedNotice) SignalGreen else NeonCyan,
                contentPadding = PaddingValues(horizontal = 16.dp),
                testTag = "track_details_copy_button"
            ) {
                Text(
                    text = if (copiedNotice) stringResource(R.string.details_copied) else stringResource(R.string.details_copy),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (copiedNotice) SignalGreen else NeonCyan,
                    maxLines = 1,
                    softWrap = false
                )
            }
        },
        confirmButton = {
            CyberTacticalButton(
                onClick = onDismiss,
                modifier = Modifier
                    .height(44.dp)
                    .widthIn(min = 104.dp),
                containerColor = NeonCyan,
                borderColor = BoneWhite,
                contentPadding = PaddingValues(horizontal = 20.dp),
                testTag = "track_details_close_button"
            ) {
                Text(
                    text = stringResource(R.string.action_close),
                    style = MaterialTheme.typography.labelLarge,
                    color = VoidBlack,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    )
}

@Composable
private fun DetailsSectionCard(
    title: String,
    accent: Color,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ChassisDark.copy(alpha = 0.85f), CutCornerShape(6.dp))
            .border(1.dp, SteelBorder.copy(alpha = 0.85f), CutCornerShape(6.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = accent
        )
        HorizontalDivider(thickness = 0.75.dp, color = SteelBorder.copy(alpha = 0.6f))
        content()
    }
}

@Composable
private fun DetailRow(
    label: String,
    value: String,
    maxLines: Int = 1
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MutedSteel,
            modifier = Modifier.padding(end = 10.dp)
        )
        androidx.compose.runtime.CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Text(
                text = value,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                color = BoneWhite,
                maxLines = maxLines,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DetailPill(label: String, color: Color) {
    Box(
        modifier = Modifier
            .background(color.copy(alpha = 0.14f), CutCornerShape(3.dp))
            .border(0.7.dp, color.copy(alpha = 0.65f), CutCornerShape(3.dp))
            .padding(horizontal = 5.dp, vertical = 1.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
            color = color,
            maxLines = 1,
            softWrap = false
        )
    }
}

private fun formatBytesReadable(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
        mb >= 1.0 -> String.format(Locale.US, "%.2f MB", mb)
        else -> String.format(Locale.US, "%.0f KB", kb)
    }
}

private fun formatExactDurationMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val millis = (ms % 1000L).coerceAtLeast(0L)
    val hrs = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return if (hrs > 0L) {
        String.format(Locale.US, "%d:%02d:%02d.%03d", hrs, mins, secs, millis)
    } else {
        String.format(Locale.US, "%02d:%02d.%03d", mins, secs, millis)
    }
}
