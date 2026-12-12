package dev.shirk.planetaryhours

import android.app.PendingIntent
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationText
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.LongTextComplicationData
import androidx.wear.watchface.complications.data.PlainComplicationText
import androidx.wear.watchface.complications.data.RangedValueComplicationData
import androidx.wear.watchface.complications.datasource.ComplicationDataTimeline
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import androidx.wear.watchface.complications.datasource.SuspendingTimelineComplicationDataSourceService
import androidx.wear.watchface.complications.datasource.TimeInterval
import androidx.wear.watchface.complications.datasource.TimelineEntry
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * "Liturgical day": the day kept ([Liturgy.forFace]: a saint's day that wins its date, else the temporale; in
 * Sarum also an octave, by the Table of Occurrence).
 * Text = the day's name ([Liturgy.TemporalDay.name], "Monday after Advent ij"), with no title; content
 * description = its full name ([Liturgy.TemporalDay.fullName], "Monday after the Second Sunday in Advent").
 *
 * Two types. LONG_TEXT is for any watch face. RANGED_VALUE carries the same text and title plus the
 * day's [Liturgy.Degree] as the value (0 feria, 1 observance, 2 Sunday, 3 principal), plus 4 on a fast
 * day (min 0, max 7), so our watch face can style the day by rank and write "fast" before it (WFF can't
 * read colours or spans from the provider).
 * Two timeline entries per local day: until the start of the twelfth (last) hour of the day, and from it, when
 * Evensong begins: a fast is over, and a Sunday or greater feast may already have begun ([Liturgy.forFace]; in
 * Sarum, by the Table of Concurrence).
 * The hour comes from the cached location; without one, from the time zone's meridian at the equator (about
 * 5 pm standard time).
 * Tapping opens the day in full ([LiturgicalDayActivity]) for the date of the entry shown.
 */
class LiturgicalDayComplicationService : SuspendingTimelineComplicationDataSourceService() {

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationDataTimeline? {
        val type = request.complicationType
        if (type != ComplicationType.LONG_TEXT && type != ComplicationType.RANGED_VALUE) return null

        PlanetaryRefresh.ensureScheduled(this)

        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)

        val (lat, lon) = PlanetaryLocation.getCached(this) ?: (0.0 to zoneMeridian(zone))
        val entries = (0L until TIMELINE_DAYS).flatMap { offset ->
            val day = today.plusDays(offset)
            val start = day.atStartOfDay(zone).toInstant()
            val evensong = evensong(lat, lon, day, zone)
            val end = day.plusDays(1).atStartOfDay(zone).toInstant()
            listOf(
                TimelineEntry(TimeInterval(start, evensong), createData(type, day, evening = false, dayIntent(day))),
                TimelineEntry(TimeInterval(evensong, end), createData(type, day, evening = true, dayIntent(day))),
            )
        }
        val now = Instant.now()
        val current = entries.indexOfFirst { !now.isBefore(it.validity.start) && now.isBefore(it.validity.end) }
            .coerceAtLeast(0)
        // The default must be a new object, not one of the entries: the timeline is serialised as a field of the
        // default, so an entry that is the default contains itself, and toBundle recurses until the stack overflows.
        val defaultDay = today.plusDays(current / 2L)
        val default = createData(type, defaultDay, evening = current % 2 == 1, dayIntent(defaultDay))
        return ComplicationDataTimeline(default, entries)
    }

    /** The start of the twelfth hour of the day on [day]: an unequal hour before sunset. */
    private fun evensong(lat: Double, lon: Double, day: LocalDate, zone: ZoneId): Instant {
        val hours = PlanetaryHourCalculator.calculateHours(lat, lon, day.atTime(12, 0), zone)
        return hours.firstOrNull { it.index == 12 && it.startTime.toLocalDate() == day }?.startTime?.toInstant()
            ?: day.atTime(17, 0).atZone(zone).toInstant()
    }

    /** The zone's standard-time meridian in degrees east (15 degrees per hour of offset). */
    private fun zoneMeridian(zone: ZoneId): Double =
        zone.rules.getStandardOffset(Instant.now()).totalSeconds / 240.0

    override fun getPreviewData(type: ComplicationType): ComplicationData? =
        if (type == ComplicationType.LONG_TEXT || type == ComplicationType.RANGED_VALUE) {
            createData(type, LocalDate.of(2026, 12, 7), evening = false, null)
        } else {
            null
        }

    private fun createData(type: ComplicationType, date: LocalDate, evening: Boolean, tapAction: PendingIntent?): ComplicationData {
        val rite = KalendarSettings.rite(this) ?: Liturgy.Rite.SARUM
        val day = Liturgy.forFace(date, rite, KalendarSettings.finalJ(this), evening)
        val description = text(day.fullName)
        val name = text(day.name)

        return when (type) {
            ComplicationType.RANGED_VALUE ->
                RangedValueComplicationData.Builder(
                    value = (day.degree.ordinal + if (day.fast) FAST_OFFSET else 0).toFloat(),
                    min = 0f,
                    max = (FAST_OFFSET + Liturgy.Degree.entries.size - 1).toFloat(),
                    contentDescription = description
                )
                    .setText(name)
                    .setTapAction(tapAction)
                    .build()
            else ->
                LongTextComplicationData.Builder(name, description)
                    .setTapAction(tapAction)
                    .build()
        }
    }

    private fun text(s: String): ComplicationText = PlainComplicationText.Builder(s).build()

    /**
     * Opens [LiturgicalDayActivity] on [date]. The request code is the date, so each day's intent is its own: with one
     * code, FLAG_UPDATE_CURRENT would give every entry of the timeline the last date's extras.
     */
    private fun dayIntent(date: LocalDate): PendingIntent = PendingIntent.getActivity(
        this, date.toEpochDay().toInt(), LiturgicalDayActivity.intent(this, date),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    private companion object {
        const val TIMELINE_DAYS = 14L

        /** Added to the value on a fast day; the watch face reads the degree as the value modulo this. */
        const val FAST_OFFSET = 4
    }
}
