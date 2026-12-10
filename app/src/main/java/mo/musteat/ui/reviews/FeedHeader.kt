package mo.musteat.ui.reviews

import androidx.compose.foundation.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import mo.musteat.ui.components.*

@OptIn(ExperimentalFoundationApi::class)
internal fun LazyListScope.feedHeader(
    order: String,
    chooseOrder: (String) -> Unit,
    busy: Boolean,
    refresh: () -> Unit,
    hasNew: Boolean,
    write: () -> Unit,
) {
    stickyHeader {
        Column(
            Modifier.fillMaxWidth().paper().padding(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { PageTitle("同學食評") }
                Button(onClick = write) {
                    Icon(Icons.Filled.Edit, null, Modifier.size(17.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("寫食評")
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { Choice(listOf("最新", "最熱"), order, chooseOrder) }
                Spacer(Modifier.width(16.dp))
                TextButton(onClick = refresh, enabled = !busy) {
                    Icon(Icons.Filled.Refresh, null, Modifier.size(18.dp), tint = Muted)
                    Spacer(Modifier.width(5.dp))
                    Text("刷新", color = Ink)
                }
            }
            if (hasNew) TextButton(onClick = refresh, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                Text("有新食評，點擊刷新")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FeedRefreshLayout(enabled: Boolean, refresh: () -> Unit, content: @Composable () -> Unit) {
    if (!enabled) {
        content()
        return
    }
    val pull = rememberPullToRefreshState()
    LaunchedEffect(pull.isRefreshing) {
        if (pull.isRefreshing) {
            refresh()
            pull.endRefresh()
        }
    }
    Box(Modifier.nestedScroll(pull.nestedScrollConnection)) {
        content()
        if (pull.progress > 0f) PullToRefreshContainer(state = pull, modifier = Modifier.align(Alignment.TopCenter))
    }
}
