package app.screenporch.tv

import app.screenporch.tv.data.canFinishSetup
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SetupTest {
    @Test fun restrictedHouseholdRequiresLiveGuard() {
        assertFalse(canFinishSetup(anyRestricted = true, guardReady = false))
        assertTrue(canFinishSetup(anyRestricted = true, guardReady = true))
    }
    @Test fun unrestrictedLauncherDoesNotRequireAccessibility() {
        assertTrue(canFinishSetup(anyRestricted = false, guardReady = false))
        assertTrue(canFinishSetup(anyRestricted = false, guardReady = true))
    }
}
