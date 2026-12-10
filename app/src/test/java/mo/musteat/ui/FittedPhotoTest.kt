package mo.musteat.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View
import androidx.activity.compose.setContent
import mo.musteat.MainActivity
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import mo.musteat.ui.components.PhotoThumbnail
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FittedPhotoTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test fun portraitPhotoCropsAndReopensInFull() = checkPhoto(50, 200)
    @Test fun widePhotoCropsAndReopensInFull() = checkPhoto(260, 50)

    private fun checkPhoto(w: Int, h: Int) {
        val photo = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(photo)
        val paint = Paint()
        canvas.drawColor(Color.GREEN)
        paint.color = Color.RED
        canvas.drawRect(0f, 0f, if (h > w) w.toFloat() else w / 5f,
            if (h > w) h / 5f else h.toFloat(), paint)
        paint.color = Color.BLUE
        canvas.drawRect(if (h > w) 0f else 4 * w / 5f, if (h > w) 4 * h / 5f else 0f,
            w.toFloat(), h.toFloat(), paint)
        ui.runOnUiThread {
            ui.activity.setContent { Box(Modifier.width(160.dp)) { PhotoThumbnail(photo, "食評相片") } }
        }
        val thumbnail = ui.onNodeWithContentDescription("食評相片")
        thumbnail.assertWidthIsEqualTo(160.dp).assertHeightIsEqualTo(100.dp)
        waitForPhoto(false) { ui.activity.findViewById(android.R.id.content) }
        thumbnail.performClick()
        ui.onNodeWithContentDescription("完整相片").assertIsDisplayed()
        waitForPhoto(true) { ShadowDialog.getLatestDialog()?.window?.decorView }
        ui.onNodeWithContentDescription("關閉").performClick()
        ui.onNodeWithContentDescription("完整相片").assertDoesNotExist()
        thumbnail.assertIsDisplayed()
    }

    private fun waitForPhoto(showEdges: Boolean, view: () -> View?) {
        ui.waitUntil(10_000) {
            ui.runOnIdle {
                val root = view() ?: return@runOnIdle false
                if (root.width == 0 || root.height == 0) return@runOnIdle false
                val sample = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
                root.draw(Canvas(sample))
                val pixels = IntArray(sample.width * sample.height)
                sample.getPixels(pixels, 0, sample.width, 0, 0, sample.width, sample.height)
                sample.recycle()
                Color.GREEN in pixels && (Color.RED in pixels) == showEdges && (Color.BLUE in pixels) == showEdges
            }
        }
    }
}
