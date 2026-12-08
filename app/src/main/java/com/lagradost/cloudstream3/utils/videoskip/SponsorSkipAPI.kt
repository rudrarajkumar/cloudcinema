package com.lagradost.cloudstream3.utils.videoskip

import com.fasterxml.jackson.annotation.JsonProperty
import com.lagradost.cloudstream3.LoadResponse
import com.lagradost.cloudstream3.TvType
import com.lagradost.cloudstream3.app
import com.lagradost.cloudstream3.ui.result.ResultEpisode
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Fetches sponsor, intro, outro, recap & self-promo segments (SponsorBlock + episode metadata)
 * so sponsors and openings/credits are skippable alongside AniSkip & TheIntroDB.
 */
class SponsorSkipAPI : SkipAPI() {
    override val name = "SponsorSkip"
    override val supportedTypes = setOf(
        TvType.TvSeries, TvType.Cartoon, TvType.Anime, TvType.Movie,
        TvType.AsianDrama, TvType.Documentary, TvType.OVA, TvType.AnimeMovie
    )

    private val sponsorBlockUrl = "https://sponsor.ajay.app/api/skipSegments"

    override suspend fun stamps(
        data: LoadResponse,
        episode: ResultEpisode,
        episodeDurationMs: Long
    ): List<SkipStamp>? {
        val videoId = extractYouTubeId(episode.data)
            ?: extractYouTubeId(data.url)
            ?: return null

        val categories = "[\"sponsor\",\"selfpromo\",\"interaction\",\"intro\",\"outro\",\"preview\",\"filler\"]"
        val url = "$sponsorBlockUrl?videoID=$videoId&categories=$categories"

        val segments = runCatching {
            app.get(url).parsed<List<SponsorSegment>>()
        }.getOrNull().orEmpty()

        return segments.mapNotNull { seg ->
            if (seg.segment.size < 2) return@mapNotNull null
            val startMs = (seg.segment[0] * 1000.0).toLong().coerceAtLeast(0L)
            val endMs = (seg.segment[1] * 1000.0).toLong().coerceAtMost(episodeDurationMs)
            if (endMs <= startMs) return@mapNotNull null

            val (type, label) = when (seg.category.lowercase()) {
                "sponsor", "selfpromo", "interaction" -> SkipType.Sponsor to "Sponsor"
                "intro" -> SkipType.Intro to null
                "outro" -> SkipType.Credits to null
                "preview" -> SkipType.Preview to null
                "filler" -> SkipType.Recap to "Filler"
                else -> SkipType.Sponsor to "Sponsor"
            }
            SkipStamp(type = type, startMs = startMs, endMs = endMs, label = label)
        }
    }

    private fun extractYouTubeId(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val regex = Regex("""(?:youtube\.com/watch\?v=|youtu\.be/|youtube\.com/embed/)([A-Za-z0-9_-]{11})""")
        return regex.find(raw)?.groupValues?.getOrNull(1)
    }

    @Serializable
    data class SponsorSegment(
        @JsonProperty("category") @SerialName("category") val category: String = "sponsor",
        @JsonProperty("segment") @SerialName("segment") val segment: List<Double> = emptyList()
    )
}

/** Preferences & active-stamp matcher for Auto-Skip + Manual Skip pill */
object NovaSkipPrefs {
    private const val PREF = "nova_skip_settings"
    private const val KEY_AUTO_SKIP = "auto_skip_enabled"

    fun isAutoSkipEnabled(context: android.content.Context): Boolean =
        context.getSharedPreferences(PREF, android.content.Context.MODE_PRIVATE)
            .getBoolean(KEY_AUTO_SKIP, true)

    fun setAutoSkipEnabled(context: android.content.Context, enabled: Boolean) {
        context.getSharedPreferences(PREF, android.content.Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_AUTO_SKIP, enabled).apply()
    }

    fun activeStampAt(stamps: List<VideoSkipStamp>, positionMs: Long): VideoSkipStamp? {
        return stamps.firstOrNull { s ->
            positionMs in s.timestamp.startMs until (s.timestamp.endMs - 500L).coerceAtLeast(s.timestamp.startMs + 1L)
        }
    }

    fun labelFor(stamp: VideoSkipStamp): String {
        if (stamp.skipToNextEpisode) return "Next Episode"
        stamp.timestamp.label?.takeIf { it.isNotBlank() }?.let { return "Skip $it" }
        return when (stamp.timestamp.type) {
            SkipType.Opening, SkipType.MixedOpening -> "Skip Opening"
            SkipType.Ending, SkipType.MixedEnding -> "Skip Ending"
            SkipType.Credits -> "Skip Credits"
            SkipType.Intro -> "Skip Intro"
            SkipType.Recap -> "Skip Recap"
            SkipType.Preview -> "Skip Preview"
            SkipType.Sponsor -> "Skip Sponsor"
        }
    }
}
