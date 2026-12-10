package mo.musteat

import android.content.Context
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.AnnotatedString
import androidx.test.core.app.ApplicationProvider
import mo.musteat.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "zh-rTW-w411dp-h891dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CampusUiTest {
    @get:Rule(order = 0)
    val cleanPreferences =
        object : org.junit.rules.ExternalResource() {
            override fun before() {
                val context = ApplicationProvider.getApplicationContext<Context>()
                context.getSharedPreferences("must", Context.MODE_PRIVATE).edit().clear().commit()
            }
        }
    @get:Rule(order = 1) val ui = createAndroidComposeRule<MainActivity>()

    private fun register(nick: String) {
        ui.onNodeWithText("首次使用？註冊").performClick()
        ui.onNodeWithText("電郵").performTextInput("student@example.org")
        ui.onNodeWithText("密碼（至少 8 位）").performTextInput("student-demo-123")
        ui.onNodeWithText("暱稱").performTextInput(nick)
        ui.onNodeWithText("註冊").assertIsEnabled().performClick()
        ui.waitUntil(10000) { ui.onAllNodesWithText("建立帳號").fetchSemanticsNodes().isEmpty() }
    }

    @Test
    fun restaurantButtonStaysBelowBothHomeFilters() {
        val choose = ui.onNodeWithText("選擇餐廳")
        fun topOf(text: String) = ui.onNodeWithText(text).fetchSemanticsNode().boundsInRoot.top
        choose.assertIsDisplayed()
        val original = topOf("選擇餐廳")
        assertTrue(original > topOf("同學推介"))
        ui.onNodeWithText("避雷心得").performClick()
        ui.onNodeWithText("我平時吃得比較清淡，這碗湯對我來說口味有點重，下次想問問能不能少放點辣。").assertExists()
        assertEquals(original, topOf("選擇餐廳"), 1f)
        choose.performClick()
        ui.onNodeWithText("搜尋餐廳或菜名").assertIsDisplayed()
    }

    @Test
    fun likingOlderPostPreservesPositionUntilRefresh() {
        val recent = "我喜歡先把醬汁拌進飯裡，再留幾口白飯配青菜，吃到最後剛剛好。"
        val older = "今天想吃點口味重的，就選了南洋巴打。拍張照片記下來，下次約同學一起試試。"
        ui.onNode(hasText("食評") and hasClickAction()).performClick()
        ui.onNodeWithText("最熱").performClick()
        // Scroll by stable ID, then like the second post. Both start with zero likes.
        val list = ui.onNode(hasScrollAction())
        list.performScrollToKey("sample_nanyang")
        val like = (hasContentDescription("讚好") and hasText("0")) and hasAnyAncestor(hasTestTag("review-sample_nanyang"))
        ui.onNode(like).performScrollTo().performClick()
        register("測試同學")
        list.performScrollToKey("sample_nanyang")
        ui.onNode(hasContentDescription("取消讚好") and hasText("1")).assertExists()
        list.performScrollToIndex(0)
        val firstSlot = ui.onNodeWithTag("review-sample_bbq").getUnclippedBoundsInRoot().top
        ui.onNodeWithText(recent).assertIsDisplayed()
        ui.onNodeWithText("刷新").performClick()
        ui.onNodeWithText(older).assertIsDisplayed()
        assertEquals(
            firstSlot,
            ui.onNodeWithTag("review-sample_nanyang").getUnclippedBoundsInRoot().top,
        )
    }

    @Test
    fun searchByDishAndCommentOnItsReview() {
        ui.onNodeWithText("選擇餐廳").performClick()
        val search = ui.onNode(hasSetTextAction())
        for (term in listOf("红", "红烧", "红烧牛肉面", "紅燒牛肉麵", "牛肉")) {
            search.performTextReplacement(term)
            ui.onNodeWithText("相關菜品").assertIsDisplayed()
            ui.onNodeWithText("小倆口").assertExists()
        }
        ui.onNode(hasText("紅燒牛肉麵") and hasText("小倆口") and hasClickAction()).performClick()
        ui.onNodeWithText("菜品食評").assertIsDisplayed()
        ui.onNodeWithText("寫食評").performClick()
        register("同學")
        ui.onNodeWithText("今天吃了什麼？").performTextInput("牛肉麵食評")
        ui.onNodeWithText("發佈").performClick()
        ui.onNodeWithText("刷新").performClick()
        val context = ApplicationProvider.getApplicationContext<Context>()
        val reviewId = Store(context).initial().rows("posts").first { it.s("body") == "牛肉麵食評" }.s("id")
        val mine = hasAnyAncestor(hasTestTag("review-" + reviewId))
        ui.onNode(hasText("小倆口 · 紅燒牛肉麵 ›") and mine).performClick()
        ui.onNodeWithText("牛肉麵食評").assertExists()
        ui.onNode(hasContentDescription("留言") and hasText("0") and mine).performScrollTo().performClick()
        ui.onNodeWithText("留言").performTextInput("下次想試")
        ui.onNodeWithText("食評與留言").assertIsDisplayed()
        ui.onNodeWithText("送出").assertIsDisplayed().performClick()
        ui.onNodeWithText("留言 1").assertExists()
        ui.onNodeWithText("下次想試").assertExists()
        val saved = Store(context).initial().rows("posts").first { it.s("body") == "牛肉麵食評" }
        val comment = saved.rows("comments").single()
        assertTrue(comment.optLong("created") > 0)
        assertEquals(Store(context).uid, comment.s("uid"))
        val time = java.text.SimpleDateFormat("MM/dd HH:mm", java.util.Locale.TRADITIONAL_CHINESE)
            .format(java.util.Date(comment.optLong("created") * 1000))
        ui.onNode(hasText(time) and hasAnyAncestor(hasTestTag("comment-" + comment.s("id")))).assertExists()
        ui.onNodeWithText("刪除").performScrollTo().performClick()
        ui.onNodeWithText("確定要刪除這則留言嗎？").assertIsDisplayed()
        ui.onNodeWithText("取消").performClick()
        ui.onNodeWithText("留言 1").assertExists()
        ui.onNodeWithText("刪除").performScrollTo().performClick()
        ui.onNodeWithText("確認刪除").performClick()
        ui.onNodeWithText("下次想試").assertDoesNotExist()
        ui.onNode(hasText("留言 0") and mine).assertExists()
        ui.onNodeWithContentDescription("返回").performClick()
        ui.onNode(hasContentDescription("留言") and hasText("0") and mine).assertExists()
    }

    @Test
    fun dishPreviewShowsTwoOpinionsAndMenuBackReturnsToShop() {
        ui.onNodeWithText("選擇餐廳").performClick()
        ui.onNodeWithText("小倆口  ›").performClick()
        ui.onNodeWithText("同學怎麼說").assertIsDisplayed()
        ui.onNodeWithText("2 推 · 1 雷").assertDoesNotExist()
        ui.onNodeWithText("查看全部 3 篇食評  ›").performScrollTo().performClick()
        ui.onNodeWithText("同學食評 · 3 篇").assertIsDisplayed()
        ui.onNodeWithContentDescription("返回").performClick()
        ui.onNodeWithText("查看菜單").performClick()
        ui.onNodeWithText("3 篇食評").assertIsDisplayed()
        ui.onNodeWithText("紅燒牛肉麵").performClick()
        ui.onNodeWithContentDescription("返回").performClick()
        ui.onNodeWithText("菜單").assertIsDisplayed()
        ui.onNodeWithContentDescription("返回").performClick()
        ui.onNodeWithText("推薦最多").assertIsDisplayed()
    }

    @Test
    fun priceReportAndRecommendationLinkToTheReviewedDish() {
        ui.onNodeWithText("選擇餐廳").performClick()
        ui.onNodeWithText("小倆口  ›").performClick()
        ui.onNodeWithText("查看菜單").performClick()
        ui.onNodeWithText("菜單").assertIsDisplayed()
        ui.onNodeWithText("紅燒牛肉麵").performClick()
        ui.onNodeWithText("菜品食評").assertIsDisplayed()
        ui.onNodeWithText("寫食評").performClick()
        register("試菜同學")
        ui.onNodeWithText("今天吃了什麼？").performTextInput("今日加底")
        ui.onNodeWithText("實付價格（MOP，選填）").performScrollTo().performTextInput("48")
        ui.onNodeWithText("推薦").performScrollTo().performClick()
        ui.onNodeWithText("發佈").performClick()
        ui.onNodeWithText("有新食評，點擊刷新").performClick()
        ui.onNodeWithText("今日加底").assertExists()
        ui.onNodeWithText("首頁").performClick()
        ui.onNodeWithText("選擇餐廳").performClick()
        ui.onNodeWithText("小倆口  ›").performClick()
        ui.onNodeWithText("推薦最多").performClick()
        ui.onNodeWithText("MOP 42").assertIsDisplayed()
        ui.onNodeWithText("最近實付 MOP 48").assertIsDisplayed()
        ui.onNodeWithText("今日加底").assertExists()
    }

    @Test
    fun deleteOwnReviewRequiresConfirmationAndRemovesItFromFeed() {
        val body = "刪除食評測試"
        ui.onNode(hasText("食評") and hasClickAction()).performClick()
        ui.onNodeWithText("刪除").assertDoesNotExist()
        ui.onNodeWithText("寫食評").performClick()
        register("同學")
        ui.onNodeWithText("今天吃了什麼？").performTextInput(body)
        ui.onNodeWithText("推薦").performScrollTo().performClick()
        ui.onNodeWithText("發佈").performClick()
        ui.onNodeWithText("刷新").performClick()
        ui.onNodeWithText(body).assertExists()
        ui.onNodeWithText("首頁").performClick()
        ui.onNodeWithText(body).assertExists()
        ui.onNodeWithText("我的", useUnmergedTree = true).performClick()
        ui.onNodeWithText("刪除").performScrollTo().performClick()
        ui.onNodeWithText("取消").performClick()
        ui.onNodeWithText(body).assertExists()
        ui.onNodeWithText("刪除").performClick()
        ui.onNodeWithText("確認刪除").performClick()
        ui.onNodeWithText(body).assertDoesNotExist()
        ui.onNode(hasText("食評") and hasClickAction()).performClick()
        ui.onNodeWithText(body).assertDoesNotExist()
        ui.onNodeWithText("首頁").performClick()
        ui.onNodeWithText(body).assertDoesNotExist()
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertTrue(Store(context).initial().rows("posts").none { it.s("body") == body })
    }

    @Test
    fun shopOnlySampleAppearsBelowDishReviewsAndOpensDiscussion() {
        val sample = "我喜歡先把醬汁拌進飯裡，再留幾口白飯配青菜，吃到最後剛剛好。"
        ui.onNodeWithText("選擇餐廳").performClick()
        ui.onNode(hasSetTextAction()).performTextInput("至尊燒味")
        ui.onNodeWithText("至尊燒味  ›").performClick()
        val list = ui.onNode(SemanticsMatcher.keyIsDefined(
            androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange))
        list.performScrollToNode(hasText(sample))
        ui.onNodeWithText("檔口綜合評價").assertIsDisplayed()
        ui.onNodeWithText(sample).performClick()
        ui.onNodeWithText("食評與留言").assertIsDisplayed()
        ui.onNodeWithContentDescription("返回").performClick()
        ui.onNodeWithContentDescription("返回").performClick()
        ui.onNode(hasSetTextAction()).performTextReplacement("香江冰室")
        ui.onNodeWithText("香江冰室  ›").performClick()
        ui.onNodeWithText("暫時沒有菜品食評").assertExists()
        ui.onNodeWithText("檔口綜合評價").assertDoesNotExist()
    }

    @Test
    fun homeProfileAndRestaurantIndexUsePaperStatusBar() {
        fun checkStatus() {
            ui.runOnIdle {
                val window = ui.activity.window
                val controller = androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
                assertTrue(controller.isAppearanceLightStatusBars)
                assertEquals(android.graphics.Color.rgb(249, 242, 232),
                    window.statusBarColor)
            }
        }
        checkStatus()
        ui.onNodeWithText("我的").performClick()
        ui.onNodeWithText("訪客").assertIsDisplayed()
        ui.onNodeWithText("MUST EAT").assertDoesNotExist()
        ui.onNodeWithContentDescription("帳號與設定").assertHasClickAction()
        checkStatus()
        ui.onNodeWithText("首頁").performClick()
        checkStatus()
        ui.onNodeWithText("選擇餐廳").performClick()
        ui.onNodeWithText("查看檔口菜單").assertIsDisplayed()
        checkStatus()
    }

    @Test
    fun invalidServiceKeepsLocalMode() {
        ui.onNodeWithText("我的").performClick()
        ui.onNodeWithContentDescription("帳號與設定").performClick()
        ui.onNodeWithText("設定共用服務").performClick()
        ui.onNodeWithText("服務網址").performTextInput("http://food.example.edu")
        ui.onNodeWithText("儲存").performClick()
        ui.onNodeWithText("請輸入完整的 HTTPS 服務網址").assertIsDisplayed()
        ui.onNodeWithText("取消").performClick()
        ui.onNodeWithText("帳號與設定").assertIsDisplayed()
    }

    @Test
    fun bookmarkedReviewAppearsInProfileAndCanBeRemoved() {
        ui.onNode(hasText("食評") and hasClickAction()).performClick()
        val card = hasAnyAncestor(hasTestTag("review-sample_bbq"))
        ui.onNode(hasContentDescription("收藏食評") and card).performScrollTo().performClick()
        register("晴晴")
        ui.onNode(hasContentDescription("取消收藏") and card).assertExists()
        ui.onNode(hasText("我的") and hasClickAction()).performClick()
        ui.onNodeWithText("你還沒有發表食評。").assertExists()
        ui.onNodeWithText("我的收藏").performClick()
        ui.onNodeWithTag("review-sample_bbq").assertExists()
        ui.onNode(hasContentDescription("取消收藏") and card).performScrollTo().performClick()
        ui.onNodeWithText("收藏的食評會顯示在這裡。").assertExists()
        ui.onNodeWithText("編輯資料").performClick()
        ui.onNodeWithText("暱稱").performTextReplacement("小晴")
        ui.onNodeWithText("儲存").performClick()
        ui.waitUntil(10000) { ui.onAllNodesWithText("小晴").fetchSemanticsNodes().isNotEmpty() &&
            ui.onAllNodesWithText("儲存").fetchSemanticsNodes().isEmpty() }
        ui.onNodeWithContentDescription("帳號與設定").performClick()
        ui.onNodeWithText("修改密碼").performClick()
        ui.onNodeWithText("原密碼").assertExists()
        ui.onNodeWithText("確認新密碼").assertExists()
    }

    @Test
    fun guestCanDrawAndReachDish() {
        ui.onNodeWithContentDescription("今日食咩？點擊抽菜").performClick()
        ui.onNodeWithText("50").performClick()
        ui.onNodeWithText("換一道").performClick()
        ui.onNodeWithText("查看該菜食評").performClick()
        ui.onNodeWithText("寫食評").assertExists()
    }

    @Test
    fun loginResumesPostingAndKeepsFreePostInFeed() {
        ui.onNode(hasText("食評") and hasClickAction()).performClick()
        ui.onNodeWithText("寫食評").performClick()
        register("校園同學")
        ui.onNodeWithText("今天吃了什麼？").performSemanticsAction(SemanticsActions.SetText) {
            it(AnnotatedString("下課後的午餐記錄"))
        }
        ui.onNodeWithText("發佈").performClick()
        ui.onNodeWithText("下課後的午餐記錄").assertDoesNotExist()
        ui.onNodeWithText("刷新").performClick()
        ui.onNodeWithText("下課後的午餐記錄").assertExists()
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val post = Store(ctx).initial().rows("posts").first { it.s("body") == "下課後的午餐記錄" }
        check(post.s("tag").isEmpty() && post.s("dish").isEmpty() && post.s("shop").isEmpty())
    }
}
