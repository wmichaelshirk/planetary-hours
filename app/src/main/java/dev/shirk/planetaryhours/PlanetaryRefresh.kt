package dev.shirk.planetaryhours

import android.content.ComponentName
import android.content.Context
import android.util.Log
import androidx.wear.tiles.TileService
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceUpdateRequester
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

object PlanetaryRefresh {
    private const val TAG = "PlanetaryRefresh"
    private const val DAILY_WORK_NAME = "daily_planetary_refresh"

    /**
     * Asks the system to re-query the complication and tile, and re-arms the hour alert. Uses the application context so it is
     * safe to call from a BroadcastReceiver (receiver contexts cannot bind to services).
     */
    fun requestRefresh(context: Context) {
        val appContext = context.applicationContext
        requestComplicationRefresh(appContext)
        try {
            TileService.getUpdater(appContext).requestUpdate(PlanetaryTileService::class.java)
        } catch (e: Exception) {
            Log.e(TAG, "Tile refresh failed", e)
        }
        // Hour boundaries move with location/time/time zone, so re-arm the alert too.
        try {
            HourAlerts.reschedule(appContext)
        } catch (e: Exception) {
            Log.e(TAG, "Hour alert reschedule failed", e)
        }
    }

    /** Asks watch faces to re-query the complications (which also makes them redraw them). */
    fun requestComplicationRefresh(context: Context) {
        val appContext = context.applicationContext
        // The Kalendar's day boundaries move with the clock and time zone too; the astrolabe location
        // follows location moves and (when there is no fix) the time zone's meridian.
        for (service in listOf(
            PlanetaryComplicationService::class.java,
            KalendarComplicationService::class.java,
            LiturgicalDayComplicationService::class.java,
            LocationComplicationService::class.java
        )) {
            try {
                ComplicationDataSourceUpdateRequester
                    .create(appContext, ComponentName(appContext, service))
                    .requestUpdateAll()
            } catch (e: Exception) {
                Log.e(TAG, "Complication refresh failed for ${service.simpleName}", e)
            }
        }
    }

    /** Idempotent: schedules the once-a-day recompute if it isn't already scheduled. */
    fun ensureScheduled(context: Context) {
        val request = PeriodicWorkRequestBuilder<DailyRefreshWorker>(1, TimeUnit.DAYS).build()
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniquePeriodicWork(DAILY_WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
    }
}

/**
 * Runs once a day. Checks the last known location (no GPS), re-registers passive location updates
 * (they're dropped on reboot/app update), and pushes a fresh multi-day timeline to the UI.
 */
class DailyRefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        PlanetaryLocation.refreshFromLastKnown(applicationContext)
        PlanetaryLocation.registerPassiveUpdates(applicationContext)
        PlanetaryRefresh.requestRefresh(applicationContext)
        return Result.success()
    }
}
