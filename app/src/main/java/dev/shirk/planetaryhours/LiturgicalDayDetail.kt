package dev.shirk.planetaryhours

import java.time.LocalDate

/**
 * The liturgical day in full, for [LiturgicalDayActivity]: what the [morning] keeps and what the [evening] keeps, each
 * with its rank and commemorations. The morning also carries the day's fast or abstinence and its notes (`[notes]`).
 * In a rite with a `[discipline]` (Sarum) that says which it is ("Fast and abstinence: Lent", "Abstinence: Friday");
 * otherwise it is the fast the day keeps ("Fast: Ember Wednesday in Advent").
 *
 * The evening is by the same rules as the face ([Liturgy.forFace]): in Sarum the Table of Concurrence
 * ([Liturgy.vespers]), whose memory of the other day joins the commemorations; in the Prayer Book `[evensong]`. When it
 * is the First Evensong (Vespers) of tomorrow, the evening shows tomorrow's day and [Office.ofTomorrow] is set; tomorrow's
 * memories of a feria, a Vigil or an Ember Day are left out, none of them having First Vespers. An octave is continuous,
 * so morning and evening a day within it is remembered as the octave ("The Octave of S. Andrew"), not by its weekday.
 */
data class LiturgicalDayDetail(
    val date: LocalDate,
    val rite: Liturgy.Rite,
    val morning: Office,
    val evening: Office,
) {

    /**
     * One part of the day: the day kept by its full [name], its [rank] in the rite's words, [red] as on the face, and
     * the full names of the days [commemorated]. [discipline]: the fast or abstinence kept, as the screen writes it;
     * [notes]: rubrics written against the date.
     */
    data class Office(
        val name: String,
        val rank: String,
        val red: Boolean,
        val commemorated: List<String>,
        val discipline: String? = null,
        val notes: List<String> = emptyList(),
        val ofTomorrow: Boolean = false,
    )

    companion object {

        fun of(date: LocalDate, rite: Liturgy.Rite, finalJ: Boolean = true): LiturgicalDayDetail {
            val day = Liturgy.day(date, rite, finalJ)
            val kept = office(date, day, rite, finalJ)
            val discipline = if (rite.kalendar.hasDiscipline) {
                rite.kalendar.discipline(date)?.let { d ->
                    when (d.kind) {
                        KalendarFile.Abstain.FAST -> "Fast and abstinence: ${d.name}"
                        KalendarFile.Abstain.ABSTINENCE -> "Abstinence: ${d.name}"
                    }
                }
            } else {
                (day.fast?.fullName ?: kept.name.takeIf { day.observance?.rank.isFast() })?.let { "Fast: $it" }
            }
            val morning = kept.copy(discipline = discipline, notes = rite.kalendar.notes(date))
            return LiturgicalDayDetail(date, rite, morning, evening(date, day, rite, finalJ))
        }

        private fun evening(date: LocalDate, day: Liturgy.LiturgicalDay, rite: Liturgy.Rite, finalJ: Boolean): Office {
            val tomorrow = date.plusDays(1)
            val next = Liturgy.day(tomorrow, rite, finalJ)
            val vespers = Liturgy.vespers(date, rite, finalJ)
            val ofTomorrow = vespers?.ofTomorrow
                ?: rite.kalendar.evensongIsTomorrow(date, day.observance, next.observance)
            val kept = if (ofTomorrow) {
                office(tomorrow, next, rite, finalJ) { o -> if (o.kind == Liturgy.Kind.TEMPORAL && o.rank.isFerial()) null else memoryName(o) }
            } else {
                office(date, day, rite, finalJ)
            }
            val memory = vespers?.memory?.let { m ->
                octaveOf(m) ?: if (m.kind == Liturgy.Kind.TEMPORAL) temporalName(m, date, ofTomorrow, rite, finalJ) else m.fullName
            }
            return kept.copy(commemorated = (kept.commemorated + listOfNotNull(memory)).distinct(), ofTomorrow = ofTomorrow)
        }

        /**
         * The day kept on [date]: a feast or octave by its own name, else the temporale as [Liturgy.temporale] names it
         * (which fills in the week: "Monday after the Second Sunday in Advent"). Each memory is named by [memory], and left
         * out where it gives null.
         */
        private fun office(
            date: LocalDate, day: Liturgy.LiturgicalDay, rite: Liturgy.Rite, finalJ: Boolean,
            memory: (Liturgy.Observance) -> String? = ::memoryName,
        ): Office {
            val o = day.observance
            val t = Liturgy.temporale(date, rite, finalJ)
            val ofTemporale = o == null || (o.kind == Liturgy.Kind.TEMPORAL && o.short == t.short)
            val name = if (ofTemporale) t.fullName else o.fullName
            val red = if (ofTemporale) t.degree == Liturgy.Degree.PRINCIPAL else o.rank?.red == true
            val rank = day.dayClass?.let(::classLabel)?.takeIf { o == null || o.kind == Liturgy.Kind.TEMPORAL }
                ?: o?.rank?.let(::rankLabel)
                ?: "Feria"
            return Office(name, rank, red, day.commemorations.mapNotNull(memory).distinct())
        }

        /** A Vespers memory of a day of the temporale, named as the temporale names it. */
        private fun temporalName(m: Liturgy.Observance, date: LocalDate, ofTomorrow: Boolean, rite: Liturgy.Rite, finalJ: Boolean): String {
            // The memory is of the other day: today's, when the evening is tomorrow's, and the reverse.
            val other = if (ofTomorrow) date else date.plusDays(1)
            val t = Liturgy.temporale(other, rite, finalJ)
            return if (t.short == m.short) t.fullName else m.fullName
        }

        /** A memory as it is made: a day within an octave as the octave, anything else by its full name. */
        private fun memoryName(o: Liturgy.Observance): String = octaveOf(o) ?: o.fullName

        /** "The Octave of S. Andrew" for a day within it (no rank; "Thursday in the Octave of S. Andrew"), else null. */
        private fun octaveOf(o: Liturgy.Observance): String? =
            if (o.rank != null) null else DAY_IN_OCTAVE.matchEntire(o.fullName)?.let { "The Octave of ${it.groupValues[1]}" }

        private val DAY_IN_OCTAVE = Regex("""\S+ in the Octave of (.+)""")

        private fun Liturgy.Rank?.isFast() = this == Liturgy.Rank.FAST || this == Liturgy.Rank.GREATER_FAST

        /** A day with no First Vespers: a feria, or a fast of the temporale (a Vigil, an Ember Day). */
        private fun Liturgy.Rank?.isFerial() = this == Liturgy.Rank.FERIA || isFast()

        /** A rank in the words of the rite's books. */
        fun rankLabel(rank: Liturgy.Rank): String = when (rank) {
            Liturgy.Rank.PRINCIPAL_DOUBLE -> "Principal double"
            Liturgy.Rank.GREATER_DOUBLE -> "Greater double"
            Liturgy.Rank.LESSER_DOUBLE -> "Lesser double"
            Liturgy.Rank.INFERIOR_DOUBLE -> "Inferior double"
            Liturgy.Rank.SIMPLE_IX -> "Simple, ix lessons"
            Liturgy.Rank.SIMPLE_III -> "Simple, iii lessons"
            Liturgy.Rank.RULED_OCTAVE_DAY -> "Octave day, with Rulers"
            Liturgy.Rank.OCTAVE_DAY -> "Octave day"
            Liturgy.Rank.COMMEMORATION -> "Memorial"
            Liturgy.Rank.PRINCIPAL_FEAST -> "Principal feast"
            Liturgy.Rank.GREATER_FEAST -> "Greater feast"
            Liturgy.Rank.SUNDAY -> "Sunday"
            Liturgy.Rank.GREATER_FAST -> "Greater fast"
            Liturgy.Rank.LESSER_FEAST -> "Lesser feast"
            Liturgy.Rank.FAST -> "Fast"
            Liturgy.Rank.FERIA -> "Feria"
        }

        /**
         * A Sarum day class as the Tables name it, for a Sunday, a feria or a day within an octave; null for the
         * feasts and octave days, which go by their rank.
         */
        fun classLabel(c: Liturgy.DayClass): String? = when (c) {
            Liturgy.DayClass.PRINCIPAL_SUNDAY -> "Principal Sunday"
            Liturgy.DayClass.GREATER_SUNDAY -> "Greater Sunday"
            Liturgy.DayClass.LESSER_SUNDAY -> "Lesser Sunday"
            Liturgy.DayClass.INFERIOR_SUNDAY -> "Inferior Sunday"
            Liturgy.DayClass.PRINCIPAL_FERIA -> "Principal feria"
            Liturgy.DayClass.GREATER_FERIA -> "Greater feria"
            Liturgy.DayClass.LESSER_FERIA -> "Lesser feria"
            Liturgy.DayClass.INFERIOR_FERIA -> "Inferior feria"
            Liturgy.DayClass.DAY_IN_RULED_OCTAVE -> "Within an octave, with Rulers"
            Liturgy.DayClass.DAY_IN_OCTAVE -> "Within an octave"
            else -> null
        }
    }
}
