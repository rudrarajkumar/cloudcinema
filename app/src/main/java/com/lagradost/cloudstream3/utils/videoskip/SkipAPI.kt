package com.lagradost.cloudstream3.utils.videoskip

import androidx.annotation.StringRes
import com.lagradost.cloudstream3.LoadResponse
import com.lagradost.cloudstream3.R
import com.lagradost.cloudstream3.TvType
import com.lagradost.cloudstream3.mvvm.safeAsync
import com.lagradost.cloudstream3.ui.result.ResultEpisode
import com.lagradost.cloudstream3.utils.txt
import java.util.concurrent.ConcurrentHashMap


enum class SkipType(@StringRes val res: Int) {
    Opening(R.string.skip_type_op),
    Ending(R.string.skip_type_ed),
    Recap(R.string.skip_type_recap),
    MixedOpening(R.string.skip_type_mixed_op),
    MixedEnding(R.string.skip_type_mixed_ed),
    Credits(R.string.skip_type_credits),
    Intro(R.string.skip_type_intro),
    Preview(R.string.skip_type_preview),
    Sponsor(R.string.skip_type_sponsor),
}

data class SkipStamp(
    val type: SkipType,
    /** Start position in milliseconds of the skip, where it should start showing up */
    val startMs: Long,
    /** End position in milliseconds of the skip, where it will skip to */
    val endMs: Long,
    /** Custom visual label instead of using the type. Only use this for content not covered by SkipType */
    val label: String? = null,
)

data class VideoSkipStamp(
    val timestamp: SkipStamp,
    val skipToNextEpisode: Boolean,
    val source: String,
) {
    val uiText =
        if (skipToNextEpisode) txt(R.string.next_episode) else
            txt(
                R.string.skip_type_format,
                timestamp.label?.let { txt(it) } ?: txt(timestamp.type.res)
            )
}

abstract class SkipAPI {
    open val name: String = "NONE"

    /** On what types SkipAPI should trigger on */
    abstract val supportedTypes: Set<TvType>

    /** Get all video skip stamps of the associated episode */
    @Throws
    open suspend fun stamps(
        data: LoadResponse,
        episode: ResultEpisode,
        episodeDurationMs: Long,
    ): List<SkipStamp>? {
        throw NotImplementedError()
    }

    companion object {
        private val skipApis: List<SkipAPI> = listOf(AniSkip(), TheIntroDBSkip(), IntroDbSkip(), AnimeSkip(), SponsorSkipAPI())
        private val cachedStamps = ConcurrentHashMap<Int, List<VideoSkipStamp>>()

        /** Get all video timestamps from an episode */
        suspend fun videoStamps(
            data: LoadResponse,
            episode: ResultEpisode,
            episodeDurationMs: Long,
            hasNextEpisode: Boolean,
        ): List<VideoSkipStamp> {
            cachedStamps[episode.id]?.let { list ->
                return list
            }

            val collected = mutableListOf<VideoSkipStamp>()
            for (api in skipApis) {
                /** Unsupported type, so we do not waste a get call */
                if (!api.supportedTypes.contains(data.type)) {
                    continue
                }

                /** Find first non-empty stamps */
                val stamps = safeAsync { api.stamps(data, episode, episodeDurationMs) }
                if (stamps.isNullOrEmpty()) {
                    continue
                }

                stamps.forEach { stamp ->
                    val overlaps = collected.any { existing ->
                        existing.timestamp.type == stamp.type &&
                            kotlin.math.abs(existing.timestamp.startMs - stamp.startMs) < 5_000L
                    }
                    if (!overlaps) {
                        collected += VideoSkipStamp(
                            timestamp = stamp,
                            skipToNextEpisode = hasNextEpisode && episodeDurationMs - stamp.endMs < 20_000L,
                            source = api.name
                        )
                    }
                }
            }
            return collected.sortedBy { it.timestamp.startMs }.also { merged ->
                if (merged.isNotEmpty()) cachedStamps[episode.id] = merged
            }
        }
    }
}

