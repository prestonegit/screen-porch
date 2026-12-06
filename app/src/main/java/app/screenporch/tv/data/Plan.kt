package app.screenporch.tv.data

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.time.ZonedDateTime

/**
 * What's free and what the Household Key unlocks.
 *
 * Screen Porch is free forever as a simple home screen: every app, in folders or a grid, in any look,
 * private and offline. The household (profiles, PINs, app limits, timed sessions and screen time) is
 * free for [TRIAL_DAYS] days from when Screen Porch was first installed, then needs the Screen Porch
 * Household Key: a separate paid app on Google Play. Owning it is the unlock, so Screen Porch never
 * needs Google's in-app billing code, which would bring internet access and Google's own diagnostics.
 *
 * Nobody should be surprised: the free month's last [ENDING_DAYS] days are said quietly, and after it
 * a household has [GRACE_DAYS] more days to choose, asked only when a caretaker is on their own time
 * (never while a kid waits for a session) and at most once a day. Only then must they choose.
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

    /** The last day to choose, once the free month is over. */
    val chooseBy: Long get() = trialEndsAt + GRACE_DAYS * DAY_MS

    /** Where this TV stands with the free month. */
    fun standing(now: Long = System.currentTimeMillis()): Standing {
        refresh() // the key may have been installed or removed while Screen Porch stayed in front
        return standing(gated, hasKey, trialEndsAt, now)
    }

    /** [standing] as last read, without looking for the key again: safe while drawing a screen. */
    fun shownStanding(now: Long = System.currentTimeMillis()) = standing(gated, hasKey, trialEndsAt, now)

    /** A [household] that has to get the key (or go down to the free home screen) before carrying on. */
    fun mustUnlock(household: Boolean, now: Long = System.currentTimeMillis()) = household && standing(now) == Standing.OVER

    /**
     * Show the Household Key screen now? Only to a [household]. Once the days to choose are over, always.
     * In the week before, only at a [calm] moment (a caretaker on their own time) and not after "Remind me tomorrow".
     */
    fun shouldAsk(household: Boolean, calm: Boolean, now: Long = System.currentTimeMillis()) =
        asks(standing(now), household, calm, prefs.getLong(REMIND_AT, 0L), now)

    /** "Remind me tomorrow". */
    fun remindTomorrow(now: ZonedDateTime = ZonedDateTime.now()) {
        prefs.edit().putLong(REMIND_AT, remindAt(now)).apply()
    }

    /** Turning on something new from the household (another person, a PIN, app limits). */
    fun mayStart(now: Long = System.currentTimeMillis()) = mayStart(standing(now))

    /** Debug builds only: pretend this is a Play copy whose free days end in [days] (negative: already over). */
    fun debugTrial(days: Float?) {
        prefs.edit().apply {
            if (days == null) remove(DEBUG_TRIAL_END) else putLong(DEBUG_TRIAL_END, System.currentTimeMillis() + (days * DAY_MS).toLong())
            remove(REMIND_AT)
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
        /** The key's Google Play page, for a phone to open (from the QR code) or the TV's browser. */
        const val KEY_WEB_URL = "https://play.google.com/store/apps/details?id=$KEY_PACKAGE"
        const val TRIAL_DAYS = 30
        /** The free month's last days, said quietly so its end is no surprise. */
        const val ENDING_DAYS = 7
        /** Days to choose after the free month, before a household must. */
        const val GRACE_DAYS = 7
        private const val DAY_MS = 24 * 60 * 60 * 1000L
        private const val PLAY_STORE = "com.android.vending"
        private const val DEBUG_TRIAL_END = "debug_trial_end"
        private const val REMIND_AT = "remind_at"

        fun standing(gated: Boolean, hasKey: Boolean, trialEndsAt: Long, now: Long): Standing = when {
            !gated || hasKey -> Standing.KEY
            now >= trialEndsAt + GRACE_DAYS * DAY_MS -> Standing.OVER
            now >= trialEndsAt -> Standing.GRACE
            now >= trialEndsAt - ENDING_DAYS * DAY_MS -> Standing.ENDING
            else -> Standing.TRIAL
        }

        fun asks(standing: Standing, household: Boolean, calm: Boolean, remindAt: Long, now: Long) = household && when (standing) {
            Standing.OVER -> true
            Standing.GRACE -> calm && now >= remindAt
            else -> false
        }

        /** Something new from the household is free in the free month, then comes with the key. */
        fun mayStart(standing: Standing) = standing <= Standing.ENDING

        /**
         * The household's own screens (screen time): through the free month, and for a [household]
         * through its week to choose. A free home screen doesn't have them.
         */
        fun householdOn(standing: Standing, household: Boolean) =
            standing <= Standing.ENDING || (household && standing == Standing.GRACE)

        /** "Tomorrow": not before the next day starts, and at least twelve hours away. */
        fun remindAt(now: ZonedDateTime): Long = maxOf(
            now.toLocalDate().plusDays(1).atStartOfDay(now.zone).toInstant().toEpochMilli(),
            now.toInstant().toEpochMilli() + 12 * 60 * 60 * 1000L,
        )

        fun daysLeft(trialEndsAt: Long, now: Long) = ((trialEndsAt - now + DAY_MS - 1) / DAY_MS).coerceAtLeast(0).toInt()

        @Volatile private var instance: Plan? = null
        fun get(ctx: Context): Plan = instance ?: synchronized(this) {
            instance ?: Plan(ctx.applicationContext).also { instance = it }
        }
    }
}

/** Where a TV stands with the free month, in order. */
enum class Standing {
    /** The Household Key is installed, or this is a build from source: everything, for good. */
    KEY,
    /** The free month, with more than [Plan.ENDING_DAYS] days to go. */
    TRIAL,
    /** The free month's last days. */
    ENDING,
    /** The free month is over: a household has [Plan.GRACE_DAYS] days to choose, asked at calm moments only. */
    GRACE,
    /** The days to choose are over too: a household chooses before carrying on. */
    OVER,
}
