package com.sd.nithyadharma.util

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.core.app.AlarmManagerCompat
import androidx.core.content.ContextCompat
import java.time.ZonedDateTime

/**
 * Enum defining all distinct alarm categories and their base request codes.
 */
enum class AlarmType(val requestCode: Int) {
    DAILY_SCHEDULE(1001),
    DP_EXPIRY(1002),
    SLOT_CHANGE(1003)
}

object AlarmScheduler {

    private const val TAG = "AlarmScheduler"
    const val EXTRA_ALARM_TYPE = "EXTRA_ALARM_TYPE"

    /**
     * Call this during app startup or phone boot to ensure base alarms are set.
     */
    @RequiresApi(Build.VERSION_CODES.O)
    fun bootstrapAppAlarms(
        context: Context,
        initialExpiryEpochMs: Long? = null,
        initialSlotEpochMs: Long? = null
    ) {
        val appContext = context.applicationContext ?: context

        // 1. Schedule Daily Morning Alarm
        scheduleDailyMorningFixedAlarm(appContext)

        // 2. Schedule Initial Dynamic Panchangam Expiry if timestamp provided
        initialExpiryEpochMs?.let { expiry ->
            schedulePanchangamExpiry(appContext, expiry)
        }

        // 3. Schedule Initial Slot Change Boundary if timestamp provided
        initialSlotEpochMs?.let { slotBoundary ->
            scheduleSlotChange(appContext, slotBoundary)
        }
    }

    @RequiresApi(Build.VERSION_CODES.O)
    fun scheduleDailyMorningFixedAlarm(context: Context) {
        val nextScheduledMillis = calculateNextStaticPanchAndNotificatonMillis()
//        Log.d(TAG, "Static Panchangam next at $nextScheduledMillis")
        scheduleExact(context, AlarmType.DAILY_SCHEDULE, nextScheduledMillis)
    }

    @RequiresApi(Build.VERSION_CODES.O)
    fun schedulePanchangamExpiry(context: Context, expiryEpochMs: Long) {
        if (expiryEpochMs <= 0L) {
            Log.w(TAG, "Skipping schedulePanchangamExpiry due to invalid timestamp: $expiryEpochMs")
            return
        }
        scheduleExact(context, AlarmType.DP_EXPIRY, expiryEpochMs)
    }

    @RequiresApi(Build.VERSION_CODES.O)
    fun scheduleSlotChange(context: Context, triggerEpochMs: Long) {
        if (triggerEpochMs <= 0L) {
            Log.w(TAG, "Skipping scheduleSlotChange due to invalid timestamp: $triggerEpochMs")
            return
        }
        scheduleExact(context, AlarmType.SLOT_CHANGE, triggerEpochMs)
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun scheduleExact(context: Context, alarmType: AlarmType, triggerEpochMs: Long) {
        try {
            val appContext = context.applicationContext ?: context
            val alarmManager = ContextCompat.getSystemService(appContext, AlarmManager::class.java)
            if (alarmManager == null) {
                Log.e(TAG, "AlarmManager service unavailable; cannot schedule ${alarmType.name}")
                return
            }

            val intent = Intent(appContext, AlarmReceiver::class.java).apply {
                putExtra(EXTRA_ALARM_TYPE, alarmType.name)
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            val pendingIntent = PendingIntent.getBroadcast(
                appContext,
                alarmType.requestCode,
                intent,
                flags
            )

            AlarmManagerCompat.setExactAndAllowWhileIdle(
                alarmManager,
                AlarmManager.RTC_WAKEUP,
                triggerEpochMs,
                pendingIntent
            )
        } catch (e: SecurityException) {
            Log.e(TAG, "SecurityException scheduling exact alarm for ${alarmType.name}", e)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to schedule alarm for ${alarmType.name}", e)
        }
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun calculateNextStaticPanchAndNotificatonMillis(): Long {
        val zoneId = Constants.userLocation.zoneId
        val now = ZonedDateTime.now(zoneId)
        var target = now
            .withHour(Constants.NOTIFICATION_SCHEDULE_HOUR)
            .withMinute(Constants.NOTIFICATION_SCHEDULE_MINUTE)
            .withSecond(0)
            .withNano(0)

        if (!target.isAfter(now)) {
            target = target.plusDays(1)
        }
        return target.toInstant().toEpochMilli()
    }
}