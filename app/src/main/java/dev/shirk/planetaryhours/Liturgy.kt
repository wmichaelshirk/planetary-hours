package dev.shirk.planetaryhours

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.MonthDay
import java.time.temporal.TemporalAdjusters

/**
 * The liturgical day: which Sunday, feast or observance a date keeps, in the Use of Sarum or the
 * English Prayer Book (1662 as extended by the 1928 Proposed Book). Dates are Gregorian, and Easter
 * comes from the same epact tables as the Kalendar's luna ([MedievalCalendar.easter]).
 *
 * A day is the meeting of two cycles. The **temporale** is reckoned from Easter and Advent Sunday
 * (Sundays, the movable feasts, Holy Week, Rogation and Ember days); the **sanctorale** is the fixed
 * table of saints' days. Each rite has a kalendar file ([Rite.kalendar]) holding both, and the table of
 * precedence that settles what a day keeps when they meet:
 *
 * - **Prayer Book**, `liturgy/prayer-book-1928.kal`: the Kalendar and Table V of the 1928 book ("When two
 *   Holy-days fall upon the same day"): greater feasts are moved when impeded, lesser feasts left out, and a
 *   fast is kept with any feast.
 * - **Sarum**, `liturgy/sarum.kal`: the 1531 kalendar, and the General Rubrics in Pearson's *Sarum Missal in
 *   English* (1868) on which feasts each day admits; a feast turned away is moved if it has nine lessons, else
 *   commemorated. Its temporale is for now a copy of the Prayer Book's, named as there.
 *
 * Christmas Day, St Stephen, St John, the Innocents, the Circumcision and the Epiphany are fixed but
 * belong to the temporale: each takes its whole day, and a Sunday falling on one is not kept.
 *
 * This is a simplified form of the Sarum *Pica*, not the whole of it: the finer distinctions between
 * doubles of equal rank are not modelled. Concurrence (first and second Evensong) is the Prayer Book's `[evensong]` on
 * the face ([forFace]), and Sarum's Table of Concurrence, `[concurrence]` ([vespers]), both on the face.
 */
object Liturgy {

    enum class Rite(private val resource: String) {
        SARUM("/liturgy/sarum.kal"),
        PRAYER_BOOK("/liturgy/prayer-book-1928.kal");

        /** The rite's kalendar file: temporale, sanctorale and precedence. */
        val kalendar: KalendarFile by lazy { KalendarFile.load(resource) }
    }

    /**
     * Rank of a day, as the kalendar files name them ([KalendarFile.RANKS]): the higher weight wins. A ruled octave
     * day ranks just below nine lessons, so that it is never moved; an octave day without Rulers with three lessons.
     */
    enum class Rank(val weight: Int) {
        PRINCIPAL_DOUBLE(70), GREATER_DOUBLE(60), LESSER_DOUBLE(50), INFERIOR_DOUBLE(40),
        SIMPLE_IX(30), RULED_OCTAVE_DAY(25), SIMPLE_III(20), OCTAVE_DAY(20), COMMEMORATION(10),
        PRINCIPAL_FEAST(80), GREATER_FEAST(60), SUNDAY(50), GREATER_FAST(45), LESSER_FEAST(20), FAST(15),
        FERIA(5);

        /**
         * Drawn in red on the watch face: the Prayer Book's principal and greater days (not its greater fasts, Ash
         * Wednesday and Good Friday), Sarum's greater doubles.
         */
        val red: Boolean get() = this == PRINCIPAL_FEAST || this == GREATER_FEAST || this == PRINCIPAL_DOUBLE || this == GREATER_DOUBLE
    }

    /**
     * The kinds of day in Palmer's Table of Occurrence, in the order of its rows (A1 to A16), each with its [word] in a
     * kalendar file (`[classes]`, `[occurrence]`). The Sundays and ferias come from `[classes]`; the octaves from
     * `octave-rulers`; the feasts from their rank ([feastClass]). The earlier in the list, the higher.
     */
    enum class DayClass(val word: String) {
        PRINCIPAL_GREATER_DOUBLE("principal-greater-double"), LESSER_INFERIOR_DOUBLE("lesser-inferior-double"),
        SIMPLE_IX_OR_RULED_III("simple-ix"), SIMPLE_III("simple-iii"),
        RULED_OCTAVE_DAY("ruled-octave-day"), DAY_IN_RULED_OCTAVE("day-in-ruled-octave"),
        OCTAVE_DAY("octave-day"), DAY_IN_OCTAVE("day-in-octave"),
        PRINCIPAL_SUNDAY("principal-sunday"), GREATER_SUNDAY("greater-sunday"),
        LESSER_SUNDAY("lesser-sunday"), INFERIOR_SUNDAY("inferior-sunday"),
        PRINCIPAL_FERIA("principal-feria"), GREATER_FERIA("greater-feria"),
        LESSER_FERIA("lesser-feria"), INFERIOR_FERIA("inferior-feria");

        val isSunday: Boolean get() = this in PRINCIPAL_SUNDAY..INFERIOR_SUNDAY
        val isFeria: Boolean get() = this in PRINCIPAL_FERIA..INFERIOR_FERIA
        val isOctave: Boolean get() = this in RULED_OCTAVE_DAY..DAY_IN_OCTAVE

        companion object {
            val BY_WORD: Map<String, DayClass> = entries.associateBy { it.word }
        }
    }

    /** A feast's kind in the Table of Occurrence, by its rank (and Rulers); null for a memorial or a Prayer Book rank. */
    fun feastClass(o: Observance): DayClass? = when (o.rank) {
        Rank.PRINCIPAL_DOUBLE, Rank.GREATER_DOUBLE -> DayClass.PRINCIPAL_GREATER_DOUBLE
        Rank.LESSER_DOUBLE, Rank.INFERIOR_DOUBLE -> DayClass.LESSER_INFERIOR_DOUBLE
        Rank.SIMPLE_IX -> DayClass.SIMPLE_IX_OR_RULED_III
        Rank.SIMPLE_III -> if (o.rulers) DayClass.SIMPLE_IX_OR_RULED_III else DayClass.SIMPLE_III
        Rank.RULED_OCTAVE_DAY -> DayClass.RULED_OCTAVE_DAY
        Rank.OCTAVE_DAY -> DayClass.OCTAVE_DAY
        else -> null
    }

    enum class Kind { TEMPORAL, SANCTORAL }

    /**
     * A named day. [fullName] is the full English title; [short] the brief form the kalendar file and its
     * precedence table know it by (at most [SHORT_MAX] characters); [name] the phrase for the top of the
     * watch face (else the short). [origin] is a fixed feast's own date. [rulers]: a feast of three lessons with Rulers.
     */
    data class Observance(
        val fullName: String,
        val short: String,
        val rank: Rank?,
        val kind: Kind,
        val origin: MonthDay? = null,
        val name: String = short,
        val rulers: Boolean = false,
    )

    /**
     * What [date] keeps: [observance] (null on a plain feria) plus anything commemorated, and the [fast]
     * kept beside it: an Ember day on a saint's day, or in the Prayer Book a day of abstinence from the
     * Table of Fasts (a weekday in Lent, a Friday). Null when the day kept is itself the fast. [decidedBy] traces a clash of feast and day to the
     * line of the kalendar file that settled it ("prayer-book-1928.kal:212"). [dayClass]: in Sarum, the kind of day
     * kept, as the Tables know it (null for a day not in them, and in the Prayer Book).
     */
    data class LiturgicalDay(
        val date: LocalDate,
        val observance: Observance?,
        val commemorations: List<Observance> = emptyList(),
        val fast: Observance? = null,
        val decidedBy: String? = null,
        val dayClass: DayClass? = null,
    )

    /**
     * Whose Vespers it is on the evening of a day, by the Table of Concurrence: today's Second Vespers, or the First
     * Vespers of tomorrow ([ofTomorrow]), with a [memory] of the other (null for "nothing of B", or a day with no
     * Vespers of its own). [code] is the Table's (1 Service of B, memory of A; 2 Service of A, memory of B; 3 All of A,
     * nothing of B); [decidedBy] the line of the kalendar file, null when neither day meets the other in the Table.
     */
    data class Vespers(val ofTomorrow: Boolean, val memory: Observance?, val code: Int, val decidedBy: String?)

    /**
     * Vespers on the evening of [date], for a rite with a `[concurrence]` (else null). A is the day kept on [date], B the
     * day kept on the morrow, each by its class. Where the Table has no cell for them: a blank cell (a row and a column
     * that never meet) is read as 2; a day that is not a row (a feria, a Vigil, a day within an octave, a feast of three
     * lessons, which have no Second Vespers in the Table) gives way to a column (a feast or Sunday with First Vespers),
     * with no memory of itself; and a morrow that is no column has no First Vespers, so the evening is today's.
     */
    fun vespers(date: LocalDate, rite: Rite, finalJ: Boolean = true): Vespers? {
        val file = rite.kalendar
        val table = file.concurrence ?: return null
        val a = day(date, rite, finalJ)
        val b = day(date.plusDays(1), rite, finalJ)
        fun claim(d: LiturgicalDay) = KalendarFile.Claim(
            d.observance, d.dayClass,
            if (d.observance?.kind == Kind.SANCTORAL) KalendarFile.ClaimKind.FEAST else KalendarFile.ClaimKind.DAY,
        )
        val t = file.temporale(date.year, finalJ)[date]?.let { Observance(it.fullName, it.short, it.rank, Kind.TEMPORAL, name = it.name) }
        val cell = file.concurs(date, t, claim(a), claim(b))
        val isRow = a.dayClass in table.rows
        val isColumn = b.dayClass in table.columns
        val code = cell?.code ?: when {
            isRow && isColumn -> 2
            isColumn -> 1
            else -> 3
        }
        val memory = when (code) {
            1 -> a.observance.takeIf { isRow }
            2 -> b.observance.takeIf { isColumn }
            else -> null
        }
        return Vespers(code == 1, memory, code, cell?.let { "${file.source}:${it.line}" })
    }

    /** Longest [Observance.short]. */
    const val SHORT_MAX = 16

    /**
     * Longest name the arc across the top of the watch face holds (295 to 65 degrees): an estimate from
     * "Thursday after Advent ij" (24 letters) taking about 85 degrees on the Pixel Watch 4; 38 lets in
     * "The Twenty-second Sunday after Trinity".
     */
    const val NAME_MAX = 38

    fun day(date: LocalDate, rite: Rite, finalJ: Boolean = true): LiturgicalDay =
        year(date.year, rite, finalJ).getValue(date)

    /** Advent Sunday: the Sunday nearest St Andrew (Nov 30), i.e. the first Sunday on or after Nov 27. */
    fun adventSunday(year: Int): LocalDate =
        LocalDate.of(year, 11, 27).with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))

    /** How a day of the temporale ranks, lowest first. The watch face draws [PRINCIPAL] in red. */
    enum class Degree { FERIA, OBSERVANCE, SUNDAY, PRINCIPAL }

    /**
     * A day of the temporale alone, or as the face shows it. [name] is the phrase for the top of the watch
     * face ("Monday after Advent ij"), drawn in one arc; [fullName] the full title ("Monday after the Second
     * Sunday in Advent"); [short] the kalendar file's brief form ("Advent ij", "Ember Friday", "Monday"). On a
     * [fast] day the face also shows the word [FAST], on its own to the left of the arc.
     */
    data class TemporalDay(
        val fullName: String, val short: String, val name: String, val degree: Degree, val fast: Boolean = false,
    )

    /** The word the watch face writes to the left of a fast day's name. */
    const val FAST = "Fast."

    /**
     * The temporale alone for [date], ignoring the sanctorale. Every day has a name: its own line of the
     * `[temporale]`, else a line of `[weekdays]` ("Monday in Christmas ij") or its place in an octave
     * ("Monday in the 8ve of Epiphany"), else after the Sunday (or Ash Wednesday) before it: "Monday after the Second Sunday
     * in Advent", on the face "Monday after Advent ij".
     */
    fun temporale(date: LocalDate, rite: Rite, finalJ: Boolean = true): TemporalDay {
        val file = rite.kalendar
        fun entry(d: LocalDate) = file.temporale(d.year, finalJ)[d]
        entry(date)?.let { t ->
            val degree = when {
                t.rank.red -> Degree.PRINCIPAL
                date.dayOfWeek == DayOfWeek.SUNDAY -> Degree.SUNDAY
                else -> Degree.OBSERVANCE
            }
            val week by lazy { entry(date.with(TemporalAdjusters.previous(DayOfWeek.SUNDAY)))?.week.orEmpty() }
            fun weekOf(s: String) = if ("{week}" in s) s.replace("{week}", week) else s
            return TemporalDay(weekOf(t.fullName), t.short, weekOf(t.name), degree)
        }
        file.weekday(date, finalJ)?.let { return TemporalDay(it.fullName, it.short, it.name, Degree.FERIA) }
        val wd = WEEKDAYS[date.dayOfWeek.value % 7]
        for (back in 1L..7L) {
            val anchor = entry(date.minusDays(back))?.takeIf { it.headsWeek } ?: continue
            return TemporalDay("$wd after ${anchor.ref}", wd, "$wd ${anchor.weekdays}", Degree.FERIA)
        }
        error("No Sunday in the week before $date")
    }

    /**
     * The day as the top of the watch face shows it. In the Prayer Book, the day actually kept: a saint's
     * day that wins its date (or one moved to it) by its name ("St Andrew"), red if it is a
     * greater feast; otherwise the temporale, as [temporale]. A day of fasting or abstinence, whether the fast
     * is the day itself (Ember Friday) or kept beside it (a Friday, St Clement on a Friday), is marked [TemporalDay.fast].
     *
     * A fast ends at Evensong, so the day has two parts. Until then ([evening] false), a named fast of the temporale
     * kept with a feast (an Ember day on a saint's day, `both` in the precedence table) shows the fast; a day of
     * abstinence from the Table of Fasts only marks the feast. From Evensong ([evening] true) nothing is a fast, and
     * Evensong is either today's, showing the day kept (the feast, on such a day), or the First Evensong of tomorrow
     * (a Sunday or greater feast, as the kalendar file's `[evensong]` decides), showing tomorrow.
     *
     * Sarum shows the day kept by the Table of Occurrence: a feast, an octave day or a day within an octave ("Monday in
     * the 8ve of the Epiphany") by its name, else the temporale; a fast kept beside a feast marks the feast all morning.
     * Its evening is by the Table of Concurrence ([vespers]): the First Vespers of tomorrow, or the day's own.
     */
    fun forFace(date: LocalDate, rite: Rite, finalJ: Boolean = true, evening: Boolean = false): TemporalDay {
        val t = temporale(date, rite, finalJ)
        val file = rite.kalendar
        val day = day(date, rite, finalJ)
        if (evening) {
            val tomorrow = date.plusDays(1)
            val ofTomorrow = vespers(date, rite, finalJ)?.ofTomorrow
                ?: file.evensongIsTomorrow(date, day.observance, day(tomorrow, rite, finalJ).observance)
            if (ofTomorrow) return forFace(tomorrow, rite, finalJ).copy(fast = false)
        }
        val fast = !evening &&
            (day.fast != null || day.observance?.rank == Rank.FAST || day.observance?.rank == Rank.GREATER_FAST)
        if (file.occurrence != null) {
            // The day's own temporale is shown as the temporale names it; anything else kept, by its own name.
            val o = day.observance?.takeIf { it.kind == Kind.SANCTORAL || it.short != t.short } ?: return t.copy(fast = fast)
            val degree = if (o.rank?.red == true) Degree.PRINCIPAL else Degree.OBSERVANCE
            return TemporalDay(o.fullName, o.short, o.name, degree, fast)
        }
        val o = day.observance?.takeIf { it.kind == Kind.SANCTORAL } ?: return t.copy(fast = fast)
        // The morning of a named fast kept with a feast belongs to the fast.
        val namedFast = file.temporale(date.year, finalJ)[date]?.rank
        if (!evening && day.fast != null && (namedFast == Rank.FAST || namedFast == Rank.GREATER_FAST)) return t.copy(fast = true)
        val degree = if (o.rank?.red == true) Degree.PRINCIPAL else Degree.OBSERVANCE
        return TemporalDay(o.fullName, o.short, o.name, degree, fast)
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
            val start = LocalDate.of(year - 1, 11, 1)
            val end = LocalDate.of(year, 12, 31)
            val days = if (rite.kalendar.occurrence != null) occur(start, end, rite, finalJ) else resolve(start, end, rite, finalJ)
            days.filterKeys { it.year == year }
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

    private fun KalendarFile.Rule.outcome(date: LocalDate): Outcome = when (action) {
        KalendarFile.Action.FEAST -> Outcome.Feast
        KalendarFile.Action.BOTH -> Outcome.Both
        KalendarFile.Action.OMIT -> Outcome.Omit
        KalendarFile.Action.COMMEMORATE -> Outcome.Commemorate
        KalendarFile.Action.MOVE -> Outcome.Move(moveTo?.on(date.year)?.takeIf { it.isAfter(date) } ?: date.plusDays(1))
    }

    /** [feast] falls on [date], whose own day of the temporale is [day]; [moved] if it has been moved there. */
    private fun meet(rite: Rite, date: LocalDate, day: Observance?, feast: Observance, moved: Boolean): Decision {
        val file = rite.kalendar
        val rule = file.rule(date, day, feast, moved)
        val outcome = rule.outcome(date)
        // A moved feast lands only where it would be kept; otherwise it waits.
        if (moved && outcome != Outcome.Feast && outcome != Outcome.Both) return Decision(Outcome.Move(date.plusDays(1)))
        return Decision(outcome, file.where(rule))
    }

    /** A day's own [feast], displaced by a higher one moved onto it: the file's `displaced` lines, else left out. */
    private fun bumped(rite: Rite, date: LocalDate, day: Observance?, feast: Observance): Outcome =
        rite.kalendar.displaced(date, day, feast)?.outcome(date) ?: Outcome.Omit

    private fun resolve(start: LocalDate, end: LocalDate, rite: Rite, finalJ: Boolean): Map<LocalDate, LiturgicalDay> {
        val file = rite.kalendar
        val out = HashMap<LocalDate, LiturgicalDay>()
        val pending = mutableListOf<Pending>() // impeded feasts waiting for a free day, oldest first
        var d = start
        while (!d.isAfter(end)) {
            val t = file.temporale(d.year, finalJ)[d]?.let { Observance(it.fullName, it.short, it.rank, Kind.TEMPORAL, name = it.name) }
            var feast = file.feast(d)
            // Other feasts written against the day are commemorated, whatever it keeps.
            val comm = file.memories(d).toMutableList()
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
                t
            } else {
                val decision = arrived ?: meet(rite, d, t, feast, moved = false)
                by = decision.by
                when (val o = decision.outcome) {
                    Outcome.Feast -> {
                        t?.let { comm += it }
                        feast
                    }
                    Outcome.Both -> {
                        fast = t
                        feast
                    }
                    else -> {
                        setAside(feast, o)
                        t
                    }
                }
            }
            // The Table of Fasts: a day of abstinence is kept beside whatever the day keeps, unless that is a fast.
            if (fast == null && winner?.rank != Rank.FAST && winner?.rank != Rank.GREATER_FAST) {
                fast = file.fast(d)?.let { Observance(it.name, it.short, it.rank, Kind.TEMPORAL) }
            }
            out[d] = LiturgicalDay(d, winner, comm, fast, by)
            d = d.plusDays(1)
        }
        return out
    }

    // --- By the Table of Occurrence ---------------------------------------------------------------

    /** What becomes of a claimant to a day that does not have its service. */
    private enum class Fate { MEMORY, NOTHING, TRANSLATE }

    /** A day settled by the Table: who has the service, what becomes of the rest, and the last line consulted. */
    private class Settled(
        val winner: KalendarFile.Claim?,
        val fates: List<Triple<KalendarFile.Claim, Fate, KalendarFile.Cell?>>,
        val line: Int?,
    )

    /** Whether [x] ranks above [y] ("the higher" of codes 6 and 8): its class first, then its rank. */
    private fun higher(x: KalendarFile.Claim, y: KalendarFile.Claim): Boolean {
        val cx = x.dayClass?.ordinal ?: Int.MAX_VALUE
        val cy = y.dayClass?.ordinal ?: Int.MAX_VALUE
        if (cx != cy) return cx < cy
        return (x.observance?.rank?.weight ?: 0) > (y.observance?.rank?.weight ?: 0)
    }

    /**
     * The claimants to [d] settled by the Table. They are taken in order, each against the one that has the service so
     * far (the row, A; the newcomer is the column, B), so that a Sunday meets its octave before a feast: the way Palmer's
     * footnote ‡(c) reads (a feast of nine lessons on a Lesser Sunday within an octave is kept, with a memory of each).
     * Then each of the others is looked up against the one kept, for a memory, nothing, or a translation; where the
     * pair alone would have kept the other (as the Sunday in ‡(c)), a memory.
     */
    private fun settle(file: KalendarFile, d: LocalDate, day: Observance?, claims: List<KalendarFile.Claim>): Settled {
        if (claims.isEmpty()) return Settled(null, emptyList(), null)
        var w = claims[0]
        var line: Int? = null
        for (c in claims.drop(1)) {
            val cell = file.occurs(d, day, w, c)
            val toB = when (cell?.code ?: 8) {
                1, 2, 4 -> false
                3, 5, 7 -> true
                else -> higher(c, w) // 6, 8, or a blank cell
            }
            cell?.let { line = it.line }
            if (toB) w = c
        }
        val fates = claims.filter { it !== w }.map { x ->
            // The day itself is always the row; between feasts, the one kept.
            val dayRow = x.kind == KalendarFile.ClaimKind.DAY
            val cell = if (dayRow) file.occurs(d, day, x, w) else file.occurs(d, day, w, x)
            val code = cell?.code ?: 8
            var fate = if (dayRow) {
                when (code) { 5 -> Fate.NOTHING; 6, 7 -> Fate.TRANSLATE; else -> Fate.MEMORY }
            } else {
                when (code) { 1, 6 -> Fate.TRANSLATE; 2 -> Fate.NOTHING; else -> Fate.MEMORY }
            }
            // Only a feast of nine lessons (or three with Rulers) or a double is translated; anything else, a memory.
            if (fate == Fate.TRANSLATE && (x.kind != KalendarFile.ClaimKind.FEAST ||
                    (x.dayClass?.ordinal ?: Int.MAX_VALUE) > DayClass.SIMPLE_IX_OR_RULED_III.ordinal)) fate = Fate.MEMORY
            Triple(x, fate, cell)
        }
        return Settled(w, fates, line)
    }

    /**
     * Resolves the days from [start] to [end] by the kalendar file's `[occurrence]` (Sarum). Each day's claimants
     * ([KalendarFile.claims]) are settled by the Table; a feast translated waits for the first day from its `notBefore` on
     * which, added to that day's claimants, it would have the service with nothing else put off (the highest waiting
     * first, then the oldest). Memorials are always commemorated. Memories are in Palmer's order: feasts, octaves, the
     * Sunday, the feria. A fast of the temporale that gives way to a feast is still kept beside it.
     */
    private fun occur(start: LocalDate, end: LocalDate, rite: Rite, finalJ: Boolean): Map<LocalDate, LiturgicalDay> {
        val file = rite.kalendar
        val out = HashMap<LocalDate, LiturgicalDay>()
        val pending = mutableListOf<Pending>()
        var d = start
        while (!d.isAfter(end)) {
            val claims = file.claims(d, finalJ)
            val dayClaim = claims.firstOrNull { it.kind == KalendarFile.ClaimKind.DAY }
            val day = dayClaim?.observance
            val contenders = claims.filter { it.dayClass != null }
            var settled = settle(file, d, day, contenders)
            for (p in pending.filter { !d.isBefore(it.notBefore) }.sortedByDescending { it.feast.rank!!.weight }) {
                val moved = KalendarFile.Claim(p.feast, feastClass(p.feast), KalendarFile.ClaimKind.FEAST, moved = true)
                val s = settle(file, d, day, contenders + moved)
                if (s.winner === moved && s.fates.none { it.second == Fate.TRANSLATE }) {
                    pending.remove(p)
                    settled = s
                    break
                }
            }
            val winner = settled.winner
            // Memories in Palmer's order: of feasts, of a day in an octave, of a Sunday, of the feria.
            val memories = mutableListOf<Pair<Int, Observance>>()
            for ((x, fate, cell) in settled.fates) when (fate) {
                Fate.TRANSLATE -> pending += Pending(x.observance!!, cell?.moveTo?.on(d.year)?.takeIf { it.isAfter(d) } ?: d.plusDays(1))
                Fate.NOTHING -> Unit
                Fate.MEMORY -> {
                    // A plain feria is remembered by its name in the temporale ("Monday after Lent ij").
                    val o = x.observance ?: temporale(d, rite, finalJ).let { Observance(it.fullName, it.short, Rank.FERIA, Kind.TEMPORAL, name = it.name) }
                    val c = x.dayClass
                    memories += when {
                        c == null || c.ordinal <= DayClass.SIMPLE_III.ordinal -> 0
                        c.isOctave -> 1
                        c.isSunday -> 2
                        else -> 3
                    } to o
                }
            }
            // A Sunday taken by a Vigil (`over-sunday`: Advent iiij on Christmas Eve) has a memory, as a Sunday.
            file.temporale(d.year, finalJ)[d]?.displaced?.let { s ->
                memories += 2 to Observance(s.fullName, s.short, s.rank, Kind.TEMPORAL, name = s.name)
            }
            val comm = file.memorials(d) + memories.sortedBy { it.first }.map { it.second }
            // An unclassed day of the temporale (a Vigil, Rogation Tuesday) gives way to any feast.
            val kept = winner?.observance ?: if (winner == null) day else null
            var fast: Observance? = null
            val extra = mutableListOf<Observance>()
            if (dayClaim != null && winner != null && winner !== dayClaim) {
                val r = dayClaim.observance?.rank
                if (r == Rank.FAST || r == Rank.GREATER_FAST) fast = dayClaim.observance
                // An unclassed day of the temporale under a feast has a memory; for a fast (an Ember Day in September),
                // Pearson's rule for Vigils ("the Service is of the Feast, with a Memory of the Fast"). A classed one has
                // had its memory by the Table.
                if (dayClaim.dayClass == null) dayClaim.observance?.let { extra += it }
            }
            val keptFast = kept?.rank == Rank.FAST || kept?.rank == Rank.GREATER_FAST
            // A Vigil (`memory` in [fasts]) on a day that keeps a feast or a fast of the temporale (an Ember Day) has a
            // memory (Pearson); on a plain weekday it is only the day's fast. On a Sunday its fast is kept on the Saturday,
            // but the Vigil and its memory keep their own day.
            file.vigil(d)?.let { v ->
                val keptFeast = winner?.observance?.let { o -> winner.kind != KalendarFile.ClaimKind.DAY || feastClass(o) != null } == true
                if (keptFeast || keptFast || d.dayOfWeek == DayOfWeek.SUNDAY) extra += Observance(v.name, v.short, v.rank, Kind.TEMPORAL)
            }
            if (fast == null && !keptFast) {
                fast = file.fast(d)?.let { Observance(it.name, it.short, it.rank, Kind.TEMPORAL) }
            }
            out[d] = LiturgicalDay(d, kept, comm + extra, fast, settled.line?.let { "${file.source}:$it" }, winner?.dayClass)
            d = d.plusDays(1)
        }
        return out
    }

    private val WEEKDAYS = listOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")
}
