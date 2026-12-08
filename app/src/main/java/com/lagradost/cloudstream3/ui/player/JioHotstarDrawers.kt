package com.lagradost.cloudstream3.ui.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.lagradost.cloudstream3.ui.novaflix.NovaColors
import com.lagradost.cloudstream3.utils.buildFastPosterRequest

data class JioEpisodeCardModel(
    val index: Int,
    val season: Int,
    val episode: Int,
    val title: String,
    val metaLine: String, // e.g., "S1 E1 • 31 Aug 2021 • 33m"
    val description: String,
    val thumbnailUrl: String?,
    val headers: Map<String, String>? = null
)

data class JioWatchNextCardModel(
    val id: String,
    val title: String,
    val subtitle: String,
    val thumbnailUrl: String?,
    val headers: Map<String, String>? = null
)

@Composable
fun JioHotstarPlayerDrawer(
    initialTab: Int,
    seasons: List<Int>,
    selectedSeason: Int,
    episodes: List<JioEpisodeCardModel>,
    watchNext: List<JioWatchNextCardModel>,
    onSelectSeason: (Int) -> Unit,
    onClose: () -> Unit,
    onEpisodeClick: (JioEpisodeCardModel) -> Unit,
    onWatchNextClick: (JioWatchNextCardModel) -> Unit,
    onDownloadClick: (JioEpisodeCardModel) -> Unit
) {
    var activeTab by remember(initialTab) { mutableIntStateOf(initialTab) }
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xF0050706))
            .padding(horizontal = 24.dp, vertical = 16.dp)
    ) {
        // Top Header: Watch Next | Episodes  ...  [X]
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(26.dp)) {
                DrawerTabTitle("Watch Next", activeTab == 0) { activeTab = 0 }
                DrawerTabTitle("Episodes", activeTab == 1) { activeTab = 1 }
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Default.Close, "Close", tint = Color.White, modifier = Modifier.size(24.dp))
            }
        }

        HorizontalDivider(color = Color.White.copy(alpha = 0.1f))
        Spacer(Modifier.height(14.dp))

        if (activeTab == 1) {
            // Season selector strip: Season 1, Season 2, Season 3...
            if (seasons.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    modifier = Modifier.padding(bottom = 16.dp)
                ) {
                    items(seasons) { s ->
                        val isSel = s == selectedSeason
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.clickable { onSelectSeason(s) }
                        ) {
                            Text(
                                text = "Season $s",
                                color = if (isSel) Color.White else Color(0xFF8C9892),
                                fontSize = 15.sp,
                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                            )
                            Spacer(Modifier.height(6.dp))
                            Box(
                                modifier = Modifier
                                    .width(56.dp)
                                    .height(2.5.dp)
                                    .background(if (isSel) NovaColors.AccentGreen else Color.Transparent)
                            )
                        }
                    }
                }
            }

            // Horizontal 16:9 Episode Cards
            LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                items(episodes, key = { "${it.season}_${it.episode}_${it.index}" }) { ep ->
                    Column(
                        modifier = Modifier
                            .width(245.dp)
                            .clickable { onEpisodeClick(ep) }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(NovaColors.CardSurface)
                        ) {
                            AsyncImage(
                                model = buildFastPosterRequest(context, ep.thumbnailUrl, ep.headers, isHeroBanner = false),
                                contentDescription = ep.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            0.5f to Color.Transparent,
                                            1f to Color.Black.copy(alpha = 0.72f)
                                        )
                                    )
                            )
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(8.dp)
                                    .size(22.dp)
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = ep.title,
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "↓",
                                color = NovaColors.AccentGreenMint,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clickable { onDownloadClick(ep) }
                                    .padding(horizontal = 6.dp)
                            )
                        }
                        Text(
                            text = ep.metaLine,
                            color = Color(0xFFB5C2BC),
                            fontSize = 12.sp,
                            maxLines = 1
                        )
                        if (ep.description.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = ep.description,
                                color = Color(0xFF8A9791),
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        } else {
            // Watch Next Horizontal Landscape Row
            LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                items(watchNext, key = { it.id }) { item ->
                    Column(
                        modifier = Modifier
                            .width(235.dp)
                            .clickable { onWatchNextClick(item) }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(NovaColors.CardSurface)
                        ) {
                            AsyncImage(
                                model = buildFastPosterRequest(context, item.thumbnailUrl, item.headers, isHeroBanner = false),
                                contentDescription = item.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(8.dp)
                                    .size(20.dp)
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = item.title,
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = item.subtitle,
                            color = Color(0xFF8A9791),
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerTabTitle(title: String, selected: Boolean, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable { onClick() }
    ) {
        Text(
            text = title,
            color = if (selected) Color.White else Color(0xFF8A9791),
            fontSize = 16.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
        Spacer(Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .width(70.dp)
                .height(2.5.dp)
                .background(if (selected) NovaColors.AccentGreen else Color.Transparent)
        )
    }
}

/** JioHotstar-style Title Detail Modal (Trailer / Languages / IMDb / Watch First Episode CTA / Genres) */
@Composable
fun JioHotstarDetailModal(
    title: String,
    tagline: String = "",
    bannerUrl: String?,
    headers: Map<String, String>? = null,
    ratingText: String = "",
    metaLine: String = "",
    ctaLabel: String = "Watch First Episode",
    ctaSubLabel: String = "S1 E1",
    languages: List<String> = listOf("Hindi", "English Original"),
    genres: List<String> = emptyList(),
    onDismiss: () -> Unit,
    onPlayClick: (selectedLanguage: String) -> Unit
) {
    val context = LocalContext.current
    var selectedLang by remember { mutableStateOf(languages.firstOrNull() ?: "English") }
    var muted by remember { mutableStateOf(true) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.78f))
            .clickable { onDismiss() },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFF0E1311),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
            modifier = Modifier
                .fillMaxWidth(0.64f)
                .fillMaxHeight(0.9f)
                .clickable(enabled = false) {}
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Backdrop / Trailer Area
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1.05f)
                        .background(Color.Black)
                ) {
                    AsyncImage(
                        model = buildFastPosterRequest(context, bannerUrl, headers, isHeroBanner = true),
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0f to Color.Black.copy(alpha = 0.45f),
                                    0.6f to Color.Transparent,
                                    1f to Color(0xFF0E1311)
                                )
                            )
                    )
                    Text(
                        text = "TRAILER",
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 11.sp,
                        letterSpacing = 1.6.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(16.dp)
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.45f))
                    ) {
                        Icon(Icons.Default.Close, "Close", tint = Color.White)
                    }

                    // Bottom Language Selector Bar + Mute toggle
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            items(languages) { lang ->
                                val active = lang == selectedLang
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (active) NovaColors.AccentGreenGlass else Color.Transparent,
                                    border = if (active) BorderStroke(1.dp, NovaColors.AccentGreen) else null,
                                    modifier = Modifier.clickable { selectedLang = lang }
                                ) {
                                    Text(
                                        text = lang,
                                        color = if (active) NovaColors.AccentGreenMint else Color(0xFFB5C2BC),
                                        fontSize = 12.sp,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = if (muted) "🔇" else "🔊",
                            fontSize = 16.sp,
                            modifier = Modifier
                                .clickable { muted = !muted }
                                .padding(horizontal = 8.dp)
                        )
                    }
                }

                // Bottom Details & Primary CTA
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 14.dp)
                ) {
                    Text(
                        text = title.uppercase(),
                        color = Color.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Black,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (tagline.isNotBlank()) {
                        Text(
                            text = tagline,
                            color = Color(0xFFB8C7BF),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (ratingText.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = ratingText,
                            color = NovaColors.AccentGreen,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (metaLine.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = metaLine,
                            color = Color(0xFFD6E0DA),
                            fontSize = 12.5.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = { onPlayClick(selectedLang) },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NovaColors.AccentGreen,
                            contentColor = Color.Black
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(ctaLabel, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        if (ctaSubLabel.isNotBlank()) {
                            Spacer(Modifier.width(6.dp))
                            Text(ctaSubLabel, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                        }
                    }
                    if (genres.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = genres.joinToString("  |  "),
                            color = Color(0xFF9FB0A7),
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
