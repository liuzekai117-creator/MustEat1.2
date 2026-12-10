package mo.musteat.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage

@Composable
internal fun PhotoThumbnail(
    model: Any,
    description: String,
    modifier: Modifier = Modifier.fillMaxWidth().aspectRatio(1.6f),
    expandable: Boolean = true,
) {
    var expanded by rememberSaveable(model) { mutableStateOf(false) }
    AsyncImage(
        model, description,
        modifier.clip(Round).then(
            if (expandable) Modifier.clickable(onClickLabel = "查看原圖") { expanded = true }
            else Modifier
        ),
        contentScale = ContentScale.Crop,
    )
    if (expanded) {
        Dialog(
            onDismissRequest = { expanded = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Box(Modifier.fillMaxSize().background(Color.Black)) {
                AsyncImage(model, "完整相片", Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                IconButton(onClick = { expanded = false }, modifier = Modifier.align(Alignment.TopEnd)) {
                    Icon(Icons.Filled.Close, "關閉", tint = Color.White)
                }
            }
        }
    }
}
