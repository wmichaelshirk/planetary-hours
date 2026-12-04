package dev.shirk.planetaryhours

import android.content.Context
import org.shredzone.commons.suncalc.SunTimes
import java.time.Duration
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime

object PlanetaryHourCalculator {

    val romanNumerals = mapOf(
        1 to "I", 2 to "II", 3 to "III", 4 to "IV", 5 to "V", 6 to "VI",
        7 to "VII", 8 to "VIII", 9 to "IX", 10 to "X", 11 to "XI", 12 to "XII"
    )

    private val chaldeanOrder = listOf(
        Planet.SATURN, Planet.JUPITER, Planet.MARS, Planet.SUN, Planet.VENUS, Planet.MERCURY, Planet.MOON
    )

    fun getDayOfWeekPlanet(dayOfWeek: Int): Planet {
        return when (dayOfWeek) {
            7 -> Planet.SUN
            1 -> Planet.MOON
            2 -> Planet.MARS
            3 -> Planet.MERCURY
            4 -> Planet.JUPITER
            5 -> Planet.VENUS
            6 -> Planet.SATURN
            else -> Planet.SUN
        }
    }

    /**
     * Pure computation from the cached location; never touches location services, so it is fast and
     * safe to call from the complication/tile. Returns null if no location has ever been cached.
     */
    fun calculateForCachedLocation(context: Context, date: LocalDateTime = LocalDateTime.now()): List<PlanetaryHour>? {
        val (lat, lon) = PlanetaryLocation.getCached(context) ?: return null
        return calculateHours(lat, lon, date)
    }

    /**
     * The traditional rule for the polar regions, used by medieval and Renaissance astrologers and in
     * halakha: any place beyond the polar circle takes the hours of the polar circle itself.
     */
    const val MAX_LATITUDE = 66.5

    fun calculateHours(
        lat: Double,
        lon: Double,
        date: LocalDateTime,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<PlanetaryHour> {
        val effectiveLat = lat.coerceIn(-MAX_LATITUDE, MAX_LATITUDE)
        val midnight = date.atZone(zoneId).toLocalDate().atStartOfDay(zoneId)

        val allHours = mutableListOf<PlanetaryHour>()
        // Chain the events (sunrise -> the next sunset -> the next sunrise -> ...) instead of looking each one
        // up by calendar date, so a sunset after midnight still belongs to the day that began at the sunrise
        // before it. Starting from yesterday's sunrise covers the pre-dawn hours; four cycles guarantee at
        // least ~48h of upcoming hours, so the UI keeps going even if a daily refresh is late or missed.
        var sunrise = nextSunEvent(effectiveLat, lon, zoneId, midnight.minusDays(1), rise = true)
            ?: midnight.minusDays(1).withHour(6)
        repeat(4) {
            val sunset = nextSunEvent(effectiveLat, lon, zoneId, sunrise, rise = false)
                ?: sunrise.plusHours(12)
            val nextSunrise = nextSunEvent(effectiveLat, lon, zoneId, sunset, rise = true)
                ?: sunset.plusHours(12)
            allHours.addAll(calculatePlanetaryHours(sunrise, sunset, nextSunrise))
            sunrise = nextSunrise
        }
        return allHours
    }

    /**
     * The first sunrise or sunset within 24 hours after [from]. Uses the everyday sunrise (the Sun's
     * upper limb, with refraction) where it exists; otherwise the Sun's centre crossing the geometric
     * horizon, which happens every day up to [MAX_LATITUDE]. (Refraction gives a midnight sun from about
     * 65.7°, so without this the band 65.7°-66.5° and the clamped polar regions would lack a sunset or
     * sunrise around the solstices.) Null only if neither occurs.
     */
    private fun nextSunEvent(lat: Double, lon: Double, zoneId: ZoneId, from: ZonedDateTime, rise: Boolean): ZonedDateTime? {
        for (twilight in listOf(SunTimes.Twilight.VISUAL, SunTimes.Twilight.HORIZON)) {
            val times = SunTimes.compute().at(lat, lon).timezone(zoneId).on(from)
                .twilight(twilight).oneDay().execute()
            (if (rise) times.rise else times.set)?.let { return it }
        }
        return null
    }

    /**
     * Splits sunrise→sunset and sunset→nextSunrise into 12 equal parts each. All arithmetic is on
     * ZonedDateTime, which measures durations and adds time in real elapsed time, so nights that span
     * a daylight-saving change get correctly sized hours.
     */
    fun calculatePlanetaryHours(sunrise: ZonedDateTime, sunset: ZonedDateTime, nextSunrise: ZonedDateTime): List<PlanetaryHour> {
        val dayDuration = Duration.between(sunrise, sunset).toMillis()
        val nightDuration = Duration.between(sunset, nextSunrise).toMillis()
        val dayHourMillis = dayDuration / 12
        val nightHourMillis = nightDuration / 12

        val hours = mutableListOf<PlanetaryHour>()
        val dayStartPlanet = getDayOfWeekPlanet(sunrise.dayOfWeek.value)
        var currentPlanetIndex = chaldeanOrder.indexOf(dayStartPlanet)

        for (i in 0 until 12) {
            val start = sunrise.plusNanos(i * dayHourMillis * 1_000_000)
            val end = sunrise.plusNanos((i + 1) * dayHourMillis * 1_000_000)
            hours.add(PlanetaryHour(chaldeanOrder[currentPlanetIndex], start, end, i + 1))
            currentPlanetIndex = (currentPlanetIndex + 1) % chaldeanOrder.size
        }
        for (i in 0 until 12) {
            val start = sunset.plusNanos(i * nightHourMillis * 1_000_000)
            val end = sunset.plusNanos((i + 1) * nightHourMillis * 1_000_000)
            hours.add(PlanetaryHour(chaldeanOrder[currentPlanetIndex], start, end, i + 13))
            currentPlanetIndex = (currentPlanetIndex + 1) % chaldeanOrder.size
        }
        return hours
    }
}
