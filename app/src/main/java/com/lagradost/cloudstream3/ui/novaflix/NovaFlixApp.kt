package com.lagradost.cloudstream3.ui.novaflix

import android.app.Activity
import android.widget.Toast
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.lagradost.cloudstream3.TvType
import com.lagradost.cloudstream3.ui.NovaFlixStudyGuard
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun NovaFlixRoot() {
    val isPlayerOpen by NovaFlixBridge.isPlayerOpen.collectAsState()
    if (isPlayerOpen) return

    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()

    val pluginsVer by NovaFlixBridge.pluginsVersion.collectAsState()
    val guardRem by NovaFlixStudyGuard.remainingSecFlow.collectAsState()

    val tabs = remember { listOf("Home", "Movies", "Series", "Asian Dramas", "My List") }
    var selectedTab by remember { mutableStateOf("Home") }
    var searchOpen by remember { mutableStateOf(false) }

    var heroes by remember { mutableStateOf<List<NovaMediaItem>>(emptyList()) }
    var rows by remember { mutableStateOf<List<NovaRow>>(emptyList()) }
    var heroIndex by remember { mutableIntStateOf(0) }
    var isLoadingHome by remember { mutableStateOf(true) }
    var statusText by remember { mutableStateOf("Loading MovieBox, KissKH & HDHub4u...") }

    var myList by remember { mutableStateOf(NovaFlixRepository.loadSavedList(context, continueWatching = false)) }
    var continueList by remember { mutableStateOf(NovaFlixRepository.loadSavedList(context, continueWatching = true)) }

    var activeDetailsItem by remember { mutableStateOf<NovaMediaItem?>(null) }
    var loadedDetails by remember { mutableStateOf<NovaDetails?>(null) }
    var isLoadingDetails by remember { mutableStateOf(false) }
    var selectedSeason by remember { mutableIntStateOf(1) }

    fun triggerHomeLoad() {
        scope.launch {
            isLoadingHome = true
            var attempts = 0
            while (NovaFlixRepository.activeApis().isEmpty() && attempts < 24) {
                delay(500L)
                attempts++
            }
            if (NovaFlixRepository.activeApis().isEmpty()) {
                statusText = "Sources are still initializing. Tap Refresh in a moment."
                isLoadingHome = false
                return@launch
            }
            statusText = "Loading unified catalog..."
            val (h, r) = NovaFlixRepository.loadUnifiedHome()
            if (r.isNotEmpty()) {
                heroes = h; rows = r; heroIndex = 0; com.lagradost.cloudstream3.utils.prefetchHeroBanners(context, h.map { it.posterUrl to null })
            } else {
                statusText = "Could not load catalog right now. Check your internet or tap Refresh."
            }
            isLoadingHome = false
        }
    }

    fun openDetails(item: NovaMediaItem, autoPlay: Boolean = false) {
        activeDetailsItem = item
        loadedDetails = null
        isLoadingDetails = true
        scope.launch {
            val d = NovaFlixRepository.loadDetails(item)
            loadedDetails = d
            isLoadingDetails = false
            if (d == null) {
                Toast.makeText(context, "Could not load details for ${item.name}", Toast.LENGTH_SHORT).show()
                return@launch
            }
            selectedSeason = d.episodes.firstOrNull()?.season ?: 1
            if (autoPlay && d.episodes.isNotEmpty()) {
                val hint = if (d.isSeries) "S${d.episodes[0].season}:E${d.episodes[0].episode}" else "Movie"
                continueList = NovaFlixRepository.recordContinueWatching(context, item, hint)
                val bundle = NovaFlixRepository.buildPlayerBundle(d, 0)
                NovaFlixStudyGuard.showFloatingPill = true
                NovaFlixBridge.isPlayerOpen.value = true
                NovaFlixBridge.launchPlayerCallback?.invoke(bundle)
            }
        }
    }

    fun playEpisode(details: NovaDetails, ep: NovaEpisodeItem) {
        val hint = if (details.isSeries) "S${ep.season}:E${ep.episode}" else "Movie"
        continueList = NovaFlixRepository.recordContinueWatching(context, details.item, hint)
        val bundle = NovaFlixRepository.buildPlayerBundle(details, ep.index)
        NovaFlixStudyGuard.showFloatingPill = true
        NovaFlixBridge.isPlayerOpen.value = true
        NovaFlixBridge.launchPlayerCallback?.invoke(bundle)
    }

    LaunchedEffect(pluginsVer) {
        if (rows.isEmpty() || pluginsVer > 0) triggerHomeLoad()
    }

    LaunchedEffect(heroes.size, selectedTab, activeDetailsItem, searchOpen) {
        if (heroes.size > 1 && selectedTab == "Home" && activeDetailsItem == null && !searchOpen) {
            while (true) {
                delay(9000L)
                heroIndex = (heroIndex + 1) % heroes.size
            }
        }
    }

    BackHandler(enabled = activeDetailsItem != null || searchOpen || selectedTab != "Home") {
        when {
            activeDetailsItem != null -> { activeDetailsItem = null; loadedDetails = null }
            searchOpen -> searchOpen = false
            selectedTab != "Home" -> selectedTab = "Home"
        }
    }

    val guardBadgeText = if (guardRem > 0) "GUARD ${NovaFlixStudyGuard.formatMmSs(guardRem)}" else null

    Box(modifier = Modifier.fillMaxSize()) {
        CinejoyAmbientBackground()
        val filteredRows = remember(rows, selectedTab) {
            when (selectedTab) {
                "Movies" -> rows.mapNotNull { row ->
                    val low = row.title.lowercase()
                    val isMovieRow = listOf("movie", "film", "bollywood", "hollywood", "hindi", "dual audio").any { it in low }
                    val items = row.items.filter {
                        it.type == TvType.Movie || it.type == TvType.AnimeMovie || it.type == TvType.Documentary || (it.type == null && isMovieRow)
                    }
                    if (items.isNotEmpty()) row.copy(items = items) else null
                }
                "Series" -> rows.mapNotNull { row ->
                    val low = row.title.lowercase()
                    val isSeriesRow = listOf("series", "tv", "show", "drama", "season", "episode").any { it in low }
                    val items = row.items.filter {
                        it.type == TvType.TvSeries || it.type == TvType.AsianDrama || it.type == TvType.Anime || it.type == TvType.Cartoon || (it.type == null && isSeriesRow)
                    }
                    if (items.isNotEmpty()) row.copy(items = items) else null
                }
                "Asian Dramas" -> rows.filter { it.isAsianRow || it.sourceName == "KissKH" }
                    .ifEmpty { rows.filter { row -> row.items.any { it.type == TvType.AsianDrama || it.type == TvType.Anime } } }
                else -> rows
            }
        }

        if (selectedTab == "My List") {
            Column(modifier = Modifier.fillMaxSize().padding(top = 86.dp)) {
                Text(
                    text = "My List", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp),
                )
                if (myList.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(text = "Your list is empty. Tap + My List on any movie or series to save it here.", color = NfColors.TextSecondary, fontSize = 14.sp)
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 148.dp),
                        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 40.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(myList, key = { "${it.apiName}|${it.url}" }) { item ->
                            NovaPosterCard(item = item, onClick = { openDetails(item) })
                        }
                    }
                }
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize().navigationBarsPadding(), contentPadding = PaddingValues(bottom = 48.dp)) {
                if (selectedTab == "Home" && heroes.isNotEmpty()) {
                    item(key = "hero_billboard") {
                        val curHero = heroes.getOrNull(heroIndex)
                        val isSaved = curHero != null && myList.any { it.url == curHero.url && it.apiName == curHero.apiName }
                        NovaHeroBillboard(
                            heroes = heroes, heroIndex = heroIndex, inMyList = isSaved,
                            onSelectHeroIndex = { heroIndex = it },
                            onPlay = { openDetails(it, autoPlay = true) },
                            onToggleMyList = { myList = NovaFlixRepository.toggleMyList(context, it) },
                            onMoreInfo = { openDetails(it, autoPlay = false) },
                        )
                    }
                } else {
                    item(key = "top_spacer") { Spacer(Modifier.height(88.dp)) }
                }

                if (selectedTab == "Home" && continueList.isNotEmpty()) {
                    item(key = "continue_watching") {
                        NovaContinueWatchingRow(
                            items = continueList,
                            onItemClick = { openDetails(it) },
                            onRemoveItem = { item -> continueList = NovaFlixRepository.removeContinueWatching(context, item) },
                            onClearAll = { continueList = NovaFlixRepository.clearContinueWatching(context) }
                        )
                    }
                }
                if (selectedTab == "Home" && myList.isNotEmpty()) {
                    item(key = "my_list_row") { NovaMediaRow(title = "My List", items = myList, onItemClick = { openDetails(it) }) }
                }

                if (isLoadingHome && filteredRows.isEmpty()) {
                    item(key = "loading_state") {
                        Box(modifier = Modifier.fillMaxWidth().height(340.dp), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = NfColors.Crimson, strokeWidth = 3.dp)
                                Spacer(Modifier.height(16.dp))
                                Text(text = statusText, color = NfColors.TextSecondary, fontSize = 14.sp)
                            }
                        }
                    }
                } else if (filteredRows.isEmpty()) {
                    item(key = "empty_state") {
                        Box(modifier = Modifier.fillMaxWidth().height(300.dp), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(text = statusText, color = NfColors.TextSecondary, fontSize = 14.sp)
                                Spacer(Modifier.height(14.dp))
                                Box(
                                    modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(NfColors.Crimson)
                                        .clickable { triggerHomeLoad() }.padding(horizontal = 20.dp, vertical = 10.dp)
                                ) { Text("Retry", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
                            }
                        }
                    }
                } else {
                    items(filteredRows, key = { "${it.sourceName}|${it.title}" }) { row ->
                        NovaMediaRow(title = row.title, items = row.items, onItemClick = { openDetails(it) })
                    }
                }
            }
        }

        CinejoyFloatingTopBar(
            selectedTab = selectedTab, tabs = tabs, guardText = guardBadgeText,
            onSelectTab = { selectedTab = it }, onOpenSearch = { searchOpen = true }, onRefresh = { triggerHomeLoad() },
            onOpenStudyGuard = { activity?.let { NovaFlixStudyGuard.showDailyLimitPicker(it, mandatory = false) } },
        )

        if (searchOpen) {
            CinejoySearchOverlay(trendingItems = rows.flatMap { it.items }.distinctBy { it.url }.take(24), onClose = { searchOpen = false }, onSelectItem = { item -> openDetails(item) })
        }

        if (activeDetailsItem != null) {
            val curItem = activeDetailsItem!!
            val isSaved = myList.any { it.url == curItem.url && it.apiName == curItem.apiName }
            NovaFlixDetailsOverlay(
                item = curItem, details = loadedDetails, isLoading = isLoadingDetails, inMyList = isSaved,
                selectedSeason = selectedSeason, onSelectSeason = { selectedSeason = it },
                onClose = { activeDetailsItem = null; loadedDetails = null },
                onToggleMyList = { myList = NovaFlixRepository.toggleMyList(context, curItem) },
                onPlayEpisode = { det, ep -> playEpisode(det, ep) },
                onOpenRecommendation = { rec -> openDetails(rec) },
            )
        }
    }
}

@Composable
private fun NovaFlixSearchOverlay(onClose: () -> Unit, onSelectItem: (NovaMediaItem) -> Unit) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<NovaMediaItem>>(emptyList()) }
    var hasSearched by remember { mutableStateOf(false) }

    fun runSearch(q: String) {
        val clean = q.trim()
        if (clean.length < 2) return
        isSearching = true
        hasSearched = true
        scope.launch {
            results = NovaFlixRepository.searchAll(clean)
            isSearching = false
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(NfColors.Bg).statusBarsPadding().navigationBarsPadding()) {
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(40.dp).clip(CircleShape).background(NfColors.Surface).clickable { onClose() },
                contentAlignment = Alignment.Center,
            ) { NfBackIcon(color = Color.White, size = 20.dp) }
            Spacer(Modifier.width(12.dp))
            Row(
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(NfColors.Surface)
                    .border(1.dp, Color(0x30FFFFFF), RoundedCornerShape(10.dp)).padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NfSearchIcon(color = NfColors.TextMuted, size = 18.dp)
                Spacer(Modifier.width(10.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) Text("Search movies, series, K-dramas, C-dramas...", color = NfColors.TextMuted, fontSize = 15.sp)
                    BasicTextField(
                        value = query, onValueChange = { query = it }, singleLine = true,
                        textStyle = TextStyle(color = Color.White, fontSize = 15.sp), cursorBrush = SolidColor(NfColors.Crimson),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { runSearch(query) }),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (query.isNotEmpty()) {
                    Box(
                        modifier = Modifier.size(26.dp).clip(CircleShape).clickable { query = ""; results = emptyList(); hasSearched = false },
                        contentAlignment = Alignment.Center,
                    ) { NfCloseIcon(color = NfColors.TextSecondary, size = 14.dp) }
                }
            }
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(NfColors.Crimson)
                    .clickable { runSearch(query) }.padding(horizontal = 18.dp, vertical = 11.dp),
            ) { Text("Search", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold) }
        }

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf("Thriller", "Korean", "Chinese", "Marvel", "Action", "Sci-Fi", "Hindi", "Anime").forEach { chip ->
                Box(
                    modifier = Modifier.clip(RoundedCornerShape(18.dp)).background(NfColors.Elevated)
                        .clickable { query = chip; runSearch(chip) }.padding(horizontal = 14.dp, vertical = 7.dp)
                ) { Text(chip, color = Color(0xFFDADAE4), fontSize = 12.5.sp, fontWeight = FontWeight.Medium) }
            }
        }
        Spacer(Modifier.height(10.dp))

        when {
            isSearching -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = NfColors.Crimson, strokeWidth = 3.dp)
                    Spacer(Modifier.height(12.dp))
                    Text("Searching across NovaFlix catalog...", color = NfColors.TextSecondary, fontSize = 14.sp)
                }
            }
            hasSearched && results.isEmpty() -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No results found for \"$query\".", color = NfColors.TextSecondary, fontSize = 15.sp)
            }
            else -> LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 146.dp),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 36.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(results, key = { "${it.apiName}|${it.url}" }) { item ->
                    NovaPosterCard(item = item, onClick = { onSelectItem(item) })
                }
            }
        }
    }
}

@Composable
private fun NovaFlixDetailsOverlay(
    item: NovaMediaItem, details: NovaDetails?, isLoading: Boolean, inMyList: Boolean,
    selectedSeason: Int, onSelectSeason: (Int) -> Unit, onClose: () -> Unit,
    onToggleMyList: () -> Unit, onPlayEpisode: (NovaDetails, NovaEpisodeItem) -> Unit, onOpenRecommendation: (NovaMediaItem) -> Unit,
) {
    val seasons = remember(details) { details?.episodes?.map { it.season }?.distinct()?.sorted() ?: emptyList() }
    val seasonEpisodes = remember(details, selectedSeason) { details?.episodes?.filter { it.season == selectedSeason } ?: emptyList() }

    Box(modifier = Modifier.fillMaxSize().background(NfColors.Bg).navigationBarsPadding()) {
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 48.dp)) {
            item(key = "details_hero") {
                Box(modifier = Modifier.fillMaxWidth().height(340.dp).background(NfColors.Surface)) {
                    val heroImg = details?.backdropUrl ?: item.posterUrl
                    if (!heroImg.isNullOrBlank()) {
                        AsyncImage(model = heroImg, contentDescription = item.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    }
                    Box(
                        modifier = Modifier.fillMaxSize().background(
                            Brush.verticalGradient(0.0f to Color(0x880A0A0D), 0.45f to Color(0x550A0A0D), 0.85f to Color(0xDD0A0A0D), 1.0f to NfColors.Bg)
                        )
                    )
                    Column(modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(horizontal = 28.dp, vertical = 20.dp)) {
                        Text(text = details?.title ?: item.name, color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            details?.year?.let { Text("$it", color = NfColors.TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
                            details?.ratingText?.let { Text("IMDb $it", color = Color(0xFFFACC15), fontSize = 13.sp, fontWeight = FontWeight.Bold) }
                            details?.durationMin?.takeIf { it > 0 }?.let { Text("${it}m", color = NfColors.TextSecondary, fontSize = 13.sp) }
                            details?.contentRating?.let {
                                Box(modifier = Modifier.clip(RoundedCornerShape(4.dp)).border(1.dp, Color(0x55FFFFFF), RoundedCornerShape(4.dp)).padding(horizontal = 6.dp, vertical = 2.dp)) {
                                    Text(it, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Text(text = NovaFlixRepository.cleanSourceLabel(item.apiName), color = NfColors.Crimson, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (isLoading) {
                item(key = "details_loading") {
                    Box(modifier = Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = NfColors.Crimson, strokeWidth = 3.dp)
                    }
                }
            } else if (details != null) {
                item(key = "details_actions") {
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            val firstEp = seasonEpisodes.firstOrNull() ?: details.episodes.firstOrNull()
                            if (firstEp != null) {
                                Row(
                                    modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(Color.White)
                                        .clickable { onPlayEpisode(details, firstEp) }.padding(horizontal = 26.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    NfPlayIcon(color = Color.Black, size = 16.dp)
                                    Spacer(Modifier.width(8.dp))
                                    Text(text = if (details.isSeries) "Play S${firstEp.season}:E${firstEp.episode}" else "Play Movie", color = Color.Black, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Row(
                                modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(NfColors.Elevated)
                                    .border(1.dp, NfColors.Border, RoundedCornerShape(6.dp))
                                    .clickable { onToggleMyList() }.padding(horizontal = 18.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (inMyList) NfCheckIcon(color = Color.White, size = 16.dp) else NfPlusIcon(color = Color.White, size = 16.dp)
                                Spacer(Modifier.width(7.dp))
                                Text(text = if (inMyList) "In My List" else "My List", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        if (!details.plot.isNullOrBlank()) {
                            Spacer(Modifier.height(16.dp))
                            Text(text = details.plot, color = Color(0xFFD8D8E2), fontSize = 14.5.sp, lineHeight = 22.sp)
                        }
                        if (details.tags.isNotEmpty()) {
                            Spacer(Modifier.height(14.dp))
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                details.tags.forEach { tag ->
                                    Box(
                                        modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(NfColors.Surface)
                                            .border(0.75.dp, NfColors.Border, RoundedCornerShape(16.dp)).padding(horizontal = 12.dp, vertical = 5.dp)
                                    ) { Text(tag, color = NfColors.TextSecondary, fontSize = 12.sp) }
                                }
                            }
                        }
                    }
                }

                if (details.isSeries && details.episodes.isNotEmpty()) {
                    item(key = "season_bar") {
                        Column(modifier = Modifier.fillMaxWidth().padding(start = 28.dp, end = 28.dp, top = 24.dp, bottom = 10.dp)) {
                            Text(text = "Episodes", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            if (seasons.size > 1) {
                                Spacer(Modifier.height(10.dp))
                                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    seasons.forEach { sNum ->
                                        val active = sNum == selectedSeason
                                        Box(
                                            modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(if (active) NfColors.Crimson else NfColors.Elevated)
                                                .clickable { onSelectSeason(sNum) }.padding(horizontal = 14.dp, vertical = 8.dp)
                                        ) { Text("Season $sNum", color = Color.White, fontSize = 13.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium) }
                                    }
                                }
                            }
                        }
                    }

                    items(seasonEpisodes, key = { "${it.season}_${it.episode}_${it.index}" }) { ep ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 6.dp)
                                .clip(RoundedCornerShape(10.dp)).background(NfColors.Surface)
                                .border(0.75.dp, NfColors.Border, RoundedCornerShape(10.dp))
                                .clickable { onPlayEpisode(details, ep) }.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier.width(136.dp).height(78.dp).clip(RoundedCornerShape(6.dp)).background(NfColors.Elevated),
                                contentAlignment = Alignment.Center,
                            ) {
                                val thumb = ep.posterUrl ?: details.backdropUrl
                                if (!thumb.isNullOrBlank()) {
                                    AsyncImage(model = thumb, contentDescription = ep.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                }
                                Box(
                                    modifier = Modifier.size(34.dp).clip(CircleShape).background(Color(0xBB0A0A0D)).border(1.5.dp, Color.White, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) { NfPlayIcon(color = Color.White, size = 14.dp) }
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${ep.episode}. ${ep.name}", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                ep.runTime?.takeIf { it > 0 }?.let { Spacer(Modifier.height(2.dp)); Text("${it}m", color = NfColors.TextMuted, fontSize = 12.sp) }
                                if (!ep.description.isNullOrBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(ep.description, color = NfColors.TextSecondary, fontSize = 12.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }

                if (details.recommendations.isNotEmpty()) {
                    item(key = "more_like_this") { NovaMediaRow(title = "More Like This", items = details.recommendations, onItemClick = { onOpenRecommendation(it) }) }
                }
            }
        }

        Box(
            modifier = Modifier.statusBarsPadding().padding(start = 20.dp, top = 14.dp).size(42.dp)
                .clip(CircleShape).background(Color(0xAA0A0A0D)).border(1.dp, Color(0x33FFFFFF), CircleShape).clickable { onClose() },
            contentAlignment = Alignment.Center,
        ) { NfBackIcon(color = Color.White, size = 20.dp) }
    }
}
