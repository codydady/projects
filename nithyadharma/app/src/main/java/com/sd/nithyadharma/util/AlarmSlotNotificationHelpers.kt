package com.sd.nithyadharma.util

import LocaleManager
import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.RingtoneManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.sd.nithyadharma.MainActivity
import com.sd.nithyadharma.NithyaDharmaApp
import com.sd.nithyadharma.R
import com.sd.nithyadharma.cards.CardFactory
import com.sd.nithyadharma.cards.CardMode
import com.sd.nithyadharma.cards.CardType
import com.sd.nithyadharma.dao.CardRepository
import com.sd.nithyadharma.model.Audio_Files
import com.sd.nithyadharma.model.HinduCalendarAttr.HinduCalendar
import com.sd.nithyadharma.model.HinduCalendarAttr.rasiName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.coroutines.cancellation.CancellationException
import kotlin.random.Random

object AlarmSlotNotificationHelpers {

    private const val TAG = "AlarmSlotNotificationHelpers"

    object AlarmNotificationChannel {
        const val CHANNEL_ID = "nithya_dharma_channel"
        const val CHANNEL_NAME = "Daily Dharma Reminders"
    }

    private fun resolveApp(context: Context): NithyaDharmaApp? {
        return (context.applicationContext as? NithyaDharmaApp)
            ?: NithyaDharmaApp.instance
    }

    suspend fun checkAndSendDailyHCNotifications(
        appContext: Context,
        preferencesManager: PreferencesManager
    ) {
        try {
            Log.d("AlarmReceiver", "Executing Daily Observance Notifications...")

            val currentLang = CommonFunctions.getCurrentLanguage()
            val observanceRepository = resolveApp(appContext)?.observanceRepository ?: run {
                Log.w(TAG, "ObservanceRepository unavailable; skipping daily HC notifications")
                return
            }

            val today = LocalDate.now(Constants.userLocation.zoneId)
            val earlyReminderDays = preferencesManager.getEarlyReminder().first()

            Log.d("AlarmReceiver", "Early reminder days: $earlyReminderDays")

            val outputFormat = DateTimeFormatter.ofPattern(
                "MMMM d",
                Locale.getDefault()
            )

            val maxDays = maxOf(1, earlyReminderDays)

            for (daysDiff in 0..maxDays) {
                val eventDate = today.plusDays(daysDiff.toLong())

                val title = when {
                    daysDiff == 0 ->
                        LocaleManager.getString("cmn_todaysevent", currentLang)

                    daysDiff == 1 ->
                        LocaleManager.getString("cmn_tomorrowevent", currentLang)

                    // todo , just to declutter
//                    daysDiff in 2..earlyReminderDays &&
//                            Constants.PAYING_CUSTOMER ->
//                        LocaleManager.getString("cmn_futureevent", currentLang)

                    else -> null
                } ?: continue

                val events = observanceRepository.getObservances(eventDate)
                if (events.isEmpty()) continue

                val formattedDate = eventDate.format(outputFormat)

                events.forEach { event ->
                    val occasionDtl = LocaleManager.getString(
                        "hc_${event.name.lowercase(Locale.ROOT)}",
                        currentLang
                    )

                    val notificationText = "$occasionDtl on $formattedDate"
                    val notificationId = Random.nextInt(1, Int.MAX_VALUE)

                    sendNotification(
                        appContext,
                        title,
                        notificationText,
                        notificationId
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Error in checkAndSendDailyHCNotifications", e)
        }
    }

    fun sendNotification(
        context: Context,
        title: String,
        notificationText: String,
        notificationId: Int,
        imageBitmap: Bitmap? = null
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        createNotificationChannel(context)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val defaultSoundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

        val notificationBuilder = NotificationCompat.Builder(context, AlarmNotificationChannel.CHANNEL_ID)
            .setSmallIcon(R.drawable.om_notification)
            .setContentTitle(title)
            .setContentText(notificationText)
            .setSound(defaultSoundUri)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setDefaults(NotificationCompat.DEFAULT_ALL)

        if (imageBitmap != null) {
            notificationBuilder
                .setLargeIcon(imageBitmap)
                .setStyle(
                    NotificationCompat.BigPictureStyle()
                        .bigPicture(imageBitmap)
                        .bigLargeIcon(null as Bitmap?)
                )
        } else {
            notificationBuilder.setStyle(
                NotificationCompat.BigTextStyle().bigText(notificationText)
            )
        }

        try {
            NotificationManagerCompat.from(context).notify(notificationId, notificationBuilder.build())
        } catch (e: Exception) {
            Log.e("AlarmReceiver", "Failed to show notification", e)
        }
    }

    private fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                AlarmNotificationChannel.CHANNEL_ID,
                AlarmNotificationChannel.CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Reminders for daily rituals and festival starts."
            }
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    suspend fun addGreetingCard(preferencesManager: PreferencesManager) {
        try {
            Log.d("AlarmNotificationHelper", "addGreetingCard generated successfully")
            val userName = preferencesManager.getCustomerInfo().first().name
            val currDttm = CommonFunctions.getCurrentDateTime()
            val greeting = if (currDttm.hour < 12) "good_morning" else "good_evening"
            val motto = "greeting_motto"

            val dayOfYear: Int = LocalDate.now().dayOfYear
            val quote: WisdomQuote = QuoteOfTheDay.quoteForDay(dayOfYear)
            Log.d("AlarmNotificationHelper", "addGreetingCard , dayOfYear $dayOfYear, quote $quote")

            val quoteJson: String = Json.encodeToString(quote)

            val notificationData = mapOf(
                "name" to JsonPrimitive(userName),
                "greeting" to JsonPrimitive(greeting),
                "motto" to JsonPrimitive(motto),
                "quote" to JsonPrimitive(quoteJson)
            )

            val card = CardFactory.makeCard(
                mode = CardMode.WRITE_FG,
                type = CardType.GREETING,
                customParams = notificationData
            )

            CardRepository.saveAndAddCard(preferencesManager, card)

        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("AlarmNotificationHelper", "Error generating greeting card", e)
        }
    }

    suspend fun createHinduCalendarNotificationsAndSetHinduCalendar(
        appContext: Context
    ): LocalDateTime {
        Log.d("AlarmReceiver", "in the alarm for calculateHinduCalendarDetails")

        val preferencesManager = PreferencesManager(appContext)
        val currDttm = LocalDateTime.now(Constants.userLocation.zoneId)

        val previousDp = preferencesManager.getHinduCalendar().first()
        val currentDp = PanchangamCalculator.calculateHinduCalendarDetails(
            currDttm = currDttm
        )

        if (previousDp != null) {
            val result = findDPNotificationCause(previousDp, currentDp, currDttm)

            result?.let { (title, message, untilTime) ->
                // ignore if its yoga or karana as it would be too much
                if ( title != "str_yg" && title != "str_kr" ) {
                    saveDpAndTriggerPanchangaNotification(
                        appContext = appContext,
                        title = title,
                        message = message,
                        untilTime = untilTime,
                        score = currentDp.score
                    )
                }
            }
        } else {
            Log.d(TAG, "previousDp is null; saving initial baseline without diff notification")
        }

        preferencesManager.setHinduCalendar(currentDp)
        return currentDp.expiryDttm
    }

    private fun findDPNotificationCause(
        oldDp: HinduCalendar,
        newDp: HinduCalendar,
        currentDttm: LocalDateTime
    ): Triple<String, String, String>? {

//        Log.i("findDPNotificationCause", "entered formatPanchangamNotification 2 args")

        val timeFormatter = DateTimeFormatter.ofPattern("hh:mm a")

        var title: String? = null
        var message: String? = null
        var untilTime: String? = null

        if (oldDp.thithi != newDp.thithi && newDp.thithi != null) {
            title = "str_tt"
            message = "pa_${oldDp.thithi} | pa_${newDp.thithi}".lowercase()
            untilTime = newDp.thithiEndTime?.format(timeFormatter) ?: "11:59 PM"

        } else if (oldDp.nakshatra != newDp.nakshatra && newDp.nakshatra != null) {
            title = "str_nk"
            message = "pa_${oldDp.nakshatra} | pa_${newDp.nakshatra}".lowercase()
            untilTime = newDp.nakshatraEndTime?.format(timeFormatter) ?: "11:59 PM"

        } else if (oldDp.yoga != newDp.yoga && newDp.yoga != null) {
            title = "str_yg"
            message = "pa_${oldDp.yoga} | pa_${newDp.yoga}".lowercase()
            untilTime = newDp.yogaEndTime?.format(timeFormatter) ?: "11:59 PM"

        } else if (oldDp.karana != newDp.karana && newDp.karana != null) {
            title = "str_kr"
            message = "pa_${oldDp.karana} | pa_${newDp.karana}".lowercase()
            untilTime = newDp.karanaEndTime?.format(timeFormatter) ?: "11:59 PM"
        }

        // if one of the above happened
//        if (title != null && message != null && untilTime != null) {
//            return Triple(title, message, untilTime)
//        }

        if (title == null) {
            val sunrise = newDp.sunrise
            val sunset = newDp.sunset
            val now = CommonFunctions.getCurrentDateTime()

            if (sunrise != null && sunset != null) {
                val (rahuKalam, yamaGandam, _) = getRahuKaalamYamaGandamGulikaiPeriods(
                    now.dayOfWeek,
                    sunrise,
                    sunset,
                    useDynamic = false
                )
                /* imp end is never captured as its a time comparison and currentdttm
                            most likely beats the rahu or yama end as it can happen anywhere in the
                            minute whereas the former would be on sec 0. its okay to ignore that - important
                         */
                val bufferSeconds = 5L
                // --- Rahu Kalam / Yamagandam checks ---

                if (rahuKalam != null) {
                    val rahuStart = currentDttm.toLocalDate().atTime(rahuKalam.start)
                    val rahuEnd = currentDttm.toLocalDate().atTime(rahuKalam.end)

                    val isRahuActive =
                        currentDttm >= rahuStart && currentDttm <= rahuEnd

                    val isRahuJustEnded =
                        currentDttm > rahuEnd &&
                                currentDttm <= rahuEnd.plusSeconds(bufferSeconds)

                    if (isRahuActive || isRahuJustEnded) {
                        title = "str_rg"
                        message = if (isRahuJustEnded) "str_mudivu" else "str_arambam"
                        untilTime = newDp.expiryDttm.format(timeFormatter)
                    }
                }

                if (title == null && yamaGandam != null) {
                    val yamaStart = currentDttm.toLocalDate().atTime(yamaGandam.start)
                    val yamaEnd = currentDttm.toLocalDate().atTime(yamaGandam.end)

                    val isYamaActive =
                        currentDttm >= yamaStart && currentDttm <= yamaEnd

                    val isYamaJustEnded =
                        currentDttm > yamaEnd &&
                                currentDttm <= yamaEnd.plusSeconds(bufferSeconds)

                    if (isYamaActive || isYamaJustEnded) {
                        title = "str_ya"
                        message = if (isYamaJustEnded) "str_mudivu" else "str_arambam"
                        untilTime = newDp.expiryDttm.format(timeFormatter)
                    }
                }
            }
        }

        if (title == null) {
            Log.i("findDPNotificationCause", "not even rg or yama , wth ?")
        }

        /* imp - i am changing the until time to the next closest expiry time
            so users will know when the value changes. the dpnotification card
            round score is not self explaining so i am doing making it explicit
        */
        untilTime = newDp.expiryDttm.format(timeFormatter) //todo we are forcing this for the card func must be cleaner

        return if (title != null && message != null && untilTime != null) {
            Triple(title, message, untilTime)
        } else {
            null
        }
    }

    private suspend fun saveDpAndTriggerPanchangaNotification(
        appContext: Context,
        title: String,
        message: String,
        untilTime: String,
        score: Int
    ) {
        Log.d("AlarmNotificationHelper", "inside triggerNotification ")

        val notificationData = mapOf(
            "title" to JsonPrimitive(title),
            "message" to JsonPrimitive(message),
            "untilTime" to JsonPrimitive(untilTime),
            "score" to JsonPrimitive(score)
        )

        val card = CardFactory.makeCard(
            mode = CardMode.WRITE_FG,
            type = CardType.DP_NOTIFICATION,
            customParams = notificationData
        )
        Log.d("AlarmNotificationHelper", "triggerNotification after making card")

        val preferencesManager = PreferencesManager(appContext)
        CardRepository.saveAndAddCard(preferencesManager, card)
    }

    suspend fun addRasiPalanCard(appContext: Context, preferencesManager: PreferencesManager) {
        try {
            val userRasi = preferencesManager.getCustomerInfo().first().rasi
            val calculator = HoroscopeCalculator()
            val currentPlanetaryPositions = calculator.calcPlanetaryPositions()
            val todaysRasiPalanReport = RasiPalanEngine.generateRasiPalanReport(userRasi, currentPlanetaryPositions)
            Log.d("AlarmNotificationHelper", "todaysRasiPalanReport card generated successfully")

            val reportJson = Json.encodeToString(todaysRasiPalanReport)
            val customParams = mapOf("rasi_palan_data" to JsonPrimitive(reportJson))

            val card = CardFactory.makeCard(
                mode = CardMode.WRITE_FG,
                type = CardType.RASI_PALAN,
                customParams = customParams
            )
            CardRepository.saveAndAddCard(preferencesManager, card)

            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val notificationTitle = CommonFunctions.getLocaleAwareString("rasi_palan")
                    val rasiPalan = Json.decodeFromString<DailyRasiPalanReport>(reportJson)
                    val rasiKey = "pa_$userRasi".lowercase()
                    val rasiPalanScore = "${CommonFunctions.getLocaleAwareString(rasiKey)} : ${rasiPalan.overallDayRating} / 5"

                    sendNotification(
                        appContext,
                        notificationTitle,
                        rasiPalanScore,
                        Random.nextInt(1, Int.MAX_VALUE)
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e(TAG, "Error sending Rasi Palan notification", e)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("AlarmNotificationHelper", "Error generating Static Panchangam card", e)
        }
    }

    suspend fun checkDPForChandraashtamamAndSaveIfFound(
        appContext: Context,
        preferencesManager: PreferencesManager
    ) {
        try {
            val userRasi = preferencesManager.getCustomerInfo().first().rasi
            val currentLang = CommonFunctions.getCurrentLanguage()
            val nowIst = CommonFunctions.getCurrentDateTime()
            val newDp = PanchangamCalculator.calculateHinduCalendarDetails(nowIst)

            if (newDp.chandrashtamaRasi == userRasi) {
                val title = LocaleManager.getString("str_cr", currentLang)
                val rasiTextInUsrLang = rasiName(userRasi, currentLang)
                val notificationTextForAlarm = LocaleManager.getString("str_crdtl_rasi", currentLang, rasiTextInUsrLang)
                val notificationTextForCard = "pa_${userRasi} | str_crdtl".lowercase()
                val notificationId = Random.nextInt(1, Int.MAX_VALUE)

                sendNotification(
                    appContext,
                    title,
                    notificationTextForAlarm,
                    notificationId
                )

                val notificationData = mapOf(
                    "title" to JsonPrimitive("str_cr"),
                    "message" to JsonPrimitive(notificationTextForCard),
                    "untilTime" to JsonPrimitive("11:59 PM"),
                    "score" to JsonPrimitive(newDp.score - 15)
                )

                val card = CardFactory.makeCard(
                    mode = CardMode.WRITE_FG,
                    type = CardType.DP_NOTIFICATION,
                    customParams = notificationData
                )
                Log.d("AlarmNotificationHelper", "after making chandrashtama card")
                CardRepository.saveAndAddCard(preferencesManager, card)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Error in checkDPForChandraashtamamAndSaveIfFound", e)
        }
    }

    suspend fun createSlotChangeCards(
        appContext: Context,
        preferencesManager: PreferencesManager
    ): Long {
        SlotManager.refreshSlot()
        val nextSlotBoundaryEpochMs = SlotManager.getNextSlotBoundaryEpochMs()
        val etinmins = nextSlotBoundaryEpochMs / 60000
        Log.d(
            "AlarmNotificationHelper",
            "curr slot ${SlotManager.currentSlot.value.slotId} , next Slot Change at ..${etinmins} mins"
        )

        slotChangeSoundAlert(appContext)
        slotChangeMusicCardLoader(preferencesManager)
        slotChange_GR_SP_TD_RT_Loader(appContext, preferencesManager)

        return nextSlotBoundaryEpochMs
    }

    private suspend fun slotChangeSoundAlert(appContext: Context) {
        try {
            val soundManager = SoundManager.getInstance(appContext)
            soundManager.playThreeBells()
            delay(8200) // so that the 3 bells finish at approx 7.5 secs
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Error playing slot change sound alert", e)
        }
    }

    private suspend fun slotChange_GR_SP_TD_RT_Loader(
        appContext: Context,
        preferencesManager: PreferencesManager
    ) {
        val currentSlotId = SlotManager.currentSlot.value.slotId
        val currentDay = LocalDate.now().dayOfWeek

        when (currentSlotId) {
            "DAWN" -> {
                resolveApp(appContext)?.observanceRepository?.let { repo ->
                    try {
                        CommonFunctions.refreshObservanceCache(repo)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.e(TAG, "Failed to refresh observance cache on DAWN slot", e)
                    }
                }

                addGreetingCard(preferencesManager)
            }

            "MORNING" -> {
                // todo since greeting card has this button
//                addRasiPalanCard(appContext, preferencesManager)
            }

            "NOON" -> Unit
            "EVENING" -> Unit
            "NIGHT" -> when (currentDay) {
                DayOfWeek.SATURDAY -> addRatingCard(preferencesManager)
                else -> Unit
            }

            else -> Unit
        }
    }

    private suspend fun slotChangeMusicCardLoader(preferencesManager: PreferencesManager) {
        try {
            val currentDay = LocalDate.now().dayOfWeek
            val currentSlotId = SlotManager.currentSlot.value.slotId

            val audioFile: Audio_Files? = when (currentSlotId) {
                "DAWN" -> Audio_Files.SUPRABHATHAM

                "MORNING" -> when (currentDay) {
                    DayOfWeek.MONDAY -> Audio_Files.KOLARU_PATHIGAM
                    DayOfWeek.TUESDAY -> Audio_Files.PANCHAMIRDHA_VANNAM
                    DayOfWeek.FRIDAY -> Audio_Files.KOLARU_PATHIGAM
                    DayOfWeek.SATURDAY -> Audio_Files.VISHNU_SAHASRANAMAM
                    else -> null
                }

                "EVENING" -> when (currentDay) {
                    DayOfWeek.MONDAY -> Audio_Files.RUDHRAM
                    DayOfWeek.TUESDAY -> Audio_Files.KANDHA_SASHTI_KAVACHAM
                    DayOfWeek.WEDNESDAY -> Audio_Files.VISHNU_SAHASRANAMAM
                    DayOfWeek.THURSDAY -> Audio_Files.DAKSHINAMURTHY_STHOTHRAM
                    DayOfWeek.FRIDAY -> Audio_Files.MAHISHASURA_MARDHINI
                    DayOfWeek.SATURDAY -> Audio_Files.NAMO_ANJANEYAM
                    else -> Audio_Files.DHATHATREYA_STHUTHI
                }

                "NIGHT" -> when (currentDay) {
                    DayOfWeek.WEDNESDAY -> Audio_Files.RAMA_RAMA_JEYA_RAJARAM
                    DayOfWeek.SATURDAY -> Audio_Files.RAMA_RAMA_JEYA_RAJARAM
                    else -> null
                }

                else -> null
            }

            Log.d("AlarmNotificationHelper", "after figuring song in slotChangeMusicProvider")

            audioFile?.let { selectedAudio ->
                val customParams = mapOf(
                    "audioKey" to JsonPrimitive(selectedAudio.toString())
                )
                Log.d("AlarmNotificationHelper", "non null song slotChangeMusicProvider")

                val card = CardFactory.makeCard(
                    mode = CardMode.WRITE_FG,
                    type = CardType.MUSIC,
                    customParams = customParams
                )

                CardRepository.saveAndAddCard(preferencesManager, card)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Error loading slot change music card", e)
        }
    }

    suspend fun addRatingCard(preferencesManager: PreferencesManager) {
        try {
            val customParams = mapOf(
                "post" to JsonPrimitive("dummy as post object is collected and passed")
            )
            Log.d("AlarmNotificationHelper", "in createRatingCard")

            val card = CardFactory.makeCard(
                mode = CardMode.WRITE_FG,
                type = CardType.RATING_SHARE,
                customParams = customParams
            )

            CardRepository.saveAndAddCard(preferencesManager, card)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Error adding rating card", e)
        }
    }
}
