package dev.shirk.planetaryhours

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.MonthDay
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/**
 * The liturgical day: which Sunday, feast or observance a date keeps, in the Use of Sarum or the
 * English Prayer Book (1662 as extended by the 1928 Proposed Book). Dates are Gregorian, and Easter
 * comes from the same epact tables as the Kalendar's luna ([MedievalCalendar.easter]).
 *
 * A day is the meeting of two cycles. The **temporale** is reckoned from Easter and Advent Sunday
 * (Sundays, the movable feasts, Holy Week, Rogation and Ember days); the **sanctorale** is the fixed
 * table of saints' days ([SarumKalendar], [PrayerBookKalendar]). Both rites share one temporale, the
 * `[temporale]` of `liturgy/prayer-book-1928.kal`, named as in the 1928 Prayer Book: the Sundays run
 * "after the Epiphany" and "after Easter" from the first Sunday following (not Sarum's "after the
 * Octave"), and the Ember, Rogation and fast days are the same. Only which feasts a day admits differs
 * by rite (and Corpus Christi is a principal feast in Sarum, a lesser one in the Prayer Book).
 * Christmas Day, St Stephen, St John, the Innocents, the Circumcision and the Epiphany are fixed but
 * belong to the temporale: each takes its whole day, and a Sunday falling on one is not kept.
 * A feast a day doesn't admit is transferred to the next free weekday if its rank is high enough
 * ([Rank.transferable]: Sarum feasts of nine lessons and above, Prayer Book greater feasts);
 * otherwise it is only commemorated (Sarum) or left out (Prayer Book).
 *
 * **Sarum**, after the General Rubrics in Pearson's *Sarum Missal in English* (1868), still in code
 * ([sarumRubric]) until Sarum has a kalendar file of its own:
 * - No feast at all on Advent Sunday, Christmas Eve, the Epiphany octave, Septuagesima, Ash
 *   Wednesday, the Sundays in Lent, Passion and Palm Sundays, Maundy Thursday to Low Sunday,
 *   Ascension Day, Whitsun Eve to Trinity Sunday and Corpus Christi.
 * - Greater Sundays (Advent ii-iv, Sexagesima, Quinquagesima) admit only principal and greater
 *   doubles; Lesser Sundays (Easter v, the Sunday after Ascension, Christmastide) any double;
 *   Inferior Sundays (after the Epiphany octave, Easter ii-iv, after Trinity) any feast of three
 *   lessons or more.
 * - Weekdays in Lent have no three-lesson feasts; from Passion Sunday to Wednesday in Holy Week
 *   only doubles are kept. Nothing is transferred into the Ascension octave.
 *
 * **Prayer Book**: the Kalendar and Table V of the 1928 book ("When two Holy-days fall upon the same
 * day") are data, in `liturgy/prayer-book-1928.kal` ([PrayerBookKalendar]): greater feasts are moved
 * when impeded, lesser feasts left out, and a fast is kept with any feast.
 *
 * This is a simplified form of the Sarum *Pica*, not the whole of it: concurrence (first and
 * second vespers) and the finer distinctions between doubles of equal rank are not modelled.
 */
object Liturgy {

    enum class Rite { SARUM, PRAYER_BOOK }

    /**
     * Rank of a day. Sarum's feasts first, then the kalendar file's ([KalendarFile.RANKS]): within the
     * temporale the higher weight wins a date.
     */
    enum class Rank(val weight: Int) {
        PRINCIPAL_DOUBLE(70), GREATER_DOUBLE(60), LESSER_DOUBLE(50), INFERIOR_DOUBLE(40),
        SIMPLE_IX(30), SIMPLE_III(20), COMMEMORATION(10),
        PRINCIPAL_FEAST(80), GREATER_FEAST(60), SUNDAY(50), GREATER_FAST(45), LESSER_FEAST(20), FAST(15),
        RUBRIC(10), FERIA(5);

        /** Moved to another day when impeded, rather than only commemorated. */
        val transferable: Boolean get() = weight >= SIMPLE_IX.weight
    }

    enum class Kind { TEMPORAL, SANCTORAL }

    /**
     * A named day. [name] is the full English name; [short] is the form for the watch face's
     * curved Kalendar line (at most [SHORT_MAX] characters). [origin] is a fixed feast's own date; [face] a
     * feast's phrase for the top of the watch face, if not [short].
     */
    data class Observance(
        val name: String,
        val short: String,
        val rank: Rank?,
        val kind: Kind,
        val origin: MonthDay? = null,
        val face: String? = null,
    )

    /**
     * What [date] keeps: [observance] (null on a plain feria) plus anything commemorated, and the [fast]
     * kept beside it: an Ember day on a saint's day, or in the Prayer Book a day of abstinence from the
     * Table of Fasts (a weekday in Lent, a Friday). Null when the day kept is itself the fast. [decidedBy] traces a clash of feast and day to the
     * line of the kalendar file that settled it ("prayer-book-1928.kal:212"); null for Sarum, still in code.
     */
    data class LiturgicalDay(
        val date: LocalDate,
        val observance: Observance?,
        val commemorations: List<Observance> = emptyList(),
        val fast: Observance? = null,
        val decidedBy: String? = null,
    )

    /** Longest [Observance.short] that fits the Kalendar arc on the watch face. */
    const val SHORT_MAX = 16

    fun day(date: LocalDate, rite: Rite, finalJ: Boolean = true): LiturgicalDay =
        year(date.year, rite, finalJ).getValue(date)

    /** Advent Sunday: the Sunday nearest St Andrew (Nov 30), i.e. the first Sunday on or after Nov 27. */
    fun adventSunday(year: Int): LocalDate =
        LocalDate.of(year, 11, 27).with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))

    /** How a day of the temporale ranks, lowest first. The watch face draws [PRINCIPAL] in red. */
    enum class Degree { FERIA, OBSERVANCE, SUNDAY, PRINCIPAL }

    /**
     * A day of the temporale alone. [short] is the Kalendar's form ("Advent ij", "Ember Friday", "Monday");
     * [face] is the phrase for the top of the watch face ("Monday after Advent ij"), which the face draws
     * as two [halves] either side of the XII. On a [fast] day the face also shows the word [FAST], on its own
     * at the far end of the left arc.
     */
    data class TemporalDay(
        val name: String, val short: String, val face: String, val degree: Degree, val fast: Boolean = false,
    ) {
        val halves: Pair<String, String> get() = halve(face)
    }

    /** The word the watch face writes before a fast day's left half. */
    const val FAST = "fast"

    /**
     * Splits [phrase] at its middlemost space ("Monday after | Advent ij"), ties to the longer left half,
     * skipping any space that would leave a half longer than [SHORT_MAX]. A single word goes whole on the left.
     */
    fun halve(phrase: String): Pair<String, String> {
        val spaces = phrase.indices.filter { phrase[it] == ' ' }
        val fitting = spaces.filter { it <= SHORT_MAX && phrase.length - it - 1 <= SHORT_MAX }
        val mid = phrase.length / 2.0
        val at = fitting.ifEmpty { spaces }
            .minWithOrNull(compareBy<Int> { kotlin.math.abs(it - mid) }.thenByDescending { it })
            ?: return phrase to ""
        return phrase.substring(0, at) to phrase.substring(at + 1)
    }

    private fun fits(phrase: String) = halve(phrase).let { (a, b) -> a.length <= SHORT_MAX && b.length <= SHORT_MAX }

    /**
     * The temporale alone for [date], ignoring the sanctorale. Every day has a name: its own line of the
     * `[temporale]`, else a line of `[weekdays]` ("Monday in the Octave of the Epiphany", "Monday in
     * Christmas ij"), else after the Sunday (or Ash Wednesday) before it: "Monday after the Second Sunday
     * in Advent", on the face "Monday after Advent ij".
     */
    fun temporale(date: LocalDate, rite: Rite, finalJ: Boolean = true): TemporalDay {
        val file = PrayerBookKalendar.file
        fun entry(d: LocalDate) = file.temporale(d.year, finalJ)[d]
        entry(date)?.let { t ->
            // Corpus Christi: a principal feast in Sarum (until Sarum has its own kalendar file).
            val principal = t.rank == Rank.PRINCIPAL_FEAST || t.rank == Rank.GREATER_FEAST ||
                (rite == Rite.SARUM && t.short == "Corpus Christi")
            val degree = when {
                principal -> Degree.PRINCIPAL
                date.dayOfWeek == DayOfWeek.SUNDAY -> Degree.SUNDAY
                else -> Degree.OBSERVANCE
            }
            var face = t.face ?: t.short
            if ("{week}" in face) {
                val week = entry(date.with(TemporalAdjusters.previous(DayOfWeek.SUNDAY)))?.week.orEmpty()
                face = face.replace("{week}", week)
            }
            if (!fits(face) && face.startsWith("The ")) face = face.removePrefix("The ")
            return TemporalDay(t.name, t.short, face, degree)
        }
        file.weekday(date, finalJ)?.let { return TemporalDay(it.name, it.short, it.face, Degree.FERIA) }
        val wd = WEEKDAYS[date.dayOfWeek.value % 7]
        for (back in 1L..7L) {
            val anchor = entry(date.minusDays(back))?.takeIf { it.headsWeek } ?: continue
            return TemporalDay("$wd after ${anchor.ref}", wd, "$wd ${anchor.weekdays}", Degree.FERIA)
        }
        error("No Sunday in the week before $date")
    }

    /**
     * The day as the top of the watch face shows it. In the Prayer Book, the day actually kept: a saint's
     * day that wins its date (or one moved to it) by its `face`, else its short ("St Andrew"), red if it is a
     * greater feast; otherwise the temporale, as [temporale]. A day of fasting or abstinence, whether the fast
     * is the day itself (Ember Friday) or kept beside it (a Friday, St Clement on a Friday), is marked [TemporalDay.fast].
     * Sarum (for now) shows the temporale alone.
     */
    fun forFace(date: LocalDate, rite: Rite, finalJ: Boolean = true): TemporalDay {
        val t = temporale(date, rite, finalJ)
        if (rite != Rite.PRAYER_BOOK) return t
        val day = day(date, rite, finalJ)
        val fast = day.fast != null || day.observance?.rank == Rank.FAST || day.observance?.rank == Rank.GREATER_FAST
        val o = day.observance?.takeIf { it.kind == Kind.SANCTORAL } ?: return t.copy(fast = fast)
        val degree = if (o.rank == Rank.GREATER_FEAST || o.rank == Rank.PRINCIPAL_FEAST) Degree.PRINCIPAL else Degree.OBSERVANCE
        return TemporalDay(o.name, o.short, o.face ?: o.short, degree, fast)
    }

    // --- Resolution -----------------------------------------------------------------------------

    private data class Key(val year: Int, val rite: Rite, val finalJ: Boolean)

    private val cache = object : LinkedHashMap<Key, Map<LocalDate, LiturgicalDay>>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Key, Map<LocalDate, LiturgicalDay>>) =
            size > 6
    }

    private fun year(year: Int, rite: Rite, finalJ: Boolean): Map<LocalDate, LiturgicalDay> = synchronized(cache) {
        cache.getOrPut(Key(year, rite, finalJ)) {
            // Start in the previous November so feasts transferred out of Advent (or across New
            // Year) are carried in.
            resolve(LocalDate.of(year - 1, 11, 1), LocalDate.of(year, 12, 31), rite, finalJ)
                .filterKeys { it.year == year }
        }
    }

    private class Pending(val feast: Observance, val notBefore: LocalDate)

    /** What becomes of a feast falling on a day of the temporale. */
    private sealed interface Outcome {
        /** The feast is kept; the day commemorated. */
        data object Feast : Outcome
        /** The feast is kept, and the day's fast with it. */
        data object Both : Outcome
        /** The day is kept; the feast left out. */
        data object Omit : Outcome
        /** The day is kept; the feast commemorated. */
        data object Commemorate : Outcome
        /** The day is kept; the feast waits for the first free day from [notBefore]. */
        data class Move(val notBefore: LocalDate) : Outcome
    }

    private class Decision(val outcome: Outcome, val by: String? = null)

    /** [feast] falls on [date], whose temporal day is [t]; [moved] if it has been moved there. */
    private fun meet(rite: Rite, date: LocalDate, t: Temporal, feast: Observance, moved: Boolean): Decision {
        if (rite == Rite.PRAYER_BOOK) {
            val book = PrayerBookKalendar.file
            val rule = book.rule(date, t.observance, feast, moved)
            val outcome = when (rule.action) {
                KalendarFile.Action.FEAST -> Outcome.Feast
                KalendarFile.Action.BOTH -> Outcome.Both
                KalendarFile.Action.OMIT -> Outcome.Omit
                KalendarFile.Action.COMMEMORATE -> Outcome.Commemorate
                KalendarFile.Action.MOVE ->
                    Outcome.Move(rule.moveTo?.on(date.year)?.takeIf { it.isAfter(date) } ?: date.plusDays(1))
            }
            // A moved feast lands only where it would be kept; otherwise it waits.
            if (moved && outcome != Outcome.Feast && outcome != Outcome.Both) return Decision(Outcome.Move(date.plusDays(1)))
            return Decision(outcome, book.where(rule))
        }
        if (moved) return Decision(if (t.receives && t.admits(feast)) Outcome.Feast else Outcome.Move(date.plusDays(1)))
        return Decision(
            when {
                t.admits(feast) -> Outcome.Feast
                feast.rank!!.transferable && t.transfers -> Outcome.Move(date.plusDays(1))
                else -> Outcome.Commemorate
            }
        )
    }

    /** A day's own [feast], displaced by a higher one moved onto it. */
    private fun bumped(rite: Rite, date: LocalDate, t: Temporal, feast: Observance): Outcome = when {
        feast.rank!!.transferable && (rite == Rite.PRAYER_BOOK || t.transfers) -> Outcome.Move(date.plusDays(1))
        rite == Rite.PRAYER_BOOK -> Outcome.Omit
        else -> Outcome.Commemorate
    }

    private fun resolve(start: LocalDate, end: LocalDate, rite: Rite, finalJ: Boolean): Map<LocalDate, LiturgicalDay> {
        val out = HashMap<LocalDate, LiturgicalDay>()
        val pending = mutableListOf<Pending>() // impeded feasts waiting for a free day, oldest first
        var d = start
        while (!d.isAfter(end)) {
            val t = temporal(d, rite, finalJ)
            var feast = sanctoral(d, rite)
            val comm = mutableListOf<Observance>()
            fun setAside(f: Observance, o: Outcome) {
                when (o) {
                    is Outcome.Move -> pending += Pending(f, o.notBefore)
                    Outcome.Commemorate -> comm += f
                    else -> Unit // left out
                }
            }

            // A moved feast takes the first free day whose own feast it outranks; when several are
            // waiting, the highest rank goes first (then the oldest).
            var arrived: Decision? = null
            val p = pending.filter { !d.isBefore(it.notBefore) }.maxByOrNull { it.feast.rank!!.weight }
            if (p != null && (feast == null || feast.rank!!.weight < p.feast.rank!!.weight)) {
                val decision = meet(rite, d, t, p.feast, moved = true)
                if (decision.outcome == Outcome.Feast || decision.outcome == Outcome.Both) {
                    pending.remove(p)
                    feast?.let { setAside(it, bumped(rite, d, t, it)) }
                    feast = p.feast
                    arrived = decision
                }
            }

            var fast: Observance? = null
            var by: String? = null
            val winner = if (feast == null) {
                t.observance
            } else {
                val decision = arrived ?: meet(rite, d, t, feast, moved = false)
                by = decision.by
                when (val o = decision.outcome) {
                    Outcome.Feast -> {
                        t.observance?.let { comm += it }
                        feast
                    }
                    Outcome.Both -> {
                        fast = t.observance
                        feast
                    }
                    else -> {
                        setAside(feast, o)
                        t.observance
                    }
                }
            }
            // The Table of Fasts: a day of abstinence is kept beside whatever the day keeps, unless that is a fast.
            if (rite == Rite.PRAYER_BOOK && fast == null && winner?.rank != Rank.FAST && winner?.rank != Rank.GREATER_FAST) {
                fast = PrayerBookKalendar.file.fast(d)?.let { Observance(it.name, it.short, it.rank, Kind.TEMPORAL) }
            }
            out[d] = LiturgicalDay(d, winner, comm, fast, by)
            d = d.plusDays(1)
        }
        return out
    }

    // --- Sanctorale ------------------------------------------------------------------------------

    private val sarumTable by lazy { SarumKalendar.entries.toMap() }

    /**
     * The fixed feast written against [date]. In a Sarum leap year February 24 is the inserted day
     * (bissextile) and the feasts from the 24th on move one day later, so St Matthias falls on the
     * 25th. The Prayer Book's dates come from its kalendar file, where St Matthias is "vj Kal Mar"
     * and so moves the same way.
     */
    internal fun sanctoral(date: LocalDate, rite: Rite): Observance? {
        if (rite == Rite.SARUM) {
            // Feast of Relics: the Sunday after the Translation of St Thomas (July 7).
            val relics = LocalDate.of(date.year, 7, 7).with(TemporalAdjusters.next(DayOfWeek.SUNDAY))
            if (date == relics) return Observance("The Feast of Relics", "Relic Sunday", Rank.GREATER_DOUBLE, Kind.SANCTORAL)
            var md = MonthDay.from(date)
            if (date.isLeapYear && date.monthValue == 2 && date.dayOfMonth >= 24) {
                if (date.dayOfMonth == 24) return null
                md = MonthDay.of(2, date.dayOfMonth - 1)
            }
            return sarumTable[md]
        }
        return PrayerBookKalendar.feast(date)
    }

    // --- Temporale -------------------------------------------------------------------------------

    /**
     * A day of the temporale as resolution sees it: its own [observance] (null on a plain weekday) and, for
     * Sarum, which feasts it [admits], whether a transferred feast may be [receives]d (never on a Sunday),
     * and whether a feast it turns away [transfers] (false: passed over, as simple feasts in Passiontide).
     * The Prayer Book's precedence is in its kalendar file instead.
     */
    private class Temporal(
        val observance: Observance?,
        val admits: (Observance) -> Boolean = { true },
        val receives: Boolean = true,
        val transfers: Boolean = true,
    )

    private fun temporal(date: LocalDate, rite: Rite, finalJ: Boolean): Temporal {
        val t = PrayerBookKalendar.file.temporale(date.year, finalJ)[date]
        val observance = t?.let { Observance(it.name, it.short, it.rank, Kind.TEMPORAL) }
        return if (rite == Rite.SARUM) sarumRubric(date, observance) else Temporal(observance)
    }

    /**
     * Sarum's rubrics for [date] (see the class comment): which feasts the day admits, and whether it
     * receives or transfers them. Reckoned here until Sarum has a kalendar file of its own.
     */
    private fun sarumRubric(date: LocalDate, observance: Observance?): Temporal {
        val y = date.year
        val e = ChronoUnit.DAYS.between(MedievalCalendar.easter(y), date).toInt() // days from Easter
        val advent = adventSunday(y)
        val sunday = date.dayOfWeek == DayOfWeek.SUNDAY
        val md = MonthDay.from(date)
        fun admits(admits: (Observance) -> Boolean, receives: Boolean = !sunday, transfers: Boolean = true) =
            Temporal(observance, admits, receives, transfers)
        fun atLeast(rank: Rank, transfers: Boolean = true) =
            admits({ it.rank!!.weight >= rank.weight }, transfers = transfers)
        val closed = admits({ false }, receives = false)
        val plain = admits({ true })

        if (md in FIXED_TEMPORALE) return closed
        if (!date.isBefore(advent) && date.isBefore(LocalDate.of(y, 12, 25))) {
            return when {
                sunday -> if (date == advent) closed else atLeast(Rank.GREATER_DOUBLE)
                md == MonthDay.of(12, 24) -> closed
                isEmber(date, LocalDate.of(y, 12, 13)) -> atLeast(Rank.SIMPLE_III)
                else -> plain
            }
        }
        // Christmastide Sundays
        if (sunday && (date.monthValue == 12 && date.dayOfMonth in 29..31 || date.monthValue == 1 && date.dayOfMonth in 2..5)) {
            return atLeast(Rank.INFERIOR_DOUBLE)
        }
        if (e < -63) {
            if (date.monthValue == 1 && date.dayOfMonth <= 6) return plain
            // No feast within the Epiphany octave, its Sunday included.
            if (sunday) {
                val first = LocalDate.of(y, 1, 6).with(TemporalAdjusters.next(DayOfWeek.SUNDAY))
                return if (date == first) closed else atLeast(Rank.SIMPLE_III)
            }
            return if (date.monthValue == 1 && date.dayOfMonth in 7..12) closed else plain
        }
        when (e) {
            // Septuagesima, Ash Wednesday, the Sundays in Lent, Passion and Palm Sundays, Maundy Thursday to Low Sunday
            -63, -46, -42, -35, -28, -21, -14, -7, in -3..7 -> return closed
            -56, -49 -> return atLeast(Rank.GREATER_DOUBLE) // Sexagesima, Quinquagesima
            // Monday to Wednesday in Holy Week, greater ferias: doubles are kept, simple feasts passed over.
            -6, -5, -4 -> return admits({ it.rank!!.weight >= Rank.INFERIOR_DOUBLE.weight }, receives = false, transfers = false)
        }
        // Weekdays of Lent: no three-lesson feasts, and from Passion Sunday only doubles; the feasts
        // turned away are passed over, not transferred.
        if (e in -45..-8) return atLeast(if (e < -14) Rank.SIMPLE_IX else Rank.INFERIOR_DOUBLE, transfers = false)
        if (e < 0) return plain
        when (e) {
            14, 21, 28, 36, 37, 38 -> return atLeast(Rank.SIMPLE_III) // Easter ij-iiij, the Rogation days
            35, 42 -> return atLeast(Rank.INFERIOR_DOUBLE) // Rogation Sunday, the Sunday after Ascension
            39, 48, in 49..56, 60 -> return closed // Ascension Day, Whitsun Eve to Trinity Sunday, Corpus Christi
            in 40..45 -> return admits({ true }, receives = false) // nothing transferred into the Ascension octave
        }
        if (e > 56 && (sunday || isEmber(date, LocalDate.of(y, 9, 14)))) return atLeast(Rank.SIMPLE_III)
        return plain
    }

    /** Ember Wednesday, Friday or Saturday after [after] (Holy Cross, St Lucy). */
    private fun isEmber(date: LocalDate, after: LocalDate): Boolean {
        val wed = after.with(TemporalAdjusters.next(DayOfWeek.WEDNESDAY))
        return date == wed || date == wed.plusDays(2) || date == wed.plusDays(3)
    }

    /** Christmas Day, St Stephen, St John, the Innocents, the Circumcision, the Epiphany. */
    private val FIXED_TEMPORALE = setOf(
        MonthDay.of(12, 25), MonthDay.of(12, 26), MonthDay.of(12, 27), MonthDay.of(12, 28),
        MonthDay.of(1, 1), MonthDay.of(1, 6),
    )

    private val WEEKDAYS = listOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")
}
