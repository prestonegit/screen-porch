package app.screenporch.tv.data

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Process
import java.time.DayOfWeek
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters

/** The Monday 5am that started the week [now] is in. */
fun weekStartOf(now: ZonedDateTime): ZonedDateTime {
    var s = now.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).withHour(5).withMinute(0).withSecond(0).withNano(0)
    if (s.isAfter(now)) s = s.minusWeeks(1)
    return s
}

/** Screen time this week: the total, per app, and per day (Monday first). */
data class Week(val total: Long, val byApp: Map<String, Long>, val byDay: List<Long>)

/**
 * Time spent in apps this week, counted on the device from Android's own usage log and split per
 * person using who was active at the time. Nothing leaves the TV. The week starts Monday at 5am.
 */
class ScreenTime(private val ctx: Context) {
    private val usm = ctx.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager

    fun allowed(): Boolean {
        val ops = ctx.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        return ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName) == AppOpsManager.MODE_ALLOWED
    }

    fun weekStart(now: ZonedDateTime): ZonedDateTime = weekStartOf(now)

    /** [personId] null = everyone. Null result = no usage access. */
    fun thisWeek(personId: String?, now: ZonedDateTime = ZonedDateTime.now()): Week? {
        if (!allowed()) return null
        val skip = homePackages() + setOf(ctx.packageName, "com.android.systemui")
        val from = weekStart(now).toInstant().toEpochMilli()
        val to = now.toInstant().toEpochMilli()
        val log = SessionStore.get(ctx).history()
        fun whoAt(t: Long) = log.lastOrNull { it.first <= t }?.second ?: ""

        val events = usm.queryEvents(from, to)
        val e = UsageEvents.Event()
        var cur: String? = null
        var since = 0L
        val per = HashMap<String, Long>()
        val days = LongArray(7)
        fun close(at: Long) {
            val p = cur ?: return
            cur = null
            if (p in skip) return
            if (personId != null && whoAt(since) != personId) return
            val ms = (at - since).coerceAtLeast(0)
            per[p] = (per[p] ?: 0L) + ms
            days[((since - from) / (24 * 3600_000L)).toInt().coerceIn(0, 6)] += ms
        }
        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            when (e.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> if (cur != e.packageName) { close(e.timeStamp); cur = e.packageName; since = e.timeStamp }
                UsageEvents.Event.ACTIVITY_PAUSED, UsageEvents.Event.ACTIVITY_STOPPED -> if (cur == e.packageName) close(e.timeStamp)
                UsageEvents.Event.SCREEN_NON_INTERACTIVE, UsageEvents.Event.DEVICE_SHUTDOWN -> close(e.timeStamp)
            }
        }
        close(to)
        return Week(per.values.sum(), per.filterValues { it >= 60_000 }, days.toList())
    }

    private fun homePackages(): Set<String> =
        ctx.packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)
            .map { it.activityInfo.packageName }.toSet()
}
