package mo.musteat.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.material.icons.filled.Edit
import androidx.compose.ui.Alignment
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import mo.musteat.data.*
import mo.musteat.ui.account.*
import mo.musteat.ui.components.*
import mo.musteat.ui.home.*
import mo.musteat.ui.restaurants.*
import mo.musteat.ui.reviews.*
import org.json.JSONObject

private data class DeleteTarget(val post: String, val comment: String? = null) : java.io.Serializable

@Composable
internal fun MustEatApp(model: CampusModel) {
    val store = model.store
    val state = model.state
    val stack =
        rememberSaveable(
            saver =
                listSaver(
                    save = { paths: androidx.compose.runtime.snapshots.SnapshotStateList<String> ->
                        paths.toList()
                    },
                    restore = { paths -> paths.toMutableStateList() },
                )
        ) {
            mutableStateListOf("home")
        }
    val page = stack.last()
    var profileTab by rememberSaveable(store.uid, store.endpoint) { mutableStateOf("我的食評") }
    val feedList = rememberLazyListState()
    fun go(p: String) {
        if (p != page) stack.add(p)
    }
    fun tab(p: String) {
        stack.clear()
        stack.add(p)
    }
    fun back() {
        if (stack.size > 1) stack.removeAt(stack.lastIndex) else tab("home")
    }
    var mood by rememberSaveable { mutableStateOf("同學推介") }
    var order by rememberSaveable { mutableStateOf("最新") }
    var query by rememberSaveable { mutableStateOf("") }
    var reply by rememberSaveable { mutableStateOf("") }
    var replyId by remember { mutableStateOf(uuid()) }
    var auth by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<(() -> Unit)?>(null) }
    var config by remember { mutableStateOf(false) }
    var serverVersion by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var warning by remember { mutableStateOf("") }
    var deleteTarget by rememberSaveable { mutableStateOf<DeleteTarget?>(null) }
    var dialogError by remember { mutableStateOf("") }
    var drawing by rememberSaveable { mutableStateOf(false) }
    var drawnId by rememberSaveable { mutableStateOf("") }
    var budget by rememberSaveable { mutableIntStateOf(0) }
    var skipCaution by rememberSaveable { mutableStateOf(false) }
    val used = remember { mutableSetOf<String>() }
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val gate = remember { Mutex() }
    fun runJob(onSuccess: () -> Unit = {}, work: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            var succeeded = false
            try {
                gate.withLock { work() }
                succeeded = true
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                val message = e.localizedMessage ?: "操作失敗，請重試"
                if (auth || config) dialogError = message
                else scope.launch { snack.showSnackbar(message) }
            } finally {
                busy = false
            }
            if (succeeded) onSuccess()
        }
    }
    suspend fun syncData(updateRanking: Boolean = false) {
        model.sync(updateRanking)
        warning = ""
    }
    fun gated(action: () -> Unit) {
        if (store.uid.isEmpty()) {
            pending = action
            dialogError = ""
            auth = true
        } else action()
    }
    fun compose(shop: String = "", dish: String = "") {
        gated { go("write/$shop/$dish") }
    }
    fun openPost(id: String) {
        reply = ""
        replyId = uuid()
        go("post/$id")
    }
    LaunchedEffect(serverVersion) {
        while (true) {
            try {
                gate.withLock { syncData() }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                warning = "連線失敗 · 點此重試"
            }
            if (store.demo) break
            delay(12000)
        }
    }
    val shops = remember(state) { state.rows("shops") }
    val dishes = remember(state) { state.rows("dishes") }
    val posts = remember(state) { state.rows("posts").sortedByDescending { it.optLong("created") } }
    val myPosts = posts.filter { store.uid.isNotBlank() && it.s("uid") == store.uid }
    val savedPosts = posts.filter { store.uid.isNotBlank() && it.optBoolean("saved") }
    val postsById = remember(state) { posts.associateBy { it.s("id") } }
    fun shopName(id: String) = shops.find { it.s("id") == id }?.s("name").orEmpty()
    fun dishName(id: String) = dishes.find { it.s("id") == id }?.s("name").orEmpty()
    val feedback = remember(posts) { DishFeedback.collect(posts) }
    val candidates = remember(dishes, feedback, budget, skipCaution) {
        eligibleDishes(dishes, feedback, budget, skipCaution)
    }
    fun roll() {
        var pool = candidates.filter { it.s("id") !in used }
        if (pool.isEmpty()) {
            used.removeAll(candidates.map { it.s("id") }.toSet())
            pool = candidates.filter { it.s("id") != drawnId }.ifEmpty { candidates }
        }
        drawnId = pool.randomOrNull()?.s("id").orEmpty()
        if (drawnId.isNotBlank()) used.add(drawnId)
    }
    LaunchedEffect(drawing, candidates) {
        if (drawing && candidates.none { it.s("id") == drawnId }) roll()
    }
    fun refreshFeed() = runJob {
        syncData(updateRanking = true)
        if (stack.last() == "feed" && !auth) feedList.scrollToItem(0)
    }
    BackHandler(enabled = stack.size > 1 || page != "home") { back() }
    val postId = page.takeIf { it.startsWith("post/") }?.substringAfter('/')
    val route = page.substringBefore('/')
    val placeId = page.substringAfter('/', "")
    val activeDish = if (route == "dish") dishes.find { it.s("id") == placeId } else null
    val shopId = when (route) {
        "shop", "menu" -> placeId
        "dish" -> activeDish?.s("shop")
        else -> null
    }
    val activeShop = shops.find { it.s("id") == shopId }
    val secondaryTitle = when {
        auth || config -> null
        page == "account" -> "帳號與設定"
        page == "rename" -> null
        page == "password" -> "修改密碼"
        postId != null -> "食評與留言"
        route == "shop" -> activeShop?.s("name") ?: "檔口詳情"
        route == "menu" -> "菜單"
        route == "dish" -> "菜品食評"
        else -> null
    }
    CampusScaffold(
        if (config) "settings" else if (auth) "login" else page, !auth && !config && stack.size > 1, !auth && !config, snack, ::back, ::tab,
        secondaryTitle = secondaryTitle,
        titleAction = {
            if (!config && !auth && ((route == "shop" && activeShop != null) || activeDish != null)) {
                Button(onClick = { compose(shopId.orEmpty(), activeDish?.s("id").orEmpty()) },
                    shape = Round, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)) {
                    Icon(androidx.compose.material.icons.Icons.Filled.Edit, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("寫食評")
                }
            }
        },
        replyBar = {
            if (!auth && postId != null && postId in postsById) {
                CommentBar(reply, { reply = it.take(500) }, busy) {
                    gated {
                        runJob {
                            store.mutate("/comment", obj("post" to postId, "body" to reply, "id" to replyId))
                            reply = ""
                            replyId = uuid()
                            syncData()
                        }
                    }
                }
            }
        },
    ) { insets ->
        Column(Modifier.fillMaxSize().paper().padding(insets)) {
            if (config) {
                var value by rememberSaveable { mutableStateOf(store.endpoint) }
                var verified by remember { mutableStateOf<String?>(null) }
                BackHandler { if (!busy) config = false }
                Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Heading("設定共用服務")
                    Text("本機食評只儲存在這部手機，切換至共用服務後不會自動上傳。")
                    Text("輸入小組的 HTTPS 網址；留空可返回本機體驗。")
                    OutlinedTextField(value, { value = it; verified = null; dialogError = "" },
                        modifier = Modifier.fillMaxWidth(), singleLine = true, enabled = !busy,
                        label = { Text("服務網址") }, placeholder = { Text("https://food.example.edu") })
                    OutlinedButton(enabled = value.isNotBlank() && !busy, onClick = {
                        verified = null
                        dialogError = ""
                        runJob { verified = checkService(value) }
                    }) { Text(if (busy) "連線中…" else "測試連線") }
                    if (dialogError.isNotBlank()) Text(dialogError, color = MaterialTheme.colorScheme.error)
                    else if (verified != null) Text("連線成功，可以儲存此服務。")
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        TextButton(enabled = !busy, onClick = { config = false }) { Text("取消") }
                        Button(enabled = !busy, onClick = {
                            runJob {
                                val address = serviceAddress(value)
                                if (address.isNotEmpty() && verified != address) checkService(address)
                                model.configure(address)
                                config = false
                                serverVersion++
                                tab("me")
                            }
                        }) { Text("儲存") }
                    }
                }
                return@Column
            }
            if (auth) {
                BackHandler {
                    if (!busy) {
                        auth = false
                        pending = null
                    }
                }
                LoginScreen(
                    store.demo,
                    busy,
                    dialogError,
                    {
                        auth = false
                        pending = null
                    },
                ) { email, password, nick, reg ->
                    runJob(
                        onSuccess = {
                            auth = false
                            val action = pending
                            pending = null
                            action?.invoke()
                        }
                    ) {
                        store.login(email, password, nick, reg)
                        model.resetSession()
                        syncData()
                    }
                }
                return@Column
            }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (warning.isNotBlank())
                Action(warning) { runJob { syncData(updateRanking = page == "feed") } }
            key(page) {
                val parts = page.split('/')
                val id = parts.getOrElse(1) { "" }
                val displayed =
                    when (parts[0]) {
                        "home" -> posts.filter { it.s("tag") == if (mood == "同學推介") "推薦" else "避雷" }
                        "feed" -> model.ranking?.visible(order == "最熱", postsById).orEmpty()
                        "dish" -> posts.filter { it.s("dish") == id }
                        "me" -> if (profileTab == "我的收藏") savedPosts else myPosts
                        "post" -> posts.filter { it.s("id") == id }
                        else -> emptyList()
                    }
                if (page == "account") {
                    AccountSettings(store.uid.isNotEmpty(), ::go, configure = {
                        dialogError = ""
                        config = true
                    }, logout = {
                        runJob {
                            store.logout()
                            model.resetSession()
                            tab("me")
                            syncData()
                        }
                    })
                } else if (page == "rename") {
                    ProfileEditor(store.name, store.avatar(state, store.uid), busy, ::back) { nick, picture ->
                        runJob {
                            store.rename(nick, picture)
                            back()
                            syncData()
                            scope.launch { snack.showSnackbar("個人資料已更新") }
                        }
                    }
                } else if (page == "password") {
                    EditPassword(busy) { first, next ->
                        runJob {
                            store.changePassword(first, next)
                            back()
                            scope.launch { snack.showSnackbar("已儲存變更") }
                            syncData()
                        }
                    }
                } else if (parts[0] == "write") {
                    Composer(store, shops, dishes, id, parts.getOrElse(2) { "" }, busy, ::back) { data ->
                        runJob {
                            store.mutate("/post", data)
                            tab("feed")
                            order = "最新"
                            syncData()
                            scope.launch { snack.showSnackbar("已發佈，點「刷新」查看新食評") }
                        }
                    }
                } else FeedRefreshLayout(page == "feed", ::refreshFeed) {
                    LazyColumn(
                        state = if (page == "feed") feedList else rememberLazyListState(),
                        contentPadding = if (page == "home") PaddingValues(bottom = 12.dp) else PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(if (route == "menu") 0.dp else 12.dp),
                    ) {
                        when (parts[0]) {
                            "home" ->
                                homeHeader(mood, { mood = it }, { drawing = true; roll() }) {
                                    query = ""
                                    go("shops")
                                }
                            "feed" ->
                                feedHeader(
                                    order,
                                    {
                                        order = it
                                        scope.launch { feedList.scrollToItem(0) }
                                    },
                                    busy,
                                    ::refreshFeed,
                                    model.ranking?.hasNew(postsById.keys) == true,
                                    { compose() },
                                )
                            "shops" ->
                                restaurantIndex(
                                    store,
                                    shops,
                                    dishes,
                                    query,
                                    { query = it },
                                    { go("shop/$it") },
                                    { go("dish/$it") },
                                    ::back,
                                )
                            "shop" -> if (activeShop != null) {
                                restaurantDetail(store, activeShop, dishes.filter { it.s("shop") == id },
                                    posts.filter { it.s("shop") == id }, feedback, { go("menu/$id") },
                                    { go("dish/$it") }, ::openPost)
                            } else item { Text("暫時找不到這個檔口。") }
                            "menu" -> if (activeShop != null) {
                                restaurantMenu(activeShop, dishes.filter { it.s("shop") == id }, feedback) { go("dish/$it") }
                            } else item { Text("暫時找不到這個檔口。") }
                            "dish" -> if (activeDish != null) {
                                dishHeader(store, activeDish, activeShop, displayed, feedback[id] ?: DishFeedback())
                            } else item { Text("暫時找不到這道菜。") }
                            "me" -> {
                                profileHeader(store, store.avatar(state, store.uid), myPosts.size,
                                    myPosts.sumOf { it.optInt("likes") - (if (it.optBoolean("liked")) 1 else 0) },
                                    savedPosts.size, profileTab, { profileTab = it },
                                    edit = { if (store.uid.isEmpty()) gated {} else go("rename") },
                                    settings = { go("account") })
                                if (displayed.isEmpty()) item {
                                    Text(if (profileTab == "我的收藏") "收藏的食評會顯示在這裡。" else "你還沒有發表食評。",
                                        modifier = Modifier.padding(12.dp), color = Muted)
                                }
                            }
                            "post" -> if (displayed.isEmpty()) item { Text("這篇食評已不存在。") }
                        }
                        if (displayed.isEmpty() && (page in listOf("home", "feed") || activeDish != null)) {
                            item {
                                Panel {
                                    Text("這裡還沒有食評。")
                                    Action("寫第一篇") {
                                        if (activeDish != null)
                                            compose(activeDish.s("shop"), id)
                                        else compose()
                                    }
                                }
                            }
                        }
                        items(displayed, key = { it.s("id") }) { p ->
                            val pid = p.s("id")

                            if (page == "home") {
                                HomeReview(store, p, shops, dishes) { openPost(pid) }
                            } else ReviewCard(
                                store,
                                p,
                                ::shopName,
                                ::dishName,
                                ::go,
                                avatar = store.avatar(state, p.s("uid")),
                                surface = when (route) {
                                    "dish" -> ReviewSurface.Dish
                                    "me" -> ReviewSurface.Profile
                                    else -> ReviewSurface.Feed
                                },
                                onBookmark = {
                                    gated {
                                        runJob {
                                            val current = model.state.rows("posts").firstOrNull { it.s("id") == pid }
                                            if (current != null) store.mutate("/bookmark",
                                                obj("post" to pid, "saved" to !current.optBoolean("saved")))
                                            syncData()
                                        }
                                    }
                                },
                                onLike = {
                                    gated {
                                        runJob {
                                            store.mutate(
                                                "/like",
                                                obj(
                                                    "post" to pid,
                                                    "liked" to !(model.state.rows("posts").find { it.s("id") == pid }?.optBoolean("liked") ?: false),
                                                ),
                                            )
                                            syncData()
                                        }
                                    }
                                },
                                openComments = { if (parts[0] != "post") openPost(pid) },
                                onDelete = if (page == "me" && store.uid.isNotEmpty() && store.uid == p.s("uid"))
                                    ({ deleteTarget = DeleteTarget(pid) }) else null,
                            )
                        }
                        if (postId != null) {
                            val comments = postsById[postId]?.rows("comments").orEmpty()
                            items(comments, key = { "comment/" + it.s("id") }) { comment ->
                                CommentRow(comment, store.avatar(state, comment.s("uid")), onDelete = if (store.ownsComment(comment))
                                    ({ deleteTarget = DeleteTarget(postId, comment.s("id")) }) else null)
                            }
                        }
                    }
                }
            }
        }
    }
    deleteTarget?.let { target ->
        val isPost = target.comment == null
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(if (isPost) "確定要刪除這篇食評嗎？" else "確定要刪除這則留言嗎？") },
            text = { Text(if (isPost) "這篇食評、相片及所有留言將一併刪除。" else "刪除後無法復原。") },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("取消") } },
            confirmButton = {
                TextButton(enabled = !busy, onClick = {
                    deleteTarget = null
                    runJob {
                        model.delete(target.post, target.comment)
                        scope.launch { snack.showSnackbar(if (isPost) "已刪除食評" else "已刪除留言") }
                    }
                }) { Text("確認刪除", color = MaterialTheme.colorScheme.error) }
            },
        )
    }
    if (drawing) {
        val dish = candidates.firstOrNull { it.s("id") == drawnId }
        AlertDialog(
            onDismissRequest = { drawing = false },
            title = { Text("今日食咩？") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("預算上限（MOP）")
                    Choice(listOf("不限", "40", "50", "60"), if (budget == 0) "不限" else budget.toString()) {
                        budget = it.toIntOrNull() ?: 0
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("排除避雷菜", Modifier.weight(1f))
                        Switch(checked = skipCaution, onCheckedChange = { skipCaution = it })
                    }
                    if (dish != null) {
                        val stats = feedback[drawnId] ?: DishFeedback()
                        Heading(dish.s("name"))
                        Text(shopName(dish.s("shop")))
                        val prices = stats.prices(dish)
                        if (prices.isNotBlank()) Text(prices)
                        Text(stats.summary)
                    } else if (candidates.isEmpty()) Text("暫時沒有符合條件的菜式")
                }
            },
            confirmButton = {
                if (dish != null) Action("查看該菜食評") {
                    drawing = false
                    go("dish/" + dish.s("id"))
                } else Action("放寬條件") { budget = 0; skipCaution = false }
            },
            dismissButton = { if (dish != null) Action("換一道") { roll() } },
        )
    }
}
