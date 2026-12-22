package app.screenporch.tv.ui.render

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import app.screenporch.tv.sky.SkyLook
import org.json.JSONObject
import kotlin.random.Random

/** Where the painted landscapes start, in design px: the band above stays sky. */
internal const val PAINT_TOP = 440f

/**
 * A landscape painted ahead of time, four times over (morning, day, evening, night), crossfaded as the day turns.
 * The paintings are made by the mockup in design/horizon (see its README) and shipped in assets/horizon.
 * Only the lights are live: each window has its own glow, flips now and then, and goes dark at its own bedtime;
 * antenna beacons blink.
 */
internal class PaintedHorizon(ctx: Context, private val name: String) : HorizonWorld {
    private class Win(val x: Float, val y: Float, val w: Float, val h: Float, warm: Float, glows: Boolean, var lit: Boolean, val delay: Float) {
        val color = lerp(Color(0xFFFFB870), Color(0xFFFFE9C4), warm)
        val center = Offset(x + w / 2, y + h / 2)
        val glowR = w * 2.4f
        val glow = if (glows) Brush.radialGradient(listOf(Color(0x80FFC77E), Color.Transparent), center, glowR) else null
    }

    private val assets = ctx.applicationContext.assets
    /** Only the one or two paintings showing now: each takes about 5 MB, and the box has little to spare. */
    private val loaded = HashMap<Int, ImageBitmap?>()

    private fun painting(i: Int): ImageBitmap? = loaded.getOrPut(i) {
        runCatching {
            assets.open("horizon/${name}_${KEYS[i]}.webp").use { BitmapFactory.decodeStream(it) }?.asImageBitmap()
        }.getOrNull()
    }

    private val wins: List<Win>
    private val beacons: List<Offset>

    init {
        val json = JSONObject(ctx.assets.open("horizon/$name.json").bufferedReader().use { it.readText() })
        val rnd = Random(name.hashCode())
        val w = json.getJSONArray("wins")
        wins = List(w.length()) { i ->
            val a = w.getJSONArray(i)
            Win(
                a.getDouble(0).toFloat(), a.getDouble(1).toFloat(), a.getDouble(2).toFloat(), a.getDouble(3).toFloat(),
                warm = a.getDouble(4).toFloat(), glows = a.getInt(5) == 1, lit = a.getInt(6) == 1, delay = rnd.nextFloat() * 1.6f,
            )
        }
        val b = json.getJSONArray("beacons")
        beacons = List(b.length()) { i -> b.getJSONArray(i).let { Offset(it.getDouble(0).toFloat(), it.getDouble(1).toFloat()) } }
    }

    override fun flipRandomWindow() {
        if (wins.isNotEmpty()) wins[Random.nextInt(wins.size)].let { it.lit = !it.lit }
    }

    override fun DrawScope.drawHorizon(look: SkyLook, introProgress: Float) {
        // The strongest painting first, at full strength, then the one it is turning into over it.
        val weights = floatArrayOf(look.kMorning, look.kDay, look.kEvening, look.kNight)
        val showing = weights.indices.filter { weights[it] > .002f }
        loaded.keys.retainAll(showing.toSet())
        val order = showing.filter { painting(it) != null }.sortedByDescending { weights[it] }
        order.forEachIndexed { n, i ->
            val alpha = if (n == 0) 1f else (weights[i] / (weights[i] + weights[order[0]])).coerceIn(0f, 1f)
            drawImage(painting(i)!!, Offset(0f, PAINT_TOP), alpha = alpha)
        }
        val on = look.windows * (1f - look.winTint)
        if (on <= 0f) return
        wins.forEachIndexed { i, w ->
            if (!w.lit) return@forEachIndexed
            // Lights out: each window has its own bedtime, so they go dark one by one in no order.
            val bedtime = ((i * 2654435761L) % 1000L) / 1000f
            val out = ((look.lightsOut - bedtime) / .03f).coerceIn(0f, 1f)
            val a = ((introProgress - w.delay) / .3f).coerceIn(0f, 1f) * on * (1f - out)
            if (a <= 0f) return@forEachIndexed
            w.glow?.let { drawCircle(it, w.glowR, w.center, alpha = a) }
            drawRect(w.color.copy(alpha = a), Offset(w.x, w.y), Size(w.w, w.h))
            drawRect(Color.Black.copy(alpha = .12f * a), Offset(w.x, w.y), Size(w.w, w.h * .3f))
        }
    }

    override fun DrawScope.drawHorizonLights(look: SkyLook, tickMs: Long) {
        if (beacons.isEmpty() || look.night + look.windows < .05f) return
        val p = (tickMs % 2200L) / 2200f
        val a = (if (tickMs == 0L) .6f else if (p in .62f..0.8f) 1f else .2f) * (look.windows * (1f - look.winTint)).coerceAtLeast(look.night)
        beacons.forEach {
            drawCircle(Color(0xFFFF5A5A).copy(alpha = .25f * a), 12f, it)
            drawCircle(Color(0xFFFF5A5A).copy(alpha = a), 4f, it)
        }
    }

    private companion object { val KEYS = listOf("morning", "day", "dusk", "night") }
}
