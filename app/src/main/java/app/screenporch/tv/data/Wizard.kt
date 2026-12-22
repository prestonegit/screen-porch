package app.screenporch.tv.data

/**
 * Setting up one person, a page at a time. A caretaker gets a kind and a PIN; a kid gets a kind,
 * their apps, how they start watching, a caretaker PIN if none exists yet (limits don't hold without
 * one), then a session length or an optional PIN of their own.
 */
enum class PersonPage { KIND, PIN, APPS, START, CARETAKER_PIN, LENGTH }

object PersonWizard {
    /** The page after [page] for [p], or null when [p] is done. [caretakerPin]: some caretaker already has a PIN, or there's no caretaker to give one. */
    fun next(p: Person, page: PersonPage, caretakerPin: Boolean): PersonPage? = when (page) {
        PersonPage.KIND -> if (p.allApps) PersonPage.PIN else PersonPage.APPS
        PersonPage.APPS -> PersonPage.START
        PersonPage.START -> when {
            !caretakerPin -> PersonPage.CARETAKER_PIN
            p.needsGrownUp -> PersonPage.LENGTH
            else -> PersonPage.PIN
        }
        PersonPage.CARETAKER_PIN -> if (p.needsGrownUp) PersonPage.LENGTH else PersonPage.PIN
        PersonPage.PIN, PersonPage.LENGTH -> null
    }

    /** The page before [page] for [p], or null to leave this person (back to the one before, or People). */
    fun back(p: Person, page: PersonPage): PersonPage? = when (page) {
        PersonPage.KIND -> null
        PersonPage.APPS -> PersonPage.KIND
        PersonPage.START -> PersonPage.APPS
        PersonPage.PIN -> if (p.allApps) PersonPage.KIND else PersonPage.START
        // The caretaker PIN is set by then: going back skips it.
        PersonPage.CARETAKER_PIN, PersonPage.LENGTH -> PersonPage.START
    }

    /** Where to land when stepping back into a person from the one after: their last page. */
    fun last(p: Person): PersonPage = when {
        p.allApps -> PersonPage.PIN
        p.needsGrownUp -> PersonPage.LENGTH
        else -> PersonPage.PIN
    }
}

/**
 * Where first-run setup had got to, saved so a trip to Android Settings (or the box restarting
 * the app) picks up there instead of at the first screen.
 */
sealed interface SetupSpot {
    data object People : SetupSpot
    data class Person(val index: Int, val page: PersonPage) : SetupSpot
    data object Layout : SetupSpot
    data object Folders : SetupSpot
    data object Finish : SetupSpot

    fun encode(): String = when (this) {
        People -> "people"
        is Person -> "person:$index:${page.name}"
        Layout -> "layout"
        Folders -> "folders"
        Finish -> "finish"
    }

    companion object {
        fun decode(s: String?): SetupSpot? = when {
            s == null -> null
            s == "people" -> People
            s == "layout" -> Layout
            s == "folders" -> Folders
            s == "finish" -> Finish
            s.startsWith("person:") -> s.split(':').takeIf { it.size == 3 }?.let { (_, i, page) ->
                val index = i.toIntOrNull() ?: return null
                val pg = PersonPage.entries.firstOrNull { it.name == page } ?: return null
                Person(index, pg)
            }
            else -> null
        }
    }
}
