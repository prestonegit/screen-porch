package app.screenporch.tv.data

import android.content.pm.ApplicationInfo
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

/** The folders a home screen can show. Apps start in one by their own Android category. */
enum class Folder(val key: String, val label: String, private val tube: Long, private val paint: Long) {
    WATCH("watch", "Watch", 0xFF3FF0D0, 0xFF9CC5A1),
    LISTEN("listen", "Listen", 0xFF8B7BFF, 0xFFB5A4DA),
    GAMES("games", "Games", 0xFFFFD23D, 0xFFE9C46A),
    SOCIAL("social", "Social", 0xFFFF8AD6, 0xFFE3A0B5),
    NEWS("news", "News", 0xFF7FC8FF, 0xFF92BCE0),
    TOOLS("tools", "Tools", 0xFFFF9A6B, 0xFFE58C74);

    /** Its colour in the current theme: neon tube in City lights, house paint on the porch. */
    val neon: Long get() = if (FolderPaint.porch) paint else tube

    companion object {
        fun of(key: String?) = entries.firstOrNull { it.key == key }
    }
}

/** Set by the theme. */
object FolderPaint { var porch by androidx.compose.runtime.mutableStateOf(true) }

/** System apps that are tools whatever they claim. */
private val TOOL_PACKAGES = setOf("com.android.vending", "com.android.tv.settings", "com.google.android.tv.settings", "com.android.chrome")

fun folderOf(app: TvApp, moved: Map<String, String>): Folder {
    Folder.of(moved[app.pkg])?.let { return it }
    if (app.pkg in TOOL_PACKAGES) return Folder.TOOLS
    return when (app.category) {
        ApplicationInfo.CATEGORY_VIDEO -> Folder.WATCH
        ApplicationInfo.CATEGORY_AUDIO -> Folder.LISTEN
        ApplicationInfo.CATEGORY_GAME -> Folder.GAMES
        ApplicationInfo.CATEGORY_SOCIAL -> Folder.SOCIAL
        ApplicationInfo.CATEGORY_NEWS -> Folder.NEWS
        ApplicationInfo.CATEGORY_PRODUCTIVITY, ApplicationInfo.CATEGORY_IMAGE,
        ApplicationInfo.CATEGORY_MAPS, ApplicationInfo.CATEGORY_ACCESSIBILITY -> Folder.TOOLS
        // Most TV apps don't say. Ones with a TV banner are almost always something to watch.
        else -> if (app.isGame) Folder.GAMES else if (app.hasBanner) Folder.WATCH else Folder.TOOLS
    }
}
