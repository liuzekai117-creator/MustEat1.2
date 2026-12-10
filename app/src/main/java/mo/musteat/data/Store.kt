package mo.musteat.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class Store(val ctx: Context) {
    private val prefs = ctx.getSharedPreferences("must", Context.MODE_PRIVATE)
    val endpoint
        get() = prefs.getString("endpoint", "").orEmpty()

    val demo
        get() = endpoint.isEmpty()

    val uid
        get() = prefs.getString("uid", "").orEmpty()

    val name
        get() = prefs.getString("name", "").orEmpty()

    private val accounts = DeviceAccounts(prefs)

    init {
        if (demo && uid == "demo_user") clearUser()
    }

    private val seed = ctx.assets.open("catalog.json").bufferedReader().use { it.readText() }

    private fun localData(): JSONObject {
        val bundled = JSONObject(seed)
        val saved = prefs.getString("demoData", null) ?: return bundled
        val db = JSONObject(saved)
        if (db.optInt("demoRevision") >= bundled.getInt("demoRevision")) return db
        val posts = db.getJSONArray("posts")
        val positions = db.rows("posts").mapIndexed { index, post -> post.s("id") to index }.toMap()
        for (sample in bundled.rows("posts")) {
            val position = positions[sample.s("id")]
            if (position == null) {
                posts.put(sample)
                continue
            }
            val prior = posts.getJSONObject(position)
            if (prior.s("uid").isNotEmpty()) continue
            prior.put("author", sample.s("author")).put("body", sample.s("body"))
            val bundledComments = sample.rows("comments").associateBy { it.s("id") }
            val existing = prior.rows("comments")
            for (comment in existing) {
                val update = bundledComments[comment.s("id")] ?: continue
                comment.put("author", update.s("author")).put("body", update.s("body"))
            }
            val ids = existing.map { it.s("id") }.toSet()
            prior.put("comments", JSONArray(existing + bundledComments.values.filter { it.s("id") !in ids }))
        }
        db.put("demoRevision", bundled.getInt("demoRevision"))
        prefs.edit().putString("demoData", db.toString()).apply()
        return db
    }

    fun initial(): JSONObject {
        if (!demo) return JSONObject(seed).put("posts", JSONArray())
        val data = localData()
        val names = mutableMapOf<String, String?>()
        fun resolveAuthor(row: JSONObject) {
            val id = row.s("uid")
            if (id.isNotEmpty()) names.getOrPut(id) { accounts.name(id) }?.let { row.put("author", it) }
        }
        for (post in data.rows("posts")) {
            resolveAuthor(post)
            post.rows("comments").forEach(::resolveAuthor)
            post.put("liked", post.optJSONObject("hearts")?.has(uid) == true)
            post.put("saved", post.optJSONObject("bookmarks")?.has(uid) == true)
        }
        return data
    }

    fun avatar(state: JSONObject, id: String): String {
        if (id.isBlank()) return ""
        if (demo) return accounts.avatar(id)
        val path = state.optJSONObject("avatars")?.optString(id).orEmpty()
        return if (path.startsWith("/avatar/")) endpoint + path else ""
    }

    // null keeps the current picture; an empty array restores the initials.
    suspend fun rename(value: String, avatar: ByteArray? = null) {
        val nick = value.trim()
        require(nick.length in 1..30) { "請輸入 1 至 30 字的暱稱" }
        if (demo) withContext(Dispatchers.IO) {
            val old = accounts.avatar(uid)
            val file = avatar?.takeIf { it.isNotEmpty() }?.let { java.io.File(ctx.filesDir, "avatar-" + uuid() + ".jpg") }
            try {
                if (file != null) file.writeBytes(requireNotNull(avatar))
                val picture = if (file == null) "" else Uri.fromFile(file).toString()
                accounts.edit(uid, name = nick, avatar = if (avatar == null) null else picture)
            } catch (e: Exception) {
                file?.delete()
                throw e
            }
            if (avatar != null && old.isNotEmpty()) {
                val previous = java.io.File(Uri.parse(old).path.orEmpty())
                if (previous.parentFile == ctx.filesDir && previous.name.startsWith("avatar-")) previous.delete()
            }
        } else {
            val data = obj("name" to nick)
            if (avatar != null) data.put("avatar", Base64.encodeToString(avatar, Base64.NO_WRAP))
            call(if (avatar == null) "/profile" else "/profile/edit", data)
        }
        prefs.edit().putString("name", nick).apply()
    }

    suspend fun changePassword(old: String, new: String) {
        if (demo) withContext(Dispatchers.IO) { accounts.edit(uid, oldPassword = old, newPassword = new) }
        else call("/password", obj("old" to old, "new" to new))
    }

    fun configure(url: String) {
        val value = serviceAddress(url)
        if (value != endpoint) {
            clearUser()
            prefs.edit().putString("endpoint", value).apply()
        }
    }

    private fun clearUser() {
        prefs.edit().remove("token").remove("uid").remove("name").apply()
    }

    suspend fun call(path: String, data: JSONObject? = null): JSONObject =
        withContext(Dispatchers.IO) {
            val connection = URL(endpoint + path).openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = 10000
                connection.readTimeout = 18000
                connection.instanceFollowRedirects = false
                val token = prefs.getString("token", "")
                if (!token.isNullOrEmpty())
                    connection.setRequestProperty("Authorization", "Bearer " + token)
                if (data != null) {
                    connection.requestMethod = "POST"
                    connection.doOutput = true
                    connection.setRequestProperty("Content-Type", "application/json")
                    connection.outputStream.use { it.write(data.toString().toByteArray()) }
                }
                val ok = connection.responseCode in 200..299
                val raw =
                    (if (ok) connection.inputStream else connection.errorStream)
                        ?.bufferedReader()
                        ?.use { it.readText() }
                        .orEmpty()
                if (!ok) {
                    if (connection.responseCode == 401) clearUser()
                    error(runCatching { JSONObject(raw).s("error") }.getOrDefault("服務連線失敗"))
                }
                JSONObject(raw)
            } finally {
                connection.disconnect()
            }
        }

    suspend fun state() = if (demo) initial() else call("/state").also {
        if (uid.isNotEmpty() && it.s("viewerName").isNotEmpty())
            prefs.edit().putString("name", it.s("viewerName")).apply()
    }

    suspend fun login(email: String, password: String, nick: String, register: Boolean) {
        val session =
            if (demo) withContext(Dispatchers.IO) { accounts.authenticate(email, password, nick, register) }
            else
                call(
                    if (register) "/register" else "/login",
                    obj("email" to email, "password" to password, "name" to nick),
                )
        prefs
            .edit()
            .putString("uid", session.s("uid"))
            .putString("name", session.s("name"))
            .putString("token", session.s("token"))
            .apply()
    }

    suspend fun logout() {
        if (!demo) call("/logout", obj())
        clearUser()
    }

    fun ownsComment(comment: JSONObject): Boolean {
        if (uid.isEmpty()) return false
        return uid == comment.s("uid")
    }

    suspend fun mutate(path: String, data: JSONObject) {
        if (!demo) {
            call(path, data)
            return
        }
        check(uid.isNotEmpty()) { "請先登入" }
        val db = localData()
        val post = db.rows("posts").find { it.s("id") == data.s("post") }
        when (path) {
            "/post" -> {
                if (db.rows("posts").any { it.s("id") == data.s("id") }) return
                var dish = data.s("dish")
                if (data.s("newDish").isNotEmpty()) {
                    val found =
                        db.rows("dishes").find {
                            it.s("shop") == data.s("shop") && it.s("name") == data.s("newDish")
                        }
                    dish =
                        found?.s("id")
                            ?: uuid().also { id ->
                                db.getJSONArray("dishes")
                                    .put(
                                        obj(
                                            "id" to id,
                                            "name" to data.s("newDish"),
                                            "shop" to data.s("shop"),
                                            "price" to data.opt("price"),
                                        )
                                    )
                            }
                }
                val paid = data.opt("paidPrice")?.takeUnless { it == JSONObject.NULL }
                require(paid == null || (dish.isNotEmpty() && paid is Number && paid.toDouble() > 0 && paid.toDouble() <= 10000)) {
                    "請檢查實付價格及菜品"
                }
                var photo = ""
                if (data.s("image").isNotBlank()) {
                    val f = java.io.File(ctx.filesDir, data.s("id") + ".jpg")
                    f.writeBytes(Base64.decode(data.s("image"), Base64.DEFAULT))
                    photo = Uri.fromFile(f).toString()
                }
                db.getJSONArray("posts")
                    .put(
                        obj(
                            "id" to data.s("id"),
                            "uid" to uid,
                            "author" to name,
                            "body" to data.s("body"),
                            "tag" to data.s("tag"),
                            "shop" to data.s("shop"),
                            "dish" to dish,
                            "photo" to photo,
                            "paidPrice" to paid,
                            "paidAt" to System.currentTimeMillis(),
                            "created" to System.currentTimeMillis() / 1000,
                            "comments" to JSONArray(),
                            "likes" to 0,
                            "liked" to false,
                        )
                    )
            }
            "/delete" -> {
                if (post == null) return
                check(post.s("uid") == uid) { "只可刪除自己的食評" }
                val remaining = db.rows("posts").filter { it.s("id") != post.s("id") }
                db.put("posts", JSONArray(remaining))
                val saved = withContext(Dispatchers.IO) {
                    prefs.edit().putString("demoData", db.toString()).commit()
                }
                check(saved) { "未能儲存變更" }
                val file = java.io.File(ctx.filesDir, post.s("id") + ".jpg")
                if (file.parentFile == ctx.filesDir && post.s("photo") == Uri.fromFile(file).toString()) file.delete()
                return
            }
            "/delete-comment" -> {
                val comments = post?.rows("comments") ?: return
                val index = comments.indexOfFirst { it.s("id") == data.s("id") }
                if (index < 0) return
                check(ownsComment(comments[index])) { "只可刪除自己的留言" }
                post.getJSONArray("comments").remove(index)
            }
            "/like", "/bookmark" -> {
                requireNotNull(post) { "找不到食評" }
                val like = path == "/like"
                val field = if (like) "hearts" else "bookmarks"
                val active = data.getBoolean(if (like) "liked" else "saved")
                val owners = post.optJSONObject(field) ?: JSONObject()
                if (owners.has(uid) != active) {
                    if (active) owners.put(uid, true) else owners.remove(uid)
                    post.put(field, owners)
                    if (like) post.put("likes", post.optInt("likes") + if (active) 1 else -1)
                }
            }
            "/comment" ->
                if (post != null && post.rows("comments").none { it.s("id") == data.s("id") })
                    post
                        .getJSONArray("comments")
                        .put(obj("id" to data.s("id"), "uid" to uid, "author" to name, "body" to data.s("body"),
                            "created" to System.currentTimeMillis() / 1000))
        }
        prefs.edit().putString("demoData", db.toString()).apply()
    }

    fun image(key: String): Any =
        when {
            key.startsWith("/photo/") -> endpoint + key
            key.startsWith("file:") -> Uri.parse(key)
            else -> ctx.resources.getIdentifier(key, "drawable", ctx.packageName)
        }

    suspend fun encodePhoto(uri: Uri): String =
        withContext(Dispatchers.IO) {
            val bitmap =
                if (android.os.Build.VERSION.SDK_INT >= 28) {
                    ImageDecoder.decodeBitmap(
                        ImageDecoder.createSource(ctx.contentResolver, uri)
                    ) { decoder, info, _ ->
                        val scale = minOf(1.0, 1280.0 / maxOf(info.size.width, info.size.height))
                        decoder.setTargetSize(
                            maxOf(1, (info.size.width * scale).toInt()),
                            maxOf(1, (info.size.height * scale).toInt()),
                        )
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    }
                } else {
                    val options =
                        android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    ctx.contentResolver.openInputStream(uri)?.use {
                        android.graphics.BitmapFactory.decodeStream(it, null, options)
                    }
                    options.inJustDecodeBounds = false
                    while (
                        maxOf(options.outHeight, options.outWidth) /
                            options.inSampleSize.coerceAtLeast(1) > 1600
                    ) options.inSampleSize = options.inSampleSize.coerceAtLeast(1) * 2
                    ctx.contentResolver.openInputStream(uri)?.use {
                        android.graphics.BitmapFactory.decodeStream(it, null, options)
                    } ?: error("未能讀取相片")
                }
            val bytes = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 80, bytes)
            bitmap.recycle()
            Base64.encodeToString(bytes.toByteArray(), Base64.NO_WRAP)
        }
}
