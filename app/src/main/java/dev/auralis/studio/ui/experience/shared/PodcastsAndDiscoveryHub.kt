package dev.auralis.studio.ui.experience.shared

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.OndemandVideo
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VisibilityOff
import coil.compose.SubcomposeAsyncImage
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import dev.auralis.studio.R
import dev.auralis.studio.core.model.Track
import dev.auralis.studio.library.DiscoveryFeed
import dev.auralis.studio.library.DiscoveryMix
import dev.auralis.studio.library.DiscoveryMixItem
import dev.auralis.studio.library.EpisodePlaybackState
import dev.auralis.studio.library.OfflineEpisodeTranscript
import dev.auralis.studio.library.PodcastCategory
import dev.auralis.studio.library.PodcastEpisode
import dev.auralis.studio.library.PodcastPlaybackMode
import dev.auralis.studio.online.CanonicalRecording

/**
 * Prominent Mode Switcher (Music <-> Podcasts & Audiobooks) shared across all 4 UI shells.
 */
@Composable
fun StudioModeSwitcherBar(
    isPodcastMode: Boolean,
    onSelectPodcastMode: (Boolean) -> Unit,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    containerColor: Color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        border = BorderStroke(1.dp, contentColor.copy(alpha = 0.12f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            val musicSelected = !isPodcastMode
            Surface(
                onClick = { onSelectPodcastMode(false) },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                color = if (musicSelected) accentColor else Color.Transparent,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = if (musicSelected) Color.White else contentColor.copy(alpha = 0.78f),
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.mode_music),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (musicSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (musicSelected) Color.White else contentColor.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Surface(
                onClick = { onSelectPodcastMode(true) },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                color = if (isPodcastMode) accentColor else Color.Transparent,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Podcasts,
                        contentDescription = null,
                        tint = if (isPodcastMode) Color.White else contentColor.copy(alpha = 0.78f),
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.mode_podcasts_audiobooks),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isPodcastMode) FontWeight.Bold else FontWeight.Medium,
                        color = if (isPodcastMode) Color.White else contentColor.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun podcastCategoryLabel(category: PodcastCategory): String {
    return when (category) {
        PodcastCategory.TECHNOLOGY -> stringResource(R.string.podcast_cat_technology)
        PodcastCategory.HISTORY -> stringResource(R.string.podcast_cat_history)
        PodcastCategory.STORYTELLING -> stringResource(R.string.podcast_cat_storytelling)
        PodcastCategory.SELF_GROWTH -> stringResource(R.string.podcast_cat_self_growth)
        PodcastCategory.ARABIC_PODCASTS -> stringResource(R.string.podcast_cat_arabic)
        PodcastCategory.ENGLISH_AUDIOBOOKS -> stringResource(R.string.podcast_cat_audiobooks)
        PodcastCategory.ARABIC_AUDIOBOOKS -> stringResource(R.string.podcast_cat_arabic_audiobooks)
        PodcastCategory.CLASSIC_AUDIOBOOKS -> stringResource(R.string.podcast_cat_classic_audiobooks)
    }
}

/**
 * Shared Podcasts, Video Podcasts, Lectures & Audiobooks Hub for all 4 UI shells.
 */
@Composable
fun PodcastsAndAudiobooksHub(
    selectedCategory: PodcastCategory,
    episodes: List<PodcastEpisode>,
    isLoading: Boolean,
    searchQuery: String,
    activeEpisode: PodcastEpisode?,
    playbackMode: PodcastPlaybackMode,
    activeTranscript: OfflineEpisodeTranscript?,
    isDownloadingTranscript: Boolean,
    autoSaveTranscripts: Boolean,
    resumePositions: Map<String, EpisodePlaybackState>,
    onSelectCategory: (PodcastCategory) -> Unit,
    onSearch: (String) -> Unit,
    onLoadPersonalized: () -> Unit,
    onSetPlaybackMode: (PodcastPlaybackMode) -> Unit,
    onSetAutoSaveTranscripts: (Boolean) -> Unit,
    onPlayEpisode: (PodcastEpisode) -> Unit,
    onDownloadEpisode: (PodcastEpisode) -> Unit,
    onDownloadTranscriptAndTranslation: (PodcastEpisode) -> Unit,
    onOpenTranscriptReader: (PodcastEpisode) -> Unit,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    cardColor: Color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    secondaryTextColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier: Modifier = Modifier,
) {
    var localQuery by remember(searchQuery) { mutableStateOf(searchQuery) }
    val keyboard = LocalSoftwareKeyboardController.current
    val showingAudiobooks = selectedCategory.isAudiobook
    val visibleCategories = remember(showingAudiobooks) {
        if (showingAudiobooks) PodcastCategory.audiobookCategories else PodcastCategory.podcastCategories
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Dedicated Podcasts vs Audiobooks Switcher
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = cardColor,
            border = BorderStroke(1.dp, textColor.copy(alpha = 0.10f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Surface(
                    onClick = {
                        if (showingAudiobooks) {
                            localQuery = ""
                            onSelectCategory(PodcastCategory.TECHNOLOGY)
                        }
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    color = if (!showingAudiobooks) accentColor else Color.Transparent,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Podcasts,
                            contentDescription = null,
                            tint = if (!showingAudiobooks) Color.White else textColor.copy(alpha = 0.78f),
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.podcast_tab_podcasts),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (!showingAudiobooks) FontWeight.Bold else FontWeight.Medium,
                            color = if (!showingAudiobooks) Color.White else textColor.copy(alpha = 0.78f),
                            maxLines = 1,
                        )
                    }
                }
                Surface(
                    onClick = {
                        if (!showingAudiobooks) {
                            localQuery = ""
                            onSelectCategory(PodcastCategory.ARABIC_AUDIOBOOKS)
                        }
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    color = if (showingAudiobooks) accentColor else Color.Transparent,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MenuBook,
                            contentDescription = null,
                            tint = if (showingAudiobooks) Color.White else textColor.copy(alpha = 0.78f),
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.podcast_tab_audiobooks),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (showingAudiobooks) FontWeight.Bold else FontWeight.Medium,
                            color = if (showingAudiobooks) Color.White else textColor.copy(alpha = 0.78f),
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        // Header + For You button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(if (showingAudiobooks) R.string.audiobooks_hub_title else R.string.podcast_tab_podcasts),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = textColor,
                )
                Text(
                    text = stringResource(if (showingAudiobooks) R.string.audiobooks_hub_subtitle else R.string.podcasts_hub_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = secondaryTextColor,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        localQuery = ""
                        onSelectCategory(selectedCategory)
                    },
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.discovery_refresh),
                        tint = textColor,
                        modifier = Modifier.size(19.dp),
                    )
                }
                OutlinedButton(
                    onClick = onLoadPersonalized,
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.55f)),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = accentColor, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = stringResource(R.string.podcasts_personalized),
                        color = accentColor,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        // Search box
        OutlinedTextField(
            value = localQuery,
            onValueChange = { localQuery = it },
            placeholder = { Text(stringResource(R.string.podcasts_search_hint), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (localQuery.isNotBlank()) {
                    IconButton(onClick = {
                        localQuery = ""
                        onSelectCategory(selectedCategory)
                    }) {
                        Icon(Icons.Rounded.Close, contentDescription = null)
                    }
                }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(
                onSearch = {
                    keyboard?.hide()
                    if (localQuery.isNotBlank()) onSearch(localQuery) else onSelectCategory(selectedCategory)
                },
            ),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        )

        // Category chips (scoped to Podcasts or Audiobooks)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            visibleCategories.forEach { cat ->
                val selected = cat == selectedCategory && searchQuery.isBlank()
                FilterChip(
                    selected = selected,
                    onClick = {
                        localQuery = ""
                        onSelectCategory(cat)
                    },
                    label = { Text(podcastCategoryLabel(cat), maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = accentColor.copy(alpha = 0.22f),
                        selectedLabelColor = accentColor,
                    ),
                )
            }
        }

        // Audio / Video Mode + Auto-save Transcript toggle
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = cardColor,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val audioSelected = playbackMode == PodcastPlaybackMode.AUDIO_ONLY
                    FilterChip(
                        selected = audioSelected,
                        onClick = { onSetPlaybackMode(PodcastPlaybackMode.AUDIO_ONLY) },
                        leadingIcon = { Icon(Icons.Rounded.Headphones, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(stringResource(R.string.podcasts_audio_mode)) },
                    )
                    FilterChip(
                        selected = !audioSelected,
                        onClick = { onSetPlaybackMode(PodcastPlaybackMode.VIDEO) },
                        leadingIcon = { Icon(Icons.Rounded.OndemandVideo, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(stringResource(R.string.podcasts_video_mode)) },
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.podcasts_auto_save_transcripts),
                        style = MaterialTheme.typography.bodySmall,
                        color = textColor,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = autoSaveTranscripts,
                        onCheckedChange = onSetAutoSaveTranscripts,
                    )
                }
            }
        }

        // Active Episode Banner
        if (activeEpisode != null) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = accentColor.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = activeEpisode.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = textColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Button(
                            onClick = { onDownloadTranscriptAndTranslation(activeEpisode) },
                            enabled = !isDownloadingTranscript,
                            colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            if (isDownloadingTranscript) {
                                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = Color.White)
                            } else {
                                Icon(Icons.Rounded.Translate, contentDescription = null, modifier = Modifier.size(15.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.podcasts_download_transcript),
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (activeTranscript != null || activeEpisode.hasOfflineTranscript) {
                            OutlinedButton(
                                onClick = { onOpenTranscriptReader(activeEpisode) },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.podcasts_read_transcript),
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Episodes list
        if (isLoading) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), color = accentColor, strokeWidth = 2.5.dp)
                Spacer(Modifier.width(10.dp))
                Text(stringResource(R.string.podcasts_loading), color = secondaryTextColor)
            }
        } else if (episodes.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = cardColor,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.podcasts_no_episodes),
                    color = secondaryTextColor,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(16.dp),
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                episodes.forEach { episode ->
                    val resume = resumePositions[episode.id]
                    val resumeMs = resume?.positionMs ?: episode.resumePositionMs
                    val totalMs = resume?.durationMs?.takeIf { it > 0L } ?: episode.durationMs
                    val progress = if (totalMs > 0L && resumeMs > 0L) (resumeMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f) else 0f

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = cardColor,
                        border = BorderStroke(1.dp, textColor.copy(alpha = 0.08f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPlayEpisode(episode) },
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                AsyncImage(
                                    model = episode.artworkUrl,
                                    contentDescription = episode.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(accentColor.copy(alpha = 0.16f)),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = episode.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = textColor,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${episode.author} · ${formatMediaDurationCompact(episode.durationMs)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = secondaryTextColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (resume?.completed == true) {
                                        Text(
                                            text = stringResource(R.string.podcasts_completed),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = accentColor,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    } else if (resumeMs > 0L) {
                                        Text(
                                            text = stringResource(R.string.podcasts_resume_at, formatMediaDurationCompact(resumeMs)),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = accentColor,
                                        )
                                    }
                                }
                                IconButton(onClick = { onPlayEpisode(episode) }) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = accentColor)
                                }
                            }

                            if (progress > 0f) {
                                LinearProgressIndicator(
                                    progress = { progress },
                                    color = accentColor,
                                    trackColor = textColor.copy(alpha = 0.12f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(3.dp)
                                        .clip(RoundedCornerShape(999.dp)),
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = { onDownloadEpisode(episode) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(stringResource(R.string.podcasts_download_episode), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = { onDownloadTranscriptAndTranslation(episode) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Rounded.Translate, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(stringResource(R.string.podcasts_transcript_translated), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                }
                                if (episode.hasOfflineTranscript || activeTranscript?.videoId == episode.videoId) {
                                    IconButton(onClick = { onOpenTranscriptReader(episode) }) {
                                        Icon(Icons.Rounded.Description, contentDescription = stringResource(R.string.podcasts_read_transcript), tint = accentColor)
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

private enum class TranscriptViewMode { ORIGINAL, TRANSLATED, DUAL }

/**
 * Offline Transcript & Translation reader dialog for Podcasts & Audiobooks.
 */
@Composable
fun EpisodeTranscriptReaderDialog(
    episodeTitle: String,
    transcript: OfflineEpisodeTranscript?,
    isDownloading: Boolean,
    onDownloadTranscript: () -> Unit,
    onDismiss: () -> Unit,
) {
    var viewMode by remember { mutableStateOf(TranscriptViewMode.DUAL) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(min = 340.dp, max = 640.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.podcasts_transcript_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = episodeTitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = null)
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = viewMode == TranscriptViewMode.ORIGINAL,
                        onClick = { viewMode = TranscriptViewMode.ORIGINAL },
                        label = { Text(stringResource(R.string.podcasts_transcript_original)) },
                    )
                    FilterChip(
                        selected = viewMode == TranscriptViewMode.TRANSLATED,
                        onClick = { viewMode = TranscriptViewMode.TRANSLATED },
                        label = { Text(stringResource(R.string.podcasts_transcript_translated)) },
                    )
                    FilterChip(
                        selected = viewMode == TranscriptViewMode.DUAL,
                        onClick = { viewMode = TranscriptViewMode.DUAL },
                        label = { Text(stringResource(R.string.podcasts_transcript_dual)) },
                    )
                }

                if (transcript == null) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = stringResource(R.string.podcasts_transcript_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = onDownloadTranscript, enabled = !isDownloading) {
                            if (isDownloading) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                                Spacer(Modifier.width(8.dp))
                            }
                            Text(stringResource(R.string.podcasts_download_transcript))
                        }
                    }
                } else if (transcript.lines.isNotEmpty()) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(transcript.lines) { line ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                if (line.timeMs >= 0L) {
                                    Text(
                                        text = formatMediaDurationCompact(line.timeMs),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                if (viewMode != TranscriptViewMode.TRANSLATED) {
                                    Text(
                                        text = line.text,
                                        style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content),
                                    )
                                }
                                if (viewMode != TranscriptViewMode.ORIGINAL && !line.translation.isNullOrBlank()) {
                                    Text(
                                        text = line.translation,
                                        style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content),
                                        color = MaterialTheme.colorScheme.secondary,
                                    )
                                }
                            }
                        }
                    }
                } else {
                    val bodyText = when (viewMode) {
                        TranscriptViewMode.ORIGINAL -> transcript.plainText
                        TranscriptViewMode.TRANSLATED -> transcript.translatedPlainText ?: transcript.plainText
                        TranscriptViewMode.DUAL -> buildString {
                            append(transcript.plainText)
                            if (!transcript.translatedPlainText.isNullOrBlank()) {
                                append("\n\n")
                                append(transcript.translatedPlainText)
                            }
                        }
                    }
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    ) {
                        item {
                            Text(
                                text = bodyText,
                                style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Spotify-style Discovery & Smart Mixes section shared across all 4 UI shells.
 */
@Composable
fun SpotifyDiscoverySection(
    feed: DiscoveryFeed,
    isLoading: Boolean,
    onRefresh: () -> Unit,
    onPlayMix: (DiscoveryMix, Int) -> Unit,
    onSaveMixAsPlaylist: (DiscoveryMix) -> Unit,
    onStartSmartRadio: () -> Unit,
    onPlayNextLocal: (Track) -> Unit,
    onPlayNextOnline: (CanonicalRecording) -> Unit,
    onHideItem: ((DiscoveryMixItem) -> Unit)? = null,
    onHideArtist: ((String) -> Unit)? = null,
    onDownloadMix: ((DiscoveryMix) -> Unit)? = null,
    hiddenCount: Int = 0,
    onClearHidden: (() -> Unit)? = null,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    cardColor: Color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    secondaryTextColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier: Modifier = Modifier,
) {
    var selectedMixForDetail by remember { mutableStateOf<DiscoveryMix?>(null) }

    selectedMixForDetail?.let { detailMix ->
        DiscoveryMixDetailDialog(
            mix = detailMix,
            accentColor = accentColor,
            onDismiss = { selectedMixForDetail = null },
            onPlayTrack = { idx ->
                selectedMixForDetail = null
                onPlayMix(detailMix, idx)
            },
            onSaveMix = { onSaveMixAsPlaylist(detailMix) },
            onDownloadMix = onDownloadMix?.let { fn -> { fn(detailMix) } },
            onHideItem = onHideItem,
            onHideArtist = onHideArtist,
            onStartSmartRadio = {
                selectedMixForDetail = null
                onStartSmartRadio()
            },
            onPlayNextLocal = onPlayNextLocal,
            onPlayNextOnline = onPlayNextOnline,
        )
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.discovery_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = textColor,
                modifier = Modifier.weight(1f),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(
                    onClick = onStartSmartRadio,
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.55f)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Icon(Icons.Rounded.Radio, contentDescription = null, tint = accentColor, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.discovery_smart_radio), color = accentColor, style = MaterialTheme.typography.labelSmall)
                }
                IconButton(onClick = onRefresh, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.discovery_refresh), tint = textColor, modifier = Modifier.size(18.dp))
                }
            }
        }
        if (hiddenCount > 0 && onClearHidden != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(
                    onClick = onClearHidden,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                ) {
                    Text(
                        text = "Restore $hiddenCount hidden",
                        style = MaterialTheme.typography.labelSmall,
                        color = accentColor,
                    )
                }
            }
        }

        val hasAny = feed.dailyMixes.isNotEmpty() ||
            feed.discoverWeekly != null ||
            feed.freshFinds != null ||
            feed.becauseYouListenedShelves.isNotEmpty()

        if (isLoading && !hasAny) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = accentColor, strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.discovery_loading), color = secondaryTextColor, style = MaterialTheme.typography.bodySmall)
            }
        } else if (!hasAny) {
            Surface(shape = RoundedCornerShape(14.dp), color = cardColor, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.discovery_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = secondaryTextColor,
                    modifier = Modifier.padding(14.dp),
                )
            }
        } else {
            // Daily Mixes 1-4
            if (feed.dailyMixes.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.discovery_daily_mixes),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = textColor,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(feed.dailyMixes, key = { it.id }) { mix ->
                        DiscoveryMixCard(
                            mix = mix,
                            onOpenMix = { selectedMixForDetail = mix },
                            onPlay = { onPlayMix(mix, 0) },
                            onSave = { onSaveMixAsPlaylist(mix) },
                            textColor = textColor,
                            secondaryTextColor = secondaryTextColor,
                        )
                    }
                }
            }

            // Discover Weekly & Fresh Finds
            val spotlights = listOfNotNull(feed.discoverWeekly, feed.freshFinds)
            if (spotlights.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(spotlights, key = { it.id }) { mix ->
                        DiscoveryMixCard(
                            mix = mix,
                            onOpenMix = { selectedMixForDetail = mix },
                            onPlay = { onPlayMix(mix, 0) },
                            onSave = { onSaveMixAsPlaylist(mix) },
                            textColor = textColor,
                            secondaryTextColor = secondaryTextColor,
                        )
                    }
                }
            }

            // "Because you listened to..." shelves
            feed.becauseYouListenedShelves.forEach { shelf ->
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = shelf.title,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = textColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { onSaveMixAsPlaylist(shelf) }) {
                            Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.discovery_save_mix), style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(shelf.items.take(12), key = { "${shelf.id}_${it.id}" }) { item ->
                            DiscoveryShelfItemCard(
                                item = item,
                                index = shelf.items.indexOf(item).coerceAtLeast(0),
                                onPlay = { idx -> onPlayMix(shelf, idx) },
                                onPlayNext = {
                                    item.localTrack?.let(onPlayNextLocal)
                                        ?: item.onlineRecording?.let(onPlayNextOnline)
                                },
                                accentColor = accentColor,
                                cardColor = cardColor,
                                textColor = textColor,
                                secondaryTextColor = secondaryTextColor,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpotifyArtworkTile(
    item: DiscoveryMixItem?,
    fallbackTitle: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    val rawUri = item?.artworkUrl?.takeIf { it.isNotBlank() }
        ?: item?.localTrack?.artworkUri?.takeIf { it.isNotBlank() }
    val ytFallbackUrl = remember(rawUri) {
        val ytId = dev.auralis.studio.library.CoverArtManager.extractYouTubeIdFromUrl(rawUri)
        if (!ytId.isNullOrBlank() && rawUri?.startsWith("http") == true) {
            "https://i.ytimg.com/vi/$ytId/mqdefault.jpg"
        } else null
    }
    var useYtFallback by remember(rawUri) { mutableStateOf(false) }
    val upgradedUri = remember(rawUri, useYtFallback, ytFallbackUrl) {
        when {
            rawUri.isNullOrBlank() -> null
            useYtFallback && ytFallbackUrl != null -> ytFallbackUrl
            rawUri.startsWith("http") -> dev.auralis.studio.library.CoverArtManager.upgradeYouTubeThumbnailUrl(rawUri)
            else -> rawUri
        }
    }
    val model: Any? = remember(upgradedUri) {
        when {
            upgradedUri.isNullOrBlank() -> null
            upgradedUri.startsWith("content://") -> android.net.Uri.parse(upgradedUri)
            upgradedUri.startsWith("file://") -> {
                val p = android.net.Uri.parse(upgradedUri).path
                if (p != null) java.io.File(p) else android.net.Uri.parse(upgradedUri)
            }
            else -> upgradedUri
        }
    }
    val seedHue = remember(fallbackTitle) {
        val h = kotlin.math.abs(fallbackTitle.hashCode())
        Color(
            red = ((h and 0x7F) + 45) / 255f,
            green = (((h shr 7) and 0x7F) + 45) / 255f,
            blue = (((h shr 14) and 0x7F) + 75) / 255f,
        )
    }

    @Composable
    fun FallbackCover() {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.linearGradient(listOf(accentColor.copy(alpha = 0.85f), seedHue))),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.90f),
                    modifier = Modifier.size(28.dp),
                )
                val initial = fallbackTitle.trim().take(2).uppercase()
                if (initial.isNotBlank()) {
                    Text(
                        text = initial,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Black,
                        color = Color.White.copy(alpha = 0.88f),
                    )
                }
            }
        }
    }

    Box(modifier = modifier) {
        if (model == null) {
            FallbackCover()
        } else {
            val ctx = androidx.compose.ui.platform.LocalContext.current
            val sizedRequest = remember(model) {
                coil.request.ImageRequest.Builder(ctx)
                    .data(model)
                    .size(coil.size.Size(240, 240))
                    .precision(coil.size.Precision.INEXACT)
                    .allowRgb565(true)
                    .memoryCachePolicy(coil.request.CachePolicy.ENABLED)
                    .diskCachePolicy(coil.request.CachePolicy.ENABLED)
                    .crossfade(false)
                    .build()
            }
            SubcomposeAsyncImage(
                model = sizedRequest,
                contentDescription = fallbackTitle,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                loading = { FallbackCover() },
                error = {
                    if (!useYtFallback && ytFallbackUrl != null && upgradedUri != ytFallbackUrl) {
                        LaunchedEffect(ytFallbackUrl) { useYtFallback = true }
                    }
                    FallbackCover()
                },
            )
        }
    }
}

@Composable
private fun DiscoveryMixCard(
    mix: DiscoveryMix,
    onOpenMix: () -> Unit,
    onPlay: () -> Unit,
    onSave: () -> Unit,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    secondaryTextColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    val startColor = parseHexColorSafe(mix.accentHex, MaterialTheme.colorScheme.primary)
    val endColor = parseHexColorSafe(mix.secondaryHex, MaterialTheme.colorScheme.surfaceVariant)
    val coverItems = remember(mix.items) { mix.items.distinctBy { it.artworkUrl }.take(4) }

    Column(
        modifier = Modifier
            .width(156.dp)
            .clickable(onClick = onOpenMix),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Box(
            modifier = Modifier
                .size(156.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Brush.linearGradient(listOf(startColor, endColor))),
        ) {
            if (coverItems.size >= 4) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        SpotifyArtworkTile(coverItems[0], coverItems[0].title, startColor, Modifier.weight(1f).fillMaxSize())
                        SpotifyArtworkTile(coverItems[1], coverItems[1].title, endColor, Modifier.weight(1f).fillMaxSize())
                    }
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        SpotifyArtworkTile(coverItems[2], coverItems[2].title, endColor, Modifier.weight(1f).fillMaxSize())
                        SpotifyArtworkTile(coverItems[3], coverItems[3].title, startColor, Modifier.weight(1f).fillMaxSize())
                    }
                }
            } else {
                SpotifyArtworkTile(
                    item = coverItems.firstOrNull(),
                    fallbackTitle = mix.title,
                    accentColor = startColor,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            // Bottom Spotify color accent bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .align(Alignment.BottomCenter)
                    .background(startColor),
            )

            // Save Mix pill top-right
            Surface(
                onClick = onSave,
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.56f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(7.dp)
                    .size(28.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                        contentDescription = stringResource(R.string.discovery_save_mix),
                        tint = Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }

        // Clean footer BELOW artwork: title + subtitle + count + Play button (zero overlap or truncation over art!)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = mix.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = mix.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = secondaryTextColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.discovery_tracks_count, mix.items.size),
                    style = MaterialTheme.typography.labelSmall,
                    color = textColor.copy(alpha = 0.62f),
                    maxLines = 1,
                )
            }
            Surface(
                onClick = onPlay,
                shape = CircleShape,
                color = startColor,
                modifier = Modifier.size(34.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(R.string.discovery_play_mix),
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun DiscoveryShelfItemCard(
    item: DiscoveryMixItem,
    index: Int,
    onPlay: (Int) -> Unit,
    onPlayNext: () -> Unit,
    accentColor: Color,
    cardColor: Color,
    textColor: Color,
    secondaryTextColor: Color,
) {
    val isOnline = item.onlineRecording != null
    Column(
        modifier = Modifier
            .width(136.dp)
            .clickable { onPlay(index) },
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(136.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(cardColor),
        ) {
            SpotifyArtworkTile(
                item = item,
                fallbackTitle = item.title,
                accentColor = accentColor,
                modifier = Modifier.fillMaxSize(),
            )
            // Subtle Online / Offline badge
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color.Black.copy(alpha = 0.62f),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(6.dp),
            ) {
                Text(
                    text = stringResource(if (isOnline) R.string.discovery_online_badge else R.string.discovery_offline_badge),
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 9.sp,
                    color = if (isOnline) Color(0xFF38BDF8) else Color(0xFF4ADE80),
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                )
            }
            // Compact Play Next button top-right
            Surface(
                onClick = onPlayNext,
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.60f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(28.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                        contentDescription = stringResource(R.string.play_next),
                        tint = Color.White,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
        }
        Text(
            text = item.title,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = item.artist,
            style = MaterialTheme.typography.labelSmall,
            color = secondaryTextColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DiscoveryMixDetailDialog(
    mix: DiscoveryMix,
    accentColor: Color,
    onDismiss: () -> Unit,
    onPlayTrack: (Int) -> Unit,
    onSaveMix: () -> Unit,
    onDownloadMix: (() -> Unit)? = null,
    onHideItem: ((DiscoveryMixItem) -> Unit)? = null,
    onHideArtist: ((String) -> Unit)? = null,
    onStartSmartRadio: () -> Unit,
    onPlayNextLocal: (Track) -> Unit,
    onPlayNextOnline: (CanonicalRecording) -> Unit,
) {
    val mixAccent = parseHexColorSafe(mix.accentHex, accentColor)
    val mixSecondary = parseHexColorSafe(mix.secondaryHex, MaterialTheme.colorScheme.surface)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(min = 380.dp, max = 660.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Spotify-style gradient hero header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(mixAccent.copy(alpha = 0.88f), mixSecondary)))
                        .padding(16.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = mix.title,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Black,
                                color = Color.White,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(onClick = onDismiss) {
                                Icon(Icons.Rounded.Close, contentDescription = null, tint = Color.White)
                            }
                        }
                        Text(
                            text = mix.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.85f),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onPlayTrack(0) },
                                shape = RoundedCornerShape(999.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.discovery_play_mix), fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = onSaveMix,
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.65f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.discovery_save_mix))
                            }
                            if (onDownloadMix != null && mix.items.any { it.onlineRecording != null }) {
                                IconButton(onClick = onDownloadMix) {
                                    Icon(Icons.Rounded.Download, contentDescription = "Download Mix", tint = Color.White)
                                }
                            }
                            IconButton(onClick = onStartSmartRadio) {
                                Icon(Icons.Rounded.Radio, contentDescription = stringResource(R.string.discovery_smart_radio), tint = Color.White)
                            }
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(mix.items.size) { idx ->
                        val item = mix.items[idx]
                        val isOnline = item.onlineRecording != null
                        Surface(
                            onClick = { onPlayTrack(idx) },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                SpotifyArtworkTile(
                                    item = item,
                                    fallbackTitle = item.title,
                                    accentColor = mixAccent,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(8.dp)),
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = item.artist,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false),
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = (if (isOnline) Color(0xFF38BDF8) else Color(0xFF22C55E)).copy(alpha = 0.16f),
                                        ) {
                                            Text(
                                                text = stringResource(if (isOnline) R.string.discovery_online_badge else R.string.discovery_offline_badge),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontSize = 10.sp,
                                                color = if (isOnline) Color(0xFF38BDF8) else Color(0xFF22C55E),
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                            )
                                        }
                                    }
                                }
                                if (onHideItem != null) {
                                    IconButton(
                                        onClick = { onHideItem(item) },
                                        modifier = Modifier.size(34.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.VisibilityOff,
                                            contentDescription = "Not interested",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(17.dp),
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        item.localTrack?.let(onPlayNextLocal)
                                            ?: item.onlineRecording?.let(onPlayNextOnline)
                                    },
                                    modifier = Modifier.size(34.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                                        contentDescription = stringResource(R.string.play_next),
                                        modifier = Modifier.size(18.dp),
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

private fun parseHexColorSafe(hex: String, fallback: Color): Color {
    return runCatching {
        Color(android.graphics.Color.parseColor(hex))
    }.getOrDefault(fallback)
}
