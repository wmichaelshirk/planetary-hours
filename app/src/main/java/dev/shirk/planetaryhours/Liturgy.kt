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
 * table of saints' days ([SarumKalendar], [PrayerBookKalendar]). Both rites share one temporale, named
 * as in the 1928 Prayer Book: the Sundays run "after the Epiphany" and "after Easter" from the first
 * Sunday following (not Sarum's "after the Octave"), and the Ember, Rogation and fast days are the
 * same. Only which feasts a day admits differs by rite. Corpus Christi is the 1928 book's
 * "Thanksgiving for the Institution of Holy Communion" (p. 678). Christmas Day, St Stephen, St John,
 * the Innocents, the Circumcision and the Epiphany are fixed but belong to the temporale: each takes
 * its whole day, and a Sunday falling on one is not kept or commemorated.
 * Each temporal day says which feasts
 * it admits. A feast it doesn't admit is transferred to the next free weekday if its rank is high
 * enough ([Rank.transferable]: Sarum feasts of nine lessons and above, Prayer Book red-letter days);
 * otherwise it is only commemorated (Sarum) or outranked (Prayer Book).
 *
 * **Sarum**, after the General Rubrics in Pearson's *Sarum Missal in English* (1868):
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
 * **Prayer Book**, after Table V of the 1928 book ("When two Holy-days fall upon the same day"):
 * red-letter days are kept on any Sunday except those of Advent and Lent, Septuagesima to
 * Quinquagesima (where only the Purification wins), Palm Sunday to Low Sunday, Whitsunday and
 * Trinity Sunday. A displaced red-letter day goes to the next free weekday, except St Andrew on
 * Advent Sunday (to the Tuesday), anything between Palm Sunday and Low Sunday (to the Tuesday after
 * Low Sunday) and St Barnabas between Whitsunday and Trinity (to the Tuesday after Trinity).
 * Black-letter days give way to every Sunday and holy day.
 *
 * This is a simplified form of the Sarum *Pica*, not the whole of it: concurrence (first and
 * second vespers) and the finer distinctions between doubles of equal rank are not modelled.
 */
object Liturgy {

    enum class Rite { SARUM, PRAYER_BOOK }

    /** Rank of a fixed feast. Sarum ranks first, then the Prayer Book's two. */
    enum class Rank(val weight: Int) {
        PRINCIPAL_DOUBLE(70), GREATER_DOUBLE(60), LESSER_DOUBLE(50), INFERIOR_DOUBLE(40),
        SIMPLE_IX(30), SIMPLE_III(20), COMMEMORATION(10),
        RED_LETTER(60), BLACK_LETTER(20);

        /** Moved to another day when impeded, rather than only commemorated. */
        val transferable: Boolean get() = weight >= SIMPLE_IX.weight
    }

    enum class Kind { TEMPORAL, SANCTORAL }

    /**
     * A named day. [name] is the full English name; [short] is the form for the watch face's
     * curved Kalendar line (at most [SHORT_MAX] characters). [origin] is a fixed feast's own date.
     */
    data class Observance(
        val name: String,
        val short: String,
        val rank: Rank?,
        val kind: Kind,
        val origin: MonthDay? = null,
    )

    /** What [date] keeps: [observance] (null on a plain feria) plus anything commemorated. */
    data class LiturgicalDay(
        val date: LocalDate,
        val observance: Observance?,
        val commemorations: List<Observance> = emptyList(),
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
     * as two [halves] either side of the XII.
     */
    data class TemporalDay(val name: String, val short: String, val face: String, val degree: Degree) {
        val halves: Pair<String, String> get() = halve(face)
    }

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
     * The temporale alone for [date], ignoring the sanctorale. Every day has a name: a plain weekday is
     * named after the Sunday (or Ash Wednesday, Trinity Sunday) before it, "Monday after the Second Sunday
     * in Advent", and those in the octaves of Christmas, the Epiphany and the Ascension by the octave, which
     * outranks the Sunday within it (the Prayer Book's proper prefaces run "seven days after" too): "Monday
     * in the Octave of the Epiphany". January 2-5 keep the Second Sunday after Christmas: "Monday in
     * Christmas ij".
     */
    fun temporale(date: LocalDate, rite: Rite, finalJ: Boolean = true): TemporalDay {
        val t = temporal(date, rite, finalJ)
        t.observance?.let { o ->
            val degree = when {
                t.principal -> Degree.PRINCIPAL
                date.dayOfWeek == DayOfWeek.SUNDAY -> Degree.SUNDAY
                else -> Degree.OBSERVANCE
            }
            // Ember days say which week they fall in ("Ember Wednesday in Advent iij"); Whitsun's already do.
            val face = if (o.name.startsWith("Ember ") && !o.name.endsWith("Whitsun Week")) {
                val sunday = date.with(TemporalAdjusters.previous(DayOfWeek.SUNDAY))
                "${o.short} in ${temporal(sunday, rite, finalJ).week!!}"
            } else {
                t.face ?: o.short
            }
            return TemporalDay(o.name, o.short, face, degree)
        }
        val wd = WEEKDAYS[date.dayOfWeek.value % 7]
        // January 2-5 take the Second Sunday after Christmas, whether or not it falls that year.
        if (date.monthValue == 1 && date.dayOfMonth in 2..5) {
            return TemporalDay("$wd in the Second Week after Christmas", wd,
                "$wd in Christmas ${MedievalCalendar.numeral(2, finalJ)}", Degree.FERIA)
        }
        // The octave days themselves (the Circumcision for Christmas) are named above or in [temporal].
        val octaves = listOf(
            Triple("Christmas", "Christmas", LocalDate.of(date.year, 12, 25)),
            Triple("the Epiphany", "Epiphany", LocalDate.of(date.year, 1, 6)),
            Triple("the Ascension", "Ascension", MedievalCalendar.easter(date.year).plusDays(39)),
        )
        for ((feast, faceFeast, day) in octaves) {
            when (ChronoUnit.DAYS.between(day, date)) {
                in 1L..6L -> return TemporalDay("$wd in the Octave of $feast", wd,
                    "$wd in the 8ve of $faceFeast", Degree.FERIA)
                7L -> return TemporalDay("The Octave of $feast", "8ve of $faceFeast",
                    "The Octave of $feast", Degree.OBSERVANCE)
            }
        }
        for (back in 1L..7L) {
            val anchor = temporal(date.minusDays(back), rite, finalJ)
            val ref = anchor.ref ?: continue
            return TemporalDay("$wd after $ref", wd, "$wd ${anchor.weekdays!!}", Degree.FERIA)
        }
        error("No Sunday in the week before $date")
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

    private fun resolve(start: LocalDate, end: LocalDate, rite: Rite, finalJ: Boolean): Map<LocalDate, LiturgicalDay> {
        val out = HashMap<LocalDate, LiturgicalDay>()
        val pending = mutableListOf<Pending>() // impeded feasts waiting for a free day, oldest first
        var d = start
        while (!d.isAfter(end)) {
            val t = temporal(d, rite, finalJ)
            var feast = sanctoral(d, rite)
            val comm = mutableListOf<Observance>()
            fun displace(f: Observance) {
                if (f.rank!!.transferable && t.transfers) pending += Pending(f, notBefore(f, d, rite)) else comm += f
            }

            // A transferred feast takes the first free day whose own feast it outranks; when several
            // are waiting, the highest rank goes first (then the oldest).
            val p = pending.filter { !d.isBefore(it.notBefore) }.maxByOrNull { it.feast.rank!!.weight }
            if (p != null && t.receives && t.admits(p.feast) &&
                (feast == null || feast.rank!!.weight < p.feast.rank!!.weight)
            ) {
                pending.remove(p)
                feast?.let(::displace)
                feast = p.feast
            }

            val winner = when {
                feast == null -> t.observance
                t.admits(feast) -> {
                    t.observance?.let { comm += it }
                    feast
                }
                else -> {
                    displace(feast)
                    t.observance
                }
            }
            out[d] = LiturgicalDay(d, winner, comm)
            d = d.plusDays(1)
        }
        return out
    }

    /** Earliest day an impeded feast may be kept instead. */
    private fun notBefore(feast: Observance, date: LocalDate, rite: Rite): LocalDate {
        if (rite == Rite.PRAYER_BOOK) {
            val easter = MedievalCalendar.easter(date.year)
            val e = ChronoUnit.DAYS.between(easter, date)
            when {
                feast.origin == MonthDay.of(11, 30) && date == adventSunday(date.year) -> return date.plusDays(2)
                e in -7..7 -> return easter.plusDays(9)       // Tuesday after Low Sunday
                feast.origin == MonthDay.of(6, 11) && e in 49..56 -> return easter.plusDays(58) // Tuesday after Trinity
            }
        }
        return date.plusDays(1)
    }

    // --- Sanctorale ------------------------------------------------------------------------------

    private val sarumTable by lazy { SarumKalendar.entries.toMap() }
    private val prayerBookTable by lazy { PrayerBookKalendar.entries.toMap() }

    /**
     * The fixed feast written against [date]. In a Sarum leap year February 24 is the inserted day
     * (bissextile) and the feasts from the 24th on move one day later, so St Matthias falls on the
     * 25th. The Prayer Book keeps St Matthias on the 24th.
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
        return prayerBookTable[MonthDay.from(date)]
    }

    // --- Temporale -------------------------------------------------------------------------------

    /**
     * A day of the temporale: its own [observance] (null on a plain weekday), which feasts it
     * [admits], whether a transferred feast may be [receives]d (never on a Sunday), and whether a
     * feast it turns away [transfers] (false: passed over, as simple feasts in Passiontide).
     */
    private data class Temporal(
        val observance: Observance?,
        val admits: (Observance) -> Boolean,
        val receives: Boolean,
        val transfers: Boolean = true,
        /** One of the great days (red on the face). */
        val principal: Boolean = false,
        /** How the weekdays after it are named: "Monday after [ref]". Sundays and a few great days. */
        val ref: String? = null,
        /** The phrase on the face, when not [Observance.short]. */
        val face: String? = null,
        /** The week it heads, on the face ("Advent i"), when not [Observance.short]. */
        val week: String? = observance?.short,
        /** How its weekdays read on the face, after the weekday: "after Advent ij". */
        val weekdays: String? = week?.let { "after $it" },
    ) {
        fun principal(ref: String? = this.ref) = copy(principal = true, ref = ref)
        fun ref(ref: String) = copy(ref = ref)
        fun face(face: String) = copy(face = face)
        fun week(week: String, weekdays: String = "after $week") = copy(week = week, weekdays = weekdays)
    }

    private val PLAIN = Temporal(null, { true }, true)

    private fun temporal(date: LocalDate, rite: Rite, finalJ: Boolean): Temporal {
        val sarum = rite == Rite.SARUM
        val y = date.year
        val easter = MedievalCalendar.easter(y)
        val e = ChronoUnit.DAYS.between(easter, date).toInt() // days from Easter
        val advent = adventSunday(y)
        val sunday = date.dayOfWeek == DayOfWeek.SUNDAY
        fun n(i: Int) = MedievalCalendar.numeral(i, finalJ)
        fun obs(name: String, short: String) = Observance(name, short, null, Kind.TEMPORAL)

        // Which feasts a day admits.
        val none: (Observance) -> Boolean = { false }
        fun atLeast(rank: Rank): (Observance) -> Boolean = { it.rank!!.weight >= rank.weight }
        val red: (Observance) -> Boolean = { it.rank == Rank.RED_LETTER }
        val any: (Observance) -> Boolean = { true }

        /** A Sunday: no transferred feast lands on it. Its weekdays are "Monday after [ref]". */
        fun sun(
            name: String, short: String, sarumAdmits: (Observance) -> Boolean, bookAdmits: (Observance) -> Boolean,
            ref: String = name.replaceFirst(Regex("^The "), "the "),
        ) = Temporal(obs(name, short), if (sarum) sarumAdmits else bookAdmits, false, ref = ref)
        fun day(
            name: String?, short: String?, admits: (Observance) -> Boolean,
            receives: Boolean = true, transfers: Boolean = true,
        ) = Temporal(name?.let { obs(it, short!!) }, admits, receives, transfers)
        fun closed(name: String, short: String) = day(name, short, none, receives = false)
        /** A numbered Sunday on the face: "The First Sunday in Advent", "The ij Sunday in Advent". */
        fun nth(i: Int, rest: String) = "The ${if (i == 1) "First" else n(i)} Sunday $rest"
            .let { if (fits(it)) it else it.removePrefix("The ") }

        // The fixed days of Christmastide and the Epiphany, which displace any Sunday entirely.
        when (MonthDay.from(date)) {
            MonthDay.of(12, 25) -> return closed(
                "The Nativity of our Lord, or the Birthday of Christ, commonly called Christmas Day", "Christmas Day")
                .principal()
            MonthDay.of(12, 26) -> return closed("Saint Stephen's Day", "St Stephen").principal()
            MonthDay.of(12, 27) -> return closed("Saint John the Evangelist's Day", "St John Evang.").principal()
            MonthDay.of(12, 28) -> return closed("The Innocents' Day", "Childermas").principal()
                .face("The Holy Innocents")
            MonthDay.of(1, 1) -> return closed("The Circumcision of Christ", "Circumcision").principal()
                .face("The Circumcision of Christ")
            MonthDay.of(1, 6) -> return closed("The Epiphany, or the Manifestation of Christ to the Gentiles", "Epiphany")
                .principal().face("The Epiphany of our Lord")
        }

        // Advent to Christmas Eve
        if (!date.isBefore(advent) && date.isBefore(LocalDate.of(y, 12, 25))) {
            if (sunday) {
                val i = (ChronoUnit.DAYS.between(advent, date) / 7 + 1).toInt()
                return if (i == 1) sun("The First Sunday in Advent", "Advent Sunday", none, none)
                    .face(nth(1, "in Advent")).week("Advent ${n(1)}")
                else sun("The ${ORDINALS[i]} Sunday in Advent", "Advent ${n(i)}", atLeast(Rank.GREATER_DOUBLE), none)
                    .face(nth(i, "in Advent"))
            }
            if (date.monthValue == 12 && date.dayOfMonth == 24) {
                return if (sarum) closed("The Vigil of Christmas", "Christmas Eve")
                else day("The Vigil of Christmas", "Christmas Eve", any)
            }
            emberDay(date, LocalDate.of(y, 12, 13), "Advent")?.let { return day(it.first, it.second, atLeast(Rank.SIMPLE_III)) }
            return PLAIN
        }

        // Christmastide Sundays not taken by the fixed days above
        if (sunday && date.monthValue == 12 && date.dayOfMonth in 29..31) {
            return sun("The First Sunday after Christmas", "Christmas ${n(1)}", atLeast(Rank.INFERIOR_DOUBLE), red)
                .face("First Sunday after Christmas")
        }
        if (sunday && date.monthValue == 1 && date.dayOfMonth in 2..5) {
            return sun("The Second Sunday after Christmas", "Christmas ${n(2)}", atLeast(Rank.INFERIOR_DOUBLE), red)
                .face("Second Sunday after Christmas")
        }

        // Epiphany to Septuagesima
        if (e < -63) {
            if (date.monthValue == 1 && date.dayOfMonth <= 6) return PLAIN
            if (sunday) {
                val first = LocalDate.of(y, 1, 6).with(TemporalAdjusters.next(DayOfWeek.SUNDAY))
                val i = (ChronoUnit.DAYS.between(first, date) / 7 + 1).toInt()
                // Sarum still keeps no feast within the Epiphany octave, this Sunday included.
                return sun("The ${ORDINALS[i]} Sunday after the Epiphany", "Epiphany ${n(i)}",
                    if (i == 1) none else atLeast(Rank.SIMPLE_III), red).face(nth(i, "after Epiphany"))
            }
            if (sarum && date.monthValue == 1 && date.dayOfMonth in 7..12) {
                return day(null, null, none, receives = false)
            }
            return PLAIN
        }

        // Septuagesima to Low Sunday
        val purificationOnly: (Observance) -> Boolean = { it.origin == MonthDay.of(2, 2) }
        when (e) {
            -63 -> return sun("The Sunday called Septuagesima, or the Third Sunday before Lent", "Septuagesima",
                none, purificationOnly, ref = "Septuagesima").face("Sunday called Septuagesima")
            -56 -> return sun("The Sunday called Sexagesima, or the Second Sunday before Lent", "Sexagesima",
                atLeast(Rank.GREATER_DOUBLE), purificationOnly, ref = "Sexagesima").face("Sunday called Sexagesima")
            -49 -> return sun("The Sunday called Quinquagesima, or the Next Sunday before Lent", "Quinquagesima",
                atLeast(Rank.GREATER_DOUBLE), purificationOnly, ref = "Quinquagesima")
                .face("Sunday called Quinquagesima")
            -46 -> return closed("The First Day of Lent, commonly called Ash Wednesday", "Ash Wednesday")
                .ref("Ash Wednesday")
            -42, -35, -28, -21 -> {
                val i = (e + 49) / 7
                return sun("The ${ORDINALS[i]} Sunday in Lent", "Lent ${n(i)}", none, none).face(nth(i, "in Lent"))
            }
            -14 -> return sun("The Fifth Sunday in Lent, commonly called Passion Sunday", "Passion Sunday", none, none,
                ref = "the Fifth Sunday in Lent")
            -7 -> return sun("The Sunday next before Easter, commonly called Palm Sunday", "Palm Sunday", none, none)
            -6, -5, -4 -> {
                val wd = WEEKDAYS[e + 7]
                // Sarum greater ferias: doubles are kept, simple feasts passed over.
                return day("$wd before Easter", "Holy $wd", if (sarum) atLeast(Rank.INFERIOR_DOUBLE) else none,
                    receives = false, transfers = !sarum)
            }
            -3 -> return closed("Thursday before Easter, commonly called Maundy Thursday", "Maundy Thursday")
            -2 -> return closed("Good Friday", "Good Friday")
            -1 -> return closed("Easter Even", "Easter Even")
            0 -> return closed("Easter Day", "Easter Day").principal()
            1, 2 -> return closed("${WEEKDAYS[e]} in Easter Week", "Easter ${WEEKDAYS[e]}").principal()
            in 3..6 -> return closed("${WEEKDAYS[e]} in Easter Week", "Easter ${WEEKDAYS[e]}")
            7 -> return sun("The First Sunday after Easter", "Low Sunday", none, none)
        }
        if (e in -45..-8) {
            // Weekdays of Lent: Sarum keeps no three-lesson feasts, and from Passion Sunday only doubles;
            // the feasts turned away are passed over, not transferred.
            val lent = if (!sarum) any else if (e < -14) atLeast(Rank.SIMPLE_IX) else atLeast(Rank.INFERIOR_DOUBLE)
            return when (e) {
                -39 -> day("Ember Wednesday in Lent", "Ember Wednesday", lent, transfers = false)
                -37 -> day("Ember Friday in Lent", "Ember Friday", lent, transfers = false)
                -36 -> day("Ember Saturday in Lent", "Ember Saturday", lent, transfers = false)
                else -> day(null, null, lent, transfers = false)
            }
        }
        if (e < 0) return PLAIN // Monday to Saturday after Septuagesima, Sexagesima and Quinquagesima

        // Eastertide to Trinity
        when (e) {
            14, 21, 28 -> {
                val i = e / 7
                return sun("The ${ORDINALS[i]} Sunday after Easter", "Easter ${n(i)}", atLeast(Rank.SIMPLE_III), red)
                    .face(nth(i, "after Easter"))
            }
            35 -> return sun("The Fifth Sunday after Easter, commonly called Rogation Sunday", "Rogation Sunday",
                atLeast(Rank.INFERIOR_DOUBLE), red)
            36 -> return day("Rogation Monday", "Rogation Monday", atLeast(Rank.SIMPLE_III))
            37 -> return day("Rogation Tuesday", "Rogation Tuesday", atLeast(Rank.SIMPLE_III))
            38 -> return day("Rogation Wednesday, the Eve of the Ascension", "Rogation Wed.", atLeast(Rank.SIMPLE_III))
            39 -> return closed("The Ascension Day", "Ascension Day").principal(ref = "the Ascension Day")
            42 -> return sun("The Sunday after Ascension Day", "After Ascension", atLeast(Rank.INFERIOR_DOUBLE), red)
                .face("Sunday after Ascension").week("Ascension Sunday")
            48 -> return if (sarum) closed("Whitsun Eve", "Whitsun Eve") else day("Whitsun Eve", "Whitsun Eve", any)
            49 -> return closed("Whitsunday", "Whitsunday").principal()
            50, 51 -> return closed("${WEEKDAYS[e - 49]} in Whitsun Week", "Whit ${WEEKDAYS[e - 49]}").principal()
            53 -> return closed("${WEEKDAYS[e - 49]} in Whitsun Week", "Whit ${WEEKDAYS[e - 49]}")
            52, 54, 55 -> return closed("Ember ${WEEKDAYS[e - 49]} in Whitsun Week", "Whit Ember ${WEEKDAYS[e - 49].take(3)}")
            56 -> return closed("Trinity Sunday", "Trinity Sunday").principal(ref = "Trinity Sunday")
            60 -> {
                val name = "Corpus Christi, Thanksgiving for the Institution of Holy Communion"
                return (if (sarum) closed(name, "Corpus Christi") else day(name, "Corpus Christi", red)).principal()
            }
        }
        // Weekdays in the Ascension octave: Sarum transfers nothing into it.
        if (e in 40..45) return day(null, null, any, receives = !sarum)

        // Sundays after Trinity, to Advent
        if (e > 56 && sunday) {
            val i = (e - 56) / 7
            if (date.plusDays(7) == advent) {
                return sun("The Sunday next before Advent", "Stir-up Sunday", atLeast(Rank.SIMPLE_III), red)
            }
            return sun("The ${ORDINALS[i]} Sunday after Trinity", "Trinity ${n(i)}", atLeast(Rank.SIMPLE_III), red)
                .face(nth(i, "after Trinity"))
        }
        if (e > 56) {
            emberDay(date, LocalDate.of(y, 9, 14), "September")?.let { return day(it.first, it.second, atLeast(Rank.SIMPLE_III)) }
        }
        return PLAIN
    }

    /** Ember Wednesday, Friday and Saturday after [after] (Holy Cross, St Lucy). */
    private fun emberDay(date: LocalDate, after: LocalDate, season: String): Pair<String, String>? {
        val wed = after.with(TemporalAdjusters.next(DayOfWeek.WEDNESDAY))
        return when (date) {
            wed -> "Ember Wednesday in $season" to "Ember Wednesday"
            wed.plusDays(2) -> "Ember Friday in $season" to "Ember Friday"
            wed.plusDays(3) -> "Ember Saturday in $season" to "Ember Saturday"
            else -> null
        }
    }

    private val WEEKDAYS = listOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")

    private val ORDINALS = listOf(
        "", "First", "Second", "Third", "Fourth", "Fifth", "Sixth", "Seventh", "Eighth", "Ninth", "Tenth",
        "Eleventh", "Twelfth", "Thirteenth", "Fourteenth", "Fifteenth", "Sixteenth", "Seventeenth",
        "Eighteenth", "Nineteenth", "Twentieth", "Twenty-first", "Twenty-second", "Twenty-third",
        "Twenty-fourth", "Twenty-fifth", "Twenty-sixth", "Twenty-seventh", "Twenty-eighth",
    )
}
