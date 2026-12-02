package dev.shirk.planetaryhours

import android.app.PendingIntent
import android.content.Intent
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.PlainComplicationText
import androidx.wear.watchface.complications.data.RangedValueComplicationData
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import androidx.wear.watchface.complications.datasource.SuspendingComplicationDataSourceService
import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToInt

/**
 * "Astrolabe location": hands the watch face the observer's latitude and longitude, which Watch Face
 * Format can't read itself. Meant for the face's hidden, full-screen astrolabe slot, not for display.
 *
 * A ranged value must satisfy min <= value <= max, so each field carries one number, shifted:
 *  - min   = latitude - 300   (-390..-210), or [LATITUDE_UNKNOWN] when there's no permission or fix
 *  - value = longitude, degrees east (-180..180); without a fix, the time zone's standard meridian
 *  - max   = 300 + spare (spare is 0, reserved)
 *
 * Reads the cached location only, like the other complications; refreshed via [PlanetaryRefresh].
 */
class LocationComplicationService : SuspendingComplicationDataSourceService() {

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData? {
        if (request.complicationType != ComplicationType.RANGED_VALUE) return null

        val cached = PlanetaryLocation.getCached(this)
        if (cached != null) {
            return create(latitude = cached.first, longitude = cached.second, tapAction = null)
        }
        // No fix yet: the face can still turn the zodiac ring using the zone's meridian, and hides the
        // latitude-dependent lines. Only offer a tap when permission is what's missing.
        val tapAction = if (PlanetaryLocation.hasLocationPermission(this)) null else settingsIntent()
        return create(latitude = null, longitude = zoneMeridian(), tapAction = tapAction)
    }

    override fun getPreviewData(type: ComplicationType): ComplicationData? =
        if (type == ComplicationType.RANGED_VALUE) create(PRAGUE_LAT, PRAGUE_LON, null) else null

    private fun create(latitude: Double?, longitude: Double, tapAction: PendingIntent?): RangedValueComplicationData {
        // 0.01 deg (~1 km) is far finer than the drawing needs and limits what any face picking this learns.
        val lon = round2(longitude)
        val min = if (latitude == null) LATITUDE_UNKNOWN else round2(latitude) - SHIFT
        val description = if (latitude == null) "Location not set" else "Astrolabe location"
        // Ranged values must carry text or an image (validate() throws otherwise); the astrolabe face
        // doesn't show it, but a face that does gets something sensible.
        val label = if (latitude == null) "LOC" else "%.0f°".format(round2(latitude))
        return RangedValueComplicationData.Builder(
            value = lon.toFloat(),
            min = min.toFloat(),
            max = SHIFT.toFloat(),
            contentDescription = PlainComplicationText.Builder(description).build()
        )
            .setText(PlainComplicationText.Builder(label).build())
            .setTapAction(tapAction)
            .build()
    }

    /** The current zone's standard-time meridian in degrees east (15 deg per hour of offset, no DST). */
    private fun zoneMeridian(): Double =
        ZoneId.systemDefault().rules.getStandardOffset(Instant.now()).totalSeconds / 240.0

    private fun round2(degrees: Double): Double = (degrees * 100).roundToInt() / 100.0

    private fun settingsIntent(): PendingIntent = PendingIntent.getActivity(
        this, 0, Intent(this, SettingsActivity::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    private companion object {
        const val SHIFT = 300.0
        const val LATITUDE_UNKNOWN = -1000.0
        const val PRAGUE_LAT = 50.09
        const val PRAGUE_LON = 14.42
    }
}
