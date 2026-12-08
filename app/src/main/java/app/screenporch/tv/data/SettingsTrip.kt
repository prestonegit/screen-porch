package app.screenporch.tv.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.SystemClock

/**
 * Setup sent someone into Android Settings to turn one thing on. Many TV remotes have no Home
 * button and Settings' Back doesn't always lead out, so once that thing is on, the guard brings
 * Screen Porch back by itself. A trip lasts at most ten minutes.
 */
object SettingsTrip {
    enum class For { ACCESSIBILITY, USAGE, HOME }

    private const val MAX_MS = 10 * 60_000L
    @Volatile private var trip: For? = null
    @Volatile private var since = 0L

    fun start(what: For, now: Long = SystemClock.elapsedRealtime()) { trip = what; since = now }
    fun end() { trip = null }

    /** The trip still under way, if any. */
    fun current(now: Long = SystemClock.elapsedRealtime()): For? = trip?.takeIf { now - since < MAX_MS }

    /** True (and the trip ends) when what it was for is now on: time to go back to setup. */
    fun arrived(on: (For) -> Boolean, now: Long = SystemClock.elapsedRealtime()): Boolean {
        val t = current(now) ?: return false
        if (!on(t)) return false
        end()
        return true
    }
}

/** Screen Porch is the TV's chosen home screen. */
fun isDefaultHome(ctx: Context): Boolean =
    ctx.packageManager.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY)
        ?.activityInfo?.packageName == ctx.packageName

/**
 * Google TV keeps the Home button for its own launcher whatever home app is chosen. There the guard
 * catches Google's home screen and opens Screen Porch instead, so choosing a home app adds nothing.
 */
fun isGoogleTv(ctx: Context): Boolean =
    runCatching { ctx.packageManager.getPackageInfo("com.google.android.apps.tv.launcherx", 0); true }.getOrDefault(false)
