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
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lagradost.cloudstream3.ui.NovaFlixStudyGuard
import com.lagradost.cloudstream3.ui.novaflix.NovaBackIcon
import com.lagradost.cloudstream3.ui.novaflix.NovaColors
import com.lagradost.cloudstream3.ui.novaflix.NovaEpisodesIcon
import com.lagradost.cloudstream3.ui.novaflix.NovaLockIcon
import com.lagradost.cloudstream3.ui.novaflix.NovaPlayIcon
import com.lagradost.cloudstream3.ui.novaflix.NovaSettingsIcon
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
    val activeDrawerTab: Int? = null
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
    var showCinejoySettings by remember { mutableStateOf(false) }
    var autoSkipEnabled by remember { mutableStateOf(NovaSkipPrefs.isAutoSkipEnabled(context)) }
    var lastAutoSkippedStart by remember { mutableLongStateOf(-1L) }

    val activeStamp = remember(state.stamps, state.positionMs) {
        NovaSkipPrefs.activeStampAt(state.stamps, state.positionMs)
    }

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
        // Locked pill
        if (state.isLocked && state.isControlsVisible) {
            Surface(
                shape = RoundedCornerShape(50),
                color = Color(0xCC0A140F),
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
                    NovaLockIcon(tint = NovaColors.AccentGreen, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Unlock", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // Floating Skip Opening / Intro / Credits / Sponsor Pill
        AnimatedVisibility(
            visible = activeStamp != null && !state.isLocked && state.activeDrawerTab == null && !showCinejoySettings,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 24.dp, bottom = if (state.isControlsVisible) 88.dp else 28.dp)
        ) {
            activeStamp?.let { stamp ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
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

        // Main Cinejoy Minimalist Controls Overlay
        AnimatedVisibility(
            visible = state.isControlsVisible && !state.isLocked && state.activeDrawerTab == null && !showCinejoySettings,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Black.copy(alpha = 0.68f),
                            0.24f to Color.Transparent,
                            0.74f to Color.Transparent,
                            1.0f to Color.Black.copy(alpha = 0.82f)
                        )
                    )
            ) {
                // 1. TOP BAR: Back + Centered Title + Guard Pill + Resize
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable { onBack() },
                        contentAlignment = Alignment.Center
                    ) {
                        NovaBackIcon(tint = Color.White, modifier = Modifier.size(22.dp))
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f).padding(horizontal = 12.dp)
                    ) {
                        Text(
                            text = state.title.ifBlank { "NovaFlix" },
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (state.subtitle.isNotBlank()) {
                            Text(
                                text = state.subtitle,
                                color = Color(0xFFB5C4BC),
                                fontSize = 11.5.sp,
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
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .clickable { onCycleResize() },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("⛶", color = Color.White, fontSize = 18.sp)
                    }
                }

                // 2. LEFT VERTICAL BRIGHTNESS SLIDER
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
                    Text("☀", color = Color.White.copy(alpha = 0.85f), fontSize = 15.sp)
                    Spacer(Modifier.height(8.dp))
                    Box(
                        modifier = Modifier.width(24.dp).height(140.dp),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Box(
                            modifier = Modifier.width(2.5.dp).fillMaxHeight()
                                .clip(RoundedCornerShape(2.dp))
                                .background(Color.White.copy(alpha = 0.25f))
                        )
                        Box(
                            modifier = Modifier.width(2.5.dp).fillMaxHeight(brightness.coerceIn(0.05f, 1f))
                                .clip(RoundedCornerShape(2.dp))
                                .background(NovaColors.AccentGreen)
                        )
                    }
                }

                // 3. CENTER CINEJOY CONTROLS (10↺   ||   ↻10)
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(56.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier.size(62.dp).clip(CircleShape).clickable { onSeekByMs(-10_000L) },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("↺", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                            Text("10", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Box(
                        modifier = Modifier.size(72.dp).clip(CircleShape).clickable { onPlayPause() },
                        contentAlignment = Alignment.Center
                    ) {
                        if (state.isPlaying) {
                            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                                Box(Modifier.width(7.dp).height(34.dp).clip(RoundedCornerShape(3.dp)).background(Color.White))
                                Box(Modifier.width(7.dp).height(34.dp).clip(RoundedCornerShape(3.dp)).background(Color.White))
                            }
                        } else {
                            NovaPlayIcon(tint = Color.White, modifier = Modifier.size(46.dp))
                        }
                    }

                    Box(
                        modifier = Modifier.size(62.dp).clip(CircleShape).clickable { onSeekByMs(10_000L) },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("↻", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                            Text("10", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // 4. BOTTOM RAZOR-THIN GREEN SEEKBAR + COMPACT CINEJOY ACTION ROW
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 24.dp, vertical = 14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = formatPlayerTime(state.positionMs),
                            color = Color.White.copy(alpha = 0.9f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(Modifier.width(12.dp))
                        val duration = state.durationMs.coerceAtLeast(1L)
                        val progress = (state.positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)

                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            Canvas(
                                modifier = Modifier.fillMaxWidth().height(12.dp).padding(horizontal = 8.dp)
                            ) {
                                state.stamps.forEach { stamp ->
                                    val x = (stamp.timestamp.startMs.toFloat() / duration.toFloat())
                                        .coerceIn(0f, 1f) * size.width
                                    drawCircle(NovaColors.AccentGreenMint, radius = 3.5f, center = Offset(x, size.height / 2f))
                                }
                            }
                            Slider(
                                value = progress,
                                onValueChange = { frac -> onSeekToMs((frac * duration).toLong()) },
                                colors = SliderDefaults.colors(
                                    thumbColor = NovaColors.AccentGreen,
                                    activeTrackColor = NovaColors.AccentGreen,
                                    inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = formatPlayerTime(state.durationMs),
                            color = Color.White.copy(alpha = 0.75f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    // Centered Cinejoy Bottom Action Strip
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(26.dp), verticalAlignment = Alignment.CenterVertically) {
                            CinejoyBottomAction(label = "Episodes", iconContent = { NovaEpisodesIcon(Color.White, Modifier.size(17.dp)) }) {
                                onOpenDrawer(1)
                            }
                            CinejoyBottomAction(label = "Servers", iconText = "☁") { onOpenSources() }
                            CinejoyBottomAction(label = "Lock", iconContent = { NovaLockIcon(Color.White, Modifier.size(17.dp)) }) {
                                onToggleLock()
                            }
                            CinejoyBottomAction(label = "Settings", iconContent = { NovaSettingsIcon(Color.White, Modifier.size(17.dp)) }) {
                                showCinejoySettings = true
                            }
                            if (state.hasNextEpisode) {
                                CinejoyBottomAction(label = "Next", iconText = "⏭") { onNextEpisode() }
                            }
                        }
                    }
                }
            }
        }

        // 5. CINEJOY 2x2 FROSTED-GLASS SETTINGS SHEET
        AnimatedVisibility(
            visible = showCinejoySettings && !state.isLocked,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xE8080D0B))
                    .clickable(enabled = false) {}
                    .padding(horizontal = 24.dp, vertical = 18.dp)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // 2x2 Glass Cards
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        CinejoySettingsCard("QUALITY & SERVER", "Change Source / Mirror", Modifier.weight(1f)) {
                            showCinejoySettings = false
                            onOpenSources()
                        }
                        CinejoySettingsCard("AUDIO & SUBTITLES", "Tracks & Delay", Modifier.weight(1f)) {
                            showCinejoySettings = false
                            onOpenSettings()
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        CinejoySettingsCard("ASPECT RATIO", "Fit / Fill / Zoom", Modifier.weight(1f)) {
                            onCycleResize()
                        }
                        CinejoySettingsCard("EPISODES", "Season & Episode List", Modifier.weight(1f)) {
                            showCinejoySettings = false
                            onOpenDrawer(1)
                        }
                    }

                    Spacer(Modifier.height(18.dp))

                    // Auto-Skip Row
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Auto-Skip Intros, Credits & Sponsors", color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
                            Text("Automatically jumps openings, recaps, credits & sponsors", color = Color(0xFF93A69C), fontSize = 12.sp)
                        }
                        Switch(
                            checked = autoSkipEnabled,
                            onCheckedChange = {
                                autoSkipEnabled = it
                                NovaSkipPrefs.setAutoSkipEnabled(context, it)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.Black,
                                checkedTrackColor = NovaColors.AccentGreen
                            )
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    // Playback Speed Pills
                    Text("Playback Speed", color = Color(0xFF9EB3A7), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f).forEach { sp ->
                            val sel = kotlin.math.abs(sp - state.playbackSpeed) < 0.01f
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (sel) NovaColors.AccentGreen else Color.White.copy(alpha = 0.08f),
                                modifier = Modifier.weight(1f).clickable { onChangeSpeed(sp) }
                            ) {
                                Text(
                                    text = "${trimSpeed(sp)}x",
                                    color = if (sel) Color.Black else Color.White,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 10.dp)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.weight(1f))

                    // Bottom CLOSE bar (exact Cinejoy style)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White.copy(alpha = 0.10f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .clickable { showCinejoySettings = false }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("CLOSE", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                        }
                    }
                }
            }
        }

        // 6. EPISODES / WATCH NEXT DRAWER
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
    }
}

@Composable
private fun CinejoySettingsCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.07f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
        modifier = modifier.clickable { onClick() }
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text(label, color = Color(0xFF9EB3A7), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
            Spacer(Modifier.height(4.dp))
            Text(value, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun CinejoyBottomAction(
    label: String,
    iconContent: (@Composable () -> Unit)? = null,
    iconText: String? = null,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        if (iconContent != null) iconContent()
        else if (iconText != null) Text(iconText, color = Color.White, fontSize = 16.sp)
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
    return if (h > 0) String.format("%d:%02d:%02d", h, m, s)
    else String.format("%d:%02d", m, s)
}
