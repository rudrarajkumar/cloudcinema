package com.lagradost.cloudstream3.ui.novaflix

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage

object NfColors {
    val Bg = Color(0xFF0A0A0D)
    val Surface = Color(0xFF0F1914)
    val Elevated = Color(0xFF1F1F2A)
    val Crimson = Color(0xFF00E676)
    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFFB8B8C4)
    val TextMuted = Color(0xFF7B7B8A)
    val Border = Color(0x22FFFFFF)
}

@Composable
fun NfPlayIcon(color: Color = Color.Black, size: Dp = 18.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val p = Path().apply {
            moveTo(this@Canvas.size.width * 0.22f, this@Canvas.size.height * 0.14f)
            lineTo(this@Canvas.size.width * 0.88f, this@Canvas.size.height * 0.50f)
            lineTo(this@Canvas.size.width * 0.22f, this@Canvas.size.height * 0.86f)
            close()
        }
        drawPath(p, color = color)
    }
}

@Composable
fun NfPlusIcon(color: Color = Color.White, size: Dp = 18.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width; val h = this.size.height; val sw = w * 0.11f
        drawLine(color, Offset(w * 0.5f, h * 0.18f), Offset(w * 0.5f, h * 0.82f), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.18f, h * 0.5f), Offset(w * 0.82f, h * 0.5f), strokeWidth = sw, cap = StrokeCap.Round)
    }
}

@Composable
fun NfCheckIcon(color: Color = Color.White, size: Dp = 18.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width; val h = this.size.height
        val p = Path().apply { moveTo(w * 0.18f, h * 0.54f); lineTo(w * 0.42f, h * 0.78f); lineTo(w * 0.84f, h * 0.26f) }
        drawPath(p, color = color, style = Stroke(width = w * 0.12f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun NfSearchIcon(color: Color = Color.White, size: Dp = 20.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width; val h = this.size.height; val sw = w * 0.10f
        drawCircle(color = color, radius = w * 0.30f, center = Offset(w * 0.43f, h * 0.43f), style = Stroke(width = sw))
        drawLine(color, Offset(w * 0.65f, h * 0.65f), Offset(w * 0.86f, h * 0.86f), strokeWidth = sw, cap = StrokeCap.Round)
    }
}

@Composable
fun NfBackIcon(color: Color = Color.White, size: Dp = 22.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width; val h = this.size.height; val sw = w * 0.10f
        val p = Path().apply { moveTo(w * 0.58f, h * 0.20f); lineTo(w * 0.24f, h * 0.50f); lineTo(w * 0.58f, h * 0.80f) }
        drawPath(p, color = color, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawLine(color, Offset(w * 0.28f, h * 0.50f), Offset(w * 0.84f, h * 0.50f), strokeWidth = sw, cap = StrokeCap.Round)
    }
}

@Composable
fun NfCloseIcon(color: Color = Color.White, size: Dp = 18.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width; val h = this.size.height; val sw = w * 0.11f
        drawLine(color, Offset(w * 0.22f, h * 0.22f), Offset(w * 0.78f, h * 0.78f), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.78f, h * 0.22f), Offset(w * 0.22f, h * 0.78f), strokeWidth = sw, cap = StrokeCap.Round)
    }
}

@Composable
fun NfRefreshIcon(color: Color = Color.White, size: Dp = 19.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width; val h = this.size.height; val sw = w * 0.10f
        drawArc(color = color, startAngle = 35f, sweepAngle = 295f, useCenter = false, style = Stroke(width = sw, cap = StrokeCap.Round))
        drawLine(color, Offset(w * 0.76f, h * 0.18f), Offset(w * 0.88f, h * 0.36f), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.88f, h * 0.36f), Offset(w * 0.68f, h * 0.38f), strokeWidth = sw, cap = StrokeCap.Round)
    }
}

@Composable
fun NfInfoIcon(color: Color = Color.White, size: Dp = 18.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width; val h = this.size.height; val sw = w * 0.09f
        drawCircle(color = color, radius = w * 0.42f, style = Stroke(width = sw))
        drawCircle(color = color, radius = w * 0.06f, center = Offset(w * 0.50f, h * 0.30f))
        drawLine(color, Offset(w * 0.50f, h * 0.45f), Offset(w * 0.50f, h * 0.72f), strokeWidth = sw, cap = StrokeCap.Round)
    }
}

@Composable
fun NovaFlixTopBar(
    selectedTab: String,
    tabs: List<String>,
    guardText: String?,
    onSelectTab: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onRefresh: () -> Unit,
    onOpenStudyGuard: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color(0xF00A0A0D), Color(0xB80A0A0D), Color.Transparent)))
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "NOVAFLIX",
            color = NfColors.Crimson,
            fontSize = 22.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 2.2.sp,
            modifier = Modifier.clickable { onSelectTab("Home") }
        )
        Spacer(Modifier.width(24.dp))
        Row(
            modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEach { tab ->
                val active = tab == selectedTab
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { onSelectTab(tab) }.padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = tab,
                        color = if (active) Color.White else NfColors.TextSecondary,
                        fontSize = 14.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                    )
                    Spacer(Modifier.height(3.dp))
                    Box(
                        modifier = Modifier.width(if (active) 22.dp else 0.dp).height(2.5.dp)
                            .clip(RoundedCornerShape(2.dp)).background(if (active) NfColors.Crimson else Color.Transparent)
                    )
                }
            }
        }
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier.size(38.dp).clip(CircleShape).background(Color(0x28FFFFFF)).clickable { onOpenSearch() },
            contentAlignment = Alignment.Center,
        ) { NfSearchIcon(color = Color.White, size = 18.dp) }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier.size(38.dp).clip(CircleShape).background(Color(0x22FFFFFF)).clickable { onRefresh() },
            contentAlignment = Alignment.Center,
        ) { NfRefreshIcon(color = Color.White, size = 17.dp) }
        if (!guardText.isNullOrBlank()) {
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xCC1A070A))
                    .border(1.dp, Color(0x99E50914), RoundedCornerShape(18.dp))
                    .clickable { onOpenStudyGuard() }
                    .padding(horizontal = 12.dp, vertical = 7.dp),
            ) {
                Text(text = guardText, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp)
            }
        }
    }
}

@Composable
fun NovaHeroBillboard(
    heroes: List<NovaMediaItem>,
    heroIndex: Int,
    inMyList: Boolean,
    onSelectHeroIndex: (Int) -> Unit,
    onPlay: (NovaMediaItem) -> Unit,
    onToggleMyList: (NovaMediaItem) -> Unit,
    onMoreInfo: (NovaMediaItem) -> Unit,
) {
    val item = heroes.getOrNull(heroIndex) ?: return
    Box(modifier = Modifier.fillMaxWidth().height(450.dp).background(NfColors.Surface)) {
        if (!item.posterUrl.isNullOrBlank()) {
            Text(
                text = item.name,
                color = Color(0xFF69F0AE).copy(alpha = 0.55f),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.Center).padding(10.dp)
            )
            AsyncImage(model = com.lagradost.cloudstream3.utils.buildFastPosterRequest(androidx.compose.ui.platform.LocalContext.current, item.posterUrl), contentDescription = item.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        Box(
            modifier = Modifier.fillMaxSize().background(
                Brush.horizontalGradient(0.0f to Color(0xEE0A0A0D), 0.45f to Color(0x990A0A0D), 0.85f to Color(0x220A0A0D), 1.0f to Color(0x440A0A0D))
            )
        )
        Box(
            modifier = Modifier.fillMaxSize().background(
                Brush.verticalGradient(0.0f to Color(0x880A0A0D), 0.30f to Color.Transparent, 0.68f to Color(0xAA0A0A0D), 1.0f to NfColors.Bg)
            )
        )
        Column(
            modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth(0.70f).padding(start = 28.dp, end = 24.dp, bottom = 28.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = "▶", color = NfColors.Crimson, fontSize = 18.sp, fontWeight = FontWeight.Black)
                Spacer(Modifier.width(6.dp))
                Text(
                    text = (item.type?.name?.uppercase() ?: "FEATURED") + "  |  " + NovaFlixRepository.cleanSourceLabel(item.apiName).uppercase(),
                    color = Color(0xFFD4D4DF), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp,
                )
                if (!item.ratingText.isNullOrBlank()) {
                    Spacer(Modifier.width(10.dp))
                    Text(text = "IMDb ${item.ratingText}", color = Color(0xFFFACC15), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = item.name, color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold,
                lineHeight = 36.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(
                    modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(Color.White)
                        .clickable { onPlay(item) }.padding(horizontal = 24.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NfPlayIcon(color = Color.Black, size = 16.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(text = "Play", color = Color.Black, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
                Row(
                    modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(Color(0x55282834))
                        .border(1.dp, Color(0x44FFFFFF), RoundedCornerShape(6.dp))
                        .clickable { onToggleMyList(item) }.padding(horizontal = 18.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (inMyList) NfCheckIcon(color = Color.White, size = 16.dp) else NfPlusIcon(color = Color.White, size = 16.dp)
                    Spacer(Modifier.width(7.dp))
                    Text(text = if (inMyList) "In My List" else "My List", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
                Row(
                    modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(Color(0x44282834))
                        .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(6.dp))
                        .clickable { onMoreInfo(item) }.padding(horizontal = 16.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NfInfoIcon(color = Color.White, size = 16.dp)
                    Spacer(Modifier.width(7.dp))
                    Text(text = "More Info", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        if (heroes.size > 1) {
            Row(
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 28.dp, bottom = 32.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                heroes.indices.forEach { idx ->
                    val sel = idx == heroIndex
                    Box(
                        modifier = Modifier.width(if (sel) 22.dp else 7.dp).height(7.dp)
                            .clip(RoundedCornerShape(4.dp)).background(if (sel) NfColors.Crimson else Color(0x66FFFFFF))
                            .clickable { onSelectHeroIndex(idx) }
                    )
                }
            }
        }
    }
}

@Composable
fun NovaPosterCard(item: NovaMediaItem, onClick: () -> Unit, width: Dp = 142.dp, height: Dp = 212.dp) {
    Column(modifier = Modifier.width(width).clickable { onClick() }) {
        Box(
            modifier = Modifier.width(width).height(height).clip(RoundedCornerShape(8.dp))
                .background(NfColors.Surface).border(0.75.dp, NfColors.Border, RoundedCornerShape(8.dp))
        ) {
            if (!item.posterUrl.isNullOrBlank()) {
                Text(
                text = item.name,
                color = Color(0xFF69F0AE).copy(alpha = 0.55f),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.Center).padding(10.dp)
            )
            AsyncImage(model = com.lagradost.cloudstream3.utils.buildFastPosterRequest(androidx.compose.ui.platform.LocalContext.current, item.posterUrl), contentDescription = item.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Box(modifier = Modifier.fillMaxSize().padding(10.dp), contentAlignment = Alignment.Center) {
                    Text(text = item.name, color = NfColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
            }
            if (!item.ratingText.isNullOrBlank()) {
                Box(
                    modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).clip(RoundedCornerShape(4.dp))
                        .background(Color(0xCC0A0A0D)).padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(text = item.ratingText, color = Color(0xFFFACC15), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
            if (!item.subtitleHint.isNullOrBlank()) {
                Box(
                    modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xE6000000))))
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Text(text = item.subtitleHint, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(text = item.name, color = Color(0xFFEAEAF0), fontSize = 12.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun NovaMediaRow(title: String, items: List<NovaMediaItem>, onItemClick: (NovaMediaItem) -> Unit) {
    if (items.isEmpty()) return
    Column(modifier = Modifier.fillMaxWidth().padding(top = 18.dp)) {
        Text(
            text = title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp), maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        LazyRow(contentPadding = PaddingValues(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(items, key = { "${it.apiName}|${it.url}" }) { media ->
                NovaPosterCard(item = media, onClick = { onItemClick(media) })
            }
        }
    }
}
