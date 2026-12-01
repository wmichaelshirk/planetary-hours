package dev.shirk.planetaryhours

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.util.Log
import androidx.annotation.StringRes
import androidx.core.content.edit
import androidx.core.net.toUri

/**
 * Vibrates at the start of each planetary hour.
 *
 * Complications and tiles never run code on their own at an hour boundary (the system renders their
 * timelines), so we keep exactly one alarm set for the next boundary. Each firing buzzes and sets the
 * next one: ~24 short wake-ups a day, each a pure local computation.
 *
 * Alerts only run when the user has turned them on, the complication or tile is actually in use, AND
 * the exact-alarm permission is granted. An alert that arrives minutes late is worse than none, so
 * there is deliberately no inexact fallback.
 */
object HourAlerts {
    private const val TAG = "HourAlerts"
    private const val PREFS_NAME = "hour_alert_prefs"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_ACTIVE_SURFACES = "active_surfaces"
    private const val KEY_PATTERN = "pattern"
    internal const val EXTRA_BOUNDARY_MILLIS = "boundary_millis"

    /**
     * Exact alarms are normally on time to the second; this only guards odd cases (e.g. the watch was
     * off at the boundary and the alarm is delivered at boot). A late buzz would be misleading.
     */
    internal const val MAX_LATE_MILLIS = 60_000L

    fun isEnabled(context: Context) = prefs(context).getBoolean(KEY_ENABLED, false)

    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit { putBoolean(KEY_ENABLED, enabled) }
        reschedule(context)
    }

    fun hasActiveSurface(context: Context) =
        prefs(context).getStringSet(KEY_ACTIVE_SURFACES, emptySet())!!.isNotEmpty()

    /**
     * Tracks which complication instances / tiles are currently placed. Ids are prefixed ("c3", "t1")
     * so the two kinds can't collide.
     */
    fun setSurfaceActive(context: Context, surfaceId: String, active: Boolean) {
        val current = prefs(context).getStringSet(KEY_ACTIVE_SURFACES, emptySet())!!
        val updated = if (active) current + surfaceId else current - surfaceId
        if (updated == current) return
        Log.i(TAG, "Surface $surfaceId active=$active (now ${updated.size} active)")
        prefs(context).edit { putStringSet(KEY_ACTIVE_SURFACES, updated) }
        reschedule(context)
    }

    fun canUseExactAlarms(context: Context): Boolean =
        context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    /** Opens the system "Alarms & reminders" page for this app. Caller must handle ActivityNotFoundException. */
    fun exactAlarmSettingsIntent(context: Context) =
        Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, "package:${context.packageName}".toUri())

    /** Epoch millis of the next planetary hour start strictly after [after], or null without a location. */
    fun nextBoundary(context: Context, after: Long = System.currentTimeMillis()): Long? =
        PlanetaryHourCalculator.calculateForCachedLocation(context)
            ?.map { it.startTime.toInstant().toEpochMilli() }
            ?.filter { it > after }
            ?.minOrNull()

    /**
     * Idempotent: sets (or replaces) the single alarm for the next boundary, or cancels it if alerts
     * shouldn't run. Safe to call often; it's what keeps the chain self-healing.
     */
    fun reschedule(context: Context, after: Long = System.currentTimeMillis()) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(AlarmManager::class.java)

        val shouldRun = isEnabled(appContext) && hasActiveSurface(appContext) && alarmManager.canScheduleExactAlarms()
        val next = if (shouldRun) nextBoundary(appContext, after) else null
        if (next == null) {
            alarmManager.cancel(alarmIntent(appContext, 0L))
            return
        }
        alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, alarmIntent(appContext, next))
    }

    /**
     * Vibration patterns, deliberately unlike the system's notification buzz (a quick rise/fall of
     * under ~0.7s), so an hour change can be told apart from a message without looking.
     */
    enum class Pattern(@StringRes val labelRes: Int) {
        /** Slow swell, then three crisp taps (~1.3s). */
        SWELL_TAPS(R.string.pattern_swell_taps),
        /** Three strong, evenly spaced knocks. */
        TRIPLE_KNOCK(R.string.pattern_triple_knock),
        /** One long, steady pulse. */
        LONG_PULSE(R.string.pattern_long_pulse);

        fun next(): Pattern = entries[(ordinal + 1) % entries.size]
    }

    fun pattern(context: Context): Pattern =
        prefs(context).getString(KEY_PATTERN, null)
            ?.let { name -> Pattern.entries.firstOrNull { it.name == name } }
            ?: Pattern.SWELL_TAPS

    fun setPattern(context: Context, pattern: Pattern) {
        prefs(context).edit { putString(KEY_PATTERN, pattern.name) }
    }

    /** Day hour 7 begins at the midpoint between sunrise and sunset: true solar noon. */
    private const val HIGH_NOON_INDEX = 7

    /** How many times the pattern plays at high noon, and the pause between plays. */
    private const val HIGH_NOON_REPEATS = 3
    private const val HIGH_NOON_GAP_MILLIS = 600

    /** True if the planetary hour starting at [boundaryMillis] is day hour 7 (high noon). */
    fun isHighNoon(context: Context, boundaryMillis: Long): Boolean =
        PlanetaryHourCalculator.calculateForCachedLocation(context)
            ?.any { it.index == HIGH_NOON_INDEX && it.startTime.toInstant().toEpochMilli() == boundaryMillis }
            ?: false

    /**
     * Plays the chosen pattern — three times over at high noon if [emphasize]. Skipped during
     * Do Not Disturb / Bedtime / Theater mode unless [force].
     */
    fun buzz(context: Context, force: Boolean = false, emphasize: Boolean = false) {
        if (!force && isQuietTime(context)) {
            Log.i(TAG, "Quiet mode on; skipping buzz")
            return
        }
        val vibrator = context.getSystemService(VibratorManager::class.java).defaultVibrator
        if (!vibrator.hasVibrator()) return
        val repeats = if (emphasize) HIGH_NOON_REPEATS else 1
        val effect = effectFor(pattern(context), vibrator, repeats)
        // USAGE_ALARM: allowed from the background, and not muted by the watch's ringer mode (Wear keeps
        // notification-usage vibration muted for apps; it was rejected as ignored_app_ops). Quiet modes
        // are honored by isQuietTime() above instead.
        vibrator.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
    }

    /** Builds [pattern] played [repeats] times back to back, separated by [HIGH_NOON_GAP_MILLIS]. */
    private fun effectFor(pattern: Pattern, vibrator: Vibrator, repeats: Int = 1): VibrationEffect = when (pattern) {
        Pattern.SWELL_TAPS ->
            if (vibrator.areAllPrimitivesSupported(
                    VibrationEffect.Composition.PRIMITIVE_SLOW_RISE,
                    VibrationEffect.Composition.PRIMITIVE_CLICK
                )
            ) {
                val composition = VibrationEffect.startComposition()
                repeat(repeats) { i ->
                    composition
                        .addPrimitive(VibrationEffect.Composition.PRIMITIVE_SLOW_RISE, 0.8f, if (i == 0) 0 else HIGH_NOON_GAP_MILLIS)
                        .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 1f, 180)
                        .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 1f, 160)
                        .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 1f, 160)
                }
                composition.compose()
            } else {
                // Approximation for motors without rich haptics: soft hum, then three sharp pulses.
                repeatedWaveform(
                    longArrayOf(0, 450, 180, 50, 160, 50, 160, 50),
                    intArrayOf(0, 70, 0, 255, 0, 255, 0, 255),
                    repeats
                )
            }
        Pattern.TRIPLE_KNOCK -> repeatedWaveform(
            longArrayOf(0, 90, 220, 90, 220, 90),
            intArrayOf(0, 255, 0, 255, 0, 255),
            repeats
        )
        Pattern.LONG_PULSE -> repeatedWaveform(
            longArrayOf(0, 900),
            intArrayOf(0, VibrationEffect.DEFAULT_AMPLITUDE),
            repeats
        )
    }

    /**
     * Concatenates a one-shot waveform [repeats] times. Each waveform starts with an off segment, which
     * becomes the gap between plays on repeats.
     */
    private fun repeatedWaveform(timings: LongArray, amplitudes: IntArray, repeats: Int): VibrationEffect {
        val allTimings = LongArray(timings.size * repeats)
        val allAmplitudes = IntArray(amplitudes.size * repeats)
        for (r in 0 until repeats) {
            timings.copyInto(allTimings, r * timings.size)
            amplitudes.copyInto(allAmplitudes, r * amplitudes.size)
            if (r > 0) allTimings[r * timings.size] = HIGH_NOON_GAP_MILLIS.toLong()
        }
        return VibrationEffect.createWaveform(allTimings, allAmplitudes, -1)
    }

    private fun isQuietTime(context: Context): Boolean {
        val filter = context.getSystemService(NotificationManager::class.java).currentInterruptionFilter
        val dndOn = filter != NotificationManager.INTERRUPTION_FILTER_ALL &&
            filter != NotificationManager.INTERRUPTION_FILTER_UNKNOWN
        val theaterOn = Settings.Global.getInt(context.contentResolver, "theater_mode_on", 0) == 1
        return dndOn || theaterOn
    }

    private fun alarmIntent(context: Context, boundaryMillis: Long): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, HourAlertReceiver::class.java).putExtra(EXTRA_BOUNDARY_MILLIS, boundaryMillis),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}

/**
 * Fires at a planetary hour boundary: nudge the complication, buzz, then arm the next one.
 *
 * The complication's timeline switches entries on its own, but a dimmed (ambient) watch face only
 * redraws about once a minute, so the new hour could appear up to a minute after the buzz. Pushing
 * fresh data at the boundary prompts an immediate redraw. We're already awake, so it costs ~nothing.
 */
class HourAlertReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val boundary = intent.getLongExtra(HourAlerts.EXTRA_BOUNDARY_MILLIS, 0L)
        val now = System.currentTimeMillis()
        val lateBy = now - boundary

        if (boundary > 0 && lateBy in -60_000L..HourAlerts.MAX_LATE_MILLIS &&
            HourAlerts.isEnabled(context) && HourAlerts.hasActiveSurface(context)
        ) {
            PlanetaryRefresh.requestComplicationRefresh(context)
            HourAlerts.buzz(context, emphasize = HourAlerts.isHighNoon(context, boundary))
        } else {
            Log.i("HourAlertReceiver", "Skipping buzz (lateBy=${lateBy}ms)")
        }
        // Never re-arm the boundary we just handled, even if we fired a hair early.
        HourAlerts.reschedule(context, after = maxOf(now, boundary))
    }
}
