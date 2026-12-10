package mo.musteat.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class DeviceAccountsTest {
    @Test fun identitiesSurviveRestartRenameAndPasswordChange() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val prefs = ctx.getSharedPreferences("must", Context.MODE_PRIVATE)
        prefs.edit().clear().putString("uid", "demo_user").commit()
        val store = Store(ctx)
        assertEquals("", store.uid)
        val email = "alpha@example.org"
        val pass = "original123"
        store.login(email, pass, "同名", true)
        val owner = store.uid
        store.mutate("/post", obj("id" to "note", "body" to "午飯"))
        store.mutate("/comment", obj("post" to "note", "id" to "reply", "body" to "謝謝"))
        fun post() = Store(ctx).initial().rows("posts").single { it.s("id") == "note" }
        store.logout()
        store.login("beta@example.org", pass, "同名", true)
        assertNotEquals(owner, store.uid)
        assertTrue(runCatching { store.mutate("/delete", obj("post" to "note")) }.isFailure)
        repeat(2) {
            store.mutate("/like", obj("post" to "note", "liked" to true))
            store.mutate("/bookmark", obj("post" to "note", "saved" to true))
        }
        assertTrue(post().getBoolean("saved"))
        store.logout()
        store.login(email, pass, "", false)
        assertEquals(owner, store.uid)
        assertFalse(post().getBoolean("liked"))
        assertFalse(post().getBoolean("saved"))
        assertEquals(1, post().getInt("likes"))
        val bytes = byteArrayOf(1,2,3)
        store.rename("頭像測試", bytes)
        val uri = android.net.Uri.parse(Store(ctx).avatar(store.initial(), owner))
        val avatarFile = java.io.File(requireNotNull(uri.path))
        assertArrayEquals(bytes, avatarFile.readBytes())
        store.rename("新暱稱")
        assertEquals(uri.toString(), store.avatar(store.initial(), owner))
        store.rename("新暱稱", byteArrayOf())
        assertEquals("", store.avatar(store.initial(), owner))
        assertFalse(avatarFile.exists())
        assertEquals("新暱稱", post().s("author"))
        assertEquals("新暱稱", post().rows("comments").single().s("author"))
        assertTrue(runCatching { store.changePassword("wrong-pass", "changed123") }.isFailure)
        store.changePassword(pass, "changed123")
        store.logout()
        assertTrue(runCatching { store.login(email, pass, "", false) }.isFailure)
        store.login(email, "changed123", "", false)
        assertEquals(owner, store.uid)
        store.logout()
        store.login("beta@example.org", pass, "", false)
        assertTrue(post().getBoolean("saved"))
        store.mutate("/bookmark", obj("post" to "note", "saved" to false))
        store.mutate("/like", obj("post" to "note", "liked" to false))
        assertFalse(post().getBoolean("saved"))
        assertEquals(0, post().getInt("likes"))
    }
}
