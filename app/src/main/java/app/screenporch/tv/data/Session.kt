package app.screenporch.tv.data

import android.content.Context
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray

/**
 * Who is using the TV right now, and until when. A small log of who was active when lets screen
 * time be split per person. Kept on this TV only.
 */
class SessionStore internal constructor(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("session", Context.MODE_PRIVATE)

    var active by mutableStateOf(prefs.getString("active", null)); private set
    /** Wall-clock end of the session in ms; 0 = no limit. */
    var endsAt by mutableLongStateOf(prefs.getLong("ends", 0L)); private set

    /** Android's count of restarts: a session belongs to the one it started in. */
    private val boot = Settings.Global.getInt(ctx.contentResolver, Settings.Global.BOOT_COUNT, 0)

    // Pulling the plug never says "going to sleep", so a restart is where that session ends.
    init { if (prefs.getInt("boot", -1) != boot) end() }

    fun expired(now: Long = System.currentTimeMillis()) = active != null && endsAt > 0 && now >= endsAt

    /** Start a session for [id]; [minutes] null or 0 means no limit. */
    fun start(id: String, minutes: Int?) {
        val now = System.currentTimeMillis()
        active = id
        endsAt = if (minutes == null || minutes <= 0) 0L else now + minutes * 60_000L
        save()
        log(now, id)
    }

    fun extend(minutes: Int) {
        val now = System.currentTimeMillis()
        endsAt = if (minutes <= 0) 0L else maxOf(now, endsAt) + minutes * 60_000L
        save()
    }

    /** Debug builds: make the session end in [ms]. */
    fun endIn(ms: Long) {
        if (active == null) return
        endsAt = System.currentTimeMillis() + ms
        save()
    }

    /** Debug builds: run the clock out now. */
    fun expireNow() {
        if (active == null) return
        endsAt = System.currentTimeMillis() - 1
        save()
    }

    /** Nobody is using the TV (back to "who's watching?"). */
    fun end() {
        if (active == null) return
        active = null
        endsAt = 0L
        save()
        log(System.currentTimeMillis(), "")
    }

    private fun save() = prefs.edit().putString("active", active).putLong("ends", endsAt).putInt("boot", boot).apply()

    /** (time, person id or "" for nobody), oldest first, eight days kept. */
    fun history(): List<Pair<Long, String>> = runCatching {
        val arr = JSONArray(prefs.getString("log", "[]") ?: "[]")
        (0 until arr.length()).map { val e = arr.getJSONArray(it); e.getLong(0) to e.getString(1) }
    }.onFailure { Diag.fail("session.history", it) }.getOrDefault(emptyList())

    private fun log(t: Long, id: String) {
        val keep = history().filter { it.first > t - 8 * 24 * 3600_000L } + (t to id)
        val arr = JSONArray()
        keep.forEach { arr.put(JSONArray().put(it.first).put(it.second)) }
        prefs.edit().putString("log", arr.toString()).apply()
    }

    companion object {
        @Volatile private var inst: SessionStore? = null
        fun get(ctx: Context): SessionStore = inst ?: synchronized(this) { inst ?: SessionStore(ctx.applicationContext).also { inst = it } }
    }
}
