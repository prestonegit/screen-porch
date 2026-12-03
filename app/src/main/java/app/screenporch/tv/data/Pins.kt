package app.screenporch.tv.data

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

/**
 * PINs are stored salted and hashed, never in plain text, one per person, plus the household's
 * recovery code. Backups are off in the manifest. Wrong guesses are counted here too, so leaving
 * the PIN screen and coming back doesn't reset the wait.
 */
class PinStore(
    private val prefs: SharedPreferences,
    /** The [SystemClock.elapsedRealtime] clock; tests pass their own. */
    private val clock: () -> Long = { SystemClock.elapsedRealtime() },
) {
    constructor(ctx: Context) : this(ctx.getSharedPreferences("pins", Context.MODE_PRIVATE))

    private fun key(id: String) = "pin_$id"

    fun isSet(id: String) = prefs.contains(key(id))

    fun set(id: String, pin: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val saltB64 = Base64.getEncoder().encodeToString(salt)
        prefs.edit().putString(key(id), "$saltB64:${hash(salt, pin)}").apply()
    }

    fun clear(id: String) = prefs.edit().remove(key(id)).apply()

    fun check(id: String, pin: String): Boolean = runCatching {
        val stored = prefs.getString(key(id), null) ?: return false
        val (saltB64, digest) = stored.split(":", limit = 2).takeIf { it.size == 2 } ?: return false
        val salt = Base64.getDecoder().decode(saltB64)
        MessageDigest.isEqual(hash(salt, pin).toByteArray(), digest.toByteArray())
    }.onFailure { Diag.fail("pin.check", it) }.getOrDefault(false)

    /** When [lock] (a PIN screen kind) opens again, on the [SystemClock.elapsedRealtime] clock; 0 when open now. */
    fun lockedUntil(lock: String): Long {
        val until = prefs.getLong("lock_$lock", 0L)
        val now = clock()
        // After a restart the clock starts again from zero: a wait that now looks far too long is from before.
        return if (until <= now || until - now > MAX_LOCK_MS) 0L else until
    }

    /** One more wrong guess on [lock]; returns when it opens again (0 if it isn't locked yet). */
    fun fail(lock: String, maxTries: Int, lockMs: Long): Long {
        val fails = prefs.getInt("fails_$lock", 0) + 1
        return if (fails >= maxTries) {
            val until = clock() + lockMs
            prefs.edit().putInt("fails_$lock", 0).putLong("lock_$lock", until).apply()
            Diag.event("pin.lockout")
            until
        } else {
            prefs.edit().putInt("fails_$lock", fails).apply()
            0L
        }
    }

    fun passed(lock: String) = prefs.edit().remove("fails_$lock").remove("lock_$lock").apply()

    private fun hash(salt: ByteArray, pin: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        md.update(salt)
        return Base64.getEncoder().encodeToString(md.digest(pin.toByteArray()))
    }

    companion object {
        const val RECOVERY = "household_recovery"
        private const val MAX_LOCK_MS = 10 * 60_000L

        /** Eight random digits. */
        fun newRecoveryCode(): String {
            val r = SecureRandom()
            return (1..8).joinToString("") { r.nextInt(10).toString() }
        }
    }
}
