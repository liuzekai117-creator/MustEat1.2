package mo.musteat.ui.reviews

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import mo.musteat.data.*
import mo.musteat.ui.components.*
import androidx.compose.foundation.background
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import org.json.JSONObject

@Composable
internal fun Composer(
    store: Store,
    shops: List<JSONObject>,
    dishes: List<JSONObject>,
    initialShop: String,
    initialDish: String,
    busy: Boolean,
    back: () -> Unit,
    submit: (JSONObject) -> Unit,
) {
    var body by rememberSaveable { mutableStateOf("") }
    var tag by rememberSaveable { mutableStateOf("") }
    var shop by rememberSaveable { mutableStateOf(initialShop) }
    var dish by rememberSaveable { mutableStateOf(initialDish) }
    var term by rememberSaveable { mutableStateOf("") }
    var newDish by rememberSaveable { mutableStateOf(false) }
    var price by rememberSaveable(shop, dish, newDish, term) { mutableStateOf("") }
    var photo by rememberSaveable { mutableStateOf("") }
    var selecting by remember { mutableStateOf("") }
    var encoding by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val requestId = rememberSaveable { uuid() }
    val scope = rememberCoroutineScope()
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) photo = uri.toString()
        }
    val available = dishes.filter { it.s("shop") == shop }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            BackButton(back)
            Box(Modifier.weight(1f)) { Heading("寫食評") }
            Button(
                enabled = !busy && !encoding && (body.isNotBlank() || photo.isNotEmpty()),
                shape = Round,
                onClick = {
                    scope.launch {
                        encoding = true
                        error = ""
                        try {
                            val cost =
                                if ((newDish || dish.isNotEmpty()) && price.isNotBlank())
                                    price.toDoubleOrNull()?.takeIf { it > 0 && it <= 10000 }
                                        ?: error("請輸入有效價格")
                                else null
                            val image =
                                if (photo.isNotEmpty()) store.encodePhoto(Uri.parse(photo)) else ""
                            submit(
                                obj(
                                    "id" to requestId,
                                    "body" to body.trim(),
                                    "shop" to shop,
                                    "dish" to dish,
                                    "tag" to tag,
                                    "newDish" to if (newDish) term.trim() else "",
                                    "paidPrice" to cost,
                                    "image" to image,
                                )
                            )
                        } catch (e: Exception) {
                            error = e.localizedMessage ?: "相片讀取失敗"
                        } finally {
                            encoding = false
                        }
                    }
                },
            ) {
                Text(if (encoding || busy) "發佈中…" else "發佈")
            }
        }
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            TextField(
                body,
                { body = it.take(2000) },
                Modifier.fillMaxWidth(),
                minLines = 5,
                shape = Round,
                colors = TextFieldDefaults.colors(unfocusedContainerColor = Paper, focusedContainerColor = Paper, unfocusedIndicatorColor = Color.Transparent, focusedIndicatorColor = Color.Transparent),
                placeholder = { Text("今天吃了什麼？", color = Color(0xFF757575)) },
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (photo.isNotBlank()) Box(Modifier.width(94.dp)) { PhotoThumbnail(Uri.parse(photo), "已選相片", Modifier.size(94.dp)) }
                OutlinedButton(onClick = { picker.launch("image/*") }, modifier = Modifier.padding(start = 4.dp).size(94.dp), shape = Round, contentPadding = PaddingValues(4.dp)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Filled.Add, null)
                        Text(if (photo.isBlank()) "加相片" else "換相片")
                    }
                }
                if (photo.isNotEmpty()) Action("移除") { photo = "" }
            }
            Heading("關聯餐廳與菜品")
            FilledTonalButton(onClick = { selecting = "shop" }, modifier = Modifier.fillMaxWidth(), shape = Round, colors = ButtonDefaults.filledTonalButtonColors(containerColor = Biscuit)) {
                Text(shops.find { it.s("id") == shop }?.s("name") ?: "＋ 加入檔口（選填）")
            }
            if (shop.isNotBlank()) {
                OutlinedButton(onClick = { selecting = "dish" }, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        if (newDish) "新增菜品 · " + term
                        else available.find { it.s("id") == dish }?.s("name") ?: "＋ 選擇或新增菜品（選填）"
                    )
                }
                if (newDish || dish.isNotBlank())
                    OutlinedTextField(
                        price,
                        { price = it },
                        singleLine = true,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal),
                        label = { Text("實付價格（MOP，選填）") },
                    )
            }
            Heading("今餐點睇？")
            Choice(listOf("推薦", "一般", "避雷"), tag) { tag = if (tag == it) "" else it }
            Column(Modifier.fillMaxWidth().background(Biscuit, Round).padding(16.dp)) {
                Text("發佈位置", fontWeight = FontWeight.Bold)
                Text("全校動態")
                Text(if (dish.isNotEmpty() || newDish) "亦會顯示於所選菜品頁。" else "選擇菜品後，亦會顯示於該菜品頁。")
            }
            if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
        }
    }
    if (selecting.isNotEmpty()) {
        var search by remember { mutableStateOf("") }
        val isShop = selecting == "shop"
        AlertDialog(
            onDismissRequest = { selecting = "" },
            title = { Text(if (isShop) "選擇檔口" else "選擇菜品") },
            text = {
                Column {
                    OutlinedTextField(
                        search,
                        { search = it.take(60) },
                        singleLine = true,
                        label = { Text("搜尋") },
                    )
                    Column(Modifier.heightIn(max = 330.dp).verticalScroll(rememberScrollState())) {
                        TextButton(
                            onClick = {
                                if (isShop) shop = ""
                                dish = ""
                                newDish = false
                                term = ""
                                selecting = ""
                            }
                        ) {
                            Text("不加標籤")
                        }
                        (if (isShop) shops else available)
                            .filter { dishSearchKey(it.s("name")).contains(dishSearchKey(search)) }
                            .forEach { item ->
                                TextButton(
                                    onClick = {
                                        if (isShop) {
                                            shop = item.s("id")
                                            dish = ""
                                        } else dish = item.s("id")
                                        newDish = false
                                        term = ""
                                        selecting = ""
                                    }
                                ) {
                                    Text(if (!isShop && search.isNotBlank() && search != item.s("name")) "是否指「" + item.s("name") + "」？點此選用" else item.s("name"))
                                }
                            }
                        if (
                            !isShop &&
                                search.isNotBlank() &&
                                available.none { it.s("name") == search.trim() }
                        ) {
                            TextButton(
                                onClick = {
                                    term = search.trim()
                                    dish = ""
                                    newDish = true
                                    selecting = ""
                                }
                            ) {
                                Text("＋ 新增「" + search.trim() + "」")
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { selecting = "" }) { Text("返回") } },
        )
    }
}
