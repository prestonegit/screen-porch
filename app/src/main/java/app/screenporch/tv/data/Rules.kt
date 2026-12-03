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

/** Restricted profiles require a live Accessibility guard before setup can complete. */
fun canFinishSetup(anyRestricted: Boolean, guardReady: Boolean) = !anyRestricted || guardReady
