package app.screenporch.tv.data

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * What's free and what the Household Key unlocks.
 *
 * One profile is free forever. More than one profile (a household) is free for [TRIAL_DAYS] days
 * from when Screen Porch was first installed, then needs the Screen Porch Household Key: a separate
 * paid app on Google Play. Owning it is the unlock, so Screen Porch never needs Google's in-app
 * billing code, which would bring internet access and Google's own diagnostics.
 *
 * The trial runs from Android's first-install time, which clearing the app's data doesn't reset.
 * Only copies installed from Google Play are ever asked to unlock: builds from the source stay free.
 */
class Plan private constructor(private val ctx: Context) {
    private val prefs = ctx.getSharedPreferences("plan", Context.MODE_PRIVATE)
    private val pm = ctx.packageManager

    /** Re-read whenever Screen Porch comes back to the front (the key may have just been bought). */
    var hasKey by mutableStateOf(readKey()); private set

    fun refresh() { hasKey = readKey() }

    val trialEndsAt: Long
        get() = prefs.getLong(DEBUG_TRIAL_END, 0L).takeIf { it > 0 }
            ?: (pm.getPackageInfo(ctx.packageName, 0).firstInstallTime + TRIAL_DAYS * DAY_MS)

    /** Play copies only, or a debug build told to act like one. */
    private val gated: Boolean
        get() = prefs.getLong(DEBUG_TRIAL_END, 0L) > 0 || installer() == PLAY_STORE

    fun daysLeft(now: Long = System.currentTimeMillis()) = daysLeft(trialEndsAt, now)

    /** 1-based day of the trial (for on-device diagnostics). */
    fun trialDay(now: Long = System.currentTimeMillis()): Int {
        val startedAt = trialEndsAt - TRIAL_DAYS * DAY_MS
        return (((now - startedAt).coerceAtLeast(0L) / DAY_MS) + 1L).toInt()
    }

    /** A household that has to get the key (or go down to one profile) before carrying on. */
    fun mustUnlock(people: Int, now: Long = System.currentTimeMillis()): Boolean {
        refresh() // the key may have been installed or removed while Screen Porch stayed in front
        return mustUnlock(gated, hasKey, people, trialEndsAt, now)
    }

    /** Adding a second person once the free days are over needs the key. */
    fun mayAddPerson(people: Int, now: Long = System.currentTimeMillis()) = !mustUnlock(people + 1, now)

    /** Debug builds only: pretend this is a Play copy whose free days end in [days] (negative: already over). */
    fun debugTrial(days: Float?) {
        prefs.edit().apply {
            if (days == null) remove(DEBUG_TRIAL_END) else putLong(DEBUG_TRIAL_END, System.currentTimeMillis() + (days * DAY_MS).toLong())
        }.apply()
    }

    private fun installer(): String? = runCatching {
        if (Build.VERSION.SDK_INT >= 30) pm.getInstallSourceInfo(ctx.packageName).installingPackageName
        else @Suppress("DEPRECATION") pm.getInstallerPackageName(ctx.packageName)
    }.onFailure { Diag.fail("plan.installer", it) }.getOrNull()

    /** Installed, and signed with the same key as Screen Porch (so a look-alike can't unlock it). */
    private fun readKey(): Boolean = runCatching {
        pm.getPackageInfo(KEY_PACKAGE, 0)
        pm.checkSignatures(ctx.packageName, KEY_PACKAGE) == PackageManager.SIGNATURE_MATCH
    }.onFailure {
        // NameNotFoundException is the normal state when the Household Key isn't installed.
        if (it !is PackageManager.NameNotFoundException) Diag.fail("plan.key", it)
    }.getOrDefault(false)

    companion object {
        const val KEY_PACKAGE = "app.screenporch.tv.key"
        const val TRIAL_DAYS = 30
        private const val DAY_MS = 24 * 60 * 60 * 1000L
        private const val PLAY_STORE = "com.android.vending"
        private const val DEBUG_TRIAL_END = "debug_trial_end"

        fun mustUnlock(gated: Boolean, hasKey: Boolean, people: Int, trialEndsAt: Long, now: Long) =
            gated && !hasKey && people > 1 && now >= trialEndsAt

        fun daysLeft(trialEndsAt: Long, now: Long) = ((trialEndsAt - now + DAY_MS - 1) / DAY_MS).coerceAtLeast(0).toInt()

        @Volatile private var instance: Plan? = null
        fun get(ctx: Context): Plan = instance ?: synchronized(this) {
            instance ?: Plan(ctx.applicationContext).also { instance = it }
        }
    }
}
