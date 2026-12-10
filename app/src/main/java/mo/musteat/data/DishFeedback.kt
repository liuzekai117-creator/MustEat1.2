package mo.musteat.data

import java.text.Normalizer
import org.json.JSONObject

internal data class DishFeedback(val total: Int = 0, val up: Int = 0, val down: Int = 0, val paid: Double? = null) {
    val caution get() = down >= 2 && down >= 2 * up
    val summary get() = when {
        total == 0 -> "暫無食評"
        up + down == 0 -> "已有 ${total} 篇食評"
        else -> "${up} 推 · ${down} 雷"
    }

    fun budgetPrice(dish: JSONObject) = dish.optDouble("price").takeIf { it > 0 } ?: paid

    fun prices(dish: JSONObject): String = listOfNotNull(
        dish.priceText().takeIf { it.isNotEmpty() }?.let { "菜單價 $it" },
        paid?.let { "最近實付 MOP " + it.toString().removeSuffix(".0") }
    ).joinToString("　")

    companion object {
        fun collect(posts: List<JSONObject>) = posts.filter { it.s("dish").isNotBlank() }
            .groupBy { it.s("dish") }.mapValues { (_, rows) ->
                val report = rows.filter { it.optDouble("paidPrice") > 0 }.maxWithOrNull(
                    compareBy<JSONObject> { it.optLong("paidAt") }.thenBy { it.s("id") })
                DishFeedback(rows.size, rows.count { it.s("tag") == "推薦" },
                    rows.count { it.s("tag") == "避雷" }, report?.optDouble("paidPrice"))
            }
    }
}

// Traditional and simplified dish names share a search key; the original menu spelling stays visible.
// Per-character ICU Traditional-Simplified mappings keep partial queries consistent on Android 8+.
private val simplifiedForSearch by lazy {
    requireNotNull(DishFeedback::class.java.getResourceAsStream("/mo/musteat/data/han-search-pairs.txt"))
        .bufferedReader(Charsets.UTF_8).useLines { lines -> lines.associate { it[0] to it[1] } }
}

internal fun dishSearchKey(name: String): String = buildString {
    for (ch in Normalizer.normalize(name, Normalizer.Form.NFKC).lowercase()) {
        if (!ch.isWhitespace()) append(simplifiedForSearch[ch] ?: ch)
    }
}

internal fun eligibleDishes(menu: List<JSONObject>, feedback: Map<String, DishFeedback>,
    budget: Int, skipCaution: Boolean): List<JSONObject> = menu.filter { dish ->
    val stats = feedback[dish.s("id")] ?: DishFeedback()
    (!skipCaution || !stats.caution) &&
        (budget == 0 || stats.budgetPrice(dish)?.let { it <= budget } == true)
}

// Keep menu order when two dishes have the same positive net recommendation.
internal fun mostRecommended(menu: List<JSONObject>, feedback: Map<String, DishFeedback>): JSONObject? {
    fun score(dish: JSONObject) = feedback[dish.s("id")]?.let { it.up - it.down } ?: 0
    return menu.maxByOrNull(::score)?.takeIf { score(it) > 0 }
}
