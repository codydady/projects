package com.sd.nithyadharma

import android.app.Application
import android.util.Log
import com.sd.nithyadharma.dao.AppDatabase
import com.sd.nithyadharma.model.HinduCalendarAttr.HinduCalendar
import com.sd.nithyadharma.util.AlarmScheduler
import com.sd.nithyadharma.util.CommonFunctions
import com.sd.nithyadharma.util.Constants
import com.sd.nithyadharma.util.LocationTracker
import com.sd.nithyadharma.util.ObservanceRepository
import com.sd.nithyadharma.util.PanchangamCalculator
import com.sd.nithyadharma.util.PreferencesManager
import com.sd.nithyadharma.util.QuoteOfTheDay
import com.sd.nithyadharma.util.SlotManager
import com.sd.nithyadharma.util.TTSManager
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.cancellation.CancellationException

class NithyaDharmaApp : Application() {

    companion object {
        private const val TAG = "NithyaDharmaApp"

        lateinit var instance: NithyaDharmaApp
            private set

        private val ephemerisReady = CompletableDeferred<Unit>()

        suspend fun awaitEphemerisReady() {
            ephemerisReady.await()
        }
    }

    lateinit var preferencesManager: PreferencesManager
        private set

    lateinit var observanceRepository: ObservanceRepository
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()

        instance = this

        preferencesManager = PreferencesManager(this)
        CommonFunctions.init(preferencesManager)

        observanceRepository = ObservanceRepository(preferencesManager)

        AppDatabase.getDatabase(applicationContext)

        LocationTracker.initialize(applicationContext)
        TTSManager.initialize(applicationContext)
        QuoteOfTheDay.init(this, R.raw.daily_wisdom_365)

        appScope.launch {
            try {
                // Step 1: Copy ephemeris files & initialize engine first
                withContext(Dispatchers.IO) {
                    copyEphemerisFiles()
                }
                PanchangamCalculator.initializeEphimeris(applicationContext)

                // Signal that ephemeris is ready for any waiting consumers
                ephemerisReady.complete(Unit)

                // Brief breathing room before kicking off heavier calendar & alarm work
                delay(250L)

                // Step 2: Downstream startup processes
                val currentDp = initialiseCurrentPanchangam()

                try {
                    CommonFunctions.refreshObservanceCache(observanceRepository)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e(TAG, "Observance cache refresh failed during startup", e)
                }

                val expiryEpochMs = currentDp.expiryDttm
                    .atZone(Constants.userLocation.zoneId)
                    .toInstant()
                    .toEpochMilli()

                SlotManager.refreshSlot()
                val nextSlotBoundaryEpochMs = SlotManager.getNextSlotBoundaryEpochMs()

                AlarmScheduler.bootstrapAppAlarms(
                    context = applicationContext,
                    initialExpiryEpochMs = expiryEpochMs,
                    initialSlotEpochMs = nextSlotBoundaryEpochMs
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ephemerisReady.completeExceptionally(e)
                Log.e(TAG, "Background initialization failed in onCreate", e)
            }
        }
    }

    private suspend fun initialiseCurrentPanchangam(): HinduCalendar {
        val currentDp = withContext(Dispatchers.Default) {
            PanchangamCalculator.calculateHinduCalendarDetails(
                currDttm = CommonFunctions.getCurrentDateTime()
            )
        }
        preferencesManager.setHinduCalendar(currentDp)
        return currentDp
    }

    private fun copyEphemerisFiles() {
        val epheDir = File(filesDir, "ephe")
        if (!epheDir.exists()) epheDir.mkdirs()

        listOf("sepl_18.se1", "semo_18.se1").forEach { fileName ->
            val destFile = File(epheDir, fileName)

            if (!destFile.exists() || destFile.length() == 0L) {
                try {
                    assets.open("ephe/$fileName").use { input ->
                        destFile.outputStream().use { output ->
                            input.copyTo(output)
                            output.flush()
                        }
                    }
                    Log.d(TAG, "Successfully copied $fileName (${destFile.length()} bytes)")
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to copy $fileName", e)
                    destFile.delete()
                }
            }
        }
    }
}