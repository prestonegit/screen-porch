package app.screenporch.tv.data

import android.content.Context

/**
 * A running count of what the house rules have done on this TV, so the Household Key screen can
 * say what a household would be giving up in its own numbers. Counts only: no times, apps or
 * viewing history. Kept on this TV only, and left out of backups like everything else.
 */
class Tally private constructor(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("tally", Context.MODE_PRIVATE)

    /** Timed sessions a caretaker started (not "more time" on one already running). */
    val sessions get() = prefs.getInt(SESSIONS, 0)
    /** Of those, how many ran all the way to "Time for a break". */
    val onTime get() = prefs.getInt(ON_TIME, 0)
    /** Times someone opened an app that isn't on their list and was brought home. */
    val blocked get() = prefs.getInt(BLOCKED, 0)
    /** Whose sessions were timed. */
    val timed: Set<String> get() = prefs.getStringSet(TIMED, emptySet()).orEmpty()

    fun sessionStarted(personId: String) {
        prefs.edit()
            .putInt(SESSIONS, sessions + 1)
            .putStringSet(TIMED, timed + personId)
            .putBoolean(RUNNING, true)
            .apply()
    }

    /** Time ran out. Counted once per session, however many times "more time" runs out again. */
    fun timeUp() {
        if (!prefs.getBoolean(RUNNING, false)) return
        prefs.edit().putInt(ON_TIME, onTime + 1).putBoolean(RUNNING, false).apply()
    }

    fun blockedApp() {
        prefs.edit().putInt(BLOCKED, blocked + 1).apply()
    }

    companion object {
        private const val SESSIONS = "sessions"
        private const val ON_TIME = "on_time"
        private const val BLOCKED = "blocked"
        private const val TIMED = "timed"
        private const val RUNNING = "running"

        @Volatile private var inst: Tally? = null
        fun get(ctx: Context): Tally = inst ?: synchronized(this) { inst ?: Tally(ctx.applicationContext).also { inst = it } }
    }
}
