package mo.musteat.ui.restaurants

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.painterResource
import mo.musteat.R
import mo.musteat.ui.reviews.TasteBadge
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import mo.musteat.data.*
import mo.musteat.ui.components.*
import org.json.JSONObject

internal fun LazyListScope.restaurantIndex(
    store: Store,
    shops: List<JSONObject>,
    dishes: List<JSONObject>,
    query: String,
    chooseQuery: (String) -> Unit,
    openShop: (String) -> Unit,
    openDish: (String) -> Unit,
    back: () -> Unit,
) {
    val menus = dishes.groupBy { it.s("shop") }
    val term = dishSearchKey(query)
    val shopNames = shops.associate { it.s("id") to it.s("name") }
    val suggestions = if (term.isEmpty()) emptyList() else dishes.filter {
        it.s("shop") in shopNames && dishSearchKey(it.s("name")).contains(term)
    }
    val matchingShopIds = suggestions.map { it.s("shop") }.toSet()
    val matches = shops.filter { term.isEmpty() || it.s("id") in matchingShopIds || dishSearchKey(it.s("name")).contains(term) }
    item {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BackButton(back)
            Column(Modifier.weight(1f)) {
                PageTitle("選擇餐廳")
                Text("O座 · 廚藝天地", color = Muted, fontFamily = DisplayFace)
            }
            Image(androidx.compose.ui.res.painterResource(mo.musteat.R.drawable.noodle_sticker),
                null, Modifier.size(72.dp))
        }
    }
    item {
        TextField(
            query,
            chooseQuery,
            Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text("搜尋餐廳或菜名") },
            shape = Round,
            leadingIcon = { Icon(Icons.Filled.Search, null) },
            colors = TextFieldDefaults.colors(unfocusedContainerColor = Biscuit, focusedContainerColor = Biscuit, focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent),
        )
    }
    if (suggestions.isNotEmpty()) item { Heading("相關菜品") }
    items(suggestions, key = { "suggestion/" + it.s("id") }) { dish ->
        Row(Modifier.fillMaxWidth().paperCard().clickable { openDish(dish.s("id")) }.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(dish.s("name"), color = Ink, fontWeight = FontWeight.Bold)
                Text(shopNames.getValue(dish.s("shop")), color = Muted, style = MaterialTheme.typography.bodySmall)
            }
            Text("›", color = Caramel)
        }
    }
    if (matches.isEmpty()) item { Text("沒有符合的餐廳或菜品") }
    items(matches.chunked(2)) { pair ->
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            pair.forEach { s ->
                Column(
                    Modifier.weight(1f)
                        .paperCard()
                        .clickable { openShop(s.s("id")) }
                        .padding(5.dp)
                ) {
                    Storefront(store, s, 1.48f)
                    Text(
                        s.s("name") + "  ›",
                        Modifier.padding(start = 5.dp, top = 6.dp, end = 4.dp),
                        fontFamily = DisplayFace, style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Ink, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                    Text(
                        menus[s.s("id")]?.firstOrNull()?.s("name").orEmpty().ifBlank { "查看檔口菜單" },
                        Modifier.padding(start = 5.dp, bottom = 5.dp), color = Muted, maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                }
            }
            if (pair.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}

internal fun LazyListScope.restaurantDetail(
    store: Store,
    shop: JSONObject,
    menu: List<JSONObject>,
    posts: List<JSONObject>,
    feedback: Map<String, DishFeedback>,
    openMenu: () -> Unit,
    openDish: (String) -> Unit,
    openPost: (String) -> Unit,
) {
    val reviewsByDish = posts.groupBy { it.s("dish") }
    item { Storefront(store, shop, 3f) }
    mostRecommended(menu, feedback)?.let { best ->
        item {
            EntryCard(R.drawable.ic_award, "推薦最多", best.s("name"), headlineFirst = false) {
                openDish(best.s("id"))
            }
        }
    }
    item { EntryCard(R.drawable.ic_menu, "查看菜單", "共 ${menu.size} 道", headlineFirst = true, openMenu) }
    item { Heading("同學怎麼說") }
    val reviewed = menu.filter { it.s("id") in reviewsByDish }
    if (reviewed.isEmpty()) item { Text("暫時沒有菜品食評", color = Muted) }
    items(reviewed, key = { "group/" + it.s("id") }) { dish ->
        val reviews = reviewsByDish.getValue(dish.s("id"))
        val first = reviews.first()
        val opposite = when (first.s("tag")) {
            "推薦" -> "避雷"
            "避雷" -> "推薦"
            else -> ""
        }
        val second = reviews.firstOrNull { opposite.isNotEmpty() && it.s("tag") == opposite }
            ?: reviews.getOrNull(1)
        Column(Modifier.fillMaxWidth().paperCard()) {
            Text(dish.s("name") + " · ${reviews.size} 篇食評", Modifier.padding(start = 16.dp, top = 13.dp, end = 16.dp),
                color = Ink, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            listOfNotNull(first, second).forEachIndexed { index, post ->
                if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = Oat)
                Column(Modifier.fillMaxWidth().clickable { openPost(post.s("id")) }.padding(horizontal = 16.dp, vertical = 9.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(post.s("author"), fontWeight = FontWeight.Bold, color = Ink)
                        TasteBadge(post.s("tag"))
                    }
                    Text(post.s("body").ifBlank { "查看相片" }, color = Ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            Box(Modifier.fillMaxWidth().background(Biscuit.copy(alpha = .45f))
                .clickable { openDish(dish.s("id")) }.heightIn(min = 48.dp).padding(6.dp), contentAlignment = Alignment.Center) {
                Text("查看全部 ${reviews.size} 篇食評  ›", color = Caramel, fontWeight = FontWeight.Bold)
            }
        }
    }
    val photos = (listOf(shop.s("gallery")) + posts.map { it.s("photo") }).filter { it.isNotBlank() }.distinct()
    if (photos.isNotEmpty()) {
        item { Heading("同學實拍") }
        item {
            androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(photos) { photo -> PhotoThumbnail(store.image(photo), "同學實拍", Modifier.size(100.dp)) }
            }
        }
    }
    val general = reviewsByDish[""].orEmpty()
    if (general.isNotEmpty()) {
        item { Heading("檔口綜合評價") }
        items(general, key = { it.s("id") }) { post ->
            Panel(Modifier.clickable { openPost(post.s("id")) }) {
                Text(post.s("author"), color = Ink, fontWeight = FontWeight.Bold)
                Text(post.s("body").ifBlank { "查看相片" }, maxLines = 3, overflow = TextOverflow.Ellipsis)
                Text("留言 " + post.rows("comments").size, style = MaterialTheme.typography.bodySmall, color = Muted)
            }
        }
    }
}

@Composable
private fun EntryCard(icon: Int, title: String, subtitle: String, headlineFirst: Boolean, open: () -> Unit) {
    Row(Modifier.fillMaxWidth().paperCard().clickable(onClick = open).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(13.dp)) {
        Icon(painterResource(icon), null, Modifier.size(32.dp), tint = if (headlineFirst) Caramel else Honey)
        Column(Modifier.weight(1f)) {
            if (headlineFirst) {
                Heading(title)
                Text(subtitle, color = Muted, style = MaterialTheme.typography.bodyMedium)
            } else {
                Text(title, color = Muted, style = MaterialTheme.typography.labelLarge)
                Heading(subtitle)
            }
        }
        Text("›", color = Caramel, style = MaterialTheme.typography.headlineSmall)
    }
}

internal fun LazyListScope.restaurantMenu(
    shop: JSONObject, menu: List<JSONObject>, feedback: Map<String, DishFeedback>, openDish: (String) -> Unit,
) {
    item {
        Column(Modifier.padding(bottom = 16.dp)) {
            Heading(shop.s("name"))
            Text("O座 · 廚藝天地", color = Muted)
        }
    }
    if (menu.isEmpty()) item { Panel { Text("暫未收錄菜品，可在寫食評時新增。", color = Muted) } }
    items(menu.size, key = { "menu/" + menu[it].s("id") }) { index ->
        val dish = menu[index]
        val stats = feedback[dish.s("id")] ?: DishFeedback()
        val top = if (index == 0) 18.dp else 0.dp
        val bottom = if (index == menu.lastIndex) 18.dp else 0.dp
        val shape = androidx.compose.foundation.shape.RoundedCornerShape(top, top, bottom, bottom)
        Column(Modifier.fillMaxWidth().clip(shape).paper(CardPaper)) {
            if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = Oat)
            Row(Modifier.fillMaxWidth().clickable { openDish(dish.s("id")) }.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(dish.s("name"), color = Ink, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
                    DishPrice(dish, stats)
                    Text(if (stats.total == 0) "暫無食評" else "${stats.total} 篇食評", color = Muted, style = MaterialTheme.typography.bodyMedium)
                }
                Text("›", color = Caramel, style = MaterialTheme.typography.headlineSmall)
            }
        }
    }
}

@Composable
private fun DishPrice(dish: JSONObject, stats: DishFeedback, pill: Boolean = false) {
    val listed = dish.priceText()
    val lastPaid = stats.paid?.let { "MOP " + it.toString().removeSuffix(".0") }
    if (listed.isNotEmpty()) Text(listed,
        if (pill) Modifier.background(Biscuit, Round).padding(horizontal = 12.dp, vertical = 3.dp) else Modifier,
        color = Ink, fontWeight = FontWeight.Medium)
    if (lastPaid != null && lastPaid != listed) Text("最近實付 $lastPaid", color = Muted, style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun Storefront(store: Store, shop: JSONObject, ratio: Float) {
    coil.compose.AsyncImage(store.image(shop.s("photo")), shop.s("name"),
        Modifier.fillMaxWidth().aspectRatio(ratio).clip(Round), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
}

internal fun LazyListScope.dishHeader(
    store: Store, dish: JSONObject, shop: JSONObject?, reviews: List<JSONObject>, stats: DishFeedback,
) {
    val dishPhoto = dish.s("photo").ifBlank { reviews.firstOrNull { it.s("photo").isNotBlank() }?.s("photo").orEmpty() }
    val photo = dishPhoto.ifBlank { shop?.s("gallery").orEmpty() }
    item {
        Row(Modifier.fillMaxWidth().paperCard().padding(12.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f).padding(start = 3.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (shop != null) Text(shop.s("name"), color = Muted, style = MaterialTheme.typography.labelLarge)
                Heading(dish.s("name"))
                DishPrice(dish, stats, pill = true)
            }
            if (photo.isNotBlank()) {
                Box(Modifier.fillMaxWidth(.46f).aspectRatio(1.12f)) {
                    PhotoThumbnail(store.image(photo), if (dishPhoto.isEmpty()) "檔口實拍" else dish.s("name"), Modifier.matchParentSize())
                    if (dishPhoto.isEmpty()) Text("檔口實拍", Modifier.align(Alignment.BottomEnd).padding(6.dp)
                        .background(CardPaper.copy(alpha = .94f), Round).padding(horizontal = 6.dp),
                        color = Muted, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
    item {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Heading("同學食評 · ${reviews.size} 篇")
            HorizontalDivider(Modifier.weight(1f), color = Oat)
        }
    }
}
