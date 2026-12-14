package app.screenporch.tv.ui.render

import android.graphics.Paint
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import app.screenporch.tv.data.Folder
import app.screenporch.tv.data.Person
import app.screenporch.tv.sky.SceneLook
import app.screenporch.tv.sky.SkyLook
import app.screenporch.tv.ui.CalmScene
import app.screenporch.tv.ui.TimeUpPalette

/** Mutable paint cache for [ThemeRenderer.drawTileBehind] so Paint/BlurMaskFilter aren't reallocated per frame. */
class TileChromeState {
    val shadowPaint: Paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val glowPaint: Paint = Paint(Paint.ANTI_ALIAS_FLAG)
    var lastShadowRadius: Float = -1f
    var lastGlowRadius: Float = -1f
}

/** Per-style horizon geometry (town, city skyline, or pixel world) with window flicker and lamps/beacons/torches. */
interface HorizonWorld {
    fun flipRandomWindow()
    fun DrawScope.drawHorizon(look: SkyLook, introProgress: Float)
    fun DrawScope.drawHorizonLights(look: SkyLook, tickMs: Long)
}

/**
 * Everything drawn differently per [app.screenporch.tv.ui.ThemeStyle].
 * Palette-only themes share an existing renderer; only a genuinely new drawing style needs a new implementation.
 */
interface ThemeRenderer {
    /* ---- chrome & controls ---- */

    @Composable
    fun FocusBox(
        color: Color,
        modifier: Modifier,
        fr: FocusRequester?,
        selected: Boolean,
        shape: RoundedCornerShape,
        dashed: Boolean,
        fill: Color?,
        onClick: () -> Unit,
        content: @Composable BoxScope.(focused: Boolean) -> Unit,
    )

    @Composable
    fun Pill(
        text: String,
        color: Color,
        modifier: Modifier,
        fr: FocusRequester?,
        strong: Boolean,
        onClick: () -> Unit,
    )

    @Composable
    fun Avatar(p: Person, size: Dp, lit: Float)

    /* ---- app tile focus chrome ---- */

    fun DrawScope.drawTileBehind(
        lift: Float,
        corner: Dp,
        center: Offset,
        look: SceneLook,
        state: TileChromeState,
    )

    @Composable
    fun tileBorder(lift: Float, shape: RoundedCornerShape, lightColor: Color): Modifier

    /* ---- home screen ---- */

    @Composable
    fun FolderSign(f: Folder, fr: FocusRequester?, k: Float, onClick: () -> Unit)

    @Composable
    fun MinutesLeftBadge(minutesLeft: Long)

    fun screenTimeRankColors(person: Person): List<Color>

    @Composable
    fun screenTimePanelBorder(): Pair<Dp, Color>

    val topIconIdleAlpha: Float

    @Composable
    fun topIconFocusChrome(focused: Boolean): Modifier

    /* ---- PIN pad ---- */

    val pinRowDimAlpha: Float

    @Composable
    fun pinActiveRowModifier(active: Boolean): Modifier

    fun DrawScope.drawPinDot(fillFraction: Float, color: Color)

    /* ---- sky & horizon ---- */

    val showMiddayRays: Boolean
    val showFireflies: Boolean
    /** A passing plane's blinking lights. Off on the painted porch, where they read as a stray dot drifting across the sky. */
    val showPlane: Boolean

    fun createHorizonWorld(ctx: android.content.Context): HorizonWorld

    fun DrawScope.drawMoonAndHighSun(look: SkyLook)
    fun DrawScope.drawLowSuns(look: SkyLook)
    fun DrawScope.drawCloud(x: Float, y: Float, w: Float, h: Float, color: Color)

    /* ---- time's-up scene ---- */

    /** The calm scene for [scene]; [seconds] counts since the drawing finished (0 is the still first frame). */
    fun DrawScope.drawTimeUpScene(show: Float, scene: CalmScene, palette: TimeUpPalette, seconds: Float)
}
