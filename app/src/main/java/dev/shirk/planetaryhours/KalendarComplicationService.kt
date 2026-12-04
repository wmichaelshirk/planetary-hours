package dev.shirk.planetaryhours

import android.app.PendingIntent
import android.content.Intent
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationText
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.LongTextComplicationData
import androidx.wear.watchface.complications.data.MonochromaticImage
import androidx.wear.watchface.complications.data.PlainComplicationText
import androidx.wear.watchface.complications.data.ShortTextComplicationData
import androidx.wear.watchface.complications.datasource.ComplicationDataTimeline
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import androidx.wear.watchface.complications.datasource.SuspendingTimelineComplicationDataSourceService
import androidx.wear.watchface.complications.datasource.TimeInterval
import androidx.wear.watchface.complications.datasource.TimelineEntry
import java.time.LocalDate
import java.time.ZoneId

/**
 * "Kalendar": the date as a medieval kalendar writes it ("viij kl' Jan.") with the ecclesiastical
 * age of the moon ("🌔 luna xij"), as announced in the Martyrology. Needs no location; one timeline
 * entry per local day, so the watch face rolls over at midnight without waking us.
 */
class KalendarComplicationService : SuspendingTimelineComplicationDataSourceService() {

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationDataTimeline? {
        val type = request.complicationType
        if (type != ComplicationType.SHORT_TEXT && type != ComplicationType.LONG_TEXT) return null

        // Keeps the daily refresh alive, which re-requests this complication too. (Not before the first
        // unlock, when WorkManager is unavailable; see DirectBoot.)
        if (DirectBoot.isUserUnlocked(this)) PlanetaryRefresh.ensureScheduled(this)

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
        // Default only shows if every entry has expired (e.g. the timeline was lost); it's still today's date.
        return ComplicationDataTimeline(createData(type, today, tapAction), entries)
    }

    override fun getPreviewData(type: ComplicationType): ComplicationData? =
        if (type == ComplicationType.SHORT_TEXT || type == ComplicationType.LONG_TEXT) {
            createData(type, LocalDate.of(2026, 12, 25), null)
        } else {
            null
        }

    private fun createData(type: ComplicationType, date: LocalDate, tapAction: PendingIntent?): ComplicationData {
        val finalJ = KalendarSettings.finalJ(this)
        val roman = MedievalCalendar.romanDate(date)
        val luna = MedievalCalendar.lunarDay(date)
        val lunaText = MedievalCalendar.numeral(luna, finalJ)
        val description = text("${roman.format(finalJ)}, luna $lunaText")
        val moon = MonochromaticImage.Builder(MoonPhaseIcon.forLunarDay(luna)).build()

        return when (type) {
            ComplicationType.LONG_TEXT ->
                // Room for the named day in full: "xiij kl' Dec.", but "Kalends Dec." on the day itself.
                LongTextComplicationData.Builder(text(roman.format(finalJ, spellOutNamedDay = true)), description)
                    .setTitle(text("luna $lunaText"))
                    .setMonochromaticImage(moon)
                    .setTapAction(tapAction)
                    .build()
            else ->
                // Short text is ~7 chars per line. Most faces draw the title above the text, so the
                // date goes in the title and month + moon age (one circled-number glyph) on the main line.
                ShortTextComplicationData.Builder(text("${roman.monthText} ${MedievalCalendar.circled(luna)}"), description)
                    .setTitle(text(roman.dayText(finalJ)))
                    .setMonochromaticImage(moon)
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
    }
}
