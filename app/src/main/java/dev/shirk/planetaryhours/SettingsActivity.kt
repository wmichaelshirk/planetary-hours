package dev.shirk.planetaryhours

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.text.format.DateFormat
import android.util.Log
import android.view.View
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.edit
import androidx.core.net.toUri
import java.time.LocalDate
import java.util.Date

/**
 * The app's home screen, opened from the launcher and by tapping the complication or tile: status and
 * settings, including a way back if a permission was denied by accident. Future settings belong here.
 *
 * The Location row opens [MainActivity], the quick "refresh location" screen.
 */
class SettingsActivity : ComponentActivity() {

    private val alertsSwitch: Switch by lazy { findViewById(R.id.alerts_switch) }
    private val alertsSummary: TextView by lazy { findViewById(R.id.alerts_summary) }
    private val exactRow: View by lazy { findViewById(R.id.row_exact) }
    private val exactSummary: TextView by lazy { findViewById(R.id.exact_summary) }
    private val patternSummary: TextView by lazy { findViewById(R.id.pattern_summary) }
    private val locationSummary: TextView by lazy { findViewById(R.id.location_summary) }
    private val locationPermissionSummary: TextView by lazy { findViewById(R.id.location_permission_summary) }
    private val backgroundRow: View by lazy { findViewById(R.id.row_background) }
    private val backgroundSummary: TextView by lazy { findViewById(R.id.background_summary) }
    private val finalJSwitch: Switch by lazy { findViewById(R.id.final_j_switch) }
    private val finalJSummary: TextView by lazy { findViewById(R.id.final_j_summary) }
    private val riteSummary: TextView by lazy { findViewById(R.id.rite_summary) }

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        // Granted: fetch a fix right away (MainActivity does this and closes itself).
        if (result.values.any { it }) openLocationRefresh()
        updateUi()
    }

    private val backgroundPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) PlanetaryLocation.registerPassiveUpdates(this)
        updateUi()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        // Focused ScrollView receives rotary-crown scroll events.
        findViewById<ScrollView>(R.id.settings_scroll).requestFocus()

        findViewById<View>(R.id.row_alerts).setOnClickListener { onAlertsToggled(!HourAlerts.isEnabled(this)) }
        exactRow.setOnClickListener { openExactAlarmSettings() }
        findViewById<View>(R.id.row_pattern).setOnClickListener {
            HourAlerts.setPattern(this, HourAlerts.pattern(this).next())
            HourAlerts.buzz(this, force = true)
            updateUi()
        }
        findViewById<View>(R.id.row_test_vibration).setOnClickListener { HourAlerts.buzz(this, force = true) }
        findViewById<View>(R.id.row_test_noon_vibration).setOnClickListener {
            HourAlerts.buzz(this, force = true, emphasize = true)
        }
        findViewById<View>(R.id.row_final_j).setOnClickListener {
            KalendarSettings.setFinalJ(this, !KalendarSettings.finalJ(this))
            updateUi()
        }
        findViewById<View>(R.id.row_rite).setOnClickListener {
            KalendarSettings.cycleRite(this)
            updateUi()
        }
        findViewById<View>(R.id.row_location).setOnClickListener {
            if (PlanetaryLocation.hasLocationPermission(this)) openLocationRefresh() else requestLocationPermission()
        }
        findViewById<View>(R.id.row_location_permission).setOnClickListener {
            if (PlanetaryLocation.hasLocationPermission(this)) openAppSettings() else requestLocationPermission()
        }
        backgroundRow.setOnClickListener {
            when {
                !PlanetaryLocation.hasLocationPermission(this) -> requestLocationPermission()
                PlanetaryLocation.hasBackgroundPermission(this) -> openAppSettings()
                else -> requestBackgroundPermission()
            }
        }

        val version = try {
            packageManager.getPackageInfo(packageName, 0).versionName
        } catch (_: Exception) {
            null
        }
        findViewById<TextView>(R.id.version_text).text = getString(R.string.settings_version, version ?: "?")

        // First run: nothing cached yet, so go straight into location setup.
        if (savedInstanceState == null && PlanetaryLocation.getCached(this) == null) {
            if (PlanetaryLocation.hasLocationPermission(this)) openLocationRefresh() else requestLocationPermission()
        }
    }

    override fun onResume() {
        super.onResume()
        // Picks up anything changed in system settings (e.g. exact-alarm grant) while we were away.
        HourAlerts.reschedule(this)
        updateUi()
    }

    private fun updateUi() {
        val alertsOn = HourAlerts.isEnabled(this)
        val exactAllowed = HourAlerts.canUseExactAlarms(this)
        alertsSwitch.isChecked = alertsOn
        alertsSummary.text = when {
            !alertsOn -> getString(R.string.settings_alerts_off)
            !exactAllowed -> getString(R.string.settings_alerts_needs_exact)
            !HourAlerts.hasActiveSurface(this) -> getString(R.string.settings_alerts_no_surface)
            else -> HourAlerts.nextBoundary(this)
                ?.let { getString(R.string.settings_alerts_next, DateFormat.getTimeFormat(this).format(Date(it))) }
                ?: getString(R.string.settings_alerts_no_location)
        }

        exactRow.visibility = if (alertsOn) View.VISIBLE else View.GONE
        exactSummary.setText(if (exactAllowed) R.string.settings_exact_allowed else R.string.settings_exact_denied)
        patternSummary.text = getString(R.string.settings_pattern_summary, getString(HourAlerts.pattern(this).labelRes))

        // Today's date as an example of the chosen style.
        val finalJ = KalendarSettings.finalJ(this)
        val example = MedievalCalendar.romanDate(LocalDate.now()).format(finalJ)
        finalJSwitch.isChecked = finalJ
        finalJSummary.text = getString(
            if (finalJ) R.string.settings_final_j_on else R.string.settings_final_j_off, example
        )
        riteSummary.text = KalendarSettings.rite(this)?.let { rite ->
            val label = getString(
                if (rite == Liturgy.Rite.SARUM) R.string.settings_rite_sarum else R.string.settings_rite_prayer_book
            )
            val today = Liturgy.day(LocalDate.now(), rite, finalJ).observance?.fullName
                ?: getString(R.string.settings_rite_feria)
            getString(R.string.settings_rite_summary, label, today)
        } ?: getString(R.string.settings_rite_off)

        locationSummary.text = PlanetaryLocation.getCached(this)
            ?.let { (lat, lon) -> getString(R.string.settings_location_set, lat, lon) }
            ?: getString(R.string.settings_location_missing)

        val hasLocation = PlanetaryLocation.hasLocationPermission(this)
        locationPermissionSummary.setText(
            if (hasLocation) R.string.settings_permission_allowed else R.string.settings_permission_denied
        )
        backgroundSummary.setText(
            when {
                !hasLocation -> R.string.settings_background_needs_location
                PlanetaryLocation.hasBackgroundPermission(this) -> R.string.settings_background_allowed
                else -> R.string.settings_background_denied
            }
        )
    }

    private fun onAlertsToggled(enabled: Boolean) {
        HourAlerts.setEnabled(this, enabled)
        // Exact timing is required (no inexact fallback), so ask the moment alerts are turned on.
        if (enabled && !HourAlerts.canUseExactAlarms(this)) openExactAlarmSettings()
        updateUi()
    }

    private fun openExactAlarmSettings() {
        try {
            startActivity(HourAlerts.exactAlarmSettingsIntent(this))
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "No exact-alarm settings screen; falling back to app info", e)
            if (!openAppSettings()) {
                Toast.makeText(this, R.string.settings_exact_unavailable, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun openLocationRefresh() {
        startActivity(Intent(this, MainActivity::class.java))
    }

    private fun requestLocationPermission() {
        requestOrOpenSettings(Manifest.permission.ACCESS_FINE_LOCATION) {
            locationPermissionLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            )
        }
    }

    private fun requestBackgroundPermission() {
        requestOrOpenSettings(Manifest.permission.ACCESS_BACKGROUND_LOCATION) {
            PlanetaryLocation.markAskedForBackground(this)
            backgroundPermissionLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
        }
    }

    /**
     * After a permission has been denied for good, the system no longer shows its dialog, so the only
     * way back is the app's system settings page. We treat "asked before and no rationale" as that state.
     */
    private fun requestOrOpenSettings(permission: String, request: () -> Unit) {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        val askedBefore = prefs.getBoolean("asked_$permission", false) ||
            (permission == Manifest.permission.ACCESS_BACKGROUND_LOCATION && PlanetaryLocation.hasAskedForBackground(this))
        if (askedBefore && !shouldShowRequestPermissionRationale(permission)) {
            openAppSettings()
        } else {
            prefs.edit { putBoolean("asked_$permission", true) }
            request()
        }
    }

    private fun openAppSettings(): Boolean = try {
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:$packageName".toUri()))
        true
    } catch (e: ActivityNotFoundException) {
        Log.w(TAG, "No app details settings screen", e)
        false
    }

    private companion object {
        const val TAG = "SettingsActivity"
        const val PREFS_NAME = "settings_ui_prefs"
    }
}
