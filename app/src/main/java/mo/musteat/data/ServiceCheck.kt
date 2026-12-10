package mo.musteat.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.SocketTimeoutException
import java.io.IOException
import javax.net.ssl.SSLException

internal fun serviceAddress(input: String): String {
    val value = input.trim().trimEnd('/')
    if (input.isBlank()) return ""
    val uri = runCatching { URI(value) }.getOrNull()
    require(uri != null && uri.scheme.equals("https", true) && !uri.host.isNullOrEmpty() &&
        uri.userInfo == null && uri.rawQuery == null && uri.rawFragment == null &&
        uri.port in -1..65535 && uri.port != 0) { "請輸入完整的 HTTPS 服務網址" }
    require(!uri.path.endsWith("/state")) { "請填寫服務根網址，移除結尾的 /state" }
    return value
}

internal suspend fun checkService(input: String, open: (URL) -> HttpURLConnection = {
    it.openConnection() as HttpURLConnection
}): String = withContext(Dispatchers.IO) {
    val address = serviceAddress(input)
    require(address.isNotEmpty()) { "請先輸入服務網址" }
    val connection = open(URL("$address/state"))
    try {
        connection.connectTimeout = 6000
        connection.readTimeout = 6000
        connection.instanceFollowRedirects = false
        connection.useCaches = false
        check(connection.responseCode == 200) { "服務回應 HTTP ${connection.responseCode}，請確認網址及服務狀態" }
        val raw = connection.inputStream.bufferedReader().use { it.readText() }
        val state = runCatching { JSONObject(raw) }.getOrNull()
        val required = mapOf("shops" to listOf("id", "name"), "dishes" to listOf("id", "shop", "name"),
            "posts" to listOf("id", "body"))
        require(state != null && required.all { (key, fields) ->
            val rows = state.optJSONArray(key)
            rows != null && (0 until rows.length()).all { i ->
                val row = rows.optJSONObject(i)
                row != null && fields.all { row.opt(it) is String }
            }
        }) { "此網址未提供有效的 MUST EAT 檔口、菜單及食評資料" }
        address
    } catch (e: SocketTimeoutException) {
        error("連線逾時，請檢查網絡後再試")
    } catch (e: SSLException) {
        error("無法驗證 HTTPS 憑證，請確認服務網址")
    } catch (e: IOException) {
        error("無法連接服務，請檢查網址及網絡")
    } finally {
        connection.disconnect()
    }
}
