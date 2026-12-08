package com.lagradost.cloudstream3.ui.novaflix

import android.content.Context
import android.os.Bundle
import com.lagradost.cloudstream3.APIHolder
import com.lagradost.cloudstream3.AnimeLoadResponse
import com.lagradost.cloudstream3.Episode
import com.lagradost.cloudstream3.LoadResponse
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.MainPageRequest
import com.lagradost.cloudstream3.MovieLoadResponse
import com.lagradost.cloudstream3.SearchResponse
import com.lagradost.cloudstream3.TvSeriesLoadResponse
import com.lagradost.cloudstream3.TvType
import com.lagradost.cloudstream3.ui.player.GeneratorPlayer
import com.lagradost.cloudstream3.ui.player.RepoLinkGenerator
import com.lagradost.cloudstream3.ui.result.ResultEpisode
import com.lagradost.cloudstream3.ui.result.VideoWatchState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

object NovaFlixBridge {
    val isPlayerOpen = MutableStateFlow(false)
    val pluginsVersion = MutableStateFlow(0)
    @Volatile
    var launchPlayerCallback: ((Bundle) -> Unit)? = null
}

data class NovaMediaItem(
    val name: String,
    val url: String,
    val apiName: String,
    val posterUrl: String?,
    val type: TvType?,
    val ratingText: String? = null,
    val subtitleHint: String? = null,
)

data class NovaRow(
    val title: String,
    val sourceName: String,
    val items: List<NovaMediaItem>,
    val isAsianRow: Boolean = false,
)

data class NovaEpisodeItem(
    val index: Int,
    val season: Int,
    val episode: Int,
    val name: String,
    val data: String,
    val posterUrl: String?,
    val description: String?,
    val runTime: Int?,
    val airDate: Long?,
)

data class NovaDetails(
    val item: NovaMediaItem,
    val rawResponse: LoadResponse,
    val title: String,
    val backdropUrl: String?,
    val posterUrl: String?,
    val year: Int?,
    val plot: String?,
    val durationMin: Int?,
    val ratingText: String?,
    val contentRating: String?,
    val tags: List<String>,
    val isSeries: Boolean,
    val episodes: List<NovaEpisodeItem>,
    val recommendations: List<NovaMediaItem>,
)

object NovaFlixRepository {
    private const val PREFS_NAME = "novaflix_user_library_v1"
    private const val KEY_MY_LIST = "my_list_json"
    private const val KEY_CONTINUE = "continue_watching_json"

    fun activeApis(): List<MainAPI> {
        val fromAll = try {
            synchronized(APIHolder.allProviders) { APIHolder.allProviders.toList() }
        } catch (_: Throwable) {
            emptyList()
        }
        val base = if (fromAll.isNotEmpty()) fromAll else APIHolder.apis
        return base
            .filter { it.name.isNotBlank() }
            .distinctBy { it.name.lowercase(Locale.US) }
    }

    fun cleanSourceLabel(apiName: String): String {
        val low = apiName.lowercase(Locale.US)
        return when {
            "moviebox" in low -> "MovieBox"
            "kisskh" in low -> "KissKH"
            "hdhub" in low -> "HDHub4u"
            else -> apiName
        }
    }

    private fun toMediaItem(sr: SearchResponse): NovaMediaItem {
        val score100 = try { sr.score?.toInt(100) } catch (_: Throwable) { null }
        val rText = if (score100 != null && score100 > 0) String.format(Locale.US, "%.1f", score100 / 10.0) else null
        return NovaMediaItem(
            name = sr.name.trim(),
            url = sr.url,
            apiName = sr.apiName,
            posterUrl = sr.posterUrl,
            type = sr.type,
            ratingText = rText,
        )
    }

    suspend fun loadUnifiedHome(): Pair<List<NovaMediaItem>, List<NovaRow>> = withContext(Dispatchers.IO) {
        val apis = activeApis()
        if (apis.isEmpty()) return@withContext emptyList<NovaMediaItem>() to emptyList()

        val perApiRows: List<List<NovaRow>> = coroutineScope {
            apis.map { api ->
                async {
                    val out = mutableListOf<NovaRow>()
                    val pages = api.mainPage.take(4)
                    val srcLabel = cleanSourceLabel(api.name)
                    val isKiss = srcLabel == "KissKH"
                    for (mp in pages) {
                        val resp = withTimeoutOrNull(14_000L) {
                            runCatching {
                                api.getMainPage(1, MainPageRequest(mp.name, mp.data, mp.horizontalImages))
                            }.getOrNull()
                        } ?: continue
                        for (hpl in resp.items) {
                            val items = hpl.list
                                .filter { it.name.isNotBlank() && it.url.isNotBlank() }
                                .distinctBy { it.url }
                                .map { toMediaItem(it) }
                            if (items.isNotEmpty()) {
                                val rowTitle = hpl.name.ifBlank { mp.name }.ifBlank { "Featured" }.trim()
                                val lowTitle = rowTitle.lowercase(Locale.US)
                                val asianFlag = isKiss || listOf("korean", "chinese", "k-drama", "c-drama", "asian", "drama", "anime").any { it in lowTitle }
                                out.add(NovaRow(title = rowTitle, sourceName = srcLabel, items = items, isAsianRow = asianFlag))
                            }
                        }
                    }
                    out
                }
            }.awaitAll()
        }

        val mergedRows = mutableListOf<NovaRow>()
        val maxLen = perApiRows.maxOfOrNull { it.size } ?: 0
        for (i in 0 until maxLen) {
            for (list in perApiRows) {
                list.getOrNull(i)?.let { mergedRows.add(it) }
            }
        }

        val heroes = mutableListOf<NovaMediaItem>()
        for (row in mergedRows) {
            for (item in row.items) {
                if (!item.posterUrl.isNullOrBlank() && heroes.none { it.name.equals(item.name, ignoreCase = true) }) {
                    heroes.add(item)
                    break
                }
            }
            if (heroes.size >= 8) break
        }
        if (heroes.isEmpty()) {
            mergedRows.firstOrNull()?.items?.take(5)?.let { heroes.addAll(it) }
        }

        heroes to mergedRows
    }

    suspend fun searchAll(query: String): List<NovaMediaItem> = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.length < 2) return@withContext emptyList()
        val apis = activeApis()
        val lists = coroutineScope {
            apis.map { api ->
                async {
                    withTimeoutOrNull(14_000L) {
                        runCatching {
                            val paged = runCatching { api.search(q, 1)?.items }.getOrNull()
                            val raw = if (!paged.isNullOrEmpty()) paged else api.search(q).orEmpty()
                            raw.filter { it.name.isNotBlank() && it.url.isNotBlank() }.map { toMediaItem(it) }
                        }.getOrDefault(emptyList())
                    } ?: emptyList()
                }
            }.awaitAll()
        }
        val merged = mutableListOf<NovaMediaItem>()
        val maxLen = lists.maxOfOrNull { it.size } ?: 0
        for (i in 0 until maxLen) {
            for (lst in lists) {
                lst.getOrNull(i)?.let { item ->
                    if (merged.none { it.url == item.url && it.apiName == item.apiName }) merged.add(item)
                }
            }
        }
        merged
    }

    suspend fun loadDetails(item: NovaMediaItem): NovaDetails? = withContext(Dispatchers.IO) {
        val api = activeApis().firstOrNull { it.name.equals(item.apiName, ignoreCase = true) }
            ?: APIHolder.getApiFromNameNull(item.apiName)
            ?: return@withContext null
        val resp = withTimeoutOrNull(18_000L) {
            runCatching { api.load(item.url) }.getOrNull()
        } ?: return@withContext null

        val score100 = try { resp.score?.toInt(100) } catch (_: Throwable) { null }
        val rText = if (score100 != null && score100 > 0) String.format(Locale.US, "%.1f", score100 / 10.0) else item.ratingText

        val eps = mutableListOf<NovaEpisodeItem>()
        var isSeries = false

        when (resp) {
            is MovieLoadResponse -> {
                eps.add(
                    NovaEpisodeItem(
                        index = 0, season = 1, episode = 1, name = resp.name, data = resp.dataUrl,
                        posterUrl = resp.posterUrl ?: item.posterUrl, description = resp.plot,
                        runTime = resp.duration, airDate = null,
                    )
                )
            }
            is TvSeriesLoadResponse -> {
                isSeries = true
                val sorted = resp.episodes.sortedWith(compareBy<Episode>({ it.season ?: 1 }, { it.episode ?: 0 }))
                sorted.forEachIndexed { idx, ep ->
                    eps.add(
                        NovaEpisodeItem(
                            index = idx, season = ep.season ?: 1, episode = ep.episode ?: (idx + 1),
                            name = ep.name?.takeIf { it.isNotBlank() } ?: "Episode ${ep.episode ?: (idx + 1)}",
                            data = ep.data, posterUrl = ep.posterUrl ?: resp.posterUrl ?: item.posterUrl,
                            description = ep.description, runTime = ep.runTime, airDate = ep.date,
                        )
                    )
                }
            }
            is AnimeLoadResponse -> {
                isSeries = true
                val flat = resp.episodes.values.flatten().distinctBy { it.data }
                    .sortedWith(compareBy<Episode>({ it.season ?: 1 }, { it.episode ?: 0 }))
                flat.forEachIndexed { idx, ep ->
                    eps.add(
                        NovaEpisodeItem(
                            index = idx, season = ep.season ?: 1, episode = ep.episode ?: (idx + 1),
                            name = ep.name?.takeIf { it.isNotBlank() } ?: "Episode ${ep.episode ?: (idx + 1)}",
                            data = ep.data, posterUrl = ep.posterUrl ?: resp.posterUrl ?: item.posterUrl,
                            description = ep.description, runTime = ep.runTime, airDate = ep.date,
                        )
                    )
                }
            }
            else -> {
                eps.add(
                    NovaEpisodeItem(
                        index = 0, season = 1, episode = 1, name = resp.name, data = resp.url,
                        posterUrl = resp.posterUrl ?: item.posterUrl, description = resp.plot,
                        runTime = resp.duration, airDate = null,
                    )
                )
            }
        }

        NovaDetails(
            item = item, rawResponse = resp, title = resp.name.ifBlank { item.name },
            backdropUrl = resp.backgroundPosterUrl?.takeIf { it.isNotBlank() } ?: resp.posterUrl ?: item.posterUrl,
            posterUrl = resp.posterUrl ?: item.posterUrl, year = resp.year,
            plot = resp.plot?.trim()?.takeIf { it.isNotBlank() }, durationMin = resp.duration,
            ratingText = rText, contentRating = resp.contentRating?.takeIf { it.isNotBlank() },
            tags = resp.tags?.filter { it.isNotBlank() }?.take(6) ?: emptyList(),
            isSeries = isSeries, episodes = eps,
            recommendations = resp.recommendations?.filter { it.name.isNotBlank() && it.url.isNotBlank() }
                ?.take(12)?.map { toMediaItem(it) } ?: emptyList(),
        )
    }

    fun buildPlayerBundle(details: NovaDetails, episodeIndex: Int): Bundle {
        val resp = details.rawResponse
        val parentId = resp.url.hashCode()
        val resultEpisodes = details.episodes.mapIndexed { idx, ep ->
            ResultEpisode(
                headerName = details.title, name = ep.name, poster = ep.posterUrl ?: details.posterUrl,
                episode = ep.episode, seasonIndex = ep.season, season = ep.season, data = ep.data,
                apiName = resp.apiName.ifBlank { details.item.apiName }, id = (resp.url + "|" + ep.data).hashCode(),
                index = idx, position = 0L, duration = 0L, score = resp.score, description = ep.description,
                isFiller = false, tvType = resp.type, parentId = parentId,
                videoWatchState = VideoWatchState.None, totalEpisodeIndex = idx + 1,
                airDate = ep.airDate, runTime = ep.runTime, seasonData = null,
            )
        }
        val safeIdx = episodeIndex.coerceIn(0, (resultEpisodes.size - 1).coerceAtLeast(0))
        return GeneratorPlayer.newInstance(RepoLinkGenerator(resultEpisodes, resp), safeIdx)
    }

    fun loadSavedList(context: Context, continueWatching: Boolean = false): List<NovaMediaItem> {
        val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = sp.getString(if (continueWatching) KEY_CONTINUE else KEY_MY_LIST, "[]") ?: "[]"
        val out = mutableListOf<NovaMediaItem>()
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val typeStr = o.optString("type", "")
                val tvType = TvType.entries.firstOrNull { it.name == typeStr }
                out.add(
                    NovaMediaItem(
                        name = o.optString("name"), url = o.optString("url"), apiName = o.optString("apiName"),
                        posterUrl = o.optString("posterUrl").takeIf { it.isNotBlank() }, type = tvType,
                        ratingText = o.optString("ratingText").takeIf { it.isNotBlank() },
                        subtitleHint = o.optString("subtitleHint").takeIf { it.isNotBlank() },
                    )
                )
            }
        }
        return out
    }

    private fun saveList(context: Context, items: List<NovaMediaItem>, continueWatching: Boolean) {
        val arr = JSONArray()
        items.take(40).forEach { it ->
            arr.put(
                JSONObject().put("name", it.name).put("url", it.url).put("apiName", it.apiName)
                    .put("posterUrl", it.posterUrl ?: "").put("type", it.type?.name ?: "")
                    .put("ratingText", it.ratingText ?: "").put("subtitleHint", it.subtitleHint ?: "")
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(if (continueWatching) KEY_CONTINUE else KEY_MY_LIST, arr.toString()).apply()
    }

    fun toggleMyList(context: Context, item: NovaMediaItem): List<NovaMediaItem> {
        val cur = loadSavedList(context, continueWatching = false).toMutableList()
        val exists = cur.indexOfFirst { it.url == item.url && it.apiName == item.apiName }
        if (exists >= 0) cur.removeAt(exists) else cur.add(0, item)
        saveList(context, cur, continueWatching = false)
        return cur
    }

    fun recordContinueWatching(context: Context, item: NovaMediaItem, hint: String?): List<NovaMediaItem> {
        val cur = loadSavedList(context, continueWatching = true).toMutableList()
        cur.removeAll { it.url == item.url && it.apiName == item.apiName }
        cur.add(0, item.copy(subtitleHint = hint))
        saveList(context, cur, continueWatching = true)
        return cur
    }

    fun removeContinueWatching(context: Context, item: NovaMediaItem): List<NovaMediaItem> {
        val cur = loadSavedList(context, continueWatching = true)
            .filterNot { it.url == item.url && it.apiName == item.apiName }
        saveList(context, cur, continueWatching = true)
        return cur
    }

    fun clearContinueWatching(context: Context): List<NovaMediaItem> {
        saveList(context, emptyList(), continueWatching = true)
        return emptyList()
    }

}
