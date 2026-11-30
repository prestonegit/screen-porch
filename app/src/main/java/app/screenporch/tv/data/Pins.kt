package app.screenporch.tv.data

import android.content.Context
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

/** PINs are stored salted and hashed, never in plain text, one per person. Backups are off in the manifest. */
class PinStore(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("pins", Context.MODE_PRIVATE)

    private fun key(id: String) = "pin_$id"

    fun isSet(id: String) = prefs.contains(key(id))

    fun set(id: String, pin: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val saltB64 = Base64.getEncoder().encodeToString(salt)
        prefs.edit().putString(key(id), "$saltB64:${hash(salt, pin)}").apply()
    }

    fun clear(id: String) = prefs.edit().remove(key(id)).apply()

    fun check(id: String, pin: String): Boolean {
        val stored = prefs.getString(key(id), null) ?: return false
        val (saltB64, digest) = stored.split(":", limit = 2).takeIf { it.size == 2 } ?: return false
        val salt = Base64.getDecoder().decode(saltB64)
        return MessageDigest.isEqual(hash(salt, pin).toByteArray(), digest.toByteArray())
    }

    private fun hash(salt: ByteArray, pin: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        md.update(salt)
        return Base64.getEncoder().encodeToString(md.digest(pin.toByteArray()))
    }
}
