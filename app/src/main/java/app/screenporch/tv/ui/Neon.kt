package app.screenporch.tv.ui

import android.graphics.BlurMaskFilter
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.PathParser
import app.screenporch.tv.R
import app.screenporch.tv.data.Folder
import kotlinx.coroutines.delay

/* ---------------------------------------------------------------- design units */

/** dp per design pixel: layouts are written in the prototype's 1920×1080 pixels. */
val LocalU = compositionLocalOf { 0.5f }

val Number.u: Dp
    @Composable @ReadOnlyComposable get() = (toFloat() * LocalU.current).dp

val Number.us: TextUnit
    @Composable @ReadOnlyComposable get() = (toFloat() * LocalU.current / LocalDensity.current.fontScale).sp

/* ---------------------------------------------------------------- type */

val TiltNeon = FontFamily(Font(R.font.tilt_neon))
val Yellowtail = FontFamily(Font(R.font.yellowtail))

private val DayBacking = Color(0xE6081C46)

/**
 * A word in glass tube: a soft wide glow, a tight glow and a pale core.
 * In daylight a thin dark backing keeps it readable against a bright sky.
 */
@Composable
fun NeonText(
    text: String,
    color: Color,
    size: TextUnit,
    modifier: Modifier = Modifier,
    family: FontFamily = TiltNeon,
    daylit: Boolean = false,
    alpha: Float = 1f,
    /** A lit sign: keeps its glow in every theme (the "Screen Porch" sign on the porch). */
    sign: Boolean = false,
) {
    if (!Themes.current.glow && !sign) {
        val textColor = if (Themes.current.coloredText) color else Themes.current.ink
        val t = Themes.current
        val shadow = if (t.textShadow) {
            Shadow(t.shadow, if (t.textShadowBlur == 0f) Offset(3f, 3f) else Offset(0f, 2f), blurRadius = t.textShadowBlur)
        } else null
        val style = TextStyle(
            fontFamily = if (family == TiltNeon) Themes.current.display else family,
            fontWeight = if (family == TiltNeon && Themes.current.displayBold) FontWeight.SemiBold else FontWeight.Normal,
            fontSize = size, color = textColor.copy(alpha = alpha),
            letterSpacing = t.displayTracking.em,
            shadow = shadow,
        )
        BasicText(text, modifier, style = style, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Visible)
        return
    }
    val core = lerp(color, Color.White, .55f).copy(alpha = alpha)
    val base = TextStyle(fontFamily = family, fontSize = size)
    val wide = size.value * 0.9f * LocalDensity.current.density
    val tight = size.value * 0.28f * LocalDensity.current.density
    // Rendered once into a cached layer (padded so the glow isn't clipped); the GPU then just reuses it.
    Box(modifier.cachedGlow(wide * 2.2f), contentAlignment = Alignment.Center) {
        BasicText(text, style = base.copy(color = color.copy(alpha = .9f * alpha), shadow = Shadow(color.copy(alpha = alpha), blurRadius = wide)), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Visible)
        if (daylit) BasicText(text, style = base.copy(color = DayBacking.copy(alpha = DayBacking.alpha * alpha), shadow = Shadow(DayBacking.copy(alpha = DayBacking.alpha * alpha), blurRadius = 4f)), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Visible)
        BasicText(text, style = base.copy(color = core, shadow = Shadow(color.copy(alpha = alpha), blurRadius = tight)), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Visible)
    }
}

/**
 * Draw this element into a cached GPU layer that's [padPx] bigger on every side, without changing
 * its layout size. Glows inside are rasterized once instead of every frame.
 */
fun Modifier.cachedGlow(padPx: Float): Modifier {
    val p = kotlin.math.ceil(padPx).toInt()
    return this
        .layout { m, c ->
            val pl = m.measure(c.copy(minWidth = 0, minHeight = 0, maxWidth = if (c.hasBoundedWidth) c.maxWidth + 2 * p else c.maxWidth, maxHeight = if (c.hasBoundedHeight) c.maxHeight + 2 * p else c.maxHeight))
            layout((pl.width - 2 * p).coerceAtLeast(0), (pl.height - 2 * p).coerceAtLeast(0)) { pl.place(-p, -p) }
        }
        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .then(PadPx(p))
}

private data class PadPx(val px: Int) : androidx.compose.ui.layout.LayoutModifier {
    override fun androidx.compose.ui.layout.MeasureScope.measure(m: androidx.compose.ui.layout.Measurable, c: androidx.compose.ui.unit.Constraints): androidx.compose.ui.layout.MeasureResult {
        val inner = c.offset(-2 * px, -2 * px)
        val pl = m.measure(inner)
        return layout(pl.width + 2 * px, pl.height + 2 * px) { pl.place(px, px) }
    }
}

/* ---------------------------------------------------------------- tube drawings */

sealed interface Part
data class GPath(val d: String) : Part
data class GCircle(val x: Float, val y: Float, val r: Float) : Part
data class GRect(val x: Float, val y: Float, val w: Float, val h: Float, val rx: Float) : Part
data class GText(val text: String, val x: Float, val y: Float, val size: Float) : Part
/** Crisp 8-bit pixel bitmap: 'X' = primary colour, '#' = bright highlight, '.' = transparent. */
data class GPixel(val grid: List<String>) : Part

class Glyph(val viewBox: Float, val stroke: Float, val parts: List<Part>)

/** Profile, category, and chrome icons owned by a theme. */
data class IconSet(
    val avatars: List<Glyph>,
    val folders: Map<Folder, Glyph>,
    val gear: Glyph,
    val lock: Glyph,
    val backspace: Glyph,
) {
    fun avatar(index: Int): Glyph = avatars[index.mod(avatars.size)]
    fun folder(f: Folder): Glyph = folders.getValue(f)
}

private fun pxGlyph(vararg rows: String) = Glyph(rows.size.toFloat(), 1f, listOf(GPixel(rows.toList())))

object Glyphs {
    // Home signs share one optical box: centered on (80,80) in the 160 viewBox, about 120 units tall.
    val stream = Glyph(160f, 6f, listOf(
        GCircle(78f, 80f, 58f), GCircle(78f, 80f, 7f),
        GCircle(78f, 48f, 12f), GCircle(108f, 70f, 12f), GCircle(97f, 106f, 12f), GCircle(59f, 106f, 12f), GCircle(48f, 70f, 12f),
        GPath("M78 138h62"),
    ))
    val youtube = Glyph(160f, 6f, listOf(GRect(18f, 36f, 124f, 88f, 22f), GPath("M69 60l34 20-34 20z")))
    val tv = Glyph(160f, 6f, listOf(
        GRect(20f, 51f, 120f, 78f, 12f), GPath("M80 51L56 19M80 51L104 19"), GPath("M50 129l-8 14M110 129l8 14"),
        GRect(36f, 65f, 64f, 50f, 6f), GCircle(120f, 77f, 5f), GCircle(120f, 101f, 5f),
    ))
    val ted = Glyph(160f, 4.5f, listOf(GText("TED", 80f, 109f, 82f)))
    val play = Glyph(160f, 6f, listOf(GPath("M36 54h88l-9 82H45z"), GPath("M58 54v-8a22 22 0 0 1 44 0v8"), GPath("M70 78l28 17-28 17z")))
    val pbs = Glyph(160f, 6f, listOf(GCircle(80f, 80f, 58f), GPath("M60 64v10M100 64v10"), GPath("M52 92q28 26 56 0")))

    // Profile signs.
    /** Martini: the pick runs through the olive's centre (drawn in two pieces so it doesn't cross it). */
    val cocktail = Glyph(160f, 5f, listOf(
        GPath("M34 38h92L80 92z"), GPath("M80 92v46"), GPath("M54 142h52"),
        GCircle(74f, 52f, 7f),
        GPath("M108 18L79 47M69 57l-7 7"),
    ))
    /** Rocket: fins closed against the body, a teardrop flame starting at the base. */
    val rocket = Glyph(160f, 5f, listOf(
        GPath("M80 20c24 20 32 48 26 84H54c-6-36 2-64 26-84z"), GCircle(80f, 60f, 11f),
        GPath("M107.5 82l16.5 28v10l-18-16"),
        GPath("M52.5 82l-16.5 28v10l18-16"),
        GPath("M68 104q0 20 12 36q12-16 12-36"),
    ))

    // Top bar (24 viewBox). The gear is drawn a bit smaller at the call site; it fills more of its box.
    val playSmall = Glyph(160f, 11f, play.parts)
    val grid = Glyph(24f, 1.8f, listOf(GRect(4f, 4f, 6f, 6f, 1.5f), GRect(14f, 4f, 6f, 6f, 1.5f), GRect(4f, 14f, 6f, 6f, 1.5f), GRect(14f, 14f, 6f, 6f, 1.5f)))
    val gear = Glyph(24f, 1.8f, listOf(
        GCircle(12f, 12f, 3.2f),
        GPath("M19.4 15a1.7 1.7 0 0 0 .3 1.8l.1.1a2 2 0 1 1-2.8 2.8l-.1-.1a1.7 1.7 0 0 0-1.8-.3 1.7 1.7 0 0 0-1 1.5V21a2 2 0 1 1-4 0v-.1a1.7 1.7 0 0 0-1.1-1.5 1.7 1.7 0 0 0-1.8.3l-.1.1a2 2 0 1 1-2.8-2.8l.1-.1a1.7 1.7 0 0 0 .3-1.8 1.7 1.7 0 0 0-1.5-1H3a2 2 0 1 1 0-4h.1a1.7 1.7 0 0 0 1.5-1.1 1.7 1.7 0 0 0-.3-1.8l-.1-.1a2 2 0 1 1 2.8-2.8l.1.1a1.7 1.7 0 0 0 1.8.3H9a1.7 1.7 0 0 0 1-1.5V3a2 2 0 1 1 4 0v.1a1.7 1.7 0 0 0 1 1.5 1.7 1.7 0 0 0 1.8-.3l.1-.1a2 2 0 1 1 2.8 2.8l-.1.1a1.7 1.7 0 0 0-.3 1.8V9a1.7 1.7 0 0 0 1.5 1H21a2 2 0 1 1 0 4h-.1a1.7 1.7 0 0 0-1.5 1z"),
    ))
    /** The PIN pad's delete key. */
    val backspace = Glyph(24f, 1.8f, listOf(GPath("M9 6h10a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H9l-6-6z"), GPath("M12 10l4 4m0-4l-4 4")))
    /** A padlock: back to the profile picker. */
    val lock = Glyph(24f, 1.8f, listOf(GRect(5f, 11f, 14f, 10f, 2f), GPath("M8 11V8a4 4 0 0 1 8 0v3"), GPath("M12 15v2")))

    // Folder signs (160 viewBox, centred on 80,80).
    val watch = Glyph(160f, 6f, listOf(GRect(20f, 34f, 120f, 82f, 12f), GPath("M68 56l32 19-32 19z"), GPath("M56 134h48")))
    val listen = Glyph(160f, 6f, listOf(GPath("M62 114V42l60-14v74"), GCircle(48f, 114f, 14f), GCircle(108f, 102f, 14f)))
    val games = Glyph(160f, 6f, listOf(
        GPath("M46 52h68a26 26 0 0 1 26 28l-4 32a16 16 0 0 1-28 8l-14-16H66l-14 16a16 16 0 0 1-28-8l-4-32a26 26 0 0 1 26-28z"),
        GPath("M52 74v22M41 85h22"), GCircle(104f, 78f, 4f), GCircle(116f, 92f, 4f),
    ))
    val social = Glyph(160f, 6f, listOf(GPath("M32 38h96a10 10 0 0 1 10 10v54a10 10 0 0 1-10 10H72l-26 22v-22H32a10 10 0 0 1-10-10V48a10 10 0 0 1 10-10z")))
    val news = Glyph(160f, 6f, listOf(GRect(26f, 32f, 108f, 96f, 10f), GPath("M44 56h72M44 80h72M44 104h44")))
    val tools = Glyph(160f, 6f, listOf(GRect(30f, 30f, 40f, 40f, 10f), GRect(90f, 30f, 40f, 40f, 10f), GRect(30f, 90f, 40f, 40f, 10f), GRect(90f, 90f, 40f, 40f, 10f)))

    // Avatars a person can pick (160 viewBox).
    val avatars = listOf(
        Glyph(160f, 7f, listOf(GPath("M80 22l17 35 38 5-28 27 7 38-34-18-34 18 7-38-28-27 38-5z"))),
        Glyph(160f, 7f, listOf(GPath("M120 100A46 46 0 1 1 64 32a38 38 0 0 0 56 68z"))),
        Glyph(160f, 6f, rocket.parts),
        Glyph(160f, 7f, listOf(GPath("M92 18L40 92h38l-8 50 52-76H84z"))),
        Glyph(160f, 7f, listOf(GCircle(80f, 80f, 32f), GPath("M26 104c-14-12 8-36 52-52s76-14 78 2c2 10-16 22-44 34"))),
        Glyph(160f, 7f, listOf(GPath("M36 126c0-58 32-88 92-92 0 60-32 92-92 92z"), GPath("M36 126l50-50"))),
        Glyph(160f, 7f, listOf(GPath("M38 132V48l26 26h32l26-26v84z"), GCircle(66f, 100f, 4f), GCircle(94f, 100f, 4f))),
        Glyph(160f, 7f, listen.parts),
    )

    /** Things to do instead of more screen time, drawn so kids who can't read yet still get them. */
    val outside = Glyph(160f, 7f, listOf(GCircle(120f, 35f, 17f), GPath("M120 5v8M120 57v8M90 35h8M142 35h8"), GPath("M55 145V100"), GPath("M55 30c-22 0-37 20-37 40 0 17 15 30 37 30s37-13 37-30c0-20-15-40-37-40z"), GPath("M15 145h130")))
    val draw = Glyph(160f, 7f, listOf(GPath("M80 15C42 15 15 40 15 72c0 30 22 48 42 48 10 0 12-8 10-15s3-15 12-15h20c22 0 46-15 46-38C145 32 118 15 80 15z"), GCircle(50f, 60f, 8f), GCircle(78f, 40f, 8f), GCircle(108f, 50f, 8f)))
    val read = Glyph(160f, 7f, listOf(GPath("M80 35c-15-12-40-15-65-10v100c25-5 50-2 65 10 15-12 40-15 65-10V25c-25-5-50-2-65 10z"), GPath("M80 35v100")))
    val build = Glyph(160f, 7f, listOf(GRect(20f, 90f, 55f, 50f, 8f), GRect(85f, 90f, 55f, 50f, 8f), GRect(52f, 30f, 55f, 50f, 8f)))
    val ball = Glyph(160f, 7f, listOf(GCircle(80f, 80f, 58f), GPath("M22 80h116"), GPath("M80 22c-22 18-22 98 0 116"), GPath("M80 22c22 18 22 98 0 116")))

    fun folder(key: String) = when (key) {
        "watch" -> watch
        "listen" -> listen
        "games" -> games
        "social" -> social
        "news" -> news
        else -> tools
    }

    /** Default vector icons (used by Porch and City lights). */
    val defaultIcons = IconSet(
        avatars = avatars,
        folders = mapOf(
            Folder.WATCH to watch,
            Folder.LISTEN to listen,
            Folder.GAMES to games,
            Folder.SOCIAL to social,
            Folder.NEWS to news,
            Folder.TOOLS to tools,
        ),
        gear = gear,
        lock = lock,
        backspace = backspace,
    )

    // Retro 8-bit 12×12 pixel-art icons (matching the 8 avatars and 6 categories 1-to-1).
    private val pxWatch = pxGlyph(
        "..X......X..",
        "...X....X...",
        "....X..X....",
        ".XXXXXXXXXX.",
        ".X########X.",
        ".X..XX....X.",
        ".X..XXXX..X.",
        ".X..XX....X.",
        ".X........X.",
        ".XXXXXXXXXX.",
        "...XX..XX...",
        "..XXXXXXXX..",
    )
    private val pxListen = pxGlyph(
        "......XXXXX.",
        "....XXXXXXX.",
        "....XX...XX.",
        "....XX...XX.",
        "....XX...XX.",
        "....XX...XX.",
        "....XX..XXX.",
        "..XXXX.XXXX.",
        ".XXXXX.XXXX.",
        ".XXXXX..XX..",
        "..XXX.......",
        "............",
    )
    private val pxGames = pxGlyph(
        "............",
        "............",
        "..XXXXXXXX..",
        ".XXXXXXXXXX.",
        "XXX#XXXX#XXX",
        "XX###XX##XXX",
        "XXX#XXXX#XXX",
        "XXXXXXXXXXXX",
        "XXXX....XXXX",
        ".XX......XX.",
        "............",
        "............",
    )
    private val pxSocial = pxGlyph(
        "............",
        ".XXXXXXXXXX.",
        "XXXXXXXXXXXX",
        "XX........XX",
        "XX.#..#..#XX",
        "XX........XX",
        "XXXXXXXXXXXX",
        ".XXXXXXXXXX.",
        "...XXX......",
        "..XX........",
        ".X..........",
        "............",
    )
    private val pxNews = pxGlyph(
        ".XXXXXXXXXX.",
        ".X........X.",
        ".X.######.X.",
        ".X........X.",
        ".X.XXXXXX.X.",
        ".X........X.",
        ".X.XXXXXX.X.",
        ".X........X.",
        ".X.XXXX...X.",
        ".X........X.",
        ".XXXXXXXXXX.",
        "............",
    )
    private val pxTools = pxGlyph(
        "............",
        ".XXXX..XXXX.",
        ".X##X..X##X.",
        ".X##X..X##X.",
        ".XXXX..XXXX.",
        "............",
        ".XXXX..XXXX.",
        ".X##X..X##X.",
        ".X##X..X##X.",
        ".XXXX..XXXX.",
        "............",
        "............",
    )

    private val pxStar = pxGlyph(
        ".....XX.....",
        ".....XX.....",
        "....X##X....",
        ".XXXXXXXXXX.",
        "..X######X..",
        "...XXXXXX...",
        "...XXXXXX...",
        "..XXX..XXX..",
        ".XXX....XXX.",
        ".XX......XX.",
        "............",
        "............",
    )
    private val pxMoon = pxGlyph(
        "....XXXX....",
        "..XXXXXX....",
        ".XXXXX......",
        ".XXXX.......",
        "XXXX........",
        "XXXX........",
        "XXXX........",
        ".XXXX.......",
        ".XXXXX......",
        "..XXXXXX....",
        "....XXXX....",
        "............",
    )
    private val pxRocket = pxGlyph(
        ".....XX.....",
        "....XXXX....",
        "...XXXXXX...",
        "...XX##XX...",
        "...XX##XX...",
        "...XXXXXX...",
        "..XXXXXXXX..",
        ".XX.XXXX.XX.",
        ".X..XXXX..X.",
        "....#..#....",
        ".....##.....",
        "............",
    )
    private val pxBolt = pxGlyph(
        "......XXXX..",
        ".....XXXX...",
        "....XXXX....",
        "...XXXX.....",
        "..XXXXXXXXX.",
        "..XXXXXXXX..",
        "......XXXX..",
        ".....XXXX...",
        "....XXXX....",
        "...XXX......",
        "..XX........",
        "............",
    )
    private val pxPlanet = pxGlyph(
        ".........XX.",
        "....XXXX.XX.",
        "...XXXXXX...",
        "..XXXX#XXX..",
        "..XXXXXXXX..",
        ".XXXXXXXXXX.",
        "XXX.XXXX.XX.",
        "XX..XXXX....",
        "....XXXX....",
        "............",
        "............",
        "............",
    )
    private val pxLeaf = pxGlyph(
        ".......XXXX.",
        ".....XXXXXX.",
        "....XXXX#XX.",
        "...XXXX#XXX.",
        "..XXXX#XXX..",
        "..XXX#XXXX..",
        ".XXX#XXXX...",
        ".XX#XXXX....",
        ".XXXXXX.....",
        "..XXXX......",
        ".XX.........",
        "X...........",
    )
    private val pxCat = pxGlyph(
        ".XX......XX.",
        ".XXX....XXX.",
        ".XXXX..XXXX.",
        ".XXXXXXXXXX.",
        ".XXXXXXXXXX.",
        ".XX#XXXX#XX.",
        ".XXXXXXXXXX.",
        ".XXXX##XXXX.",
        ".XXXXXXXXXX.",
        "..XXXXXXXX..",
        "............",
        "............",
    )
    private val pxGear = pxGlyph(
        ".....XX.....",
        "..X..XX..X..",
        ".XXXXXXXXXX.",
        "..XX....XX..",
        "XXXX....XXXX",
        "XXXX....XXXX",
        "..XX....XX..",
        ".XXXXXXXXXX.",
        "..X..XX..X..",
        ".....XX.....",
        "............",
        "............",
    )
    private val pxLock = pxGlyph(
        "....XXXX....",
        "...XX..XX...",
        "...XX..XX...",
        "...XX..XX...",
        ".XXXXXXXXXX.",
        ".XXXXXXXXXX.",
        ".XXXX##XXXX.",
        ".XXXX##XXXX.",
        ".XXXXXXXXXX.",
        ".XXXXXXXXXX.",
        "............",
        "............",
    )
    private val pxBackspace = pxGlyph(
        "............",
        "....XXXXXXXX",
        "...XXXXXXXXX",
        "..XXXX#XXX#X",
        ".XXXXXX#X#XX",
        "XXXXXXXX#XXX",
        ".XXXXXX#X#XX",
        "..XXXX#XXX#X",
        "...XXXXXXXXX",
        "....XXXXXXXX",
        "............",
        "............",
    )

    /** Retro 8-bit pixel-art icons for [ThemeStyle.PIXEL_8BIT]. */
    val pixelIcons = IconSet(
        avatars = listOf(pxStar, pxMoon, pxRocket, pxBolt, pxPlanet, pxLeaf, pxCat, pxListen),
        folders = mapOf(
            Folder.WATCH to pxWatch,
            Folder.LISTEN to pxListen,
            Folder.GAMES to pxGames,
            Folder.SOCIAL to pxSocial,
            Folder.NEWS to pxNews,
            Folder.TOOLS to pxTools,
        ),
        gear = pxGear,
        lock = pxLock,
        backspace = pxBackspace,
    )
}

/**
 * Bake a tube drawing and its glow into a bitmap once, so the GPU never re-blurs it.
 * The returned bitmap is larger than [sizePx] by [pad] on each side to hold the glow.
 */
class Baked(val image: ImageBitmap, val pad: Float)

fun bakeNeon(g: Glyph, sizePx: Float, color: Color, daylit: Boolean, typeface: Typeface?, painted: Boolean = false): Baked {
    val s = sizePx / g.viewBox
    val glow = sizePx * 0.17f
    val pad = glow * 1.6f
    val dim = (sizePx + pad * 2).toInt().coerceAtLeast(1)
    val bmp = Bitmap.createBitmap(dim, dim, Bitmap.Config.ARGB_8888)
    val cv = android.graphics.Canvas(bmp)
    val m = Matrix().apply { setScale(s, s); postTranslate(pad, pad) }

    val pixelPart = g.parts.filterIsInstance<GPixel>().firstOrNull()
    if (pixelPart != null) {
        val grid = pixelPart.grid
        val rows = grid.size.coerceAtLeast(1)
        val cols = (grid.maxOfOrNull { it.length } ?: 1).coerceAtLeast(1)
        val cell = sizePx / maxOf(rows, cols)
        val x0 = pad + (sizePx - cols * cell) / 2f
        val y0 = pad + (sizePx - rows * cell) / 2f
        val pxPaint = Paint().apply { isAntiAlias = false; style = Paint.Style.FILL }
        val drop = (cell * .28f).coerceAtLeast(1f)
        val shadowArgb = Color(0x99090E1C).toArgb()
        val mainArgb = color.toArgb()
        val hiArgb = lerp(color, Color.White, .42f).toArgb()
        // Crisp 1-step pixel shadow underneath
        pxPaint.color = shadowArgb
        grid.forEachIndexed { r, row ->
            row.forEachIndexed { c, ch ->
                if (ch != '.') {
                    val l = kotlin.math.floor((x0 + c * cell + drop).toDouble()).toFloat()
                    val t = kotlin.math.floor((y0 + r * cell + drop).toDouble()).toFloat()
                    val ri = kotlin.math.ceil((x0 + (c + 1) * cell + drop).toDouble()).toFloat()
                    val b = kotlin.math.ceil((y0 + (r + 1) * cell + drop).toDouble()).toFloat()
                    cv.drawRect(l, t, ri, b, pxPaint)
                }
            }
        }
        // Main pixel cells
        grid.forEachIndexed { r, row ->
            row.forEachIndexed { c, ch ->
                if (ch != '.') {
                    pxPaint.color = if (ch == '#') hiArgb else mainArgb
                    val l = kotlin.math.floor((x0 + c * cell).toDouble()).toFloat()
                    val t = kotlin.math.floor((y0 + r * cell).toDouble()).toFloat()
                    val ri = kotlin.math.ceil((x0 + (c + 1) * cell).toDouble()).toFloat()
                    val b = kotlin.math.ceil((y0 + (r + 1) * cell).toDouble()).toFloat()
                    cv.drawRect(l, t, ri, b, pxPaint)
                }
            }
        }
        return Baked(bmp.asImageBitmap(), pad)
    }

    val path = android.graphics.Path()
    val textParts = mutableListOf<GText>()
    g.parts.forEach { p ->
        when (p) {
            is GPath -> path.addPath(PathParser.createPathFromPathData(p.d))
            is GCircle -> path.addCircle(p.x, p.y, p.r, android.graphics.Path.Direction.CW)
            is GRect -> path.addRoundRect(RectF(p.x, p.y, p.x + p.w, p.y + p.h), p.rx, p.rx, android.graphics.Path.Direction.CW)
            is GText -> textParts += p
            is GPixel -> Unit
        }
    }
    textParts.forEach { t ->
        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.typeface = typeface; textSize = t.size; textAlign = Paint.Align.CENTER }
        val out = android.graphics.Path()
        tp.getTextPath(t.text, 0, t.text.length, t.x, t.y, out)
        path.addPath(out)
    }
    path.transform(m)
    val w = g.stroke * s

    fun stroke(width: Float, c: Int, blur: Float = 0f, dy: Float = 0f) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = width; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
            this.color = c
            if (blur > 0f) maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL)
        }
        if (dy != 0f) { cv.save(); cv.translate(0f, dy) }
        cv.drawPath(path, paint)
        if (dy != 0f) cv.restore()
    }
    val argb = color.toArgb()
    if (painted) {
        // Drawn in ink, like the time's-up scene: one even line, no glow, no shadow.
        stroke(w, argb)
        return Baked(bmp.asImageBitmap(), pad)
    }
    if (daylit) {
        stroke(w * 1.6f, Color(0x590A326E).toArgb(), blur = glow * .35f, dy = glow * .4f) // shadow on the sky
        stroke(w * 2.2f, Color(0x99081C46).toArgb())                                      // dark backing
    } else {
        stroke(w * 2f, Color(0x0FFFFFFF).toArgb())                                         // unlit glass
    }
    stroke(w, argb, blur = glow)
    stroke(w, argb, blur = glow * .4f)
    stroke(w, argb, blur = w * .5f)
    stroke(w, lerp(color, Color.White, .45f).toArgb())
    return Baked(bmp.asImageBitmap(), pad)
}

/** Ink for drawings that sit on a pastel spot: dark at every time of day. */
val SPOT_INK = Color(0xFF2A2240)

@Composable
fun rememberBaked(g: Glyph, size: Dp, color: Color, daylit: Boolean, onSpot: Boolean = false): Baked {
    val px = with(LocalDensity.current) { size.toPx() }
    val ctx = LocalContext.current
    val painted = !Themes.current.glow
    val fontRes = Themes.current.headsupFont
    // Ink drawings on the porch; on a pastel spot always the dark ink, whatever the time of day.
    val paint = if (!painted) color else if (onSpot) SPOT_INK else if (Themes.current.coloredText) color else Themes.current.ink
    return remember(g, px, paint, daylit, painted, fontRes) {
        val tf = runCatching { ResourcesCompat.getFont(ctx, fontRes) }.getOrNull()
        bakeNeon(g, px, paint, daylit, tf, painted)
    }
}

/** Draw a baked tube centered in this element (the glow spills past the bounds). */
fun Modifier.neon(b: Baked, alpha: () -> Float): Modifier = drawBehind {
    val a = alpha()
    if (a <= 0f) return@drawBehind
    drawImage(
        b.image,
        topLeft = Offset((size.width - b.image.width) / 2f, (size.height - b.image.height) / 2f),
        alpha = a.coerceIn(0f, 1f),
    )
}

/* ---------------------------------------------------------------- flicker */

/** A tube catching: dim, flash, sputter, hold. */
suspend fun Animatable<Float, AnimationVector1D>.flick() {
    snapTo(.15f)
    animateTo(1f, tween(40)); animateTo(.25f, tween(70)); animateTo(.9f, tween(30))
    animateTo(.4f, tween(90)); animateTo(1f, tween(120))
}

/** Starts dark and flickers on after [delayMs] (instantly lit when motion is off). */
@Composable
fun rememberSwitchOn(delayMs: Long, animate: Boolean): Animatable<Float, AnimationVector1D> {
    val a = remember { Animatable(if (animate) .15f else 1f) }
    LaunchedEffect(Unit) {
        if (animate) {
            delay(delayMs)
            a.flick()
        }
    }
    return a
}
