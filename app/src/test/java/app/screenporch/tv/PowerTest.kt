package app.screenporch.tv

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Off has to mean off. Android and the TV decide what the power button sends over HDMI; Screen
 * Porch must never hold the box awake or turn the screen on, and it turns the box off only one way:
 * the guard's lock action, which is the power button's own path.
 */
class PowerTest {
    private val manifest = File("src/main/AndroidManifest.xml").readText()
    private val sources = File("src/main/java").walkTopDown().filter { it.extension == "kt" }.toList()

    @Test fun neverAsksForPowerPermissions() {
        val asked = listOf("WAKE_LOCK", "TURN_SCREEN_ON", "DISABLE_KEYGUARD", "DEVICE_POWER", "HDMI_CEC")
            .filter { manifest.contains("android.permission.$it\"") }
        assertEquals(emptyList<String>(), asked)
    }

    @Test fun neverKeepsTheScreenOnWakesItOrSleepsTheBox() {
        val banned = listOf(
            "keepScreenOn", "FLAG_KEEP_SCREEN_ON", "FLAG_TURN_SCREEN_ON", "setTurnScreenOn", "setShowWhenLocked",
            "newWakeLock", "goToSleep", "HdmiControlManager",
        )
        val found = sources.flatMap { f -> f.readText().let { t -> banned.filter { it in t }.map { "${f.name}: $it" } } }
        assertEquals(emptyList<String>(), found)
    }

    @Test fun turnsTheBoxOffOnlyThroughTheGuardsLockAction() {
        val users = sources.filter { "GLOBAL_ACTION_LOCK_SCREEN" in it.readText() }.map { it.name }
        assertEquals(listOf("HomeGuard.kt"), users)
    }
}
