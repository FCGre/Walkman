package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import kotlin.math.roundToInt
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import com.example.ui.icons.WalkmanIcons
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.example.ui.components.VaultFastScroller
import com.example.ui.components.WalkmanEmptyOnboardingCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.example.R
import com.example.model.AudioTrack
import com.example.model.TrackPlayStat
import com.example.model.UserPlaylist
import com.example.ui.components.AnimatedMiniEqBars
import com.example.ui.components.CyberBadge
import com.example.ui.components.CyberMarqueeText
import com.example.ui.components.CyberModalDialog
import com.example.ui.components.CyberPanel
import com.example.ui.components.CyberPixelHeartButton
import com.example.ui.components.CyberTacticalButton
import com.example.ui.components.TrackBackdropBlurEffect
import com.example.ui.components.cyberCutShape
import com.example.ui.components.formatDurationShort
import com.example.ui.theme.BoneWhite
import com.example.ui.theme.ChassisDark
import com.example.ui.theme.CyberYellow
import com.example.ui.theme.KatanaCrimson
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.PanelElevated
import com.example.ui.theme.PanelSlate
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.VoidBlack

// VaultFilter, VaultSort, VaultBrowseMode, VaultGroupItem, and VaultQueryEngine live in VaultQueryEngine.kt

@Composable
fun VaultScreen(
    tracks: List<AudioTrack>,
    playlists: List<UserPlaylist>,
    playStats: Map<String, TrackPlayStat> = emptyMap(),
    currentTrackId: String?,
    isPlaying: Boolean,
    isScanning: Boolean,
    hasStoragePermission: Boolean,
    statusBanner: String?,
    onDismissStatusBanner: () -> Unit = {},
    onSearchFts: (suspend (String) -> List<AudioTrack>)? = null,
    onSelectTrack: (AudioTrack) -> Unit,
    onSelectTrackFromSubset: (List<AudioTrack>, AudioTrack) -> Unit,
    onPlayNext: (AudioTrack) -> Unit,
    onAddToQueue: (AudioTrack) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onRemoveImportedTrack: (AudioTrack) -> Unit,
    onDeleteTracks: (List<AudioTrack>) -> Unit = {},
    onCreatePlaylist: (String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onAddTrackToPlaylist: (String, String) -> Unit,
    onRemoveTrackFromPlaylist: (String, String) -> Unit,
    onAddTracksToQueue: (List<AudioTrack>) -> Unit = {},
    onAddTracksToPlaylist: (String, List<String>) -> Unit = { _, _ -> },
    onFavoriteTracks: (List<String>) -> Unit = {},
    onBatchEditTags: (List<AudioTrack>) -> Unit = {},
    onOpenBatchOnlineSync: (List<AudioTrack>) -> Unit = {},
    onImportM3u8Click: () -> Unit = {},
    onExportPlaylistM3u8: (UserPlaylist) -> Unit = {},
    onAttachLrcForTrack: (AudioTrack) -> Unit,
    onEditTrackTags: (AudioTrack) -> Unit = {},
    onOpenTrackDetails: (AudioTrack) -> Unit = {},
    onStartSmartRadio: (AudioTrack) -> Unit = {},
    onSaveSmartPlaylist: (com.example.data.SmartPlaylistKind, List<AudioTrack>) -> Unit = { _, _ -> },
    onOpenStats: () -> Unit = {},
    onRequestStorageOrRescan: () -> Unit,
    onImportFilesClick: () -> Unit,
    onScanFolderClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    var searchExpanded by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var showVaultActionsMenu by remember { mutableStateOf(false) }
    var activeFilter by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(VaultFilter.ALL) }
    var activeSmartKind by remember { mutableStateOf<com.example.data.SmartPlaylistKind?>(null) }
    var activeSort by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(VaultSort.RECENT) }
    var browseMode by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(VaultBrowseMode.TRACKS) }
    var selectedGroupKey by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    var folderTreeMode by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var folderTreePath by remember { mutableStateOf<List<String>>(emptyList()) }

    var multiSelectMode by remember { mutableStateOf(false) }
    var selectedTrackIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showBatchPlaylistPicker by remember { mutableStateOf(false) }

    var actionMenuTrack by remember { mutableStateOf<AudioTrack?>(null) }
    var pendingDeleteTracks by remember { mutableStateOf<List<AudioTrack>>(emptyList()) }
    var playlistPickerTrack by remember { mutableStateOf<AudioTrack?>(null) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    var showDuplicatesDialog by remember { mutableStateOf(false) }

    BackHandler(enabled = multiSelectMode) {
        multiSelectMode = false
        selectedTrackIds = emptySet()
    }

    BackHandler(enabled = !multiSelectMode && browseMode == VaultBrowseMode.FOLDERS && folderTreeMode && folderTreePath.isNotEmpty()) {
        folderTreePath = folderTreePath.dropLast(1)
    }

    BackHandler(enabled = !multiSelectMode && selectedGroupKey != null) {
        selectedGroupKey = null
    }

    val filteredTracks by produceState(
        initialValue = if (tracks.size <= VaultQueryEngine.ASYNC_OFFLOAD_THRESHOLD) {
            VaultQueryEngine.filterAndSortTracks(tracks, searchQuery, activeFilter, activeSort)
        } else {
            tracks
        },
        tracks,
        searchQuery,
        activeFilter,
        activeSort,
        onSearchFts
    ) {
        val trimmed = searchQuery.trim()
        value = if (tracks.size <= VaultQueryEngine.ASYNC_OFFLOAD_THRESHOLD && (trimmed.length < 2 || onSearchFts == null)) {
            VaultQueryEngine.filterAndSortTracks(tracks, searchQuery, activeFilter, activeSort)
        } else {
            val ftsPool = if (trimmed.length >= 2 && tracks.size > 200 && onSearchFts != null) {
                val ftsHits = runCatching { onSearchFts(trimmed) }.getOrNull()
                if (!ftsHits.isNullOrEmpty()) {
                    val trackById = tracks.associateBy { it.id }
                    ftsHits.mapNotNull { hit -> trackById[hit.id] }.ifEmpty { tracks }
                } else {
                    tracks
                }
            } else {
                tracks
            }
            withContext(Dispatchers.Default) {
                VaultQueryEngine.filterAndSortTracks(ftsPool, searchQuery, activeFilter, activeSort)
            }
        }
    }

    val smartCounts = remember(tracks, playStats) {
        com.example.data.SmartPlaylistKind.entries.associateWith { kind ->
            com.example.data.SmartPlaylistEngine.filter(kind, tracks, playStats).size
        }
    }
    val displayedTracks = remember(filteredTracks, activeSmartKind, playStats) {
        val kind = activeSmartKind
        if (kind == null) filteredTracks
        else com.example.data.SmartPlaylistEngine.filter(kind, filteredTracks, playStats)
    }

    val groups by produceState(
        initialValue = if (tracks.size <= VaultQueryEngine.ASYNC_OFFLOAD_THRESHOLD) {
            VaultQueryEngine.buildGroups(filteredTracks, playlists, tracks, playStats, browseMode)
        } else {
            emptyList()
        },
        filteredTracks,
        playlists,
        tracks,
        playStats,
        browseMode
    ) {
        value = if (tracks.size <= VaultQueryEngine.ASYNC_OFFLOAD_THRESHOLD) {
            VaultQueryEngine.buildGroups(filteredTracks, playlists, tracks, playStats, browseMode)
        } else {
            withContext(Dispatchers.Default) {
                VaultQueryEngine.buildGroups(filteredTracks, playlists, tracks, playStats, browseMode)
            }
        }
    }

    val activeGroup = remember(groups, selectedGroupKey) {
        selectedGroupKey?.let { key -> groups.firstOrNull { it.id == key } }
    }

    val losslessCount = remember(tracks) { tracks.count { it.isLossless } }
    val allFavoritesCount = remember(tracks) { tracks.count { it.isFavorite } }
    val favoriteTracks = remember(tracks, searchQuery, activeSort) {
        VaultQueryEngine.filterAndSortTracks(tracks, searchQuery, VaultFilter.FAVORITES, activeSort)
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val compactWidth = maxWidth < 420.dp
        val wideTablet = maxWidth >= 840.dp
        val showBannerInVault = statusBanner != null &&
            !statusBanner.startsWith("PLAYBACK SPEED", ignoreCase = true) &&
            !statusBanner.startsWith("VISUAL MODE", ignoreCase = true) &&
            !statusBanner.startsWith("HARDWARE TIER", ignoreCase = true)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = if (wideTablet) 1160.dp else 640.dp)
                .padding(horizontal = if (compactWidth) 10.dp else 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            // Streamlined Single-Row Vault Header (Title + Inline Count + 3 Unified Tactical Icons)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Text(
                        text = stringResource(R.string.vault_title),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = if (compactWidth) 18.5.sp else 21.sp
                        ),
                        color = CyberYellow,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (tracks.isNotEmpty()) {
                            if (losslessCount > 0) {
                                "${tracks.size} TRACKS  ·  $losslessCount LOSSLESS"
                            } else {
                                "${tracks.size} LOCAL TRACKS"
                            }
                        } else {
                            stringResource(R.string.vault_subtitle)
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = MutedSteel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val searchActive = searchExpanded || searchQuery.isNotEmpty()
                    val favoritesActive = browseMode == VaultBrowseMode.FAVORITES
                    val headerBtnShape = CutCornerShape(6.dp)

                    IconButton(
                        onClick = {
                            browseMode = if (favoritesActive) VaultBrowseMode.TRACKS else VaultBrowseMode.FAVORITES
                            selectedGroupKey = null
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("vault_quick_favorites_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(headerBtnShape)
                                .background(if (favoritesActive) KatanaCrimson else PanelElevated)
                                .border(
                                    1.dp,
                                    if (favoritesActive) BoneWhite else KatanaCrimson.copy(alpha = 0.7f),
                                    headerBtnShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (favoritesActive || allFavoritesCount > 0) WalkmanIcons.Favorite else WalkmanIcons.FavoriteBorder,
                                contentDescription = stringResource(R.string.vault_favorites_title),
                                tint = if (favoritesActive) BoneWhite else KatanaCrimson,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            if (searchExpanded) {
                                searchQuery = ""
                                searchExpanded = false
                            } else {
                                searchExpanded = true
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("vault_toggle_search_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(headerBtnShape)
                                .background(if (searchActive) CyberYellow else PanelElevated)
                                .border(
                                    1.dp,
                                    if (searchActive) BoneWhite else SteelBorder,
                                    headerBtnShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (searchExpanded) WalkmanIcons.Close else WalkmanIcons.Search,
                                contentDescription = stringResource(R.string.cd_vault_search),
                                tint = if (searchActive) VoidBlack else BoneWhite,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Box {
                        IconButton(
                            onClick = { showVaultActionsMenu = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("vault_actions_menu_button")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(headerBtnShape)
                                    .background(PanelElevated)
                                    .border(1.dp, CyberYellow.copy(alpha = 0.65f), headerBtnShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = WalkmanIcons.Add,
                                    contentDescription = stringResource(R.string.cd_vault_actions),
                                    tint = CyberYellow,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }

                        TrackBackdropBlurEffect(active = showVaultActionsMenu)
                        DropdownMenu(
                            expanded = showVaultActionsMenu,
                            onDismissRequest = { showVaultActionsMenu = false },
                            containerColor = ChassisDark,
                            modifier = Modifier.border(
                                1.dp,
                                CyberYellow.copy(alpha = 0.65f),
                                CutCornerShape(6.dp)
                            )
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = stringResource(
                                            if (hasStoragePermission) R.string.vault_action_rescan
                                            else R.string.vault_action_grant
                                        ),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = CyberYellow
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = WalkmanIcons.Refresh,
                                        contentDescription = null,
                                        tint = CyberYellow,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                onClick = {
                                    showVaultActionsMenu = false
                                    onRequestStorageOrRescan()
                                },
                                modifier = Modifier.testTag("vault_rescan_storage_button")
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = stringResource(R.string.vault_action_import_files),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = NeonCyan
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = WalkmanIcons.AudioFile,
                                        contentDescription = null,
                                        tint = NeonCyan,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                onClick = {
                                    showVaultActionsMenu = false
                                    onImportFilesClick()
                                },
                                modifier = Modifier.testTag("vault_import_files_button")
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = stringResource(R.string.vault_action_scan_folder),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = BoneWhite
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = WalkmanIcons.FolderOpen,
                                        contentDescription = null,
                                        tint = BoneWhite,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                onClick = {
                                    showVaultActionsMenu = false
                                    onScanFolderClick()
                                },
                                modifier = Modifier.testTag("vault_scan_folder_button")
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = stringResource(R.string.vault_action_import_m3u8),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = CyberYellow
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = WalkmanIcons.FileOpen,
                                        contentDescription = null,
                                        tint = CyberYellow,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                onClick = {
                                    showVaultActionsMenu = false
                                    onImportM3u8Click()
                                },
                                modifier = Modifier.testTag("vault_import_m3u8_button")
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = stringResource(R.string.vault_action_batch_sync),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = NeonCyan
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = WalkmanIcons.Refresh,
                                        contentDescription = null,
                                        tint = NeonCyan,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                onClick = {
                                    showVaultActionsMenu = false
                                    onOpenBatchOnlineSync(tracks)
                                },
                                modifier = Modifier.testTag("vault_batch_sync_button")
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = stringResource(R.string.vault_dups_title),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = CyberYellow
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = WalkmanIcons.AutoAwesome,
                                        contentDescription = null,
                                        tint = CyberYellow,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                onClick = {
                                    showVaultActionsMenu = false
                                    showDuplicatesDialog = true
                                },
                                modifier = Modifier.testTag("vault_find_duplicates_button")
                            )
                        }
                    }

                    IconButton(
                        onClick = onOpenStats,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("vault_open_stats_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(headerBtnShape)
                                .background(PanelElevated)
                                .border(1.dp, NeonCyan.copy(alpha = 0.6f), headerBtnShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = WalkmanIcons.BarChart,
                                contentDescription = "Listening Stats",
                                tint = NeonCyan,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Compact permission callout shown ONLY when storage access has not yet been granted
            if (!hasStoragePermission) {
                CyberTacticalButton(
                    onClick = onRequestStorageOrRescan,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp),
                    containerColor = CyberYellow,
                    borderColor = BoneWhite.copy(alpha = 0.7f),
                    cutSize = 7.dp,
                    testTag = "vault_grant_storage_banner_button"
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 8.dp)
                    ) {
                        Icon(
                            imageVector = WalkmanIcons.Refresh,
                            contentDescription = null,
                            tint = VoidBlack,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = stringResource(R.string.vault_grant_scan),
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                            color = VoidBlack,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            AnimatedVisibility(visible = isScanning) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp),
                    color = CyberYellow,
                    trackColor = SteelBorder,
                    gapSize = 0.dp
                )
            }

            // Collapsible Search Bar (zero vertical clutter until tapped)
            AnimatedVisibility(visible = searchExpanded && activeGroup == null) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vault_search_input"),
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.vault_search_placeholder),
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSteel
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = WalkmanIcons.Search,
                            contentDescription = null,
                            tint = NeonCyan
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    imageVector = WalkmanIcons.Close,
                                    contentDescription = "Clear search",
                                    tint = MutedSteel
                                )
                            }
                        }
                    },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = BoneWhite),
                    shape = cyberCutShape(8.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyberYellow,
                        unfocusedBorderColor = SteelBorder,
                        focusedContainerColor = ChassisDark,
                        unfocusedContainerColor = ChassisDark,
                        cursorColor = CyberYellow
                    )
                )
            }

            // Dismissible library status strip (hides unrelated Deck/Speed/Theme notices)
            AnimatedVisibility(visible = showBannerInVault) {
                statusBanner?.let { msg ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CutCornerShape(topEnd = 5.dp, bottomStart = 5.dp))
                            .background(PanelElevated.copy(alpha = 0.72f))
                            .border(1.dp, NeonCyan.copy(alpha = 0.35f), CutCornerShape(topEnd = 5.dp, bottomStart = 5.dp))
                            .padding(start = 8.dp, end = 2.dp, top = 3.dp, bottom = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = ">> $msg",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = NeonCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = onDismissStatusBanner,
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                imageVector = WalkmanIcons.Close,
                                contentDescription = "Dismiss notice",
                                tint = MutedSteel,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            }

            // Browse Mode Strip: TRACKS | ALBUMS | ARTISTS | FOLDERS | PLAYLISTS
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                VaultBrowseMode.entries.forEach { mode ->
                    val selected = browseMode == mode
                    val chipLabel = if (mode == VaultBrowseMode.FAVORITES) {
                        "${mode.label} ($allFavoritesCount)"
                    } else {
                        mode.label
                    }
                    VaultFilterChip(
                        label = chipLabel,
                        selected = selected,
                        onClick = {
                            browseMode = mode
                            selectedGroupKey = null
                        },
                        tag = "browse_${mode.name.lowercase()}"
                    )
                }
            }

            if (browseMode == VaultBrowseMode.TRACKS) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VaultFilter.entries.forEach { filter ->
                        VaultSecondaryFilterChip(
                            label = filter.label,
                            selected = activeFilter == filter,
                            onClick = { activeFilter = filter },
                            tag = "filter_${filter.name.lowercase()}"
                        )
                    }
                    VaultSecondaryFilterChip(
                        label = "SORT: ${activeSort.label}",
                        selected = activeSort != VaultSort.RECENT,
                        onClick = {
                            val all = VaultSort.entries
                            activeSort = all[(activeSort.ordinal + 1) % all.size]
                        },
                        tag = "vault_sort_cycle"
                    )
                    VaultSecondaryFilterChip(
                        label = if (multiSelectMode) "DONE" else "SELECT",
                        selected = multiSelectMode,
                        onClick = {
                            multiSelectMode = !multiSelectMode
                            if (!multiSelectMode) selectedTrackIds = emptySet()
                        },
                        tag = "vault_multi_select_toggle"
                    )
                }

                com.example.ui.components.VaultSmartPlaylistsStrip(
                    counts = smartCounts,
                    activeSmartKind = activeSmartKind,
                    onSelectKind = { activeSmartKind = it },
                    onSaveActiveAsPlaylist = { kind ->
                        if (displayedTracks.isNotEmpty()) {
                            onSaveSmartPlaylist(kind, displayedTracks)
                        }
                    }
                )

                // Multi-Select Tactical Batch Action Toolbar
                AnimatedVisibility(visible = multiSelectMode) {
                    val selCount = selectedTrackIds.size
                    val selectedTrackObjs = remember(selectedTrackIds, filteredTracks) {
                        filteredTracks.filter { it.id in selectedTrackIds }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CutCornerShape(topEnd = 6.dp, bottomStart = 6.dp))
                            .background(PanelElevated)
                            .border(1.dp, CyberYellow.copy(alpha = 0.72f), CutCornerShape(topEnd = 6.dp, bottomStart = 6.dp))
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("vault_batch_action_bar"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = "$selCount SEL",
                            style = MaterialTheme.typography.labelMedium,
                            color = CyberYellow,
                            modifier = Modifier.weight(1f)
                        )
                        VaultBatchMiniChip(
                            label = if (selCount == filteredTracks.size && filteredTracks.isNotEmpty()) "NONE" else "ALL",
                            accent = BoneWhite,
                            tag = "vault_batch_select_all"
                        ) {
                            selectedTrackIds = if (selCount == filteredTracks.size) {
                                emptySet()
                            } else {
                                filteredTracks.mapTo(LinkedHashSet()) { it.id }
                            }
                        }
                        VaultBatchMiniChip(
                            label = "QUEUE",
                            accent = NeonCyan,
                            enabled = selCount > 0,
                            tag = "vault_batch_queue"
                        ) {
                            onAddTracksToQueue(selectedTrackObjs)
                            multiSelectMode = false
                            selectedTrackIds = emptySet()
                        }
                        VaultBatchMiniChip(
                            label = "+PL",
                            accent = CyberYellow,
                            enabled = selCount > 0,
                            tag = "vault_batch_playlist"
                        ) {
                            showBatchPlaylistPicker = true
                        }
                        VaultBatchMiniChip(
                            label = "TAGS",
                            accent = NeonCyan,
                            enabled = selCount > 0,
                            tag = "vault_batch_edit_tags"
                        ) {
                            onBatchEditTags(selectedTrackObjs)
                            multiSelectMode = false
                            selectedTrackIds = emptySet()
                        }
                        VaultBatchMiniChip(
                            label = "FAV",
                            accent = KatanaCrimson,
                            enabled = selCount > 0,
                            tag = "vault_batch_favorite"
                        ) {
                            onFavoriteTracks(selectedTrackIds.toList())
                            multiSelectMode = false
                            selectedTrackIds = emptySet()
                        }
                        VaultBatchMiniChip(
                            label = stringResource(R.string.vault_batch_del),
                            accent = KatanaCrimson,
                            enabled = selCount > 0,
                            tag = "vault_batch_delete"
                        ) {
                            pendingDeleteTracks = selectedTrackObjs
                        }
                    }
                }

                HorizontalDivider(
                    thickness = 1.dp,
                    color = SteelBorder.copy(alpha = 0.45f)
                )

                if (tracks.isEmpty()) {
                    WalkmanEmptyOnboardingCard(
                        hasStoragePermission = hasStoragePermission,
                        onRequestPermissionOrRescan = onRequestStorageOrRescan,
                        onScanFolder = onScanFolderClick,
                        onImportFiles = onImportFilesClick
                    )
                } else if (displayedTracks.isEmpty()) {
                    VaultEmptyState(hasStoragePermission = hasStoragePermission)
                } else {
                    val trackListState = rememberLazyListState()
                    val fastScrollScope = rememberCoroutineScope()
                    val scrolling = trackListState.isScrollInProgress
                    val showScroller = displayedTracks.size >= 10
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        LazyColumn(
                            state = trackListState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                end = if (showScroller) 26.dp else 0.dp,
                                bottom = 10.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            itemsIndexed(
                                items = displayedTracks,
                                key = { _, t -> t.id },
                                contentType = { _, _ -> "track_row" }
                            ) { idx, track ->
                            val isCurrent = track.id == currentTrackId
                            val isSelected = track.id in selectedTrackIds
                            VaultTrackCard(
                                track = track,
                                isCurrent = isCurrent,
                                isPlaying = isCurrent && isPlaying && !scrolling,
                                compactWidth = compactWidth,
                                tapeIndex = idx + 1,
                                multiSelectMode = multiSelectMode,
                                isSelected = isSelected,
                                onClick = {
                                    if (multiSelectMode) {
                                        selectedTrackIds = if (isSelected) {
                                            selectedTrackIds - track.id
                                        } else {
                                            selectedTrackIds + track.id
                                        }
                                    } else {
                                        onSelectTrack(track)
                                    }
                                },
                                onLongClick = {
                                    multiSelectMode = true
                                    selectedTrackIds = selectedTrackIds + track.id
                                },
                                onToggleFavorite = { onToggleFavorite(track.id) },
                                onOpenActions = { actionMenuTrack = track },
                                onSwipePlayNext = { onPlayNext(track) },
                                modifier = Modifier.animateItem()
                            )
                        }
                        }
                        VaultFastScroller(
                            itemCount = displayedTracks.size,
                            listState = trackListState,
                            labelAtIndex = { idx ->
                                displayedTracks.getOrNull(idx)?.title.orEmpty()
                            },
                            onJumpToIndex = { idx ->
                                fastScrollScope.launch {
                                    trackListState.scrollToItem(idx)
                                }
                            },
                            modifier = Modifier.align(Alignment.CenterEnd)
                        )
                    }
                }
            } else if (browseMode == VaultBrowseMode.FAVORITES) {
                val totalFavMs = remember(favoriteTracks) { favoriteTracks.sumOf { it.durationMs } }
                val totalFavMin = (totalFavMs / 60_000L).coerceAtLeast(0L)
                CyberPanel(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vault_favorites_header"),
                    borderColor = KatanaCrimson.copy(alpha = 0.72f),
                    glowAccent = if (favoriteTracks.isNotEmpty()) KatanaCrimson else null,
                    cutSize = 8.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CutCornerShape(6.dp))
                                    .background(KatanaCrimson.copy(alpha = 0.18f))
                                    .border(1.dp, KatanaCrimson, CutCornerShape(6.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = WalkmanIcons.Favorite,
                                    contentDescription = null,
                                    tint = KatanaCrimson,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.vault_favorites_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = BoneWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${favoriteTracks.size} TRACKS // ${totalFavMin} MIN",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = KatanaCrimson,
                                    maxLines = 1
                                )
                            }
                        }

                        if (favoriteTracks.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CyberTacticalButton(
                                    onClick = {
                                        onSelectTrackFromSubset(favoriteTracks, favoriteTracks.first())
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(40.dp),
                                    containerColor = CyberYellow,
                                    borderColor = BoneWhite,
                                    cutSize = 6.dp,
                                    testTag = "vault_favorites_play_all"
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = WalkmanIcons.PlayArrow,
                                            contentDescription = null,
                                            tint = VoidBlack,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = stringResource(R.string.vault_btn_play),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = VoidBlack,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                                CyberTacticalButton(
                                    onClick = {
                                        val shuffled = favoriteTracks.shuffled()
                                        onSelectTrackFromSubset(shuffled, shuffled.first())
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(40.dp),
                                    containerColor = PanelElevated,
                                    borderColor = NeonCyan,
                                    cutSize = 6.dp,
                                    testTag = "vault_favorites_shuffle"
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = WalkmanIcons.Shuffle,
                                            contentDescription = null,
                                            tint = NeonCyan,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = stringResource(R.string.vault_favorites_shuffle),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = NeonCyan,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                                CyberTacticalButton(
                                    onClick = { onAddTracksToQueue(favoriteTracks) },
                                    modifier = Modifier.height(40.dp),
                                    containerColor = PanelElevated,
                                    borderColor = SteelBorder,
                                    cutSize = 6.dp,
                                    testTag = "vault_favorites_queue_all"
                                ) {
                                    Icon(
                                        imageVector = WalkmanIcons.QueueMusic,
                                        contentDescription = stringResource(R.string.vault_action_add_queue),
                                        tint = BoneWhite,
                                        modifier = Modifier
                                            .padding(horizontal = 10.dp)
                                            .size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (favoriteTracks.isEmpty()) {
                    CyberPanel(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vault_favorites_empty"),
                        borderColor = SteelBorder
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = WalkmanIcons.FavoriteBorder,
                                contentDescription = null,
                                tint = KatanaCrimson.copy(alpha = 0.7f),
                                modifier = Modifier.size(40.dp)
                            )
                            Text(
                                text = stringResource(R.string.vault_favorites_empty_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = CyberYellow
                            )
                            Text(
                                text = stringResource(R.string.vault_favorites_empty_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedSteel
                            )
                        }
                    }
                } else {
                    val favListState = rememberLazyListState()
                    val favScrollScope = rememberCoroutineScope()
                    val favScrolling = favListState.isScrollInProgress
                    val showFavScroller = favoriteTracks.size >= 10
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        LazyColumn(
                            state = favListState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                end = if (showFavScroller) 26.dp else 0.dp,
                                bottom = 10.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(
                                items = favoriteTracks,
                                key = { "fav_${it.id}" },
                                contentType = { "fav_track_row" }
                            ) { track ->
                                val isCurrent = track.id == currentTrackId
                                VaultTrackCard(
                                    track = track,
                                    isCurrent = isCurrent,
                                    isPlaying = isCurrent && isPlaying && !favScrolling,
                                    compactWidth = compactWidth,
                                    onClick = { onSelectTrackFromSubset(favoriteTracks, track) },
                                    onToggleFavorite = { onToggleFavorite(track.id) },
                                    onOpenActions = { actionMenuTrack = track },
                                    onSwipePlayNext = { onPlayNext(track) },
                                    modifier = Modifier.animateItem()
                                )
                            }
                        }
                        VaultFastScroller(
                            itemCount = favoriteTracks.size,
                            listState = favListState,
                            labelAtIndex = { idx ->
                                favoriteTracks.getOrNull(idx)?.title.orEmpty()
                            },
                            onJumpToIndex = { idx ->
                                favScrollScope.launch {
                                    favListState.scrollToItem(idx)
                                }
                            },
                            modifier = Modifier.align(Alignment.CenterEnd)
                        )
                    }
                }
            } else if (!wideTablet && activeGroup != null) {
                // Drill-Down View for Album / Artist / Folder / Playlist
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { selectedGroupKey = null },
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CutCornerShape(6.dp))
                            .background(PanelElevated)
                            .border(1.dp, SteelBorder, CutCornerShape(6.dp))
                            .testTag("vault_group_back")
                    ) {
                        Icon(
                            imageVector = WalkmanIcons.ArrowBack,
                            contentDescription = "Back to list",
                            tint = CyberYellow
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        CyberMarqueeText(
                            text = activeGroup.title.uppercase(),
                            style = MaterialTheme.typography.titleMedium,
                            color = CyberYellow
                        )
                        Text(
                            text = activeGroup.subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedSteel,
                            maxLines = 1
                        )
                    }
                    if (activeGroup.isPlaylist) {
                        val plObj = playlists.firstOrNull { it.id == activeGroup.id }
                        if (plObj != null) {
                            IconButton(
                                onClick = { onExportPlaylistM3u8(plObj) },
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CutCornerShape(6.dp))
                                    .background(PanelElevated)
                                    .border(1.dp, NeonCyan.copy(alpha = 0.7f), CutCornerShape(6.dp))
                                    .testTag("vault_group_export_m3u8")
                            ) {
                                Icon(
                                    imageVector = WalkmanIcons.Download,
                                    contentDescription = "Export M3U8 Playlist",
                                    tint = NeonCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    if (activeGroup.tracks.isNotEmpty()) {
                        CyberTacticalButton(
                            onClick = {
                                onSelectTrackFromSubset(activeGroup.tracks, activeGroup.tracks.first())
                            },
                            modifier = Modifier.height(38.dp),
                            containerColor = CyberYellow,
                            borderColor = BoneWhite,
                            cutSize = 6.dp,
                            testTag = "vault_group_play_all"
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = WalkmanIcons.PlayArrow,
                                    contentDescription = "Play All",
                                    tint = VoidBlack,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = stringResource(R.string.vault_btn_play),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = VoidBlack
                                )
                            }
                        }
                    }
                }

                if (activeGroup.tracks.isEmpty()) {
                    CyberPanel(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = SteelBorder
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = stringResource(R.string.vault_empty_playlist_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = CyberYellow
                            )
                            Text(
                                text = stringResource(R.string.vault_empty_playlist_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedSteel
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(bottom = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(
                            items = activeGroup.tracks,
                            key = { "${activeGroup.id}_${it.id}" },
                            contentType = { "vault_track" }
                        ) { track ->
                            val isCurrent = track.id == currentTrackId
                            VaultTrackCard(
                                track = track,
                                isCurrent = isCurrent,
                                isPlaying = isCurrent && isPlaying,
                                compactWidth = compactWidth,
                                onClick = { onSelectTrackFromSubset(activeGroup.tracks, track) },
                                onToggleFavorite = { onToggleFavorite(track.id) },
                                onOpenActions = { actionMenuTrack = track },
                                onSwipePlayNext = { onPlayNext(track) },
                                onRemoveFromPlaylist = if (activeGroup.isPlaylist) {
                                    { onRemoveTrackFromPlaylist(activeGroup.id, track.id) }
                                } else null,
                                modifier = Modifier.animateItem()
                            )
                        }
                    }
                }
            } else {
                // Grouped List View (Albums / Artists / Folders / Playlists)
                if (browseMode == VaultBrowseMode.FOLDERS) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        VaultSecondaryFilterChip(
                            label = "FLAT LIST",
                            selected = !folderTreeMode,
                            onClick = { folderTreeMode = false },
                            tag = "vault_folder_mode_flat"
                        )
                        VaultSecondaryFilterChip(
                            label = "FOLDER TREE",
                            selected = folderTreeMode,
                            onClick = { folderTreeMode = true },
                            tag = "vault_folder_mode_tree"
                        )
                    }
                }

                if (browseMode == VaultBrowseMode.FOLDERS && folderTreeMode) {
                    val treeLevel = remember(filteredTracks, folderTreePath) {
                        VaultQueryEngine.buildFolderTreeLevel(filteredTracks, folderTreePath)
                    }
                    // Breadcrumb Navigation + Play Folder Button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (folderTreePath.isNotEmpty()) {
                            IconButton(
                                onClick = { folderTreePath = folderTreePath.dropLast(1) },
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CutCornerShape(5.dp))
                                    .background(PanelElevated)
                                    .border(1.dp, SteelBorder, CutCornerShape(5.dp))
                                    .testTag("vault_tree_up_button")
                            ) {
                                Icon(
                                    imageVector = WalkmanIcons.ArrowBack,
                                    contentDescription = "Parent Folder",
                                    tint = CyberYellow,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.vault_storage_root),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (folderTreePath.isEmpty()) CyberYellow else NeonCyan,
                                modifier = Modifier
                                    .clickable { folderTreePath = emptyList() }
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                            folderTreePath.forEachIndexed { idx, seg ->
                                Text(text = "/", style = MaterialTheme.typography.labelSmall, color = MutedSteel)
                                Text(
                                    text = seg.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (idx == folderTreePath.lastIndex) CyberYellow else NeonCyan,
                                    modifier = Modifier
                                        .clickable { folderTreePath = folderTreePath.take(idx + 1) }
                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                )
                            }
                        }
                        if (treeLevel.recursiveTracks.isNotEmpty()) {
                            CyberTacticalButton(
                                onClick = {
                                    onSelectTrackFromSubset(treeLevel.recursiveTracks, treeLevel.recursiveTracks.first())
                                },
                                modifier = Modifier.height(34.dp),
                                containerColor = CyberYellow,
                                borderColor = BoneWhite,
                                cutSize = 5.dp,
                                testTag = "vault_tree_play_all"
                            ) {
                                Text(
                                    text = "PLAY (${treeLevel.recursiveTracks.size})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VoidBlack,
                                    modifier = Modifier.padding(horizontal = 8.dp)
                                )
                            }
                        }
                    }

                    if (treeLevel.childFolders.isEmpty() && treeLevel.directTracks.isEmpty()) {
                        VaultEmptyState(hasStoragePermission = hasStoragePermission)
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(bottom = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(
                                items = treeLevel.childFolders,
                                key = { "tree_dir_${it.fullSegments.joinToString("/")}" },
                                contentType = { "vault_folder_branch" }
                            ) { branch ->
                                CyberPanel(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { folderTreePath = branch.fullSegments }
                                        .testTag("vault_tree_branch_${branch.name}"),
                                    borderColor = NeonCyan.copy(alpha = 0.55f),
                                    cutSize = 7.dp
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = WalkmanIcons.Folder,
                                            contentDescription = null,
                                            tint = CyberYellow,
                                            modifier = Modifier.size(26.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            CyberMarqueeText(
                                                text = branch.name.uppercase(),
                                                style = MaterialTheme.typography.titleMedium,
                                                color = BoneWhite
                                            )
                                            val subLabel = if (branch.subfolderCount > 0) {
                                                "${branch.subfolderCount} SUBFOLDER(S) // ${branch.trackCount} TRK"
                                            } else {
                                                "${branch.trackCount} FILES // ${branch.losslessCount} LOSSLESS"
                                            }
                                            Text(
                                                text = subLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = NeonCyan,
                                                maxLines = 1
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                if (branch.recursiveTracks.isNotEmpty()) {
                                                    onSelectTrackFromSubset(branch.recursiveTracks, branch.recursiveTracks.first())
                                                }
                                            }
                                        ) {
                                            Icon(
                                                imageVector = WalkmanIcons.PlayArrow,
                                                contentDescription = "Play Folder",
                                                tint = CyberYellow
                                            )
                                        }
                                    }
                                }
                            }
                            items(
                                items = treeLevel.directTracks,
                                key = { "tree_trk_${it.id}" },
                                contentType = { "vault_track" }
                            ) { track ->
                                val isCurrent = track.id == currentTrackId
                                VaultTrackCard(
                                    track = track,
                                    isCurrent = isCurrent,
                                    isPlaying = isCurrent && isPlaying,
                                    compactWidth = compactWidth,
                                    onClick = { onSelectTrackFromSubset(treeLevel.directTracks, track) },
                                    onToggleFavorite = { onToggleFavorite(track.id) },
                                    onOpenActions = { actionMenuTrack = track },
                                    onSwipePlayNext = { onPlayNext(track) },
                                    modifier = Modifier.animateItem()
                                )
                            }
                        }
                    }
                } else if (wideTablet) {
                    val detailGroup = activeGroup ?: groups.firstOrNull()
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(0.42f)
                                .fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (browseMode == VaultBrowseMode.PLAYLISTS) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CyberTacticalButton(
                                        onClick = { showCreatePlaylistDialog = true },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(42.dp),
                                        containerColor = PanelElevated,
                                        borderColor = CyberYellow,
                                        cutSize = 8.dp,
                                        testTag = "vault_create_playlist_button"
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            modifier = Modifier.padding(horizontal = 6.dp)
                                        ) {
                                            Icon(
                                                imageVector = WalkmanIcons.Add,
                                                contentDescription = null,
                                                tint = CyberYellow,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = stringResource(R.string.vault_btn_new_playlist),
                                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                                                color = CyberYellow,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                    CyberTacticalButton(
                                        onClick = onImportM3u8Click,
                                        modifier = Modifier
                                            .weight(0.85f)
                                            .height(42.dp),
                                        containerColor = PanelElevated,
                                        borderColor = NeonCyan,
                                        cutSize = 8.dp,
                                        testTag = "vault_playlists_import_m3u8_button"
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            modifier = Modifier.padding(horizontal = 6.dp)
                                        ) {
                                            Icon(
                                                imageVector = WalkmanIcons.FileOpen,
                                                contentDescription = null,
                                                tint = NeonCyan,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = stringResource(R.string.vault_btn_import_m3u8),
                                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                                                color = NeonCyan,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                            }
                            if (groups.isEmpty()) {
                                VaultEmptyState(
                                    hasStoragePermission = hasStoragePermission,
                                    overrideTitle = if (browseMode == VaultBrowseMode.PLAYLISTS) "NO PLAYLISTS YET" else null,
                                    overrideHint = if (browseMode == VaultBrowseMode.PLAYLISTS) {
                                        "Create a custom playlist above, then add any tracks using the ⋮ menu."
                                    } else null
                                )
                            } else {
                                LazyColumn(
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(bottom = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(
                                        items = groups,
                                        key = { it.id },
                                        contentType = { "vault_group" }
                                    ) { group ->
                                        val isChosen = detailGroup?.id == group.id
                                        CyberPanel(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { selectedGroupKey = group.id }
                                                .testTag("vault_group_${group.id}"),
                                            borderColor = when {
                                                isChosen -> CyberYellow
                                                group.isSmart -> NeonCyan.copy(alpha = 0.65f)
                                                else -> SteelBorder
                                            },
                                            cutSize = 8.dp
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    CyberMarqueeText(
                                                        text = group.title.uppercase(),
                                                        style = MaterialTheme.typography.titleMedium,
                                                        color = if (isChosen) CyberYellow else BoneWhite
                                                    )
                                                    Text(
                                                        text = group.subtitle,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = NeonCyan,
                                                        maxLines = 1
                                                    )
                                                }
                                                if (group.isPlaylist) {
                                                    IconButton(
                                                        onClick = { onDeletePlaylist(group.id) },
                                                        modifier = Modifier.size(48.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = WalkmanIcons.DeleteOutline,
                                                            contentDescription = "Delete Playlist",
                                                            tint = KatanaCrimson,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Column(
                            modifier = Modifier
                                .weight(0.58f)
                                .fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (detailGroup != null) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        CyberMarqueeText(
                                            text = detailGroup.title.uppercase(),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = CyberYellow
                                        )
                                        Text(
                                            text = detailGroup.subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MutedSteel,
                                            maxLines = 1
                                        )
                                    }
                                    if (detailGroup.isPlaylist) {
                                        val plObj = playlists.firstOrNull { it.id == detailGroup.id }
                                        if (plObj != null) {
                                            IconButton(
                                                onClick = { onExportPlaylistM3u8(plObj) },
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .clip(CutCornerShape(6.dp))
                                                    .background(PanelElevated)
                                                    .border(1.dp, NeonCyan.copy(alpha = 0.7f), CutCornerShape(6.dp))
                                                    .testTag("vault_tablet_export_m3u8")
                                            ) {
                                                Icon(
                                                    imageVector = WalkmanIcons.Download,
                                                    contentDescription = "Export M3U8 Playlist",
                                                    tint = NeonCyan,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                    if (detailGroup.tracks.isNotEmpty()) {
                                        CyberTacticalButton(
                                            onClick = {
                                                onSelectTrackFromSubset(detailGroup.tracks, detailGroup.tracks.first())
                                            },
                                            modifier = Modifier.height(38.dp),
                                            containerColor = CyberYellow,
                                            borderColor = BoneWhite,
                                            cutSize = 6.dp,
                                            testTag = "vault_tablet_group_play_all"
                                        ) {
                                            Text(
                                                text = stringResource(R.string.vault_btn_play),
                                                style = MaterialTheme.typography.labelLarge,
                                                color = VoidBlack,
                                                modifier = Modifier.padding(horizontal = 12.dp)
                                            )
                                        }
                                    }
                                }
                                if (detailGroup.tracks.isEmpty()) {
                                    VaultEmptyState(
                                        hasStoragePermission = hasStoragePermission,
                                        overrideTitle = stringResource(R.string.vault_empty_playlist_title),
                                        overrideHint = stringResource(R.string.vault_empty_playlist_hint)
                                    )
                                } else {
                                    LazyColumn(
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(bottom = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        items(
                                            items = detailGroup.tracks,
                                            key = { "tab_${detailGroup.id}_${it.id}" },
                                            contentType = { "vault_track" }
                                        ) { track ->
                                            val isCurrent = track.id == currentTrackId
                                            VaultTrackCard(
                                                track = track,
                                                isCurrent = isCurrent,
                                                isPlaying = isCurrent && isPlaying,
                                                compactWidth = compactWidth,
                                                onClick = { onSelectTrackFromSubset(detailGroup.tracks, track) },
                                                onToggleFavorite = { onToggleFavorite(track.id) },
                                                onOpenActions = { actionMenuTrack = track },
                                                onSwipePlayNext = { onPlayNext(track) },
                                                onRemoveFromPlaylist = if (detailGroup.isPlaylist) {
                                                    { onRemoveTrackFromPlaylist(detailGroup.id, track.id) }
                                                } else null,
                                                modifier = Modifier.animateItem()
                                            )
                                        }
                                    }
                                }
                            } else {
                                VaultEmptyState(hasStoragePermission = hasStoragePermission)
                            }
                        }
                    }
                } else {
                if (browseMode == VaultBrowseMode.PLAYLISTS) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CyberTacticalButton(
                            onClick = { showCreatePlaylistDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp),
                            containerColor = PanelElevated,
                            borderColor = CyberYellow,
                            cutSize = 8.dp,
                            testTag = "vault_create_playlist_button"
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.padding(horizontal = 6.dp)
                            ) {
                                Icon(
                                    imageVector = WalkmanIcons.Add,
                                    contentDescription = null,
                                    tint = CyberYellow,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = stringResource(R.string.vault_btn_new_playlist),
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                                    color = CyberYellow,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                        CyberTacticalButton(
                            onClick = onImportM3u8Click,
                            modifier = Modifier
                                .weight(0.85f)
                                .height(42.dp),
                            containerColor = PanelElevated,
                            borderColor = NeonCyan,
                            cutSize = 8.dp,
                            testTag = "vault_playlists_import_m3u8_button"
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.padding(horizontal = 6.dp)
                            ) {
                                Icon(
                                    imageVector = WalkmanIcons.FileOpen,
                                    contentDescription = null,
                                    tint = NeonCyan,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = stringResource(R.string.vault_btn_import_m3u8),
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                                    color = NeonCyan,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }

                if (groups.isEmpty()) {
                    VaultEmptyState(
                        hasStoragePermission = hasStoragePermission,
                        overrideTitle = if (browseMode == VaultBrowseMode.PLAYLISTS) "NO PLAYLISTS YET" else null,
                        overrideHint = if (browseMode == VaultBrowseMode.PLAYLISTS) {
                            "Create a custom playlist above, then add any tracks using the ⋮ menu."
                        } else null
                    )
                } else {
                    @Suppress("UNUSED_VARIABLE")
                    val groupIcon: ImageVector = when (browseMode) {
                        VaultBrowseMode.ALBUMS -> WalkmanIcons.Album
                        VaultBrowseMode.ARTISTS -> WalkmanIcons.Person
                        VaultBrowseMode.FOLDERS -> WalkmanIcons.Folder
                        VaultBrowseMode.PLAYLISTS -> WalkmanIcons.PlaylistPlay
                        else -> WalkmanIcons.LibraryMusic
                    }

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(bottom = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(
                            items = groups,
                            key = { it.id },
                            contentType = { "vault_group" }
                        ) { group ->
                            CyberPanel(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedGroupKey = group.id }
                                    .testTag("vault_group_${group.id}"),
                                borderColor = if (group.isSmart) NeonCyan.copy(alpha = 0.65f) else SteelBorder,
                                cutSize = 8.dp
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(cyberCutShape(6.dp))
                                            .background(PanelElevated)
                                            .border(
                                                1.dp,
                                                if (group.isSmart) NeonCyan.copy(alpha = 0.75f) else CyberYellow.copy(alpha = 0.55f),
                                                cyberCutShape(6.dp)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (!group.isSmart) {
                                            if (group.artworkUri != null) {
                                                val ctx = LocalContext.current
                                                val req = remember(group.artworkUri) {
                                                    ImageRequest.Builder(ctx)
                                                        .data(group.artworkUri)
                                                        .size(160)
                                                        .build()
                                                }
                                                AsyncImage(
                                                    model = req,
                                                    contentDescription = null,
                                                    error = painterResource(id = R.drawable.img_walkman_cover_thumb),
                                                    placeholder = painterResource(id = R.drawable.img_walkman_cover_thumb),
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            } else {
                                                Image(
                                                    painter = painterResource(id = R.drawable.img_walkman_cover_thumb),
                                                    contentDescription = null,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            }
                                        } else {
                                            Icon(
                                                imageVector = WalkmanIcons.AutoAwesome,
                                                contentDescription = null,
                                                tint = NeonCyan,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        CyberMarqueeText(
                                            text = group.title.uppercase(),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = BoneWhite
                                        )
                                        Text(
                                            text = group.subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = NeonCyan,
                                            maxLines = 1
                                        )
                                    }

                                    if (group.tracks.isNotEmpty()) {
                                        IconButton(
                                            onClick = { onSelectTrackFromSubset(group.tracks, group.tracks.first()) },
                                            modifier = Modifier.size(40.dp)
                                        ) {
                                            Icon(
                                                imageVector = WalkmanIcons.PlayArrow,
                                                contentDescription = "Play Group",
                                                tint = CyberYellow
                                            )
                                        }
                                    }

                                    if (group.isPlaylist) {
                                        val plObj = playlists.firstOrNull { it.id == group.id }
                                        if (plObj != null) {
                                            IconButton(
                                                onClick = { onExportPlaylistM3u8(plObj) },
                                                modifier = Modifier
                                                    .size(38.dp)
                                                    .testTag("export_m3u8_${group.id}")
                                            ) {
                                                Icon(
                                                    imageVector = WalkmanIcons.Download,
                                                    contentDescription = "Export M3U8",
                                                    tint = NeonCyan,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = { onDeletePlaylist(group.id) },
                                            modifier = Modifier.size(38.dp)
                                        ) {
                                            Icon(
                                                imageVector = WalkmanIcons.DeleteOutline,
                                                contentDescription = "Delete Playlist",
                                                tint = KatanaCrimson
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                }
            }
        }
    }

    // Create New Playlist Dialog
    if (showCreatePlaylistDialog) {
        CyberModalDialog(
            onDismissRequest = { showCreatePlaylistDialog = false },
            accentColor = CyberYellow,
            secondaryAccent = NeonCyan,
            title = {
                Text(
                    text = stringResource(R.string.dialog_new_playlist_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = CyberYellow
                )
            },
            content = {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    singleLine = true,
                    placeholder = { Text("e.g. NIGHT RUN FLAC", color = MutedSteel) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyberYellow,
                        unfocusedBorderColor = SteelBorder,
                        focusedTextColor = BoneWhite,
                        unfocusedTextColor = BoneWhite
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_playlist_name_input")
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newPlaylistName.isNotBlank()) {
                            onCreatePlaylist(newPlaylistName)
                            newPlaylistName = ""
                            showCreatePlaylistDialog = false
                        }
                    }
                ) {
                    Text(stringResource(R.string.dialog_create), color = CyberYellow, style = MaterialTheme.typography.labelLarge)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreatePlaylistDialog = false }) {
                    Text(stringResource(R.string.dialog_cancel), color = MutedSteel, style = MaterialTheme.typography.labelLarge)
                }
            }
        )
    }

    if (showDuplicatesDialog) {
        val dupGroups = remember(tracks) { com.example.data.DuplicateTrackFinder.findGroups(tracks) }
        com.example.ui.components.VaultDuplicatesDialog(
            groups = dupGroups,
            onDeleteExtras = { extras ->
                pendingDeleteTracks = extras
                showDuplicatesDialog = false
            },
            onPlayTrack = { tr ->
                onSelectTrack(tr)
                showDuplicatesDialog = false
            },
            onDismiss = { showDuplicatesDialog = false }
        )
    }

    // Track Tactical Action Menu Dialog
    actionMenuTrack?.let { track ->
        CyberModalDialog(
            onDismissRequest = { actionMenuTrack = null },
            accentColor = CyberYellow,
            secondaryAccent = NeonCyan,
            title = {
                Text(
                    text = track.title.uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    color = CyberYellow,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            content = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TrackActionRow(
                        icon = WalkmanIcons.PlaylistPlay,
                        label = stringResource(R.string.vault_action_play_next),
                        accent = CyberYellow
                    ) {
                        onPlayNext(track)
                        actionMenuTrack = null
                    }
                    TrackActionRow(
                        icon = WalkmanIcons.QueueMusic,
                        label = stringResource(R.string.vault_action_add_queue),
                        accent = NeonCyan
                    ) {
                        onAddToQueue(track)
                        actionMenuTrack = null
                    }
                    TrackActionRow(
                        icon = WalkmanIcons.Shuffle,
                        label = stringResource(R.string.vault_radio_seed),
                        accent = CyberYellow
                    ) {
                        onStartSmartRadio(track)
                        actionMenuTrack = null
                    }
                    TrackActionRow(
                        icon = WalkmanIcons.PlaylistAdd,
                        label = stringResource(R.string.vault_action_add_playlist),
                        accent = BoneWhite
                    ) {
                        playlistPickerTrack = track
                        actionMenuTrack = null
                    }
                    TrackActionRow(
                        icon = WalkmanIcons.Lyrics,
                        label = stringResource(R.string.vault_action_attach_lrc),
                        accent = NeonCyan
                    ) {
                        onAttachLrcForTrack(track)
                        actionMenuTrack = null
                    }
                    TrackActionRow(
                        icon = WalkmanIcons.Edit,
                        label = stringResource(R.string.vault_action_edit_tags),
                        accent = CyberYellow
                    ) {
                        onEditTrackTags(track)
                        actionMenuTrack = null
                    }
                    TrackActionRow(
                        icon = WalkmanIcons.Info,
                        label = stringResource(R.string.vault_action_details),
                        accent = NeonCyan
                    ) {
                        onOpenTrackDetails(track)
                        actionMenuTrack = null
                    }
                    TrackActionRow(
                        icon = WalkmanIcons.Info,
                        label = stringResource(R.string.vault_action_details),
                        accent = NeonCyan
                    ) {
                        onOpenTrackDetails(track)
                        actionMenuTrack = null
                    }
                    if (track.id.startsWith("local_")) {
                        TrackActionRow(
                            icon = WalkmanIcons.Close,
                            label = stringResource(R.string.vault_action_remove_import),
                            accent = MutedSteel
                        ) {
                            onRemoveImportedTrack(track)
                            actionMenuTrack = null
                        }
                    }
                    TrackActionRow(
                        icon = WalkmanIcons.DeleteOutline,
                        label = stringResource(R.string.vault_action_delete_device),
                        accent = KatanaCrimson
                    ) {
                        pendingDeleteTracks = listOf(track)
                        actionMenuTrack = null
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { actionMenuTrack = null }) {
                    Text(stringResource(R.string.dialog_close), color = MutedSteel, style = MaterialTheme.typography.labelLarge)
                }
            }
        )
    }

    // Blurred Confirmation Modal for Permanent Audio Track Deletion
    if (pendingDeleteTracks.isNotEmpty()) {
        val deleteTargets = pendingDeleteTracks
        val message = when {
            deleteTargets.size == 1 && deleteTargets.first().isCueChapter ->
                stringResource(R.string.vault_delete_confirm_cue, deleteTargets.first().title)
            deleteTargets.size == 1 ->
                stringResource(R.string.vault_delete_confirm_single, deleteTargets.first().title)
            else ->
                stringResource(R.string.vault_delete_confirm_multi, deleteTargets.size)
        }
        CyberModalDialog(
            onDismissRequest = { pendingDeleteTracks = emptyList() },
            accentColor = KatanaCrimson,
            secondaryAccent = CyberYellow,
            title = {
                Text(
                    text = stringResource(R.string.vault_delete_confirm_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = KatanaCrimson
                )
            },
            content = {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = BoneWhite
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteTracks(deleteTargets)
                        pendingDeleteTracks = emptyList()
                        multiSelectMode = false
                        selectedTrackIds = emptySet()
                    },
                    modifier = Modifier.testTag("vault_confirm_delete_button")
                ) {
                    Text(
                        text = stringResource(R.string.dialog_delete),
                        color = KatanaCrimson,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteTracks = emptyList() }) {
                    Text(
                        text = stringResource(R.string.dialog_cancel),
                        color = MutedSteel,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        )
    }

    // Pick Playlist Dialog
    playlistPickerTrack?.let { track ->
        CyberModalDialog(
            onDismissRequest = { playlistPickerTrack = null },
            accentColor = CyberYellow,
            secondaryAccent = NeonCyan,
            title = {
                Text(stringResource(R.string.vault_add_to_playlist), style = MaterialTheme.typography.titleMedium, color = CyberYellow)
            },
            content = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (playlists.isEmpty()) {
                        Text(
                            text = stringResource(R.string.vault_no_playlists),
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSteel
                        )
                    } else {
                        playlists.forEach { pl ->
                            TrackActionRow(
                                icon = WalkmanIcons.PlaylistPlay,
                                label = "${pl.name.uppercase()} (${pl.trackIds.size})",
                                accent = CyberYellow
                            ) {
                                onAddTrackToPlaylist(pl.id, track.id)
                                playlistPickerTrack = null
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    TrackActionRow(
                        icon = WalkmanIcons.Add,
                        label = stringResource(R.string.vault_create_new_playlist),
                        accent = NeonCyan
                    ) {
                        playlistPickerTrack = null
                        showCreatePlaylistDialog = true
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { playlistPickerTrack = null }) {
                    Text(stringResource(R.string.dialog_cancel), color = MutedSteel, style = MaterialTheme.typography.labelLarge)
                }
            }
        )
    }

    // Batch Add-to-Playlist Dialog for Multi-Select
    if (showBatchPlaylistPicker) {
        CyberModalDialog(
            onDismissRequest = { showBatchPlaylistPicker = false },
            accentColor = CyberYellow,
            secondaryAccent = NeonCyan,
            title = {
                Text(
                    text = stringResource(R.string.vault_add_n_to_playlist, selectedTrackIds.size),
                    style = MaterialTheme.typography.titleMedium,
                    color = CyberYellow
                )
            },
            content = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (playlists.isEmpty()) {
                        Text(
                            text = stringResource(R.string.vault_no_playlists),
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSteel
                        )
                    } else {
                        playlists.forEach { pl ->
                            TrackActionRow(
                                icon = WalkmanIcons.PlaylistPlay,
                                label = "${pl.name.uppercase()} (${pl.trackIds.size})",
                                accent = CyberYellow
                            ) {
                                onAddTracksToPlaylist(pl.id, selectedTrackIds.toList())
                                showBatchPlaylistPicker = false
                                multiSelectMode = false
                                selectedTrackIds = emptySet()
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    TrackActionRow(
                        icon = WalkmanIcons.Add,
                        label = stringResource(R.string.vault_create_new_playlist),
                        accent = NeonCyan
                    ) {
                        showBatchPlaylistPicker = false
                        showCreatePlaylistDialog = true
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showBatchPlaylistPicker = false }) {
                    Text(stringResource(R.string.dialog_cancel), color = MutedSteel, style = MaterialTheme.typography.labelLarge)
                }
            }
        )
    }
}

@Composable
private fun VaultBatchMiniChip(
    label: String,
    accent: androidx.compose.ui.graphics.Color,
    tag: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val shape = CutCornerShape(4.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (enabled) accent.copy(alpha = 0.16f) else ChassisDark)
            .border(1.dp, if (enabled) accent else SteelBorder.copy(alpha = 0.4f), shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 5.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
            color = if (enabled) accent else MutedSteel.copy(alpha = 0.5f),
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun TrackActionRow(
    icon: ImageVector,
    label: String,
    accent: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CutCornerShape(4.dp))
            .background(PanelElevated)
            .border(1.dp, SteelBorder, CutCornerShape(4.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = accent
        )
    }
}

@Composable
private fun VaultEmptyState(
    hasStoragePermission: Boolean,
    overrideTitle: String? = null,
    overrideHint: String? = null
) {
    CyberPanel(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        borderColor = SteelBorder
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = WalkmanIcons.LibraryMusic,
                contentDescription = null,
                tint = CyberYellow,
                modifier = Modifier.size(36.dp)
            )
            Text(
                text = overrideTitle ?: if (hasStoragePermission) {
                    stringResource(R.string.vault_empty_title)
                } else {
                    stringResource(R.string.vault_permission_required_title)
                },
                style = MaterialTheme.typography.headlineMedium,
                color = BoneWhite
            )
            Text(
                text = overrideHint ?: if (hasStoragePermission) {
                    stringResource(R.string.vault_empty_hint)
                } else {
                    stringResource(R.string.vault_permission_required_hint)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MutedSteel
            )
        }
    }
}

@Composable
private fun VaultFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    val shape = CutCornerShape(topEnd = 6.dp, bottomStart = 6.dp)
    Box(
        modifier = Modifier
            .height(34.dp)
            .clip(shape)
            .background(if (selected) CyberYellow else PanelSlate)
            .border(1.dp, if (selected) BoneWhite else SteelBorder, shape)
            .clickable(onClick = onClick)
            .testTag(tag)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) VoidBlack else BoneWhite
        )
    }
}

@Composable
private fun VaultSecondaryFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    val shape = CutCornerShape(topEnd = 5.dp, bottomStart = 5.dp)
    Box(
        modifier = Modifier
            .height(28.dp)
            .clip(shape)
            .background(if (selected) NeonCyan.copy(alpha = 0.2f) else ChassisDark)
            .border(
                1.dp,
                if (selected) NeonCyan else SteelBorder.copy(alpha = 0.7f),
                shape
            )
            .clickable(onClick = onClick)
            .testTag(tag)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = if (selected) NeonCyan else MutedSteel,
            maxLines = 1,
            softWrap = false
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VaultTrackCard(
    track: AudioTrack,
    isCurrent: Boolean,
    isPlaying: Boolean,
    compactWidth: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenActions: () -> Unit,
    multiSelectMode: Boolean = false,
    isSelected: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    onRemoveFromPlaylist: (() -> Unit)? = null,
    onSwipePlayNext: (() -> Unit)? = null,
    tapeIndex: Int? = null,
    modifier: Modifier = Modifier
) {
    val coverSize = if (compactWidth) 44.dp else 50.dp
    val actionBtnSize = if (compactWidth) 36.dp else 40.dp
    val scope = rememberCoroutineScope()
    val haptics = com.example.ui.components.rememberCyberHaptics()
    val offsetX = remember(track.id) { Animatable(0f) }
    val swipeThresholdPx = 148f
    var thresholdCrossed by remember(track.id) { mutableStateOf(false) }

    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val swipeDir = if (isRtl) -1f else 1f
    val progressPx = offsetX.value * swipeDir

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(cyberCutShape(9.dp))
    ) {
        if (onSwipePlayNext != null && progressPx > 2f) {
            val ready = progressPx >= swipeThresholdPx
            Row(
                modifier = Modifier
                    .matchParentSize()
                    .background(if (ready) NeonCyan.copy(alpha = 0.28f) else NeonCyan.copy(alpha = 0.12f))
                    .border(
                        1.dp,
                        if (ready) NeonCyan else NeonCyan.copy(alpha = 0.45f),
                        cyberCutShape(9.dp)
                    )
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.Start)
            ) {
                Icon(
                    imageVector = WalkmanIcons.QueueMusic,
                    contentDescription = null,
                    tint = if (ready) CyberYellow else NeonCyan,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(R.string.vault_swipe_play_next),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = if (ready) CyberYellow else NeonCyan,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        CyberPanel(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .draggable(
                    orientation = Orientation.Horizontal,
                    enabled = onSwipePlayNext != null && !multiSelectMode,
                    state = rememberDraggableState { delta ->
                        val nextProgress = (progressPx + delta * swipeDir).coerceIn(0f, swipeThresholdPx + 56f)
                        val nextOffset = nextProgress * swipeDir
                        if (nextProgress >= swipeThresholdPx && !thresholdCrossed) {
                            thresholdCrossed = true
                            haptics.click()
                        } else if (nextProgress < swipeThresholdPx && thresholdCrossed) {
                            thresholdCrossed = false
                        }
                        scope.launch { offsetX.snapTo(nextOffset) }
                    },
                    onDragStopped = {
                        val trigger = (offsetX.value * swipeDir) >= swipeThresholdPx
                        thresholdCrossed = false
                        if (trigger && onSwipePlayNext != null) {
                            haptics.transportSnap()
                            onSwipePlayNext()
                        }
                        scope.launch {
                            offsetX.animateTo(0f, animationSpec = spring(stiffness = 520f))
                        }
                    }
                )
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick
                )
                .testTag("track_card_${track.id}"),
            borderColor = when {
                isSelected -> NeonCyan
                isCurrent -> CyberYellow
                else -> SteelBorder
            },
            glowAccent = when {
                isSelected -> NeonCyan
                isCurrent -> CyberYellow
                else -> null
            },
            pulseBorder = isCurrent && isPlaying,
            cutSize = 9.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (compactWidth) 7.dp else 9.dp)
            ) {
                if (multiSelectMode) {
                    Icon(
                        imageVector = if (isSelected) WalkmanIcons.CheckBox else WalkmanIcons.CheckBoxOutlineBlank,
                        contentDescription = stringResource(if (isSelected) R.string.cd_selected else R.string.cd_not_selected),
                        tint = if (isSelected) NeonCyan else MutedSteel,
                        modifier = Modifier.size(22.dp)
                    )
                }
            Box(
                modifier = Modifier
                    .size(coverSize)
                    .clip(cyberCutShape(7.dp))
                    .border(
                        1.dp,
                        if (isCurrent) CyberYellow else SteelBorder,
                        cyberCutShape(7.dp)
                    )
            ) {
                if (track.artworkUri != null) {
                    val ctx = LocalContext.current
                    val req = remember(track.artworkUri) {
                        ImageRequest.Builder(ctx)
                            .data(track.artworkUri)
                            .size(160)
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
                if (isCurrent) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(VoidBlack.copy(alpha = 0.58f)),
                        contentAlignment = Alignment.Center
                    ) {
                        AnimatedMiniEqBars(isPlaying = isPlaying, accentColor = CyberYellow)
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                CyberMarqueeText(
                    text = track.title.uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isCurrent) CyberYellow else BoneWhite
                )
                CyberMarqueeText(
                    text = track.artist,
                    style = MaterialTheme.typography.titleSmall,
                    color = MutedSteel
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (com.example.ui.theme.NeoThemeState.isIdroidMode && tapeIndex != null) {
                        CyberBadge(
                            label = String.format(java.util.Locale.US, "TAPE %02d", tapeIndex.coerceAtMost(999)),
                            accentColor = NeonCyan
                        )
                    }
                    CyberBadge(
                        label = if (track.isCueChapter) "${track.formatLabel} CUE" else track.formatLabel,
                        accentColor = if (track.isLossless) NeonCyan else CyberYellow
                    )
                    Text(
                        text = buildString {
                            if (track.bitDepth > 0) append("${track.bitDepth}B/")
                            append("${track.sampleRateHz / 1000}K")
                            append(" • ${formatDurationShort(track.durationMs)}")
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MutedSteel,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                CyberPixelHeartButton(
                    isFavorite = track.isFavorite,
                    onClick = onToggleFavorite,
                    heartSize = 18.dp,
                    touchSize = actionBtnSize
                )
                if (onRemoveFromPlaylist != null) {
                    IconButton(
                        onClick = onRemoveFromPlaylist,
                        modifier = Modifier.size(actionBtnSize)
                    ) {
                        Icon(
                            imageVector = WalkmanIcons.Close,
                            contentDescription = stringResource(R.string.cd_remove_playlist),
                            tint = KatanaCrimson,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                } else {
                    IconButton(
                        onClick = onOpenActions,
                        modifier = Modifier
                            .size(actionBtnSize)
                            .testTag("track_more_${track.id}")
                    ) {
                        Icon(
                            imageVector = WalkmanIcons.MoreVert,
                            contentDescription = stringResource(R.string.cd_track_options),
                            tint = BoneWhite,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
        }
    }
}
