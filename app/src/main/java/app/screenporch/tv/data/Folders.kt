package app.screenporch.tv.data

import android.content.pm.ApplicationInfo
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

/** The folders a home screen can show. Apps start in one by their own Android category. */
enum class Folder(val key: String, val label: String, private val tube: Long, private val paint: Long) {
    WATCH("watch", "Watch", 0xFF3FF0D0, 0xFFA9D5A9),
    LISTEN("listen", "Listen", 0xFF8B7BFF, 0xFFF2B8C9),
    GAMES("games", "Games", 0xFFFFD23D, 0xFFF7D99B),
    SOCIAL("social", "Social", 0xFFFF8AD6, 0xFFD9C4E8),
    NEWS("news", "News", 0xFF7FC8FF, 0xFFE8D3B4),
    TOOLS("tools", "Tools", 0xFFFF9A6B, 0xFFB7C9E2);

    /** Its colour in the current theme: neon tube in City lights, a soft pastel spot on the porch. */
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
