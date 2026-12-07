package dev.shirk.planetaryhours

import java.time.LocalDate
import java.time.Month

/**
 * Dates as a medieval kalendar would write them: Roman reckoning ("viij kl' Jan.") and the
 * ecclesiastical age of the moon (luna) from the Gregorian epact tables.
 */
object MedievalCalendar {

    enum class Mark(val abbrev: String, val fullName: String) {
        KALENDS("kl’", "Kalends"), NONES("n’", "Nones"), IDES("id’", "Ides")
    }

    /**
     * A day counted (inclusively) toward the next Kalends, Nones or Ides of [month].
     * [count] is null on the named day itself. [bissextile] marks the doubled leap day (Feb 24).
     */
    data class RomanDate(val count: Int?, val mark: Mark, val month: Month, val bissextile: Boolean = false) {
        /**
         * e.g. "viij kl’", "bis vj kl’", "id’" (or "viii kl’" without [finalJ]). With [spellOutNamedDay],
         * the named day itself is written in full ("Ides"); counted days stay abbreviated.
         */
        fun dayText(finalJ: Boolean = true, spellOutNamedDay: Boolean = false): String = buildString {
            if (bissextile) append("bis ")
            if (count != null) append(numeral(count, finalJ)).append(' ')
            append(if (count == null && spellOutNamedDay) mark.fullName else mark.abbrev)
        }

        val monthText: String get() = MONTH_ABBREV[month.ordinal]

        /** e.g. "viij kl' Jan."; with [spellOutNamedDay], "Kalends Jan." on the day itself. */
        fun format(finalJ: Boolean = true, spellOutNamedDay: Boolean = false) =
            "${dayText(finalJ, spellOutNamedDay)} $monthText"

        override fun toString() = format()
    }

    // Latin month abbreviations, with J as in late-medieval hands.
    private val MONTH_ABBREV = listOf(
        "Jan.", "Feb.", "Mar.", "Apr.", "Mai.", "Jun.", "Jul.", "Aug.", "Sep.", "Oct.", "Nov.", "Dec."
    )

    fun romanDate(date: LocalDate): RomanDate {
        val month = date.month
        val day = date.dayOfMonth
        // "In March, July, October, May, the Nones fall on the seventh day."
        val nones = if (month in LONG_NONES) 7 else 5
        val ides = nones + 8

        return when {
            day == 1 -> RomanDate(null, Mark.KALENDS, month)
            day < nones -> RomanDate(nones - day + 1, Mark.NONES, month)
            day == nones -> RomanDate(null, Mark.NONES, month)
            day < ides -> RomanDate(ides - day + 1, Mark.IDES, month)
            day == ides -> RomanDate(null, Mark.IDES, month)
            else -> {
                val next = month.plus(1)
                if (month == Month.FEBRUARY && date.isLeapYear) {
                    // Feb 24 is the inserted day ("bis sextum"); both it and Feb 25 are vj kl' Mar.
                    when {
                        day < 24 -> RomanDate(30 - day, Mark.KALENDS, next)
                        day == 24 -> RomanDate(6, Mark.KALENDS, next, bissextile = true)
                        else -> RomanDate(31 - day, Mark.KALENDS, next)
                    }
                } else {
                    RomanDate(date.lengthOfMonth() - day + 2, Mark.KALENDS, next)
                }
            }
        }
    }

    private val LONG_NONES = setOf(Month.MARCH, Month.MAY, Month.JULY, Month.OCTOBER)

    /**
     * Lowercase medieval numerals: additive fours (iiij), final i written as j (ij, vj, viij, xij); a lone
     * 1 stays "i". [finalJ] off gives plain i (viii), which still reads correctly on watch faces that force
     * capitals.
     */
    fun numeral(n: Int, finalJ: Boolean = true): String {
        require(n in 1..39) { "numeral out of range: $n" }
        val units = listOf("", "i", "ii", "iii", "iiii", "v", "vi", "vii", "viii", "ix")[n % 10]
        val s = "x".repeat(n / 10) + units
        return if (finalJ && s.length > 1 && s.endsWith('i')) s.dropLast(1) + "j" else s
    }

    /** Circled number glyph for 1..30 (①..⑳, then ㉑..㉚); no letter case, so faces can't capitalize it. */
    fun circled(n: Int): String {
        require(n in 1..30) { "circled number out of range: $n" }
        val codePoint = if (n <= 20) 0x2460 + n - 1 else 0x3251 + n - 21
        return String(Character.toChars(codePoint))
    }

    // --- Moon -----------------------------------------------------------------------------------

    /** Golden number, 1..19. */
    fun goldenNumber(year: Int) = year % 19 + 1

    /** Gregorian epact, 0..29 (0 is written "*"): the moon's age on the eve of January 1. */
    fun epact(year: Int): Int {
        val g = goldenNumber(year)
        val century = year / 100 + 1
        val solar = 3 * century / 4 - 12       // dropped leap days since 1582
        val lunar = (8 * century + 5) / 25 - 5 // Clavius' lunar correction
        return Math.floorMod(11 * g + 20 + lunar - solar, 30)
    }

    /**
     * Ecclesiastical age of the moon (luna j..xxx) on [date]: days since the most recent new moon in
     * the Gregorian calendar of epacts, counting the leap day together with the day after it.
     */
    fun lunarDay(date: LocalDate): Int {
        var d = date
        var count = 1
        // A lunation is at most 30 days (31 calendar days across a leap day).
        repeat(32) {
            if (isNewMoon(d)) return count
            val prev = d.minusDays(1)
            // Feb 24/25 of a leap year are one day in lunar reckoning.
            if (!(d.isLeapYear && d.monthValue == 2 && d.dayOfMonth == 25)) count++
            d = prev
        }
        error("No new moon found before $date")
    }

    /**
     * Easter Day as the kalendar finds it: the Sunday after the first luna xiv (the Paschal full moon)
     * on or after March 21. Uses the same epact tables as [lunarDay], so the two always agree.
     */
    fun easter(year: Int): LocalDate {
        var d = LocalDate.of(year, 3, 21)
        while (lunarDay(d) != 14) d = d.plusDays(1)
        d = d.plusDays(1)
        while (d.dayOfWeek != java.time.DayOfWeek.SUNDAY) d = d.plusDays(1)
        return d
    }

    private fun isNewMoon(date: LocalDate): Boolean {
        val year = date.year
        val e = epact(year)
        // Epact 25 is written as Arabic "25" when the golden number exceeds 11, so that it never
        // shares a new moon with epact 24 in the same 19-year cycle.
        val key = if (e == 25 && goldenNumber(year) > 11) ARABIC_25 else e
        return key in epactLabels(date)
    }

    private const val ARABIC_25 = 30

    /**
     * The epact labels printed beside [date] in the Gregorian kalendar. Counting from Jan 1 the
     * labels run backwards from "*" in alternating 30-day (full) and 29-day (hollow) cycles; in
     * hollow cycles xxv and xxiv share a day. Arabic 25 sits with xxv in full cycles and with xxvi
     * in hollow ones.
     */
    private fun epactLabels(date: LocalDate): Set<Int> {
        var doy = date.dayOfYear - 1 // 0-based
        if (date.isLeapYear && doy >= 55) {
            // Leap year: Feb 25 (doy 55) repeats Feb 24's labels and everything after shifts back,
            // so March 1 is always "*".
            doy -= 1
        }
        var full = true
        var len = 30
        while (doy >= len) {
            doy -= len
            full = !full
            len = if (full) 30 else 29
        }
        val p = doy
        return if (full) {
            val label = Math.floorMod(-p, 30)
            if (label == 25) setOf(25, ARABIC_25) else setOf(label)
        } else {
            when {
                p == 0 -> setOf(0)
                p <= 3 -> setOf(30 - p)      // xxix..xxvii
                p == 4 -> setOf(26, ARABIC_25)
                p == 5 -> setOf(25, 24)
                else -> setOf(29 - p)        // xxiii..j
            }
        }
    }
}
