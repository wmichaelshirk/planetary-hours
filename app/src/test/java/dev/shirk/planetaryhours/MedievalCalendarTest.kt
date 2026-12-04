package dev.shirk.planetaryhours

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class MedievalCalendarTest {

    private fun roman(y: Int, m: Int, d: Int) = MedievalCalendar.romanDate(LocalDate.of(y, m, d)).toString()

    // --- Roman dates ------------------------------------------------------------------------------

    @Test
    fun romanDate_kalendsNonesIdes() {
        assertEquals("kl’ Jan.", roman(2026, 1, 1))
        assertEquals("iiij n’ Jan.", roman(2026, 1, 2))
        assertEquals("ij n’ Jan.", roman(2026, 1, 4))
        assertEquals("n’ Jan.", roman(2026, 1, 5))
        assertEquals("viij id’ Jan.", roman(2026, 1, 6))
        assertEquals("id’ Jan.", roman(2026, 1, 13))
        assertEquals("xix kl’ Feb.", roman(2026, 1, 14))
        assertEquals("ij kl’ Feb.", roman(2026, 1, 31))
    }

    @Test
    fun romanDate_longMonthsHaveLateNonesAndIdes() {
        assertEquals("vj n’ Mar.", roman(2026, 3, 2))
        assertEquals("n’ Mar.", roman(2026, 3, 7))
        assertEquals("id’ Mar.", roman(2026, 3, 15))
        assertEquals("xvij kl’ Apr.", roman(2026, 3, 16))
        assertEquals("id’ Oct.", roman(2026, 10, 15))
        assertEquals("id’ Mai.", roman(2026, 5, 15))
    }

    @Test
    fun romanDate_christmasAndYearEnd() {
        assertEquals("viij kl’ Jan.", roman(2026, 12, 25))
        assertEquals("ij kl’ Jan.", roman(2026, 12, 31))
    }

    @Test
    fun romanDate_february() {
        assertEquals("xvj kl’ Mar.", roman(2026, 2, 14))
        assertEquals("vj kl’ Mar.", roman(2026, 2, 24))
        assertEquals("ij kl’ Mar.", roman(2026, 2, 28))
        // Leap year: Feb 24 is the doubled sixth day.
        assertEquals("vij kl’ Mar.", roman(2028, 2, 23))
        assertEquals("bis vj kl’ Mar.", roman(2028, 2, 24))
        assertEquals("vj kl’ Mar.", roman(2028, 2, 25))
        assertEquals("ij kl’ Mar.", roman(2028, 2, 29))
    }

    @Test
    fun numerals() {
        assertEquals("i", MedievalCalendar.numeral(1))
        assertEquals("ij", MedievalCalendar.numeral(2))
        assertEquals("iiij", MedievalCalendar.numeral(4))
        assertEquals("vj", MedievalCalendar.numeral(6))
        assertEquals("xj", MedievalCalendar.numeral(11))
        assertEquals("ix", MedievalCalendar.numeral(9))
        assertEquals("xiiij", MedievalCalendar.numeral(14))
        assertEquals("xix", MedievalCalendar.numeral(19))
        assertEquals("xxx", MedievalCalendar.numeral(30))
    }

    @Test
    fun circledNumbers() {
        assertEquals("①", MedievalCalendar.circled(1))
        assertEquals("⑫", MedievalCalendar.circled(12))
        assertEquals("⑳", MedievalCalendar.circled(20))
        assertEquals("㉑", MedievalCalendar.circled(21))
        assertEquals("㉙", MedievalCalendar.circled(29))
        assertEquals("㉚", MedievalCalendar.circled(30))
    }

    @Test
    fun withoutFinalJ() {
        assertEquals("viii", MedievalCalendar.numeral(8, finalJ = false))
        assertEquals("x", MedievalCalendar.numeral(10, finalJ = false))
        assertEquals("viii kl’ Jan.", MedievalCalendar.romanDate(LocalDate.of(2026, 12, 25)).format(finalJ = false))
        assertEquals("bis vi kl’", MedievalCalendar.romanDate(LocalDate.of(2028, 2, 24)).dayText(finalJ = false))
    }

    @Test
    fun spellOutNamedDay() {
        fun long(y: Int, m: Int, d: Int) =
            MedievalCalendar.romanDate(LocalDate.of(y, m, d)).format(spellOutNamedDay = true)
        // The named days themselves are written in full...
        assertEquals("Kalends Dec.", long(2026, 12, 1))
        assertEquals("Nones Mar.", long(2026, 3, 7))
        assertEquals("Ides Jan.", long(2026, 1, 13))
        // ...counted days keep the abbreviation.
        assertEquals("xiij kl’ Dec.", long(2026, 11, 19))
        assertEquals("iiij n’ Jan.", long(2026, 1, 2))
        assertEquals("bis vj kl’ Mar.", long(2028, 2, 24))
    }

    // --- Moon -------------------------------------------------------------------------------------

    @Test
    fun epact_knownYears() {
        assertEquals(24, MedievalCalendar.epact(2019))
        assertEquals(19, MedievalCalendar.epact(2024))
        assertEquals(0, MedievalCalendar.epact(2025))
        assertEquals(11, MedievalCalendar.epact(2026))
    }

    @Test
    fun lunarDay_knownValues() {
        // 2025 (epact *): new moons Jan 1 and Mar 31; Paschal full moon (luna xiv) Apr 13.
        assertEquals(1, MedievalCalendar.lunarDay(LocalDate.of(2025, 1, 1)))
        assertEquals(14, MedievalCalendar.lunarDay(LocalDate.of(2025, 4, 13)))
        // Lunations continue across the year boundary: new moon Dec 21 2025, so Jan 1 2026 is luna xij.
        assertEquals(12, MedievalCalendar.lunarDay(LocalDate.of(2026, 1, 1)))
        // 2026 (epact xj): Paschal new moon Mar 20, full moon Apr 2.
        assertEquals(1, MedievalCalendar.lunarDay(LocalDate.of(2026, 3, 20)))
        assertEquals(14, MedievalCalendar.lunarDay(LocalDate.of(2026, 4, 2)))
    }

    @Test
    fun lunarDay_alternatesHollowAndFullLunations() {
        // 2026: new moons Mar 20, Apr 18 (hollow: 29 days), May 18 (full: 30 days).
        assertEquals(29, MedievalCalendar.lunarDay(LocalDate.of(2026, 4, 17)))
        assertEquals(1, MedievalCalendar.lunarDay(LocalDate.of(2026, 4, 18)))
        assertEquals(30, MedievalCalendar.lunarDay(LocalDate.of(2026, 5, 17)))
        assertEquals(1, MedievalCalendar.lunarDay(LocalDate.of(2026, 5, 18)))
    }

    @Test
    fun lunarDay_leapDayCountsWithTheNext() {
        // Feb 24 and 25 of a leap year share one lunar day.
        val a = MedievalCalendar.lunarDay(LocalDate.of(2028, 2, 24))
        val b = MedievalCalendar.lunarDay(LocalDate.of(2028, 2, 25))
        assertEquals(a, b)
        assertEquals(a + 1, MedievalCalendar.lunarDay(LocalDate.of(2028, 2, 26)))
    }

    /** Easter from the epact tables (first Sunday after luna xiv on/after Mar 21) must match the standard algorithm. */
    @Test
    fun lunarDay_reproducesGregorianEaster() {
        for (year in 1900..2299) {
            var d = LocalDate.of(year, 3, 21)
            while (MedievalCalendar.lunarDay(d) != 14) d = d.plusDays(1)
            var easter = d.plusDays(1)
            while (easter.dayOfWeek != DayOfWeek.SUNDAY) easter = easter.plusDays(1)
            assertEquals("Easter $year", gregorianEaster(year), easter)
        }
    }

    @Test
    fun moonPhaseFraction() {
        assertEquals(0.0, MoonPhaseIcon.phaseFraction(1), 1e-9)
        assertEquals(0.5, MoonPhaseIcon.phaseFraction(14), 1e-9)
        assertEquals(1.0, MoonPhaseIcon.phaseFraction(30), 1e-9)
    }

    /** Anonymous Gregorian algorithm (Meeus/Jones/Butcher). */
    private fun gregorianEaster(year: Int): LocalDate {
        val a = year % 19
        val b = year / 100
        val c = year % 100
        val d = b / 4
        val e = b % 4
        val f = (b + 8) / 25
        val g = (b - f + 1) / 3
        val h = (19 * a + b - d - g + 15) % 30
        val i = c / 4
        val k = c % 4
        val l = (32 + 2 * e + 2 * i - h - k) % 7
        val m = (a + 11 * h + 22 * l) / 451
        val month = (h + l - 7 * m + 114) / 31
        val day = (h + l - 7 * m + 114) % 31 + 1
        return LocalDate.of(year, month, day)
    }
}
