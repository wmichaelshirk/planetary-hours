package dev.shirk.planetaryhours

import java.time.DayOfWeek
import java.time.LocalDate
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
 * - `[sanctorale]` `when | rank | short | name [| fullName=...]`, one feast per line.
 *
 * Everywhere, `name` is what the watch face shows and `fullName` (else `name`) the full title.
 * - `[fasts]` `when | rank | short | name`: days of fasting or abstinence with no line of their own in the
 *   temporale (`Fri except Dec 25..Jan 6`), kept beside whatever the day keeps.
 * - `[groups]` `name = day, day, ...`, names for sets of days used in the precedence table.
 * - `[precedence]` `the day | the feast | then`, read top to bottom, the first fitting line deciding.
 * - `[evensong]` `today | tomorrow | then`: whose Evensong it is, today's (`today`) or tomorrow's First
 *   Evensong (`tomorrow`), by the days kept; the first fitting line decides, and with none it is today's.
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
) {
    /** A saint's day; [name] is its phrase on the watch face, [fullName] its full title if not [name]. */
    class Feast(
        val date: DateExpr, val rank: Liturgy.Rank, val short: String, val name: String, val line: Int,
        val fullName: String? = null,
    )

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

    private class FastLine(val dates: List<When>, val rank: Liturgy.Rank, val short: String, val name: String, val line: Int)

    /** A day of fasting or abstinence from `[fasts]`. */
    class FastDay(val rank: Liturgy.Rank, val short: String, val name: String, val line: Int)

    /**
     * A day of the temporale in a given year, its templates filled in. [name] is the phrase for the watch
     * face and [fullName] the full title (the `fullName` attribute, else [name]); either may still hold
     * `{week}`, the week of the Sunday before. [week] is how the week it heads is called on the face
     * ("Advent ij"), and [weekdays] how its weekdays read after their own name ("after Advent ij"); [ref] is
     * how their full names refer to it ("Monday after [ref]"). It [headsWeek] if it is a Sunday or has a `ref`.
     */
    class TemporalEntry(
        val rank: Liturgy.Rank, val short: String, val name: String, val fullName: String,
        val week: String, val weekdays: String, val ref: String, val headsWeek: Boolean,
        val line: Int,
    )

    /** A named weekday from `[weekdays]` or an octave: [name] for the watch face, [fullName] in full. */
    class WeekdayName(val short: String, val name: String, val fullName: String)

    private val temporaleYears = ConcurrentHashMap<Pair<Int, Boolean>, Map<LocalDate, TemporalEntry>>()
    private val weekdayYears = ConcurrentHashMap<Pair<Int, Boolean>, Map<LocalDate, WeekdayName>>()
    private val fastYears = ConcurrentHashMap<Int, Map<LocalDate, FastDay>>()

    /** The fast `[fasts]` gives [date], if any (the first line that covers it). */
    fun fast(date: LocalDate): FastDay? = fastYears.getOrPut(date.year) {
        val out = HashMap<LocalDate, FastDay>()
        for (l in fastLines) for (w in l.dates) for ((d, _) in w.days(date.year)) {
            if (d.year != date.year || d in out) continue
            out[d] = FastDay(l.rank, fill(l.short, d, null, true, l.line), fill(l.name, d, null, true, l.line), l.line)
        }
        out
    }[date]

    /** The temporale of [year]: each date with a day of its own. */
    fun temporale(year: Int, finalJ: Boolean): Map<LocalDate, TemporalEntry> = temporaleYears.getOrPut(year to finalJ) {
        val out = HashMap<LocalDate, TemporalEntry>()
        for (l in temporaleLines) {
            for (w in l.dates) for ((date, n) in w.days(year)) {
                if (date.year != year) continue
                if (l.before != null && !date.isBefore(l.before.on(date.year))) continue
                val held = out[date]
                if (held != null && held.rank.weight >= l.rank.weight) continue
                fun fill(t: String) = fill(t, date, n, finalJ, l.line)
                val short = fill(l.short)
                val name = fill(l.name)
                val fullName = l.attrs["fullName"]?.let(::fill) ?: name
                val week = l.attrs["week"]?.let(::fill) ?: short
                out[date] = TemporalEntry(
                    l.rank, short, name, fullName, week,
                    l.attrs["weekdays"]?.let(::fill) ?: "after $week",
                    l.attrs["ref"]?.let(::fill) ?: fullName.replaceFirst(Regex("^The "), "the "),
                    date.dayOfWeek == DayOfWeek.SUNDAY || "ref" in l.attrs,
                    l.line,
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
    )

    /** Matches the day a feast falls on: its date, and its own day of the temporale (null on a plain weekday). */
    fun interface DaySelector { fun matches(date: LocalDate, day: Liturgy.Observance?): Boolean }

    /** Matches a feast; [moved] when it has already been moved from its own day. */
    fun interface FeastSelector { fun matches(feast: Liturgy.Observance, moved: Boolean): Boolean }

    /** The first [Rule] that fits [feast] falling on [date], whose own day is [day]. */
    fun rule(date: LocalDate, day: Liturgy.Observance?, feast: Liturgy.Observance, moved: Boolean): Rule =
        rules.firstOrNull { it.day.matches(date, day) && it.feast.matches(feast, moved) }
            ?: error("$source: no [precedence] line fits ${feast.short} on $date")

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

        /** Rank words in a kalendar file, highest first. */
        val RANKS = mapOf(
            "principal" to Liturgy.Rank.PRINCIPAL_FEAST,
            "greater" to Liturgy.Rank.GREATER_FEAST,
            "sunday" to Liturgy.Rank.SUNDAY,
            "greater-fast" to Liturgy.Rank.GREATER_FAST,
            "lesser" to Liturgy.Rank.LESSER_FEAST,
            "fast" to Liturgy.Rank.FAST,
            "rubric" to Liturgy.Rank.RUBRIC,
            "feria" to Liturgy.Rank.FERIA,
        )

        /** Attributes a line of the temporale may carry. */
        private val ATTRIBUTES = setOf("fullName", "week", "weekdays", "ref", "before", "octave")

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
            sections.keys.firstOrNull { it !in setOf("temporale", "weekdays", "fasts", "sanctorale", "groups", "precedence", "evensong") }?.let {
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
                if (f.size != 4) fail(line, "expected 'when | rank | short | name'")
                val dates = whensOf(f[0], line)
                val rank = RANKS[f[1]] ?: fail(line, "unknown rank '${f[1]}' (${RANKS.keys.joinToString()})")
                if (rank != Liturgy.Rank.FAST && rank != Liturgy.Rank.GREATER_FAST) fail(line, "a fast is 'fast' or 'greater-fast'")
                templates(f.drop(2), series = false, line)
                FastLine(dates, rank, f[2], f[3], line.n)
            }

            val feasts = sections["sanctorale"].orEmpty().map { line ->
                val f = line.text.split('|').map { it.trim() }
                if (f.size !in 4..5) fail(line, "expected 'when | rank | short | name [| fullName=...]'")
                val date = runCatching { date(f[0]) }.getOrElse { fail(line, it.message ?: "bad date") }
                    ?: fail(line, "not a date: '${f[0]}'")
                val rank = RANKS[f[1]] ?: fail(line, "unknown rank '${f[1]}' (${RANKS.keys.joinToString()})")
                if (f[2].length > Liturgy.SHORT_MAX) fail(line, "short '${f[2]}' is over ${Liturgy.SHORT_MAX} letters")
                Feast(date, rank, f[2], f[3], line.n, fullName(f.getOrNull(4), line))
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

            val groups = mutableMapOf<String, DaySelector>()
            fun term(s: String, line: Line): DaySelector = when {
                s == "*" -> DaySelector { _, _ -> true }
                s in groups -> groups.getValue(s)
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
                    val base: (Liturgy.Observance) -> Boolean = when {
                        s.isEmpty() || s == "*" -> { _ -> true }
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
                Rule(days(f[0], line), feastsOf(f[1], line), action, moveTo, line.n)
            }
            if (rules.isEmpty()) throw IllegalArgumentException("$source: no [precedence]")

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

            return KalendarFile(source, feasts, rules, temporale, weekdays, fasts, evensong).also { it.dayNames = dayNames }
        }
    }
}
