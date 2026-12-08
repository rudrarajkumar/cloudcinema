package com.lagradost.cloudstream3.ui.novaflix

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.lagradost.cloudstream3.utils.buildFastPosterRequest

object NovaColors {
    val AccentGreen = Color(0xFF00E676)
    val AccentGreenDeep = Color(0xFF00C853)
    val AccentGreenMint = Color(0xFF69F0AE)
    val AccentGreenGlass = Color(0x3300E676)
    val AccentGreenBorder = Color(0x9900E676)
    val BackgroundBlack = Color(0xFF050706)
    val CardSurface = Color(0xFF101613)
    val TextPrimary = Color(0xFFF3FFF8)
    val TextSecondary = Color(0xFF9EB3A7)
}

val NovaFlixGreenScheme = darkColorScheme(
    primary = NovaColors.AccentGreen,
    onPrimary = Color(0xFF00210E),
    primaryContainer = Color(0xFF0A2E1B),
    onPrimaryContainer = NovaColors.AccentGreenMint,
    secondary = NovaColors.AccentGreenDeep,
    onSecondary = Color.Black,
    background = NovaColors.BackgroundBlack,
    surface = NovaColors.CardSurface,
    onBackground = NovaColors.TextPrimary,
    onSurface = NovaColors.TextPrimary
)

@Composable
fun NovaContinueWatchingRow(
    items: List<NovaMediaItem>,
    onItemClick: (NovaMediaItem) -> Unit,
    onRemoveItem: (NovaMediaItem) -> Unit,
    onClearAll: () -> Unit
) {
    val context = LocalContext.current
    var showConfirm by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Continue Watching",
                color = NovaColors.TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { showConfirm = true }
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Clear Watch History",
                    tint = NovaColors.AccentGreen,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text("Clear All", color = NovaColors.AccentGreen, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(items, key = { "cw|${it.apiName}|${it.url}" }) { item ->
                Column(
                    modifier = Modifier
                        .width(134.dp)
                        .clickable { onItemClick(item) }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(194.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(NovaColors.CardSurface)
                    ) {
                        AsyncImage(
                            model = buildFastPosterRequest(context, item.posterUrl, isHeroBanner = false),
                            contentDescription = item.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        // Top-right single-item delete 'X' chip
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(6.dp)
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.78f))
                                .clickable { onRemoveItem(item) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Remove from Continue Watching",
                                tint = NovaColors.AccentGreenMint,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        item.subtitleHint?.takeIf { it.isNotBlank() }?.let { hint ->
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(6.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color.Black.copy(alpha = 0.72f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(hint, color = NovaColors.AccentGreenMint, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = item.name,
                        color = NovaColors.TextPrimary,
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }

    if (showConfirm) {
        AlertDialog(
            onDismissRequest = { showConfirm = false },
            containerColor = NovaColors.CardSurface,
            title = { Text("Clear Continue Watching?", color = NovaColors.TextPrimary) },
            text = {
                Text(
                    "Remove all items from your watch history?",
                    color = NovaColors.TextSecondary
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NovaColors.AccentGreen,
                        contentColor = Color.Black
                    ),
                    onClick = {
                        showConfirm = false
                        onClearAll()
                    }
                ) { Text("Clear All", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showConfirm = false }) {
                    Text("Cancel", color = NovaColors.TextSecondary)
                }
            }
        )
    }
}
