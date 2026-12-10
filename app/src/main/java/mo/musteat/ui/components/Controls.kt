package mo.musteat.ui.components

import androidx.compose.foundation.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun Heading(text: String) {
    Text(text, color = Ink, fontSize = 22.sp, fontFamily = DisplayFace, fontWeight = FontWeight.Bold)
}

@Composable
internal fun Action(text: String, onClick: () -> Unit) {
    TextButton(onClick = onClick) { Text(text, fontWeight = FontWeight.Bold) }
}

@Composable
internal fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().paperCard().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
        content = content,
    )
}

@Composable
internal fun Choice(labels: List<String>, selected: String, pick: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(Round).background(Biscuit).padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        labels.forEach { x ->
            Box(
                Modifier.weight(1f)
                    .clip(Round)
                    .then(if (selected == x) Modifier.background(androidx.compose.ui.graphics.Brush.verticalGradient(
                        listOf(Caramel, Color(0xFF8E541B)))) else Modifier)
                    .selectable(selected = selected == x, role = androidx.compose.ui.semantics.Role.Tab, onClick = { pick(x) })
                    .heightIn(min = 44.dp).padding(vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    x,
                    color = if (selected == x) Color.White else Ink,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
internal fun BackButton(back: () -> Unit) {
    IconButton(onClick = back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回", tint = Ink) }
}
