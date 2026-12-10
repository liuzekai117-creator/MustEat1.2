package mo.musteat.ui.account

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp

@Composable
internal fun LoginScreen(
    demo: Boolean,
    busy: Boolean,
    errorMessage: String,
    close: () -> Unit,
    submit: (String, String, String, Boolean) -> Unit,
) {
    var register by rememberSaveable { mutableStateOf(false) }
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var nick by rememberSaveable { mutableStateOf("") }
    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            if (register) "建立帳號" else "登入 MUST EAT",
            style = MaterialTheme.typography.headlineMedium,
        )
        if (demo) Text("本機帳號只在這部手機使用。跨裝置使用請先設定共用服務。")
        OutlinedTextField(
            email,
            { email = it.trim() },
            Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("電郵") },
        )
        OutlinedTextField(
            password,
            { password = it },
            Modifier.fillMaxWidth(),
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            label = { Text("密碼（至少 8 位）") },
        )
        if (register)
            OutlinedTextField(
                nick,
                { nick = it.take(30) },
                Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("暱稱") },
            )
        if (errorMessage.isNotBlank()) Text(errorMessage, color = MaterialTheme.colorScheme.error)
        Button(
            onClick = { submit(email, password, nick, register) },
            modifier = Modifier.fillMaxWidth(),
            enabled =
                !busy &&
                    (email.isNotBlank() && password.length in 8..128) &&
                    (!register || nick.isNotBlank()),
        ) {
            Text(if (register) "註冊" else "登入")
        }
        TextButton(enabled = !busy, onClick = { register = !register }) {
            Text(if (register) "已有帳號？登入" else "首次使用？註冊")
        }
        TextButton(onClick = close, enabled = !busy) { Text("返回") }
    }
}
