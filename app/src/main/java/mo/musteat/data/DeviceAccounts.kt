package mo.musteat.data

import android.content.SharedPreferences
import android.util.Base64
import android.util.Patterns
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import org.json.JSONObject

/** Stable local IDs keep public authorship separate from editable display names. */
internal class DeviceAccounts(private val prefs: SharedPreferences) {
    private fun account(id: String) = prefs.getString("account/$id", null)?.let(::JSONObject)

    fun name(id: String): String? = account(id)?.s("name")

    fun avatar(id: String) = account(id)?.s("avatar").orEmpty()

    private fun hash(password: String, salt: String): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), Base64.decode(salt, Base64.NO_WRAP), 210000, 256)
        return try { SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded }
        finally { spec.clearPassword() }
    }

    private fun setPassword(record: JSONObject, password: String) {
        require(password.length in 8..128) { "密碼長度應為 8 至 128 位" }
        val salt = Base64.encodeToString(ByteArray(16).also(SecureRandom()::nextBytes), Base64.NO_WRAP)
        record.put("salt", salt).put("hash", Base64.encodeToString(hash(password, salt), Base64.NO_WRAP))
    }

    private fun matches(record: JSONObject, password: String) = MessageDigest.isEqual(
        Base64.decode(record.s("hash"), Base64.NO_WRAP), hash(password, record.s("salt")))

    fun authenticate(email: String, password: String, nick: String, register: Boolean): JSONObject {
        val address = email.trim().lowercase(Locale.ROOT)
        require(address.length <= 254 && Patterns.EMAIL_ADDRESS.matcher(address).matches()) { "請輸入有效的電郵" }
        require(password.length in 8..128) { "密碼長度應為 8 至 128 位" }
        val emailKey = "email/$address"
        val existing = prefs.getString(emailKey, null)
        if (register) {
            require(existing == null) { "此電郵已註冊" }
            require(nick.trim().length in 1..30) { "請輸入 1 至 30 字的暱稱" }
            val id = uuid()
            val record = obj("name" to nick.trim())
            setPassword(record, password)
            check(prefs.edit().putString(emailKey, id).putString("account/$id", record.toString()).commit()) { "帳號儲存失敗" }
            return obj("uid" to id, "name" to nick.trim())
        }
        val record = existing?.let(::account)
        require(record != null && matches(record, password)) { "電郵或密碼不正確" }
        return obj("uid" to existing, "name" to record.s("name"))
    }

    fun edit(id: String, name: String? = null, avatar: String? = null, oldPassword: String = "", newPassword: String = "") {
        val record = account(id) ?: error("請先登入")
        if (name != null) {
            record.put("name", name)
            if (avatar != null) record.put("avatar", avatar)
        }
        else {
            require(oldPassword.length in 8..128 && matches(record, oldPassword)) { "原密碼不正確" }
            setPassword(record, newPassword)
        }
        check(prefs.edit().putString("account/$id", record.toString()).commit()) { "帳號儲存失敗" }
    }
}
