package dev.shirk.planetaryhours

import android.app.PendingIntent
import android.content.Intent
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
import java.time.LocalDate
import java.time.ZoneId

/**
 * "Liturgical day": the day kept ([Liturgy.forFace]: in the Prayer Book a saint's day that wins its date,
 * else the temporale; Sarum shows the temporale alone for now).
 * The day's phrase for the face ([Liturgy.TemporalDay.face]) split at its middlemost space: text = the
 * first half ("Monday after"), title = the second ("Advent ij", omitted for a single word), content
 * description = the full name ("Monday after the Second Sunday in Advent").
 *
 * Two types. LONG_TEXT is for any watch face. RANGED_VALUE carries the same text and title plus the
 * day's [Liturgy.Degree] as the value (0 feria, 1 observance, 2 Sunday, 3 principal), plus 4 on a fast
 * day (min 0, max 7), so our watch face can style the day by rank and write "fast" before it (WFF can't
 * read colours or spans from the provider).
 * One timeline entry per local day, like the Kalendar.
 */
class LiturgicalDayComplicationService : SuspendingTimelineComplicationDataSourceService() {

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationDataTimeline? {
        val type = request.complicationType
        if (type != ComplicationType.LONG_TEXT && type != ComplicationType.RANGED_VALUE) return null

        PlanetaryRefresh.ensureScheduled(this)

        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val tapAction = settingsIntent()

        val entries = (0L until TIMELINE_DAYS).map { offset ->
            val day = today.plusDays(offset)
            TimelineEntry(
                validity = TimeInterval(
                    day.atStartOfDay(zone).toInstant(),
                    day.plusDays(1).atStartOfDay(zone).toInstant()
                ),
                complicationData = createData(type, day, tapAction)
            )
        }
        return ComplicationDataTimeline(createData(type, today, tapAction), entries)
    }

    override fun getPreviewData(type: ComplicationType): ComplicationData? =
        if (type == ComplicationType.LONG_TEXT || type == ComplicationType.RANGED_VALUE) {
            createData(type, LocalDate.of(2026, 12, 7), null)
        } else {
            null
        }

    private fun createData(type: ComplicationType, date: LocalDate, tapAction: PendingIntent?): ComplicationData {
        val rite = KalendarSettings.rite(this) ?: Liturgy.Rite.SARUM
        val day = Liturgy.forFace(date, rite, KalendarSettings.finalJ(this))
        val description = text(day.name)
        val (first, second) = day.halves

        return when (type) {
            ComplicationType.RANGED_VALUE ->
                RangedValueComplicationData.Builder(
                    value = (day.degree.ordinal + if (day.fast) FAST_OFFSET else 0).toFloat(),
                    min = 0f,
                    max = (FAST_OFFSET + Liturgy.Degree.entries.size - 1).toFloat(),
                    contentDescription = description
                )
                    .setText(text(first))
                    .apply { if (second.isNotEmpty()) setTitle(text(second)) }
                    .setTapAction(tapAction)
                    .build()
            else ->
                LongTextComplicationData.Builder(text(first), description)
                    .apply { if (second.isNotEmpty()) setTitle(text(second)) }
                    .setTapAction(tapAction)
                    .build()
        }
    }

    private fun text(s: String): ComplicationText = PlainComplicationText.Builder(s).build()

    private fun settingsIntent(): PendingIntent = PendingIntent.getActivity(
        this, 0, Intent(this, SettingsActivity::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    private companion object {
        const val TIMELINE_DAYS = 14L

        /** Added to the value on a fast day; the watch face reads the degree as the value modulo this. */
        const val FAST_OFFSET = 4
    }
}
