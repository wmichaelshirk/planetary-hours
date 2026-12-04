package dev.shirk.planetaryhours

import android.content.Context
import androidx.core.content.edit

/** User preferences for the Kalendar complication. */
object KalendarSettings {
    private const val PREFS_NAME = "kalendar_prefs"
    private const val KEY_FINAL_J = "final_j"

    /** Write a final i as j (viij). Off for watch faces that force capitals, where "VIIJ" would be wrong. */
    fun finalJ(context: Context) = prefs(context).getBoolean(KEY_FINAL_J, true)

    fun setFinalJ(context: Context, enabled: Boolean) {
        prefs(context).edit { putBoolean(KEY_FINAL_J, enabled) }
        PlanetaryRefresh.requestComplicationRefresh(context)
    }

    /** Device-protected, so the complication can read it before the first unlock. */
    private fun prefs(context: Context) = DirectBoot.prefs(context, PREFS_NAME)
}
