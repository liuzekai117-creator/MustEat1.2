package mo.musteat.ui.account

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import mo.musteat.data.Store
import mo.musteat.ui.components.*

internal fun LazyListScope.profileHeader(
    store: Store, avatar: String, reviews: Int, likes: Int, bookmarks: Int, selected: String,
    select: (String) -> Unit, edit: () -> Unit, settings: () -> Unit,
) {
    item {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            IconButton(onClick = settings) { Icon(Icons.Default.Settings, "帳號與設定", tint = Muted) }
        }
    }
    item {
        Column(Modifier.fillMaxWidth().paperCard().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (avatar.isNotBlank()) Avatar(store.name, avatar, 62.dp)
                else Box(Modifier.size(62.dp).background(Biscuit, CircleShape), contentAlignment = Alignment.Center) {
                    androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(mo.musteat.R.drawable.lunchbox),
                        null, Modifier.size(52.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(store.name.ifBlank { "訪客" }, style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold, color = Ink)
                    Text(if (store.demo && store.uid.isBlank()) "本機體驗" else if (store.demo) "本機帳號" else "共用帳號", color = Muted, style = MaterialTheme.typography.bodySmall)
                }
                TextButton(onClick = edit) { Text(if (store.uid.isBlank()) "登入 / 註冊" else "編輯資料") }
            }
            HorizontalDivider(color = Oat)
            Row {
                listOf("食評" to reviews, "獲讚" to likes, "收藏" to bookmarks).forEachIndexed { index, (label, count) ->
                    if (index > 0) VerticalDivider(Modifier.height(32.dp).align(Alignment.CenterVertically), color = Oat)
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(count.toString(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = Ink)
                        Text(label, color = Muted, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
    item { Choice(listOf("我的食評", "我的收藏"), selected, select) }
}
