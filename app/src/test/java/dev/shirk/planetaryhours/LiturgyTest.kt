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
        // 2025: Trinity June 15, Advent Sunday November 30. Oct 12 is Trinity xvij (and S. Wilfrid, a memory);
        // Nov 23 is the Sunday next before Advent: in Sarum the Lesser Sunday (e), so S. Clement (ix lessons) is
        // translated to the Monday, where S. John of the Cross (iii lessons) is remembered.
        assertEquals("Trinity xvij", short(SARUM, 2025, 10, 12))
        assertEquals("The Sunday next before Advent", name(PRAYER_BOOK, 2025, 11, 23))
        assertEquals("Stir-up Sunday", short(SARUM, 2025, 11, 23))
        Liturgy.day(LocalDate.of(2025, 11, 24), SARUM).let {
            assertEquals("S. Clement", it.observance?.short)
            assertEquals(listOf("S. John of Cross"), it.commemorations.map { c -> c.short })
        }
        // 2027: Easter March 28, so Trinity May 23 and 26 Sundays after it before Advent (Nov 28);
        // the last is the Sunday next before Advent in both rites.
        assertEquals("Trinity xxv", short(PRAYER_BOOK, 2027, 11, 14))
        assertEquals("Stir-up Sunday", Liturgy.temporale(LocalDate.of(2027, 11, 21), SARUM).short)
    }

    @Test
    fun emberDays() {
        // Holy Cross 2026 is a Monday: Ember Wednesday Sept 16 (but St Ninian takes it), Friday 18, Saturday 19.
        assertEquals("St Ninian", short(PRAYER_BOOK, 2026, 9, 16))
        assertEquals("Ember Friday", short(PRAYER_BOOK, 2026, 9, 18))
        assertEquals("Ember Saturday", Liturgy.temporale(LocalDate.of(2026, 9, 19), SARUM).short)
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
            assertEquals(Liturgy.Degree.PRINCIPAL, Liturgy.temporale(LocalDate.of(2026, 12, 25), rite).degree)
            assertEquals(Liturgy.Degree.SUNDAY, Liturgy.temporale(LocalDate.of(2026, 12, 6), rite).degree)
            assertEquals(Liturgy.Degree.OBSERVANCE, Liturgy.temporale(LocalDate.of(2026, 12, 16), rite).degree)
        }
        // The Friday after Corpus Christi (June 5, 2026): in Sarum a day within its octave.
        assertEquals("Friday after Trinity Sunday", Liturgy.temporale(LocalDate.of(2026, 6, 5), PRAYER_BOOK).fullName)
        assertEquals("Friday in the 8ve of Corpus Christi", Liturgy.temporale(LocalDate.of(2026, 6, 5), SARUM).fullName)
        // Christmastide differs. The Prayer Book: the octave weekdays, and a Second Sunday after Christmas.
        assertEquals("Tuesday in the 8ve of Christmas", Liturgy.temporale(LocalDate.of(2026, 12, 29), PRAYER_BOOK).name)
        assertEquals("Tuesday in the 8ve of Christmas", Liturgy.temporale(LocalDate.of(2026, 12, 29), PRAYER_BOOK).fullName)
        assertEquals("The Second Sunday after Christmas", Liturgy.temporale(LocalDate.of(2027, 1, 3), PRAYER_BOOK).name)
        assertEquals("Tuesday in the Second Week after Christmas", Liturgy.temporale(LocalDate.of(2027, 1, 5), PRAYER_BOOK).fullName)
        assertEquals("Wednesday in Christmas ij", Liturgy.temporale(LocalDate.of(2030, 1, 2), PRAYER_BOOK).name)
        // 2023: Jan 1 is a Sunday (the Circumcision), so no Second Sunday; Jan 2-5 still take it.
        assertEquals("Monday in Christmas ij", Liturgy.temporale(LocalDate.of(2023, 1, 2), PRAYER_BOOK).name)
        // Sarum (Palmer): S. Thomas, the Sixth Day of the octave (a Sunday or not), S. Silvester; no Sundays as such
        // from Jan 2 to 4; the Vigil of the Epiphany.
        assertEquals("S. Thomas", Liturgy.temporale(LocalDate.of(2026, 12, 29), SARUM).short)
        assertEquals("Sixth Day in the 8ve of Christmas", Liturgy.temporale(LocalDate.of(2026, 12, 30), SARUM).name)
        Liturgy.temporale(LocalDate.of(2029, 12, 30), SARUM).let {
            assertEquals("Sunday in the 8ve of Christmas", it.name)
            assertEquals(Liturgy.Degree.SUNDAY, it.degree)
        }
        assertEquals("S. Silvester", Liturgy.temporale(LocalDate.of(2026, 12, 31), SARUM).short)
        assertEquals(Liturgy.Degree.FERIA, Liturgy.temporale(LocalDate.of(2027, 1, 3), SARUM).degree)
        assertEquals("The Octave of S. Stephen", Liturgy.temporale(LocalDate.of(2030, 1, 2), SARUM).name)
        assertEquals("Vigil of the Epiphany", Liturgy.temporale(LocalDate.of(2027, 1, 5), SARUM).name)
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
            assertEquals(if (rite == SARUM) "S. John Evang." else "St John Evang.", day.observance?.short)
            assertTrue(day.commemorations.isEmpty())
            assertEquals("Circumcision", short(rite, 2023, 1, 1))
            assertTrue(Liturgy.day(LocalDate.of(2023, 1, 1), rite).commemorations.isEmpty())
            assertEquals("Childermas", short(rite, 2026, 12, 28))
        }
        // December 29, 2024 is a Sunday past the fixed days: the Prayer Book's First Sunday after Christmas, Sarum's
        // S. Thomas (whose Sunday office is always on the Sixth Day of the octave).
        assertEquals("Christmas i", Liturgy.temporale(LocalDate.of(2024, 12, 29), PRAYER_BOOK).short)
        assertEquals("S. Thomas", short(SARUM, 2024, 12, 29))
        // The Octave of the Epiphany on a Sunday (January 13, 2030) is kept, with a memory of the Sunday.
        Liturgy.day(LocalDate.of(2030, 1, 13), SARUM).let {
            assertEquals("Oct. Epiphany", it.observance?.short)
            assertEquals(listOf("S. Hilary", "Epiphany i"), it.commemorations.map { c -> c.short })
        }
        assertNull(short(SARUM, 2030, 1, 14))
    }

    @Test
    fun stAndrewOnAdventSunday() {
        // November 30, 2025 is Advent Sunday. Sarum keeps St Andrew on the next free day; the 1928
        // Table V sends him to the Tuesday.
        for (rite in Liturgy.Rite.entries) assertEquals("Advent Sunday", short(rite, 2025, 11, 30))
        assertEquals("S. Andrew", short(SARUM, 2025, 12, 1))
        assertNull(short(PRAYER_BOOK, 2025, 12, 1))
        assertEquals("St Andrew", short(PRAYER_BOOK, 2025, 12, 2))
    }

    @Test
    fun sarumGreaterSundayTransfersANineLessonFeast() {
        // December 6, 2026 is Advent ij, a Greater Sunday: St Nicholas (ix lessons) moves to Monday,
        // displacing the three-lesson Octave of St Andrew.
        assertEquals("Advent ij", short(SARUM, 2026, 12, 6))
        assertEquals("S. Nicholas", short(SARUM, 2026, 12, 7))
        assertTrue(Liturgy.day(LocalDate.of(2026, 12, 7), SARUM).commemorations.any { it.short == "Oct. S. Andrew" })
    }

    @Test
    fun sarumLentWeekdaysHaveNoThreeLessonFeasts() {
        // 2026: Lent begins Feb 18. St Perpetua (iii lessons, Mar 7, a Saturday) gives way. St David
        // (ix, Mar 1) falls on Lent ij, can't displace St Chad's equal rank on the 2nd, and is kept on the 3rd.
        assertNull(short(SARUM, 2026, 3, 7))
        assertEquals("Lent ij", short(SARUM, 2026, 3, 1))
        assertEquals("S. Chad", short(SARUM, 2026, 3, 2))
        assertEquals("S. David", short(SARUM, 2026, 3, 3))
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
    fun sarumTableOfOccurrence() {
        fun day(y: Int, m: Int, d: Int) = Liturgy.day(LocalDate.of(y, m, d), SARUM)
        fun comm(y: Int, m: Int, d: Int) = day(y, m, d).commemorations.map { it.short }
        // The Sixth Day of Christmas (a day with Rulers) against the octaves of S. Stephen &c. (without): A6/B1, 4.
        assertEquals("Christmas 8ve vj", day(2025, 12, 30).observance?.short)
        assertEquals(listOf("S. Stephen", "S. John Evang.", "Childermas", "S. Thomas"), comm(2025, 12, 30))
        // January 4, 2026 is a Sunday, but not a Sunday as such: nothing of it.
        assertEquals(listOf("S. Thomas"), comm(2026, 1, 4))
        // A feast of nine lessons within an octave without Rulers (S. Boniface, Corpus Christi 2026): A8/B6, 3.
        assertEquals("S. Boniface", day(2026, 6, 5).observance?.short)
        assertEquals(listOf("Corpus Christi"), comm(2026, 6, 5))
        // A day within S. Andrew's octave on an Inferior Feria in Advent: the feria, with a memory of the octave (A16/B1).
        assertNull(day(2025, 12, 2).observance)
        assertEquals(listOf("S. Andrew"), comm(2025, 12, 2))
        // On a feast in Advent, a memory of the feria (S. Andrew, translated from Advent Sunday 2025).
        assertEquals(listOf("Monday"), comm(2025, 12, 1))
        assertTrue(day(2025, 12, 1).decidedBy!!.startsWith("sarum.kal:"))
    }

    @Test
    fun sarumTableOfConcurrence() {
        fun v(y: Int, m: Int, d: Int) = Liturgy.vespers(LocalDate.of(y, m, d), SARUM)!!
        assertNull(Liturgy.vespers(LocalDate.of(2026, 12, 12), PRAYER_BOOK))
        // A Saturday in Advent (an Inferior Feria, no row) gives way to the Sunday's First Vespers, with no memory.
        v(2026, 12, 12).let { assertTrue(it.ofTomorrow); assertNull(it.memory); assertNull(it.decidedBy) }
        // A Greater Sunday, then S. Lucy (nine lessons): A2/B4, 1. Service of B, memory of A.
        v(2026, 12, 13).let { assertTrue(it.ofTomorrow); assertEquals("Advent iij", it.memory?.short) }
        // S. Lucy, then a feria (no column): all of the feast.
        v(2026, 12, 14).let { assertFalse(it.ofTomorrow); assertEquals(3, it.code) }
        // Easter, then Easter Monday: A4/B5, 2. Candlemas, then S. Blaise (three lessons): A4/B3, 3.
        v(2026, 4, 5).let { assertFalse(it.ofTomorrow); assertEquals("Easter Monday", it.memory?.short) }
        v(2021, 2, 2).let { assertFalse(it.ofTomorrow); assertEquals(3, it.code); assertNull(it.memory) }
        // Low Sunday (a lesser double), then S. Anselm (nine lessons): A5/B4, 2.
        v(2031, 4, 20).let { assertFalse(it.ofTomorrow); assertEquals("S. Anselm", it.memory?.short) }
        // ‡ On Ash Wednesday No. 1: S. Matthias, Feb 24 2039, has First Vespers, with a memory of the Feria.
        v(2039, 2, 23).let { assertTrue(it.ofTomorrow); assertEquals("Ash Wednesday", it.memory?.short); assertEquals(1, it.code) }
        // * On the Feasts of S. Edith and S. Maurice No. 2: S. Edith translated to Monday, Sep 17 2029.
        v(2029, 9, 16).let { assertFalse(it.ofTomorrow); assertEquals("S. Edith", it.memory?.short); assertEquals(2, it.code) }
        // † On Low Sunday No. 3, against a feast of three lessons (no such Monday 2020-2040, so by the Table itself).
        val file = SARUM.kalendar
        fun claim(c: Liturgy.DayClass) = KalendarFile.Claim(null, c, KalendarFile.ClaimKind.FEAST)
        val a = claim(Liturgy.DayClass.LESSER_INFERIOR_DOUBLE)
        val b = claim(Liturgy.DayClass.SIMPLE_III)
        assertEquals(3, file.concurs(LocalDate.of(2026, 4, 12), null, a, b)?.code)
        assertEquals(2, file.concurs(LocalDate.of(2026, 4, 19), null, a, b)?.code)
    }

    @Test
    fun sarumVigilOnSundayIsKeptOnSaturday() {
        fun day(y: Int, m: Int, d: Int) = Liturgy.day(LocalDate.of(y, m, d), SARUM)
        // The Vigil of S. Matthew, Sunday September 20, 2026: kept on the Saturday (also Ember Saturday, the day's fast).
        assertNull(day(2026, 9, 20).fast)
        assertEquals("Vigil of S. Matthew", SARUM.kalendar.fast(LocalDate.of(2026, 9, 19))?.name)
        assertNull(SARUM.kalendar.fast(LocalDate.of(2026, 9, 20)))
        // The Vigil of S. Andrew, Advent Sunday 2026: Saturday November 28, a plain feria, keeps it.
        assertEquals("Vigil of S. Andrew", day(2026, 11, 28).fast?.fullName)
        assertTrue(Liturgy.forFace(LocalDate.of(2026, 11, 28), SARUM).fast)
        assertFalse(Liturgy.forFace(LocalDate.of(2026, 11, 29), SARUM).fast)
        assertFalse(Liturgy.forFace(LocalDate.of(2026, 9, 20), SARUM).fast)
        // The Vigil of S. Thomas, Sunday December 20, 2026: Advent iiij is no fast; the Saturday is Ember Saturday.
        assertFalse(Liturgy.forFace(LocalDate.of(2026, 12, 20), SARUM).fast)
        assertTrue(Liturgy.forFace(LocalDate.of(2026, 12, 19), SARUM).fast)
        // On a weekday, on its own day.
        assertEquals("Vigil of S. Matthew", day(2027, 9, 20).fast?.fullName)
        // Christmas Eve on a Sunday (2028) takes the day from Advent iiij, but its fast is kept on the Saturday, also
        // Ember Saturday. The Vigil of the Epiphany on a Sunday (2031) likewise; its Saturday is the Octave of Childermas.
        fun face(y: Int, m: Int, d: Int) = Liturgy.forFace(LocalDate.of(y, m, d), SARUM)
        face(2028, 12, 24).let { assertEquals("Christmas Eve", it.short); assertFalse(it.fast) }
        assertEquals(listOf("Advent iiij"), day(2028, 12, 24).commemorations.map { it.short })
        assertEquals("The Vigil of Christmas", SARUM.kalendar.fast(LocalDate.of(2028, 12, 23))?.name)
        assertTrue(face(2028, 12, 23).fast)
        face(2031, 1, 5).let { assertEquals("Epiphany Eve", it.short); assertFalse(it.fast) }
        assertEquals("Vigil of the Epiphany", day(2031, 1, 4).fast?.fullName)
        assertTrue(face(2031, 1, 4).fast)
        // On a weekday, the Vigil keeps its own day and fast.
        face(2026, 12, 24).let { assertEquals("Christmas Eve", it.short); assertTrue(it.fast) }
        assertNull(SARUM.kalendar.fast(LocalDate.of(2026, 12, 23)))
    }

    @Test
    fun sarumVigilAndEmberMemories() {
        fun day(y: Int, m: Int, d: Int) = Liturgy.day(LocalDate.of(y, m, d), SARUM)
        fun comm(y: Int, m: Int, d: Int) = day(y, m, d).commemorations.map { it.fullName }
        // A Vigil on a feast: the feast, with a memory of the Vigil (the Octave of the Holy Name, Aug 14 2026).
        assertEquals("Oct. Holy Name", day(2026, 8, 14).observance?.short)
        assertTrue("Vigil of the Assumption" in comm(2026, 8, 14))
        // A Vigil and an Ember Day: the Ember Day, with a memory of the Vigil (S. Matthew's, Ember Friday Sep 20 2030).
        assertEquals("Ember Friday", day(2030, 9, 20).observance?.short)
        assertTrue("Vigil of S. Matthew" in comm(2030, 9, 20))
        // A Vigil on a Sunday: only its fast goes to the Saturday; the memory stays with the Sunday (S. Thomas, 2026).
        assertEquals("Ember Saturday", day(2026, 12, 19).observance?.short)
        assertTrue(comm(2026, 12, 19).none { it.startsWith("Vigil") })
        assertEquals("Advent iiij", day(2026, 12, 20).observance?.short)
        assertEquals(listOf("Vigil of S. Thomas"), comm(2026, 12, 20))
        assertNull(day(2026, 12, 20).fast)
        // An Ember Day under a feast: the feast, with a memory of the Ember Day, and the fast kept (S. Edith, 2026).
        assertTrue("Ember Wednesday in September" in comm(2026, 9, 16))
        assertEquals("Ember Wednesday", day(2026, 9, 16).fast?.short)
        // A Vigil on a plain weekday is only the day's fast (S. Matthew, Monday Sep 20 2027).
        assertTrue(comm(2027, 9, 20).none { it.startsWith("Vigil") })
        assertEquals("Vigil of S. Matthew", day(2027, 9, 20).fast?.fullName)
        // Memories are for the tile, never the face.
        assertEquals("S. Edith", Liturgy.forFace(LocalDate.of(2026, 9, 16), SARUM).short)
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
            val matthias = if (rite == SARUM) "S. Matthias" else "St Matthias"
            assertEquals(matthias, short(rite, 2028, 2, 25))
            assertNull(short(rite, 2028, 2, 24))
            assertEquals(matthias, short(rite, 2027, 2, 24))
        }
    }

    @Test
    fun bothRitesShareTheTemporaleNames() {
        // 2026: Epiphany is a Tuesday, so Jan 11 is the First Sunday after the Epiphany in both rites.
        // In Sarum, a Sunday within the octave keeps the octave, with a memory of the Sunday.
        Liturgy.day(LocalDate.of(2026, 1, 11), SARUM).let {
            assertEquals("Sunday in the Octave of the Epiphany", it.observance?.fullName)
            assertEquals(listOf("Epiphany i"), it.commemorations.map { c -> c.short })
        }
        for (rite in Liturgy.Rite.entries) {
            assertEquals("The First Sunday after the Epiphany", Liturgy.temporale(LocalDate.of(2026, 1, 11), rite).fullName)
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

    // --- The kalendar files ----------------------------------------------------------------------

    @Test
    fun kalendarFilesAreWellFormed() {
        for (rite in Liturgy.Rite.entries) {
            val file = rite.kalendar
            assertTrue(file.feasts.size > 90)
            assertTrue(file.temporale(2026, true).size > 85) // the Sundays, and the named weekdays
            for (year in 2020..2040) {
                // The Prayer Book has one feast a day; Sarum's Kalendar often more (the rest are commemorated).
                if (rite == PRAYER_BOOK) {
                    val shared = file.feasts.groupBy { it.date.on(year) }.filter { it.value.size > 1 }.keys
                    assertEquals("$year: two feasts on one day", emptySet<LocalDate>(), shared)
                }
                assertTrue(file.feasts.all { it.date.on(year).year == year })
            }
            // Every day named in [precedence] is a day of the temporale.
            val shorts = mutableSetOf<String>()
            var d = LocalDate.of(2020, 1, 1)
            while (d.year <= 2040) {
                Liturgy.temporale(d, rite).let { shorts += it.short }
                d = d.plusDays(1)
            }
            assertEquals(emptySet<String>(), file.dayNames - shorts)
        }
        // Sarum's saints are ranked in Sarum's words.
        val sarumRanks = listOf("principal-double", "greater-double", "lesser-double", "inferior-double", "ix-lessons",
            "iii-lessons", "memorial", "ruled-octave-day", "octave-day").map { KalendarFile.RANKS.getValue(it) }
        assertTrue(SARUM.kalendar.feasts.all { it.rank in sarumRanks })
        // The Feast of Relics (July 12, 2026) takes its Sunday from the fixed feast.
        assertEquals("Relic Sunday", SARUM.kalendar.feast(LocalDate.of(2026, 7, 12))?.short)
        // Palmer's Kalendar: a feast with its memorials, three lessons with Rulers, the Vigils, the notes.
        val sarum = SARUM.kalendar
        assertEquals("S. Edith", sarum.feast(LocalDate.of(2026, 9, 16))?.short)
        assertEquals(listOf("S. Ninian"), sarum.memories(LocalDate.of(2026, 9, 16)).map { it.short })
        assertTrue(Liturgy.day(LocalDate.of(2026, 9, 16), SARUM).commemorations.any { it.short == "S. Ninian" })
        assertTrue(sarum.feasts.single { it.short == "S. Dunstan" }.rulers)
        assertFalse(sarum.feasts.single { it.short == "S. Pancras" }.rulers)
        assertEquals("Vigil of S. Andrew", sarum.fast(LocalDate.of(2027, 11, 29))?.name)
        assertEquals("Vigil of S. Andrew", sarum.fast(LocalDate.of(2026, 11, 28))?.name) // Nov 29 is Advent Sunday
        assertEquals("Vigil of S. Matthias", sarum.fast(LocalDate.of(2028, 2, 23))?.name) // vij Kal Mar, leap year too
        assertEquals(listOf("Keys of LXX"), sarum.notes(LocalDate.of(2027, 1, 7)))
        assertNull(sarum.feast(LocalDate.of(2027, 1, 7))) // a note is never the day kept
    }

    @Test
    fun sarumDayClasses() {
        val sarum = SARUM.kalendar
        fun c(y: Int, m: Int, d: Int) = sarum.seasonClass(LocalDate.of(y, m, d))
        // 2026: Easter April 5, Advent Sunday November 29.
        assertEquals(Liturgy.DayClass.GREATER_SUNDAY, c(2026, 2, 1)) // Septuagesima
        assertEquals(Liturgy.DayClass.GREATER_SUNDAY, c(2026, 3, 15)) // Lent iiij
        assertEquals(Liturgy.DayClass.PRINCIPAL_SUNDAY, c(2026, 3, 22)) // Passion Sunday
        assertEquals(Liturgy.DayClass.LESSER_SUNDAY, c(2026, 1, 18)) // (a) the first Sunday after the Octave of the Epiphany
        assertEquals(KalendarFile.History("Domine ne in ira", "the Pauline Epistles"), sarum.history(LocalDate.of(2026, 1, 18)))
        assertEquals(Liturgy.DayClass.INFERIOR_SUNDAY, c(2026, 1, 11)) // within the octave: occupied
        assertEquals(Liturgy.DayClass.LESSER_SUNDAY, c(2026, 1, 25)) // (b) the last Sunday before Septuagesima
        assertEquals(Liturgy.DayClass.LESSER_SUNDAY, c(2026, 5, 10)) // (c) Rogation Sunday
        // (d) Trinity i (June 7) is within the octave of Corpus Christi, kept without Rulers: Deus omnium is begun on it.
        assertEquals(Liturgy.DayClass.LESSER_SUNDAY, c(2026, 6, 7))
        assertEquals(KalendarFile.History("Deus omnium", "Kings"), sarum.history(LocalDate.of(2026, 6, 7)))
        assertEquals(Liturgy.DayClass.INFERIOR_SUNDAY, c(2026, 6, 14))
        // The Sunday after July 27, 2026 is August 2: In principio.
        assertEquals(Liturgy.DayClass.LESSER_SUNDAY, c(2026, 8, 2))
        assertEquals("In principio", sarum.history(LocalDate.of(2026, 8, 2))?.name)
        assertEquals(KalendarFile.History("Aspiciens a longe", "Isaiah"), sarum.history(LocalDate.of(2026, 11, 29)))
        assertNull(sarum.history(LocalDate.of(2026, 6, 14)))
        // 2016: Rogation Sunday is May 1, SS. Philip and James, so the history is begun on Easter iiij.
        assertEquals(Liturgy.DayClass.INFERIOR_SUNDAY, c(2016, 5, 1))
        assertEquals(Liturgy.DayClass.LESSER_SUNDAY, c(2016, 4, 24))
        assertNull(c(2026, 12, 24)) // Christmas Eve, a Vigil
        assertEquals(Liturgy.DayClass.LESSER_SUNDAY, c(2026, 11, 22)) // the Sunday next before Advent
        assertEquals(Liturgy.DayClass.PRINCIPAL_SUNDAY, c(2026, 11, 29)) // Advent Sunday
        assertEquals(Liturgy.DayClass.GREATER_SUNDAY, c(2026, 12, 6))
        assertEquals(Liturgy.DayClass.PRINCIPAL_FERIA, c(2026, 2, 18)) // Ash Wednesday
        assertEquals(Liturgy.DayClass.LESSER_FERIA, c(2026, 2, 19))
        assertEquals(Liturgy.DayClass.GREATER_FERIA, c(2026, 3, 23)) // Monday after Passion Sunday
        assertEquals(Liturgy.DayClass.PRINCIPAL_FERIA, c(2026, 4, 2)) // Maundy Thursday
        assertEquals(Liturgy.DayClass.LESSER_FERIA, c(2026, 5, 11)) // Rogation Monday
        assertNull(c(2026, 5, 12)) // Rogation Tuesday is not listed
        assertEquals(Liturgy.DayClass.LESSER_FERIA, c(2026, 5, 13)) // the Vigil of the Ascension
        assertEquals(Liturgy.DayClass.INFERIOR_FERIA, c(2026, 12, 9))
        assertEquals(Liturgy.DayClass.LESSER_FERIA, c(2026, 12, 14)) // Ember week in Advent: Monday ...
        assertEquals(Liturgy.DayClass.LESSER_FERIA, c(2026, 12, 19)) // ... to Saturday
        assertEquals(Liturgy.DayClass.INFERIOR_FERIA, c(2026, 12, 21))
        assertNull(c(2026, 10, 14)) // an ordinary weekday
        // Octaves.
        fun o(y: Int, m: Int, d: Int) = sarum.octaveDays(LocalDate.of(y, m, d))
        fun KalendarFile.OctaveDay.plain() = KalendarFile.OctaveDay(of, day, ruled)
        assertEquals(listOf(KalendarFile.OctaveDay("the Assumption", 4, true, "Assumption BVM")), o(2026, 8, 18))
        assertEquals(Liturgy.DayClass.RULED_OCTAVE_DAY, o(2026, 8, 22).single().dayClass)
        assertEquals(Liturgy.DayClass.DAY_IN_OCTAVE, o(2026, 12, 3).single().dayClass) // S. Andrew's: Rulers on the day only
        assertEquals(Liturgy.DayClass.RULED_OCTAVE_DAY, o(2026, 12, 7).single().dayClass)
        // July 1: the Octave Day of S. John Baptist (no Rulers), and the third day of SS. Peter and Paul's.
        assertEquals(listOf(KalendarFile.OctaveDay("S. John Baptist", 8, false), KalendarFile.OctaveDay("SS. Peter and Paul", 3, false)),
            o(2026, 7, 1).map { it.plain() })
        assertEquals(Liturgy.DayClass.DAY_IN_RULED_OCTAVE, o(2027, 1, 9).single().dayClass) // the Epiphany
        assertEquals(Liturgy.DayClass.DAY_IN_OCTAVE, o(2026, 6, 7).single().dayClass) // Corpus Christi, without Rulers
        // December 30: within the octaves of S. Stephen, S. John, Childermas and S. Thomas; Christmas's isn't counted.
        assertEquals(listOf("S. Stephen", "S. John Evang.", "Childermas", "S. Thomas"), o(2026, 12, 30).map { it.of })
        assertTrue(o(2026, 12, 30).none { it.ruled })
        assertTrue(o(2026, 10, 14).isEmpty())
        // Feasts by rank.
        fun f(short: String) = Liturgy.feastClass(sarum.feastsIn(2026).values.flatten().first { it.short == short })
        assertEquals(Liturgy.DayClass.SIMPLE_IX_OR_RULED_III, f("S. Dunstan")) // three lessons with Rulers
        assertEquals(Liturgy.DayClass.SIMPLE_III, f("S. Pancras"))
        assertEquals(Liturgy.DayClass.SIMPLE_IX_OR_RULED_III, f("S. Wulfstan"))
        assertEquals(Liturgy.DayClass.RULED_OCTAVE_DAY, f("Oct. Epiphany"))
        assertEquals(Liturgy.DayClass.PRINCIPAL_GREATER_DOUBLE, f("Candlemas"))
        assertNull(f("S. Hilary")) // a memorial
    }

    /**
     * Writes Sarum's classes for 2026-2027 to build/liturgy/classes-sarum.txt: each day's temporale, its Sunday or feria
     * class, the octaves it falls in, and its feasts with their classes in the Table of Occurrence.
     */
    @Test
    fun dumpClasses() {
        val sarum = SARUM.kalendar
        val out = StringBuilder()
        var d = LocalDate.of(2026, 1, 1)
        while (d.year <= 2027) {
            val t = Liturgy.temporale(d, SARUM)
            out.append(d).append(' ').append(d.dayOfWeek.name.take(3)).append("  ").append(t.short)
            sarum.temporale(d.year, true)[d]?.rank?.let { r ->
                Liturgy.feastClass(Liturgy.Observance("", "", r, Liturgy.Kind.TEMPORAL))?.let { out.append(" [").append(it).append(']') }
            }
            sarum.seasonClass(d)?.let { out.append("  ").append(it) }
            sarum.history(d)?.let { h -> out.append("  history: ").append(h.name).append(h.book?.let { " ($it)" }.orEmpty()) }
            sarum.octaveDays(d).forEach { out.append("  8ve ").append(it.of).append(" day ").append(it.day).append(' ').append(it.dayClass) }
            sarum.feastsIn(d.year)[d].orEmpty().forEach { o ->
                out.append("  | ").append(o.short).append(' ').append(Liturgy.feastClass(o) ?: "memorial")
            }
            out.append('\n')
            d = d.plusDays(1)
        }
        java.io.File("build/liturgy").mkdirs()
        java.io.File("build/liturgy/classes-sarum.txt").writeText(out.toString())
    }

    /**
     * Writes Sarum's Vespers for 2020-2040 to build/liturgy/vespers-sarum.txt: each day kept and its class, then whose
     * Vespers it is in the evening (the Table's code, the memory, and the line that decided it).
     */
    @Test
    fun dumpVespers() {
        val out = StringBuilder()
        var d = LocalDate.of(2020, 1, 1)
        while (d.year <= 2040) {
            val day = Liturgy.day(d, SARUM)
            val v = Liturgy.vespers(d, SARUM)!!
            out.append(d).append(' ').append(d.dayOfWeek.name.take(3)).append("  ")
                .append(day.observance?.short ?: Liturgy.temporale(d, SARUM).short).append(" [").append(day.dayClass ?: "-").append(']')
                .append("  Vespers: ").append(if (v.ofTomorrow) "of tomorrow" else "of the day").append(" (").append(v.code).append(')')
            v.memory?.let { out.append(" +mem ").append(it.short) }
            v.decidedBy?.let { out.append("  @ ").append(it) }
            out.append('\n')
            d = d.plusDays(1)
        }
        java.io.File("build/liturgy").mkdirs()
        java.io.File("build/liturgy/vespers-sarum.txt").writeText(out.toString())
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
        assertEquals("test.kal:2: unknown attribute 'colour' (fullName, week, weekdays, ref, before, octave, octave-rulers, anticipate, over-sunday)",
            error("[temporale]\nEaster | principal | Easter Day | Easter Day | colour=red"))
        assertEquals("test.kal:4: a displaced feast is moved, commemorated or omitted",
            error("[sanctorale]\nJan 25 | greater | St Paul | Conversion\n[precedence]\n* | displaced | feast"))
        assertEquals("test.kal:4: no rank 'scarlet'",
            error("[sanctorale]\nJan 25 | greater | St Paul | Conversion\n[precedence]\n* | scarlet or higher | feast"))
        assertEquals("test.kal:2: unknown attribute 'colour=red' (fullName=..., rulers, octave, octave-rulers=...)",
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
        // Every Friday, with a feast too, except from Christmas Eve to Jan 4.
        assertEquals("St Clement Alex.", Liturgy.day(LocalDate.of(2026, 12, 4), PRAYER_BOOK).observance?.short)
        assertEquals("Friday", fast(2026, 12, 4))
        assertNull(fast(2026, 12, 25))
        assertNull(fast(2027, 1, 1))
        assertEquals("Friday", fast(2027, 1, 8))
        // A span over New Year, and except.
        val w = KalendarFile.whens("Fri except Dec 25..Jan 6").single()
        val days = w.days(2026).map { it.first }
        assertTrue(LocalDate.of(2026, 1, 9) in days && LocalDate.of(2026, 1, 2) !in days && LocalDate.of(2026, 12, 25) !in days)
        // Sarum has its Fridays too.
        assertEquals("Friday", Liturgy.day(LocalDate.of(2026, 12, 4), SARUM).fast?.short)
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
        // Sarum shows the day kept: S. Edith (nine lessons) on Ember Wednesday 2026, with the fast; a plain weekday,
        // the temporale; a day within an octave by its name.
        face(SARUM, 2026, 9, 16).let { assertEquals("S. Edith", it.short); assertTrue(it.fast); assertEquals(Liturgy.Degree.OBSERVANCE, it.degree) }
        assertEquals(Liturgy.temporale(LocalDate.of(2026, 12, 10), SARUM), face(SARUM, 2026, 12, 10))
        assertEquals("Sunday in the 8ve of the Epiphany", face(SARUM, 2026, 1, 11).name)
        // Too long with the weekday in full, it is shortened; the full name keeps it.
        face(SARUM, 2026, 7, 3).let {
            assertEquals("Fri. in the 8ve of SS. Peter and Paul", it.name)
            assertEquals("Friday in the Octave of SS. Peter and Paul", it.fullName)
        }
        // Sarum's evening, by the Table of Concurrence: Saturday gives way to the Sunday, the Sunday to S. Lucy
        // (2026); the Vigil of the Epiphany to the feast, its fast over; S. Lucy keeps her own.
        fun evening(y: Int, m: Int, d: Int) = Liturgy.forFace(LocalDate.of(y, m, d), SARUM, evening = true)
        assertEquals("The Third Sunday in Advent", evening(2026, 12, 12).name)
        assertEquals("S. Lucy", evening(2026, 12, 13).short)
        assertEquals("S. Lucy", evening(2026, 12, 14).short)
        assertTrue(face(SARUM, 2026, 1, 5).fast)
        evening(2026, 1, 5).let { assertEquals("Epiphany", it.short); assertFalse(it.fast); assertEquals(Liturgy.Degree.PRINCIPAL, it.degree) }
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
            for (rite in Liturgy.Rite.entries) {
                val f = Liturgy.forFace(d, rite)
                if (f.name.length > Liturgy.NAME_MAX) tooLong += "'${f.name}'"
            }
            d = d.plusDays(1)
        }
        assertEquals(emptySet<String>(), tooLong)
    }

    /** Writes what the top of the face shows, each rite, 2026-2027, to build/liturgy/face-<rite>.txt. */
    @Test
    fun dumpFace() {
        for (rite in Liturgy.Rite.entries) {
            val out = StringBuilder()
            var d = LocalDate.of(2026, 1, 1)
            while (d.year <= 2027) {
                fun show(f: Liturgy.TemporalDay) = (if (f.fast) "${Liturgy.FAST}  " else "") + f.name +
                    (if (f.degree == Liturgy.Degree.PRINCIPAL) "  (red)" else "")
                val morning = Liturgy.forFace(d, rite)
                val evening = Liturgy.forFace(d, rite, evening = true)
                out.append(d).append(' ').append(d.dayOfWeek.name.take(3)).append("  ").append(show(morning))
                    .append(if (evening != morning.copy(fast = false)) "   / Evensong: ${show(evening)}" else "")
                    .append('\n')
                d = d.plusDays(1)
            }
            java.io.File("build/liturgy").mkdirs()
            java.io.File("build/liturgy/face-${rite.name.lowercase()}.txt").writeText(out.toString())
        }
    }

    @Test
    fun evensong() {
        fun morning(y: Int, m: Int, d: Int) = Liturgy.forFace(LocalDate.of(y, m, d), PRAYER_BOOK)
        fun evening(y: Int, m: Int, d: Int) = Liturgy.forFace(LocalDate.of(y, m, d), PRAYER_BOOK, evening = true)
        // Ember Wednesday and O Sapientia, 2026: the fast until Evensong; O Sapientia is only a note, never the day.
        morning(2026, 12, 16).let { assertEquals("Ember Wednesday in Advent", it.name); assertTrue(it.fast) }
        evening(2026, 12, 16).let { assertEquals("Ember Wednesday in Advent", it.name); assertFalse(it.fast) }
        assertEquals(listOf("O Sapientia"), PRAYER_BOOK.kalendar.notes(LocalDate.of(2026, 12, 16)))
        assertEquals(listOf("Lammas Day"), PRAYER_BOOK.kalendar.notes(LocalDate.of(2027, 8, 1)))
        // Friday abstinence, both rites: not in Easter week (Apr 2, 2027) but the Friday after (Apr 9); not Dec 24..Jan 4
        // (Fri Jan 2, 2026), but the Eve of the Epiphany on a Friday (Jan 5, 2029).
        for (rite in Liturgy.Rite.entries) {
            fun fast(y: Int, m: Int, d: Int) = Liturgy.forFace(LocalDate.of(y, m, d), rite).fast
            assertFalse("$rite", fast(2027, 4, 2))
            assertTrue("$rite", fast(2027, 4, 9))
            assertFalse("$rite", fast(2026, 1, 2))
            assertTrue("$rite", fast(2029, 1, 5))
        }
        // The Prayer Book spares the Epiphany on a Friday (2034) and the Friday after Ascension Day (May 7, 2027);
        // Sarum doesn't.
        assertFalse(Liturgy.forFace(LocalDate.of(2034, 1, 6), PRAYER_BOOK).fast)
        assertFalse(Liturgy.forFace(LocalDate.of(2027, 5, 7), PRAYER_BOOK).fast)
        assertTrue(Liturgy.forFace(LocalDate.of(2034, 1, 6), SARUM).fast)
        assertTrue(Liturgy.forFace(LocalDate.of(2027, 5, 7), SARUM).fast)
        // Christmas Eve and Whitsun Eve are fasts (Whitsun Eve, May 15 2027).
        assertTrue(Liturgy.forFace(LocalDate.of(2026, 12, 24), PRAYER_BOOK).fast)
        assertTrue(Liturgy.forFace(LocalDate.of(2027, 5, 15), PRAYER_BOOK).fast)
        // Ash Wednesday and Good Friday are greater fasts, not drawn in red.
        assertEquals(Liturgy.Degree.OBSERVANCE, Liturgy.forFace(LocalDate.of(2027, 2, 10), PRAYER_BOOK).degree)
        assertEquals(Liturgy.Degree.OBSERVANCE, Liturgy.forFace(LocalDate.of(2027, 3, 26), PRAYER_BOOK).degree)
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
