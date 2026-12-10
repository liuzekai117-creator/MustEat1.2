package mo.musteat.ui.home

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.Alignment
import mo.musteat.data.*
import org.json.JSONObject
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import mo.musteat.R
import mo.musteat.ui.components.*

@OptIn(ExperimentalFoundationApi::class)
internal fun LazyListScope.homeHeader(
    mood: String,
    chooseMood: (String) -> Unit,
    drawDish: () -> Unit,
    openRestaurants: () -> Unit,
) {
    item(key = "home-banner") {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp)) {
            Canvas(Modifier.padding(start = 106.dp).size(28.dp, 15.dp)) {
                repeat(3) { index ->
                    val x = size.width * (.1f + index * .34f)
                    val h = size.height
                    val path = Path().apply {
                        moveTo(x, h)
                        cubicTo(x - h * .48f, h * .6f, x + h * .62f, h * .45f, x, 1f)
                    }
                    drawPath(path, Blue, style = Stroke(1.6.dp.toPx()))
                }
            }
            Text("MUST EAT", fontFamily = androidx.compose.ui.text.font.FontFamily.Serif, fontWeight = FontWeight.Black,
                color = Blue, fontSize = 39.sp, lineHeight = 44.sp)
            Text("O座 · 廚藝天地", fontFamily = DisplayFace, fontWeight = FontWeight.Bold, color = Ink)
            Row(Modifier.fillMaxWidth().clip(Round).clickable(onClickLabel = "抽菜", onClick = drawDish)
                .semantics { contentDescription = "今日食咩？點擊抽菜" },
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("今日食咩？", fontFamily = DisplayFace, fontWeight = FontWeight.Black,
                        fontSize = 35.sp, lineHeight = 44.sp, color = Ink)
                    Canvas(Modifier.padding(start = 8.dp).size(106.dp, 7.dp)) {
                        val w = size.width
                        val h = size.height
                        val swoosh = Path().apply {
                            moveTo(0f, h)
                            quadraticBezierTo(w * .39f, 0f, w, h * .18f)
                            quadraticBezierTo(w * .56f, h * .52f, 0f, h)
                            close()
                        }
                        drawPath(swoosh, Honey)
                    }
                }
                Image(painterResource(R.drawable.lunchbox), null,
                    Modifier.fillMaxWidth(.34f).aspectRatio(1.18f), contentScale = ContentScale.Fit)
            }
        }
    }
    stickyHeader {
        Column(
            Modifier.fillMaxWidth().paper().padding(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Choice(listOf("同學推介", "避雷心得"), mood, chooseMood)
            Row(Modifier.fillMaxWidth().paperCard().clickable(onClick = openRestaurants)
                .padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.drawable.ic_market), null, Modifier.size(27.dp))
                Spacer(Modifier.width(12.dp))
                Text("選擇餐廳", Modifier.weight(1f), fontFamily = DisplayFace, fontSize = 19.sp,
                    fontWeight = FontWeight.Bold, color = Ink)
                Text("›", color = Muted, fontSize = 26.sp)

            }
        }
    }
}

@Composable
internal fun HomeReview(store: Store, post: JSONObject, shops: List<JSONObject>, dishes: List<JSONObject>, open: () -> Unit) {
    val dish = dishes.find { it.s("id") == post.s("dish") }
    val shop = shops.find { it.s("id") == post.s("shop") }
    ElevatedCard(
        onClick = open,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
        shape = Round,
        colors = CardDefaults.elevatedCardColors(containerColor = CardPaper, contentColor = Ink),
    ) {
        if (post.s("photo").isNotEmpty()) PhotoThumbnail(store.image(post.s("photo")), "食評相片",
            Modifier.padding(start = 8.dp, top = 8.dp, end = 8.dp).fillMaxWidth().aspectRatio(1.67f))
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(dish?.s("name") ?: shop?.s("name") ?: post.s("author"), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontFamily = DisplayFace, fontWeight = FontWeight.Bold)
                if (dish != null) Text(dish.priceText(), Modifier.background(Biscuit, Round).padding(horizontal = 10.dp, vertical = 3.dp), color = Ink, fontWeight = FontWeight.Bold)
            }
            if (dish != null && shop != null) Row(verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.drawable.ic_market), null, Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text(shop.s("name"), color = Muted)
            }
            if (post.s("body").isNotBlank()) Text(post.s("body"))
        }
    }
}
