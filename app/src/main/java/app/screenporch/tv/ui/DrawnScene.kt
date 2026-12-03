package app.screenporch.tv.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.produceState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import android.os.SystemClock
import app.screenporch.tv.sky.LocalScene
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.sin
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asComposePath
import app.screenporch.tv.sky.genCity
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser

private fun p(d: String): Path = PathParser().parsePathString(d).toPath()

/** One pen stroke; [fill] is an optional wash of colour laid in once the line is drawn. */
private enum class Drift { STILL, KITE, CLOUD, BIRDS, STARS, WAVE_FAR, WAVE_NEAR }

private class Line(val path: Path, val fill: Color? = null, val width: Float = 5f,
    val fillPath: Path = path, val drift: Drift = Drift.STILL, val opacity: Float = 1f,
    val opaqueWash: Boolean = false) {
    constructor(d: String, fill: Color? = null, width: Float = 5f, fillD: String? = null,
        drift: Drift = Drift.STILL, opacity: Float = 1f, opaqueWash: Boolean = false) :
        this(p(d), fill, width, fillD?.let(::p) ?: p(d), drift, opacity, opaqueWash)

    // PathMeasure measures one contour at a time. Keep every disconnected window,
    // easel leg and rooftop detail in the drawing sequence.
    val strokes = buildList {
        val measure = android.graphics.PathMeasure(path.asAndroidPath(), false)
        do {
            if (measure.length > 0f) {
                val contour = android.graphics.Path()
                measure.getSegment(0f, measure.length, contour, true)
                add(contour.asComposePath() to measure.length)
            }
        } while (measure.nextContour())
    }
    val length = strokes.sumOf { it.second.toDouble() }.toFloat()
}

/** Use the same seeded rooftops, water tanks, antennas and windows as the home city. */
private fun paintedCity(x: Float, y: Float, scale: Float, background: Boolean): List<Line> {
    val city = genCity()
    fun placed(path: Path): Path {
        val transformed = Path().apply {
            addPath(path)
            transform(Matrix().apply { scale(scale, if (background) scale * 1.25f else scale * 2.25f, 1f) })
            translate(Offset(x, y))
        }
        return if (background) transformed else Path.combine(PathOperation.Intersect, transformed,
            Path().apply { addRect(Rect(754f, 432f, 1206f, 714f)) })
    }
    // The home city is a set of overlapping silhouettes, not outlined rectangles.
    val edge = 0f
    return buildList {
        add(Line(placed(city.far), Color(0xFF404A65), edge, opaqueWash = true))
        add(Line(placed(city.near), Color(0xFF253249), edge, opaqueWash = true))
        city.wins.filter { win -> win.lit }.forEach { win ->
            add(Line(placed(Path().apply { addRect(win.r) }), Color(0xFFFFD39A),
                width = 0f, opacity = if (background) .72f else .8f))
        }
    }
}

private val PAPER_DAY = Color(0xFFFBF1E1)
private val SUNSET_PAPER = arrayOf(
    0f to Color(0xFFB2A1C2),
    .38f to Color(0xFFE9B1AB),
    .60f to Color(0xFFFFC28F),
    1f to Color(0xFFFFE6C2),
)
private val NIGHT_PAPER = arrayOf(
    0f to Color(0xFF151C32),
    .65f to Color(0xFF282B45),
    1f to Color(0xFF3A3049),
)
private val INK_DAY = Color(0xFF2A2142)
private val INK_NIGHT = Color(0xFFF3EAFF)

// Daytime: go outside. Hills, a tree, the sun, a path, a kite and a few birds (1920×1080).
private val DAY = listOf(
    Line("M0 760 C 300 680, 520 700, 760 760 S 1240 820, 1500 740 S 1800 700, 1920 730", Color(0xFF9ED9A8), fillD = "M0 760 C 300 680, 520 700, 760 760 S 1240 820, 1500 740 S 1800 700, 1920 730 L1920 1080 L0 1080 Z"),
    Line("M0 860 C 400 790, 800 880, 1200 830 S 1700 810, 1920 860", Color(0xFF7CC48C), fillD = "M0 860 C 400 790, 800 880, 1200 830 S 1700 810, 1920 860 L1920 1080 L0 1080 Z"),
    Line("M1580 300 m -80 0 a 80 80 0 1 0 160 0 a 80 80 0 1 0 -160 0", Color(0xFFFFD36B)),
    Line("M1580 196 v -36", null, 4f), Line("M1580 404 v 36", null, 4f), Line("M1476 300 h -36", null, 4f), Line("M1684 300 h 36", null, 4f),
    Line("M1506 226 l -26 -26", null, 4f), Line("M1654 374 l 26 26", null, 4f), Line("M1654 226 l 26 -26", null, 4f), Line("M1506 374 l -26 26", null, 4f),
    Line("M520 770 C 514 720, 526 660, 520 612", null, 6f),
    Line("M520 612 c -78 4 -120 -50 -96 -104 c -44 -46 4 -122 70 -108 c 24 -56 122 -54 142 2 c 66 -8 96 66 52 108 c 22 56 -22 106 -100 102 z", Color(0xFF6FBF7E)),
    Line("M1240 300 l 56 80 -56 92 -56 -92 z", Color(0xFFFF8AD6), drift = Drift.KITE),
    Line("M1240 300 v 172", null, 2.5f, drift = Drift.KITE), Line("M1184 380 h 112", null, 2.5f, drift = Drift.KITE),
    Line("M1240 472 c -14 26 14 40 0 66 c -14 26 14 40 0 66", null, 3f, drift = Drift.KITE),
    Line("M1240 472 C 1196 580, 1136 690, 1070 800", null, 2.5f, drift = Drift.KITE), // string leaves from the bottom corner, clear of the kite
    Line("M300 260 q 16 -14 30 0 q 14 -14 30 0", null, 4f, drift = Drift.BIRDS),
    Line("M380 220 q 12 -11 24 0 q 12 -11 24 0", null, 4f, drift = Drift.BIRDS),
    Line("M700 200 c 30 -40 90 -40 110 0 c 40 -10 70 30 40 50 h -170 c -30 -20 -10 -60 20 -50", Color(0xFFFFFFFF), drift = Drift.CLOUD),
)

// Sunset: an open beach, the sun at the horizon, a little foam and a shell on the sand.
private val SUNSET = listOf(
    Line("M1240 620 A120 120 0 0 1 1480 620", Color(0xFFFF9E69), 5f,
        fillD = "M1240 620 A120 120 0 0 1 1480 620 Z"),
    Line("M0 620 H1920", Color(0xFF8199AE), 4f,
        fillD = "M0 620 H1920 V1080 H0 Z"),
    Line("M1300 662 Q1360 650 1420 662 Q1360 670 1300 662 Z", Color(0xFFFFD88E), 2.5f, drift = Drift.WAVE_FAR, opacity = .65f),
    Line("M1268 699 Q1360 686 1452 699 Q1360 709 1268 699 Z", Color(0xFFFFD88E), 2.5f, drift = Drift.WAVE_FAR, opacity = .6f),
    Line("M1200 740 Q1350 724 1500 740 Q1350 749 1200 740 Z", Color(0xFFFFD88E), 2.5f, drift = Drift.WAVE_NEAR, opacity = .5f),
    Line("M90 710 C290 694 410 724 600 710 S950 696 1090 714", null, 3f, drift = Drift.WAVE_FAR),
    Line("M470 780 C680 756 810 795 1030 778 S1480 760 1840 787", null, 4f, drift = Drift.WAVE_NEAR),
    Line("M0 850 C300 808 500 878 810 846 S1320 824 1570 862 S1810 886 1920 866",
        Color(0xFFE8C08E), 5f,
        fillD = "M0 850 C300 808 500 878 810 846 S1320 824 1570 862 S1810 886 1920 866 L1920 1080 H0 Z"),
    Line("M130 813 C300 795 450 839 610 821", null, 3f, drift = Drift.WAVE_NEAR),
    Line("M1110 810 C1320 792 1480 822 1650 832", null, 3f, drift = Drift.WAVE_NEAR),
    Line("M540 324 Q560 307 580 324 Q600 307 620 324", null, 4f, drift = Drift.BIRDS),
    Line("M695 278 Q710 265 725 278 Q740 265 755 278", null, 3f, drift = Drift.BIRDS),
    Line("M340 925 C325 908 333 884 351 880 C364 867 383 873 388 886 C407 893 410 915 397 930 Z", Color(0xFFF8D7BB), 4f),
    Line("M369 928 L351 882 M369 928 L369 877 M369 928 L388 887", null, 2.5f),
)

// Night: a city beyond the easel, echoed in the painting. Quiet lines and muted washes.
private val NIGHT = paintedCity(0f, -270f, 1f, background = true) + listOf(
    // A solid terrace grounds the easel and keeps windows clear of the footer.
    Line("M0 940 H1920 V1080 H0 Z", Color(0xFF292D43), 0f, opaqueWash = true),
    Line("M310 250 a70 70 0 1 0 80 100 a56 56 0 1 1 -80 -100 Z", Color(0xFFFFDCAF), 4f),
    Line("M570 185 v18 M561 194 h18", null, 3f, drift = Drift.STARS, opacity = .8f),
    Line("M1550 220 v18 M1541 229 h18", null, 3f, drift = Drift.STARS, opacity = .8f),
    Line("M1730 360 v14 M1723 367 h14", null, 3f, drift = Drift.STARS, opacity = .7f),
    // Easel, with its legs clear of the canvas and the footer.
    Line("M980 420 V384 M957 384 h46", null, 5f),
    Line("M795 748 L750 930 M1165 748 L1210 930 M980 755 V923", null, 5f),
    Line("M740 420 H1220 V730 H740 Z", Color(0xFF323650), 5f),
    Line("M722 748 H1238", null, 6f),
) + paintedCity(754f, 141.94f, 452f / 1920f, background = false) + listOf(
    // The city on the canvas repeats the home skyline at a smaller scale.
    Line("M1110 456 a28 28 0 1 0 32 40 a22.4 22.4 0 1 1 -32 -40 Z", Color(0xFFFFD89B), 3f),
    // A palette and resting brush suggest the painter without adding another character.
    Line("M1300 900 C1290 850 1350 806 1424 820 C1486 832 1514 882 1495 916 C1478 942 1447 924 1425 944 C1406 963 1409 984 1372 978 C1334 972 1306 943 1300 900 Z",
        Color(0xFFC5A183), 4f),
    Line("M1338 920 m-12 0 a12 12 0 1 0 24 0 a12 12 0 1 0 -24 0", Color(0xFF353049), 3f),
    Line("M1360 856 m-15 0 a15 15 0 1 0 30 0 a15 15 0 1 0 -30 0", Color(0xFFEFAA7D), 3f),
    Line("M1422 858 m-15 0 a15 15 0 1 0 30 0 a15 15 0 1 0 -30 0", Color(0xFF88B8B2), 3f),
    Line("M1462 900 m-15 0 a15 15 0 1 0 30 0 a15 15 0 1 0 -30 0", Color(0xFFE7BE77), 3f),
    Line("M1400 936 m-14 0 a14 14 0 1 0 28 0 a14 14 0 1 0 -28 0", Color(0xFF8A96B7), 3f),
    Line("M1560 1000 L1484 930", null, 5f),
    Line("M1484 930 L1474 920", null, 8f),
    Line("M1478 923 C1468 920 1459 908 1462 900 C1475 900 1484 908 1485 916 Z", Color(0xFFE7BE77), 3f),
)

/**
 * Session over: the city is erased and a scene draws itself in pen, stroke by stroke —
 * an outdoor scene by day, a beach at sunset, and an easel and painting by night. [show] runs 0→1:
 * the erase takes the first sixth, the drawing most of the rest, and colour washes in last.
 */
@Composable
fun DrawnScene(show: Float, scene: CalmScene, modifier: Modifier = Modifier) {
    val night = scene == CalmScene.NIGHT
    val reducedMotion = LocalScene.current.reducedMotion
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val tick = produceState(0L, lifecycle, reducedMotion, show >= .96f, scene) {
        value = 0L
        if (!reducedMotion && show >= .96f) lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val start = SystemClock.elapsedRealtime()
            while (true) { value = SystemClock.elapsedRealtime() - start; delay(80) }
        }
    }
    val lines = when (scene) {
        CalmScene.DAY -> DAY
        CalmScene.SUNSET -> SUNSET
        CalmScene.NIGHT -> NIGHT
    }
    val total = remember(scene) { lines.sumOf { it.length.toDouble() }.toFloat() }
    val paper = remember(scene) {
        when (scene) {
            CalmScene.DAY -> Brush.verticalGradient(listOf(PAPER_DAY, PAPER_DAY))
            CalmScene.SUNSET -> Brush.verticalGradient(*SUNSET_PAPER)
            CalmScene.NIGHT -> Brush.verticalGradient(*NIGHT_PAPER)
        }
    }
    val layerPaint = remember { Paint() }
    val fillStrength = when (scene) {
        CalmScene.DAY -> .55f
        CalmScene.SUNSET -> .7f
        CalmScene.NIGHT -> .85f
    }
    val ink = if (night) INK_NIGHT else INK_DAY
    val erase = (show / .16f).coerceIn(0f, 1f)
    val draw = FastOutSlowInEasing.transform(((show - .18f) / .6f).coerceIn(0f, 1f))
    val wash = ((show - .72f) / .22f).coerceIn(0f, 1f)

    Canvas(modifier.fillMaxSize()) {
        // the eraser: a soft-edged wipe from left to right over the city
        val edge = size.width * .25f
        val x = (size.width + edge) * erase
        if (erase >= 1f) {
            drawRect(paper)
        } else if (x > 0f) {
            // Mask the gradient only during the introductory wipe, not on steady-state frames.
            drawContext.canvas.saveLayer(Rect(Offset.Zero, size), layerPaint)
            drawRect(paper)
            drawRect(Brush.horizontalGradient(listOf(Color.Black, Color.Transparent),
                startX = x - edge, endX = x), blendMode = BlendMode.DstIn)
            drawContext.canvas.restore()
        }
        if (erase < 1f) return@Canvas

        scale(size.width / 1920f, size.height / 1080f, pivot = Offset.Zero) {
            val seconds = tick.value / 1000f
            // The kite and its string share an anchored sway; the night scene has slow starlight.
            // the pen: lines appear one after another, at a steady drawing speed
            var budget = total * draw
            val seg = Path()
            val pm = PathMeasure()
            var tip: Offset? = null
            for (l in lines) {
                if (budget <= 0f) break
                if (wash > 0f) drifting(l.drift, seconds) {
                    l.fill?.let { drawPath(l.fillPath, it.copy(alpha = (if (l.opaqueWash) 1f else fillStrength) * wash * l.opacity)) }
                }
                for ((strokePath, length) in l.strokes) {
                    if (budget <= 0f) break
                    val n = budget.coerceAtMost(length)
                    budget -= n
                    pm.setPath(strokePath, false)
                    seg.reset()
                    pm.getSegment(0f, n, seg, true)
                    if (l.width > 0f) drifting(l.drift, seconds) {
                        val light = if (l.drift == Drift.STARS && tick.value > 0L) .78f + .22f * sin(seconds * .55f + l.length) else 1f
                        drawPath(seg, ink.copy(alpha = light * l.opacity), style = Stroke(l.width, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                    if (n < length && l.width > 0f) tip = pm.getPosition(n)
                }
            }
            tip?.let { drawCircle(ink, 6f, it) }
        }
    }
}

/** Small movements in design pixels, with a still first frame and no text animation. */
private fun DrawScope.drifting(drift: Drift, seconds: Float, draw: DrawScope.() -> Unit) = withTransform({
    when (drift) {
        Drift.KITE -> rotate(1.7f * sin(seconds * .55f), Offset(1070f, 800f))
        Drift.CLOUD -> translate(20f * sin(seconds * .13f), 0f)
        Drift.BIRDS -> translate(5f * sin(seconds * .4f), 2f * sin(seconds * .65f))
        Drift.WAVE_FAR -> translate(0f, 2.5f * sin(seconds * .6f))
        Drift.WAVE_NEAR -> translate(0f, 5f * sin(seconds * .45f))
        Drift.STILL, Drift.STARS -> Unit
    }
}, draw)
