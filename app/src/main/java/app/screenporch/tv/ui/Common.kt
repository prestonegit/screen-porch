package app.screenporch.tv.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.screenporch.tv.data.TvApp
import app.screenporch.tv.sky.LocalScene
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

private val timeFmt = DateTimeFormatter.ofPattern("h:mm")
private val dateFmt = DateTimeFormatter.ofPattern("EEEE, MMMM d")

/** Display voice: a warm serif, set light and tight. Workhorse: system sans. */
fun display(size: TextUnit, color: Color, weight: FontWeight = FontWeight.Light) = TextStyle(
    fontFamily = FontFamily.Serif, fontWeight = weight, fontSize = size, color = color, letterSpacing = (-0.02).em,
)

fun body(size: TextUnit, color: Color, weight: FontWeight = FontWeight.Normal) = TextStyle(
    fontFamily = FontFamily.SansSerif, fontWeight = weight, fontSize = size, color = color,
)

@Composable
fun Txt(text: String, style: TextStyle, modifier: Modifier = Modifier, align: TextAlign? = null) =
    BasicText(
        text, modifier,
        style = if (align != null) style.copy(textAlign = align) else style,
        maxLines = 1, overflow = TextOverflow.Ellipsis,
    )

@Composable
fun Clock(now: ZonedDateTime, modifier: Modifier = Modifier, big: TextUnit = 52.sp) {
    val ink = LocalScene.current.palette.ink
    Column(modifier, horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Txt(now.format(timeFmt), display(big, ink))
        Txt(now.format(dateFmt), body(15.sp, ink.copy(alpha = 0.7f)).copy(letterSpacing = 0.08.em))
    }
}

/** Banner if the app has one (TV apps do), otherwise its icon on the lit tile. */
@Composable
fun AppArt(app: TvApp, iconSize: androidx.compose.ui.unit.Dp = 72.dp) {
    val banner = app.banner
    val icon = app.icon
    when {
        banner != null -> Image(banner, app.label, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        icon != null -> Image(icon, app.label, Modifier.size(iconSize))
        else -> Box(Modifier.padding(12.dp)) {
            Txt(app.label, body(18.sp, LocalScene.current.palette.ink))
        }
    }
}

@Composable
fun RequestInitialFocus(fr: FocusRequester, key: Any? = Unit) {
    LaunchedEffect(key) {
        withFrameNanos { }
        runCatching { fr.requestFocus() }
    }
}
