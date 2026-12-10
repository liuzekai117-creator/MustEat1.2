package mo.musteat.data

import java.util.UUID
import org.json.JSONObject

fun obj(vararg entries: Pair<String, Any?>) =
    JSONObject().apply { entries.forEach { (k, v) -> put(k, v ?: JSONObject.NULL) } }

fun JSONObject.rows(key: String): List<JSONObject> {
    val a = optJSONArray(key) ?: return emptyList()
    return (0 until a.length()).map { a.getJSONObject(it) }
}

fun JSONObject.s(key: String) = if (isNull(key)) "" else optString(key)

fun JSONObject.priceText(): String =
    if (isNull("price")) "" else "MOP " + optDouble("price").toString().removeSuffix(".0")

fun uuid() = UUID.randomUUID().toString()
