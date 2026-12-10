package mo.musteat.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.Font
import androidx.compose.material3.Typography
import mo.musteat.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.random.Random

internal val Blue = Color(0xFF134CAF)
internal val Ink = Color(0xFF412B1E)
internal val Muted = Color(0xFF705D4F)
internal val Paper = Color(0xFFF9F2E8)
internal val CardPaper = Color(0xFFFFFAF3)
internal val Biscuit = Color(0xFFF4E5CF)
internal val Oat = Color(0xFFE8D8C2)
internal val Caramel = Color(0xFF976023)
internal val Honey = Color(0xFFCA934A)
internal val Round = RoundedCornerShape(18.dp)
internal val DisplayFace = FontFamily(Font(R.font.huninn))
internal val PaperTypography = Typography().run {
    copy(
        displayLarge = displayLarge.copy(fontFamily = DisplayFace),
        displayMedium = displayMedium.copy(fontFamily = DisplayFace),
        displaySmall = displaySmall.copy(fontFamily = DisplayFace),
        headlineLarge = headlineLarge.copy(fontFamily = DisplayFace),
        headlineMedium = headlineMedium.copy(fontFamily = DisplayFace),
        headlineSmall = headlineSmall.copy(fontFamily = DisplayFace),
        titleLarge = titleLarge.copy(fontFamily = DisplayFace),
        titleMedium = titleMedium.copy(fontFamily = DisplayFace),
        titleSmall = titleSmall.copy(fontFamily = DisplayFace),
        bodyLarge = bodyLarge.copy(fontFamily = DisplayFace),
        bodyMedium = bodyMedium.copy(fontFamily = DisplayFace),
        bodySmall = bodySmall.copy(fontFamily = DisplayFace),
        labelLarge = labelLarge.copy(fontFamily = DisplayFace),
        labelMedium = labelMedium.copy(fontFamily = DisplayFace),
        labelSmall = labelSmall.copy(fontFamily = DisplayFace),
    )
}

// A small repeating alpha tile adds paper grain without allocating a full-screen bitmap.
private val grain by lazy {
    val random = Random(42)
    val pixels = IntArray(96 * 96) {
        android.graphics.Color.argb(random.nextInt(0, 13), 100, 73, 42)
    }
    val tile = Bitmap.createBitmap(pixels, 96, 96, Bitmap.Config.ARGB_8888).asImageBitmap()
    ShaderBrush(ImageShader(tile, TileMode.Repeated, TileMode.Repeated))
}

internal fun Modifier.paper(color: Color = Paper) = background(color).drawWithCache {
    onDrawBehind { drawRect(grain) }
}

internal fun Modifier.paperCard(shape: RoundedCornerShape = Round) =
    shadow(2.dp, shape).clip(shape).paper(CardPaper).border(1.dp, Color.White.copy(alpha = .8f), shape)

@Composable
internal fun PageTitle(text: String) {
    Text(text, color = Ink, fontFamily = DisplayFace, fontSize = 32.sp, lineHeight = 41.sp,
        fontWeight = FontWeight.Black)
}
