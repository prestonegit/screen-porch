package app.screenporch.tv

import android.content.SharedPreferences
import app.screenporch.tv.data.PinStore
import app.screenporch.tv.data.Verdict
import app.screenporch.tv.ui.FORGOT_AFTER
import app.screenporch.tv.ui.showsForgotPin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PinTest {
    private var now = 1_000_000L
    private val prefs = FakePrefs()
    private fun store() = PinStore(prefs) { now }

    // "Forgot PIN?": hidden from kids' idle button-pressing, there for a caretaker who really forgot

    @Test fun forgotPinStaysHiddenUntilThePinHasReallyGoneWrong() {
        assertFalse(showsForgotPin(misses = 0, locked = false))
        assertFalse(showsForgotPin(misses = FORGOT_AFTER - 1, locked = false))
        assertTrue(showsForgotPin(misses = FORGOT_AFTER, locked = false))
    }

    @Test fun aLockoutAlwaysShowsForgotPin() {
        // Coming back to a locked PIN screen starts the count again, but the lockout itself still shows the way out.
        assertTrue(showsForgotPin(misses = 0, locked = true))
    }

    @Test fun forgotPinShowsBeforeTheLockout() {
        // A caretaker sees it while they can still try: before the 5th wrong PIN locks the screen.
        assertTrue(FORGOT_AFTER < 5)
    }

    // PINs

    @Test fun aPinChecksOnlyAgainstItself() {
        val pins = store()
        pins.set("mum", "1234")
        assertTrue(pins.check("mum", "1234"))
        assertFalse(pins.check("mum", "4321"))
        assertFalse(pins.check("leo", "1234"))
    }

    @Test fun pinsAreNeverStoredInPlainText() {
        store().set("mum", "1234")
        assertFalse(prefs.map.values.any { it.toString().contains("1234") })
    }

    @Test fun aClearedPinNoLongerOpens() {
        val pins = store()
        pins.set("mum", "1234")
        pins.clear("mum")
        assertFalse(pins.isSet("mum"))
        assertFalse(pins.check("mum", "1234"))
    }

    @Test fun viewerSuccessDoesNotResetCaretakerFailures() {
        val pins = store()
        val caretaker = app.screenporch.tv.ui.profileLock(false, "caretaker")
        assertEquals("pin", caretaker)
        repeat(2) { pins.fail(caretaker, 3, 30_000) }
        pins.passed(app.screenporch.tv.ui.profileLock(true, "viewer"))
        assertEquals(now + 30_000, pins.fail(caretaker, 3, 30_000))
    }

    // Lockout

    @Test fun locksAfterTheLastTryAndOpensWhenTheWaitIsOver() {
        val pins = store()
        assertEquals(0L, pins.fail("pin", 3, 30_000))
        assertEquals(0L, pins.fail("pin", 3, 30_000))
        assertEquals(now + 30_000, pins.fail("pin", 3, 30_000))
        assertEquals(now + 30_000, pins.lockedUntil("pin"))
        now += 30_000
        assertEquals(0L, pins.lockedUntil("pin"))
    }

    @Test fun leavingThePinScreenDoesNotResetTheWait() {
        repeat(3) { store().fail("pin", 3, 30_000) }
        now += 10_000
        assertEquals(now + 20_000, store().lockedUntil("pin")) // a fresh store reads the saved lock
    }

    @Test fun aRightPinClearsTheWrongGuesses() {
        val pins = store()
        pins.fail("pin", 3, 30_000)
        pins.fail("pin", 3, 30_000)
        pins.passed("pin")
        assertEquals(0L, pins.fail("pin", 3, 30_000)) // counting starts again
    }

    @Test fun aRestartDoesNotLeaveTheTvLockedForever() {
        repeat(3) { store().fail("pin", 3, 30_000) }
        now = 5_000 // the clock starts again from zero after a restart
        assertEquals(0L, store().lockedUntil("pin"))
    }

    @Test fun thePinAndRecoveryCodeLockSeparately() {
        val pins = store()
        repeat(3) { pins.fail("recovery", 3, 30_000) }
        assertEquals(0L, pins.lockedUntil("pin"))
        assertTrue(pins.lockedUntil("recovery") > 0)
    }

    // Recovery code

    @Test fun recoveryCodesAreEightDigits() {
        repeat(50) { assertTrue(PinStore.newRecoveryCode().matches(Regex("\\d{8}"))) }
    }

    @Test fun aNewRecoveryCodeReplacesTheOldOne() {
        val pins = store()
        val old = PinStore.newRecoveryCode()
        pins.set(PinStore.RECOVERY, old)
        var new = PinStore.newRecoveryCode()
        while (new == old) new = PinStore.newRecoveryCode()
        pins.set(PinStore.RECOVERY, new)
        assertTrue(pins.check(PinStore.RECOVERY, new))
        assertFalse(pins.check(PinStore.RECOVERY, old))
    }

    // Settings guard

    private val settings = "com.google.android.tv.settings"

    @Test fun kidsAreAskedForAGrownUpPinInSettings() {
        assertTrue(HomeGuard.asksForSettingsPin(settings, Verdict.BLOCKED, passValid = false, grownUpPinExists = true))
        assertTrue(HomeGuard.asksForSettingsPin("com.android.packageinstaller", Verdict.TIME_UP, false, true))
    }

    @Test fun grownUpsGoStraightIntoSettings() {
        assertFalse(HomeGuard.asksForSettingsPin(settings, Verdict.ALLOW, false, true))
    }

    @Test fun anOpenPassLetsSettingsStay() {
        assertFalse(HomeGuard.asksForSettingsPin(settings, Verdict.BLOCKED, passValid = true, grownUpPinExists = true))
    }

    @Test fun noGrownUpPinMeansNothingToAskFor() {
        assertFalse(HomeGuard.asksForSettingsPin(settings, Verdict.BLOCKED, passValid = false, grownUpPinExists = false))
    }

    @Test fun otherAppsAreNotGuardedHere() {
        assertFalse(HomeGuard.asksForSettingsPin("com.netflix.ninja", Verdict.BLOCKED, false, true))
    }

    @Test fun thePassEndsOnLeavingSettings() {
        assertTrue(HomeGuard.leavesSettings("com.netflix.ninja"))
        assertFalse(HomeGuard.leavesSettings(settings))
        assertFalse(HomeGuard.leavesSettings("com.google.android.packageinstaller"))
    }

    @Test fun thePassLastsTenMinutesAtMost() {
        SettingsPass.grant(now = 0)
        assertTrue(SettingsPass.valid(now = 10 * 60_000L - 1))
        assertFalse(SettingsPass.valid(now = 10 * 60_000L))
        SettingsPass.grant(now = 0)
        SettingsPass.end()
        assertFalse(SettingsPass.valid(now = 1))
    }
}

/** Just enough SharedPreferences for the stores, kept in a map. */
class FakePrefs : SharedPreferences {
    val map = mutableMapOf<String, Any?>()

    override fun getAll(): Map<String, *> = map
    override fun getString(key: String, def: String?) = map[key] as String? ?: def
    @Suppress("UNCHECKED_CAST")
    override fun getStringSet(key: String, def: Set<String>?) = map[key] as Set<String>? ?: def
    override fun getInt(key: String, def: Int) = map[key] as Int? ?: def
    override fun getLong(key: String, def: Long) = map[key] as Long? ?: def
    override fun getFloat(key: String, def: Float) = map[key] as Float? ?: def
    override fun getBoolean(key: String, def: Boolean) = map[key] as Boolean? ?: def
    override fun contains(key: String) = key in map
    override fun registerOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
    override fun unregisterOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit

    override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
        private val puts = mutableMapOf<String, Any?>()
        private val removes = mutableSetOf<String>()
        private var clear = false
        override fun putString(k: String, v: String?) = apply { puts[k] = v }
        override fun putStringSet(k: String, v: Set<String>?) = apply { puts[k] = v }
        override fun putInt(k: String, v: Int) = apply { puts[k] = v }
        override fun putLong(k: String, v: Long) = apply { puts[k] = v }
        override fun putFloat(k: String, v: Float) = apply { puts[k] = v }
        override fun putBoolean(k: String, v: Boolean) = apply { puts[k] = v }
        override fun remove(k: String) = apply { removes += k }
        override fun clear() = apply { clear = true }
        override fun commit(): Boolean { apply(); return true }
        override fun apply() {
            if (clear) map.clear()
            removes.forEach { map.remove(it) }
            map.putAll(puts)
        }
    }
}
