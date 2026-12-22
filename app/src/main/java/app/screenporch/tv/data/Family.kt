package app.screenporch.tv.data

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** The colours a person can pick, in the current theme (index 0..4 is stored, so a theme swap keeps the choice). */
object PersonPaints { var current by mutableStateOf(listOf(0xFFA9D5A9, 0xFFF2B8C9, 0xFFF7D99B, 0xFFB7C9E2, 0xFFD9C4E8)) }
val PERSON_COLORS: List<Long> get() = PersonPaints.current
const val AVATAR_COUNT = 8
val DEFAULT_NAMES = listOf("Big Kids", "Little Kids")

/** "Sam's", but "Big Kids'": a name ending in s takes just the apostrophe. */
val String.possessive: String get() = if (endsWith("s") || endsWith("S")) "$this'" else "$this's"

/**
 * Someone who uses the TV. [allApps] people can open anything; everyone else only [apps].
 * [needsGrownUp] people can't start a session on their own: a PIN holder starts it, for [sessionMin]
 * minutes (0 = no limit).
 */
@Immutable
data class Person(
    val id: String,
    val name: String,
    val avatar: Int = 0,
    val color: Int = 0,
    val allApps: Boolean = true,
    val apps: Set<String> = emptySet(),
    val needsGrownUp: Boolean = false,
    val sessionMin: Int = 60,
) {
    val restricted get() = !allApps
    val neon get() = PERSON_COLORS[color.mod(PERSON_COLORS.size)]
    fun mayOpen(pkg: String) = allApps || pkg in apps
}

/** Everything the family set up. Kept on this TV only, in app-private storage. */
class Family private constructor(ctx: Context) : app.screenporch.tv.RecoveryHousehold {
    private val prefs = ctx.getSharedPreferences("family", Context.MODE_PRIVATE)
    private val pins = PinStore(ctx)

    /** Whether saved family data exists and parsed cleanly on load (for on-device diagnostics). */
    val dataExists: Boolean get() = prefs.contains("people")
    var dataParsedOk: Boolean = true; private set

    var people by mutableStateOf(loadPeople()); private set
    var setupDone by mutableStateOf(prefs.getBoolean("setup_done", false)); private set
    /** "folders" or "grid". */
    var layout by mutableStateOf(prefs.getString("layout", "folders") ?: "folders"); private set
    /** Folder keys that are hidden. Social and News start hidden: few TV apps use them. */
    var hidden by mutableStateOf(prefs.getStringSet("hidden", setOf("social", "news"))?.toSet() ?: emptySet()); private set
    /** Apps a parent moved to another folder: package → folder key. */
    var moved by mutableStateOf(loadMoved()); private set

    fun person(id: String?) = people.firstOrNull { it.id == id }

    fun newPerson(): Person {
        val n = people.size
        // Limits need a caretaker PIN: until there is one, someone added later starts with every app.
        val open = n == 0 || (setupDone && !grownUpPinExists)
        // The usual first two: the caretaker with every app, then the little ones who need them to start.
        return Person(
            id = UUID.randomUUID().toString(),
            name = DEFAULT_NAMES.getOrNull(n)?.takeIf { d -> people.none { it.name == d } } ?: "Person ${n + 1}",
            avatar = n % AVATAR_COUNT,
            color = n % PERSON_COLORS.size,
            allApps = open,
            needsGrownUp = !open,
        )
    }

    fun upsert(p: Person) {
        people = if (people.any { it.id == p.id }) people.map { if (it.id == p.id) p else it } else people + p
        savePeople()
    }

    fun remove(id: String) {
        people = people.filter { it.id != id }
        pins.clear(id)
        savePeople()
    }

    /** Anything beyond the free home screen: a second person, a PIN, or someone with chosen apps. */
    val usesHousehold get() = people.size > 1 || people.any { it.restricted || pins.isSet(it.id) }

    /**
     * Down to the free home screen: one person who can open every app, with no PINs or recovery
     * code. Everyone else goes, with their app lists.
     */
    fun goFree(id: String) {
        val p = person(id) ?: return
        people.forEach { pins.clear(it.id) }
        pins.clear(PinStore.RECOVERY)
        people = listOf(p.copy(allApps = true, needsGrownUp = false))
        savePeople()
    }

    fun hasPin(id: String) = pins.isSet(id)

    /**
     * The household's recovery code: the only way to reset a forgotten caretaker PIN. Kept hashed
     * like a PIN, and shown only when a caretaker asks for it (see [app.screenporch.tv.RecoveryFlow]).
     */
    val hasRecovery get() = pins.isSet(PinStore.RECOVERY)
    fun checkRecovery(code: String) = pins.check(PinStore.RECOVERY, code)
    /** Makes a new code (the old one stops working) and returns it, to show the caretaker once. */
    override fun newRecovery(): String = PinStore.newRecoveryCode().also { pins.set(PinStore.RECOVERY, it) }
    override fun spendRecovery() = pins.clear(PinStore.RECOVERY)
    /** A caretaker has a PIN but no recovery code has been shown yet (new PIN, or set before codes existed). */
    override val needsRecovery get() = grownUpPinExists && !hasRecovery

    fun lockedUntil(lock: String) = pins.lockedUntil(lock)
    fun fail(lock: String, maxTries: Int, lockMs: Long) = pins.fail(lock, maxTries, lockMs)
    fun passed(lock: String) = pins.passed(lock)
    fun setPin(id: String, pin: String) = pins.set(id, pin)
    fun clearPin(id: String) = pins.clear(id)
    fun checkPin(id: String, pin: String) = pins.check(id, pin)

    /** Caretakers: every-app people with a PIN. They start or extend someone else's session and open Settings. */
    fun isCaretaker(p: Person) = p.allApps && pins.isSet(p.id)
    override fun isCaretaker(id: String) = person(id)?.let { isCaretaker(it) } == true
    val caretakers get() = people.filter { isCaretaker(it) }
    val grownUpPinExists get() = people.any { it.allApps && pins.isSet(it.id) }
    fun checkGrownUpPin(pin: String) = people.any { it.allApps && pins.isSet(it.id) && pins.check(it.id, pin) }

    /** PIN-free hours, or null if nobody has set them up. */
    var pinFree by mutableStateOf(PinFree.decode(prefs.getString("pin_free", null))); private set
    fun savePinFree(w: PinFree) { pinFree = w; prefs.edit().putString("pin_free", w.encode()).apply() }
    /** Inside PIN-free hours, viewing can skip PINs. */
    fun pinsResting(minute: Int = PinFree.nowMinute()) = pinFree?.covers(minute) == true

    fun chooseLayout(l: String) { layout = l; prefs.edit().putString("layout", l).apply() }

    /**
     * Chose "Just a home screen" when setting up: setup skips people, PINs, app lists and screen time.
     * Adding a person or a PIN later (in Settings) makes it a household like any other.
     */
    var homeOnly by mutableStateOf(prefs.getBoolean("home_only", false)); private set

    fun chooseHomeOnly(on: Boolean) { homeOnly = on; prefs.edit().putBoolean("home_only", on).apply() }
    fun toggleHidden(key: String) {
        hidden = if (key in hidden) hidden - key else hidden + key
        prefs.edit().putStringSet("hidden", hidden).apply()
    }
    /** Debug builds only: show every folder (for screenshots). */
    fun showAllFolders() { hidden = emptySet(); prefs.edit().putStringSet("hidden", hidden).apply() }
    fun move(pkg: String, folderKey: String) {
        moved = moved + (pkg to folderKey)
        prefs.edit().putString("moved", JSONObject(moved as Map<*, *>).toString()).apply()
    }
    /** Debug builds only: a ready-made family for demos and screenshots. */
    fun seedDemo(kidApps: Set<String>) {
        people.forEach { pins.clear(it.id) }; pins.clear(PinStore.RECOVERY)
        val sam = Person(UUID.randomUUID().toString(), "Sam", avatar = 0, color = 0)
        val jo = Person(UUID.randomUUID().toString(), "Jo", avatar = 5, color = 3)
        val leo = Person(UUID.randomUUID().toString(), "Leo", avatar = 2, color = 2, allApps = false, apps = kidApps, needsGrownUp = true, sessionMin = 45)
        people = listOf(sam, jo, leo)
        savePeople()
        pins.set(sam.id, "1234")
        chooseLayout("folders")
        hidden = setOf("social", "news"); moved = emptyMap(); pinFree = null
        prefs.edit().putStringSet("hidden", hidden).remove("moved").remove("pin_free").apply()
        finishSetup()
    }

    /** Debug builds only: one person, every app, no PIN, a plain grid (the simplest setup). */
    fun seedSolo() {
        people.forEach { pins.clear(it.id) }; pins.clear(PinStore.RECOVERY)
        people = listOf(Person(UUID.randomUUID().toString(), "Person 1"))
        savePeople()
        chooseLayout("grid")
        finishSetup()
    }

    fun finishSetup() { setupDone = true; prefs.edit().putBoolean("setup_done", true).remove("setup_spot").apply() }

    /** Where first-run setup had got to (null once it's done, or before it starts). */
    val setupSpot: SetupSpot? get() = if (setupDone) null else SetupSpot.decode(prefs.getString("setup_spot", null))
    fun saveSetupSpot(spot: SetupSpot) {
        if (!setupDone) prefs.edit().putString("setup_spot", spot.encode()).apply()
    }

    private fun loadPeople(): List<Person> {
        val raw = prefs.getString("people", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val apps = o.optJSONArray("apps")
                Person(
                    id = o.getString("id"),
                    name = o.optString("name", "Person ${i + 1}"),
                    avatar = o.optInt("avatar", 0),
                    color = o.optInt("color", 0),
                    allApps = o.optBoolean("allApps", true),
                    apps = if (apps == null) emptySet() else (0 until apps.length()).map { apps.getString(it) }.toSet(),
                    needsGrownUp = o.optBoolean("needsGrownUp", false),
                    sessionMin = o.optInt("sessionMin", 60),
                )
            }
        }.onFailure {
            dataParsedOk = false
            Diag.fail("family.load", it)
        }.getOrDefault(emptyList())
    }

    private fun savePeople() {
        val arr = JSONArray()
        people.forEach { p ->
            arr.put(JSONObject().apply {
                put("id", p.id); put("name", p.name); put("avatar", p.avatar); put("color", p.color)
                put("allApps", p.allApps); put("apps", JSONArray(p.apps.toList()))
                put("needsGrownUp", p.needsGrownUp); put("sessionMin", p.sessionMin)
            })
        }
        prefs.edit().putString("people", arr.toString()).apply()
        dataParsedOk = true
    }

    private fun loadMoved(): Map<String, String> = runCatching {
        val o = JSONObject(prefs.getString("moved", "{}") ?: "{}")
        o.keys().asSequence().associateWith { o.getString(it) }
    }.onFailure { Diag.fail("family.moved", it) }.getOrDefault(emptyMap())

    companion object {
        @Volatile private var inst: Family? = null
        fun get(ctx: Context): Family = inst ?: synchronized(this) { inst ?: Family(ctx.applicationContext).also { inst = it } }
    }
}
