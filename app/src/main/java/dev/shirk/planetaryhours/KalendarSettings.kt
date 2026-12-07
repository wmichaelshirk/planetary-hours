package dev.shirk.planetaryhours

import android.content.Context
import androidx.core.content.edit

/** User preferences for the Kalendar complication. */
object KalendarSettings {
    private const val PREFS_NAME = "kalendar_prefs"
    private const val KEY_FINAL_J = "final_j"
    private const val KEY_RITE = "rite"
    private const val RITE_OFF = "OFF"

    /** Write a final i as j (viij). Off for watch faces that force capitals, where "VIIJ" would be wrong. */
    fun finalJ(context: Context) = prefs(context).getBoolean(KEY_FINAL_J, true)

    fun setFinalJ(context: Context, enabled: Boolean) {
        prefs(context).edit { putBoolean(KEY_FINAL_J, enabled) }
        PlanetaryRefresh.requestComplicationRefresh(context)
    }

    /** Whose kalendar names the liturgical day; null shows luna every day. Defaults to Sarum. */
    fun rite(context: Context): Liturgy.Rite? {
        val stored = prefs(context).getString(KEY_RITE, Liturgy.Rite.SARUM.name)
        return Liturgy.Rite.entries.firstOrNull { it.name == stored }
    }

    fun setRite(context: Context, rite: Liturgy.Rite?) {
        prefs(context).edit { putString(KEY_RITE, rite?.name ?: RITE_OFF) }
        PlanetaryRefresh.requestComplicationRefresh(context)
    }

    /** Sarum → Prayer Book → Off → Sarum. */
    fun cycleRite(context: Context) = setRite(
        context,
        when (rite(context)) {
            Liturgy.Rite.SARUM -> Liturgy.Rite.PRAYER_BOOK
            Liturgy.Rite.PRAYER_BOOK -> null
            null -> Liturgy.Rite.SARUM
        }
    )

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
