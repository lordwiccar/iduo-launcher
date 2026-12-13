package media.whitewhale.iduo

import android.app.NotificationManager
import android.content.Context

/**
 * Remembers which version the user last ran, so Home can say once that iDuo has been updated, with a
 * link to the changelog. It needs no permission and stays on this device.
 */
internal object UpdateNotice {
    private const val PREFS = "update_notice"
    private const val LAST_VERSION = "lastVersion"
    private const val PENDING = "pending"
    // Versions up to 1.2.0 announced updates with a notification on this channel.
    private const val OLD_CHANNEL = "updates"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /**
     * Main thread, on resume. The version name to announce on Home, or null. A first install records
     * its version without an announcement; an update keeps the announcement until [dismiss].
     */
    fun pending(context: Context): String? {
        val prefs = prefs(context)
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        val last = prefs.getLong(LAST_VERSION, 0L)
        if (last != info.longVersionCode) {
            // Without a recorded version, an install time older than the last update still means an update.
            val updated = if (last == 0L) info.firstInstallTime < info.lastUpdateTime else last < info.longVersionCode
            prefs.edit().putLong(LAST_VERSION, info.longVersionCode).putBoolean(PENDING, updated)
                .remove("enabled").remove("asked").apply()
            runCatching { context.getSystemService(NotificationManager::class.java).deleteNotificationChannel(OLD_CHANNEL) }
        }
        return if (prefs.getBoolean(PENDING, false)) info.versionName.orEmpty() else null
    }

    fun dismiss(context: Context) = prefs(context).edit().putBoolean(PENDING, false).apply()
}
