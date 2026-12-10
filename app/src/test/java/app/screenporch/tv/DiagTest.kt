package app.screenporch.tv

import app.screenporch.tv.data.Diag
import app.screenporch.tv.data.DiagEntry
import app.screenporch.tv.data.DiagState
import app.screenporch.tv.data.DiagStore
import app.screenporch.tv.ui.encodeQrMatrix
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.io.path.createTempDirectory

class DiagTest {

    private fun sampleState(entries: List<DiagEntry>) = DiagState(
        versionName = "0.9.0-beta",
        versionCode = 2,
        androidRelease = "14",
        sdkInt = 34,
        device = "Google Chromecast",
        locale = "en-US",
        usageAccess = true,
        overlayAllowed = false,
        accessibilityEnabled = true,
        homeGuardRunning = true,
        isDefaultHome = false,
        profiles = 3,
        familyDataExists = true,
        familyDataParsed = true,
        trialDay = 12,
        daysLeft = 18,
        keyInstalled = false,
        unlocked = true,
        entries = entries,
    )

    @Test
    fun ringBufferCapsAtMaxEntries() {
        var t = 1_700_000_000L
        val store = DiagStore(file = null, clockSec = { t++ }, async = false)
        for (i in 1..150) {
            store.event("ev.$i")
        }
        val entries = store.entries()
        assertEquals(DiagStore.MAX_ENTRIES, entries.size)
        assertEquals("ev.51", entries.first().code)
        assertEquals("ev.150", entries.last().code)
    }

    @Test
    fun repeatCollapsingMergesSameCodeAndExceptionOnly() {
        var t = 1_700_000_100L
        val store = DiagStore(file = null, clockSec = { t }, async = false)

        store.fail("family.load", IllegalStateException("first"))
        t += 60
        store.fail("family.load", IllegalStateException("second"))
        t += 60
        store.fail("family.load", IllegalArgumentException("different class"))
        t += 60
        store.fail("family.load", IllegalStateException("third"))

        val entries = store.entries()
        assertEquals(2, entries.size)

        val argEntry = entries.first { it.ex.endsWith("IllegalArgumentException") }
        assertEquals(1, argEntry.count)
        assertEquals(1_700_000_220L, argEntry.firstSec)
        assertEquals(1_700_000_220L, argEntry.lastSec)

        val stateEntry = entries.first { it.ex.endsWith("IllegalStateException") }
        assertEquals(3, stateEntry.count)
        assertEquals(1_700_000_100L, stateEntry.firstSec)
        assertEquals(1_700_000_280L, stateEntry.lastSec)
    }

    @Test
    fun persistsToDiskAndRespectsFileCap() {
        val dir = createTempDirectory(prefix = "diag-test-").toFile()
        try {
            val file = File(dir, "diag.json")
            var t = 1_700_001_000L
            val writer = DiagStore(file = file, clockSec = { t++ }, async = false)
            writer.event("setup.done")
            writer.fail("family.load", RuntimeException("boom"))
            writer.fail("family.load", RuntimeException("boom again"))

            assertTrue(file.exists())
            assertTrue(file.length() <= DiagStore.MAX_FILE_BYTES)

            val reader = DiagStore(file = file, clockSec = { t }, async = false)
            val loaded = reader.entries()
            assertEquals(2, loaded.size)
            assertEquals("setup.done", loaded[0].code)
            assertEquals("family.load", loaded[1].code)
            assertEquals(2, loaded[1].count)
            assertEquals("java.lang.RuntimeException", loaded[1].ex)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun startupEventsKeepSavedHistory() {
        val dir = createTempDirectory(prefix = "diag-test-").toFile()
        try {
            val file = File(dir, "diag.json")
            DiagStore(file = file, clockSec = { 1_700_001_000L }, async = false).event("earlier.launch")

            // Recorded at once, before the background load has merged the saved history.
            val store = DiagStore(file = file, clockSec = { 1_700_002_000L }, async = true)
            store.event("guard.connected")
            store.flush()

            val codes = DiagStore(file = file, async = false).entries().map { it.code }
            assertEquals(listOf("earlier.launch", "guard.connected"), codes)

            // A crash written straight from the failing thread still keeps everything before it.
            store.fail("crash", IllegalStateException(), sync = true)
            store.flush()
            val after = DiagStore(file = file, async = false).entries().map { it.code }
            assertEquals(listOf("earlier.launch", "guard.connected", "crash"), after)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun mergeEarlyPreservesFailuresCountsAndFrames() {
        val dir = createTempDirectory(prefix = "diag-early-").toFile()
        try {
            val file = File(dir, "diag.json")
            DiagStore(file = file, clockSec = { 1_700_000_100L }, async = false).event("earlier.launch")

            val preInit = DiagStore(file = null, clockSec = { 1_700_000_200L }, async = false)
            preInit.event("boot.event")
            preInit.event("boot.event")
            preInit.fail("boot.fail", IllegalStateException("secret"))

            val store = DiagStore(file = file, clockSec = { 1_700_000_300L }, async = true)
            store.mergeEarly(preInit.entries())
            store.flush()

            val persisted = DiagStore(file = file, async = false).entries()
            assertEquals(listOf("earlier.launch", "boot.event", "boot.fail"), persisted.map { it.code })
            assertEquals(2, persisted[1].count)
            assertEquals(1_700_000_200L, persisted[1].firstSec)
            assertEquals("java.lang.IllegalStateException", persisted[2].ex)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun clearDuringStartupDoesNotResurrectSavedHistory() {
        val dir = createTempDirectory(prefix = "diag-clear-").toFile()
        try {
            val file = File(dir, "diag.json")
            DiagStore(file = file, clockSec = { 1_700_000_100L }, async = false).event("earlier.launch")

            val store = DiagStore(file = file, clockSec = { 1_700_000_200L }, async = true)
            store.clear()
            store.flush()

            assertTrue(store.entries().isEmpty())
            assertTrue(DiagStore(file = file, async = false).entries().isEmpty())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun privacyStripsSensitiveMessagesAndExternalFrames() {
        val dir = createTempDirectory(prefix = "diag-privacy-").toFile()
        try {
            val file = File(dir, "diag.json")
            val store = DiagStore(file = file, clockSec = { 1_700_002_000L }, async = false)

            val secrets = listOf(
                "Emma",
                "PIN=7492",
                "com.netflix.ninja",
                "usage=420min",
                "SUPER_SECRET_MESSAGE",
            )
            val ex = IllegalStateException(
                "Failed for child Emma with PIN=7492 opening com.netflix.ninja (usage=420min) SUPER_SECRET_MESSAGE",
                RuntimeException("Nested cause with Emma and PIN=7492"),
            ).apply {
                stackTrace = arrayOf(
                    StackTraceElement("android.app.ActivityThread", "performLaunch", "ActivityThread.java", 100),
                    StackTraceElement("com.netflix.ninja.SecretActivity", "onCreate", "SecretActivity.java", 42),
                    StackTraceElement("app.screenporch.tv.data.Family", "loadPeople", "Family.kt", 150),
                    StackTraceElement("app.screenporch.tv.data.Family", "<init>", "Family.kt", 43),
                    StackTraceElement("app.screenporch.tv.MainActivity", "onCreate", "MainActivity.kt", 167),
                    StackTraceElement("app.screenporch.tv.ExtraFrame", "shouldBeTrimmed", "ExtraFrame.kt", 99),
                )
            }

            store.fail("family.load", ex)
            val entries = store.entries()
            assertEquals(1, entries.size)

            // Only top 3 frames from our own package are kept.
            assertEquals(
                listOf("data.Family.loadPeople:150", "data.Family.<init>:43", "MainActivity.onCreate:167"),
                entries[0].frames,
            )

            val diskText = file.readText()
            val state = sampleState(entries)
            val snapshotText = Diag.snapshot(state)
            val encoded = Diag.encodeSupport(state)
            val decodedJson = Diag.decodePayloadJson(encoded.payload)

            val allOutputs = listOf(diskText, snapshotText, encoded.url, decodedJson)
            for (secret in secrets) {
                for (out in allOutputs) {
                    assertFalse("Leaked '$secret' in: $out", out.contains(secret, ignoreCase = true))
                }
            }
            assertFalse(decodedJson.contains("ActivityThread"))
            assertFalse(decodedJson.contains("shouldBeTrimmed"))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun payloadRoundTripsAndEnforcesSizeCapWithTruncation() {
        // Small buffer: no truncation, clean round-trip.
        val smallEntries = (1..8).map { i ->
            DiagEntry(
                code = "ev.$i",
                ex = if (i % 2 == 0) "java.lang.IllegalStateException" else "",
                frames = if (i % 2 == 0) listOf("data.Family.loadPeople:150") else emptyList(),
                count = i,
                firstSec = 1_700_000_000L + i,
                lastSec = 1_700_000_100L + i,
            )
        }
        val smallEncoded = Diag.encodeSupport(sampleState(smallEntries))
        assertTrue(smallEncoded.url.startsWith("${Diag.SUPPORT_BASE_URL}#"))
        assertTrue("Expected <= 900 bytes, got ${smallEncoded.url.length}", smallEncoded.url.length <= Diag.MAX_QR_URL_BYTES)
        assertFalse(smallEncoded.truncated)
        assertEquals(8, smallEncoded.includedEntries)

        val smallJson = Diag.decodePayloadJson(smallEncoded.payload)
        assertTrue(smallJson.contains("\"v\":\"0.9.0-beta\""))
        assertTrue(smallJson.contains("\"c\":\"ev.1\""))
        assertTrue(smallJson.contains("\"c\":\"ev.8\""))
        assertFalse(smallJson.contains("\"tr\":1"))

        // Grouped fallback code also decodes cleanly.
        val grouped = Diag.formatFallbackCode(smallEncoded.payload)
        assertEquals(smallJson, Diag.decodePayloadJson(grouped))

        // Large buffer (100 distinct rich entries): must stay <= 900 bytes, drop oldest, set truncated flag.
        val largeEntries = (1..100).map { i ->
            DiagEntry(
                code = "err.code_$i",
                ex = "java.lang.RuntimeException",
                frames = listOf(
                    "data.Family.loadPeople:${100 + i}",
                    "MainActivity.onCreate:${200 + i}",
                    "HomeGuard.check:${300 + i}",
                ),
                count = i,
                firstSec = 1_700_000_000L + i * 10L,
                lastSec = 1_700_010_000L + i * 10L,
            )
        }
        val largeEncoded = Diag.encodeSupport(sampleState(largeEntries))
        assertTrue("Expected <= 900 bytes, got ${largeEncoded.url.length}", largeEncoded.url.length <= Diag.MAX_QR_URL_BYTES)
        assertTrue(largeEncoded.truncated)
        assertTrue(largeEncoded.includedEntries < 100)
        assertTrue(largeEncoded.includedEntries > 0)

        val largeJson = Diag.decodePayloadJson(largeEncoded.payload)
        assertTrue(largeJson.contains("\"tr\":1"))
        assertTrue("Newest entry should be kept", largeJson.contains("\"c\":\"err.code_100\""))
        assertFalse("Oldest entry should be dropped", largeJson.contains("\"c\":\"err.code_1\""))

        // ZXing encodes the URL offline into a valid square QR BitMatrix.
        val matrix = encodeQrMatrix(largeEncoded.url)
        assertNotNull(matrix)
        assertEquals(matrix!!.width, matrix.height)
        assertTrue(matrix.width >= 21)
    }
}
