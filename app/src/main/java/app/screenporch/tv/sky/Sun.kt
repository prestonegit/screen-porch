package app.screenporch.tv.sky

import java.time.Instant
import java.time.LocalDate
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin

data class SunDay(val rise: Instant?, val set: Instant?)

/** Sunrise equation (NOAA-style approximation, good to a minute or two). Offline. */
object Sun {
    fun times(date: LocalDate, lat: Double, lon: Double): SunDay {
        val n = (date.toEpochDay() - 10957).toDouble() // days since J2000 (2000-01-01)
        val jStar = n - lon / 360.0
        val m = norm(357.5291 + 0.98560028 * jStar)
        val mr = Math.toRadians(m)
        val c = 1.9148 * sin(mr) + 0.02 * sin(2 * mr) + 0.0003 * sin(3 * mr)
        val lambda = Math.toRadians(norm(m + c + 180 + 102.9372))
        val jTransit = 2451545.0 + jStar + 0.0053 * sin(mr) - 0.0069 * sin(2 * lambda)
        val sinDec = sin(lambda) * sin(Math.toRadians(23.4397))
        val cosDec = cos(asin(sinDec))
        val phi = Math.toRadians(lat)
        val cosW = (sin(Math.toRadians(-0.833)) - sin(phi) * sinDec) / (cos(phi) * cosDec)
        if (cosW > 1 || cosW < -1) return SunDay(null, null)
        val w = Math.toDegrees(acos(cosW))
        return SunDay(julian(jTransit - w / 360), julian(jTransit + w / 360))
    }

    private fun norm(d: Double) = ((d % 360) + 360) % 360
    private fun julian(j: Double) = Instant.ofEpochMilli(((j - 2440587.5) * 86_400_000).toLong())
}
