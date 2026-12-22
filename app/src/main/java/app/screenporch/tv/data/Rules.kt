package app.screenporch.tv.data

/** What the house rules say about the app now on screen. */
enum class Verdict { ALLOW, ASK_WHO, TIME_UP, BLOCKED }

/**
 * The house rules, kept free of Android so they can be tested.
 * - Before setup is finished, nothing is enforced.
 * - With nobody picked, and anyone in the family having limits, ask who's watching first.
 * - Every-app people can open anything; others only their apps, and only while their session lasts.
 */
fun verdict(setupDone: Boolean, anyRestricted: Boolean, person: Person?, expired: Boolean, pkg: String): Verdict = when {
    !setupDone -> Verdict.ALLOW
    person == null -> if (anyRestricted) Verdict.ASK_WHO else Verdict.ALLOW
    !person.restricted -> Verdict.ALLOW
    expired -> Verdict.TIME_UP
    !person.mayOpen(pkg) -> Verdict.BLOCKED
    else -> Verdict.ALLOW
}

/**
 * The box just woke up. Its session ended when it went to sleep, so whoever turned it on has to say
 * who they are: Screen Porch comes up at once, before Google's wake screen hands back the app that
 * was playing. Only where the guard would ask anyway; with nobody limited, any app is fine.
 */
fun locksOnWake(setupDone: Boolean, anyRestricted: Boolean): Boolean =
    verdict(setupDone, anyRestricted, person = null, expired = false, pkg = "") == Verdict.ASK_WHO

/**
 * Nobody has pressed a button on Screen Porch's own screens: after five minutes the calm drawing
 * comes up, and fifteen minutes after that the box turns off, the same way its power button does.
 * Apps aren't timed: a film can run an hour without a press. The box's own screensaver and sleep
 * timers still apply, and whichever comes first wins.
 */
enum class Rest { AWAKE, CALM, OFF }

const val CALM_AFTER_MS = 5 * 60_000L
const val OFF_AFTER_CALM_MS = 15 * 60_000L

fun restAt(idleMs: Long): Rest = when {
    idleMs >= CALM_AFTER_MS + OFF_AFTER_CALM_MS -> Rest.OFF
    idleMs >= CALM_AFTER_MS -> Rest.CALM
    else -> Rest.AWAKE
}

/** How long until [restAt] moves on from where [idleMs] puts it (0 once it's time to turn off). */
fun untilNextRest(idleMs: Long): Long = when (restAt(idleMs)) {
    Rest.AWAKE -> CALM_AFTER_MS - idleMs
    Rest.CALM -> CALM_AFTER_MS + OFF_AFTER_CALM_MS - idleMs
    Rest.OFF -> 0L
}

/** Which heads-up is due with [leftMs] remaining: 5 or 1 (minutes), or null for none. */
fun headsUpMark(leftMs: Long): Int? = when {
    leftMs <= 0 -> null
    leftMs <= 60_000 -> 1
    leftMs <= 5 * 60_000 -> 5
    else -> null
}

/**
 * Whether a window change means [pkg] is now the app in front. Screen Porch's own windows only
 * count when they are its main screen: the heads-up badge is ours too, and must not make the guard
 * think the kid has left the app they are watching.
 */
fun isForegroundChange(pkg: String, className: String?, self: String, selfMain: String): Boolean =
    pkg != self || className == selfMain

/**
 * Limits hold only behind a caretaker's PIN: without one, a kid could pick an every-app profile or
 * switch the guard off in Settings. [hasPin] says whether a person has one.
 */
fun limitsHold(people: List<Person>, hasPin: (String) -> Boolean): Boolean =
    people.none { it.restricted } || people.any { it.allApps && hasPin(it.id) }

/** Restricted profiles require a live Accessibility guard before setup can complete. */
fun canFinishSetup(anyRestricted: Boolean, guardReady: Boolean) = !anyRestricted || guardReady
