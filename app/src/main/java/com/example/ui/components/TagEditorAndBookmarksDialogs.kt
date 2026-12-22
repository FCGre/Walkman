package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import com.example.ui.icons.WalkmanIcons
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.example.R
import com.example.data.InFileTagWriter
import com.example.data.MetadataSourceFilter
import com.example.data.OnlineMetadataFetcher
import com.example.data.OnlineTrackMetadataMatch
import com.example.model.AudioTrack
import com.example.model.TrackBookmark
import kotlinx.coroutines.launch
import com.example.ui.theme.BoneWhite
import com.example.ui.theme.CyberYellow
import com.example.ui.theme.KatanaCrimson
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.PanelElevated
import com.example.ui.theme.PanelSlate
import com.example.ui.theme.PhosphorAmber
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.VoidBlack

/**
 * Interactive A-B Loop & Timestamped Bookmarks Console Dialog.
 */
@Composable
fun AbLoopAndBookmarksDialog(
    track: AudioTrack?,
    currentPositionMs: Long,
    loopPointAMs: Long?,
    loopPointBMs: Long?,
    bookmarks: List<TrackBookmark>,
    onSetA: () -> Unit,
    onSetB: () -> Unit,
    onClearLoop: () -> Unit,
    onSaveLoopAsBookmark: () -> Unit = {},
    onAddBookmark: (String?) -> Unit,
    onJumpToMs: (Long) -> Unit,
    onDeleteBookmark: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val haptics = rememberCyberHaptics()
    var labelInput by remember { mutableStateOf("") }
    val trackBookmarks = remember(bookmarks, track?.id) {
        if (track == null) emptyList() else bookmarks.filter { it.trackId == track.id }
    }

    CyberModalDialog(
        onDismissRequest = onDismiss,
        accentColor = CyberYellow,
        secondaryAccent = NeonCyan,
        title = {
            Column {
                Text(
                    text = stringResource(R.string.dialog_ab_bookmarks_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = CyberYellow
                )
                Text(
                    text = track?.title?.uppercase() ?: "NO TRACK",
                    style = MaterialTheme.typography.labelSmall,
                    color = NeonCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // A-B Loop Control Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val aLabel = loopPointAMs?.let { "A ${formatTimecode(it)}" } ?: "SET A"
                    val bLabel = loopPointBMs?.let { "B ${formatTimecode(it)}" } ?: "SET B"
                    LoopActionChip(
                        label = aLabel,
                        active = loopPointAMs != null,
                        activeColor = NeonCyan,
                        onClick = {
                            haptics.click()
                            onSetA()
                        },
                        modifier = Modifier.weight(1f).testTag("ab_set_a")
                    )
                    LoopActionChip(
                        label = bLabel,
                        active = loopPointBMs != null,
                        activeColor = SignalGreen,
                        onClick = {
                            haptics.click()
                            onSetB()
                        },
                        modifier = Modifier.weight(1f).testTag("ab_set_b")
                    )
                    LoopActionChip(
                        label = "CLR",
                        active = false,
                        activeColor = KatanaCrimson,
                        onClick = {
                            haptics.click()
                            onClearLoop()
                        },
                        modifier = Modifier.weight(0.65f).testTag("ab_clear")
                    )
                }

                if (loopPointAMs != null && loopPointBMs != null && loopPointBMs > loopPointAMs) {
                    LoopActionChip(
                        label = stringResource(
                            R.string.ab_save_loop_bookmark,
                            formatTimecode(loopPointAMs),
                            formatTimecode(loopPointBMs)
                        ),
                        active = true,
                        activeColor = CyberYellow,
                        onClick = {
                            haptics.heavyToggle()
                            onSaveLoopAsBookmark()
                        },
                        modifier = Modifier.fillMaxWidth().testTag("ab_save_bookmark")
                    )
                }

                // Add Bookmark Input + Trigger
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = labelInput,
                        onValueChange = { labelInput = it },
                        singleLine = true,
                        placeholder = {
                            Text(
                                text = stringResource(R.string.bm_add_at, formatTimecode(currentPositionMs)),
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedSteel
                            )
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CyberYellow,
                            unfocusedBorderColor = SteelBorder,
                            focusedTextColor = BoneWhite,
                            unfocusedTextColor = BoneWhite
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            haptics.heavyToggle()
                            onAddBookmark(labelInput.ifBlank { null })
                            labelInput = ""
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CutCornerShape(6.dp))
                            .background(CyberYellow)
                            .testTag("add_bookmark_button")
                    ) {
                        Icon(
                            imageVector = WalkmanIcons.BookmarkAdd,
                            contentDescription = stringResource(R.string.cd_save_bookmark),
                            tint = VoidBlack
                        )
                    }
                }

                // Saved Bookmarks List
                if (trackBookmarks.isEmpty()) {
                    Text(
                        text = stringResource(R.string.bm_empty),
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedSteel
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 180.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(trackBookmarks, key = { it.id }) { bm ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(CutCornerShape(4.dp))
                                    .background(PanelSlate)
                                    .border(1.dp, SteelBorder, CutCornerShape(4.dp))
                                    .clickable {
                                        haptics.click()
                                        onJumpToMs(bm.positionMs)
                                        onDismiss()
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = formatTimecode(bm.positionMs),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PhosphorAmber
                                )
                                Text(
                                    text = bm.label.uppercase(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = BoneWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = {
                                        haptics.click()
                                        onDeleteBookmark(bm.id)
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = WalkmanIcons.DeleteOutline,
                                        contentDescription = stringResource(R.string.cd_delete_bookmark),
                                        tint = KatanaCrimson,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.dialog_close), color = CyberYellow, style = MaterialTheme.typography.labelLarge)
            }
        }
    )
}

@Composable
private fun LoopActionChip(
    label: String,
    active: Boolean,
    activeColor: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = CutCornerShape(4.dp)
    Box(
        modifier = modifier
            .height(40.dp)
            .clip(shape)
            .background(if (active) activeColor else PanelElevated)
            .border(1.dp, if (active) BoneWhite else SteelBorder, shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = if (active) VoidBlack else BoneWhite,
            maxLines = 1,
            softWrap = false
        )
    }
}

private val QUICK_GENRE_CHIPS = listOf(
    "SYNTHWAVE", "ELECTRONIC", "ROCK", "POP", "HIP-HOP",
    "LO-FI", "JAZZ", "CLASSICAL", "SOUNDTRACK", "AMBIENT"
)

/**
 * Full Track Metadata & Cover Art Editor Dialog using zero-permission Android Photo Picker.
 * Supports editing Title, Artist, Album, Album Artist, Genre, Year, Track #, Composer,
 * Notes/Comment, picking a persistent custom cover image, or restoring Walkman's bespoke cover.
 */
@Composable
fun TagAndCoverEditorDialog(
    track: AudioTrack,
    pickedCoverUri: String?,
    onPickCoverArt: () -> Unit,
    onSave: (
        title: String,
        artist: String,
        album: String,
        artworkUri: String?,
        clearCover: Boolean,
        albumArtist: String,
        genre: String,
        year: String,
        trackNumber: String,
        composer: String,
        comment: String,
        writeToFile: Boolean
    ) -> Unit,
    onResetOriginal: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = rememberCyberHaptics()
    var title by remember(track.id) { mutableStateOf(track.title) }
    var artist by remember(track.id) { mutableStateOf(track.artist) }
    var album by remember(track.id) { mutableStateOf(track.album) }
    var albumArtist by remember(track.id) { mutableStateOf(track.albumArtist) }
    var genre by remember(track.id) { mutableStateOf(track.genre) }
    var year by remember(track.id) { mutableStateOf(track.year) }
    var trackNumber by remember(track.id) { mutableStateOf(track.trackNumber) }
    var composer by remember(track.id) { mutableStateOf(track.composer) }
    var comment by remember(track.id) { mutableStateOf(track.comment) }
    var clearCoverRequested by remember(track.id) { mutableStateOf(false) }
    var downloadedCoverUri by remember(track.id) { mutableStateOf<String?>(null) }
    var isSearchingOnline by remember(track.id) { mutableStateOf(false) }
    var isDownloadingCover by remember(track.id) { mutableStateOf(false) }
    var onlineMatches by remember(track.id) { mutableStateOf<List<OnlineTrackMetadataMatch>>(emptyList()) }
    var onlineStatus by remember(track.id) { mutableStateOf<String?>(null) }
    var selectedSourceFilter by remember(track.id) { mutableStateOf(MetadataSourceFilter.ALL) }
    val supportsFileWrite = remember(track.id, track.uri, track.formatLabel) {
        InFileTagWriter.isSupportedUri(track.uri, track.formatLabel, track.isCueChapter)
    }
    var writeToAudioFile by remember(track.id) { mutableStateOf(true) }

    val resolvedNewCoverUri = when {
        clearCoverRequested -> null
        downloadedCoverUri != null -> downloadedCoverUri
        else -> pickedCoverUri
    }
    val effectiveArtwork = when {
        resolvedNewCoverUri != null -> resolvedNewCoverUri
        clearCoverRequested -> null
        else -> track.artworkUri
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = CyberYellow,
        unfocusedBorderColor = SteelBorder,
        focusedTextColor = BoneWhite,
        unfocusedTextColor = BoneWhite,
        focusedLabelColor = CyberYellow,
        unfocusedLabelColor = MutedSteel
    )

    CyberModalDialog(
        onDismissRequest = onDismiss,
        accentColor = CyberYellow,
        secondaryAccent = NeonCyan,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.dialog_tag_editor_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = CyberYellow
                )
                Text(
                    text = "${track.techSpecSummary} // ${track.folderName}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                    color = NeonCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        content = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                // Cover Art Preview + Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(76.dp)
                            .clip(CutCornerShape(6.dp))
                            .background(PanelSlate)
                            .border(1.2.dp, CyberYellow, CutCornerShape(6.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        val fallbackCover = painterResource(R.drawable.img_walkman_cover_thumb)
                        if (effectiveArtwork != null) {
                            AsyncImage(
                                model = effectiveArtwork,
                                contentDescription = "Track Cover",
                                contentScale = ContentScale.Crop,
                                placeholder = fallbackCover,
                                error = fallbackCover,
                                modifier = Modifier.matchParentSize()
                            )
                        } else {
                            Image(
                                painter = fallbackCover,
                                contentDescription = "Walkman Default Cover",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.matchParentSize()
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CyberTacticalButton(
                            onClick = {
                                clearCoverRequested = false
                                downloadedCoverUri = null
                                onPickCoverArt()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(36.dp),
                            borderColor = NeonCyan,
                            testTag = "tag_pick_cover_button"
                        ) {
                            Text(
                                text = stringResource(R.string.dialog_pick_cover),
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonCyan
                            )
                        }
                        CyberTacticalButton(
                            onClick = {
                                if (!isSearchingOnline && !isDownloadingCover) {
                                    haptics.confirm()
                                    isSearchingOnline = true
                                    onlineStatus = "SEARCHING ${selectedSourceFilter.label}..."
                                    scope.launch {
                                        val results = OnlineMetadataFetcher.searchTrack(
                                            queryTitle = title,
                                            queryArtist = artist,
                                            queryAlbum = album,
                                            sourceFilter = selectedSourceFilter
                                        )
                                        onlineMatches = results
                                        isSearchingOnline = false
                                        onlineStatus = if (results.isEmpty()) {
                                            "NO ONLINE MATCHES FOUND — TRY EDITING TITLE/ARTIST"
                                        } else {
                                            "TAP A MATCH TO APPLY INFO & DOWNLOAD COVER"
                                        }
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(36.dp),
                            containerColor = CyberYellow.copy(alpha = 0.14f),
                            borderColor = CyberYellow.copy(alpha = 0.8f),
                            testTag = "tag_fetch_online_button"
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isSearchingOnline || isDownloadingCover) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(13.dp),
                                        color = CyberYellow,
                                        strokeWidth = 1.6.dp
                                    )
                                } else {
                                    Icon(
                                        imageVector = WalkmanIcons.CloudDownload,
                                        contentDescription = "Fetch Online Info & Cover",
                                        tint = CyberYellow,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                Text(
                                    text = if (isSearchingOnline) {
                                        "SEARCHING..."
                                    } else if (isDownloadingCover) {
                                        "DOWNLOADING..."
                                    } else {
                                        stringResource(R.string.dialog_fetch_online)
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                    color = CyberYellow,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        CyberTacticalButton(
                            onClick = {
                                clearCoverRequested = true
                                downloadedCoverUri = null
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(32.dp),
                            containerColor = if (clearCoverRequested) KatanaCrimson.copy(alpha = 0.22f) else PanelElevated,
                            borderColor = if (clearCoverRequested) KatanaCrimson else SteelBorder,
                            testTag = "tag_clear_cover_button"
                        ) {
                            Text(
                                text = stringResource(
                                    if (clearCoverRequested) R.string.dialog_default_cover_active
                                    else R.string.dialog_use_walkman_cover
                                ),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = if (clearCoverRequested) KatanaCrimson else MutedSteel
                            )
                        }
                    }
                }

                // Online Provider Filter Chips (ALL / TIDAL / SPOTIFY / ITUNES)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MetadataSourceFilter.entries.forEach { filter ->
                        val active = selectedSourceFilter == filter
                        val filterAccent = when (filter) {
                            MetadataSourceFilter.TIDAL -> NeonCyan
                            MetadataSourceFilter.SPOTIFY -> SignalGreen
                            MetadataSourceFilter.ITUNES -> PhosphorAmber
                            MetadataSourceFilter.ALL -> CyberYellow
                        }
                        val chipShape = CutCornerShape(4.dp)
                        Box(
                            modifier = Modifier
                                .height(28.dp)
                                .clip(chipShape)
                                .background(if (active) filterAccent else PanelElevated)
                                .border(1.dp, if (active) BoneWhite else filterAccent.copy(alpha = 0.45f), chipShape)
                                .clickable {
                                    haptics.click()
                                    selectedSourceFilter = filter
                                }
                                .padding(horizontal = 9.dp)
                                .testTag("tag_source_${filter.id.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = filter.label,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = if (active) VoidBlack else filterAccent,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                // Online Metadata & Cover Match Picker
                onlineStatus?.let { status ->
                    Text(
                        text = status,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = if (onlineMatches.isNotEmpty()) SignalGreen else PhosphorAmber
                    )
                }
                if (onlineMatches.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CutCornerShape(6.dp))
                            .background(PanelSlate)
                            .border(1.dp, CyberYellow.copy(alpha = 0.55f), CutCornerShape(6.dp))
                            .padding(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        onlineMatches.take(6).forEachIndexed { idx, match ->
                            val sourceBadgeColor = when (match.source.uppercase()) {
                                "TIDAL" -> NeonCyan
                                "SPOTIFY" -> SignalGreen
                                "ITUNES" -> PhosphorAmber
                                else -> CyberYellow
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(CutCornerShape(4.dp))
                                    .background(PanelElevated)
                                    .border(0.8.dp, sourceBadgeColor.copy(alpha = 0.45f), CutCornerShape(4.dp))
                                    .clickable(enabled = !isDownloadingCover) {
                                        haptics.confirm()
                                        title = match.title
                                        artist = match.artist
                                        if (match.album.isNotBlank()) album = match.album
                                        if (match.genre.isNotBlank()) genre = match.genre.uppercase()
                                        if (match.year.isNotBlank()) year = match.year
                                        if (match.trackNumber.isNotBlank()) trackNumber = match.trackNumber
                                        clearCoverRequested = false
                                        val artUrl = match.artworkUrl
                                        if (!artUrl.isNullOrBlank()) {
                                            isDownloadingCover = true
                                            onlineStatus = "DOWNLOADING HIGH-RES COVER (${match.source})..."
                                            scope.launch {
                                                val savedUri = OnlineMetadataFetcher.downloadCoverToLocal(
                                                    context = context,
                                                    imageUrl = artUrl,
                                                    trackId = track.id
                                                )
                                                isDownloadingCover = false
                                                if (savedUri != null) {
                                                    downloadedCoverUri = savedUri
                                                    onlineStatus = "INFO & COVER READY — TAP SAVE TO APPLY"
                                                    onlineMatches = emptyList()
                                                } else {
                                                    onlineStatus = "INFO APPLIED (COVER UNAVAILABLE) — TAP SAVE"
                                                    onlineMatches = emptyList()
                                                }
                                            }
                                        } else {
                                            onlineStatus = "INFO APPLIED — TAP SAVE"
                                            onlineMatches = emptyList()
                                        }
                                    }
                                    .padding(6.dp)
                                    .testTag("online_match_$idx"),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val fallback = painterResource(R.drawable.img_walkman_cover_thumb)
                                AsyncImage(
                                    model = match.artworkUrl,
                                    contentDescription = match.title,
                                    contentScale = ContentScale.Crop,
                                    placeholder = fallback,
                                    error = fallback,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CutCornerShape(4.dp))
                                        .border(0.8.dp, sourceBadgeColor.copy(alpha = 0.65f), CutCornerShape(4.dp))
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = match.title,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = BoneWhite,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = listOfNotNull(
                                            match.artist.takeIf { it.isNotBlank() },
                                            match.album.takeIf { it.isNotBlank() },
                                            match.year.takeIf { it.isNotBlank() }
                                        ).joinToString(" · "),
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                        color = MutedSteel,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(CutCornerShape(3.dp))
                                        .background(sourceBadgeColor.copy(alpha = 0.14f))
                                        .border(0.8.dp, sourceBadgeColor.copy(alpha = 0.7f), CutCornerShape(3.dp))
                                        .padding(horizontal = 5.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = match.source,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                                        color = sourceBadgeColor,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }

                // Core Identity Fields
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.tag_field_title)) },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tag_title_input")
                )
                OutlinedTextField(
                    value = artist,
                    onValueChange = { artist = it },
                    label = { Text(stringResource(R.string.tag_field_artist)) },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tag_artist_input")
                )
                OutlinedTextField(
                    value = album,
                    onValueChange = { album = it },
                    label = { Text(stringResource(R.string.tag_field_album)) },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tag_album_input")
                )
                OutlinedTextField(
                    value = albumArtist,
                    onValueChange = { albumArtist = it },
                    label = { Text(stringResource(R.string.tag_field_album_artist)) },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tag_album_artist_input")
                )

                // Release Year & Track Number Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = year,
                        onValueChange = { raw -> year = raw.filter { it.isDigit() }.take(4) },
                        label = { Text(stringResource(R.string.tag_field_year)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = fieldColors,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tag_year_input")
                    )
                    OutlinedTextField(
                        value = trackNumber,
                        onValueChange = { raw -> trackNumber = raw.filter { it.isDigit() }.take(3) },
                        label = { Text(stringResource(R.string.tag_field_track_no)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = fieldColors,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tag_track_number_input")
                    )
                }

                // Genre Field + Quick Select Chips
                OutlinedTextField(
                    value = genre,
                    onValueChange = { genre = it },
                    label = { Text(stringResource(R.string.tag_field_genre)) },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tag_genre_input")
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    QUICK_GENRE_CHIPS.forEach { presetGenre ->
                        val active = genre.equals(presetGenre, ignoreCase = true)
                        val chipShape = CutCornerShape(4.dp)
                        Box(
                            modifier = Modifier
                                .height(30.dp)
                                .clip(chipShape)
                                .background(if (active) NeonCyan else PanelElevated)
                                .border(1.dp, if (active) BoneWhite else SteelBorder, chipShape)
                                .clickable {
                                    haptics.click()
                                    genre = presetGenre
                                }
                                .padding(horizontal = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = presetGenre,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = if (active) VoidBlack else BoneWhite,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                // Composer & Notes/Comment
                OutlinedTextField(
                    value = composer,
                    onValueChange = { composer = it },
                    label = { Text(stringResource(R.string.tag_field_composer)) },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tag_composer_input")
                )
                OutlinedTextField(
                    value = comment,
                    onValueChange = { comment = it.take(160) },
                    label = { Text(stringResource(R.string.tag_field_comment)) },
                    maxLines = 2,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tag_comment_input")
                )

                if (supportsFileWrite) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CutCornerShape(5.dp))
                            .background(PanelSlate)
                            .border(
                                1.dp,
                                if (writeToAudioFile) NeonCyan.copy(alpha = 0.75f) else SteelBorder,
                                CutCornerShape(5.dp)
                            )
                            .clickable {
                                haptics.click()
                                writeToAudioFile = !writeToAudioFile
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.tag_write_to_file),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (writeToAudioFile) NeonCyan else BoneWhite,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = writeToAudioFile,
                            onCheckedChange = {
                                haptics.click()
                                writeToAudioFile = it
                            },
                            modifier = Modifier.testTag("tag_write_to_file_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = VoidBlack,
                                checkedTrackColor = NeonCyan
                            )
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.tag_applies_hint),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                    color = MutedSteel
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    haptics.confirm()
                    onSave(
                        title,
                        artist,
                        album,
                        resolvedNewCoverUri,
                        clearCoverRequested,
                        albumArtist,
                        genre,
                        year,
                        trackNumber,
                        composer,
                        comment,
                        writeToAudioFile && supportsFileWrite
                    )
                },
                modifier = Modifier.testTag("tag_save_button")
            ) {
                Text(stringResource(R.string.dialog_save), color = CyberYellow, style = MaterialTheme.typography.labelLarge)
            }
        },
        dismissButton = {
            Row {
                TextButton(
                    onClick = {
                        haptics.warning()
                        onResetOriginal()
                    },
                    modifier = Modifier.testTag("tag_reset_button")
                ) {
                    Text(stringResource(R.string.dialog_reset), color = KatanaCrimson, style = MaterialTheme.typography.labelLarge)
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.dialog_cancel), color = MutedSteel, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    )
}

/**
 * Multi-track Batch Tag & Album Cover Editor Dialog launched from Vault multi-select toolbar.
 * Empty fields are left untouched per track; non-empty fields + optional cover apply to all selected tracks.
 */
@Composable
fun BatchTagEditorDialog(
    selectedCount: Int,
    pickedCoverUri: String?,
    onPickCoverArt: () -> Unit,
    onApplyBatch: (
        artist: String?,
        album: String?,
        genre: String?,
        year: String?,
        artworkUri: String?
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val haptics = rememberCyberHaptics()
    var artist by remember { mutableStateOf("") }
    var album by remember { mutableStateOf("") }
    var genre by remember { mutableStateOf("") }
    var year by remember { mutableStateOf("") }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = CyberYellow,
        unfocusedBorderColor = SteelBorder,
        focusedTextColor = BoneWhite,
        unfocusedTextColor = BoneWhite,
        focusedLabelColor = CyberYellow,
        unfocusedLabelColor = MutedSteel
    )

    CyberModalDialog(
        onDismissRequest = onDismiss,
        accentColor = CyberYellow,
        secondaryAccent = NeonCyan,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.dialog_batch_tag_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = CyberYellow
                )
                Text(
                    text = stringResource(R.string.batch_tag_applying, selectedCount),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = NeonCyan
                )
            }
        },
        content = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (pickedCoverUri != null) {
                        AsyncImage(
                            model = pickedCoverUri,
                            contentDescription = "Batch Cover",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CutCornerShape(6.dp))
                                .border(1.dp, CyberYellow, CutCornerShape(6.dp))
                        )
                    }
                    CyberTacticalButton(
                        onClick = onPickCoverArt,
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp),
                        borderColor = NeonCyan,
                        testTag = "batch_tag_pick_cover"
                    ) {
                        Text(
                            text = if (pickedCoverUri != null) "CHANGE SHARED COVER" else "SET SHARED ALBUM COVER",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonCyan
                        )
                    }
                }

                OutlinedTextField(
                    value = artist,
                    onValueChange = { artist = it },
                    label = { Text(stringResource(R.string.batch_tag_artist_opt)) },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth().testTag("batch_tag_artist")
                )
                OutlinedTextField(
                    value = album,
                    onValueChange = { album = it },
                    label = { Text(stringResource(R.string.batch_tag_album_opt)) },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth().testTag("batch_tag_album")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = genre,
                        onValueChange = { genre = it },
                        label = { Text(stringResource(R.string.tag_field_genre)) },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.weight(1.3f).testTag("batch_tag_genre")
                    )
                    OutlinedTextField(
                        value = year,
                        onValueChange = { raw -> year = raw.filter(Char::isDigit).take(4) },
                        label = { Text(stringResource(R.string.tag_field_year)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = fieldColors,
                        modifier = Modifier.weight(0.7f).testTag("batch_tag_year")
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    haptics.confirm()
                    onApplyBatch(
                        artist.trim().ifBlank { null },
                        album.trim().ifBlank { null },
                        genre.trim().ifBlank { null },
                        year.trim().ifBlank { null },
                        pickedCoverUri
                    )
                },
                modifier = Modifier.testTag("batch_tag_apply_button")
            ) {
                Text(stringResource(R.string.dialog_apply_all), color = CyberYellow, style = MaterialTheme.typography.labelLarge)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.dialog_cancel), color = MutedSteel, style = MaterialTheme.typography.labelLarge)
            }
        }
    )
}
