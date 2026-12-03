package app.screenporch.tv.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser

private fun p(d: String): Path = PathParser().parsePathString(d).toPath()

/** One pen stroke; [fill] picks an optional wash of colour from [TimeUpPalette] once the line is drawn. */
private class Line(d: String, val fill: (TimeUpPalette.() -> Color)? = null, val width: Float = 5f, fillD: String? = null) {
    val path = p(d)
    val fillPath = fillD?.let { p(it) } ?: path
    val length = PathMeasure().apply { setPath(path, false) }.length
}

// Daytime: go outside. Hills, a tree, the sun, a path, a kite and a few birds (1920×1080).
private val DAY = listOf(
    Line("M0 760 C 300 680, 520 700, 760 760 S 1240 820, 1500 740 S 1800 700, 1920 730", { hillFar }, fillD = "M0 760 C 300 680, 520 700, 760 760 S 1240 820, 1500 740 S 1800 700, 1920 730 L1920 1080 L0 1080 Z"),
    Line("M0 860 C 400 790, 800 880, 1200 830 S 1700 810, 1920 860", { hillNear }, fillD = "M0 860 C 400 790, 800 880, 1200 830 S 1700 810, 1920 860 L1920 1080 L0 1080 Z"),
    Line("M1580 300 m -80 0 a 80 80 0 1 0 160 0 a 80 80 0 1 0 -160 0", { sun }),
    Line("M1580 196 v -36", null, 4f), Line("M1580 404 v 36", null, 4f), Line("M1476 300 h -36", null, 4f), Line("M1684 300 h 36", null, 4f),
    Line("M1506 226 l -26 -26", null, 4f), Line("M1654 374 l 26 26", null, 4f), Line("M1654 226 l 26 -26", null, 4f), Line("M1506 374 l -26 26", null, 4f),
    Line("M520 770 C 514 720, 526 660, 520 612", null, 6f),
    Line("M520 612 c -78 4 -120 -50 -96 -104 c -44 -46 4 -122 70 -108 c 24 -56 122 -54 142 2 c 66 -8 96 66 52 108 c 22 56 -22 106 -100 102 z", { tree }),
    Line("M1240 300 l 56 80 -56 92 -56 -92 z", { kite }),
    Line("M1240 300 v 172", null, 2.5f), Line("M1184 380 h 112", null, 2.5f),
    Line("M1240 472 c -14 26 14 40 0 66 c -14 26 14 40 0 66", null, 3f),
    Line("M1240 472 C 1196 580, 1136 690, 1070 800", null, 2.5f), // string leaves from the bottom corner, clear of the kite
    Line("M300 260 q 16 -14 30 0 q 14 -14 30 0", null, 4f),
    Line("M380 220 q 12 -11 24 0 q 12 -11 24 0", null, 4f),
    Line("M700 200 c 30 -40 90 -40 110 0 c 40 -10 70 30 40 50 h -170 c -30 -20 -10 -60 20 -50", { cloud }),
)

// Night: make something. An easel with a painting appearing on it, a brush, paint pots, a moon.
private val NIGHT = listOf(
    // moon and a few stars
    Line("M300 240 a 70 70 0 1 0 80 100 a 56 56 0 1 1 -80 -100 z", { moon }),
    Line("M560 180 l 0 20", null, 3f), Line("M550 190 l 20 0", null, 3f),
    Line("M1500 150 l 0 20", null, 3f), Line("M1490 160 l 20 0", null, 3f),
    Line("M1700 320 l 0 16", null, 3f), Line("M1692 328 l 16 0", null, 3f),
    // the easel: an A-frame whose legs start below the canvas, so nothing crosses the painting
    Line("M960 450 L 960 412", null, 6f), Line("M936 412 h 48", null, 6f),
    Line("M830 716 L 790 940", null, 6f), Line("M1090 716 L 1130 940", null, 6f), Line("M960 724 L 960 930", null, 6f),
    Line("M780 450 h 360 v 260 h -360 z", { easelCanvas }),
    Line("M764 718 h 392", null, 8f),
    // the painting on it: hills, a moon, a little tree and two birds
    Line("M790 650 C 860 600, 920 620, 980 650 S 1090 640, 1130 620", { paintingHill }, fillD = "M790 650 C 860 600, 920 620, 980 650 S 1090 640, 1130 620 L1130 700 L790 700 Z"),
    Line("M1060 520 m -34 0 a 34 34 0 1 0 68 0 a 34 34 0 1 0 -68 0", { paintingSun }),
    Line("M880 690 l 22 -70 22 70 z", { paintingTree }, 4f),
    Line("M840 560 q 12 -10 24 0 q 12 -10 24 0", null, 3f),
    // a painter's palette with dabs of paint, and a brush resting on it
    Line("M1250 900 c -6 -60 60 -100 140 -96 c 70 4 110 50 96 92 c -10 30 -46 24 -66 40 c -22 18 -10 40 -56 44 c -60 6 -108 -28 -114 -80 z", { woodPalette }),
    Line("M1300 900 m -16 0 a 16 16 0 1 0 32 0 a 16 16 0 1 0 -32 0", { paperNight }, 4f),
    Line("M1338 850 m -17 0 a 17 17 0 1 0 34 0 a 17 17 0 1 0 -34 0", { dab1 }, 3f),
    Line("M1392 842 m -17 0 a 17 17 0 1 0 34 0 a 17 17 0 1 0 -34 0", { dab2 }, 3f),
    Line("M1440 872 m -16 0 a 16 16 0 1 0 32 0 a 16 16 0 1 0 -32 0", { dab3 }, 3f),
    Line("M1420 920 m -15 0 a 15 15 0 1 0 30 0 a 15 15 0 1 0 -30 0", { dab4 }, 3f),
    Line("M1210 990 L 1440 800", null, 8f),
    Line("M1440 800 L 1462 782", null, 14f),
    Line("M1460 784 c 12 -18 30 -32 50 -36 c -2 18 -14 38 -36 50 z", { dab1 }, 4f),
)

private val DAY_TOTAL = DAY.sumOf { it.length.toDouble() }.toFloat()
private val NIGHT_TOTAL = NIGHT.sumOf { it.length.toDouble() }.toFloat()

/**
 * Pen-and-wash time's-up scene (shared by Porch and City renderers with their own [TimeUpPalette]).
 * [show] runs 0→1: the erase takes the first sixth, the drawing most of the rest, and colour washes in last.
 */
internal fun DrawScope.drawPenTimeUpScene(show: Float, night: Boolean, palette: TimeUpPalette) {
    val lines = if (night) NIGHT else DAY
    val total = if (night) NIGHT_TOTAL else DAY_TOTAL
    val paper = if (night) palette.paperNight else palette.paperDay
    val ink = if (night) palette.inkNight else palette.inkDay
    val erase = (show / .16f).coerceIn(0f, 1f)
    val draw = FastOutSlowInEasing.transform(((show - .18f) / .6f).coerceIn(0f, 1f))
    val wash = ((show - .72f) / .22f).coerceIn(0f, 1f)

    // the eraser: a soft-edged wipe from left to right over the city
    val edge = size.width * .25f
    val x = (size.width + edge) * erase
    if (x > 0f) {
        drawRect(paper, Offset.Zero, Size((x - edge).coerceAtLeast(0f), size.height))
        drawRect(
            Brush.horizontalGradient(listOf(paper, paper.copy(alpha = 0f)), startX = x - edge, endX = x),
            Offset(x - edge, 0f), Size(edge, size.height),
        )
    }
    if (erase < 1f) return

    scale(size.width / 1920f, size.height / 1080f, pivot = Offset.Zero) {
        // colour washes in softly under the lines once they're drawn
        if (wash > 0f) {
            lines.forEach { l ->
                l.fill?.let { pick ->
                    drawPath(l.fillPath, palette.pick().copy(alpha = (if (night) .85f else .55f) * wash))
                }
            }
        }

        // the pen: lines appear one after another, at a steady drawing speed
        var budget = total * draw
        val seg = Path()
        val pm = PathMeasure()
        var tip: Offset? = null
        for (l in lines) {
            if (budget <= 0f) break
            val n = budget.coerceAtMost(l.length)
            budget -= n
            pm.setPath(l.path, false)
            seg.reset()
            pm.getSegment(0f, n, seg, true)
            drawPath(seg, ink, style = Stroke(l.width, cap = StrokeCap.Round, join = StrokeJoin.Round))
            if (n < l.length) tip = pm.getPosition(n)
        }
        tip?.let { drawCircle(ink, 6f, it) }
    }
}

/**
 * Session over: the sky is erased and a scene draws itself — an outdoor scene by day,
 * someone's easel and painting by night — styled by the active theme's renderer and [TimeUpPalette].
 */
@Composable
fun DrawnScene(show: Float, night: Boolean, modifier: Modifier = Modifier) {
    val theme = Themes.current
    val renderer = theme.renderer
    val palette = theme.timeUp
    Canvas(modifier.fillMaxSize()) {
        with(renderer) { drawTimeUpScene(show, night, palette) }
    }
}
