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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class CommentOwnershipTest {
    @Test
    fun legacyCommentsRemainPublicAndUnclaimed() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val prefs = ctx.getSharedPreferences("must", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        val store = Store(ctx)
        val db = store.initial()
        val post = db.rows("posts").first()
        val old = obj("id" to "legacy", "author" to "以前的暱稱", "body" to "之前寫的留言")
        val other = obj("id" to "other", "uid" to "someone-else", "author" to "同學", "body" to "另一則留言")
        post.put("comments", JSONArray(listOf(old, other)))
        prefs.edit().putString("demoData", db.toString()).commit()
        val target = obj("post" to post.s("id"), "id" to old.s("id"))
        assertFalse(store.ownsComment(old))
        assertTrue(runCatching { store.mutate("/delete-comment", target) }.isFailure)
        store.login("one@example.org", "password123", "同學", true)
        assertFalse(store.ownsComment(old))
        assertFalse(store.ownsComment(other))
        assertTrue(runCatching {
            store.mutate("/delete-comment", obj("post" to post.s("id"), "id" to other.s("id")))
        }.isFailure)
        assertTrue(runCatching { store.mutate("/delete-comment", target) }.isFailure)
        val savedComments = Store(ctx).initial().rows("posts").first().rows("comments")
        assertEquals(listOf("legacy", "other"), savedComments.map { it.s("id") })
    }
}
