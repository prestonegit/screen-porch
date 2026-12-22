package app.screenporch.tv.data

import java.util.Calendar

/**
 * PIN-free hours: a daily window (say, after the kids' bedtime) when viewing and Android Settings
 * skip PINs. Household management and recovery still need authorization. [from] and [to] are minutes after midnight; the window may
 * cross midnight (9:00 pm to 6:00 am). [on] false keeps the times for next time but asks for PINs as usual.
 */
data class PinFree(val from: Int, val to: Int, val on: Boolean = true) {
    fun covers(minute: Int): Boolean = on && from != to &&
        if (from < to) minute in from until to else minute >= from || minute < to

    fun encode() = "$from:$to:${if (on) 1 else 0}"

    companion object {
        /** What the times start at the first time someone opens the setting; off until they switch it on. */
        val STARTING = PinFree(21 * 60, 6 * 60, on = false)
        const val STEP = 30
        const val DAY = 24 * 60

        fun decode(s: String?): PinFree? = s?.split(':')?.takeIf { it.size == 3 }?.let { (f, t, o) ->
            val from = f.toIntOrNull() ?: return null
            val to = t.toIntOrNull() ?: return null
            if (from !in 0 until DAY || to !in 0 until DAY) null else PinFree(from, to, o == "1")
        }

        /** Moves a time by [steps] half hours, wrapping round midnight. */
        fun nudge(minute: Int, steps: Int) = Math.floorMod(minute + steps * STEP, DAY)

        fun nowMinute(cal: Calendar = Calendar.getInstance()) = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)

        /** "9:00 pm" or "21:00". */
        fun clock(minute: Int, h24: Boolean): String {
            val h = minute / 60; val m = minute % 60
            return if (h24) "%d:%02d".format(h, m)
            else "%d:%02d %s".format(if (h % 12 == 0) 12 else h % 12, m, if (h < 12) "am" else "pm")
        }
    }
}
