package app.screenporch.tv.ui

/** The calm drawing and recording always follow the same time-of-day choice. */
enum class CalmScene(@androidx.annotation.RawRes val recording: Int) {
    DAY(app.screenporch.tv.R.raw.nature_loop),
    SUNSET(app.screenporch.tv.R.raw.beach_loop),
    NIGHT(app.screenporch.tv.R.raw.city_loop),
}

/** Follow the existing solar sky, including its evening-to-night transition. */
internal fun calmScene(night: Float, duskSun: Float): CalmScene = when {
    night >= .5f -> CalmScene.NIGHT
    duskSun > .45f -> CalmScene.SUNSET
    else -> CalmScene.DAY
}
