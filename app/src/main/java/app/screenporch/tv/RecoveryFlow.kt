package app.screenporch.tv

/** What the recovery-code flow needs from the household: [app.screenporch.tv.data.Family] in the app, a fake in tests. */
interface RecoveryHousehold {
    /** Every-app person with a PIN. */
    fun isCaretaker(id: String): Boolean
    /** A caretaker PIN exists but no recovery code does. */
    val needsRecovery: Boolean
    /** Makes a new code (any old one stops working) and returns it. */
    fun newRecovery(): String
}

/**
 * When the household's recovery code is offered, made and shown. The code resets a caretaker PIN, so:
 *
 * - It's offered only to a caretaker who has just proved who they are: created their PIN in setup,
 *   unlocked with it, or set a new one with the old code. A restricted profile that signs in or is
 *   started goes straight on to its own screen; a missing code waits for the next caretaker.
 * - The offer starts hidden. No code is made or replaced until the caretaker chooses
 *   "Show recovery code", so walking away leaves the household's credential as it was.
 * - The code lives only on that one screen, and is gone once they leave it.
 */
class RecoveryFlow(private val household: RecoveryHousehold) {

    /** [id] just unlocked, was started, or created their PIN in setup, and is heading for [next]. */
    fun afterSignIn(id: String, next: Screen): Screen =
        if (household.needsRecovery && household.isCaretaker(id)) Screen.ShowCode(id, next) else next

    /** Caretaker [id] used the recovery code to set a new PIN: that code is spent, so offer a fresh one. */
    fun afterRecovered(id: String, next: Screen): Screen =
        if (household.isCaretaker(id)) Screen.ShowCode(id, next) else next

    /** "Show recovery code": only now is a code made, and only for the caretaker it was offered to. */
    fun reveal(s: Screen.ShowCode): Screen = when {
        s.code != null -> s
        household.isCaretaker(s.by) -> s.copy(code = household.newRecovery())
        else -> s.next
    }

    /** Back on the prompt, or "I've saved it": on to where they were going. Nothing is made or kept. */
    fun leave(s: Screen.ShowCode): Screen = s.next

    /** The launcher went to the background with the code up: put it away, back to the hidden prompt. */
    fun hide(s: Screen.ShowCode): Screen = if (s.code == null) s else s.copy(code = null)
}
