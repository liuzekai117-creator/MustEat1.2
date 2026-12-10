package mo.musteat.ui.reviews

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.ui.res.painterResource
import mo.musteat.R
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import mo.musteat.data.*
import mo.musteat.ui.components.*
import org.json.JSONObject

internal enum class ReviewSurface { Feed, Dish, Profile }

@Composable
internal fun TasteBadge(tag: String, stamp: Boolean = false) {
    if (tag.isBlank()) return
    val color = when (tag) {
        "推薦" -> Color(0xFF56733F)
        "避雷" -> Color(0xFFA84432)
        else -> Muted
    }
    val shape = RoundedCornerShape(if (stamp) 6.dp else 16.dp)
    val frame = if (stamp) Modifier.rotate(-6f).background(color.copy(alpha = .07f), shape).border(1.dp, color, shape)
        else Modifier.background(color, shape)
    Text(tag, frame.padding(horizontal = 9.dp, vertical = 3.dp), color = if (stamp) color else Color.White,
        style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
}

@Composable
internal fun ReviewCard(
    store: Store,
    p: JSONObject,
    shopName: (String) -> String,
    dishName: (String) -> String,
    go: (String) -> Unit,
    avatar: String,
    onLike: () -> Unit,
    onBookmark: () -> Unit,
    openComments: () -> Unit,
    onDelete: (() -> Unit)? = null,
    surface: ReviewSurface = ReviewSurface.Feed,
) {
    val created = p.optLong("created")
    val timestamp =
        remember(created) {
            SimpleDateFormat("MM/dd HH:mm", Locale.TRADITIONAL_CHINESE).format(Date(created * 1000))
        }
    val compact = surface != ReviewSurface.Feed
    val dish = dishName(p.s("dish"))
    val shop = shopName(p.s("shop"))
    fun openPlace() = go(if (p.s("dish").isNotBlank()) "dish/" + p.s("dish") else "shop/" + p.s("shop"))
    Panel(Modifier.testTag("review-" + p.s("id"))) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Avatar(p.s("author"), avatar, if (compact) 32.dp else 38.dp)
            Column(Modifier.weight(1f)) {
                Text(p.s("author"), color = Ink, fontWeight = FontWeight.Bold)
                if (!compact) Text(timestamp, fontSize = 12.sp, color = Muted)
            }
            if (surface == ReviewSurface.Profile && onDelete != null) {
                TextButton(onClick = onDelete) { Text("刪除", color = MaterialTheme.colorScheme.error) }
            } else if (surface != ReviewSurface.Profile) TasteBadge(p.s("tag"), stamp = !compact)
        }
        if (surface == ReviewSurface.Profile && (dish.isNotBlank() || shop.isNotBlank() || p.s("tag").isNotBlank())) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()) {
                val label = dish.ifBlank { shop }
                if (label.isNotEmpty()) Text(label, Modifier.weight(1f).clickable(onClick = ::openPlace).padding(vertical = 3.dp),
                    color = Ink, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                TasteBadge(p.s("tag"))
            }
        }
        if (p.s("body").isNotBlank()) Text(p.s("body"), color = Ink)
        if (p.s("photo").isNotBlank()) PhotoThumbnail(store.image(p.s("photo")), "食評相片")
        if (!compact) {
            val place = listOf(shop, dish).filter { it.isNotEmpty() }.joinToString(" · ")
            if (place.isNotBlank()) Text(place + " ›", Modifier.clickable(onClick = ::openPlace),
                color = Blue, fontWeight = FontWeight.Bold)
        } else HorizontalDivider(color = Oat)
        Row {
            val liked = p.optBoolean("liked")
            TextButton(onClick = onLike) {
                Icon(if (liked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    if (liked) "取消讚好" else "讚好",
                    modifier = Modifier.size(20.dp), tint = if (liked) Color(0xFFD83845) else Muted)
                Spacer(Modifier.width(5.dp))
                Text(p.optInt("likes").toString(), color = Muted)
            }
            TextButton(onClick = openComments) {
                Icon(painterResource(R.drawable.ic_comment), if (compact) "留言" else null, Modifier.size(20.dp), tint = Muted)
                Spacer(Modifier.width(5.dp))
                Text((if (compact) "" else "留言 ") + p.rows("comments").size, color = Muted)
            }
            Spacer(Modifier.weight(1f))
            val saved = p.optBoolean("saved")
            IconToggleButton(checked = saved, onCheckedChange = { onBookmark() }) {
                Icon(painterResource(if (saved) R.drawable.ic_saved else R.drawable.ic_bookmark),
                    if (saved) "取消收藏" else "收藏食評", Modifier.size(21.dp), tint = if (saved) Caramel else Muted)
            }

        }
    }
}
