package app.screenporch.tv.data

import android.content.pm.ApplicationInfo

/** The folders a home screen can show. Apps start in one by their own Android category. */
enum class Folder(val key: String, val label: String, val neon: Long) {
    WATCH("watch", "Watch", 0xFF3FF0D0),
    LISTEN("listen", "Listen", 0xFF8B7BFF),
    GAMES("games", "Games", 0xFFFFD23D),
    SOCIAL("social", "Social", 0xFFFF8AD6),
    NEWS("news", "News", 0xFF7FC8FF),
    TOOLS("tools", "Tools", 0xFFFF9A6B);

    companion object {
        fun of(key: String?) = entries.firstOrNull { it.key == key }
    }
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
