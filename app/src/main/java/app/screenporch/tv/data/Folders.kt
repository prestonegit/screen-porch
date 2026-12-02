package app.screenporch.tv.data

import android.content.pm.ApplicationInfo
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

/** The folders a home screen can show. Apps start in one by their own Android category. */
enum class Folder(val key: String, val label: String) {
    WATCH("watch", "Video"),
    LISTEN("listen", "Audio"),
    GAMES("games", "Games"),
    SOCIAL("social", "Social"),
    NEWS("news", "News"),
    TOOLS("tools", "Tools");

    /** Its colour in the current theme. */
    val neon: Long get() = FolderPaint.current[this] ?: 0xFFA9D5A9

    companion object {
        fun of(key: String?) = entries.firstOrNull { it.key == key }
    }
}

/** Set by the theme (keyed by [Folder], defaulting to Porch pastels). */
object FolderPaint {
    var current by androidx.compose.runtime.mutableStateOf(
        mapOf(
            Folder.WATCH to 0xFFA9D5A9,
            Folder.LISTEN to 0xFFF2B8C9,
            Folder.GAMES to 0xFFF7D99B,
            Folder.SOCIAL to 0xFFD9C4E8,
            Folder.NEWS to 0xFFE8D3B4,
            Folder.TOOLS to 0xFFB7C9E2,
        )
    )
}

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
