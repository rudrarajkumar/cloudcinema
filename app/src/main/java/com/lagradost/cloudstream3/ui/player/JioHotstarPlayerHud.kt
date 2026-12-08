package com.lagradost.cloudstream3.ui.player

import android.app.Activity
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lagradost.cloudstream3.ui.novaflix.NovaColors
import com.lagradost.cloudstream3.ui.NovaFlixStudyGuard
import com.lagradost.cloudstream3.utils.videoskip.NovaSkipPrefs
import com.lagradost.cloudstream3.utils.videoskip.VideoSkipStamp

data class JioPlayerUiState(
    val title: String = "",
    val subtitle: String = "",
    val isPlaying: Boolean = true,
    val isLocked: Boolean = false,
    val isControlsVisible: Boolean = true,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val isLiked: Boolean = false,
    val hasNextEpisode: Boolean = true,
    val stamps: List<VideoSkipStamp> = emptyList(),
    val activeDrawerTab: Int? = null // null = closed, 0 = Watch Next, 1 = Episodes
)

@Composable
fun JioHotstarPlayerHud(
    state: JioPlayerUiState,
    episodes: List<JioEpisodeCardModel>,
    watchNext: List<JioWatchNextCardModel>,
    seasons: List<Int>,
    selectedSeason: Int,
    onSelectSeason: (Int) -> Unit,
    onBack: () -> Unit,
    onToggleControls: () -> Unit,
    onPlayPause: () -> Unit,
    onSeekByMs: (Long) -> Unit,
    onSeekToMs: (Long) -> Unit,
    onToggleLock: () -> Unit,
    onOpenSources: () -> Unit,
    onOpenSettings: () -> Unit,
    onCycleResize: () -> Unit,
    onChangeSpeed: (Float) -> Unit,
    onToggleRate: () -> Unit,
    onNextEpisode: () -> Unit,
    onSkipStamp: (VideoSkipStamp) -> Unit,
    onOpenDrawer: (Int?) -> Unit,
    onPickEpisode: (JioEpisodeCardModel) -> Unit,
    onPickWatchNext: (JioWatchNextCardModel) -> Unit,
    onDownloadEpisode: (JioEpisodeCardModel) -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val guardRem by NovaFlixStudyGuard.remainingSecFlow.collectAsState()

    var brightness by remember {
        mutableFloatStateOf(
            activity?.window?.attributes?.screenBrightness?.takeIf { it in 0.05f..1f }
                ?: runCatching {
                    Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS) / 255f
                }.getOrDefault(0.6f)
        )
    }
    var showSpeedPicker by remember { mutableStateOf(false) }
    var autoSkipEnabled by remember { mutableStateOf(NovaSkipPrefs.isAutoSkipEnabled(context)) }
    var lastAutoSkippedStart by remember { mutableLongStateOf(-1L) }

    val activeStamp = remember(state.stamps, state.positionMs) {
        NovaSkipPrefs.activeStampAt(state.stamps, state.positionMs)
    }

    // Trigger Auto-Skip once per stamp when enabled
    LaunchedEffect(activeStamp?.timestamp?.startMs, autoSkipEnabled) {
        val stamp = activeStamp ?: return@LaunchedEffect
        if (autoSkipEnabled && lastAutoSkippedStart != stamp.timestamp.startMs) {
            lastAutoSkippedStart = stamp.timestamp.startMs
            onSkipStamp(stamp)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                indication = null,
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
            ) { onToggleControls() }
    ) {
        // Locked mini unlock pill only
        if (state.isLocked && state.isControlsVisible) {
            Surface(
                shape = RoundedCornerShape(50),
                color = Color.Black.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, NovaColors.AccentGreenBorder),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(20.dp)
                    .clickable { onToggleLock() }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Default.Lock, null, tint = NovaColors.AccentGreen, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Unlock", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // Floating Skip Intro / Opening / Credits / Sponsor Pill (visible even when HUD is hidden)
        AnimatedVisibility(
            visible = activeStamp != null && !state.isLocked && state.activeDrawerTab == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 22.dp, bottom = if (state.isControlsVisible) 96.dp else 28.dp)
        ) {
            activeStamp?.let { stamp ->
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xE60B1711),
                    border = BorderStroke(1.2.dp, NovaColors.AccentGreen),
                    modifier = Modifier.clickable { onSkipStamp(stamp) }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = NovaSkipPrefs.labelFor(stamp),
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("»", color = NovaColors.AccentGreen, fontSize = 16.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
        }

        // Main JioHotstar Controls Overlay
        AnimatedVisibility(
            visible = state.isControlsVisible && !state.isLocked && state.activeDrawerTab == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Black.copy(alpha = 0.72f),
                            0.25f to Color.Transparent,
                            0.72f to Color.Transparent,
                            1.0f to Color.Black.copy(alpha = 0.85f)
                        )
                    )
            ) {
                // ===== 1. TOP BAR (JioHotstar: Back + Title/Ep on Left; Source/Lock/Settings/Resize + Guard on Right) =====
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, "Back", tint = Color.White, modifier = Modifier.size(24.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = state.title.ifBlank { "NovaFlix Player" },
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (state.subtitle.isNotBlank()) {
                            Text(
                                text = state.subtitle,
                                color = Color(0xFFB3BEB8),
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (guardRem > 0) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = NovaColors.AccentGreenGlass,
                            border = BorderStroke(1.dp, NovaColors.AccentGreenBorder),
                            modifier = Modifier.padding(end = 10.dp)
                        ) {
                            Text(
                                text = "GUARD ${NovaFlixStudyGuard.formatMmSs(guardRem)}",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    // Auto-Skip quick toggle pill
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (autoSkipEnabled) NovaColors.AccentGreenGlass else Color.White.copy(alpha = 0.1f),
                        border = BorderStroke(1.dp, if (autoSkipEnabled) NovaColors.AccentGreen else Color.White.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .clickable {
                                autoSkipEnabled = !autoSkipEnabled
                                NovaSkipPrefs.setAutoSkipEnabled(context, autoSkipEnabled)
                            }
                    ) {
                        Text(
                            text = if (autoSkipEnabled) "Auto-Skip ON" else "Auto-Skip OFF",
                            color = if (autoSkipEnabled) NovaColors.AccentGreenMint else Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }

                    PlayerTopChip("Sources", onOpenSources)
                    IconButton(onClick = onToggleLock) {
                        Icon(Icons.Default.Lock, "Lock", tint = Color.White, modifier = Modifier.size(21.dp))
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Default.Settings, "Settings", tint = Color.White, modifier = Modifier.size(21.dp))
                    }
                    PlayerTopChip("⛶", onCycleResize)
                }

                // ===== 2. LEFT VERTICAL BRIGHTNESS BAR (Exact JioHotstar style) =====
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 24.dp)
                        .pointerInput(Unit) {
                            detectVerticalDragGestures { _, dragAmount ->
                                val next = (brightness - dragAmount / 320f).coerceIn(0.05f, 1f)
                                brightness = next
                                activity?.window?.let { win ->
                                    val lp = win.attributes
                                    lp.screenBrightness = next
                                    win.attributes = lp
                                }
                            }
                        }
                ) {
                    Text("☀", color = Color.White.copy(alpha = 0.9f), fontSize = 16.sp)
                    Spacer(Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .width(24.dp)
                            .height(150.dp),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .width(2.5.dp)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(2.dp))
                                .background(Color.White.copy(alpha = 0.25f))
                        )
                        Box(
                            modifier = Modifier
                                .width(2.5.dp)
                                .fillMaxHeight(brightness.coerceIn(0.05f, 1f))
                                .clip(RoundedCornerShape(2.dp))
                                .background(NovaColors.AccentGreen)
                        )
                    }
                }

                // ===== 3. CENTER CLEAN CONTROLS («   ||   ») — NO EMPTY BOX =====
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(86.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .clickable { onSeekByMs(-10_000L) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("«", color = Color.White, fontSize = 38.sp, fontWeight = FontWeight.Light)
                    }

                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .clickable { onPlayPause() },
                        contentAlignment = Alignment.Center
                    ) {
                        if (state.isPlaying) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(Modifier.width(5.dp).height(28.dp).clip(RoundedCornerShape(2.dp)).background(Color.White))
                                Box(Modifier.width(5.dp).height(28.dp).clip(RoundedCornerShape(2.dp)).background(Color.White))
                            }
                        } else {
                            Icon(Icons.Default.PlayArrow, "Play", tint = Color.White, modifier = Modifier.size(46.dp))
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .clickable { onSeekByMs(10_000L) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("»", color = Color.White, fontSize = 38.sp, fontWeight = FontWeight.Light)
                    }
                }

                // ===== 4. BOTTOM SEEKBAR WITH SKIP MARKERS + JIOHOTSTAR ACTION BAR =====
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                ) {
                    // Seekbar row + remaining time
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val duration = state.durationMs.coerceAtLeast(1L)
                        val progress = (state.positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)

                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            // Chapter / Skip Stamp dot markers along the seekbar
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(14.dp)
                                    .padding(horizontal = 8.dp)
                            ) {
                                state.stamps.forEach { stamp ->
                                    val x = (stamp.timestamp.startMs.toFloat() / duration.toFloat())
                                        .coerceIn(0f, 1f) * size.width
                                    drawCircle(
                                        color = NovaColors.AccentGreenMint,
                                        radius = 3.5f,
                                        center = Offset(x, size.height / 2f)
                                    )
                                }
                            }
                            Slider(
                                value = progress,
                                onValueChange = { frac -> onSeekToMs((frac * duration).toLong()) },
                                colors = SliderDefaults.colors(
                                    thumbColor = Color.White,
                                    activeTrackColor = NovaColors.AccentGreen,
                                    inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = formatPlayerTime((state.durationMs - state.positionMs).coerceAtLeast(0L)),
                            color = Color.White.copy(alpha = 0.9f),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    // Bottom Action Bar: Watch Next | Episodes (Left) — Speed | Rate | Next Episode (Right)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(22.dp), verticalAlignment = Alignment.CenterVertically) {
                            BottomActionItem(label = "Watch Next", iconText = "◎") { onOpenDrawer(0) }
                            BottomActionItem(label = "Episodes", icon = Icons.Default.List) { onOpenDrawer(1) }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(22.dp), verticalAlignment = Alignment.CenterVertically) {
                            BottomActionItem(
                                label = "Speed ${trimSpeed(state.playbackSpeed)}x",
                                iconText = "◔"
                            ) { showSpeedPicker = true }

                            BottomActionItem(
                                label = if (state.isLiked) "Rated" else "Rate",
                                icon = if (state.isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                iconTint = if (state.isLiked) NovaColors.AccentGreen else Color.White
                            ) { onToggleRate() }

                            if (state.hasNextEpisode) {
                                BottomActionItem(label = "Next Episode", iconText = "⏭") { onNextEpisode() }
                            }
                        }
                    }
                }
            }
        }

        // ===== 5. JIOHOTSTAR WATCH NEXT / EPISODES DRAWER =====
        AnimatedVisibility(
            visible = state.activeDrawerTab != null && !state.isLocked,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            JioHotstarPlayerDrawer(
                initialTab = state.activeDrawerTab ?: 1,
                seasons = seasons,
                selectedSeason = selectedSeason,
                episodes = episodes,
                watchNext = watchNext,
                onSelectSeason = onSelectSeason,
                onClose = { onOpenDrawer(null) },
                onEpisodeClick = {
                    onOpenDrawer(null)
                    onPickEpisode(it)
                },
                onWatchNextClick = {
                    onOpenDrawer(null)
                    onPickWatchNext(it)
                },
                onDownloadClick = onDownloadEpisode
            )
        }

        // Speed Picker Dialog (0.5x to 2.0x including 1.5x & 1.75x)
        if (showSpeedPicker) {
            val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)
            AlertDialog(
                onDismissRequest = { showSpeedPicker = false },
                containerColor = NovaColors.CardSurface,
                title = { Text("Playback Speed", color = Color.White, fontWeight = FontWeight.Bold) },
                text = {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        speeds.forEach { sp ->
                            val selected = kotlin.math.abs(sp - state.playbackSpeed) < 0.01f
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) NovaColors.AccentGreen else Color.White.copy(alpha = 0.08f),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        onChangeSpeed(sp)
                                        showSpeedPicker = false
                                    }
                            ) {
                                Text(
                                    text = "${trimSpeed(sp)}x",
                                    color = if (selected) Color.Black else Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showSpeedPicker = false }) {
                        Text("Close", color = NovaColors.AccentGreen)
                    }
                }
            )
        }
    }
}

@Composable
private fun PlayerTopChip(label: String, onClick: () -> Unit) {
    Text(
        text = label,
        color = Color.White,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 6.dp)
    )
}

@Composable
private fun BottomActionItem(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    iconText: String? = null,
    iconTint: Color = Color.White,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable { onClick() }
            .padding(horizontal = 6.dp, vertical = 6.dp)
    ) {
        if (icon != null) {
            Icon(icon, null, tint = iconTint, modifier = Modifier.size(18.dp))
        } else if (iconText != null) {
            Text(iconText, color = iconTint, fontSize = 16.sp)
        }
        Spacer(Modifier.width(6.dp))
        Text(label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

private fun trimSpeed(sp: Float): String =
    if (sp % 1f == 0f) sp.toInt().toString() else sp.toString()

private fun formatPlayerTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return String.format("%02d:%02d:%02d", h, m, s)
}
