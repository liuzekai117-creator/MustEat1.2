package mo.musteat.ui.account

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import mo.musteat.ui.components.*

@Composable
internal fun AccountSettings(signedIn: Boolean, go: (String) -> Unit, configure: () -> Unit, logout: () -> Unit) {
    Panel(Modifier.padding(14.dp)) {
        if (signedIn) {
            Action("編輯資料") { go("rename") }
            Action("修改密碼") { go("password") }
        }
        Action("設定共用服務", configure)
        if (signedIn) Action("登出", logout)
    }
}

@Composable
internal fun EditPassword(busy: Boolean, save: (String, String) -> Unit) {
    var old by remember { mutableStateOf("") }
    var next by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PasswordField("原密碼", old) { old = it }
        PasswordField("新密碼（8 至 128 位）", next) { next = it }
        PasswordField("確認新密碼", confirm) { confirm = it }
        if (confirm.isNotEmpty() && next != confirm) Text("兩次輸入的新密碼不同", color = MaterialTheme.colorScheme.error)
        Button(onClick = { save(old, next) },
            enabled = !busy && old.isNotEmpty() && next.length in 8..128 && next == confirm) { Text("儲存") }
    }
}

@Composable
private fun PasswordField(label: String, value: String, change: (String) -> Unit) {
    OutlinedTextField(value, change, Modifier.fillMaxWidth(), singleLine = true,
        visualTransformation = PasswordVisualTransformation(), label = { Text(label) })
}
