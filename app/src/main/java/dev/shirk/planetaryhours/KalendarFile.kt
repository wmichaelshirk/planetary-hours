package dev.shirk.planetaryhours

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.MonthDay
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * A kalendar and its table of precedence, written as text so it can be read, edited, compared and
 * swapped. The format is described at the top of `liturgy/prayer-book-1928.kal`; in short, sections
 * of `|`-separated lines, `#` for comments:
 *
 * - `[temporale]` `when | rank | short | name [| attributes]`: the days reckoned from Easter and
 *   Advent, one line per day or series of days (`Sun 2..27 after Trinity Sunday`), with templates
 *   (`Trinity {n}`). Where two lines give the same date, the higher rank wins, then the earlier line.
 * - `[weekdays]` `when | short | name [| fullName=...]`: names for weekdays without a day of their own
 *   ("Monday in the Second Week after Christmas"). In an octave (a day with `octave`) they are "{Wd} in the
 *   8ve of X" and the eighth day "The Octave of X". Others are named after the Sunday before them.
 * - `[sanctorale]` `when | rank | short | name [| fullName=...; rulers]`, one feast per line; where several fall
 *   on one day, the highest is the day's feast (then the earlier line) and the rest are commemorated.
 * - `[notes]` `when | note`: rubrics written against a day, which never take it.
 *
 * Everywhere, `name` is what the watch face shows and `fullName` (else `name`) the full title.
 * - `[fasts]` `when | rank | short | name [| anticipate; memory]`: days of fasting or abstinence with no line of their
 *   own in the temporale (`Fri except Dec 25..Jan 6`), kept beside whatever the day keeps; `anticipate` (a Vigil):
 *   falling on a Sunday, kept on the Saturday before; `memory` (a Vigil): with a feast or an Ember Day, a memory.
 * - `[discipline]` `when | fast or abstinence | name [| anticipate]`: what is eaten, apart from the liturgy: `fast`
 *   (fasting, with abstinence) or `abstinence` (from flesh only), and why (`name`). A fast outranks abstinence; between
 *   equals the earlier line names the day. `anticipate`: falling on a Sunday, kept on the Saturday before.
 * - `[groups]` `name = day, day, ...`, names for sets of days used in the precedence table.
 * - `[precedence]` `the day | the feast | then`, read top to bottom, the first fitting line deciding. Lines
 *   whose feast is `displaced ...` decide only for a feast put off its own day by one moved onto it.
 * - `[evensong]` `today | tomorrow | then`: whose Evensong it is, today's (`today`) or tomorrow's First
 *   Evensong (`tomorrow`), by the days kept; the first fitting line decides, and with none it is today's.
 * - `[occurrence]` and `[concurrence]` (Sarum): Palmer's Tables, as a grid of classes with lines before it; see
 *   `liturgy/sarum.kal`.
 *
 * Dates ([DateExpr]) may be fixed (`Jan 25`), Roman (`vj Kal Mar`, which keeps the bissextile day),
 * relative to a movable day (`Easter+60`, `Tue after Low Sunday`) or to a fixed one (`Wed after Sep 14`).
 */
class KalendarFile private constructor(
    /** Where it came from, for messages: "prayer-book-1928.kal". */
    val source: String,
    /** The `[sanctorale]`. */
    val feasts: List<Feast>,
    val rules: List<Rule>,
    private val temporaleLines: List<TemporaleLine>,
    private val weekdayLines: List<WeekdayLine>,
    private val fastLines: List<FastLine>,
    private val evensongRules: List<EvensongRule>,
    /** The `[notes]`: rubrics written against a day ("Keys of LXX"), which never take it. */
    val notes: List<Note> = emptyList(),
    private val classTable: ClassTable = ClassTable(emptyList()),
    /** The `[occurrence]`, which (when there is one) settles the days instead of the `[precedence]`. */
    val occurrence: Table? = null,
    /** The `[concurrence]`: whose Vespers it is when one day's Second Vespers meets the next day's First. */
    val concurrence: Table? = null,
    private val disciplineLines: List<DisciplineLine> = emptyList(),
) {
    /**
     * A saint's day; [name] is its phrase on the watch face, [fullName] its full title if not [name]. [rulers]: the
     * line says `rulers` (a feast of three lessons with Rulers). [octave]: the name its octave's days go by, if it has
     * one (`octave`, or `octave=...`); [octaveRulers] the octave's kind (`octave-rulers`).
     */
    class Feast(
        val date: DateExpr, val rank: Liturgy.Rank, val short: String, val name: String, val line: Int,
        val fullName: String? = null, val rulers: Boolean = false,
        val octave: String? = null, val octaveRulers: OctaveRulers? = null,
    )

    /** Which days of an octave have Rulers (`octave-rulers=...`). */
    enum class OctaveRulers(val word: String) {
        THROUGHOUT("throughout"), OCTAVE_DAY("octave-day"), NONE("none");

        companion object {
            fun of(word: String): OctaveRulers? = entries.firstOrNull { it.word == word }
        }
    }

    /**
     * [date] as the [day]th day of the octave of [of] (2 to 7 are days within it, 8 the octave day; the feast itself is
     * day 1 and not listed), and whether that day has Rulers. [short] is the feast's; [temporal] if it is of the temporale.
     */
    data class OctaveDay(val of: String, val day: Int, val ruled: Boolean, val short: String = of, val temporal: Boolean = false) {
        val isOctaveDay: Boolean get() = day == 8

        /** Its kind in the Table of Occurrence. */
        val dayClass: Liturgy.DayClass get() = when {
            isOctaveDay && ruled -> Liturgy.DayClass.RULED_OCTAVE_DAY
            isOctaveDay -> Liturgy.DayClass.OCTAVE_DAY
            ruled -> Liturgy.DayClass.DAY_IN_RULED_OCTAVE
            else -> Liturgy.DayClass.DAY_IN_OCTAVE
        }
    }

    /** For a line of `[classes]`: the class goes to one day only, the first or last of its days that is unoccupied. */
    enum class Pick { FIRST_UNOCCUPIED, LAST_UNOCCUPIED }

    /** A history begun at Mattins ("Aspiciens a longe"), and the book of the Bible it reads ("Isaiah"). */
    data class History(val name: String, val book: String?)

    /** A line of `[classes]`; [history] is begun on the day it gives its class to. */
    class ClassLine(val dates: List<When>, val dayClass: Liturgy.DayClass, val pick: Pick? = null, val history: History? = null)

    /**
     * The `[classes]`: the first line that covers a day gives its class. A line with a [Pick] gives it to one of its
     * days only, the first (or last) that is not [occupied] (a Lesser Sunday whose history is begun later when the
     * Sunday is taken by a feast).
     */
    class ClassTable(private val lines: List<ClassLine>) {
        private class Year(val classes: Map<LocalDate, Liturgy.DayClass>, val histories: Map<LocalDate, History>)

        private val years = ConcurrentHashMap<Int, Year>()

        /** Whether a feast falling on the day would take it from a Lesser Sunday. */
        @Volatile var occupied: (LocalDate) -> Boolean = { false }

        private fun year(y: Int): Year = years.getOrPut(y) {
            val out = HashMap<LocalDate, Liturgy.DayClass>()
            val histories = HashMap<LocalDate, History>()
            for (l in lines) {
                val days = l.dates.flatMap { w -> w.days(y).map { it.first } }.filter { it.year == y }.distinct().sorted()
                val chosen = when (l.pick) {
                    null -> days.filter { it !in out }
                    Pick.FIRST_UNOCCUPIED -> listOfNotNull(days.firstOrNull { it !in out && !occupied(it) })
                    Pick.LAST_UNOCCUPIED -> listOfNotNull(days.lastOrNull { it !in out && !occupied(it) })
                }
                for (d in chosen) {
                    out[d] = l.dayClass
                    l.history?.let { histories[d] = it }
                }
            }
            Year(out, histories)
        }

        fun of(date: LocalDate): Liturgy.DayClass? = year(date.year).classes[date]

        fun history(date: LocalDate): History? = year(date.year).histories[date]
    }

    /** The history begun at Mattins on [date], if any (from `[classes]`). */
    fun history(date: LocalDate): History? = classTable.history(date)

    init {
        classTable.occupied = ::occupiedForLesserSunday
    }

    /**
     * Whether a feast written against [date] would take it from a Lesser Sunday, by the Table of Occurrence: a double,
     * an Octave Day with Rulers, or a day within an octave with Rulers.
     */
    private fun occupiedForLesserSunday(date: LocalDate): Boolean {
        val taking = setOf(
            Liturgy.DayClass.PRINCIPAL_GREATER_DOUBLE, Liturgy.DayClass.LESSER_INFERIOR_DOUBLE, Liturgy.DayClass.RULED_OCTAVE_DAY,
        )
        if (feastsIn(date.year)[date].orEmpty().any { Liturgy.feastClass(it) in taking }) return true
        temporale(date.year, true)[date]?.let { t ->
            if (Liturgy.feastClass(Liturgy.Observance(t.fullName, t.short, t.rank, Liturgy.Kind.TEMPORAL)) in taking) return true
        }
        return octaveDays(date).any { it.ruled }
    }

    /** The Sunday or feria class `[classes]` gives [date], if any. */
    fun seasonClass(date: LocalDate): Liturgy.DayClass? = classTable.of(date)

    /**
     * The octaves [date] falls in: of every feast, in the temporale or the sanctorale, whose line gives its octave a
     * kind (`octave-rulers`). A bare `octave` (Christmas, Easter, Whitsun) only names the days and isn't listed.
     */
    fun octaveDays(date: LocalDate): List<OctaveDay> {
        val out = mutableListOf<OctaveDay>()
        fun add(feastDay: LocalDate, of: String, kind: OctaveRulers, short: String, temporal: Boolean) {
            val k = java.time.temporal.ChronoUnit.DAYS.between(feastDay, date).toInt() + 1
            if (k !in 2..8) return
            val ruled = kind == OctaveRulers.THROUGHOUT || (k == 8 && kind == OctaveRulers.OCTAVE_DAY)
            out += OctaveDay(of, k, ruled, short, temporal)
        }
        for (year in listOf(date.year - 1, date.year)) {
            for (l in temporaleLines) {
                val kind = l.attrs["octave-rulers"]?.let { OctaveRulers.of(it) } ?: continue
                for (w in l.dates) for ((d, n) in w.days(year)) {
                    val short = fill(l.short, d, n, true, l.line)
                    add(d, l.attrs["octave"].orEmpty().ifEmpty { short }, kind, short, temporal = true)
                }
            }
            for (f in feasts) {
                val kind = f.octaveRulers ?: continue
                add(f.date.on(year), f.octave.orEmpty().ifEmpty { f.name }, kind, f.short, temporal = false)
            }
        }
        return out
    }

    // --- The Table of Occurrence ------------------------------------------------------------------

    /** What a claim to a day is: the day itself (its Sunday, feria or feast of the temporale), a day in an octave, a feast. */
    enum class ClaimKind { DAY, OCTAVE, FEAST }

    /**
     * A claimant to a day in the Table of Occurrence, with its [dayClass] (row or column of the Table; null for a day of
     * the temporale with no class, which gives way to any feast). [observance] is null for a plain feria. [moved]: a feast
     * translated from an earlier day.
     */
    class Claim(val observance: Liturgy.Observance?, val dayClass: Liturgy.DayClass?, val kind: ClaimKind, val moved: Boolean = false)

    /**
     * A cell of a Table, or a line before its grid: [code], as the Table's key (1 to 8 in `[occurrence]`, 1 to 3 in
     * `[concurrence]`); [moveTo] the first day for a translation.
     */
    class Cell(val code: Int, val moveTo: DateExpr?, val line: Int)

    /** Matches a claimant to [date]. */
    fun interface ClaimSelector { fun matches(date: LocalDate, claim: Claim): Boolean }

    /** A line of a Table that overrides the grid: on [day], when [a] meets [b], [cell]. */
    class TableLine(val day: DaySelector, val a: ClaimSelector, val b: ClaimSelector, val cell: Cell)

    /**
     * `[occurrence]` or `[concurrence]`: the grid by row (A) and column (B), and the lines read before it. [rows] and
     * [columns] are the classes the Table has at all (a blank cell is a row and column that never meet).
     */
    class Table(
        val grid: Map<Liturgy.DayClass, Map<Liturgy.DayClass, Cell>>, val lines: List<TableLine>,
        val rows: Set<Liturgy.DayClass>, val columns: Set<Liturgy.DayClass>,
    ) {
        /** The first line that fits [a] meeting [b] on [date] (whose day of the temporale is [day]), else the grid. */
        fun cell(date: LocalDate, day: Liturgy.Observance?, a: Claim, b: Claim): Cell? {
            lines.firstOrNull { it.day.matches(date, day) && it.a.matches(date, a) && it.b.matches(date, b) }?.let { return it.cell }
            return grid[a.dayClass ?: return null]?.get(b.dayClass ?: return null)
        }
    }

    /**
     * The cell for [a] (the row, the day as it stands) meeting [b] (the column) on [date], whose day of the temporale is
     * [day]: the first line of `[occurrence]` that fits, else the grid; null for a blank cell or a claim with no class.
     */
    fun occurs(date: LocalDate, day: Liturgy.Observance?, a: Claim, b: Claim): Cell? =
        occurrence?.cell(date, day, a, b)

    /**
     * The cell for [a], kept on [date] (whose day of the temporale is [day]), at Second Vespers, meeting [b], kept on the
     * next day, at First Vespers: the first line of `[concurrence]` that fits, else the grid; null for a blank cell, or
     * a day not in the Table.
     */
    fun concurs(date: LocalDate, day: Liturgy.Observance?, a: Claim, b: Claim): Cell? =
        concurrence?.cell(date, day, a, b)

    /**
     * The claimants to [date], in the order the Table is applied to them: the day of the temporale (if it has a line or a
     * class), the octaves it falls in (Rulers first), then its feasts (memorials apart), highest first. An octave day the
     * sanctorale writes out (a feast whose full name begins "Octave of") is left to that line.
     */
    fun claims(date: LocalDate, finalJ: Boolean): List<Claim> {
        val out = mutableListOf<Claim>()
        val t = temporale(date.year, finalJ)[date]?.let {
            Liturgy.Observance(it.fullName, it.short, it.rank, Liturgy.Kind.TEMPORAL, name = it.name)
        }
        val tClass = t?.let { Liturgy.feastClass(it) } ?: seasonClass(date)
        if (t != null || tClass != null) out += Claim(t, tClass, ClaimKind.DAY)
        val feasts = feastsIn(date.year)[date].orEmpty()
        val written = feasts.any { it.fullName.startsWith("Octave of") }
        for (o in octaveDays(date).sortedBy { it.dayClass.ordinal }) {
            if (o.isOctaveDay && written) continue
            val wd = date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
            // Too long for the face, the weekday is shortened: "Wed. in the 8ve of SS. Peter and Paul".
            val name = if (o.isOctaveDay) "The Octave of ${o.of}" else "$wd in the 8ve of ${o.of}".let { n ->
                if (n.length <= Liturgy.NAME_MAX) n
                else "${date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)}. in the 8ve of ${o.of}"
            }
            val fullName = if (o.isOctaveDay) name else "$wd in the Octave of ${o.of}"
            val rank = when {
                !o.isOctaveDay -> null
                o.ruled -> Liturgy.Rank.RULED_OCTAVE_DAY
                else -> Liturgy.Rank.OCTAVE_DAY
            }
            val kind = if (o.temporal) Liturgy.Kind.TEMPORAL else Liturgy.Kind.SANCTORAL
            out += Claim(Liturgy.Observance(fullName, o.short, rank, kind, name = name), o.dayClass, ClaimKind.OCTAVE)
        }
        for (f in feasts) if (f.rank != Liturgy.Rank.COMMEMORATION) out += Claim(f, Liturgy.feastClass(f), ClaimKind.FEAST)
        return out
    }

    /** The memorials written against [date], commemorated whatever the day keeps. */
    fun memorials(date: LocalDate): List<Liturgy.Observance> =
        feastsIn(date.year)[date].orEmpty().filter { it.rank == Liturgy.Rank.COMMEMORATION }

    /** A rubric from `[notes]`. */
    class Note(val date: DateExpr, val text: String, val line: Int)

    /** The notes written against [date]. */
    fun notes(date: LocalDate): List<String> = notes.filter { it.date.on(date.year) == date }.map { it.text }

    // --- The temporale ----------------------------------------------------------------------------

    /** Which days a line of the temporale gives in a year, each with its number in a series. */
    sealed interface When {
        fun days(year: Int): List<Pair<LocalDate, Int?>>

        data class On(val date: DateExpr) : When {
            override fun days(year: Int) = listOf(date.on(year) to null)
        }

        /**
         * Every day from [from] to [to]. A span that runs past the end of the year (`Dec 25..Jan 6`) gives,
         * within a year, its beginning to Jan 1 and its end from Dec 31.
         */
        data class Span(val from: DateExpr, val to: DateExpr) : When {
            override fun days(year: Int): List<Pair<LocalDate, Int?>> {
                fun run(a: LocalDate, b: LocalDate) =
                    generateSequence(a) { it.plusDays(1) }.takeWhile { !it.isAfter(b) }.map { it to null }.toList()
                val start = from.on(year)
                val end = to.on(year)
                if (!end.isBefore(start)) return run(start, end)
                return run(LocalDate.of(year, 1, 1), end) + run(start, LocalDate.of(year, 12, 31))
            }
        }

        /** Every [dow] of the year: "Fri". */
        data class Every(val dow: DayOfWeek) : When {
            override fun days(year: Int) = Span(DateExpr.Fixed(1, 1), DateExpr.Fixed(12, 31)).days(year)
                .filter { it.first.dayOfWeek == dow }
        }

        /** The days of [include] that aren't days of [exclude]: "Ash Wednesday..Easter Even except Sun". */
        data class Except(val include: List<When>, val exclude: List<When>) : When {
            override fun days(year: Int): List<Pair<LocalDate, Int?>> {
                val out = exclude.flatMap { w -> w.days(year).map { it.first } }.toSet()
                return include.flatMap { it.days(year) }.filter { it.first !in out }
            }
        }

        /** Each [dow] in [span]: "Sun in Dec 29..Dec 31". */
        data class WeekdayIn(val dow: DayOfWeek, val span: Span) : When {
            override fun days(year: Int) = span.days(year).filter { it.first.dayOfWeek == dow }
        }

        /**
         * The [first]th to [last]th [dow] after [base] ("Sun 2..27 after Trinity Sunday"), or from it, counting
         * [base] itself if it is one ("Sun 2..4 from Advent Sunday"); numbered for {n}.
         */
        data class Series(val dow: DayOfWeek, val first: Int, val last: Int, val from: Boolean, val base: DateExpr) : When {
            override fun days(year: Int): List<Pair<LocalDate, Int?>> {
                val b = base.on(year)
                val one = b.with(if (from) TemporalAdjusters.nextOrSame(dow) else TemporalAdjusters.next(dow))
                return (first..last).map { one.plusWeeks(it - 1L) to it }
            }
        }
    }

    private class TemporaleLine(
        val dates: List<When>, val rank: Liturgy.Rank, val short: String, val name: String,
        val attrs: Map<String, String>, val before: DateExpr?, val line: Int,
    )

    private class WeekdayLine(val dates: List<When>, val short: String, val name: String, val fullName: String?, val line: Int)

    /**
     * A line of `[fasts]`; [anticipate]: falling on a Sunday, it is kept on the Saturday before (a Vigil); [memory]: on a
     * day that keeps a feast or a fast of the temporale (an Ember Day), it has a memory (a Vigil, after Pearson).
     */
    private class FastLine(
        val dates: List<When>, val rank: Liturgy.Rank, val short: String, val name: String, val line: Int,
        val anticipate: Boolean = false, val memory: Boolean = false,
    )

    /** A day of fasting or abstinence from `[fasts]`; [memory] as its line's. */
    class FastDay(val rank: Liturgy.Rank, val short: String, val name: String, val line: Int, val memory: Boolean = false)

    /** Fasting (with abstinence), or abstinence from flesh only; the stronger first. */
    enum class Abstain(val word: String) { FAST("fast"), ABSTINENCE("abstinence") }

    /** A line of `[discipline]`; [anticipate]: falling on a Sunday, kept on the Saturday before. */
    private class DisciplineLine(val dates: List<When>, val kind: Abstain, val name: String, val line: Int, val anticipate: Boolean)

    /** What `[discipline]` gives a day: [kind], and the [name] of the line that decided it ("Vigil of S. Andrew"). */
    data class Discipline(val kind: Abstain, val name: String, val line: Int)

    private val disciplineYears = ConcurrentHashMap<Int, Map<LocalDate, Discipline>>()

    /** Whether `[discipline]` has any lines (else [discipline] is always null, and the rite says nothing of it). */
    val hasDiscipline: Boolean get() = disciplineLines.isNotEmpty()

    /**
     * The discipline `[discipline]` gives [date], if any: a fast before abstinence, then the earliest line. A line marked
     * `anticipate` that falls on a Sunday gives the Saturday before instead.
     */
    fun discipline(date: LocalDate): Discipline? = disciplineYears.getOrPut(date.year) {
        val out = HashMap<LocalDate, Discipline>()
        // Lines in order of strength, then of the file, so the first to reach a date decides it. Next year's days too, for
        // a Sunday Jan 1 anticipated on Dec 31.
        for (l in disciplineLines.sortedBy { it.kind.ordinal }) for (w in l.dates) for (year in date.year..date.year + 1) {
            for ((own, _) in w.days(year)) {
                val d = if (l.anticipate && own.dayOfWeek == DayOfWeek.SUNDAY) own.minusDays(1) else own
                if (d.year != date.year || d in out) continue
                out[d] = Discipline(l.kind, l.name, l.line)
            }
        }
        out
    }[date]

    /**
     * A day of the temporale in a given year, its templates filled in. [name] is the phrase for the watch
     * face and [fullName] the full title (the `fullName` attribute, else [name]); either may still hold
     * `{week}`, the week of the Sunday before. [week] is how the week it heads is called on the face
     * ("Advent ij"), and [weekdays] how its weekdays read after their own name ("after Advent ij"); [ref] is
     * how their full names refer to it ("Monday after [ref]"). It [headsWeek] if it is a Sunday or has a `ref`.
     * [displaced]: the Sunday it took the day from (`over-sunday`), which has a memory.
     */
    class TemporalEntry(
        val rank: Liturgy.Rank, val short: String, val name: String, val fullName: String,
        val week: String, val weekdays: String, val ref: String, val headsWeek: Boolean,
        val line: Int,
        val displaced: TemporalEntry? = null,
    )

    /** A named weekday from `[weekdays]` or an octave: [name] for the watch face, [fullName] in full. */
    class WeekdayName(val short: String, val name: String, val fullName: String)

    private val feastYears = ConcurrentHashMap<Int, Map<LocalDate, List<Liturgy.Observance>>>()

    /**
     * Every feast of [year] by the date it falls on, before any precedence, highest rank first (between equals, the
     * earlier line): the first is the day's feast, the rest are commemorated with it.
     */
    fun feastsIn(year: Int): Map<LocalDate, List<Liturgy.Observance>> = feastYears.getOrPut(year) {
        feasts.groupBy { it.date.on(year) }.mapValues { (date, fs) ->
            fs.sortedWith(compareByDescending<Feast> { it.rank.weight }.thenBy { it.line }).map { f ->
                Liturgy.Observance(f.fullName ?: f.name, f.short, f.rank, Liturgy.Kind.SANCTORAL, MonthDay.from(date), f.name, f.rulers)
            }
        }
    }

    /** The feast written against [date], if any (the highest, where there are several). */
    fun feast(date: LocalDate): Liturgy.Observance? = feastsIn(date.year)[date]?.first()

    /** The other feasts written against [date], commemorated with whatever the day keeps. */
    fun memories(date: LocalDate): List<Liturgy.Observance> = feastsIn(date.year)[date]?.drop(1).orEmpty()

    private val temporaleYears = ConcurrentHashMap<Pair<Int, Boolean>, Map<LocalDate, TemporalEntry>>()
    private val weekdayYears = ConcurrentHashMap<Pair<Int, Boolean>, Map<LocalDate, WeekdayName>>()
    private val fastYears = ConcurrentHashMap<Int, Map<LocalDate, FastDay>>()

    /**
     * The fast `[fasts]` gives [date], if any (the first line that covers it). A line marked `anticipate` that falls on
     * a Sunday gives the Saturday before instead.
     */
    fun fast(date: LocalDate): FastDay? = fastYears.getOrPut(date.year) {
        val out = HashMap<LocalDate, FastDay>()
        for (l in fastLines) for (w in l.dates) for ((own, _) in w.days(date.year)) {
            val d = if (l.anticipate && own.dayOfWeek == DayOfWeek.SUNDAY) own.minusDays(1) else own
            if (d.year != date.year || d in out) continue
            out[d] = FastDay(l.rank, fill(l.short, d, null, true, l.line), fill(l.name, d, null, true, l.line), l.line, l.memory)
        }
        // A fast of the temporale marked `anticipate` that falls on a Sunday is kept on the Saturday before.
        for (l in temporaleLines) {
            if ("anticipate" !in l.attrs || (l.rank != Liturgy.Rank.FAST && l.rank != Liturgy.Rank.GREATER_FAST)) continue
            for (w in l.dates) for ((own, n) in w.days(date.year)) {
                if (own.dayOfWeek != DayOfWeek.SUNDAY) continue
                val d = own.minusDays(1)
                if (d.year != date.year || d in out) continue
                val name = l.attrs["fullName"] ?: l.name
                out[d] = FastDay(l.rank, fill(l.short, own, n, true, l.line), fill(name, own, n, true, l.line), l.line)
            }
        }
        out
    }[date]

    /**
     * The Vigil (a `[fasts]` line with `memory`) whose own day is [date], whether or not its fast is kept there: only the
     * fast is anticipated on the Saturday; the Vigil, and its memory, keep their day.
     */
    fun vigil(date: LocalDate): FastDay? = fastLines.firstOrNull { l ->
        l.memory && l.dates.any { w -> w.days(date.year).any { it.first == date } }
    }?.let { l -> FastDay(l.rank, fill(l.short, date, null, true, l.line), fill(l.name, date, null, true, l.line), l.line, true) }

    /** The temporale of [year]: each date with a day of its own. */
    fun temporale(year: Int, finalJ: Boolean): Map<LocalDate, TemporalEntry> = temporaleYears.getOrPut(year to finalJ) {
        val out = HashMap<LocalDate, TemporalEntry>()
        for (l in temporaleLines) {
            for (w in l.dates) for ((date, n) in w.days(year)) {
                if (date.year != year) continue
                if (l.before != null && !date.isBefore(l.before.on(date.year))) continue
                val sunday = date.dayOfWeek == DayOfWeek.SUNDAY
                val held = out[date]
                // `over-sunday` (Christmas Eve, the Vigil of the Epiphany): the line takes a Sunday from the Sunday's own.
                val overSunday = sunday && "over-sunday" in l.attrs && held?.rank == Liturgy.Rank.SUNDAY
                if (held != null && held.rank.weight >= l.rank.weight && !overSunday) continue
                // `anticipate`: a fast on a Sunday is no fast; it is kept on the Saturday ([fast]). The day ranks as a Sunday.
                val anticipated = sunday && "anticipate" in l.attrs &&
                    (l.rank == Liturgy.Rank.FAST || l.rank == Liturgy.Rank.GREATER_FAST)
                val rank = if (anticipated) Liturgy.Rank.SUNDAY else l.rank
                fun fill(t: String) = fill(t, date, n, finalJ, l.line)
                val short = fill(l.short)
                val name = fill(l.name)
                val fullName = l.attrs["fullName"]?.let(::fill) ?: name
                val week = l.attrs["week"]?.let(::fill) ?: short
                out[date] = TemporalEntry(
                    rank, short, name, fullName, week,
                    l.attrs["weekdays"]?.let(::fill) ?: "after $week",
                    l.attrs["ref"]?.let(::fill) ?: fullName.replaceFirst(Regex("^The "), "the "),
                    date.dayOfWeek == DayOfWeek.SUNDAY || "ref" in l.attrs,
                    l.line,
                    if (overSunday) held else null,
                )
            }
        }
        out
    }

    /**
     * The name [date] has as a weekday with no day of its own, if any: the first `[weekdays]` line that covers
     * it, else its place in an octave. The six days after a day with `octave` are "{Wd} in the 8ve of X" and
     * the eighth "The Octave of X", X being the attribute's value (`octave=Christmas`) or else the day's short.
     */
    fun weekday(date: LocalDate, finalJ: Boolean): WeekdayName? = weekdayYears.getOrPut(date.year to finalJ) {
        val out = HashMap<LocalDate, WeekdayName>()
        for (l in weekdayLines) for (w in l.dates) for ((d, n) in w.days(date.year)) {
            if (d.year != date.year || d in out) continue
            val name = fill(l.name, d, n, finalJ, l.line)
            out[d] = WeekdayName(fill(l.short, d, n, finalJ, l.line), name,
                l.fullName?.let { fill(it, d, n, finalJ, l.line) } ?: name)
        }
        // Last year's lines too: Christmas's octave runs into January.
        for (l in temporaleLines) {
            val of = l.attrs["octave"] ?: continue
            for (year in listOf(date.year - 1, date.year)) for (w in l.dates) for ((day, n) in w.days(year)) {
                val x = of.ifEmpty { fill(l.short, day, n, finalJ, l.line) }
                for (k in 1L..7L) {
                    val d = day.plusDays(k)
                    if (d.year != date.year || d in out) continue
                    val wd = d.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
                    val name = if (k < 7) "$wd in the 8ve of $x" else "The Octave of $x"
                    out[d] = WeekdayName(if (k < 7) wd else "Octave", name, name)
                }
            }
        }
        out
    }[date]

    /** Fills {n}, {Nth}, {Wd} and {2} (a numeral) in [t]; leaves {week} for the caller. */
    private fun fill(t: String, date: LocalDate, n: Int?, finalJ: Boolean, line: Int): String =
        TEMPLATE.replace(t) { m ->
            val k = m.groupValues[1]
            fun number() = n ?: error("$source:$line: {$k} outside a series")
            when {
                k == "n" -> MedievalCalendar.numeral(number(), finalJ)
                k == "Nth" -> ORDINALS[number()]
                k == "Wd" -> date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
                k == "week" -> m.value
                else -> MedievalCalendar.numeral(k.toInt(), finalJ)
            }
        }

    enum class Action { FEAST, BOTH, OMIT, COMMEMORATE, MOVE }

    class Rule(
        val day: DaySelector, val feast: FeastSelector, val action: Action,
        /** For [Action.MOVE]: the first day the feast may be kept (else the next day). */
        val moveTo: DateExpr?,
        val line: Int,
        /** Only for a feast put off its own day by one moved onto it (`displaced`); then never for any other. */
        val displaced: Boolean = false,
    )

    /** Matches the day a feast falls on: its date, and its own day of the temporale (null on a plain weekday). */
    fun interface DaySelector { fun matches(date: LocalDate, day: Liturgy.Observance?): Boolean }

    /** Matches a feast; [moved] when it has already been moved from its own day. */
    fun interface FeastSelector { fun matches(feast: Liturgy.Observance, moved: Boolean): Boolean }

    /** The first [Rule] that fits [feast] falling on [date], whose own day is [day]. */
    fun rule(date: LocalDate, day: Liturgy.Observance?, feast: Liturgy.Observance, moved: Boolean): Rule =
        rules.firstOrNull { !it.displaced && it.day.matches(date, day) && it.feast.matches(feast, moved) }
            ?: error("$source: no [precedence] line fits ${feast.short} on $date")

    /**
     * The first `displaced` [Rule] that fits [feast], put off its own [date] (whose own day is [day]) by a
     * higher feast moved onto it; null if none does, and then the feast is left out.
     */
    fun displaced(date: LocalDate, day: Liturgy.Observance?, feast: Liturgy.Observance): Rule? =
        rules.firstOrNull { it.displaced && it.day.matches(date, day) && it.feast.matches(feast, false) }

    /** A line of `[evensong]`: when [today] and [tomorrow] fit the days kept, Evensong is tomorrow's if [tomorrowWins]. */
    class EvensongRule(val today: DaySelector, val tomorrow: DaySelector, val tomorrowWins: Boolean, val line: Int)

    /**
     * Whether Evensong on [date] is the First Evensong of the next day, [today] and [tomorrow] being the days
     * kept on each (null on a plain weekday). With no fitting line, it is today's.
     */
    fun evensongIsTomorrow(date: LocalDate, today: Liturgy.Observance?, tomorrow: Liturgy.Observance?): Boolean =
        evensongRules.firstOrNull { it.today.matches(date, today) && it.tomorrow.matches(date.plusDays(1), tomorrow) }
            ?.tomorrowWins ?: false

    /** "prayer-book-1928.kal:212", for tracing a decision back to its line. */
    fun where(rule: Rule) = "$source:${rule.line}"

    /** Day-side names used in [rules] that aren't dates: days of the temporale, checked by the tests. */
    var dayNames: Set<String> = emptySet()
        private set

    // --- Dates ----------------------------------------------------------------------------------

    /** A date in the kalendar, found afresh for each year. */
    sealed interface DateExpr {
        fun on(year: Int): LocalDate

        data class Fixed(val month: Int, val day: Int) : DateExpr {
            override fun on(year: Int): LocalDate = LocalDate.of(year, month, 1).let { it.withDayOfMonth(minOf(day, it.lengthOfMonth())) }
        }

        /**
         * The Roman reckoning: [n] days before the Kalends, Nones or Ides of [month], counting both
         * ends (1 is the day itself, 2 the day before, "pridie"). Before the Kalends of March in a leap
         * year, the bissextile day is the 24th, so vj Kal Mar falls on the 25th and the days after it
         * one later, while vij Kal Mar and before keep their dates. Before the Kalends of January the
         * day is in the December of the same year.
         */
        data class Roman(val n: Int, val part: Part, val month: Int) : DateExpr {
            enum class Part { KAL, NON, ID }

            override fun on(year: Int): LocalDate {
                fun at(y: Int): LocalDate {
                    val nones = if (month in setOf(3, 5, 7, 10)) 7 else 5
                    val base = when (part) { Part.KAL -> 1; Part.NON -> nones; Part.ID -> nones + 8 }
                    var d = LocalDate.of(y, month, base).minusDays(n - 1L)
                    if (part == Part.KAL && month == 3 && n >= 7 && d.isLeapYear) d = d.minusDays(1)
                    return d
                }
                return at(year).let { if (it.year < year) at(year + 1) else it }
            }
        }

        /** A movable day by name ([ANCHORS]): "Easter", "Low Sunday", "Advent Sunday". */
        data class Anchor(val name: String) : DateExpr {
            override fun on(year: Int): LocalDate = ANCHORS.getValue(name)(year)
        }

        data class Offset(val base: DateExpr, val days: Int) : DateExpr {
            override fun on(year: Int): LocalDate = base.on(year).plusDays(days.toLong())
        }

        /** The first [dow] after (or before) [base], not counting [base] itself. */
        data class Weekday(val dow: DayOfWeek, val after: Boolean, val base: DateExpr) : DateExpr {
            override fun on(year: Int): LocalDate =
                base.on(year).with(if (after) TemporalAdjusters.next(dow) else TemporalAdjusters.previous(dow))
        }
    }

    companion object {
        /** The movable days a date may be reckoned from, by their names in the temporale. */
        val ANCHORS: Map<String, (Int) -> LocalDate> = buildMap {
            fun easter(name: String, days: Long) = put(name) { y: Int -> MedievalCalendar.easter(y).plusDays(days) }
            easter("Easter", 0); easter("Easter Day", 0)
            easter("Septuagesima", -63); easter("Sexagesima", -56); easter("Quinquagesima", -49)
            easter("Ash Wednesday", -46); easter("Palm Sunday", -7); easter("Maundy Thursday", -3)
            easter("Good Friday", -2); easter("Easter Even", -1); easter("Low Sunday", 7)
            easter("Rogation Sunday", 35); easter("Ascension Day", 39); easter("Whitsunday", 49)
            easter("Trinity Sunday", 56); easter("Corpus Christi", 60)
            put("Advent Sunday") { y: Int -> Liturgy.adventSunday(y) }
        }

        /** Rank words in a kalendar file: the Prayer Book's, then Sarum's, each highest first. */
        val RANKS = mapOf(
            "principal" to Liturgy.Rank.PRINCIPAL_FEAST,
            "greater" to Liturgy.Rank.GREATER_FEAST,
            "sunday" to Liturgy.Rank.SUNDAY,
            "greater-fast" to Liturgy.Rank.GREATER_FAST,
            "lesser" to Liturgy.Rank.LESSER_FEAST,
            "fast" to Liturgy.Rank.FAST,
            "feria" to Liturgy.Rank.FERIA,
            "principal-double" to Liturgy.Rank.PRINCIPAL_DOUBLE,
            "greater-double" to Liturgy.Rank.GREATER_DOUBLE,
            "lesser-double" to Liturgy.Rank.LESSER_DOUBLE,
            "inferior-double" to Liturgy.Rank.INFERIOR_DOUBLE,
            "ix-lessons" to Liturgy.Rank.SIMPLE_IX,
            "iii-lessons" to Liturgy.Rank.SIMPLE_III,
            "memorial" to Liturgy.Rank.COMMEMORATION,
            "ruled-octave-day" to Liturgy.Rank.RULED_OCTAVE_DAY,
            "octave-day" to Liturgy.Rank.OCTAVE_DAY,
        )

        /** Attributes a line of the temporale may carry. */
        private val ATTRIBUTES = setOf(
            "fullName", "week", "weekdays", "ref", "before", "octave", "octave-rulers", "anticipate", "over-sunday",
        )

        // Android's regex (ICU) needs the closing brace escaped, though the JVM's doesn't.
        private val TEMPLATE = Regex("""\{(n|Nth|Wd|week|\d+)\}""")

        val ORDINALS = listOf(
            "", "First", "Second", "Third", "Fourth", "Fifth", "Sixth", "Seventh", "Eighth", "Ninth", "Tenth",
            "Eleventh", "Twelfth", "Thirteenth", "Fourteenth", "Fifteenth", "Sixteenth", "Seventeenth",
            "Eighteenth", "Nineteenth", "Twentieth", "Twenty-first", "Twenty-second", "Twenty-third",
            "Twenty-fourth", "Twenty-fifth", "Twenty-sixth", "Twenty-seventh", "Twenty-eighth",
        )

        private val MONTHS = listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")
        private val WEEKDAYS = mapOf(
            "sun" to DayOfWeek.SUNDAY, "mon" to DayOfWeek.MONDAY, "tue" to DayOfWeek.TUESDAY,
            "wed" to DayOfWeek.WEDNESDAY, "thu" to DayOfWeek.THURSDAY, "fri" to DayOfWeek.FRIDAY,
            "sat" to DayOfWeek.SATURDAY,
        )

        private fun month(s: String) = MONTHS.indexOf(s.lowercase().take(3)).takeIf { it >= 0 && s.length >= 3 }?.plus(1)

        /** i, ij, iij, iiij, iv, v, vj ... xix; "prid" is 2. Null if not a numeral. */
        fun numeral(s: String): Int? {
            val w = s.lowercase().removeSuffix(".")
            if (w == "prid" || w == "pridie") return 2
            if (!w.matches(Regex("[ivxlj]+"))) return null
            val value = mapOf('i' to 1, 'v' to 5, 'x' to 10, 'l' to 50)
            var total = 0
            var prev = 0
            for (c in w.replace('j', 'i').reversed()) {
                val x = value.getValue(c)
                if (x < prev) total -= x else { total += x; prev = x }
            }
            return total
        }

        /**
         * The days of a temporale line: comma-separated, each a date, a span (`Easter-6..Easter-4`), a
         * weekday in a span (`Sun in Jan 2..Jan 5`) or a series (`Sun 2..4 from Advent Sunday`).
         */
        fun whens(s: String): List<When> {
            val parts = s.split(Regex("""\s+except\s+"""))
            if (parts.size > 2) throw IllegalArgumentException("more than one 'except'")
            if (parts.size == 2) return listOf(When.Except(whens(parts[0]), whens(parts[1])))
            return items(s)
        }

        private fun items(s: String): List<When> = s.split(',').map { it.trim() }.map { item ->
            WEEKDAYS[item.lowercase()]?.let { return@map When.Every(it) }
            Regex("""^(\w+)\s+(\d+)\.\.(\d+)\s+(after|from)\s+(.+)$""").matchEntire(item)?.let { m ->
                val dow = WEEKDAYS[m.groupValues[1].lowercase().take(3)] ?: throw IllegalArgumentException("not a weekday: '${m.groupValues[1]}'")
                val base = date(m.groupValues[5]) ?: throw IllegalArgumentException("not a date: '${m.groupValues[5]}'")
                return@map When.Series(dow, m.groupValues[2].toInt(), m.groupValues[3].toInt(), m.groupValues[4] == "from", base)
            }
            fun span(t: String): When.Span {
                val (a, b) = t.split("..", limit = 2).map { date(it) ?: throw IllegalArgumentException("not a date: '${it.trim()}'") }
                return When.Span(a, b)
            }
            Regex("""^(\w+)\s+in\s+(.+\.\..+)$""").matchEntire(item)?.let { m ->
                val dow = WEEKDAYS[m.groupValues[1].lowercase().take(3)] ?: throw IllegalArgumentException("not a weekday: '${m.groupValues[1]}'")
                return@map When.WeekdayIn(dow, span(m.groupValues[2]))
            }
            if (".." in item) span(item) else When.On(date(item) ?: throw IllegalArgumentException("not a date: '$item'"))
        }

        /** A [DateExpr], or null if [s] isn't one. */
        fun date(s: String): DateExpr? {
            val t = s.trim()
            Regex("""^(.+?)\s*([+-])\s*(\d+)$""").matchEntire(t)?.let { m ->
                val base = date(m.groupValues[1]) ?: return null
                val n = m.groupValues[3].toInt()
                return DateExpr.Offset(base, if (m.groupValues[2] == "-") -n else n)
            }
            Regex("""^(\w+)\s+(after|before)\s+(.+)$""", RegexOption.IGNORE_CASE).matchEntire(t)?.let { m ->
                val dow = WEEKDAYS[m.groupValues[1].lowercase().take(3)]
                val base = date(m.groupValues[3])
                if (dow != null && base != null) {
                    return DateExpr.Weekday(dow, m.groupValues[2].equals("after", true), base)
                }
            }
            Regex("""^([A-Za-z]+)\.?\s+(\d{1,2})$""").matchEntire(t)?.let { m ->
                val mo = month(m.groupValues[1]) ?: return null
                val d = m.groupValues[2].toInt()
                require(d in 1..LocalDate.of(2000, mo, 1).lengthOfMonth()) { "no such day: $t" }
                return DateExpr.Fixed(mo, d)
            }
            Regex("""^(?:([A-Za-z]+)\.?\s+)?(Kal|Non|Id)[a-z]*[.’']?\s+([A-Za-z]+)\.?$""", RegexOption.IGNORE_CASE)
                .matchEntire(t)?.let { m ->
                    val n = if (m.groupValues[1].isEmpty()) 1 else numeral(m.groupValues[1]) ?: return null
                    val mo = month(m.groupValues[3]) ?: return null
                    val part = DateExpr.Roman.Part.valueOf(m.groupValues[2].uppercase())
                    return DateExpr.Roman(n, part, mo)
                }
            if (t in ANCHORS) return DateExpr.Anchor(t)
            return null
        }

        // --- Parsing ----------------------------------------------------------------------------

        fun load(resource: String): KalendarFile {
            val text = KalendarFile::class.java.getResourceAsStream(resource)?.bufferedReader()?.use { it.readText() }
                ?: error("missing resource $resource")
            return parse(text, resource.substringAfterLast('/'))
        }

        fun parse(text: String, source: String): KalendarFile {
            class Line(val n: Int, val text: String)
            val sections = mutableMapOf<String, MutableList<Line>>()
            var section: String? = null
            text.lines().forEachIndexed { i, raw ->
                val s = raw.substringBefore('#').trim()
                if (s.isEmpty()) return@forEachIndexed
                Regex("""^\[(\w+)\]$""").matchEntire(s)?.let { section = it.groupValues[1]; return@forEachIndexed }
                val name = section ?: throw IllegalArgumentException("$source:${i + 1}: before any [section]")
                sections.getOrPut(name) { mutableListOf() } += Line(i + 1, s)
            }
            fun fail(line: Line, msg: String): Nothing = throw IllegalArgumentException("$source:${line.n}: $msg")
            sections.keys.firstOrNull { it !in setOf("temporale", "weekdays", "fasts", "discipline", "sanctorale", "notes", "classes", "groups", "precedence", "occurrence", "concurrence", "evensong") }?.let {
                throw IllegalArgumentException("$source: unknown section [$it]")
            }
            fun whensOf(cell: String, line: Line) = runCatching { whens(cell) }.getOrElse { fail(line, it.message ?: "bad date") }
            fun templates(texts: List<String>, series: Boolean, line: Line) {
                for (t in texts) for (m in Regex("""\{([^}]*)\}""").findAll(t)) {
                    val k = m.groupValues[1]
                    if (!TEMPLATE.matches(m.value)) fail(line, "unknown template {$k}")
                    if ((k == "n" || k == "Nth") && !series) fail(line, "{$k} needs a series (Sun 2..4 after ...)")
                }
            }

            /** The one attribute a weekday or a saint's day may carry: `fullName=...` (the whole cell). */
            fun fullName(cell: String?, line: Line): String? {
                if (cell.isNullOrEmpty()) return null
                val (k, v) = (cell.split('=', limit = 2).map { it.trim() } + "").take(2)
                if (k != "fullName" || v.isEmpty()) fail(line, "expected 'fullName=...', not '$cell'")
                return v
            }

            val temporale = sections["temporale"].orEmpty().map { line ->
                val f = line.text.split('|').map { it.trim() }
                if (f.size !in 4..5) fail(line, "expected 'when | rank | short | name [| attributes]'")
                val dates = whensOf(f[0], line)
                val rank = RANKS[f[1]] ?: fail(line, "unknown rank '${f[1]}' (${RANKS.keys.joinToString()})")
                val attrs = if (f.size < 5) emptyMap() else f[4].split(';').map { it.trim() }.filter { it.isNotEmpty() }
                    .associate { a ->
                        val (k, v) = (a.split('=', limit = 2).map { it.trim() } + "").take(2)
                        if (k !in ATTRIBUTES) fail(line, "unknown attribute '$k' (${ATTRIBUTES.joinToString()})")
                        k to v
                    }
                templates(listOf(f[2], f[3]) + attrs.values, dates.any { it is When.Series }, line)
                attrs["octave-rulers"]?.let { r ->
                    if (OctaveRulers.of(r) == null) fail(line, "octave-rulers is ${OctaveRulers.entries.joinToString(" | ") { it.word }}, not '$r'")
                    if ("octave" !in attrs) fail(line, "octave-rulers without octave")
                }
                val before = attrs["before"]?.let { date(it) ?: fail(line, "not a date: '$it'") }
                TemporaleLine(dates, rank, f[2], f[3], attrs, before, line.n)
            }
            val weekdays = sections["weekdays"].orEmpty().map { line ->
                val f = line.text.split('|').map { it.trim() }
                if (f.size !in 3..4) fail(line, "expected 'when | short | name [| fullName=...]'")
                val dates = whensOf(f[0], line)
                templates(f.drop(1), dates.any { it is When.Series }, line)
                WeekdayLine(dates, f[1], f[2], fullName(f.getOrNull(3), line), line.n)
            }
            val fasts = sections["fasts"].orEmpty().map { line ->
                val f = line.text.split('|').map { it.trim() }
                if (f.size !in 4..5) fail(line, "expected 'when | rank | short | name [| anticipate; memory]'")
                val dates = whensOf(f[0], line)
                val rank = RANKS[f[1]] ?: fail(line, "unknown rank '${f[1]}' (${RANKS.keys.joinToString()})")
                if (rank != Liturgy.Rank.FAST && rank != Liturgy.Rank.GREATER_FAST) fail(line, "a fast is 'fast' or 'greater-fast'")
                val attrs = f.getOrNull(4).orEmpty().split(';').map { it.trim() }.filter { it.isNotEmpty() }
                attrs.firstOrNull { it != "anticipate" && it != "memory" }?.let { fail(line, "unknown attribute '$it' (anticipate, memory)") }
                templates(f.drop(2).take(2), series = false, line)
                FastLine(dates, rank, f[2], f[3], line.n, "anticipate" in attrs, "memory" in attrs)
            }
            val discipline = sections["discipline"].orEmpty().map { line ->
                val f = line.text.split('|').map { it.trim() }
                if (f.size !in 3..4 || f[2].isEmpty()) fail(line, "expected 'when | fast or abstinence | name [| anticipate]'")
                val kind = Abstain.entries.firstOrNull { it.word == f[1] }
                    ?: fail(line, "expected ${Abstain.entries.joinToString(" or ") { it.word }}, not '${f[1]}'")
                val attrs = f.getOrNull(3).orEmpty().split(';').map { it.trim() }.filter { it.isNotEmpty() }
                attrs.firstOrNull { it != "anticipate" }?.let { fail(line, "unknown attribute '$it' (anticipate)") }
                DisciplineLine(whensOf(f[0], line), kind, f[2], line.n, "anticipate" in attrs)
            }

            val feasts = sections["sanctorale"].orEmpty().map { line ->
                val f = line.text.split('|').map { it.trim() }
                if (f.size !in 4..5) fail(line, "expected 'when | rank | short | name [| fullName=...]'")
                val date = runCatching { date(f[0]) }.getOrElse { fail(line, it.message ?: "bad date") }
                    ?: fail(line, "not a date: '${f[0]}'")
                val rank = RANKS[f[1]] ?: fail(line, "unknown rank '${f[1]}' (${RANKS.keys.joinToString()})")
                if (f[2].length > Liturgy.SHORT_MAX) fail(line, "short '${f[2]}' is over ${Liturgy.SHORT_MAX} letters")
                // Attributes, separated by ';': fullName=..., rulers, octave[=...], octave-rulers=...
                var fullName: String? = null
                var rulers = false
                var octave: String? = null
                var octaveRulers: OctaveRulers? = null
                f.getOrNull(4)?.split(';')?.map { it.trim() }?.filter { it.isNotEmpty() }?.forEach { a ->
                    val (k, v) = (a.split('=', limit = 2).map { it.trim() } + "").take(2)
                    when {
                        k == "fullName" && v.isNotEmpty() -> fullName = v
                        k == "rulers" && v.isEmpty() -> rulers = true
                        k == "octave" -> octave = v
                        k == "octave-rulers" -> octaveRulers = OctaveRulers.of(v)
                            ?: fail(line, "octave-rulers is ${OctaveRulers.entries.joinToString(" | ") { it.word }}, not '$v'")
                        else -> fail(line, "unknown attribute '$a' (fullName=..., rulers, octave, octave-rulers=...)")
                    }
                }
                if (octaveRulers != null && octave == null) fail(line, "octave-rulers without octave")
                Feast(date, rank, f[2], f[3], line.n, fullName, rulers, octave, octaveRulers)
            }
            val notes = sections["notes"].orEmpty().map { line ->
                val f = line.text.split('|').map { it.trim() }
                if (f.size != 2 || f[1].isEmpty()) fail(line, "expected 'when | note'")
                val date = runCatching { date(f[0]) }.getOrElse { fail(line, it.message ?: "bad date") }
                    ?: fail(line, "not a date: '${f[0]}'")
                Note(date, f[1], line.n)
            }
            val shorts = feasts.map { it.short }.toSet()
            val dayNames = mutableSetOf<String>()

            fun span(s: String, line: Line): DaySelector {
                val (a, b) = s.split("..", limit = 2).map { date(it) ?: fail(line, "not a date: '${it.trim()}'") }
                return DaySelector { d, _ ->
                    val from = a.on(d.year)
                    val to = b.on(d.year)
                    if (!from.isAfter(to)) !d.isBefore(from) && !d.isAfter(to) else !d.isBefore(from) || !d.isAfter(to)
                }
            }

            val classTable = ClassTable(sections["classes"].orEmpty().map { line ->
                val f = line.text.split('|').map { it.trim() }
                if (f.size !in 2..4) fail(line, "expected 'when | class [| first unoccupied | last unoccupied] [| history=...; book=...]'")
                val c = Liturgy.DayClass.BY_WORD[f[1]]
                    ?: fail(line, "unknown class '${f[1]}' (${Liturgy.DayClass.BY_WORD.keys.joinToString()})")
                val pick = when (f.getOrNull(2).orEmpty()) {
                    "" -> null
                    "first unoccupied" -> Pick.FIRST_UNOCCUPIED
                    "last unoccupied" -> Pick.LAST_UNOCCUPIED
                    else -> fail(line, "expected 'first unoccupied' or 'last unoccupied', not '${f[2]}'")
                }
                var history: String? = null
                var book: String? = null
                f.getOrNull(3)?.split(';')?.map { it.trim() }?.filter { it.isNotEmpty() }?.forEach { a ->
                    val (k, v) = (a.split('=', limit = 2).map { it.trim() } + "").take(2)
                    when {
                        k == "history" && v.isNotEmpty() -> history = v
                        k == "book" && v.isNotEmpty() -> book = v
                        else -> fail(line, "unknown attribute '$a' (history=..., book=...)")
                    }
                }
                if (book != null && history == null) fail(line, "book without history")
                ClassLine(whensOf(f[0], line), c, pick, history?.let { History(it, book) })
            })

            val groups = mutableMapOf<String, DaySelector>()
            fun term(s: String, line: Line): DaySelector = when {
                s == "*" -> DaySelector { _, _ -> true }
                s in groups -> groups.getValue(s)
                s in Liturgy.DayClass.BY_WORD -> Liturgy.DayClass.BY_WORD.getValue(s).let { c -> DaySelector { d, _ -> classTable.of(d) == c } }
                s in RANKS -> RANKS.getValue(s).let { r -> DaySelector { _, o -> o?.rank == r } }
                ".." in s -> span(s, line)
                else -> date(s)?.let { e -> DaySelector { d, _ -> d == e.on(d.year) } }
                    ?: DaySelector { _, o -> o != null && (o.short == s || o.name == s || o.fullName == s) }.also { dayNames += s }
            }
            /** Alternatives separated by commas; "X in Y" is both. */
            fun days(cell: String, line: Line): DaySelector {
                val alts = cell.split(',').map { it.trim() }.filter { it.isNotEmpty() }.map { alt ->
                    val both = alt.split(Regex("""\s+in\s+"""), limit = 2)
                    if (both.size == 2) {
                        val a = term(both[0], line)
                        val b = term(both[1], line)
                        DaySelector { d, o -> a.matches(d, o) && b.matches(d, o) }
                    } else {
                        term(alt, line)
                    }
                }
                if (alts.isEmpty()) fail(line, "no day given")
                return DaySelector { d, o -> alts.any { it.matches(d, o) } }
            }
            fun feastsOf(cell: String, line: Line): FeastSelector {
                val alts = cell.split(',').map { it.trim() }.filter { it.isNotEmpty() }.map { alt ->
                    val movedOnly = alt == "moved" || alt.startsWith("moved ")
                    val s = if (movedOnly) alt.removePrefix("moved").trim() else alt
                    val higher = s.removeSuffix(" or higher").takeIf { it != s }
                    val base: (Liturgy.Observance) -> Boolean = when {
                        s.isEmpty() || s == "*" -> { _ -> true }
                        higher != null -> RANKS[higher]?.let { r -> { o: Liturgy.Observance -> o.rank!!.weight >= r.weight } }
                            ?: fail(line, "no rank '$higher'")
                        s in RANKS -> RANKS.getValue(s).let { r -> { o -> o.rank == r } }
                        s in shorts -> { o -> o.short == s }
                        else -> fail(line, "no feast or rank '$s' in [sanctorale]")
                    }
                    FeastSelector { o, moved -> (!movedOnly || moved) && base(o) }
                }
                if (alts.isEmpty()) fail(line, "no feast given")
                return FeastSelector { o, moved -> alts.any { it.matches(o, moved) } }
            }

            for (line in sections["groups"].orEmpty()) {
                val (name, list) = line.text.split('=', limit = 2).map { it.trim() }
                    .takeIf { it.size == 2 } ?: fail(line, "expected 'name = day, day, ...'")
                groups[name] = days(list, line)
            }

            val rules = sections["precedence"].orEmpty().map { line ->
                val f = line.text.split('|').map { it.trim() }
                if (f.size != 3) fail(line, "expected 'the day | the feast | then'")
                val words = f[2].split(Regex("""\s+"""), limit = 3)
                val action = when (words[0]) {
                    "feast" -> Action.FEAST
                    "both" -> Action.BOTH
                    "omit" -> Action.OMIT
                    "commemorate" -> Action.COMMEMORATE
                    "move" -> Action.MOVE
                    else -> fail(line, "unknown action '${f[2]}'")
                }
                val moveTo = when {
                    action != Action.MOVE || words.size == 1 -> null
                    words[1] == "to" && words.size == 3 -> date(words[2]) ?: fail(line, "not a date: '${words[2]}'")
                    else -> fail(line, "expected 'move' or 'move to <date>'")
                }
                if (action != Action.MOVE && words.size > 1) fail(line, "unexpected '${f[2]}'")
                val displaced = f[1] == "displaced" || f[1].startsWith("displaced ")
                if (displaced && (action == Action.FEAST || action == Action.BOTH)) {
                    fail(line, "a displaced feast is moved, commemorated or omitted")
                }
                val feast = if (displaced) feastsOf(f[1].removePrefix("displaced").trim().ifEmpty { "*" }, line) else feastsOf(f[1], line)
                Rule(days(f[0], line), feast, action, moveTo, line.n, displaced)
            }
            // [occurrence] and [concurrence]: a header line `B | class | class ...` naming the columns, a row per class
            // `class | code | code ...` (codes 1-8 or 1-3, or - for a blank cell), and lines `the day | A | B | code [to
            // date]` read before the grid. A heading may be several classes, `lesser-sunday, inferior-sunday`.
            fun table(name: String, codes: IntRange, translations: Boolean): Table? = sections[name]?.let { lines ->
                val classes = Liturgy.DayClass.BY_WORD
                fun classOf(s: String, line: Line) = classes[s] ?: fail(line, "unknown class '$s' (${classes.keys.joinToString()})")
                fun heading(s: String, line: Line) = s.split(',').map { classOf(it.trim(), line) }
                fun isHeading(s: String) = s.split(',').all { it.trim() in classes }
                /** The feasts of the sanctorale on [date], as claimants (for `followed by`). */
                fun feastsOn(date: LocalDate): List<Claim> = feasts.filter { it.rank != Liturgy.Rank.COMMEMORATION && it.date.on(date.year) == date }
                    .map { f -> Liturgy.Observance(f.fullName ?: f.name, f.short, f.rank, Liturgy.Kind.SANCTORAL, rulers = f.rulers) }
                    .map { o -> Claim(o, Liturgy.feastClass(o), ClaimKind.FEAST) }
                fun item(s: String, line: Line): (Claim) -> Boolean {
                    val higher = s.removeSuffix(" or higher").takeIf { it != s }
                    return when {
                        s.isEmpty() || s == "*" -> { _ -> true }
                        higher != null -> classOf(higher, line).let { c -> { x -> x.dayClass != null && x.dayClass.ordinal <= c.ordinal } }
                        s in classes -> classes.getValue(s).let { c -> { x -> x.dayClass == c } }
                        s in shorts -> { x -> x.observance?.short == s }
                        else -> fail(line, "no class or feast '$s'")
                    }
                }
                /** Alternatives separated by commas, each `[moved] item [followed by item]`. */
                fun claimsOf(cell: String, line: Line): ClaimSelector {
                    val alts = cell.split(',').map { it.trim() }.filter { it.isNotEmpty() }.map { alt ->
                        val movedOnly = alt == "moved" || alt.startsWith("moved ")
                        val parts = alt.removePrefix("moved").trim().split(Regex("""\s+followed by\s+"""), limit = 2)
                        val base = item(parts[0], line)
                        val next = parts.getOrNull(1)?.let { item(it, line) }
                        ClaimSelector { d, c -> (!movedOnly || c.moved) && base(c) && (next == null || feastsOn(d.plusDays(1)).any(next)) }
                    }
                    if (alts.isEmpty()) fail(line, "nothing given")
                    return ClaimSelector { d, c -> alts.any { it.matches(d, c) } }
                }
                fun cell(s: String, line: Line): Cell? {
                    if (s == "-") return null
                    val m = Regex("""^(\d)(?:\s+to\s+(.+))?$""").matchEntire(s)?.takeIf { it.groupValues[1].toInt() in codes }
                        ?: fail(line, "expected a code ${codes.first}-${codes.last}, or -, not '$s'")
                    val code = m.groupValues[1].toInt()
                    val to = m.groupValues[2].takeIf { it.isNotEmpty() }?.let { date(it) ?: fail(line, "not a date: '$it'") }
                    if (to != null && (!translations || code !in setOf(1, 6, 7))) fail(line, "only a translation (1, 6, 7) has 'to'")
                    return Cell(code, to, line.n)
                }
                var columns: List<List<Liturgy.DayClass>>? = null
                val grid = mutableMapOf<Liturgy.DayClass, Map<Liturgy.DayClass, Cell>>()
                val overrides = mutableListOf<TableLine>()
                for (line in lines) {
                    val f = line.text.split('|').map { it.trim() }
                    when {
                        f[0] == "B" -> columns = f.drop(1).map { heading(it, line) }
                        isHeading(f[0]) && f.size > 4 -> {
                            val cols = columns ?: fail(line, "a row before the 'B | ...' line naming the columns")
                            if (f.size - 1 != cols.size) fail(line, "expected ${cols.size} cells, as the columns")
                            val cells = cols.zip(f.drop(1)).flatMap { (cs, s) -> cell(s, line)?.let { c -> cs.map { it to c } }.orEmpty() }.toMap()
                            for (row in heading(f[0], line)) {
                                if (row in grid) fail(line, "a second row for ${row.word}")
                                grid[row] = cells
                            }
                        }
                        f.size == 4 -> overrides += TableLine(days(f[0], line), claimsOf(f[1], line), claimsOf(f[2], line),
                            cell(f[3], line) ?: fail(line, "a line needs a code"))
                        else -> fail(line, "expected 'B | class ...', 'class | code ...' or 'the day | A | B | code'")
                    }
                }
                Table(grid, overrides, grid.keys.toSet(), columns.orEmpty().flatten().toSet())
            }
            val occurrence = table("occurrence", 1..8, translations = true)
            val concurrence = table("concurrence", 1..3, translations = false)
            if (rules.isEmpty() && occurrence == null) throw IllegalArgumentException("$source: no [precedence] or [occurrence]")

            val evensong = sections["evensong"].orEmpty().map { line ->
                val f = line.text.split('|').map { it.trim() }
                if (f.size != 3) fail(line, "expected 'today | tomorrow | then'")
                val tomorrowWins = when (f[2]) {
                    "today" -> false
                    "tomorrow" -> true
                    else -> fail(line, "expected 'today' or 'tomorrow', not '${f[2]}'")
                }
                EvensongRule(days(f[0], line), days(f[1], line), tomorrowWins, line.n)
            }

            return KalendarFile(source, feasts, rules, temporale, weekdays, fasts, evensong, notes, classTable, occurrence, concurrence, discipline)
                .also { it.dayNames = dayNames }
        }
    }
}
