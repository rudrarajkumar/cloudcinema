package com.lagradost.cloudstream3.ui.player

import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.view.isVisible
import com.lagradost.cloudstream3.ui.novaflix.NovaFlixGreenScheme
import com.lagradost.cloudstream3.ui.NovaFlixStudyGuard
import com.lagradost.cloudstream3.utils.videoskip.VideoSkipStamp
import kotlinx.coroutines.delay

/**
 * Safely overlays the JioHotstar Player HUD + Study Guard Hard Lock on top of FullScreenPlayer
 * without deleting legacy PlayerCustomLayoutBinding XML views (preserving full compile safety).
 */
object JioHotstarPlayerHost {
    private const val OVERLAY_TAG = "jio_hotstar_hud_compose_overlay"

    fun attach(
        root: ViewGroup,
        legacyHudRoot: View? = null,
        titleProvider: () -> String,
        subtitleProvider: () -> String,
        isPlayingProvider: () -> Boolean,
        positionProvider: () -> Long,
        durationProvider: () -> Long,
        speedProvider: () -> Float,
        stampsProvider: () -> List<VideoSkipStamp>,
        episodesProvider: () -> List<JioEpisodeCardModel>,
        watchNextProvider: () -> List<JioWatchNextCardModel>,
        onBack: () -> Unit,
        onPlayPause: () -> Unit,
        onPauseOnly: () -> Unit,
        onSeekByMs: (Long) -> Unit,
        onSeekToMs: (Long) -> Unit,
        onOpenSources: () -> Unit,
        onOpenSettings: () -> Unit,
        onCycleResize: () -> Unit,
        onChangeSpeed: (Float) -> Unit,
        onNextEpisode: () -> Unit,
        onSkipToStampEnd: (VideoSkipStamp) -> Unit,
        onPickEpisode: (JioEpisodeCardModel) -> Unit,
        onPickWatchNext: (JioWatchNextCardModel) -> Unit
    ) {
        if (root.findViewWithTag<View>(OVERLAY_TAG) != null) return

        // Hide the old cluttered XML HUD so only the clean JioHotstar UI renders
        legacyHudRoot?.let { it.isVisible = false; it.alpha = 0f }

        val composeView = ComposeView(root.context).apply {
            tag = OVERLAY_TAG
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                androidx.compose.material3.MaterialTheme(colorScheme = NovaFlixGreenScheme) {
                    var uiState by remember { mutableStateOf(JioPlayerUiState()) }
                    var selectedSeason by remember { mutableIntStateOf(1) }
                    var lastInteractionMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

                    // Poll player state + auto-hide controls after 4 seconds of inactivity
                    LaunchedEffect(Unit) {
                        while (true) {
                            legacyHudRoot?.let { if (it.visibility != View.GONE) { it.visibility = View.GONE; it.alpha = 0f } }
                            val now = System.currentTimeMillis()
                            val playing = runCatching { isPlayingProvider() }.getOrDefault(false)
                            val shouldAutoHide = uiState.isControlsVisible &&
                                playing &&
                                !uiState.isLocked &&
                                uiState.activeDrawerTab == null &&
                                (now - lastInteractionMs) > 4000L

                            uiState = uiState.copy(
                                title = runCatching { titleProvider() }.getOrDefault(""),
                                subtitle = runCatching { subtitleProvider() }.getOrDefault(""),
                                isPlaying = playing,
                                positionMs = runCatching { positionProvider() }.getOrDefault(0L),
                                durationMs = runCatching { durationProvider() }.getOrDefault(0L),
                                playbackSpeed = runCatching { speedProvider() }.getOrDefault(1f),
                                stamps = runCatching { stampsProvider() }.getOrDefault(emptyList()),
                                isControlsVisible = if (shouldAutoHide) false else uiState.isControlsVisible
                            )

                            // Enforce Study Guard hard lock immediately during playback
                            if (NovaFlixStudyGuard.isLockedToday(root.context)) {
                                runCatching { onPauseOnly() }
                            }
                            delay(500L)
                        }
                    }

                    val allEpisodes = remember(uiState.activeDrawerTab, selectedSeason) {
                        runCatching { episodesProvider() }.getOrDefault(emptyList())
                    }
                    val seasons = remember(allEpisodes) {
                        allEpisodes.map { it.season }.distinct().sorted().ifEmpty { listOf(1) }
                    }
                    val filteredEpisodes = remember(allEpisodes, selectedSeason) {
                        allEpisodes.filter { it.season == selectedSeason }.ifEmpty { allEpisodes }
                    }
                    val watchNext = remember(uiState.activeDrawerTab) {
                        runCatching { watchNextProvider() }.getOrDefault(emptyList())
                    }

                    Box(modifier = Modifier.fillMaxSize()) {
                        JioHotstarPlayerHud(
                            state = uiState,
                            episodes = filteredEpisodes,
                            watchNext = watchNext,
                            seasons = seasons,
                            selectedSeason = selectedSeason,
                            onSelectSeason = { selectedSeason = it },
                            onBack = onBack,
                            onToggleControls = {
                                lastInteractionMs = System.currentTimeMillis()
                                uiState = uiState.copy(isControlsVisible = !uiState.isControlsVisible)
                            },
                            onPlayPause = {
                                lastInteractionMs = System.currentTimeMillis()
                                onPlayPause()
                            },
                            onSeekByMs = { delta ->
                                lastInteractionMs = System.currentTimeMillis()
                                onSeekByMs(delta)
                            },
                            onSeekToMs = { target ->
                                lastInteractionMs = System.currentTimeMillis()
                                onSeekToMs(target)
                            },
                            onToggleLock = {
                                lastInteractionMs = System.currentTimeMillis()
                                uiState = uiState.copy(isLocked = !uiState.isLocked)
                            },
                            onOpenSources = {
                                lastInteractionMs = System.currentTimeMillis()
                                onOpenSources()
                            },
                            onOpenSettings = {
                                lastInteractionMs = System.currentTimeMillis()
                                onOpenSettings()
                            },
                            onCycleResize = {
                                lastInteractionMs = System.currentTimeMillis()
                                onCycleResize()
                            },
                            onChangeSpeed = { sp ->
                                lastInteractionMs = System.currentTimeMillis()
                                onChangeSpeed(sp)
                                uiState = uiState.copy(playbackSpeed = sp)
                            },
                            onToggleRate = {
                                lastInteractionMs = System.currentTimeMillis()
                                uiState = uiState.copy(isLiked = !uiState.isLiked)
                            },
                            onNextEpisode = {
                                lastInteractionMs = System.currentTimeMillis()
                                onNextEpisode()
                            },
                            onSkipStamp = { stamp ->
                                lastInteractionMs = System.currentTimeMillis()
                                if (stamp.skipToNextEpisode) onNextEpisode()
                                else onSkipToStampEnd(stamp)
                            },
                            onOpenDrawer = { tab ->
                                lastInteractionMs = System.currentTimeMillis()
                                uiState = uiState.copy(activeDrawerTab = tab)
                            },
                            onPickEpisode = onPickEpisode,
                            onPickWatchNext = onPickWatchNext,
                            onDownloadEpisode = { /* Hook to CloudStream download manager if desired */ }
                        )


                    }
                }
            }
        }
        root.addView(composeView)
    }
}
