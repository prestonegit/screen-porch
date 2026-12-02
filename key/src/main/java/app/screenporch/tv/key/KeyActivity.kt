package app.screenporch.tv.key

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/** Nothing to do here: owning this app unlocks Screen Porch. Says so, and offers a way back. */
class KeyActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val porch = packageManager.getLaunchIntentForPackage(PORCH)
            ?: packageManager.getLeanbackLaunchIntentForPackage(PORCH)
        val dp = resources.displayMetrics.density

        fun text(s: String, size: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
            text = s; textSize = size; setTextColor(color); gravity = Gravity.CENTER
            if (bold) typeface = Typeface.DEFAULT_BOLD
            setPadding(0, (10 * dp).toInt(), 0, (10 * dp).toInt())
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.rgb(14, 10, 38))
            setPadding((96 * dp).toInt(), 0, (96 * dp).toInt(), 0)
        }
        root.addView(text("Screen Porch Household Key", 34f, Color.rgb(255, 138, 214), bold = true))
        root.addView(
            text(
                if (porch != null) "Household features are unlocked in Screen Porch on this TV."
                else "Install Screen Porch from Google Play, and this key unlocks its household features.",
                22f, Color.rgb(255, 241, 250),
            )
        )
        root.addView(text("There's nothing to set up here. You can leave this app installed and never open it.", 18f, Color.rgb(228, 216, 245)))
        if (porch != null) {
            val focusedBg = GradientDrawable().apply {
                cornerRadius = 40 * dp
                setColor(Color.rgb(255, 138, 214))
                setStroke((3 * dp).toInt(), Color.WHITE)
            }
            val idleBg = GradientDrawable().apply {
                cornerRadius = 40 * dp
                setColor(Color.argb(56, 255, 138, 214))
                setStroke((2 * dp).toInt(), Color.rgb(255, 138, 214))
            }
            val bg = StateListDrawable().apply {
                addState(intArrayOf(android.R.attr.state_focused), focusedBg)
                addState(intArrayOf(android.R.attr.state_pressed), focusedBg)
                addState(intArrayOf(), idleBg)
            }
            val open = Button(this).apply {
                text = "Open Screen Porch"; textSize = 20f; isAllCaps = false
                setTextColor(Color.rgb(26, 10, 46))
                background = bg
                setPadding((36 * dp).toInt(), (14 * dp).toInt(), (36 * dp).toInt(), (14 * dp).toInt())
                setOnFocusChangeListener { v, hasFocus ->
                    setTextColor(if (hasFocus) Color.rgb(26, 10, 46) else Color.rgb(255, 241, 250))
                    val s = if (hasFocus) 1.05f else 1f
                    v.animate().scaleX(s).scaleY(s).setDuration(120).start()
                }
                setOnClickListener { startActivity(porch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); finish() }
            }
            root.addView(open, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = (24 * dp).toInt() })
            open.requestFocus()
        }
        setContentView(root)
    }

    private companion object { const val PORCH = "app.screenporch.tv" }
}
