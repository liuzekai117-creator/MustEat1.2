package mo.musteat

import androidx.core.view.WindowCompat
import androidx.compose.ui.graphics.toArgb
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.*
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import mo.musteat.data.Store
import mo.musteat.ui.CampusModel
import mo.musteat.ui.MustEatApp
import mo.musteat.ui.components.*

class MainActivity : ComponentActivity() {
    private val launchArt = LaunchArt(this)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_LAUNCHER)) {
            launchArt.request()
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) launchArt.whenVisible()
    }

    override fun onStop() {
        launchArt.finish()
        super.onStop()
    }

    override fun dispatchTouchEvent(event: android.view.MotionEvent): Boolean {
        if (event.actionMasked == android.view.MotionEvent.ACTION_DOWN && launchArt.isPlaying) {
            launchArt.finish()
            return true
        }
        return super.dispatchTouchEvent(event)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        launchArt.attach(savedInstanceState != null)
        window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Paper.toArgb()))
        val factory = viewModelFactory { initializer { CampusModel(Store(applicationContext)) } }
        val model = ViewModelProvider(this, factory)[CampusModel::class.java]
        window.statusBarColor = Paper.toArgb()
        window.navigationBarColor = CardPaper.toArgb()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
        setContent {
            MaterialTheme(
                typography = PaperTypography,
                colorScheme =
                    lightColorScheme(
                        primary = Caramel,
                        primaryContainer = Biscuit,
                        onPrimaryContainer = Ink,
                        secondary = Muted,
                        secondaryContainer = Biscuit,
                        onSecondaryContainer = Ink,
                        surfaceVariant = Biscuit,
                        onSurfaceVariant = Muted,
                        surfaceTint = CardPaper,
                        outline = Muted,
                        outlineVariant = Oat,
                        onBackground = Ink,
                        onPrimary = Color.White,
                        background = Paper,
                        surface = CardPaper,
                        onSurface = Ink,
                    )
            ) {
                MustEatApp(model)
            }
        }
    }
}
