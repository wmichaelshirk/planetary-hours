package dev.shirk.planetaryhours

import android.content.Context
import android.content.SharedPreferences
import android.os.UserManager
import android.util.Log
import java.util.concurrent.ConcurrentHashMap

/**
 * After a reboot, until the PIN is first entered ("Direct Boot"), an app's normal (credential-encrypted)
 * storage is locked and only components marked `directBootAware` run. The complication services are, so
 * the watch face gets real data instead of the system's "--" placeholders, and the few preferences they
 * read live in device-protected storage, which is readable then. Everything else (WorkManager, hour
 * alerts, location requests) waits for the unlock; BOOT_COMPLETED then refreshes everything.
 *
 * Device-protected storage is still encrypted at rest and private to the app, just not tied to the PIN.
 * Only the cached location (~1 km) and display settings are kept there.
 */
object DirectBoot {
    private const val TAG = "DirectBoot"
    private val migrated = ConcurrentHashMap.newKeySet<String>()

    fun isUserUnlocked(context: Context): Boolean =
        context.getSystemService(UserManager::class.java)?.isUserUnlocked ?: true

    /**
     * [name] in device-protected storage. The first call after unlocking moves any copy left in normal
     * storage by older versions of the app (a no-op once it has been moved).
     */
    fun prefs(context: Context, name: String): SharedPreferences {
        val app = context.applicationContext ?: context
        val deviceProtected = app.createDeviceProtectedStorageContext()
        if (name !in migrated && isUserUnlocked(app)) {
            if (deviceProtected.moveSharedPreferencesFrom(app, name)) {
                migrated.add(name)
            } else {
                Log.w(TAG, "Could not move $name to device-protected storage")
            }
        }
        return deviceProtected.getSharedPreferences(name, Context.MODE_PRIVATE)
    }
}
