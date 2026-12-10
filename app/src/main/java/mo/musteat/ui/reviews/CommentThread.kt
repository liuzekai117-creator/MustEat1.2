package mo.musteat.ui.reviews

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import mo.musteat.data.s
import mo.musteat.ui.components.*
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun CommentRow(comment: JSONObject, avatar: String, onDelete: (() -> Unit)?) {
    val author = comment.s("author").ifBlank { "同學" }
    Row(Modifier.fillMaxWidth().testTag("comment-" + comment.s("id")).padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Avatar(author, avatar, 32.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(author, Modifier.weight(1f), fontWeight = FontWeight.Bold)
                val created = comment.optLong("created")
                if (created > 0) {
                    val time = remember(created) {
                        SimpleDateFormat("MM/dd HH:mm", Locale.TRADITIONAL_CHINESE).format(Date(created * 1000))
                    }
                    Text(time, color = Color.DarkGray, style = MaterialTheme.typography.bodySmall)
                } else {
                    Text("時間未記錄", color = Color.Gray, style = MaterialTheme.typography.bodySmall)
                }
                if (onDelete != null) {
                    TextButton(onClick = onDelete, contentPadding = PaddingValues(horizontal = 8.dp)) {
                        Text("刪除", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
            Text(comment.s("body"), lineHeight = 23.sp)
        }
    }
}

@Composable
internal fun CommentBar(reply: String, edit: (String) -> Unit, busy: Boolean, send: () -> Unit) {
    Surface(color = CardPaper, shadowElevation = 3.dp) {
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextField(reply, edit, Modifier.weight(1f), maxLines = 3, enabled = !busy,
                placeholder = { Text("留言") }, shape = Round,
                colors = TextFieldDefaults.colors(focusedContainerColor = Paper, unfocusedContainerColor = Paper,
                    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent))
            Button(onClick = send, enabled = reply.isNotBlank() && !busy, shape = Round) { Text("送出") }
        }
    }
}
