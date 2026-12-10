package mo.musteat.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import coil.compose.AsyncImage

@Composable
internal fun Avatar(name: String, photo: String, size: Dp) {
    Box(Modifier.size(size).clip(CircleShape).background(Biscuit), contentAlignment = Alignment.Center) {
        Text(name.takeLast(1).ifBlank { "客" }, color = Ink, fontFamily = DisplayFace, fontWeight = FontWeight.Bold)
        if (photo.isNotEmpty()) AsyncImage(photo, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
    }
}
