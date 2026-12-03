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
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.res.ResourcesCompat
import app.screenporch.tv.data.Diag
import app.screenporch.tv.ui.HeadsUpPalette
import app.screenporch.tv.ui.Theme
import app.screenporch.tv.ui.Themes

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
        runCatching { Themes.load(service) }
        val badge = createHeadsUpBadge(service, text, Themes.current).apply { alpha = 0f }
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
}

/** Build the themed "minutes left" overlay badge view (used by [HeadsUp] and screenshot tests). */
internal fun createHeadsUpBadge(ctx: Context, text: String, theme: Theme = Themes.current): View {
    fun dp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, ctx.resources.displayMetrics)
    val palette = theme.headsUp
    val square = theme.cornerScale == 0f
    return LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(12f).toInt(), dp(9f).toInt(), dp(18f).toInt(), dp(9f).toInt())
        background = GradientDrawable().apply {
            cornerRadius = if (square) 0f else dp(18f * theme.cornerScale)
            setColor(palette.background.toArgb()) // nearly solid, so the show never shows through the words
            setStroke(dp(if (square) 2f else 1f).toInt().coerceAtLeast(1), palette.border.toArgb())
        }
        addView(SunsetIcon(ctx, palette), LinearLayout.LayoutParams(dp(30f).toInt(), dp(20f).toInt()).apply { marginEnd = dp(12f).toInt() })
        addView(TextView(ctx).apply {
            this.text = text
            setTextColor(palette.text.toArgb())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            typeface = runCatching { ResourcesCompat.getFont(ctx, theme.headsupFont) }.getOrNull()
        })
    }
}

/** A half sun sitting on the horizon, coloured from [HeadsUpPalette]. */
private class SunsetIcon(ctx: Context, private val palette: HeadsUpPalette) : View(ctx) {
    private val sun = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = palette.horizon.toArgb()
        strokeWidth = 3f
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        sun.shader = LinearGradient(0f, 0f, 0f, h, palette.sunTop.toArgb(), palette.sunBottom.toArgb(), Shader.TileMode.CLAMP)
        val r = h * .9f
        c.drawArc(RectF(w / 2 - r, h - r, w / 2 + r, h + r), 180f, 180f, true, sun)
        c.drawLine(0f, h - 1.5f, w, h - 1.5f, line)
    }
}
