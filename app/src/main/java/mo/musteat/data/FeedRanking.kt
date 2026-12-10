package mo.musteat.data

import org.json.JSONObject

/** IDs capture the order at refresh time. Each card still reads its current post and reactions. */
internal class FeedRanking
private constructor(private val newest: List<String>, private val hottest: List<String>) {
    private val captured = newest.toSet()
    fun hasNew(ids: Set<String>) = ids.any { it !in captured }

    fun visible(byHeat: Boolean, current: Map<String, JSONObject>): List<JSONObject> =
        (if (byHeat) hottest else newest).mapNotNull(current::get)

    companion object {
        fun capture(posts: List<JSONObject>, now: Long = System.currentTimeMillis() / 1000): FeedRanking {
            val recentFirst =
                compareByDescending<JSONObject> { it.optLong("created") }.thenBy { it.s("id") }
            val heatFirst =
                compareByDescending<JSONObject> {
                        val author = it.s("uid")
                        val others = it.rows("comments").map { c -> c.s("uid") }
                            .filter { uid -> uid.isNotBlank() && uid != author }.distinct().size
                        val ageDays = (now - it.optLong("created")).coerceAtLeast(0) / 86400.0
                        (it.optInt("likes") + 2 * others) / (1.0 + ageDays / 7.0)
                    }
                    .then(recentFirst)
            return FeedRanking(
                posts.sortedWith(recentFirst).map { it.s("id") },
                posts.sortedWith(heatFirst).map { it.s("id") },
            )
        }
    }
}
