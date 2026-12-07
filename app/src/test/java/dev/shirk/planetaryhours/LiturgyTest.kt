package dev.shirk.planetaryhours

import dev.shirk.planetaryhours.Liturgy.Rite.PRAYER_BOOK
import dev.shirk.planetaryhours.Liturgy.Rite.SARUM
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class LiturgyTest {

    private fun name(rite: Liturgy.Rite, y: Int, m: Int, d: Int) =
        Liturgy.day(LocalDate.of(y, m, d), rite).observance?.name

    private fun short(rite: Liturgy.Rite, y: Int, m: Int, d: Int) =
        Liturgy.day(LocalDate.of(y, m, d), rite).observance?.short

    // --- Temporale ------------------------------------------------------------------------------

    @Test
    fun adventSunday() {
        assertEquals(LocalDate.of(2025, 11, 30), Liturgy.adventSunday(2025))
        assertEquals(LocalDate.of(2026, 11, 29), Liturgy.adventSunday(2026))
        assertEquals(LocalDate.of(2027, 11, 28), Liturgy.adventSunday(2027))
        assertEquals(LocalDate.of(2028, 12, 3), Liturgy.adventSunday(2028))
    }

    @Test
    fun movableDays2026() {
        // Easter 2026 is April 5.
        for (rite in Liturgy.Rite.entries) {
            assertEquals("Septuagesima", short(rite, 2026, 2, 1))
            assertEquals("Ash Wednesday", short(rite, 2026, 2, 18))
            assertEquals("Palm Sunday", short(rite, 2026, 3, 29))
            assertEquals("Good Friday", short(rite, 2026, 4, 3))
            assertEquals("Easter Day", short(rite, 2026, 4, 5))
            assertEquals("Low Sunday", short(rite, 2026, 4, 12))
            assertEquals("Ascension Day", short(rite, 2026, 5, 14))
            assertEquals("Whitsunday", short(rite, 2026, 5, 24))
            assertEquals("Trinity Sunday", short(rite, 2026, 5, 31))
            assertEquals("Trinity i", short(rite, 2026, 6, 7))
            assertEquals("Advent Sunday", short(rite, 2026, 11, 29))
        }
        assertEquals("Corpus Christi", short(SARUM, 2026, 6, 4))
    }

    @Test
    fun sundaysAfterTrinityRunToAdvent() {
        // 2025: Trinity June 15, Advent Sunday November 30. Oct 12 (no Sarum feast) is Trinity xvij;
        // Nov 23 is the Prayer Book's Sunday next before Advent, but in Sarum St Clement (ix lessons)
        // takes the Inferior Sunday.
        assertEquals("The Seventeenth Sunday after Trinity", name(SARUM, 2025, 10, 12))
        assertEquals("The Sunday next before Advent", name(PRAYER_BOOK, 2025, 11, 23))
        assertEquals("St Clement", short(SARUM, 2025, 11, 23))
        // 2027: Easter March 28, so Trinity May 23 and 26 Sundays after it before Advent (Nov 28);
        // the last is the Sunday next before Advent in both rites.
        assertEquals("Trinity xxv", short(PRAYER_BOOK, 2027, 11, 14))
        assertEquals("Stir-up Sunday", short(SARUM, 2027, 11, 21))
    }

    @Test
    fun emberDays() {
        // Holy Cross 2026 is a Monday: Ember Wednesday Sept 16 (but St Ninian takes it), Friday 18, Saturday 19.
        assertEquals("St Ninian", short(PRAYER_BOOK, 2026, 9, 16))
        assertEquals("Ember Friday", short(PRAYER_BOOK, 2026, 9, 18))
        assertEquals("Ember Saturday", short(SARUM, 2026, 9, 19))
        // Lent 2026: first Sunday Feb 22, so Ember Wednesday Feb 25.
        assertEquals("Ember Wednesday", short(PRAYER_BOOK, 2026, 2, 25))
    }

    @Test
    fun numeralsFollowFinalJ() {
        assertEquals("Trinity ij", Liturgy.day(LocalDate.of(2026, 6, 14), PRAYER_BOOK, finalJ = true).observance?.short)
        assertEquals("Trinity ii", Liturgy.day(LocalDate.of(2026, 6, 14), PRAYER_BOOK, finalJ = false).observance?.short)
    }

    // --- Precedence ----------------------------------------------------------------------------

    @Test
    fun christmas() {
        for (rite in Liturgy.Rite.entries) {
            assertTrue(name(rite, 2026, 12, 25)!!.contains("Christmas") || name(rite, 2026, 12, 25)!!.contains("Nativity"))
        }
    }

    @Test
    fun plainWeekdaysAreNamedAfterTheirSunday() {
        for (rite in Liturgy.Rite.entries) {
            val mon = Liturgy.temporale(LocalDate.of(2026, 12, 7), rite)
            assertEquals("Monday after the Second Sunday in Advent", mon.name)
            assertEquals("Monday", mon.short)
            assertEquals("Monday after" to "Advent ij", mon.halves)
            assertEquals("Tuesday after" to "Advent i", Liturgy.temporale(LocalDate.of(2026, 12, 1), rite).halves)
            assertEquals("The First Sunday" to "in Advent", Liturgy.temporale(LocalDate.of(2026, 11, 29), rite).halves)
            assertEquals("Ember Wednesday" to "in Advent iij", Liturgy.temporale(LocalDate.of(2026, 12, 16), rite).halves)
            assertEquals("Tuesday in the" to "8ve of Christmas", Liturgy.temporale(LocalDate.of(2026, 12, 29), rite).halves)
            assertEquals("Wednesday in" to "Christmas ij", Liturgy.temporale(LocalDate.of(2030, 1, 2), rite).halves)
            // 2023: Jan 1 is a Sunday (the Circumcision), so no Second Sunday; Jan 2-5 still take it.
            assertEquals("Monday in" to "Christmas ij", Liturgy.temporale(LocalDate.of(2023, 1, 2), rite).halves)
            assertEquals("Second Sunday" to "after Christmas", Liturgy.temporale(LocalDate.of(2027, 1, 3), rite).halves)
            assertEquals("Thursday in the" to "8ve of Epiphany", Liturgy.temporale(LocalDate.of(2027, 1, 7), rite).halves)
            assertEquals(Liturgy.Degree.FERIA, mon.degree)
            assertEquals("Thursday after Ash Wednesday", Liturgy.temporale(LocalDate.of(2026, 2, 19), rite).name)
            assertEquals("Monday after Septuagesima", Liturgy.temporale(LocalDate.of(2026, 2, 2), rite).name)
            // Octaves outrank the Sunday within them: Ascension 2026 is May 14.
            assertEquals("Friday in the Octave of the Ascension", Liturgy.temporale(LocalDate.of(2026, 5, 15), rite).name)
            assertEquals("Monday in the" to "8ve of Ascension", Liturgy.temporale(LocalDate.of(2026, 5, 18), rite).halves)
            assertEquals("The Octave of" to "the Ascension", Liturgy.temporale(LocalDate.of(2026, 5, 21), rite).halves)
            assertEquals("Friday after" to "Ascension Sunday", Liturgy.temporale(LocalDate.of(2026, 5, 22), rite).halves)
            assertEquals("Monday in the" to "8ve of Epiphany", Liturgy.temporale(LocalDate.of(2027, 1, 11), rite).halves)
            assertEquals("The Octave of" to "the Epiphany", Liturgy.temporale(LocalDate.of(2027, 1, 13), rite).halves)
            assertEquals("The ij Sunday" to "in Advent", Liturgy.temporale(LocalDate.of(2026, 12, 6), rite).halves)
            assertEquals("The Holy" to "Innocents", Liturgy.temporale(LocalDate.of(2026, 12, 28), rite).halves)
            assertEquals("Friday after Trinity Sunday", Liturgy.temporale(LocalDate.of(2026, 6, 5), rite).name)
            assertEquals("Tuesday in the Octave of Christmas", Liturgy.temporale(LocalDate.of(2026, 12, 29), rite).name)
            assertEquals("Tuesday in the Second Week after Christmas", Liturgy.temporale(LocalDate.of(2027, 1, 5), rite).name)
            assertEquals(Liturgy.Degree.PRINCIPAL, Liturgy.temporale(LocalDate.of(2026, 12, 25), rite).degree)
            assertEquals(Liturgy.Degree.SUNDAY, Liturgy.temporale(LocalDate.of(2026, 12, 6), rite).degree)
            assertEquals(Liturgy.Degree.OBSERVANCE, Liturgy.temporale(LocalDate.of(2026, 12, 16), rite).degree)
        }
    }

    @Test
    fun everyTemporalDayFitsTheArc() {
        for (rite in Liturgy.Rite.entries) {
            var d = LocalDate.of(2025, 1, 1)
            while (d.year <= 2035) {
                val t = Liturgy.temporale(d, rite)
                assertTrue("$rite $d '${t.short}'", t.short.length <= Liturgy.SHORT_MAX)
                val (a, b) = t.halves
                assertTrue("$rite $d '$a | $b'", a.length <= Liturgy.SHORT_MAX && b.length <= Liturgy.SHORT_MAX)
                d = d.plusDays(1)
            }
        }
    }

    @Test
    fun christmastideFeastsCoverTheSunday() {
        // December 27, 2026 is a Sunday: St John takes it whole, with no Sunday commemorated, and the
        // First Sunday after Christmas is not kept that year. January 1, 2023 likewise.
        for (rite in Liturgy.Rite.entries) {
            val day = Liturgy.day(LocalDate.of(2026, 12, 27), rite)
            assertEquals("St John Evang.", day.observance?.short)
            assertTrue(day.commemorations.isEmpty())
            assertEquals("Circumcision", short(rite, 2023, 1, 1))
            assertTrue(Liturgy.day(LocalDate.of(2023, 1, 1), rite).commemorations.isEmpty())
            assertEquals("Childermas", short(rite, 2026, 12, 28))
            // December 29, 2024 is a Sunday past the fixed days, so the temporale has it (in Sarum
            // St Thomas of Canterbury then outranks it).
            assertEquals("Christmas i", Liturgy.temporale(LocalDate.of(2024, 12, 29), rite).short)
        }
    }

    @Test
    fun stAndrewOnAdventSunday() {
        // November 30, 2025 is Advent Sunday. Sarum keeps St Andrew on the next free day; the 1928
        // Table V sends him to the Tuesday.
        for (rite in Liturgy.Rite.entries) assertEquals("Advent Sunday", short(rite, 2025, 11, 30))
        assertEquals("St Andrew", short(SARUM, 2025, 12, 1))
        assertNull(short(PRAYER_BOOK, 2025, 12, 1))
        assertEquals("St Andrew", short(PRAYER_BOOK, 2025, 12, 2))
    }

    @Test
    fun sarumGreaterSundayTransfersANineLessonFeast() {
        // December 6, 2026 is Advent ij, a Greater Sunday: St Nicholas (ix lessons) moves to Monday,
        // displacing the three-lesson Octave of St Andrew.
        assertEquals("Advent ij", short(SARUM, 2026, 12, 6))
        assertEquals("St Nicholas", short(SARUM, 2026, 12, 7))
    }

    @Test
    fun sarumLentWeekdaysHaveNoThreeLessonFeasts() {
        // 2026: Lent begins Feb 18. St Perpetua (iii lessons, Mar 7, a Saturday) gives way. St David
        // (ix, Mar 1) falls on Lent ij, can't displace St Chad's equal rank on the 2nd, and is kept on the 3rd.
        assertNull(short(SARUM, 2026, 3, 7))
        assertEquals("Lent ij", short(SARUM, 2026, 3, 1))
        assertEquals("St Chad", short(SARUM, 2026, 3, 2))
        assertEquals("St David", short(SARUM, 2026, 3, 3))
    }

    @Test
    fun ladyDayInHolyWeekGoesAfterLowSunday() {
        // 2027: March 25 is Maundy Thursday, Low Sunday April 4. Sarum keeps the Annunciation on the
        // first free day (Monday April 5); the 1928 Table V on the Tuesday after Low Sunday.
        assertEquals("Maundy Thursday", short(PRAYER_BOOK, 2027, 3, 25))
        assertEquals("Annunciation", short(SARUM, 2027, 4, 5))
        assertEquals("Annunciation", short(PRAYER_BOOK, 2027, 4, 6))
    }

    @Test
    fun blackLetterDayOnSundayGivesWay() {
        // St Nicholas, December 6, 2026, is the Second Sunday in Advent.
        assertEquals("Advent ij", short(PRAYER_BOOK, 2026, 12, 6))
    }

    @Test
    fun stMatthiasInLeapYear() {
        // 2028 is bissextile. Sarum: Feb 24 is the inserted day and St Matthias is kept on the 25th.
        // The Prayer Book keeps him on the 24th.
        assertEquals("St Matthias", short(SARUM, 2028, 2, 25))
        assertNull(short(SARUM, 2028, 2, 24))
        assertEquals("St Matthias", short(PRAYER_BOOK, 2028, 2, 24))
        assertEquals("St Matthias", short(SARUM, 2027, 2, 24))
    }

    @Test
    fun bothRitesShareTheTemporaleNames() {
        // 2026: Epiphany is a Tuesday, so Jan 11 is the First Sunday after the Epiphany in both rites.
        for (rite in Liturgy.Rite.entries) {
            assertEquals("The First Sunday after the Epiphany", name(rite, 2026, 1, 11))
            assertEquals("The First Sunday after Easter", name(rite, 2026, 4, 12))
            assertEquals("Rogation Sunday", short(rite, 2026, 5, 10))
        }
    }

    /**
     * Writes the year's temporale (no sanctorale) to build/liturgy/<year>.txt (-Dliturgy.year=, default
     * 2026): one line per named day, with a second line only where the rites differ.
     */
    @Test
    fun dumpYear() {
        val year = System.getProperty("liturgy.year")?.toIntOrNull() ?: 2026
        fun cell(t: Liturgy.TemporalDay) =
            "${t.name} [${t.halves.first} | ${t.halves.second}] ${t.degree}"
        val out = StringBuilder()
        var d = LocalDate.of(year, 1, 1)
        while (d.year == year) {
            val s = Liturgy.temporale(d, SARUM)
            val b = Liturgy.temporale(d, PRAYER_BOOK)
            val head = "$d ${d.dayOfWeek.name.take(3)}  "
            when {
                s == b -> out.append(head).append(cell(s)).append('\n')
                else -> out.append(head).append("Sarum: ").append(cell(s)).append('\n')
                    .append(" ".repeat(head.length)).append("BCP:   ").append(cell(b)).append('\n')
            }
            d = d.plusDays(1)
        }
        val file = java.io.File("build/liturgy/$year.txt")
        file.parentFile?.mkdirs()
        file.writeText(out.toString())
    }

    // --- Whole range ---------------------------------------------------------------------------

    @Test
    fun everyDayResolvesAndFitsTheArc() {
        for (rite in Liturgy.Rite.entries) for (finalJ in listOf(true, false)) {
            var d = LocalDate.of(2025, 1, 1)
            while (d.year <= 2035) {
                val obs = Liturgy.day(d, rite, finalJ).observance
                if (obs != null) {
                    assertTrue("$rite $d '${obs.short}' too long", obs.short.length <= Liturgy.SHORT_MAX)
                }
                d = d.plusDays(1)
            }
        }
    }

    @Test
    fun tablesAreWellFormed() {
        for ((table, entries) in listOf("Sarum" to SarumKalendar.entries, "Prayer Book" to PrayerBookKalendar.entries)) {
            val keys = entries.map { it.first }
            assertEquals("$table has duplicate dates: ${keys.groupBy { it }.filter { it.value.size > 1 }.keys}",
                keys.size, keys.toSet().size)
            for ((md, obs) in entries) {
                assertTrue("$table $md short '${obs.short}'", obs.short.length <= Liturgy.SHORT_MAX)
                assertTrue("$table $md has a name", obs.name.isNotBlank())
            }
        }
        assertTrue(PrayerBookKalendar.entries.all {
            it.second.rank == Liturgy.Rank.RED_LETTER || it.second.rank == Liturgy.Rank.BLACK_LETTER
        })
        assertTrue(SarumKalendar.entries.none {
            it.second.rank == Liturgy.Rank.RED_LETTER || it.second.rank == Liturgy.Rank.BLACK_LETTER
        })
    }
}
