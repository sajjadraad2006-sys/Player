package dev.auralis.studio.ui.experience.bitchord

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.auralis.studio.core.model.MoodGenreCard
import dev.auralis.studio.core.model.SharedUrlResolution
import dev.auralis.studio.core.model.Track
import dev.auralis.studio.online.CanonicalRecording
import dev.auralis.studio.online.OnlinePlaylist

enum class BitChordSearchScope(val label: String) {
    ALL("All"),
    SONGS("Songs"),
    LIBRARY("Library"),
    GO_TO_LINK("Go to link"),
}

@Composable
fun BitChordSearchScreen(
    query: String,
    localResults: List<Track>,
    onlineResults: List<CanonicalRecording>,
    onlinePlaylists: List<OnlinePlaylist>,
    recentSearches: List<String>,
    moodCards: List<MoodGenreCard>,
    isSearchingOnline: Boolean,
    isSearchingMore: Boolean,
    hasMoreOnline: Boolean,
    providerFailures: Int,
    sharedUrlResolution: SharedUrlResolution?,
    isResolvingUrl: Boolean,
    activeTrackUri: String?,
    isPlaying: Boolean,
    favorites: Set<String>,
    downloadedUris: Set<String>,
    listState: LazyListState = rememberLazyListState(),
    bottomPadding: Dp = 150.dp,
    onQueryChange: (String) -> Unit,
    onSubmitSearch: (String) -> Unit,
    onRetryOnline: () -> Unit,
    onLoadMoreOnline: () -> Unit,
    onRemoveRecentSearch: (String) -> Unit,
    onClearRecentSearches: () -> Unit,
    onPlayLocalTrack: (Track, List<Track>) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onPlayOnlineTrack: (CanonicalRecording) -> Unit,
    onDownloadOnlineTrack: (CanonicalRecording) -> Unit,
    onPlayOnlinePlaylist: (OnlinePlaylist) -> Unit,
    onResolveSharedUrl: (String, Boolean) -> Unit,
) {
    val colors = LocalBitChordColors.current
    val focusManager = LocalFocusManager.current
    var scope by rememberSaveable { mutableStateOf(BitChordSearchScope.ALL) }
    var linkInput by rememberSaveable { mutableStateOf("") }

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (spoken.isNotBlank()) {
                scope = BitChordSearchScope.ALL
                onQueryChange(spoken)
                onSubmitSearch(spoken)
            }
        }
    }

    val shouldLoadMore by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val total = layoutInfo.totalItemsCount
            val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 4 && lastVisible >= total - 3
        }
    }

    LaunchedEffect(shouldLoadMore, query, scope, hasMoreOnline, isSearchingOnline, isSearchingMore) {
        if (shouldLoadMore &&
            query.isNotBlank() &&
            scope != BitChordSearchScope.LIBRARY &&
            scope != BitChordSearchScope.GO_TO_LINK &&
            hasMoreOnline &&
            !isSearchingOnline &&
            !isSearchingMore
        ) {
            onLoadMoreOnline()
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
        contentPadding = PaddingValues(top = 104.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Segmented Control
        item(key = "search_segmented") {
            PillSegmentedControl(
                options = BitChordSearchScope.entries,
                selected = scope,
                labelOf = { it.label },
                onSelect = { scope = it },
                modifier = Modifier.padding(horizontal = BitChordDimens.PageGutter),
            )
        }

        if (scope == BitChordSearchScope.GO_TO_LINK) {
            item(key = "search_link_resolver") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = BitChordDimens.PageGutter),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    BitChordSearchField(
                        value = linkInput,
                        placeholder = "Paste YouTube, playlist, or audio stream link...",
                        onValueChange = { linkInput = it },
                        onSearch = {
                            focusManager.clearFocus()
                            onResolveSharedUrl(linkInput, false)
                        },
                        onVoiceClick = null,
                        leadingIcon = Icons.Rounded.Link,
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                focusManager.clearFocus()
                                onResolveSharedUrl(linkInput, false)
                            },
                            enabled = linkInput.isNotBlank() && !isResolvingUrl,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accentRed,
                                contentColor = Color.White,
                            ),
                            shape = BitChordShapes.SquirclePill,
                            modifier = Modifier.weight(1f),
                        ) {
                            if (isResolvingUrl) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                            }
                            Text("Inspect Link")
                        }

                        OutlinedButton(
                            onClick = {
                                focusManager.clearFocus()
                                onResolveSharedUrl(linkInput, true)
                            },
                            enabled = linkInput.isNotBlank() && !isResolvingUrl,
                            shape = BitChordShapes.SquirclePill,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Play Now")
                        }
                    }

                    if (sharedUrlResolution != null) {
                        SharedUrlResolutionCard(
                            resolution = sharedUrlResolution,
                            onPlayNow = { onResolveSharedUrl(sharedUrlResolution.rawUrl, true) },
                        )
                    }
                }
            }
        } else {
            // Search input field + Voice search button
            item(key = "search_field") {
                BitChordSearchField(
                    value = query,
                    placeholder = if (scope == BitChordSearchScope.LIBRARY) {
                        "Filter your local songs, albums, artists"
                    } else {
                        "Artists, Songs, Lyrics, and More"
                    },
                    onValueChange = onQueryChange,
                    onSearch = {
                        focusManager.clearFocus()
                        onSubmitSearch(query)
                    },
                    onVoiceClick = {
                        runCatching {
                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                putExtra(
                                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                                )
                                putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak song, artist, or mood")
                            }
                            voiceLauncher.launch(intent)
                        }
                    },
                    modifier = Modifier.padding(horizontal = BitChordDimens.PageGutter),
                )
            }

            if (query.isBlank()) {
                // Recent searches + Mood quick-jump
                if (recentSearches.isNotEmpty()) {
                    item(key = "recent_searches_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = BitChordDimens.PageGutter),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Recent Searches",
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.onBackground,
                            )
                            TextButton(onClick = onClearRecentSearches) {
                                Text("Clear", color = colors.accentRed)
                            }
                        }
                    }

                    item(key = "recent_searches_card") {
                        Surface(
                            shape = BitChordShapes.SettingsGroup,
                            color = colors.surface,
                            border = colors.rimBorder,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = BitChordDimens.PageGutter),
                        ) {
                            Column {
                                recentSearches.forEachIndexed { idx, term ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                onQueryChange(term)
                                                onSubmitSearch(term)
                                            }
                                            .padding(horizontal = 14.dp, vertical = 11.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.History,
                                            contentDescription = null,
                                            tint = colors.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Text(
                                            text = term,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = colors.onBackground,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        IconButton(
                                            onClick = { onRemoveRecentSearch(term) },
                                            modifier = Modifier.size(28.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Remove",
                                                tint = colors.onSurfaceVariant,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }
                                    if (idx < recentSearches.lastIndex) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(start = 44.dp, end = 14.dp),
                                            color = colors.divider,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (moodCards.isNotEmpty()) {
                    item(key = "search_moods_quick") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "Browse Vibes",
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.onBackground,
                                modifier = Modifier.padding(horizontal = BitChordDimens.PageGutter),
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = BitChordDimens.PageGutter),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                items(moodCards, key = { it.id }) { card ->
                                    val accent = parseHexColorSafe(card.accentHex)
                                    Surface(
                                        onClick = {
                                            onQueryChange(card.query)
                                            onSubmitSearch(card.query)
                                        },
                                        shape = BitChordShapes.Pill,
                                        color = accent.copy(alpha = 0.16f),
                                        border = androidx.compose.foundation.BorderStroke(
                                            0.5.dp,
                                            accent.copy(alpha = 0.42f),
                                        ),
                                    ) {
                                        Text(
                                            text = card.title,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = colors.onBackground,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Provider retry banner
                if (scope != BitChordSearchScope.LIBRARY && providerFailures > 0) {
                    item(key = "search_retry_banner") {
                        Surface(
                            shape = BitChordShapes.SettingsGroup,
                            color = colors.accentRed.copy(alpha = 0.12f),
                            border = androidx.compose.foundation.BorderStroke(
                                0.5.dp,
                                colors.accentRed.copy(alpha = 0.35f),
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = BitChordDimens.PageGutter),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "$providerFailures provider(s) timed out",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.onBackground,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = onRetryOnline) {
                                    Icon(Icons.Rounded.Refresh, null, tint = colors.accentRed, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Retry", color = colors.accentRed)
                                }
                            }
                        }
                    }
                }

                // Top Result Card
                val topLocal = if (scope != BitChordSearchScope.SONGS) localResults.firstOrNull() else null
                val topOnline = if (scope != BitChordSearchScope.LIBRARY) onlineResults.firstOrNull() else null
                if (topLocal != null || topOnline != null) {
                    item(key = "search_top_result") {
                        TopResultCard(
                            title = topLocal?.title ?: topOnline?.title.orEmpty(),
                            subtitle = topLocal?.artist ?: topOnline?.artist.orEmpty(),
                            badge = if (topLocal != null) "TOP LIBRARY RESULT" else "TOP RESULT",
                            artworkUri = topLocal?.artworkUri ?: topOnline?.artworkUrl?.takeIf { it.isNotBlank() },
                            onPlay = {
                                if (topLocal != null) onPlayLocalTrack(topLocal, localResults)
                                else if (topOnline != null) onPlayOnlineTrack(topOnline)
                            },
                            onSecondaryAction = {
                                if (topLocal != null) onPlayNext(topLocal)
                                else if (topOnline != null) onDownloadOnlineTrack(topOnline)
                            },
                            secondaryLabel = if (topLocal != null) "Play Next" else "Download",
                            modifier = Modifier.padding(horizontal = BitChordDimens.PageGutter),
                        )
                    }
                }

                // Library Matches
                if (scope != BitChordSearchScope.SONGS && localResults.isNotEmpty()) {
                    item(key = "search_local_header") {
                        BitChordSectionHeader(
                            title = "In Your Library",
                            actionLabel = "${localResults.size}",
                        )
                    }
                    itemsIndexed(
                        items = localResults.take(if (scope == BitChordSearchScope.LIBRARY) 80 else 12),
                        key = { idx, track -> "loc_${idx}_${track.uri}" },
                    ) { _, track ->
                        BitChordTrackRow(
                            track = track,
                            isActive = track.uri == activeTrackUri,
                            isPlaying = isPlaying,
                            isFavorite = track.uri in favorites,
                            isDownloaded = track.uri in downloadedUris,
                            onClick = { onPlayLocalTrack(track, localResults) },
                            onPlayNext = { onPlayNext(track) },
                            onAddToQueue = { onAddToQueue(track) },
                            onToggleFavorite = { onToggleFavorite(track.uri) },
                            onAddToPlaylist = { onAddToPlaylist(track) },
                        )
                    }
                }

                // Online Songs
                if (scope != BitChordSearchScope.LIBRARY) {
                    if (isSearchingOnline && onlineResults.isEmpty()) {
                        item(key = "search_loading") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CircularProgressIndicator(
                                    color = colors.accentRed,
                                    modifier = Modifier.size(22.dp),
                                    strokeWidth = 2.5.dp,
                                )
                                Spacer(Modifier.width(12.dp))
                                Text("Searching streaming catalogs...", color = colors.onSurfaceVariant)
                            }
                        }
                    }

                    if (onlineResults.isNotEmpty()) {
                        item(key = "search_online_header") {
                            BitChordSectionHeader(
                                title = "Songs",
                                actionLabel = "${onlineResults.size}+",
                            )
                        }
                        itemsIndexed(
                            items = onlineResults,
                            key = { idx, rec -> "onl_${idx}_${rec.uiKey}" },
                        ) { _, rec ->
                            OnlineTrackRow(
                                recording = rec,
                                onPlay = { onPlayOnlineTrack(rec) },
                                onDownload = { onDownloadOnlineTrack(rec) },
                            )
                        }
                    }

                    if (scope == BitChordSearchScope.ALL && onlinePlaylists.isNotEmpty()) {
                        item(key = "search_online_playlists") {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                BitChordSectionHeader(title = "Playlists")
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = BitChordDimens.PageGutter),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    items(onlinePlaylists, key = { it.id }) { pl ->
                                        Column(
                                            modifier = Modifier
                                                .width(BitChordDimens.ShelfCardWidth)
                                                .clickable { onPlayOnlinePlaylist(pl) },
                                        ) {
                                            BitChordArtworkImage(
                                                artworkUri = pl.artworkUrl.takeIf { it.isNotBlank() },
                                                contentDescription = pl.title,
                                                shape = BitChordShapes.Sleeve,
                                                modifier = Modifier.size(BitChordDimens.ShelfCardWidth),
                                            )
                                            Spacer(Modifier.height(6.dp))
                                            Text(
                                                text = pl.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = colors.onBackground,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = pl.author,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Pagination footer
                    if (isSearchingMore) {
                        item(key = "search_more_spinner") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(
                                    color = colors.accentRed,
                                    modifier = Modifier.size(22.dp),
                                    strokeWidth = 2.dp,
                                )
                            }
                        }
                    } else if (onlineResults.isNotEmpty() && hasMoreOnline) {
                        item(key = "search_load_more_btn") {
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center,
                            ) {
                                TextButton(onClick = onLoadMoreOnline) {
                                    Text("Load More Results", color = colors.accentRed)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun <T> PillSegmentedControl(
    options: List<T>,
    selected: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalBitChordColors.current
    val selectedIndex = options.indexOf(selected).coerceAtLeast(0)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(38.dp)
            .clip(BitChordShapes.Pill)
            .background(colors.surfaceVariant)
            .border(0.5.dp, colors.outline, BitChordShapes.Pill)
            .padding(3.dp),
    ) {
        val slotWidth = maxWidth / options.size.coerceAtLeast(1)
        val offset by animateDpAsState(
            targetValue = slotWidth * selectedIndex,
            animationSpec = spring(dampingRatio = 0.78f, stiffness = 380f),
            label = "seg_offset",
        )

        Box(
            modifier = Modifier
                .offset(x = offset)
                .width(slotWidth)
                .fillMaxHeight()
                .clip(BitChordShapes.Pill)
                .background(if (colors.isDark) Color(0xFF323236) else Color.White)
                .border(0.5.dp, colors.glassRim, BitChordShapes.Pill),
        )

        Row(modifier = Modifier.fillMaxSize()) {
            options.forEach { item ->
                val isSelected = item == selected
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(BitChordShapes.Pill)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onSelect(item) },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = labelOf(item),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) colors.onBackground else colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun BitChordSearchField(
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    onSearch: () -> Unit,
    onVoiceClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector = Icons.Rounded.Search,
) {
    val colors = LocalBitChordColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(46.dp)
            .clip(BitChordShapes.SearchField)
            .background(colors.surfaceVariant)
            .border(0.5.dp, colors.outline, BitChordShapes.SearchField)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = leadingIcon,
            contentDescription = null,
            tint = colors.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(10.dp))

        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onBackground),
                cursorBrush = SolidColor(colors.accentRed),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (value.isNotEmpty()) {
            IconButton(
                onClick = { onValueChange("") },
                modifier = Modifier.size(30.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Clear,
                    contentDescription = "Clear",
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        if (onVoiceClick != null) {
            IconButton(
                onClick = onVoiceClick,
                modifier = Modifier.size(32.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Mic,
                    contentDescription = "Voice Search",
                    tint = colors.accentRed,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun TopResultCard(
    title: String,
    subtitle: String,
    badge: String,
    artworkUri: String?,
    onPlay: () -> Unit,
    onSecondaryAction: () -> Unit,
    secondaryLabel: String,
    modifier: Modifier = Modifier,
) {
    val colors = LocalBitChordColors.current
    Surface(
        onClick = onPlay,
        shape = BitChordShapes.MoodCard,
        color = colors.surfaceVariant,
        border = colors.rimBorder,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BitChordArtworkImage(
                artworkUri = artworkUri,
                contentDescription = title,
                shape = BitChordShapes.Sleeve,
                modifier = Modifier.size(76.dp),
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.accentRed,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        onClick = onPlay,
                        shape = BitChordShapes.Pill,
                        color = colors.accentRed,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Play", style = MaterialTheme.typography.labelMedium, color = Color.White)
                        }
                    }
                    Surface(
                        onClick = onSecondaryAction,
                        shape = BitChordShapes.Pill,
                        color = colors.surface,
                        border = colors.rimBorder,
                    ) {
                        Text(
                            text = secondaryLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onBackground,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OnlineTrackRow(
    recording: CanonicalRecording,
    onPlay: () -> Unit,
    onDownload: () -> Unit,
) {
    val colors = LocalBitChordColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPlay),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = BitChordDimens.PageGutter, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BitChordArtworkImage(
                artworkUri = recording.artworkUrl.takeIf { it.isNotBlank() },
                contentDescription = recording.title,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.size(52.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = recording.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = buildString {
                        append(recording.artist)
                        if (recording.durationMs > 0L) {
                            append(" · ")
                            append(formatBitChordDuration(recording.durationMs))
                        }
                        if (recording.sourceCount > 1) {
                            append(" · ${recording.sourceCount} sources")
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (recording.isDownloadable) {
                IconButton(
                    onClick = onDownload,
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = "Download",
                        tint = colors.accentRed,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceVariant)
                    .clickable(onClick = onPlay),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Play",
                    tint = colors.onBackground,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        HorizontalDivider(
            modifier = Modifier.padding(start = 80.dp, end = BitChordDimens.PageGutter),
            color = colors.divider,
        )
    }
}

@Composable
private fun SharedUrlResolutionCard(
    resolution: SharedUrlResolution,
    onPlayNow: () -> Unit,
) {
    val colors = LocalBitChordColors.current
    Surface(
        shape = BitChordShapes.MoodCard,
        color = colors.surfaceVariant,
        border = colors.rimBorder,
        modifier = Modifier.fillMaxWidth(),
    ) {
        if (resolution.errorMessage != null) {
            Text(
                text = resolution.errorMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.accentRed,
                modifier = Modifier.padding(16.dp),
            )
        } else {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BitChordArtworkImage(
                    artworkUri = resolution.artworkUrl,
                    contentDescription = resolution.title,
                    shape = BitChordShapes.Sleeve,
                    modifier = Modifier.size(64.dp),
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = resolution.provider.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.accentRed,
                    )
                    Text(
                        text = resolution.title ?: "Resolved Media",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = resolution.artist ?: if (resolution.isPlaylist) "Playlist" else "Stream",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                IconButton(onClick = onPlayNow) {
                    Icon(
                        imageVector = if (resolution.isPlaylist) Icons.Rounded.QueueMusic else Icons.Rounded.PlayArrow,
                        contentDescription = "Play",
                        tint = colors.accentRed,
                    )
                }
            }
        }
    }
}
