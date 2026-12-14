package app.threefoldlauncher.wallpaper

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.ZonedDateTime

/**
 * Draws the next day on the lock screen ([DailyLock]) when its alarm goes off, shortly after midnight.
 * The alarm is inexact and allowed while the phone is idle, so it needs no special permission; Android
 * may deliver it up to an hour late, and the launcher catches up whenever it comes to the front. Alarms
 * don't survive a restart, but the launcher sets it again when it comes to the front, which it does right
 * after the phone starts.
 */
class DailyLockReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                WallpaperRepository(context).refreshDailyLock()
            } catch (e: RuntimeException) {
                Log.w(TAG, "Couldn't draw the day on the lock screen", e)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private const val TAG = "DailyLockReceiver"

        /** Sets the alarm for the coming midnight, replacing any earlier one. */
        fun schedule(context: Context) {
            val alarms = context.getSystemService(AlarmManager::class.java) ?: return
            val at = DailyLock.nextRun(ZonedDateTime.now()).toInstant().toEpochMilli()
            try {
                alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent(context))
            } catch (e: SecurityException) {
                Log.w(TAG, "Couldn't set the lock-screen alarm", e)
            }
        }

        fun cancel(context: Context) {
            context.getSystemService(AlarmManager::class.java)?.cancel(intent(context))
        }

        private fun intent(context: Context): PendingIntent = PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, DailyLockReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }
}
