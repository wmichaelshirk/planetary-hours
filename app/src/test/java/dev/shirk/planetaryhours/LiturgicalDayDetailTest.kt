package dev.shirk.planetaryhours

import dev.shirk.planetaryhours.Liturgy.Rite.PRAYER_BOOK
import dev.shirk.planetaryhours.Liturgy.Rite.SARUM
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class LiturgicalDayDetailTest {

    private fun discipline(y: Int, m: Int, d: Int) =
        SARUM.kalendar.discipline(LocalDate.of(y, m, d))?.let { "${it.kind.word}: ${it.name}" }

    @Test
    fun sarumDiscipline() {
        // S. Martin's Fast: abstinence daily, fasting Mon/Wed/Fri; a Vigil on a Sunday fasted on the Saturday.
        assertEquals(null, discipline(2026, 11, 11))
        assertEquals("abstinence: S. Martin’s Fast", discipline(2026, 11, 12)) // Thu
        assertEquals("fast: S. Martin’s Fast", discipline(2026, 11, 13)) // Fri
        assertEquals("fast: Vigil of S. Andrew", discipline(2026, 11, 28)) // Sat, the Vigil being Sun
        assertEquals("abstinence: S. Martin’s Fast", discipline(2026, 11, 29)) // Sun
        assertEquals("fast: Ember Day in Advent", discipline(2026, 12, 16))
        assertEquals("fast: The Vigil of Christmas", discipline(2026, 12, 24))
        assertEquals(null, discipline(2026, 12, 25)) // Christmas Day, a Friday
        assertEquals(null, discipline(2027, 1, 1)) // Friday in Christmastide
        // Lent 2027 (Ash Wednesday Feb 10, Easter Mar 28): fasting Mon-Sat, abstinence on Sundays.
        assertEquals("fast: Lent, from flesh and lacticinia", discipline(2027, 2, 10))
        assertEquals("abstinence: A Sunday in Lent, from flesh and lacticinia", discipline(2027, 2, 14))
        assertEquals("fast: Ember Day in Lent", discipline(2027, 2, 19))
        assertEquals(null, discipline(2027, 4, 2)) // Friday in Easter week
        assertEquals("abstinence: Friday", discipline(2027, 4, 9))
        assertEquals("abstinence: S. Mark’s Day", discipline(2027, 4, 25)) // a Sunday
        assertEquals("abstinence: Rogation Day", discipline(2027, 5, 3))
        assertEquals("fast: Whitsun Eve", discipline(2027, 5, 15))
        // The Prayer Book has no [discipline].
        assertEquals(false, PRAYER_BOOK.kalendar.hasDiscipline)
    }

    /** Writes Sarum's discipline for 2027 to build/liturgy/discipline-sarum.txt, one line per day that has one. */
    @Test
    fun dumpDiscipline() {
        val out = StringBuilder()
        var d = LocalDate.of(2027, 1, 1)
        while (d.year == 2027) {
            SARUM.kalendar.discipline(d)?.let {
                out.append(d).append(' ').append(d.dayOfWeek.name.take(3)).append("  ").append(it.kind.word)
                    .append(": ").append(it.name).append('\n')
            }
            d = d.plusDays(1)
        }
        java.io.File("build/liturgy").mkdirs()
        java.io.File("build/liturgy/discipline-sarum.txt").writeText(out.toString())
    }

    /**
     * Writes what the liturgical day screen shows, Advent 2026 to the Epiphany 2027, for each rite, to
     * build/liturgy/detail-<rite>.txt.
     */
    @Test
    fun dumpDetail() {
        for (rite in listOf(SARUM, PRAYER_BOOK)) {
            val out = StringBuilder()
            var d = LocalDate.of(2026, 11, 28)
            while (d <= LocalDate.of(2027, 1, 14)) {
                val detail = LiturgicalDayDetail.of(d, rite)
                out.append(d).append(' ').append(d.dayOfWeek.name.take(3)).append('\n')
                fun office(label: String, o: LiturgicalDayDetail.Office) {
                    out.append("  ").append(label).append(if (o.ofTomorrow) " (of tomorrow)" else "").append(": ")
                        .append(o.name).append(" [").append(o.rank).append(']').append(if (o.red) " RED" else "").append('\n')
                    o.discipline?.let { out.append("    ").append(it).append('\n') }
                    o.commemorated.forEach { out.append("    Mem. ").append(it).append('\n') }
                    o.notes.forEach { out.append("    Note: ").append(it).append('\n') }
                }
                office("Morning", detail.morning)
                office("Evening", detail.evening)
                d = d.plusDays(1)
            }
            java.io.File("build/liturgy").mkdirs()
            java.io.File("build/liturgy/detail-${rite.name.lowercase()}.txt").writeText(out.toString())
        }
    }
}
