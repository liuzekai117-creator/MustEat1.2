package mo.musteat.data

import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class FeedRankingTest {
    private fun post(id: String, time: Int, likes: Int, replies: Int = 0) =
        obj(
            "id" to id,
            "created" to time,
            "likes" to likes,
            "comments" to JSONArray().apply { repeat(replies) { put(obj("uid" to "reader")) } },
        )

    @Test
    fun bothOrdersHoldWhileReactionsAndCommentsStayLive() {
        val first = post("a", 2, 1)
        val second = post("b", 1, 0)
        val snapshot = FeedRanking.capture(listOf(first, second))
        val updates = listOf(first, post("b", 1, 1, 1), post("c", 3, 0)).associateBy { it.s("id") }

        fun ids(order: FeedRanking, hot: Boolean) = order.visible(hot, updates).map { it.s("id") }
        assertEquals(listOf("a", "b"), ids(snapshot, false))
        assertEquals(listOf("a", "b"), ids(snapshot, true))
        assertEquals(1, snapshot.visible(true, updates).last().optInt("likes"))
        assertEquals(1, snapshot.visible(true, updates).last().rows("comments").size)

        val refreshed = FeedRanking.capture(updates.values.toList())
        assertEquals(listOf("c", "a", "b"), ids(refreshed, false))
        assertEquals(listOf("b", "a", "c"), ids(refreshed, true))
    }
    @Test
    fun uniqueReadersAndAgeAffectOnlyNewSnapshots() {
        val now = 8640000
        val old = post("old", now - 14 * 86400, 8)
        val recent = post("recent", now, 1).put("uid", "owner")
        val ranking = FeedRanking.capture(listOf(old), now.toLong())
        recent.put("comments", JSONArray(listOf("owner","owner","reader","reader").map { obj("uid" to it) }))
        val map = listOf(old, recent).associateBy { it.s("id") }
        assertEquals(true, ranking.hasNew(map.keys))
        assertEquals(listOf("recent","old"), FeedRanking.capture(map.values.toList(), now.toLong()).visible(true,map).map { it.s("id") })
        recent.put("likes", 0)
        assertEquals("old", FeedRanking.capture(map.values.toList(),now.toLong()).visible(true,map).first().s("id"))
    }

    @Test
    fun budgetUsesMenuFirstAndFeedbackUsesBoundReviewsOnly() {
        val menu = listOf(obj("id" to "a","price" to 42), obj("id" to "b"), obj("id" to "c"))
        val rows = listOf(obj("dish" to "a","tag" to "一般","paidPrice" to 35),
            obj("dish" to "b","tag" to "避雷","paidPrice" to 40), obj("dish" to "b","tag" to "避雷"),
            obj("shop" to "x","tag" to "推薦"))
        val stats = DishFeedback.collect(rows)
        assertEquals("已有 1 篇食評", stats.getValue("a").summary)
        assertEquals(listOf("b"), eligibleDishes(menu,stats,40,false).map { it.s("id") })
        assertEquals(emptyList<String>(), eligibleDishes(menu,stats,40,true).map { it.s("id") })
        assertEquals(3, eligibleDishes(menu,stats,0,false).size)
        assertEquals(true,dishSearchKey("金牌雞腿飯").contains(dishSearchKey(" 鸡腿饭 ")))
    }
}
