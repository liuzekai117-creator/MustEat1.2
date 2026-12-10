package mo.musteat.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.HttpURLConnection
import java.net.URL

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class DeliveryTest {
    @Test fun topDishUsesPositiveNetVotesAndStableMenuOrder() {
        val a = obj("id" to "a")
        val b = obj("id" to "b")
        val menu = listOf(a, b)
        val tied = DishFeedback(up = 3, down = 1)
        assertEquals(b, mostRecommended(menu, mapOf("a" to DishFeedback(up = 5, down = 4), "b" to tied)))
        assertEquals(a, mostRecommended(menu, mapOf("a" to tied, "b" to tied)))
        assertNull(mostRecommended(menu, mapOf("a" to DishFeedback(up = 2, down = 2), "b" to DishFeedback(down = 1))))
        assertNull(mostRecommended(emptyList(), emptyMap()))
    }

    @Test fun installAndUpgradePreserveLocalWork() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val prefs = ctx.getSharedPreferences("must", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        val store = Store(ctx)
        val catalog = store.initial()
        val feedback = DishFeedback.collect(catalog.rows("posts"))
        assertEquals("2 推 · 1 雷", feedback.getValue("d0").summary)
        assertTrue(eligibleDishes(catalog.rows("dishes"), feedback, 50, true).any { it.s("id") == "d0" })
        val old = catalog.rows("posts").first()
        val reply = obj("id" to "my-reply", "body" to "我寫的")
        old.put("body", "舊範例").put("likes", 1).put("liked", true).put("comments", JSONArray().put(reply).put(
            obj("id" to "sample_bbq_reply", "uid" to "sample_reader", "author" to "小岑 · 示範", "body" to "舊留言")))
        val user = obj("id" to "my-post", "uid" to "demo_user", "body" to "我的筆記")
        catalog.remove("demoRevision")
        catalog.put("posts", JSONArray(listOf(old, user)))
        prefs.edit().putString("demoData", catalog.toString()).commit()
        val updated = store.initial()
        assertEquals(updated.toString(), Store(ctx).initial().toString())
        val sample = updated.rows("posts").first { it.s("id") == old.s("id") }
        assertNotEquals("舊範例", sample.s("body"))
        val migrated = sample.rows("comments").single { it.s("id") == "sample_bbq_reply" }
        assertEquals("小岑", migrated.s("author"))
        assertEquals("醬汁是另外裝的嗎？我喜歡留一點蘸著吃。", migrated.s("body"))
        assertEquals(1, sample.optInt("likes"))
        assertFalse(sample.optBoolean("liked"))
        assertTrue(sample.rows("comments").any { it.s("id") == "my-reply" })
        assertEquals(1, updated.rows("posts").count { it.s("body") == "我的筆記" })
        store.configure("https://food.example.edu")
        assertTrue(store.initial().rows("posts").isEmpty())
        store.configure("")
        assertEquals(updated.toString(), store.initial().toString())
    }

    @Test fun checkCandidateAsGuestBeforeSwitching() = runBlocking {
        suspend fun probe(status: Int, body: String): String = checkService("https://food.example.edu/") { url ->
            assertEquals("/state", url.path)
            object : HttpURLConnection(url) {
                override fun connect() {}
                override fun usingProxy() = false
                override fun disconnect() {}
                override fun getResponseCode(): Int {
                    assertFalse(instanceFollowRedirects)
                    assertNull(getRequestProperty("Authorization"))
                    return status
                }
                override fun getInputStream() = body.byteInputStream()
            }
        }
        assertEquals("https://food.example.edu", probe(200, """{"shops":[],"dishes":[],"posts":[]}"""))
        assertTrue(runCatching { probe(200, """{"shops":[{}],"dishes":[],"posts":[]}""") }.isFailure)
        assertTrue(runCatching { probe(200, "<html>") }.isFailure)
        assertTrue(runCatching { probe(503, "") }.isFailure)
        listOf("http://food.example.edu", "https://food.example.edu/state", "https://user@food.example.edu").forEach {
            assertTrue(runCatching { serviceAddress(it) }.isFailure)
        }
    }
}
