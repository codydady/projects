package com.sd.nithyadharma.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.sd.nithyadharma.NithyaDharmaApp
import com.sd.nithyadharma.util.AlarmSlotNotificationHelpers.checkAndSendDailyHCNotifications
import com.sd.nithyadharma.util.AlarmSlotNotificationHelpers.checkDPForChandraashtamamAndSaveIfFound
import com.sd.nithyadharma.util.AlarmSlotNotificationHelpers.createHinduCalendarNotificationsAndSetHinduCalendar
import com.sd.nithyadharma.util.AlarmSlotNotificationHelpers.createSlotChangeCards
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

class AlarmReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "AlarmReceiver"
    }

    override fun onReceive(context: Context, intent: Intent) {
        Log.d(TAG, "Alarm triggered! Action: ${intent.action}")

        val typeName = intent.getStringExtra(AlarmScheduler.EXTRA_ALARM_TYPE)
        val alarmType = typeName?.let { runCatching { AlarmType.valueOf(it) }.getOrNull() }

        val pendingResult = goAsync()
        val appContext = context.applicationContext ?: context

        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                when (alarmType) {
                    AlarmType.DAILY_SCHEDULE -> handleDailySchedule(appContext)
                    AlarmType.DP_EXPIRY -> handleHinduCalendarExpiry(appContext)
                    AlarmType.SLOT_CHANGE -> handleSlotChange(appContext)
                    null -> {
                        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
                            handleBootCompleted(appContext)
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Alarm execution error", e)
            } finally {
                try {
                    pendingResult.finish()
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to finish PendingResult", e)
                }
            }
        }
    }

    private suspend fun handleDailySchedule(appContext: Context) {
        Log.d(TAG, "Executing Daily Schedule Notifications...")
        NithyaDharmaApp.awaitEphemerisReady()

        val preferencesManager = PreferencesManager(appContext)
        checkAndSendDailyHCNotifications(appContext, preferencesManager)
        checkDPForChandraashtamamAndSaveIfFound(appContext, preferencesManager)
        AlarmScheduler.scheduleDailyMorningFixedAlarm(appContext)
    }

    private suspend fun handleHinduCalendarExpiry(appContext: Context) {
        Log.d(TAG, "alarm Handling Dynamic Panchangam Expiry...")
        NithyaDharmaApp.awaitEphemerisReady()

        val nextDpRefreshDttm = createHinduCalendarNotificationsAndSetHinduCalendar(
            appContext = appContext
        )

        Log.d(TAG, "in the alarm after add card")

        val expiryEpochMs = nextDpRefreshDttm
            .atZone(Constants.userLocation.zoneId)
            .toInstant()
            .toEpochMilli()

        AlarmScheduler.schedulePanchangamExpiry(appContext, expiryEpochMs)
    }

    private suspend fun handleSlotChange(appContext: Context) {
        Log.d(TAG, "Handling Slot Change...")

        val preferencesManager = PreferencesManager(appContext)
        val nextSlotBoundaryEpochMs = createSlotChangeCards(
            appContext = appContext,
            preferencesManager = preferencesManager
        )

        AlarmScheduler.scheduleSlotChange(appContext, nextSlotBoundaryEpochMs)
    }

    private suspend fun handleBootCompleted(appContext: Context) {
        Log.d(TAG, "Device rebooted. Re-bootstrapping alarms...")
        AlarmScheduler.bootstrapAppAlarms(appContext)
    }
}