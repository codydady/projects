package com.sd.nithyadharma.util

import android.util.Log
import com.sd.nithyadharma.NithyaDharmaApp
import com.sd.nithyadharma.model.NDLanguage
import kotlinx.coroutines.flow.first
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Date
import java.util.Locale
import java.util.UUID
import com.sd.nithyadharma.cards.CardFactory
import com.sd.nithyadharma.cards.CardType
import java.time.LocalTime
import kotlin.coroutines.cancellation.CancellationException

object CommonFunctions {

    // directly refers to the variable in app class and not duplicate
    private lateinit var preferencesManager: PreferencesManager

    /**
     * Call this once in Application.onCreate() or MainActivity.onCreate()
     */
    fun init(prefManager: PreferencesManager) {
        preferencesManager = prefManager
    }

    fun getExpiryOffset(cardType: CardType): Long {
        return when (cardType) {
            CardType.DAILY_CALENDAR -> CardFactory.CARD_EXPIRY_OFFSET_WEEK
            CardType.MUSIC -> CardFactory.CARD_EXPIRY_OFFSET_SHORT
            CardType.DP_NOTIFICATION -> CardFactory.CARD_EXPIRY_OFFSET_SHORT
//            CardType.GREETING -> CardFactory.CARD_EXPIRY_OFFSET_SHORT
            else -> CardFactory.CARD_EXPIRY_OFFSET_MEDIUM
        }
    }

    // this is to record the points coming from various sources and then
    // directing it to firebase app analytics, ie when card is liked
    suspend fun recordPoints(type: CardType?) {
        if (type == null) return

        val points = when (type) {
            CardType.MUSIC -> 1
            CardType.RATING_SHARE -> 5
            CardType.GREETING -> 1
            CardType.DAILY_CALENDAR -> 5
            CardType.TODAYS_DHARMA -> 10
            CardType.COUNTER -> 5
            CardType.RASI_PALAN -> 2
            CardType.PUJA_STORE -> 2
            CardType.HINDU_CALENDAR -> 5
            CardType.LIGHT_A_LAMP -> 5
            CardType.TEMPLE_NEEDS -> 1
            CardType.DP_NOTIFICATION -> 1
            CardType.MAP -> 0
            CardType.GAME_TEMPLE_RUN -> 2
            CardType.QUIZ -> 1
        }

        if (points <= 0) return

        val newTotal = NithyaDharmaApp.instance.preferencesManager.incrementUserPoints(points)
        Log.d("CommonFunctions", "Recorded +$points points for ${type.name}; total=$newTotal")
    }

    fun getPanchangaTimesString( anga: String, angaEndTime: LocalDateTime,
                                 referenceDate: LocalDate,
                                 currentLang: NDLanguage,  includeAnga: Boolean = true): String {

        return LocaleManager.getString(
            "str_timeend", currentLang,
            if (includeAnga) anga else "",
            LocaleManager.getDayRelativeToEventDttm(angaEndTime, referenceDate, currentLang),
            LocaleManager.getTimeSlotLocalized(angaEndTime, currentLang),
            angaEndTime.format(DateTimeFormatter.ofPattern("K:mm")) ?: "—",
            getAmPm(angaEndTime) )

    }

    // this contains next nakshatra and thithi
    fun getPanchangaTimesStringLegacyStyle( anga: String, angaEndTime: LocalDateTime,
                                            nextAnga: String, referenceDate: LocalDate,
                                 currentLang: NDLanguage,  includeAnga: Boolean = true): String {

        return LocaleManager.getString(
            "str_fut_timeend", currentLang,
            if (includeAnga) anga else "",
            LocaleManager.getDayRelativeToEventDttm(angaEndTime, referenceDate, currentLang),
            LocaleManager.getTimeSlotLocalized(angaEndTime, currentLang),
            angaEndTime.format(DateTimeFormatter.ofPattern("K:mm")) ?: "—",
//            getAmPm(angaEndTime),
            nextAnga)
    }

    private fun checkInitialized() {
        check(::preferencesManager.isInitialized) {
            "CommonFunctions is not initialized! Call CommonFunctions.init(preferencesManager) in your Application class."
        }
    }

    // 1. Suspend function for coroutines / background services
    suspend fun getCurrentLanguage(): NDLanguage {
        checkInitialized()
        return preferencesManager.getSelectedLanguage().first()
    }

    suspend fun getLocaleAwareString(key: String): String {
        return LocaleManager.getString(key, getCurrentLanguage() )
    }

    fun getCurrentDateTime(): LocalDateTime {
        return LocalDateTime.now(Constants.userLocation.zoneId)
    }

    fun getCurrentDate(): LocalDate {
        return LocalDate.now(Constants.userLocation.zoneId)
    }

    fun getCurrentTime(): LocalTime {
        return LocalTime.now(Constants.userLocation.zoneId)
    }

    /**
     * Formats timestamp to "dd MMM, hh:mm a" (e.g., "26 Mar, 11:30 PM")
     */
    fun formatCardTimestamp(timestamp: Long): String {
        val formatter = SimpleDateFormat("dd MMM yy, hh:mm a", Locale.ENGLISH)
        return formatter.format(Date(timestamp))
    }

    // for uniq whatsapp id to see if they are doin it on the day they say they are
    // doin it
    fun generateNDRId(): String {
        // 1. Get current day of week (3-letter uppercase abbreviation)
        val dayOfWeek = LocalDate.now()
            .dayOfWeek
            .getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
            .lowercase()  // "MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN"

        // 2. Generate UUID and take first 7 chars
        val uuid = UUID.randomUUID().toString()
        val uuidPart = uuid.take(9)  // e.g. "a1b2c3d"

        // 3. Interleave day-of-week chars into uuidPart at fixed (but not obvious) positions
        // Positions: 0, 3, 6 (spread out, not consecutive)
        val sb = StringBuilder(uuidPart)
        sb.setCharAt(1, dayOfWeek[0])   // 1st char → day[0] e.g. 'T' for Thu
        sb.setCharAt(3, dayOfWeek[1])   // 4th char → day[1] e.g. 'h'
        sb.setCharAt(6, dayOfWeek[2])   // 7th char → day[2] e.g. 'u'

        val finalId = sb.toString()

        println("Generated ID: $finalId (Day embedded: $dayOfWeek)")
        return finalId
    }

    fun calculateShippingCost(cartPrice: Double, pincode: String): Int {
        // Safely parse pincode string to Int (handles empty or invalid strings gracefully)
        val pinInt = pincode.trim().toIntOrNull()

        // Check if pincode falls within the local region range (600001 to 643253)
        val isLocalRegion = pinInt != null && pinInt in 600001..643253

        return if (isLocalRegion) {
            // Local Region Slabs (Tamil Nadu)
            when {
                cartPrice <= 0.0 -> 0
                cartPrice < 500.0 -> 70
                cartPrice < 1000.0 -> 160
                cartPrice < 2000.0 -> 220
                else -> 0 // Free shipping
            }
        } else {
            // National / Rest of Region Slabs (Adjust rates as needed)
            when {
                cartPrice <= 0.0 -> 0
                cartPrice < 500.0 -> 120
                cartPrice < 1000.0 -> 250
                cartPrice < 2000.0 -> 320
                else -> 0 // Free shipping
            }
        }
    }

    // for next n day observances
    suspend fun refreshObservanceCache(observanceRepository: ObservanceRepository) {
        try {
            observanceRepository.calculateMissingObservances()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(
                "NithyaDharma",
                "Observance cache initialization failed",
                e
            )
        }
    }

    fun formatDateForHinduCalendarList(dateStr: String): String {
        return try {
            val inputFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
            val outputFormat = SimpleDateFormat("MMM dd", Locale.getDefault())
            val date = inputFormat.parse(dateStr)

            if (date != null) outputFormat.format(date) else dateStr
        } catch (e: Exception) {
            dateStr
        }
    }

    fun getAmPm(time: LocalDateTime): String {
        return if (time.hour < 12) "AM" else "PM"
    }

    fun getRelativeDayPrefix(
        date: LocalDate,
        referenceDate: LocalDate,
        lang: NDLanguage
    ): String {
        return when {
            date.isEqual(referenceDate) -> when (lang) {
                NDLanguage.TA -> "இன்று "
                NDLanguage.KA -> "ಇಂದು "
                NDLanguage.HI -> "आज "
                NDLanguage.EN -> "today "
            }

            date.isEqual(referenceDate.plusDays(1)) -> when (lang) {
                NDLanguage.TA -> "நாளை "
                NDLanguage.KA -> "ನಾಳೆ "
                NDLanguage.HI -> "आने वाले कल "
                NDLanguage.EN -> "tomorrow "
            }

            date.isEqual(referenceDate.minusDays(1)) -> when (lang) {
                NDLanguage.TA -> "நேற்று "
                NDLanguage.KA -> "ನಿನ್ನೆ "
                NDLanguage.HI -> "बीते कल "
                NDLanguage.EN -> "yesterday "
            }

            else -> date.format(
                DateTimeFormatter.ofPattern("d MMM", Locale.forLanguageTag(lang.name))
            ) + " "
        }
    }

    // todo should swissephemeris be initialised in once place may be here in init
}