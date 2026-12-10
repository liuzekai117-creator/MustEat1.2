package mo.musteat

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.Activity
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.os.Build
import android.view.View
import android.view.ViewGroup
import androidx.core.view.doOnPreDraw
import android.view.animation.LinearInterpolator
import kotlin.math.sin

/** Exit artwork sits above the already-rendering Activity; it never gates app initialisation. */
internal class LaunchArt(private val activity: Activity) {
    private var pending = false
    private var animation: ValueAnimator? = null
    val isPlaying get() = animation != null

    fun attach(restored: Boolean) {
        if (Build.VERSION.SDK_INT >= 31) {
            activity.splashScreen.setOnExitAnimationListener { splash -> splash.remove() }
        }
        if (!restored) request()
    }

    fun request() {
        if (!ValueAnimator.areAnimatorsEnabled()) return
        pending = true
        whenVisible()
    }

    // A warm launch may have no system splash. Start from the app's next focused frame.
    fun whenVisible() {
        if (!pending || !activity.hasWindowFocus()) return
        val root = activity.window.decorView as ViewGroup
        root.doOnPreDraw {
            if (pending && root.hasWindowFocus() && !activity.isFinishing && !activity.isDestroyed) {
                pending = false
                animation?.end()
                play(root, root.height / 2f)
            }
        }
        root.invalidate()
    }

    fun finish() {
        pending = false
        animation?.end()
    }

    private fun play(root: ViewGroup, center: Float) {
        val art = object : View(activity) {
            val density = resources.displayMetrics.density
            val picture = context.getDrawable(R.drawable.lunchbox)
            val pen = Paint(Paint.ANTI_ALIAS_FLAG)
            val steam = Path()
            var progress = 0f
            override fun onDraw(canvas: Canvas) {
                canvas.save()
                canvas.translate(width / 2f, center)
                canvas.scale(density, density)
                val lift = -10f * sin(Math.PI * progress).toFloat()
                canvas.translate(0f,lift)
                picture?.setBounds(-66,-64,66,64)
                picture?.draw(canvas)
                pen.color = 0xff134caf.toInt()
                pen.alpha = (255 * (progress * 3).coerceAtMost(1f)).toInt()
                pen.style = Paint.Style.STROKE
                pen.strokeWidth = 1.6f
                for (strand in 0..1) {
                    val x = -8f + strand * 13f
                    val phase = (progress * 1.7f + strand * .22f) % 1f
                    val y = -63f - phase * 19f
                    val wave = sin(phase * Math.PI * 2).toFloat() * 3f
                    pen.alpha = (210f * sin(phase * Math.PI)).toInt()
                    steam.reset()
                    steam.moveTo(x,y)
                    steam.cubicTo(x-7f+wave,y-6f,x+7f+wave,y-11f,x+wave,y-17f)
                    canvas.drawPath(steam,pen)
                }
                pen.alpha = (255 * ((progress - .08f) / .22f).coerceIn(0f,1f)).toInt()
                pen.style = Paint.Style.FILL
                pen.textSize = 25f
                pen.textAlign = Paint.Align.CENTER
                pen.typeface = Typeface.create("serif",Typeface.BOLD)
                canvas.drawText("MUST EAT",0f,96f,pen)
                canvas.restore()
            }
        }
        art.setBackgroundColor(activity.getColor(R.color.launch_paper))
        art.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        art.layout(0,0,root.width,root.height)
        root.overlay.add(art)
        animation = ValueAnimator.ofFloat(0f,1f).apply {
            duration = 1850
            interpolator = LinearInterpolator()
            addUpdateListener {
                art.progress = it.animatedValue as Float
                art.alpha = ((1f-art.progress)/.22f).coerceIn(0f,1f)
                art.invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animationEnded: Animator) {
                    root.overlay.remove(art)
                    animation = null
                }
            })
            start()
        }
    }
}
