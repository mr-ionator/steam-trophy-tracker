package io.github.mrionator.trophytracker.core.youtube

import java.text.Normalizer
import java.time.Duration
import java.time.Instant
import kotlin.math.log10

/**
 * Picks the most useful guide video for one achievement out of a handful of search results.
 *
 * YouTube's relevance order is a good start but often ranks a whole-game playthrough or a review
 * above a short, specific guide. The score combines:
 * - how closely the title names the achievement (the strongest signal) and the game,
 * - guide words in the title ("guide", "achievement", "trophy", "how to", "location", ...),
 * - YouTube's own relevance position,
 * - popularity (log of views) and like ratio as quality proxies,
 * - a penalty for very long videos (full playthroughs) and for trailers, reviews and reactions,
 * - a small bonus for videos from the last three years, since games get patched.
 * Videos that mention neither the achievement nor the game are dropped.
 */
class WalkthroughRanker(private val now: () -> Instant = Instant::now) {

    data class Scored(val candidate: VideoCandidate, val score: Double)

    fun rank(gameName: String, achievementName: String, candidates: List<VideoCandidate>): List<Scored> {
        val achTokens = tokens(achievementName)
        val gameTokens = tokens(gameName)
        val achPhrase = normalize(achievementName)
        val total = candidates.size.coerceAtLeast(1)

        return candidates.mapNotNull { c ->
            val title = normalize(c.title)
            val titleTokens = tokens(c.title)
            val text = titleTokens + tokens(c.description)

            val achMatch = coverage(achTokens, titleTokens)
            val phraseMatch = achPhrase.length >= 3 && " $achPhrase " in " $title "
            val gameMatch = coverage(gameTokens, text)
            if (achMatch == 0.0 && !phraseMatch && gameMatch == 0.0) return@mapNotNull null

            var score = 0.0
            score += achMatch * 4.0
            if (phraseMatch) score += 2.0
            score += gameMatch * 2.0
            if (GUIDE_WORDS.any { " $it " in " $title " }) score += 1.0
            if (NEGATIVE_WORDS.any { " $it " in " $title " }) score -= 1.5
            score += (total - c.searchRank).toDouble() / total * 1.5
            c.viewCount?.let { score += log10(it.toDouble() + 1) * 0.5 }
            val views = c.viewCount ?: 0
            val likes = c.likeCount
            if (likes != null && views > 100 && likes.toDouble() / views >= 0.02) score += 0.5
            c.durationSeconds?.let { d ->
                when {
                    d > 90 * 60 -> score -= 2.5
                    d > 45 * 60 -> score -= 0.75
                }
            }
            c.publishedAt?.let { runCatching { Instant.parse(it) }.getOrNull() }?.let { published ->
                if (Duration.between(published, now()).toDays() < 3 * 365) score += 0.3
            }
            Scored(c, score)
        }.sortedByDescending { it.score }
    }

    fun best(gameName: String, achievementName: String, candidates: List<VideoCandidate>): VideoCandidate? =
        rank(gameName, achievementName, candidates).firstOrNull()?.candidate

    companion object {
        private val GUIDE_WORDS = listOf(
            "guide", "walkthrough", "achievement", "achievements", "trophy", "trophies", "how to",
            "location", "locations", "tutorial", "unlock", "easy", "all",
        )
        private val NEGATIVE_WORDS = listOf("trailer", "review", "reaction", "reacts", "livestream", "stream")
        private val STOP_WORDS = setOf("the", "a", "an", "of", "and", "to", "in", "on", "for", "is", "it")

        /** Builds the search query. Quotes around the achievement name keep results specific. */
        fun query(gameName: String, achievementName: String) =
            "$gameName \"$achievementName\" achievement guide"

        internal fun normalize(text: String): String =
            Normalizer.normalize(text, Normalizer.Form.NFD)
                .replace(Regex("\\p{M}+"), "")
                .lowercase()
                .replace(Regex("[^a-z0-9]+"), " ")
                .trim()

        internal fun tokens(text: String): Set<String> =
            normalize(text).split(' ').filter { it.length >= 2 && it !in STOP_WORDS }.toSet()

        private fun coverage(wanted: Set<String>, have: Set<String>): Double =
            if (wanted.isEmpty()) 0.0 else wanted.count { it in have }.toDouble() / wanted.size
    }
}
