package app.screenporch.tv

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.res.ResourcesCompat
import app.screenporch.tv.data.Diag

/**
 * The "5 minutes left" badge shown over whatever's playing. It's an accessibility overlay, so it
 * needs no extra permission; it can't be focused or touched, so the remote keeps controlling the
 * show or game; and it fades away on its own after a few seconds.
 */
class HeadsUp(private val service: AccessibilityService) {
    private val wm = service.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val main = Handler(Looper.getMainLooper())
    private var view: View? = null

    private fun dp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, service.resources.displayMetrics)

    fun show(text: String, holdMs: Long = 8_000) {
        hide()
        val badge = LinearLayout(service).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12f).toInt(), dp(9f).toInt(), dp(18f).toInt(), dp(9f).toInt())
            background = GradientDrawable().apply {
                cornerRadius = dp(18f)
                setColor(0xF50E0922.toInt()) // nearly solid, so the show never shows through the words
                setStroke(dp(1f).toInt(), 0x59FFD23D)
            }
            addView(SunsetIcon(service), LinearLayout.LayoutParams(dp(30f).toInt(), dp(20f).toInt()).apply { marginEnd = dp(12f).toInt() })
            addView(TextView(service).apply {
                this.text = text
                setTextColor(0xFFFFF6D6.toInt())
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
                typeface = runCatching {
                    app.screenporch.tv.ui.Themes.load(service)
                    ResourcesCompat.getFont(service, app.screenporch.tv.ui.Themes.current.headsupFont)
                }.getOrNull()
            })
            alpha = 0f
        }
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = dp(28f).toInt(); y = dp(24f).toInt()
        }
        runCatching { wm.addView(badge, lp) }.onFailure { Diag.fail("overlay.add", it); return }
        view = badge
        badge.animate().alpha(1f).setDuration(400).start()
        main.postDelayed({ if (view === badge) badge.animate().alpha(0f).setDuration(700).withEndAction { if (view === badge) hide() }.start() }, holdMs)
    }

    fun hide() {
        val v = view ?: return
        view = null
        runCatching { wm.removeView(v) }.onFailure { Diag.fail("overlay.remove", it) }
    }

    /** A half sun sitting on the horizon. */
    private class SunsetIcon(ctx: Context) : View(ctx) {
        private val sun = Paint(Paint.ANTI_ALIAS_FLAG)
        private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFD0B8.toInt(); strokeWidth = 3f }
        override fun onDraw(c: Canvas) {
            val w = width.toFloat(); val h = height.toFloat()
            sun.shader = LinearGradient(0f, 0f, 0f, h, 0xFFFFE08A.toInt(), 0xFFFF7A8A.toInt(), Shader.TileMode.CLAMP)
            val r = h * .9f
            c.drawArc(RectF(w / 2 - r, h - r, w / 2 + r, h + r), 180f, 180f, true, sun)
            c.drawLine(0f, h - 1.5f, w, h - 1.5f, line)
        }
    }
}
