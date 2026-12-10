package dev.shirk.planetaryhours

import java.time.LocalDate
import java.time.MonthDay
import java.util.concurrent.ConcurrentHashMap

/**
 * The English Prayer Book of 1928 (the Proposed Book): its Kalendar and its table of precedence, read
 * from `liturgy/prayer-book-1928.kal` (sources and format are described there).
 */
object PrayerBookKalendar {

    const val RESOURCE = "/liturgy/prayer-book-1928.kal"

    val file: KalendarFile by lazy { KalendarFile.load(RESOURCE) }

    private val years = ConcurrentHashMap<Int, Map<LocalDate, Liturgy.Observance>>()

    /** Every feast of [year] by the date it falls on (before any precedence). */
    fun year(year: Int): Map<LocalDate, Liturgy.Observance> = years.getOrPut(year) {
        file.feasts.associate { f ->
            val date = f.date.on(year)
            date to Liturgy.Observance(f.fullName ?: f.name, f.short, f.rank, Liturgy.Kind.SANCTORAL, MonthDay.from(date), f.name)
        }
    }

    /** The feast written against [date], if any. */
    fun feast(date: LocalDate): Liturgy.Observance? = year(date.year)[date]
}
