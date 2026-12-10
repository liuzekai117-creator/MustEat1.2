package mo.musteat.ui

import androidx.compose.runtime.*
import androidx.lifecycle.ViewModel
import mo.musteat.data.*
import org.json.JSONObject

internal class CampusModel(val store: Store) : ViewModel() {
    var state by mutableStateOf(store.initial())
        private set

    var ranking by mutableStateOf(initialRanking())
        private set

    // In shared mode the bundled catalogue has no posts until the first successful fetch.
    private fun initialRanking(): FeedRanking? =
        if (store.demo) FeedRanking.capture(state.rows("posts")) else null

    suspend fun sync(updateRanking: Boolean) {
        val next = store.state()
        if (updateRanking || ranking == null) ranking = FeedRanking.capture(next.rows("posts"))
        state = next
    }

    suspend fun delete(postId: String, commentId: String?) {
        if (commentId == null) store.mutate("/delete", obj("post" to postId))
        else store.mutate("/delete-comment", obj("post" to postId, "id" to commentId))

        // Apply the confirmed mutation even if the next shared-state fetch is delayed.
        val next = JSONObject(state.toString())
        val posts = next.getJSONArray("posts")
        val index = next.rows("posts").indexOfFirst { it.s("id") == postId }
        if (index < 0) return
        if (commentId == null) {
            posts.remove(index)
        } else {
            val post = posts.getJSONObject(index)
            val commentIndex = post.rows("comments").indexOfFirst { it.s("id") == commentId }
            if (commentIndex < 0) return
            post.getJSONArray("comments").remove(commentIndex)
        }
        state = next
    }

    fun resetSession() {
        state = store.initial()
        ranking = initialRanking()
    }

    fun configure(url: String) {
        val previous = store.endpoint
        store.configure(url)
        if (previous != store.endpoint) {
            resetSession()
        }
    }
}
