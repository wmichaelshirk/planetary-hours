package dev.shirk.planetaryhours

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime

class PlanetaryHourCalculatorTest {

    private val chaldeanOrder = listOf(
        Planet.SATURN, Planet.JUPITER, Planet.MARS, Planet.SUN, Planet.VENUS, Planet.MERCURY, Planet.MOON
    )

    // St. Louis, MO
    private val stlLat = 38.6270
    private val stlLon = -90.1994
    private val chicago: ZoneId = ZoneId.of("America/Chicago")

    private fun stl(y: Int, mo: Int, d: Int, h: Int, mi: Int) = ZonedDateTime.of(y, mo, d, h, mi, 0, 0, chicago)

    private fun hoursAt(now: ZonedDateTime) =
        PlanetaryHourCalculator.calculateHours(stlLat, stlLon, now.toLocalDateTime(), chicago)

    private fun nextInChaldeanOrder(planet: Planet) =
        chaldeanOrder[(chaldeanOrder.indexOf(planet) + 1) % chaldeanOrder.size]

    private fun currentHour(hours: List<PlanetaryHour>, at: ZonedDateTime) =
        hours.single { !it.startTime.isAfter(at) && it.endTime.isAfter(at) }

    private val PlanetaryHour.length: Duration get() = Duration.between(startTime, endTime)

    // --- Day rulers ---------------------------------------------------------------------------

    @Test
    fun dayRulers_matchTraditionalWeekdays() {
        val expected = mapOf(
            DayOfWeek.SUNDAY to Planet.SUN,
            DayOfWeek.MONDAY to Planet.MOON,
            DayOfWeek.TUESDAY to Planet.MARS,
            DayOfWeek.WEDNESDAY to Planet.MERCURY,
            DayOfWeek.THURSDAY to Planet.JUPITER,
            DayOfWeek.FRIDAY to Planet.VENUS,
            DayOfWeek.SATURDAY to Planet.SATURN,
        )
        expected.forEach { (day, planet) ->
            assertEquals("Ruler of $day", planet, PlanetaryHourCalculator.getDayOfWeekPlanet(day.value))
        }
    }

    // --- Single-day calculation with fixed sun times ------------------------------------------

    private val sunrise = stl(2026, 11, 12, 6, 40)   // a Thursday
    private val sunset = stl(2026, 11, 12, 16, 50)
    private val nextSunrise = stl(2026, 11, 13, 6, 41)

    private val oneDay get() = PlanetaryHourCalculator.calculatePlanetaryHours(sunrise, sunset, nextSunrise)

    @Test
    fun calculatePlanetaryHours_produces12DayAnd12NightHoursIndexed1To24() {
        val hours = oneDay
        assertEquals(24, hours.size)
        assertEquals((1..24).toList(), hours.map { it.index })
    }

    @Test
    fun calculatePlanetaryHours_firstHourIsRuledByTheDayRuler() {
        assertEquals(Planet.JUPITER, oneDay.first().planet)
    }

    @Test
    fun calculatePlanetaryHours_followsChaldeanOrder() {
        oneDay.zipWithNext().forEach { (a, b) ->
            assertEquals("After hour ${a.index}", nextInChaldeanOrder(a.planet), b.planet)
        }
    }

    @Test
    fun calculatePlanetaryHours_hoursAreContiguousAndSpanSunriseToNextSunrise() {
        val hours = oneDay
        assertEquals(sunrise, hours.first().startTime)
        assertEquals(sunset, hours[12].startTime)
        hours.zipWithNext().forEach { (a, b) -> assertEquals(a.endTime, b.startTime) }
        // Integer division of the durations may lose a few ms at the end; never more than that.
        val drift = Duration.between(hours.last().endTime, nextSunrise).abs()
        assertTrue("Last hour ends ${drift.toMillis()}ms from next sunrise", drift < Duration.ofSeconds(1))
    }

    @Test
    fun calculatePlanetaryHours_dayAndNightHoursHaveUnequalButConsistentLengths() {
        val hours = oneDay
        val dayLength = Duration.between(sunrise, sunset).dividedBy(12)
        val nightLength = Duration.between(sunset, nextSunrise).dividedBy(12)
        hours.take(12).forEach { assertEquals(dayLength.toMillis(), it.length.toMillis()) }
        hours.drop(12).forEach { assertEquals(nightLength.toMillis(), it.length.toMillis()) }
        assertTrue("November days are shorter than nights", dayLength < nightLength)
    }

    @Test
    fun theHourAfterTheLastNightHourIsTomorrowsDayRuler() {
        // The classic property that gives the weekday order: 24 hours on from Jupiter lands on Venus.
        assertEquals(Planet.VENUS, nextInChaldeanOrder(oneDay.last().planet))
    }

    // --- Multi-day calculation with real sun times (St. Louis) ---------------------------------

    @Test
    fun calculateHours_isContiguousAndInChaldeanOrderAcrossDayBoundaries() {
        val hours = hoursAt(stl(2026, 11, 12, 14, 34))
        hours.zipWithNext().forEach { (a, b) ->
            val gap = Duration.between(a.endTime, b.startTime).abs()
            assertTrue("Gap/overlap of ${gap.toMillis()}ms between ${a.endTime} and ${b.startTime}", gap < Duration.ofSeconds(1))
            assertEquals("Order broken at ${b.startTime}", nextInChaldeanOrder(a.planet), b.planet)
        }
    }

    @Test
    fun calculateHours_eachDayCycleStartsWithItsDayRuler() {
        val hours = hoursAt(stl(2026, 11, 12, 14, 34))
        hours.filter { it.index == 1 }.forEach {
            assertEquals(
                "Day starting ${it.startTime}",
                PlanetaryHourCalculator.getDayOfWeekPlanet(it.startTime.dayOfWeek.value),
                it.planet
            )
        }
    }

    @Test
    fun calculateHours_coversAtLeast48HoursAhead() {
        val now = stl(2026, 11, 12, 14, 34)
        val hours = hoursAt(now)
        assertTrue(!hours.first().startTime.isAfter(now))
        assertTrue("Covers until ${hours.last().endTime}", hours.last().endTime.isAfter(now.plusHours(48)))
    }

    @Test
    fun calculateHours_midafternoonThursdayInStLouisIsTheTenthHourOfTheSun() {
        // Sanity check against the value observed on the watch on 2026-11-12 at 2:34 PM CST.
        val now = stl(2026, 11, 12, 14, 34)
        val hour = currentHour(hoursAt(now), now)
        assertEquals(10, hour.index)
        assertEquals(Planet.SUN, hour.planet)
    }

    @Test
    fun calculateHours_beforeSunriseBelongsToPreviousDaysNight() {
        // 3 AM Thursday is still Wednesday's (Mercury's) planetary night.
        val now = stl(2026, 11, 12, 3, 0)
        val hours = hoursAt(now)
        val hour = currentHour(hours, now)
        assertTrue("Expected a night hour, got ${hour.index}", hour.index in 13..24)

        val cycleStart = hours.last { it.index == 1 && !it.startTime.isAfter(now) }
        assertEquals(LocalDate.of(2026, 11, 11), cycleStart.startTime.toLocalDate())
        assertEquals(Planet.MERCURY, cycleStart.planet)
    }

    // --- Daylight-saving transitions ----------------------------------------------------------

    /** The 12 night hours of the cycle that starts at sunrise on [day]. */
    private fun nightHoursOf(day: LocalDate): List<PlanetaryHour> {
        val hours = hoursAt(day.atTime(12, 0).atZone(chicago))
        val dayStart = hours.first { it.index == 1 && it.startTime.toLocalDate() == day }
        val i = hours.indexOf(dayStart)
        return hours.subList(i + 12, i + 24)
    }

    private fun assertNightHoursAreEqualInRealTime(night: List<PlanetaryHour>) {
        val realNight = Duration.between(night.first().startTime, night.last().endTime)
        val expected = realNight.dividedBy(12).toMillis()
        night.forEach { h ->
            assertTrue(
                "Hour ${h.index} is ${h.length.toMinutes()} min, expected ~${expected / 60_000} min",
                Math.abs(h.length.toMillis() - expected) <= 1
            )
        }
    }

    @Test
    fun fallBackNight_hoursAreEqualInRealTime() {
        // Clocks went back at 2 AM on 2026-11-01, so the night of Oct 31 is an hour longer in real time than the
        // wall-clock difference suggests. Every hour must still be 1/12 of the real night.
        val night = nightHoursOf(LocalDate.of(2026, 10, 31))
        assertNightHoursAreEqualInRealTime(night)

        val wallClock = Duration.between(night.first().startTime.toLocalDateTime(), night.last().endTime.toLocalDateTime())
        val real = Duration.between(night.first().startTime, night.last().endTime)
        assertEquals("Real night is an hour longer than the wall clock shows", wallClock.plusHours(1).toMinutes(), real.toMinutes())
    }

    @Test
    fun springForwardNight_hoursAreEqualInRealTime() {
        // Clocks went forward at 2 AM on 2026-03-08: the night of Mar 7 is an hour shorter in real time.
        val night = nightHoursOf(LocalDate.of(2026, 3, 7))
        assertNightHoursAreEqualInRealTime(night)

        val wallClock = Duration.between(night.first().startTime.toLocalDateTime(), night.last().endTime.toLocalDateTime())
        val real = Duration.between(night.first().startTime, night.last().endTime)
        assertEquals("Real night is an hour shorter than the wall clock shows", wallClock.minusHours(1).toMinutes(), real.toMinutes())
    }

    @Test
    fun fallBackNight_repeatedOneOClockHourIsUnambiguous() {
        // 1:30 AM happens twice on 2026-11-01; each occurrence must fall in exactly one planetary hour.
        val firstOneThirty = LocalDateTime.of(2026, 11, 1, 1, 30).atZone(chicago).withEarlierOffsetAtOverlap()
        val secondOneThirty = firstOneThirty.withLaterOffsetAtOverlap()
        assertEquals(Duration.ofHours(1), Duration.between(firstOneThirty, secondOneThirty))

        val hours = hoursAt(firstOneThirty)
        val a = currentHour(hours, firstOneThirty)
        val b = currentHour(hours, secondOneThirty)
        assertTrue("Later 1:30 should be in the same or a later hour", b.startTime >= a.startTime)
    }

    // --- High latitudes -----------------------------------------------------------------------

    private val anchorage: ZoneId = ZoneId.of("America/Anchorage")
    private val oslo: ZoneId = ZoneId.of("Europe/Oslo")
    private val mcMurdo: ZoneId = ZoneId.of("Antarctica/McMurdo")

    /** Contiguous, positive-length, 24 per cycle, in Chaldean order, each cycle led by its day ruler. */
    private fun assertWellFormed(where: String, hours: List<PlanetaryHour>, now: ZonedDateTime) {
        assertTrue("$where: ${hours.size} hours", hours.size >= 72 && hours.size % 24 == 0)
        assertEquals("$where: indices", (1..24).toList(), hours.take(24).map { it.index })
        hours.forEach { assertTrue("$where: hour ${it.index} at ${it.startTime} is ${it.length}", it.length > Duration.ZERO) }
        hours.zipWithNext().forEach { (a, b) ->
            val gap = Duration.between(a.endTime, b.startTime).abs()
            assertTrue("$where: gap of ${gap.toMillis()}ms at ${b.startTime}", gap < Duration.ofSeconds(1))
            assertEquals("$where: order broken at ${b.startTime}", nextInChaldeanOrder(a.planet), b.planet)
        }
        hours.filter { it.index == 1 }.forEach {
            assertEquals(
                "$where: ruler of the day starting ${it.startTime}",
                PlanetaryHourCalculator.getDayOfWeekPlanet(it.startTime.dayOfWeek.value), it.planet
            )
        }
        assertTrue("$where: starts ${hours.first().startTime}", !hours.first().startTime.isAfter(now))
        assertTrue("$where: ends ${hours.last().endTime}", hours.last().endTime.isAfter(now.plusHours(48)))
    }

    private fun hoursAt(lat: Double, lon: Double, zone: ZoneId, now: ZonedDateTime) =
        PlanetaryHourCalculator.calculateHours(lat, lon, now.toLocalDateTime(), zone)

    @Test
    fun fairbanksAtTheJuneSolstice_isWellFormed() {
        // 64.84° N: below the polar circle, but the sun sets after midnight local time (Alaska time is ~2h
        // ahead of the sun), so looking the sunset up by calendar date used to find the previous evening's.
        val now = ZonedDateTime.of(2026, 6, 21, 12, 0, 0, 0, anchorage)
        val hours = hoursAt(64.84, -147.72, anchorage, now)
        assertWellFormed("Fairbanks", hours, now)
        val day = hours.first { it.index == 1 && it.startTime.toLocalDate() == now.toLocalDate() }
        val dayLength = Duration.between(day.startTime, hours[hours.indexOf(day) + 12].startTime)
        assertTrue("Fairbanks midsummer day is $dayLength", dayLength > Duration.ofHours(20))
    }

    @Test
    fun tromsoInPolarNightAndMidnightSun_isWellFormed() {
        listOf(
            ZonedDateTime.of(2026, 12, 21, 12, 0, 0, 0, oslo),
            ZonedDateTime.of(2026, 6, 21, 12, 0, 0, 0, oslo),
        ).forEach { now -> assertWellFormed("Tromsø ${now.toLocalDate()}", hoursAt(69.65, 18.96, oslo, now), now) }
    }

    @Test
    fun tromsoAtTheSolstices_hasTheNearlyFullDayOrNightOfThePolarCircle() {
        // Real sun events at 66.5°, not the equal-hours safety fallback: a day hour of ~2h in June, a few
        // minutes in December.
        fun dayHour(month: Int): Duration {
            val now = ZonedDateTime.of(2026, month, 21, 12, 0, 0, 0, oslo)
            return hoursAt(69.65, 18.96, oslo, now)
                .first { it.index == 1 && it.startTime.toLocalDate() == now.toLocalDate() }.length
        }
        assertTrue("June day hour is ${dayHour(6)}", dayHour(6) > Duration.ofMinutes(110))
        assertTrue("December day hour is ${dayHour(12)}", dayHour(12) < Duration.ofMinutes(20))
    }

    @Test
    fun beyondThePolarCircle_takesTheHoursOfThePolarCircle() {
        val now = ZonedDateTime.of(2026, 12, 21, 12, 0, 0, 0, oslo)
        val polarCircle = hoursAt(PlanetaryHourCalculator.MAX_LATITUDE, 18.96, oslo, now)
        assertEquals(polarCircle, hoursAt(69.65, 18.96, oslo, now))
        assertEquals(polarCircle, hoursAt(89.0, 18.96, oslo, now))
    }

    @Test
    fun everyDayOfTheYear_isWellFormedNearAndBeyondThePolarCircles() {
        // Weekly over a year, catching both solstices and the switch between the everyday sunrise and the
        // geometric-horizon fallback (65.7°-66.5° has a refracted midnight sun but a geometric sunset).
        val places = listOf(
            Triple("Fairbanks", 64.84 to -147.72, anchorage),
            Triple("66.0° N", 66.0 to 18.96, oslo),
            Triple("Tromsø", 69.65 to 18.96, oslo),
            Triple("McMurdo", -77.85 to 166.67, mcMurdo),
        )
        for ((name, latLon, zone) in places) {
            var day = LocalDate.of(2026, 1, 1)
            while (day.year == 2026) {
                val now = day.atTime(12, 0).atZone(zone)
                assertWellFormed("$name $day", hoursAt(latLon.first, latLon.second, zone, now), now)
                day = day.plusDays(3)
            }
        }
    }
}
