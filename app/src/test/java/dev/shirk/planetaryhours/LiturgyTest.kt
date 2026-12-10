package dev.shirk.planetaryhours

import dev.shirk.planetaryhours.Liturgy.Rite.PRAYER_BOOK
import dev.shirk.planetaryhours.Liturgy.Rite.SARUM
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class LiturgyTest {

    private fun name(rite: Liturgy.Rite, y: Int, m: Int, d: Int) =
        Liturgy.day(LocalDate.of(y, m, d), rite).observance?.fullName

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
            assertEquals("Easter", short(rite, 2026, 4, 5))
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
            assertEquals("Monday after the Second Sunday in Advent", mon.fullName)
            assertEquals("Monday", mon.short)
            assertEquals("Monday after Advent ij", mon.name)
            assertEquals("Tuesday after Advent i", Liturgy.temporale(LocalDate.of(2026, 12, 1), rite).name)
            assertEquals("The First Sunday in Advent", Liturgy.temporale(LocalDate.of(2026, 11, 29), rite).name)
            assertEquals("Ember Wednesday in Advent", Liturgy.temporale(LocalDate.of(2026, 12, 16), rite).name)
            assertEquals("Ember Wednesday in Advent", Liturgy.temporale(LocalDate.of(2026, 12, 16), rite).fullName)
            assertEquals("Tuesday in the 8ve of Christmas", Liturgy.temporale(LocalDate.of(2026, 12, 29), rite).name)
            assertEquals("Wednesday in Christmas ij", Liturgy.temporale(LocalDate.of(2030, 1, 2), rite).name)
            // 2023: Jan 1 is a Sunday (the Circumcision), so no Second Sunday; Jan 2-5 still take it.
            assertEquals("Monday in Christmas ij", Liturgy.temporale(LocalDate.of(2023, 1, 2), rite).name)
            assertEquals("The Second Sunday after Christmas", Liturgy.temporale(LocalDate.of(2027, 1, 3), rite).name)
            assertEquals("Thursday in the 8ve of the Epiphany", Liturgy.temporale(LocalDate.of(2027, 1, 7), rite).name)
            assertEquals(Liturgy.Degree.FERIA, mon.degree)
            assertEquals("Thursday after Ash Wednesday", Liturgy.temporale(LocalDate.of(2026, 2, 19), rite).fullName)
            assertEquals("Monday after Septuagesima", Liturgy.temporale(LocalDate.of(2026, 2, 2), rite).fullName)
            // Octaves outrank the Sunday within them: Ascension 2026 is May 14.
            assertEquals("Friday in the 8ve of the Ascension", Liturgy.temporale(LocalDate.of(2026, 5, 15), rite).fullName)
            assertEquals("Monday in the 8ve of the Ascension", Liturgy.temporale(LocalDate.of(2026, 5, 18), rite).name)
            assertEquals("The Octave of the Ascension", Liturgy.temporale(LocalDate.of(2026, 5, 21), rite).name)
            assertEquals("Friday after Ascension Sunday", Liturgy.temporale(LocalDate.of(2026, 5, 22), rite).name)
            assertEquals("Monday in the 8ve of the Epiphany", Liturgy.temporale(LocalDate.of(2027, 1, 11), rite).name)
            assertEquals("The Octave of the Epiphany", Liturgy.temporale(LocalDate.of(2027, 1, 13), rite).name)
            assertEquals("The Second Sunday in Advent", Liturgy.temporale(LocalDate.of(2026, 12, 6), rite).name)
            assertEquals("The Innocents’ Day", Liturgy.temporale(LocalDate.of(2026, 12, 28), rite).name)
            assertEquals("Friday after Trinity Sunday", Liturgy.temporale(LocalDate.of(2026, 6, 5), rite).fullName)
            assertEquals("Tuesday in the 8ve of Christmas", Liturgy.temporale(LocalDate.of(2026, 12, 29), rite).fullName)
            assertEquals("Tuesday in the Second Week after Christmas", Liturgy.temporale(LocalDate.of(2027, 1, 5), rite).fullName)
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
                assertTrue("$rite $d '${t.name}'", t.name.length <= Liturgy.NAME_MAX)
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
        // 2028 is bissextile: Feb 24 is the inserted day and St Matthias (vj Kal Mar) is kept on the 25th,
        // in both rites.
        for (rite in Liturgy.Rite.entries) {
            assertEquals("St Matthias", short(rite, 2028, 2, 25))
            assertNull(short(rite, 2028, 2, 24))
            assertEquals("St Matthias", short(rite, 2027, 2, 24))
        }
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
            "${t.fullName} [${t.name}] ${t.degree}"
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

    /**
     * Writes every resolved day of 2020-2040, both rites, to build/liturgy/resolved-<rite>.txt: the day's
     * observance, then anything kept with it. For comparing before and after a change to the rules.
     */
    @Test
    fun dumpResolved() {
        for (rite in Liturgy.Rite.entries) {
            val out = StringBuilder()
            var d = LocalDate.of(2020, 1, 1)
            while (d.year <= 2040) {
                val day = Liturgy.day(d, rite)
                out.append(d).append(' ').append(day.observance?.short ?: "-")
                day.commemorations.forEach { out.append(" +comm ").append(it.short) }
                day.fast?.let { out.append(" +fast ").append(it.short) }
                day.decidedBy?.let { out.append("  @ ").append(it) }
                out.append('\n')
                d = d.plusDays(1)
            }
            val file = java.io.File("build/liturgy/resolved-${rite.name.lowercase()}.txt")
            file.parentFile?.mkdirs()
            file.writeText(out.toString())
        }
    }

    /** Writes the temporale's naming for 2020-2040, both rites and both numeral styles, to build/liturgy/temporale-<rite>.txt. */
    @Test
    fun dumpTemporale() {
        for (rite in Liturgy.Rite.entries) {
            val out = StringBuilder()
            for (finalJ in listOf(true, false)) {
                var d = LocalDate.of(2020, 1, 1)
                while (d.year <= 2040) {
                    val t = Liturgy.temporale(d, rite, finalJ)
                    out.append(d).append(if (finalJ) " j " else " i ").append(t.fullName).append(" [").append(t.short)
                        .append("] ").append(t.name).append(' ')
                        .append(t.degree).append('\n')
                    d = d.plusDays(1)
                }
            }
            val file = java.io.File("build/liturgy/temporale-${rite.name.lowercase()}.txt")
            file.parentFile?.mkdirs()
            file.writeText(out.toString())
        }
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
        val keys = SarumKalendar.entries.map { it.first }
        assertEquals("Sarum has duplicate dates: ${keys.groupBy { it }.filter { it.value.size > 1 }.keys}",
            keys.size, keys.toSet().size)
        for ((md, obs) in SarumKalendar.entries) {
            assertTrue("Sarum $md short '${obs.short}'", obs.short.length <= Liturgy.SHORT_MAX)
            assertTrue("Sarum $md has a name", obs.fullName.isNotBlank())
        }
        val bookRanks = KalendarFile.RANKS.values.toSet()
        assertTrue(SarumKalendar.entries.none { it.second.rank in bookRanks })
    }

    // --- The Prayer Book's kalendar file ------------------------------------------------------

    @Test
    fun prayerBookFileIsWellFormed() {
        val file = PrayerBookKalendar.file
        assertTrue(file.feasts.size > 90)
        assertTrue(file.temporale(2026, true).size > 85) // the Sundays, and the named weekdays
        for (year in 2020..2040) {
            val dates = file.feasts.map { it.date.on(year) }
            assertEquals("$year: two feasts on one day: ${dates.groupBy { it }.filter { it.value.size > 1 }.keys}",
                dates.size, dates.toSet().size)
            assertTrue(dates.all { it.year == year })
        }
        // Every day named in [precedence] is a day of the temporale.
        val shorts = mutableSetOf<String>()
        var d = LocalDate.of(2020, 1, 1)
        while (d.year <= 2040) {
            Liturgy.temporale(d, PRAYER_BOOK).let { shorts += it.short }
            d = d.plusDays(1)
        }
        assertEquals(emptySet<String>(), file.dayNames - shorts)
    }

    @Test
    fun romanDates() {
        fun on(s: String, y: Int) = KalendarFile.date(s)!!.on(y)
        assertEquals(LocalDate.of(2027, 2, 24), on("vj Kal Mar", 2027))
        assertEquals(LocalDate.of(2028, 2, 25), on("vj Kal Mar", 2028))
        assertEquals(LocalDate.of(2028, 2, 23), on("vij Kal Mar", 2028)) // before the bissextile day
        assertEquals(LocalDate.of(2028, 2, 29), on("prid Kal Mar", 2028))
        assertEquals(LocalDate.of(2027, 2, 14), on("xvj Kal Mar", 2027))
        assertEquals(LocalDate.of(2028, 2, 14), on("xvj Kal Mar", 2028))
        assertEquals(LocalDate.of(2026, 3, 15), on("Id Mar", 2026))
        assertEquals(LocalDate.of(2026, 2, 5), on("Non Feb", 2026))
        assertEquals(LocalDate.of(2026, 12, 29), on("iiij Kal Jan", 2026)) // in the December before
        assertEquals(LocalDate.of(2026, 1, 1), on("Kal Jan", 2026))
        assertEquals(LocalDate.of(2026, 12, 13), on("Id Dec", 2026))
    }

    @Test
    fun relativeDates() {
        fun on(s: String, y: Int) = KalendarFile.date(s)!!.on(y)
        assertEquals(LocalDate.of(2026, 9, 16), on("Wed after Sep 14", 2026))
        assertEquals(LocalDate.of(2026, 6, 4), on("Easter+60", 2026))
        assertEquals(LocalDate.of(2026, 2, 18), on("Easter-46", 2026))
        assertEquals(LocalDate.of(2027, 4, 6), on("Tue after Low Sunday", 2027))
        assertEquals(LocalDate.of(2025, 12, 2), on("Tue after Advent Sunday", 2025))
        assertEquals(LocalDate.of(2026, 7, 12), on("Sun after Jul 7", 2026))
        assertNull(KalendarFile.date("St Andrew"))
    }

    @Test
    fun badLinesSayWhere() {
        fun error(text: String) = runCatching { KalendarFile.parse(text, "test.kal") }.exceptionOrNull()?.message
        assertEquals("test.kal:2: unknown rank 'scarlet' (${KalendarFile.RANKS.keys.joinToString()})",
            error("[sanctorale]\nJan 25 | scarlet | St Paul | Conversion of St Paul"))
        assertEquals("test.kal:2: not a date: 'Jan 32x'", error("[sanctorale]\nJan 32x | greater | St Paul | Conversion"))
        assertEquals("test.kal:4: no feast or rank 'St Pual' in [sanctorale]",
            error("[sanctorale]\nJan 25 | greater | St Paul | Conversion\n[precedence]\n* | St Pual | feast"))
        assertEquals("test.kal:2: {n} needs a series (Sun 2..4 after ...)",
            error("[temporale]\nEaster | principal | Easter {n} | Easter Day"))
        assertEquals("test.kal:2: unknown template {m}", error("[temporale]\nSun 1..2 after Easter | sunday | Easter {m} | x"))
        assertEquals("test.kal:2: unknown attribute 'colour' (fullName, week, weekdays, ref, before, octave)",
            error("[temporale]\nEaster | principal | Easter Day | Easter Day | colour=red"))
        assertEquals("test.kal:2: expected 'fullName=...', not 'colour=red'",
            error("[sanctorale]\nJan 25 | greater | St Paul | St Paul | colour=red"))
        // A saint's full name comes from fullName; without it, from the name.
        val saints = KalendarFile.parse(
            "[sanctorale]\nJan 25 | greater | St Paul | Conversion of St Paul | fullName=The Conversion of Saint Paul\n" +
                "Jan 26 | lesser | St Polycarp | St Polycarp\n[precedence]\n* | * | feast", "test.kal").feasts
        assertEquals("The Conversion of Saint Paul", saints[0].fullName)
        assertEquals("Conversion of St Paul", saints[0].name)
        assertEquals(null, saints[1].fullName)
    }

    @Test
    fun temporaleSeriesAndPrecedence() {
        val file = KalendarFile.parse(
            """
            [temporale]
            Sun 1..3 after Easter | sunday  | Easter {n} | The {Nth} Sunday after Easter | before=Easter+20
            Easter+14             | feria   | Mid       | Midweek, as it were
            Easter+7              | sunday  | Low       | Low Sunday, second
            Easter                | principal | Easter Day | Easter Day
            Easter+1..Easter+2    | greater | Easter {Wd} | {Wd} in Easter Week
            [precedence]
            * | * | feast
            """.trimIndent(), "test.kal",
        )
        val y = file.temporale(2026, finalJ = true) // Easter April 5
        assertEquals("Easter i", y.getValue(LocalDate.of(2026, 4, 12)).short) // the earlier line, of equal rank
        assertEquals("The Second Sunday after Easter", y.getValue(LocalDate.of(2026, 4, 19)).name) // beats the feria
        assertNull(y[LocalDate.of(2026, 4, 26)]) // not before Easter+20
        assertEquals("Easter Tuesday", y.getValue(LocalDate.of(2026, 4, 7)).short)
        assertEquals("Easter ii", file.temporale(2026, finalJ = false).getValue(LocalDate.of(2026, 4, 19)).short)
    }

    @Test
    fun prayerBookFastIsKeptWithTheFeast() {
        // Ember Wednesday, September 16, 2026, is St Ninian: the feast is kept, and the fast with it.
        val day = Liturgy.day(LocalDate.of(2026, 9, 16), PRAYER_BOOK)
        assertEquals("St Ninian", day.observance?.short)
        assertEquals("Ember Wednesday", day.fast?.short)
        assertTrue(day.decidedBy!!.startsWith("prayer-book-1928.kal:"))
    }

    @Test
    fun prayerBookTableOfFasts() {
        fun fast(y: Int, m: Int, d: Int) = Liturgy.day(LocalDate.of(y, m, d), PRAYER_BOOK).fast?.short
        // Lent 2026 (Ash Wednesday February 18): its weekdays, not its Sundays; a Friday in Lent is Lent.
        assertEquals("Lent", fast(2026, 2, 19))
        assertEquals("Lent", fast(2026, 2, 20))
        assertNull(fast(2026, 2, 22))
        // Ash Wednesday and the Ember days are fasts of their own, not beside one.
        assertNull(fast(2026, 2, 18))
        assertEquals("Ember Friday", Liturgy.day(LocalDate.of(2026, 12, 18), PRAYER_BOOK).observance?.short)
        assertNull(fast(2026, 12, 18))
        // Every Friday, with a feast too, except from Christmas to the Epiphany.
        assertEquals("St Clement Alex.", Liturgy.day(LocalDate.of(2026, 12, 4), PRAYER_BOOK).observance?.short)
        assertEquals("Friday", fast(2026, 12, 4))
        assertNull(fast(2026, 12, 25))
        assertNull(fast(2027, 1, 1))
        assertEquals("Friday", fast(2027, 1, 8))
        // A span over New Year, and except.
        val w = KalendarFile.whens("Fri except Dec 25..Jan 6").single()
        val days = w.days(2026).map { it.first }
        assertTrue(LocalDate.of(2026, 1, 9) in days && LocalDate.of(2026, 1, 2) !in days && LocalDate.of(2026, 12, 25) !in days)
        // Sarum has no Table of Fasts yet.
        assertNull(Liturgy.day(LocalDate.of(2026, 12, 4), SARUM).fast)
    }

    @Test
    fun theFaceShowsTheDayKept() {
        fun face(rite: Liturgy.Rite, y: Int, m: Int, d: Int) = Liturgy.forFace(LocalDate.of(y, m, d), rite)
        // St Andrew, moved from Advent Sunday 2025 to the Tuesday: a greater feast, in red.
        face(PRAYER_BOOK, 2025, 12, 2).let {
            assertEquals("St Andrew", it.short)
            assertEquals("St. Andrew", it.name)
            assertEquals("St. Andrew, Apostle", it.fullName)
            assertEquals(Liturgy.Degree.PRINCIPAL, it.degree)
        }
        // St Ninian on Ember Wednesday 2026: the fast until Evensong, then the saint, a lesser feast, not red.
        assertEquals("Ember Wednesday", face(PRAYER_BOOK, 2026, 9, 16).short)
        Liturgy.forFace(LocalDate.of(2026, 9, 16), PRAYER_BOOK, evening = true).let {
            assertEquals("St Ninian", it.short)
            assertEquals(Liturgy.Degree.OBSERVANCE, it.degree)
        }
        // St Nicolas gives way to Advent ij (December 6, 2026); a plain weekday keeps the temporale.
        assertEquals("The Second Sunday in Advent", face(PRAYER_BOOK, 2026, 12, 6).name)
        assertEquals("Monday after Advent ij", face(PRAYER_BOOK, 2026, 12, 7).name)
        // Sarum shows the temporale alone, for now.
        assertEquals(Liturgy.temporale(LocalDate.of(2026, 9, 16), SARUM), face(SARUM, 2026, 9, 16))
        // Fasts: beside a feast, beside a weekday, the day itself. The name is as it would be without.
        assertEquals("Thursday after Ash Wednesday", face(PRAYER_BOOK, 2026, 2, 19).name)
        assertTrue(face(PRAYER_BOOK, 2026, 12, 4).fast) // St Clement Alex., a Friday
        assertTrue(face(PRAYER_BOOK, 2026, 12, 18).fast) // Ember Friday
        assertTrue(face(PRAYER_BOOK, 2026, 2, 18).fast) // Ash Wednesday
        assertFalse(face(PRAYER_BOOK, 2026, 12, 7).fast)
        assertFalse(face(PRAYER_BOOK, 2026, 12, 25).fast)
        // Everything fits the arc.
        val tooLong = sortedSetOf<String>()
        var d = LocalDate.of(2020, 1, 1)
        while (d.year <= 2040) {
            val f = Liturgy.forFace(d, PRAYER_BOOK)
            if (f.name.length > Liturgy.NAME_MAX) tooLong += "'${f.name}'"
            d = d.plusDays(1)
        }
        assertEquals(emptySet<String>(), tooLong)
    }

    /** Writes what the top of the face shows, Prayer Book, 2026-2027, to build/liturgy/face-prayer_book.txt. */
    @Test
    fun dumpFace() {
        val out = StringBuilder()
        var d = LocalDate.of(2026, 1, 1)
        while (d.year <= 2027) {
            fun show(f: Liturgy.TemporalDay) = (if (f.fast) "${Liturgy.FAST}  " else "") + f.name +
                (if (f.degree == Liturgy.Degree.PRINCIPAL) "  (red)" else "")
            val morning = Liturgy.forFace(d, PRAYER_BOOK)
            val evening = Liturgy.forFace(d, PRAYER_BOOK, evening = true)
            out.append(d).append(' ').append(d.dayOfWeek.name.take(3)).append("  ").append(show(morning))
                .append(if (evening != morning.copy(fast = false)) "   / Evensong: ${show(evening)}" else "")
                .append('\n')
            d = d.plusDays(1)
        }
        java.io.File("build/liturgy").mkdirs()
        java.io.File("build/liturgy/face-prayer_book.txt").writeText(out.toString())
    }

    @Test
    fun evensong() {
        fun morning(y: Int, m: Int, d: Int) = Liturgy.forFace(LocalDate.of(y, m, d), PRAYER_BOOK)
        fun evening(y: Int, m: Int, d: Int) = Liturgy.forFace(LocalDate.of(y, m, d), PRAYER_BOOK, evening = true)
        // Ember Wednesday and O Sapientia, 2026: the fast until Evensong, the rubric from it.
        morning(2026, 12, 16).let { assertEquals("Ember Wednesday in Advent", it.name); assertTrue(it.fast) }
        evening(2026, 12, 16).let { assertEquals("O Sapientia", it.name); assertFalse(it.fast) }
        // A Friday: the saint all day, the fast only until Evensong.
        morning(2026, 12, 4).let { assertEquals("St. Clement Alex.", it.name); assertTrue(it.fast) }
        evening(2026, 12, 4).let { assertEquals("St. Clement Alex.", it.name); assertFalse(it.fast) }
        // First Evensong of Christmas on its fasting Eve; of a Sunday on Saturday.
        evening(2026, 12, 24).let { assertEquals("Christmas Day", it.short); assertFalse(it.fast) }
        assertEquals("Advent ij", evening(2026, 12, 5).short)
        // A plain weekday before a plain weekday keeps its own.
        assertEquals("Monday after Advent ij", evening(2026, 12, 7).name)
        // Easter Day keeps its Evensong from Easter Monday, a greater feast.
        assertEquals("Easter", evening(2026, 4, 5).short)
        // A greater feast on Monday has Sunday's Evensong: the Conversion of St Paul, Jan 25 2027.
        assertEquals("Conversion Paul", evening(2027, 1, 24).short)
        // A greater feast on Saturday keeps it (St Thomas, Dec 21 2024, before Advent iiij) ...
        assertEquals("St Thomas", evening(2024, 12, 21).short)
        // ... except before Advent Sunday (St Andrew, Nov 30 2024).
        assertEquals("Advent Sunday", evening(2024, 11, 30).short)
        // St Matthias the day after Ash Wednesday (Feb 23, 2039): Evensong is Ash Wednesday's.
        assertEquals("St Matthias", morning(2039, 2, 24).short)
        assertEquals("Ash Wednesday", evening(2039, 2, 23).short)
        // St Philip and St James as the Vigil of the Ascension (Easter on March 24: next in 2391): the First
        // Evensong of the Ascension.
        val year = (2000..2500).first { KalendarFile.ANCHORS.getValue("Ascension Day")(it) == LocalDate.of(it, 5, 2) }
        assertEquals("Philip & James", short(PRAYER_BOOK, year, 5, 1))
        assertEquals("Rogation Wed.", morning(year, 5, 1).short) // the fast's, until Evensong
        assertEquals("Ascension Day", evening(year, 5, 1).short)
        // Christmas evening keeps Christmas; St Stephen's evening is St John's.
        assertEquals("Christmas Day", evening(2026, 12, 25).short)
        assertEquals("St John Evang.", evening(2026, 12, 26).short)
    }

    @Test
    fun prayerBookCorpusChristiIsALesserFeast() {
        // May 27, 2027 is Corpus Christi and the Venerable Bede: Corpus Christi is kept, Bede left out.
        // It is not one of the principal days (red) in the Prayer Book, as it is in Sarum.
        assertEquals("Corpus Christi", short(PRAYER_BOOK, 2027, 5, 27))
        assertEquals(Liturgy.Degree.OBSERVANCE, Liturgy.temporale(LocalDate.of(2027, 5, 27), PRAYER_BOOK).degree)
        assertEquals(Liturgy.Degree.PRINCIPAL, Liturgy.temporale(LocalDate.of(2027, 5, 27), SARUM).degree)
    }
}
