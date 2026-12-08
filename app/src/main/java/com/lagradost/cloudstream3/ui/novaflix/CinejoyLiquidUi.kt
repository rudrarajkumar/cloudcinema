package com.lagradost.cloudstream3.ui.novaflix

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.lagradost.cloudstream3.utils.buildFastPosterRequest
import kotlinx.coroutines.launch

/** Smooth Cinejoy-style ambient fluid emerald/obsidian backdrop (zero lag) */
@Composable
fun CinejoyAmbientBackground(
    modifier: Modifier = Modifier,
    warmTint: Color = Color(0xFF0A2A1C),
    accentTint: Color = Color(0xFF071D26)
) {
    Canvas(modifier = modifier.fillMaxSize().background(Color(0xFF060908))) {
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(warmTint.copy(alpha = 0.75f), Color.Transparent),
                center = Offset(size.width * 0.22f, size.height * 0.18f),
                radius = size.maxDimension * 0.65f
            )
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(accentTint.copy(alpha = 0.65f), Color.Transparent),
                center = Offset(size.width * 0.82f, size.height * 0.72f),
                radius = size.maxDimension * 0.70f
            )
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF00E676).copy(alpha = 0.10f), Color.Transparent),
                center = Offset(size.width * 0.55f, size.height * 0.35f),
                radius = size.maxDimension * 0.45f
            )
        )
    }
}

/** Floating Cinejoy frosted-glass pill navbar */
@Composable
fun CinejoyFloatingTopBar(
    selectedTab: String,
    tabs: List<String>,
    guardText: String?,
    onSelectTab: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onRefresh: () -> Unit,
    onOpenStudyGuard: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Brand mark on left
        Text(
            text = "NOVAFLIX",
            color = NovaColors.AccentGreen,
            fontSize = 21.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 2.sp,
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable { onSelectTab("Home") }
                .padding(horizontal = 6.dp, vertical = 4.dp)
        )

        // Center/Right Floating Frosted-Glass Pill
        Surface(
            shape = RoundedCornerShape(50),
            color = Color(0x99121B16),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
            shadowElevation = 10.dp
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                tabs.forEach { tab ->
                    val active = tab == selectedTab
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (active) Color.White else Color.Transparent)
                            .clickable { onSelectTab(tab) }
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tab,
                            color = if (active) Color(0xFF07110C) else Color(0xFFD5E3DC),
                            fontSize = 13.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }

                // Search pill icon
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .clickable { onOpenSearch() },
                    contentAlignment = Alignment.Center
                ) {
                    Text("⌕", color = Color.White, fontSize = 18.sp)
                }

                // Refresh pill icon
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .clickable { onRefresh() },
                    contentAlignment = Alignment.Center
                ) {
                    Text("↻", color = NovaColors.AccentGreenMint, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }

                // Emerald Green Study Guard pill
                if (!guardText.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = NovaColors.AccentGreenGlass,
                        border = BorderStroke(1.dp, NovaColors.AccentGreenBorder),
                        modifier = Modifier
                            .padding(start = 2.dp)
                            .clickable { onOpenStudyGuard() }
                    ) {
                        Text(
                            text = guardText,
                            color = Color.White,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

/** Exact Cinejoy "Discover something new" Search Screen with Trending Today grid */
@Composable
fun CinejoySearchOverlay(
    trendingItems: List<NovaMediaItem>,
    onClose: () -> Unit,
    onSelectItem: (NovaMediaItem) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<NovaMediaItem>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        CinejoyAmbientBackground(
            warmTint = Color(0xFF0A3320),
            accentTint = Color(0xFF280D14)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 24.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar with Back arrow
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.10f))
                        .clickable { onClose() },
                    contentAlignment = Alignment.Center
                ) {
                    NovaBackIcon(tint = Color.White, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(12.dp))
                Text("NOVAFLIX", color = NovaColors.AccentGreen, fontSize = 18.sp, fontWeight = FontWeight.Black, letterSpacing = 1.8.sp)
            }

            Spacer(Modifier.height(18.dp))

            // Headline
            Text(
                text = "Discover something new",
                color = Color.White,
                fontSize = 30.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(16.dp))

            // Frosted pill search input
            Surface(
                shape = RoundedCornerShape(50),
                color = Color(0x77161E1A),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                modifier = Modifier
                    .fillMaxWidth(0.65f)
                    .height(48.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp)
                ) {
                    Text("⌕", color = Color(0xFFA8BDB2), fontSize = 20.sp)
                    Spacer(Modifier.width(10.dp))
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            Text("Search movies, K-dramas, anime...", color = Color(0xFF8EA398), fontSize = 14.sp)
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { q ->
                                query = q
                                if (q.trim().length >= 2) {
                                    scope.launch {
                                        isSearching = true
                                        results = runCatching { NovaFlixRepository.searchUnified(q.trim()) }.getOrDefault(emptyList())
                                        isSearching = false
                                    }
                                } else {
                                    results = emptyList()
                                }
                            },
                            singleLine = true,
                            textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                            cursorBrush = SolidColor(NovaColors.AccentGreen),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (query.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.12f))
                                .clickable { query = ""; results = emptyList() },
                            contentAlignment = Alignment.Center
                        ) {
                            NovaCloseIcon(tint = Color.White, modifier = Modifier.size(13.dp))
                        }
                    }
                }
            }

            Spacer(Modifier.height(22.dp))

            val displayList = if (query.trim().length >= 2) results else trendingItems
            Text(
                text = when {
                    isSearching -> "Searching..."
                    query.trim().length >= 2 -> "Search Results (${results.size})"
                    else -> "Trending Today"
                },
                color = Color(0xFFD5E6DC),
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )

            Spacer(Modifier.height(14.dp))

            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 148.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(bottom = 36.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(displayList, key = { "srch|${it.apiName}|${it.url}" }) { item ->
                    Column(
                        modifier = Modifier.clickable { onSelectItem(item) }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(2f / 3f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color(0xFF13261C), Color(0xFF0B110E))
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = item.name,
                                color = NovaColors.AccentGreenMint.copy(alpha = 0.6f),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                maxLines = 3,
                                modifier = Modifier.padding(10.dp)
                            )
                            AsyncImage(
                                model = buildFastPosterRequest(context, item.posterUrl, isHeroBanner = false),
                                contentDescription = item.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = item.name,
                            color = Color.White,
                            fontSize = 12.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
