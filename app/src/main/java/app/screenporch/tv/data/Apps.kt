package app.screenporch.tv.data

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap

@Immutable
data class TvApp(
    val pkg: String,
    val label: String,
    val banner: ImageBitmap?,
    val icon: ImageBitmap?,
    val category: Int,
    val isGame: Boolean,
) {
    val hasBanner get() = banner != null
}

class AppRepo(private val ctx: Context) {
    private val pm = ctx.packageManager
    private val cache = HashMap<String, TvApp>()

    private fun launchIntent(pkg: String): Intent? =
        pm.getLeanbackLaunchIntentForPackage(pkg) ?: pm.getLaunchIntentForPackage(pkg)

    fun load(pkg: String): TvApp? = runCatching {
        val intent = launchIntent(pkg) ?: return null
        val info = runCatching { pm.getApplicationInfo(pkg, 0) }
            .onFailure { Diag.fail("apps.info", it) }
            .getOrNull() ?: return null
        val banner = runCatching { pm.getActivityBanner(intent) ?: pm.getApplicationBanner(info) }.getOrNull()
        val icon = runCatching { pm.getApplicationIcon(info) }.getOrNull()
        @Suppress("DEPRECATION")
        val game = info.category == ApplicationInfo.CATEGORY_GAME || (info.flags and ApplicationInfo.FLAG_IS_GAME) != 0
        TvApp(
            pkg = pkg,
            label = pm.getApplicationLabel(info).toString(),
            // Draw at the art's own size (capped), not a thumbnail, so nothing gets scaled up blurry.
            banner = banner?.let {
                runCatching {
                    it.toBitmap(
                        it.intrinsicWidth.takeIf { w -> w > 0 }?.coerceAtMost(640) ?: 640,
                        it.intrinsicHeight.takeIf { h -> h > 0 }?.coerceAtMost(360) ?: 360,
                    ).asImageBitmap()
                }.getOrNull()
            },
            icon = icon?.let {
                runCatching {
                    it.toBitmap(
                        it.intrinsicWidth.takeIf { w -> w > 0 }?.coerceAtMost(320) ?: 320,
                        it.intrinsicHeight.takeIf { h -> h > 0 }?.coerceAtMost(320) ?: 320,
                    ).asImageBitmap()
                }.getOrNull()
            },
            category = info.category,
            isGame = game,
        )
    }.onFailure { Diag.fail("apps.load", it) }.getOrNull()

    /** Packages that show up in an app list: ours and other launchers excluded. Cheap: no icons. */
    fun launchable(): Set<String> {
        val main = Intent(Intent.ACTION_MAIN)
        val homes = pm.queryIntentActivities(Intent(main).addCategory(Intent.CATEGORY_HOME), 0).map { it.activityInfo.packageName }.toSet()
        return (pm.queryIntentActivities(Intent(main).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER), 0) +
            pm.queryIntentActivities(Intent(main).addCategory(Intent.CATEGORY_LAUNCHER), 0))
            .map { it.activityInfo.packageName }
            .filter { it != ctx.packageName && it !in homes }
            .toSet()
    }

    fun everything(): List<TvApp> {
        val pkgs = launchable()
        synchronized(cache) {
            cache.keys.retainAll(pkgs)
            for (pkg in pkgs) {
                if (pkg !in cache) load(pkg)?.let { cache[pkg] = it }
            }
            return cache.values.sortedBy { it.label.lowercase() }
        }
    }

    fun launch(pkg: String): Boolean {
        val intent = launchIntent(pkg)?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) ?: return false
        return start(intent)
    }

    fun openStore(pkg: String) =
        start(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

    fun openSettings(action: String) = start(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

    /**
     * The Accessibility list, asking it to scroll to and highlight Screen Porch. Phones' Settings
     * honour that; TV Settings may not, so setup also says where to look. (Opening our own page
     * directly is a system-only action.)
     */
    fun openAccessibility(): Boolean {
        val me = android.content.ComponentName(ctx, app.screenporch.tv.HomeGuard::class.java).flattenToString()
        val list = Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)
            .putExtra(":settings:fragment_args_key", me)
            .putExtra(":settings:show_fragment_args", android.os.Bundle().apply { putString(":settings:fragment_args_key", me) })
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return start(list)
    }

    private fun start(intent: Intent): Boolean = try {
        ctx.startActivity(intent); true
    } catch (e: ActivityNotFoundException) {
        Diag.fail("launch.notfound", e)
        false
    } catch (e: SecurityException) {
        Diag.fail("launch.denied", e)
        false
    }
}
