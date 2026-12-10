package mo.musteat.ui.components

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun CampusScaffold(
    page: String,
    showBack: Boolean,
    showTabs: Boolean,
    snack: SnackbarHostState,
    back: () -> Unit,
    tab: (String) -> Unit,
    secondaryTitle: String?,
    titleAction: @Composable () -> Unit,
    replyBar: @Composable () -> Unit,
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        containerColor = Paper,
        snackbarHost = { SnackbarHost(snack) },
        topBar = {
            if (secondaryTitle != null) {
                Row(Modifier.fillMaxWidth().paper().heightIn(min = 56.dp).padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    BackButton(back)
                    Text(secondaryTitle, Modifier.weight(1f), color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    titleAction()
                }
            } else if (!showTabs || page.substringBefore('/') !in listOf("home", "feed", "shops", "write", "me", "rename")) Row(
                Modifier.fillMaxWidth()
                    .paper()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (showBack) BackButton(back)
                Text(
                    "MUST EAT",
                    Modifier.weight(1f),
                    color = Blue,
                    fontWeight = FontWeight.Black,
                    fontSize = 27.sp,
                )
                Text("O座 · 廚藝天地", color = Ink, fontSize = 13.sp)
            }
        },
        bottomBar = {
            replyBar()
            if (showTabs && page in listOf("home", "feed", "me"))
                NavigationBar(containerColor = CardPaper, tonalElevation = 0.dp) {
                    listOf(
                            Triple("home", Icons.Filled.Home, "首頁"),
                            Triple("feed", Icons.Filled.Edit, "食評"),
                            Triple("me", Icons.Filled.Person, "我的"),
                        )
                        .forEach { (id, icon, label) ->
                            NavigationBarItem(
                                selected = page == id,
                                onClick = { tab(id) },
                                icon = {
                                    if (id == "feed") Icon(androidx.compose.ui.res.painterResource(mo.musteat.R.drawable.ic_comment), null, Modifier.size(24.dp))
                                    else Icon(icon, contentDescription = null)
                                },
                                colors = NavigationBarItemDefaults.colors(selectedIconColor = Blue, selectedTextColor = Blue, unselectedIconColor = Muted, unselectedTextColor = Muted, indicatorColor = CardPaper),
                                label = { Text(label) },
                            )
                        }
                }
        },
        content = content,
    )
}
