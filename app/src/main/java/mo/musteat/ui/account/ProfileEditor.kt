package mo.musteat.ui.account

import android.graphics.Bitmap
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil.imageLoader
import coil.request.ImageRequest
import coil.size.Precision
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.CancellationException
import kotlin.math.roundToInt
import mo.musteat.ui.components.*

internal fun avatarRegion(w: Int, h: Int, zoom: Float, x: Float, y: Float): Rect {
    val side = (minOf(w,h) / zoom).roundToInt().coerceIn(1,minOf(w,h))
    val left = ((w-side)*x.coerceIn(0f,1f)).roundToInt()
    val top = ((h-side)*y.coerceIn(0f,1f)).roundToInt()
    return Rect(left, top, left+side, top+side)
}

private fun thumbnail(bitmap: Bitmap, region: Rect): ByteArray {
    val out = Bitmap.createBitmap(320,320,Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(out)
    canvas.drawColor(android.graphics.Color.WHITE)
    canvas.drawBitmap(bitmap, region, RectF(0f,0f,320f,320f), android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG))
    return ByteArrayOutputStream().use {
        out.compress(Bitmap.CompressFormat.JPEG, 88, it)
        out.recycle()
        it.toByteArray()
    }
}

@Composable
internal fun ProfileEditor(name: String, avatar: String, busy: Boolean, back: () -> Unit,
                          save: (String, ByteArray?) -> Unit) {
    val context = LocalContext.current
    var nick by rememberSaveable { mutableStateOf(name) }
    var uri by rememberSaveable { mutableStateOf<String?>(null) }
    var reset by rememberSaveable { mutableStateOf(false) }
    var zoom by rememberSaveable(uri) { mutableFloatStateOf(1f) }
    var x by rememberSaveable(uri) { mutableFloatStateOf(.5f) }
    var y by rememberSaveable(uri) { mutableFloatStateOf(.5f) }
    var menu by remember { mutableStateOf(false) }
    var discard by remember { mutableStateOf(false) }
    var bitmap by remember(uri) { mutableStateOf<Bitmap?>(null) }
    var failed by remember(uri) { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { result ->
        if (result != null) {
            uri = result.toString()
            reset = false
        }
    }
    LaunchedEffect(uri) {
        val input = uri ?: return@LaunchedEffect
        try {
            val request = ImageRequest.Builder(context).data(Uri.parse(input)).size(1280,1280)
                .allowHardware(false).precision(Precision.EXACT).build()
            bitmap = (context.imageLoader.execute(request).drawable as? BitmapDrawable)?.bitmap
            failed = bitmap == null
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { failed = true }
    }
    val dirty = nick.trim() != name || uri != null || (reset && avatar.isNotEmpty())
    fun leave() {
        if (!busy) { if (dirty) discard = true else back() }
    }
    BackHandler { leave() }
    Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BackButton { leave() }
            Heading("編輯資料")
        }
        Panel {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                val source = bitmap
                Box(contentAlignment = Alignment.BottomEnd) {
                    if (source == null) Box(Modifier.clip(CircleShape).clickable(enabled = !busy) { menu = true }) {
                        Avatar(nick, if (reset) "" else avatar, 120.dp)
                    } else {
                        val image = remember(source) { source.asImageBitmap() }
                        Canvas(Modifier.size(156.dp).clip(CircleShape).pointerInput(source) {
                            detectTransformGestures { _, pan, factor, _ ->
                                zoom = (zoom*factor).coerceIn(1f,4f)
                                val side = minOf(source.width,source.height)/zoom
                                if (source.width > side) x = (x - pan.x*side/size.width/(source.width-side)).coerceIn(0f,1f)
                                if (source.height > side) y = (y - pan.y*side/size.height/(source.height-side)).coerceIn(0f,1f)
                            }
                        }) {
                            val r = avatarRegion(source.width,source.height,zoom,x,y)
                            drawImage(image, IntOffset(r.left,r.top), IntSize(r.width(),r.height()),
                                dstSize = IntSize(size.width.roundToInt(),size.height.roundToInt()))
                        }
                    }
                    FilledIconButton(enabled = !busy, onClick = { menu = true }, modifier = Modifier.size(36.dp)) {
                        Icon(androidx.compose.ui.res.painterResource(mo.musteat.R.drawable.ic_camera), "更換頭像", Modifier.size(19.dp))
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("從相簿選擇") }, onClick = { menu = false; picker.launch(arrayOf("image/*")) })
                        DropdownMenuItem(text = { Text("恢復預設頭像") }, onClick = { menu = false; uri = null; reset = true })
                    }
                }
                TextButton(enabled = !busy, onClick = { menu = true }) { Text("更換頭像") }
                if (uri != null && source == null) Text(if (failed) "無法讀取這張相片，請重新選擇。" else "正在讀取相片…")
                if (source != null) {
                    Text("拖動調整位置，滑動可縮放", color = Muted)
                    Slider(value = zoom, onValueChange = { zoom = it }, valueRange = 1f..4f)
                }
            }
        }
        OutlinedTextField(nick, { nick = it.take(30) }, Modifier.fillMaxWidth(),
            singleLine = true, enabled = !busy, label = { Text("暱稱") })
        Button(onClick = {
            val photo = bitmap?.let { thumbnail(it, avatarRegion(it.width,it.height,zoom,x,y)) }
            save(nick.trim(), photo ?: if (reset) byteArrayOf() else null)
        }, modifier = Modifier.fillMaxWidth(), enabled = !busy && dirty && nick.isNotBlank() && (uri == null || bitmap != null)) {
            Text("儲存")
        }
    }
    if (discard) AlertDialog(onDismissRequest = { discard = false }, title = { Text("放棄未儲存的修改？") },
        confirmButton = { TextButton(onClick = back) { Text("放棄修改") } },
        dismissButton = { TextButton(onClick = { discard = false }) { Text("繼續編輯") } })
}
