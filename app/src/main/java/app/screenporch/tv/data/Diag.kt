package app.screenporch.tv.data

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import app.screenporch.tv.BuildConfig
import app.screenporch.tv.HomeGuard
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Base64
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.zip.Deflater
import java.util.zip.Inflater

/**
 * One diagnostic event or failure in the ring buffer.
 *
 * Privacy invariant: only a short code, exception class name, top 3 stack frames from our own
 * package, count, and epoch-second timestamps are ever stored. Exception messages, package names,
 * profile names, PINs, and usage numbers are never recorded.
 */
data class DiagEntry(
    val code: String,
    val ex: String = "",
    val frames: List<String> = emptyList(),
    val count: Int = 1,
    val firstSec: Long,
    val lastSec: Long,
)

/** Point-in-time non-identifying state snapshot for support export. */
data class DiagState(
    val versionName: String,
    val versionCode: Int,
    val androidRelease: String,
    val sdkInt: Int,
    val device: String,
    val locale: String,
    val usageAccess: Boolean,
    val overlayAllowed: Boolean,
    val accessibilityEnabled: Boolean,
    val homeGuardRunning: Boolean,
    val isDefaultHome: Boolean,
    val profiles: Int,
    val familyDataExists: Boolean,
    val familyDataParsed: Boolean,
    val trialDay: Int,
    val daysLeft: Int,
    val keyInstalled: Boolean,
    val unlocked: Boolean,
    val entries: List<DiagEntry>,
)

/** Encoded QR URL and payload metadata. */
data class EncodedSupport(
    val url: String,
    val payload: String,
    val truncated: Boolean,
    val includedEntries: Int,
    val totalEntries: Int,
)

/**
 * Bounded, persistent, privacy-enforcing diagnostic ring buffer.
 * Separated from the [Diag] singleton so unit tests can exercise it directly on the JVM.
 */
class DiagStore(
    private val file: File?,
    private val clockSec: () -> Long = { System.currentTimeMillis() / 1000L },
    private val async: Boolean = true,
) {
    private val lock = Any()
    /** One writer at a time: the background thread and a crashing thread share the temp file. */
    private val ioLock = Any()
    private val buffer = ArrayList<DiagEntry>(MAX_ENTRIES)
    /** Set by [clear] so a pending startup load doesn't resurrect cleared history. */
    private var cleared = false
    /** Open until the saved history is merged in, so no write can replace it with startup-only entries. */
    private val loaded = CountDownLatch(if (file != null && async) 1 else 0)
    private val writer = if (async) {
        Executors.newSingleThreadExecutor { r ->
            Thread(r, "sp-diag").apply { isDaemon = true }
        }
    } else null

    init {
        if (file != null) {
            if (async) {
                runQuietly { writer?.execute { try { loadFromDisk() } finally { loaded.countDown() } } }
            } else {
                loadFromDisk()
            }
        }
    }

    fun event(code: String) {
        record(code = code, ex = "", frames = emptyList(), sync = false)
    }

    fun fail(code: String, throwable: Throwable, sync: Boolean = false) {
        // Privacy rule: NEVER read throwable.message, localizedMessage, or toString().
        val exClass = safeExceptionClass(throwable)
        val frames = extractOwnFrames(throwable)
        record(code = code, ex = exClass, frames = frames, sync = sync)
    }

    fun entries(): List<DiagEntry> = synchronized(lock) { buffer.toList() }

    fun clear() {
        synchronized(lock) {
            cleared = true
            buffer.clear()
        }
        persist(sync = !async)
    }

    private fun record(code: String, ex: String, frames: List<String>, sync: Boolean) {
        val cleanCode = sanitizeCode(code)
        val now = clockSec()
        synchronized(lock) {
            val idx = buffer.indexOfFirst { it.code == cleanCode && it.ex == ex }
            if (idx >= 0) {
                val prev = buffer.removeAt(idx)
                buffer.add(
                    prev.copy(
                        count = prev.count + 1,
                        lastSec = now,
                        frames = if (frames.isNotEmpty()) frames else prev.frames,
                    )
                )
            } else {
                buffer.add(
                    DiagEntry(
                        code = cleanCode,
                        ex = ex,
                        frames = frames,
                        count = 1,
                        firstSec = now,
                        lastSec = now,
                    )
                )
            }
            while (buffer.size > MAX_ENTRIES) {
                buffer.removeAt(0)
            }
        }
        persist(sync = sync)
    }

    internal fun mergeEarly(early: List<DiagEntry>) {
        if (early.isEmpty()) return
        synchronized(lock) {
            for (e in early) {
                val idx = buffer.indexOfFirst { it.code == e.code && it.ex == e.ex }
                if (idx >= 0) {
                    val prev = buffer.removeAt(idx)
                    buffer.add(
                        prev.copy(
                            count = prev.count + e.count,
                            firstSec = minOf(prev.firstSec, e.firstSec),
                            lastSec = maxOf(prev.lastSec, e.lastSec),
                            frames = prev.frames.ifEmpty { e.frames },
                        )
                    )
                } else {
                    buffer.add(e)
                }
            }
            while (buffer.size > MAX_ENTRIES) {
                buffer.removeAt(0)
            }
        }
        persist(sync = false)
    }

    /** Wait for queued writes; for tests. */
    internal fun flush() {
        runQuietly { writer?.submit {}?.get(5, TimeUnit.SECONDS) }
    }

    private fun persist(sync: Boolean) {
        val target = file ?: return
        // Each write takes the entries as they are when it runs, never a snapshot from when it was
        // queued: a late write then always holds everything an earlier one did, the loaded history included.
        val writeAction = {
            synchronized(ioLock) { runQuietly {
                val toWrite = entries()
                val bytes = serializeEntriesCapped(toWrite, MAX_FILE_BYTES)
                target.parentFile?.mkdirs()
                val tmp = File(target.parentFile, "${target.name}.tmp")
                tmp.writeBytes(bytes)
                if (!tmp.renameTo(target)) {
                    target.writeBytes(bytes)
                    tmp.delete()
                }
            } }
        }
        if (sync || writer == null) {
            // A crash during startup must not overwrite history the loader has yet to merge in.
            runQuietly { loaded.await(500, TimeUnit.MILLISECONDS) }
            writeAction()
        } else {
            runQuietly { writer.execute(writeAction) }
        }
    }

    private fun loadFromDisk() {
        val target = file ?: return
        runQuietly {
            if (!target.exists() || target.length() == 0L || target.length() > MAX_FILE_BYTES * 2L) return
            val raw = target.readText(StandardCharsets.UTF_8)
            val parsed = parseEntriesJson(raw)
            if (parsed.isEmpty()) return
            synchronized(lock) {
                if (cleared) return
                // Prepend disk entries before any entries recorded during startup.
                val merged = ArrayList<DiagEntry>(MAX_ENTRIES)
                for (e in parsed) {
                    merged.add(e)
                }
                for (e in buffer) {
                    val idx = merged.indexOfFirst { it.code == e.code && it.ex == e.ex }
                    if (idx >= 0) {
                        val prev = merged.removeAt(idx)
                        merged.add(
                            prev.copy(
                                count = prev.count + e.count,
                                firstSec = minOf(prev.firstSec, e.firstSec),
                                lastSec = maxOf(prev.lastSec, e.lastSec),
                                frames = e.frames.ifEmpty { prev.frames },
                            )
                        )
                    } else {
                        merged.add(e)
                    }
                }
                while (merged.size > MAX_ENTRIES) merged.removeAt(0)
                buffer.clear()
                buffer.addAll(merged)
            }
        }
    }

    companion object {
        const val MAX_ENTRIES = 100
        const val MAX_FILE_BYTES = 64 * 1024
        const val OWN_PKG_PREFIX = "app.screenporch.tv."
        const val MAX_FRAMES = 3

        internal fun sanitizeCode(raw: String): String {
            val sb = StringBuilder(32)
            for (ch in raw.lowercase(Locale.US)) {
                if (sb.length >= 32) break
                if (ch in 'a'..'z' || ch in '0'..'9' || ch == '.' || ch == '_' || ch == '-') {
                    sb.append(ch)
                }
            }
            return if (sb.isEmpty()) "unknown" else sb.toString()
        }

        internal fun safeExceptionClass(t: Throwable): String {
            // Strictly the class name — never touch throwable.message or toString().
            val name = t.javaClass.name
            return if (name.length > 80) t.javaClass.simpleName.take(80) else name
        }

        internal fun extractOwnFrames(t: Throwable): List<String> {
            val own = filterFrames(t.stackTrace)
            if (own.isNotEmpty()) return own
            val cause = t.cause
            if (cause != null && cause !== t) {
                return filterFrames(cause.stackTrace)
            }
            return emptyList()
        }

        private fun filterFrames(trace: Array<StackTraceElement>?): List<String> {
            if (trace == null) return emptyList()
            val out = ArrayList<String>(MAX_FRAMES)
            for (el in trace) {
                val cls = el.className ?: continue
                if (!cls.startsWith(OWN_PKG_PREFIX)) continue
                val shortCls = cls.removePrefix(OWN_PKG_PREFIX)
                val method = el.methodName ?: "?"
                val line = el.lineNumber
                out.add(if (line >= 0) "$shortCls.$method:$line" else "$shortCls.$method")
                if (out.size >= MAX_FRAMES) break
            }
            return out
        }

        private inline fun runQuietly(block: () -> Unit) {
            try {
                block()
            } catch (_: Throwable) {
                // Diag must never throw.
            }
        }
    }
}

/**
 * On-device diagnostics for Screen Porch.
 *
 * Strictly offline: nothing is ever transmitted. The only outbound path is a caretaker opening
 * Support info and scanning the QR code with their own phone.
 */
object Diag {
    /** Base URL for the static support decoder page. Data goes after `#` so it never reaches a server. */
    const val SUPPORT_BASE_URL = "https://prestonegit.github.io/screen-porch/support/"
    const val MAX_QR_URL_BYTES = 900

    private val initialized = AtomicBoolean(false)
    @SuppressLint("StaticFieldLeak") // Always stores applicationContext, never an Activity.
    @Volatile private var appCtx: Context? = null
    @Volatile private var store: DiagStore = DiagStore(file = null, async = false)

    fun init(ctx: Context) {
        val app = ctx.applicationContext
        appCtx = app
        if (initialized.compareAndSet(false, true)) {
            val file = File(app.filesDir, "diag.json")
            val newStore = DiagStore(file = file, async = true)
            // Swap first so concurrent callers land on newStore, then merge any pre-init events/failures.
            val old = store
            store = newStore
            newStore.mergeEarly(old.entries())
            installCrashHandler()
        }
    }

    private fun installCrashHandler() {
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                store.fail("crash", throwable, sync = true)
            } catch (_: Throwable) {
                // Never interfere with crash propagation.
            } finally {
                prev?.uncaughtException(thread, throwable)
            }
        }
    }

    fun event(code: String) {
        store.event(code)
    }

    fun fail(code: String, throwable: Throwable) {
        store.fail(code, throwable, sync = false)
    }

    fun entries(): List<DiagEntry> = store.entries()

    fun snapshot(): String {
        val ctx = appCtx
        return if (ctx != null) snapshot(collectState(ctx)) else formatEntriesOnly(entries())
    }

    fun collectState(ctx: Context): DiagState {
        val app = ctx.applicationContext
        val family = runCatching { Family.get(app) }.getOrNull()
        val plan = runCatching { Plan.get(app) }.getOrNull()
        val usage = runCatching { ScreenTime(app).allowed() }.getOrDefault(false)
        val overlay = runCatching { Settings.canDrawOverlays(app) }.getOrDefault(false)
        val accessibility = runCatching {
            Settings.Secure.getString(app.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
                .orEmpty().contains("${app.packageName}/")
        }.getOrDefault(false)
        val defaultHome = runCatching {
            app.packageManager.resolveActivity(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
                PackageManager.MATCH_DEFAULT_ONLY,
            )?.activityInfo?.packageName == app.packageName
        }.getOrDefault(false)

        val profiles = family?.people?.size ?: 0
        val device = listOf(Build.MANUFACTURER.orEmpty().trim(), Build.MODEL.orEmpty().trim())
            .filter { it.isNotEmpty() }
            .distinct()
            .joinToString(" ")
            .take(48)

        return DiagState(
            versionName = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE,
            androidRelease = Build.VERSION.RELEASE.orEmpty().ifEmpty { "?" },
            sdkInt = Build.VERSION.SDK_INT,
            device = device.ifEmpty { "unknown" },
            locale = Locale.getDefault().toLanguageTag(),
            usageAccess = usage,
            overlayAllowed = overlay,
            accessibilityEnabled = accessibility,
            homeGuardRunning = HomeGuard.running,
            isDefaultHome = defaultHome,
            profiles = profiles,
            familyDataExists = family?.dataExists ?: false,
            familyDataParsed = family?.dataParsedOk ?: false,
            trialDay = plan?.trialDay() ?: 1,
            daysLeft = plan?.daysLeft() ?: 0,
            keyInstalled = plan?.hasKey ?: false,
            unlocked = plan?.let { !it.mustUnlock(family?.usesHousehold ?: false) } ?: true,
            entries = entries(),
        )
    }

    fun snapshot(state: DiagState): String {
        val sb = StringBuilder()
        sb.appendLine("App: ${state.versionName} (${state.versionCode})")
        sb.appendLine("Android: ${state.androidRelease} (SDK ${state.sdkInt}) · ${state.device}")
        sb.appendLine("Locale: ${state.locale}")
        sb.appendLine(
            "Guard: ${yn(state.accessibilityEnabled)} (live: ${yn(state.homeGuardRunning)}) · " +
                "Usage: ${yn(state.usageAccess)} · Overlay: ${yn(state.overlayAllowed)} · " +
                "Home: ${yn(state.isDefaultHome)}"
        )
        sb.appendLine(
            "Profiles: ${state.profiles} · Family file: ${if (!state.familyDataExists) "none" else if (state.familyDataParsed) "ok" else "error"}"
        )
        sb.appendLine(
            "Plan: day ${state.trialDay} (${state.daysLeft}d left) · Key: ${yn(state.keyInstalled)} · Unlocked: ${yn(state.unlocked)}"
        )
        sb.appendLine()
        if (state.entries.isEmpty()) {
            sb.append("Events: none recorded")
        } else {
            val fails = state.entries.count { it.ex.isNotEmpty() }
            sb.appendLine("Events: ${state.entries.size} (${fails} error types, newest first)")
            val fmt = DateTimeFormatter.ofPattern("MM-dd HH:mm").withZone(ZoneId.systemDefault())
            for (e in state.entries.asReversed()) {
                val ts = runCatching { fmt.format(Instant.ofEpochSecond(e.lastSec)) }.getOrDefault("${e.lastSec}")
                val cnt = if (e.count > 1) " ×${e.count}" else ""
                val ex = if (e.ex.isNotEmpty()) " [${e.ex.substringAfterLast('.')}]" else ""
                val top = e.frames.firstOrNull()?.let { " @ $it" } ?: ""
                sb.appendLine("• $ts  ${e.code}$cnt$ex$top")
            }
        }
        return sb.toString().trimEnd()
    }

    private fun formatEntriesOnly(entries: List<DiagEntry>): String {
        if (entries.isEmpty()) return "Events: none recorded"
        return entries.asReversed().joinToString("\n") { e ->
            val cnt = if (e.count > 1) " ×${e.count}" else ""
            val ex = if (e.ex.isNotEmpty()) " [${e.ex.substringAfterLast('.')}]" else ""
            "• ${e.code}$cnt$ex"
        }
    }

    /**
     * Encodes [state] into `SUPPORT_BASE_URL#<base64url(raw-deflate(compact-json))>`,
     * guaranteeing the full URL fits within [maxUrlBytes] (default 900 bytes) by dropping
     * oldest buffer entries first and setting `"trunc":true`.
     */
    fun encodeSupport(
        state: DiagState,
        maxUrlBytes: Int = MAX_QR_URL_BYTES,
        baseUrl: String = SUPPORT_BASE_URL,
    ): EncodedSupport {
        val total = state.entries.size
        var drop = 0
        var truncated = false
        var dev = state.device

        while (true) {
            val slice = if (drop < total) state.entries.subList(drop, total) else emptyList()
            val json = serializeSupportJson(state.copy(device = dev, entries = slice), truncated)
            val payload = encodePayloadString(json)
            val url = "$baseUrl#$payload"
            if (url.length <= maxUrlBytes) {
                return EncodedSupport(
                    url = url,
                    payload = payload,
                    truncated = truncated,
                    includedEntries = slice.size,
                    totalEntries = total,
                )
            }
            if (drop < total) {
                // Drop oldest entries; jump faster when very far over budget.
                val remaining = total - drop
                val step = if (url.length - maxUrlBytes > 300 && remaining > 10) remaining / 2 else 1
                drop += step
                truncated = true
            } else if (dev.length > 12) {
                dev = dev.take(12)
                truncated = true
            } else {
                // Absolute fallback: already at minimal state with 0 entries.
                return EncodedSupport(
                    url = url,
                    payload = payload,
                    truncated = true,
                    includedEntries = 0,
                    totalEntries = total,
                )
            }
        }
    }

    /** Formats a base64url payload into readable 5-character groups for manual fallback entry. */
    fun formatFallbackCode(payload: String, groupSize: Int = 5): String =
        payload.chunked(groupSize).joinToString(" ")

    internal fun encodePayloadString(json: String): String {
        val input = json.toByteArray(StandardCharsets.UTF_8)
        val deflater = Deflater(Deflater.BEST_COMPRESSION, /* nowrap = */ true)
        val out = ByteArrayOutputStream(input.size)
        try {
            deflater.setInput(input)
            deflater.finish()
            val buf = ByteArray(1024)
            while (!deflater.finished()) {
                val n = deflater.deflate(buf)
                if (n == 0) break
                out.write(buf, 0, n)
            }
        } finally {
            deflater.end()
        }
        return Base64.getUrlEncoder().withoutPadding().encodeToString(out.toByteArray())
    }

    /** Decodes a base64url raw-deflated payload back to its JSON string. */
    fun decodePayloadJson(payload: String): String {
        val compressed = Base64.getUrlDecoder().decode(payload.replace(Regex("\\s+"), ""))
        val inflater = Inflater(/* nowrap = */ true)
        val out = ByteArrayOutputStream()
        try {
            inflater.setInput(compressed)
            val buf = ByteArray(1024)
            while (!inflater.finished()) {
                val n = inflater.inflate(buf)
                if (n == 0) {
                    if (inflater.needsInput() || inflater.needsDictionary()) break
                } else {
                    out.write(buf, 0, n)
                }
            }
        } finally {
            inflater.end()
        }
        return out.toString(StandardCharsets.UTF_8.name())
    }

    private fun yn(b: Boolean) = if (b) "yes" else "no"
}

/* ---------------------------------------------------------------- compact JSON codec (zero Android dependency) */

internal fun serializeSupportJson(s: DiagState, truncated: Boolean): String {
    val sb = StringBuilder(512)
    sb.append('{')
    sb.append("\"s\":1,")
    sb.append("\"v\":").append(jsonStr(s.versionName)).append(',')
    sb.append("\"vc\":").append(s.versionCode).append(',')
    sb.append("\"rel\":").append(jsonStr(s.androidRelease)).append(',')
    sb.append("\"sdk\":").append(s.sdkInt).append(',')
    sb.append("\"dev\":").append(jsonStr(s.device)).append(',')
    sb.append("\"loc\":").append(jsonStr(s.locale)).append(',')
    sb.append("\"u\":").append(if (s.usageAccess) 1 else 0).append(',')
    sb.append("\"ov\":").append(if (s.overlayAllowed) 1 else 0).append(',')
    sb.append("\"acc\":").append(if (s.accessibilityEnabled) 1 else 0).append(',')
    sb.append("\"hg\":").append(if (s.homeGuardRunning) 1 else 0).append(',')
    sb.append("\"hm\":").append(if (s.isDefaultHome) 1 else 0).append(',')
    sb.append("\"p\":").append(s.profiles).append(',')
    sb.append("\"fe\":").append(if (s.familyDataExists) 1 else 0).append(',')
    sb.append("\"fo\":").append(if (s.familyDataParsed) 1 else 0).append(',')
    sb.append("\"td\":").append(s.trialDay).append(',')
    sb.append("\"dl\":").append(s.daysLeft).append(',')
    sb.append("\"k\":").append(if (s.keyInstalled) 1 else 0).append(',')
    sb.append("\"un\":").append(if (s.unlocked) 1 else 0)
    if (truncated) sb.append(",\"tr\":1")
    sb.append(",\"b\":")
    appendEntriesJson(sb, s.entries)
    sb.append('}')
    return sb.toString()
}

internal fun serializeEntriesCapped(entries: List<DiagEntry>, maxBytes: Int): ByteArray {
    var start = 0
    while (start <= entries.size) {
        val sb = StringBuilder()
        appendEntriesJson(sb, if (start == 0) entries else entries.subList(start, entries.size))
        val bytes = sb.toString().toByteArray(StandardCharsets.UTF_8)
        if (bytes.size <= maxBytes || start == entries.size) return bytes
        start++
    }
    return "[]".toByteArray(StandardCharsets.UTF_8)
}

private fun appendEntriesJson(sb: StringBuilder, entries: List<DiagEntry>) {
    sb.append('[')
    entries.forEachIndexed { idx, e ->
        if (idx > 0) sb.append(',')
        sb.append("{\"c\":").append(jsonStr(e.code))
        if (e.ex.isNotEmpty()) sb.append(",\"e\":").append(jsonStr(e.ex))
        if (e.frames.isNotEmpty()) {
            sb.append(",\"f\":[")
            e.frames.forEachIndexed { fi, fr ->
                if (fi > 0) sb.append(',')
                sb.append(jsonStr(fr))
            }
            sb.append(']')
        }
        sb.append(",\"n\":").append(e.count)
        sb.append(",\"t0\":").append(e.firstSec)
        sb.append(",\"t1\":").append(e.lastSec)
        sb.append('}')
    }
    sb.append(']')
}

private fun jsonStr(raw: String): String {
    val sb = StringBuilder(raw.length + 2)
    sb.append('"')
    for (ch in raw) {
        when (ch) {
            '"' -> sb.append("\\\"")
            '\\' -> sb.append("\\\\")
            '\b' -> sb.append("\\b")
            '\u000C' -> sb.append("\\f")
            '\n' -> sb.append("\\n")
            '\r' -> sb.append("\\r")
            '\t' -> sb.append("\\t")
            else -> if (ch < ' ') sb.append(String.format(Locale.US, "\\u%04x", ch.code)) else sb.append(ch)
        }
    }
    sb.append('"')
    return sb.toString()
}

/** Minimal strict parser for the persisted diag.json entry array. */
internal fun parseEntriesJson(raw: String): List<DiagEntry> {
    val p = JsonCursor(raw)
    p.skipWs()
    if (!p.consume('[')) return emptyList()
    val out = ArrayList<DiagEntry>()
    p.skipWs()
    if (p.peek() == ']') return out
    while (p.hasMore()) {
        p.skipWs()
        val entry = parseEntryObject(p) ?: return out
        out.add(entry)
        p.skipWs()
        if (p.consume(',')) continue
        if (p.consume(']')) break
        return out
    }
    return out
}

private fun parseEntryObject(p: JsonCursor): DiagEntry? {
    if (!p.consume('{')) return null
    var code = ""
    var ex = ""
    val frames = ArrayList<String>()
    var count = 1
    var firstSec = 0L
    var lastSec = 0L
    p.skipWs()
    if (p.consume('}')) return null
    while (p.hasMore()) {
        p.skipWs()
        val key = p.readString() ?: return null
        p.skipWs()
        if (!p.consume(':')) return null
        p.skipWs()
        when (key) {
            "c" -> code = p.readString() ?: return null
            "e" -> ex = p.readString() ?: return null
            "f" -> {
                if (!p.consume('[')) return null
                p.skipWs()
                if (!p.consume(']')) {
                    while (p.hasMore()) {
                        p.skipWs()
                        val fr = p.readString() ?: return null
                        frames.add(fr)
                        p.skipWs()
                        if (p.consume(',')) continue
                        if (p.consume(']')) break
                        return null
                    }
                }
            }
            "n" -> count = (p.readLong() ?: return null).toInt().coerceAtLeast(1)
            "t0" -> firstSec = p.readLong() ?: return null
            "t1" -> lastSec = p.readLong() ?: return null
            else -> if (!p.skipValue()) return null
        }
        p.skipWs()
        if (p.consume(',')) continue
        if (p.consume('}')) break
        return null
    }
    if (code.isEmpty()) return null
    return DiagEntry(
        code = DiagStore.sanitizeCode(code),
        ex = ex.take(80),
        frames = frames.take(DiagStore.MAX_FRAMES),
        count = count,
        firstSec = firstSec,
        lastSec = lastSec,
    )
}

private class JsonCursor(private val s: String) {
    private var i = 0
    fun hasMore() = i < s.length
    fun peek(): Char = if (i < s.length) s[i] else '\u0000'
    fun skipWs() { while (i < s.length && s[i] <= ' ') i++ }
    fun consume(c: Char): Boolean = if (i < s.length && s[i] == c) { i++; true } else false

    fun readString(): String? {
        if (!consume('"')) return null
        val sb = StringBuilder()
        while (i < s.length) {
            val ch = s[i++]
            if (ch == '"') return sb.toString()
            if (ch == '\\') {
                if (i >= s.length) return null
                when (val esc = s[i++]) {
                    '"', '\\', '/' -> sb.append(esc)
                    'b' -> sb.append('\b')
                    'f' -> sb.append('\u000C')
                    'n' -> sb.append('\n')
                    'r' -> sb.append('\r')
                    't' -> sb.append('\t')
                    'u' -> {
                        if (i + 4 > s.length) return null
                        val hex = s.substring(i, i + 4).toIntOrNull(16) ?: return null
                        sb.append(hex.toChar())
                        i += 4
                    }
                    else -> return null
                }
            } else {
                sb.append(ch)
            }
        }
        return null
    }

    fun readLong(): Long? {
        val start = i
        if (i < s.length && s[i] == '-') i++
        while (i < s.length && s[i] in '0'..'9') i++
        if (i == start || (i == start + 1 && s[start] == '-')) return null
        return s.substring(start, i).toLongOrNull()
    }

    fun skipValue(): Boolean {
        skipWs()
        return when (peek()) {
            '"' -> readString() != null
            '{' -> {
                i++
                skipWs()
                if (consume('}')) return true
                while (hasMore()) {
                    skipWs()
                    if (readString() == null) return false
                    skipWs()
                    if (!consume(':')) return false
                    if (!skipValue()) return false
                    skipWs()
                    if (consume(',')) continue
                    return consume('}')
                }
                false
            }
            '[' -> {
                i++
                skipWs()
                if (consume(']')) return true
                while (hasMore()) {
                    if (!skipValue()) return false
                    skipWs()
                    if (consume(',')) continue
                    return consume(']')
                }
                false
            }
            else -> {
                val start = i
                while (i < s.length && s[i] !in ",}] \t\r\n") i++
                i > start
            }
        }
    }
}
