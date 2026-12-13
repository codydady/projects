package com.sd.nithyadharma.util

import android.content.Context
import android.util.Log
import com.sd.nithyadharma.NithyaDharmaApp
import com.sd.nithyadharma.model.HinduCalendarAttr
import com.sd.nithyadharma.model.HinduCalendarAttr.Ayanam
import com.sd.nithyadharma.model.HinduCalendarAttr.DetailedCalendarDay
import com.sd.nithyadharma.model.HinduCalendarAttr.HinduCalendar
import com.sd.nithyadharma.model.HinduCalendarAttr.Karana
import com.sd.nithyadharma.model.HinduCalendarAttr.LunarMonth
import com.sd.nithyadharma.model.HinduCalendarAttr.Nakshatra
import com.sd.nithyadharma.model.HinduCalendarAttr.ObservanceAstronomy
import com.sd.nithyadharma.model.HinduCalendarAttr.Paksha
import com.sd.nithyadharma.model.HinduCalendarAttr.PanchangamInterval
import com.sd.nithyadharma.model.HinduCalendarAttr.Rasi
import com.sd.nithyadharma.model.HinduCalendarAttr.Ruthu
import com.sd.nithyadharma.model.HinduCalendarAttr.Samvatsara
import com.sd.nithyadharma.model.HinduCalendarAttr.StaticGowriNallaNeramMap
import com.sd.nithyadharma.model.HinduCalendarAttr.StaticGulikaiKalamMap
import com.sd.nithyadharma.model.HinduCalendarAttr.StaticRahuKalamMap
import com.sd.nithyadharma.model.HinduCalendarAttr.StaticYamaGandamMap
import com.sd.nithyadharma.model.HinduCalendarAttr.TamilMonth
import com.sd.nithyadharma.model.HinduCalendarAttr.Thithi
import com.sd.nithyadharma.model.HinduCalendarAttr.Vaara
import com.sd.nithyadharma.model.HinduCalendarAttr.Yoga
import com.sd.nithyadharma.model.HinduCalendarAttr.computeVaaraFromSunrise
import com.sd.nithyadharma.model.TimeWindow
import com.sd.nithyadharma.util.Constants.RASI_DEGREES_PER_SEGMENT
import com.sd.nithyadharma.util.Constants.YOGA_DEGREES
import com.sd.nithyadharma.util.PanchangamCalculator.lunarPhaseDeg
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import swisseph.DblObj
import swisseph.SweConst
import swisseph.SweDate
import swisseph.SwissEph
import java.io.File
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToLong

//    1. Nakshatra ⭐⭐⭐⭐⭐ 33.33 max marks
//    2. Tithi ⭐⭐⭐⭐  26.67 max
//    3. Yoga ⭐⭐⭐  20 max
//    4. Karana ⭐⭐  13.33 max
//    5. Vaara ⭐  6.67 max
// used indirectly
enum class NakshatraType(val score: Double) {
    MRIDU(16.67),      // mildly good
    KSHIPRA(22.22),    // good
    DHRUVA(33.33),     // very good fixed (max)
    CHARA(33.33),      // very good moving
    UGRA(-22.22),      // very bad
    TIKSHNA(-11.11),   // bad
    MISHRA(0.0)        // neutral
}

private val nakshatraTypeMap: Map<Nakshatra, NakshatraType> = mapOf(

    // 🟢 Mridu
    Nakshatra.ANURADHA to NakshatraType.MRIDU,
    Nakshatra.CHITRA to NakshatraType.MRIDU,
    Nakshatra.REVATHI to NakshatraType.MRIDU,
    Nakshatra.MRIGASHIRSHA to NakshatraType.MRIDU,

    // 🟡 Kshipra
    Nakshatra.ASHWINI to NakshatraType.KSHIPRA,
    Nakshatra.PUSHYA to NakshatraType.KSHIPRA,
    Nakshatra.HASTHA to NakshatraType.KSHIPRA,

    // 🔵 Dhruva
    Nakshatra.ROHINI to NakshatraType.DHRUVA,
    Nakshatra.UTTARA_PHALGUNI to NakshatraType.DHRUVA,
    Nakshatra.UTTARA_ASHADA to NakshatraType.DHRUVA,
    Nakshatra.UTTARA_BHADRAPADA to NakshatraType.DHRUVA,

    // 🔴 Ugra
    Nakshatra.BHARANI to NakshatraType.UGRA,
    Nakshatra.MAGHA to NakshatraType.UGRA,
    Nakshatra.PURVA_PHALGUNI to NakshatraType.UGRA,
    Nakshatra.PURVA_ASHADA to NakshatraType.UGRA,
    Nakshatra.PURVA_BHADRAPADA to NakshatraType.UGRA,

    // ⚫ Tikshna
    Nakshatra.AARDHRAA to NakshatraType.TIKSHNA,
    Nakshatra.ASHLESHA to NakshatraType.TIKSHNA,
    Nakshatra.JYESHTHA to NakshatraType.TIKSHNA,
    Nakshatra.MULA to NakshatraType.TIKSHNA,

    // 🟣 Mishra (Mixed)
    Nakshatra.KRITHTHIKA to NakshatraType.MISHRA,
    Nakshatra.VISHAKHA to NakshatraType.MISHRA,
    Nakshatra.SHRAVANA to NakshatraType.MISHRA,
    Nakshatra.DHANISHTA to NakshatraType.MISHRA,
    Nakshatra.SHATABHISHA to NakshatraType.MISHRA,

    // 🟣 Chara (Moving)
    Nakshatra.PUNARVASU to NakshatraType.CHARA,
    Nakshatra.SWAATHI to NakshatraType.CHARA
)

fun nakshatraScore(nakshatra: Nakshatra): Double =
    nakshatraTypeMap[nakshatra]?.score ?: 0.0

fun thithiScore(thithi: Thithi): Double =
    when (thithi) {
        Thithi.DWITIYA,
        Thithi.TRITIYA,
        Thithi.PANCHAMI,
        Thithi.SAPTAMI,
        Thithi.DASHAMI,
        Thithi.EKADASHI -> 26.67

        Thithi.PRATHAMA,
        Thithi.SHASHTI,
        Thithi.NAVAMI,
        Thithi.DWADASHI,
        Thithi.TRAYODASHI,
        Thithi.PURNIMA -> 17.78

        Thithi.CHATURTHI,
        Thithi.CHATURDASHI -> 8.89

        Thithi.ASHTAMI,
        Thithi.AMAVASYA -> 4.44
    }

enum class YogaQuality(val score: Double) {
    GOOD(20.0),
    NEUTRAL(13.33),
    BAD(6.67)
}

val yogaQualityMap: Map<Yoga, YogaQuality> = mapOf(

    // ✅ Highly auspicious yogas
    Yoga.SHUBHA to YogaQuality.GOOD,
    Yoga.SHUKLA to YogaQuality.GOOD,
    Yoga.BRAHMA to YogaQuality.GOOD,
    Yoga.INDRA to YogaQuality.GOOD,

    // ❌ Inauspicious yogas
    Yoga.VYATIPATA to YogaQuality.BAD,
    Yoga.PARIGHA to YogaQuality.BAD,
    Yoga.VAJRA to YogaQuality.BAD,
    Yoga.VYAGHATA to YogaQuality.BAD
)

fun yogaScore(yoga: Yoga): Double =
    yogaQualityMap[yoga]?.score
        ?: YogaQuality.NEUTRAL.score

enum class KaranaQuality(val score: Double) {
    GOOD(13.33),
    NEUTRAL(9.33),
    BAD(6.67)
}

val karanaQualityMap: Map<Karana, KaranaQuality> = mapOf(

    // ✅ Auspicious / functional
    Karana.BAVA to KaranaQuality.GOOD,
    Karana.BALAVA to KaranaQuality.GOOD,
    Karana.KAULAVA to KaranaQuality.GOOD,
    Karana.TAITILA to KaranaQuality.GOOD,
    Karana.VANIJA to KaranaQuality.GOOD,

    // ❌ Inauspicious
    Karana.VISHTI to KaranaQuality.BAD,
    Karana.SHAKUNI to KaranaQuality.BAD,
    Karana.CHATUSHPADA to KaranaQuality.BAD,
    Karana.NAGA to KaranaQuality.BAD
)

fun karanaScore(karana: Karana): Double =
    karanaQualityMap[karana]?.score
        ?: KaranaQuality.NEUTRAL.score

enum class VaaraQuality(val score: Double) {
    EXCELLENT(6.67),
    GOOD(4.67),
    WEAK(3.33)
}

val vaaraQualityMap: Map<Vaara, VaaraQuality> = mapOf(
    Vaara.RAVI   to VaaraQuality.EXCELLENT, // Sunday
    Vaara.SOMA   to VaaraQuality.EXCELLENT, // Monday
    Vaara.GURU   to VaaraQuality.EXCELLENT, // Thursday
    Vaara.SHUKRA to VaaraQuality.EXCELLENT, // Friday

    Vaara.MANGAL to VaaraQuality.GOOD,      // Tuesday
    Vaara.BUDHA  to VaaraQuality.GOOD,      // Wednesday

    Vaara.SHANI  to VaaraQuality.WEAK       // Saturday
)

fun vaaraScore(vaara: Vaara): Double =
    vaaraQualityMap[vaara]?.score
        ?: VaaraQuality.GOOD.score

// added by on 12 june 2026 for future day score calc omitting rg,yama, guli , yoga , karana
// and also bringing these new functions
private fun futureNakshatraScore(
    nakshatra: Nakshatra
): Int {

    return when (nakshatraTypeMap[nakshatra]) {

        NakshatraType.DHRUVA,
        NakshatraType.CHARA -> 50

        NakshatraType.KSHIPRA -> 40

        NakshatraType.MRIDU -> 35

        NakshatraType.MISHRA -> 25

        NakshatraType.TIKSHNA -> 10

        NakshatraType.UGRA -> 0

        null -> 25
    }
}

private fun futureThithiScore(
    thithi: Thithi
): Int {

    return when (thithi) {

        Thithi.DWITIYA,
        Thithi.TRITIYA,
        Thithi.PANCHAMI,
        Thithi.SAPTAMI,
        Thithi.DASHAMI,
        Thithi.EKADASHI -> 35

        Thithi.PRATHAMA,
        Thithi.SHASHTI,
        Thithi.NAVAMI,
        Thithi.DWADASHI,
        Thithi.TRAYODASHI,
        Thithi.PURNIMA -> 25

        Thithi.CHATURTHI,
        Thithi.CHATURDASHI -> 15

        Thithi.ASHTAMI,
        Thithi.AMAVASYA -> 5
    }
}

private fun futureVaaraScore(
    vaara: Vaara
): Int {

    return when (vaaraQualityMap[vaara]) {

        VaaraQuality.EXCELLENT -> 15

        VaaraQuality.GOOD -> 10

        VaaraQuality.WEAK -> 5

        null -> 10
    }
}

private fun calculateFutureDayScore(
    thithi: Thithi,
    nakshatra: Nakshatra,
    vaara: Vaara
): Int {

    var score = 0

    score += futureNakshatraScore(nakshatra)
    score += futureThithiScore(thithi)
    score += futureVaaraScore(vaara)

    // imp , removed this for generic user calculations, may be in v2
//    if (userRasi == chandrashtamaRasi) {
//        score -= 15
//    }

    return score.coerceIn(1, 100)
}

private const val SID_FLAGS = SweConst.SEFLG_SWIEPH or SweConst.SEFLG_SIDEREAL

private fun julianDayUtToLocalDttm(jdUt: Double): LocalDateTime {
    val millis = ((jdUt - 2440587.5) * 86400000.0).roundToLong()

    return Instant.ofEpochMilli(millis)
        .atZone(Constants.userLocation.zoneId)
        .toLocalDateTime()
}

fun julianDayUt(dttm: LocalDateTime): Double {

    val currentUtc = dttm
        .atZone(Constants.userLocation.zoneId)
        .withZoneSameInstant(Constants.UTC_ZONE)

    val hourDecimal =
        currentUtc.hour +
                currentUtc.minute / 60.0 +
                currentUtc.second / 3600.0 +
                currentUtc.nano / 3_600_000_000_000.0

    return SweDate(
        currentUtc.year,
        currentUtc.monthValue,
        currentUtc.dayOfMonth,
        hourDecimal
    ).julDay
}

object PanchangamCalculator {

    private const val TAG = "PanchangamCalculator"
    private lateinit var swissEph: SwissEph
    private lateinit var applicationContext: Context

    // 🔑 Lock mechanism to serialize thread access to swissEph
    private val swissEphMutex = Mutex()

    // --- Public Initialization ---
    fun initializeEphimeris(context: Context) {
        this.applicationContext = context.applicationContext

        synchronized(this) {
            if (!::swissEph.isInitialized) {
                swissEph = SwissEph()
                try {
                    val ephePath = "${context.applicationContext.filesDir}/ephe"
                    val epheDir = File(ephePath)
                    if (!epheDir.exists()) {
                        epheDir.mkdirs()
                    }
                    swissEph.swe_set_ephe_path(ephePath)
                    Log.d(TAG, "Swiss Ephemeris path set to: $ephePath")
                    swissEph.swe_set_sid_mode(SweConst.SE_SIDM_LAHIRI, 0.0, 0.0)

                } catch (e: Exception) {
                    Log.e(TAG, "Error initializing Swiss Ephemeris, PANCHANGAM WONT WORK: ${e.message}", e)
                }
            }
        }
    }

    // todo, for future scaleup, geopos must come from a enum where i get user location
    /* this new method for programmatically calculating sashti , kruthika etc
            instead of relying on hindu calendar json.
     */
    suspend fun calculateObservanceAstronomy(
        date: LocalDate
    ): ObservanceAstronomy? = swissEphMutex.withLock {

        if (!::swissEph.isInitialized) {
            Log.e(TAG, "Swiss Ephemeris not initialized.")
            return@withLock null
        }

        val startDateTime = date.atStartOfDay()
        val endDateTime = date.plusDays(1).atStartOfDay()

        val geopos = Constants.userLocation.getGeoPosition()

        swissEph.swe_set_topo(
            geopos[0],
            geopos[1],
            geopos[2]
        )

        val startJd = julianDayUt(startDateTime)
        val endJd = julianDayUt(endDateTime)

        // -------------------------------------------------
        // TITHI INTERVALS
        // -------------------------------------------------

        val tithiIntervals = mutableListOf<PanchangamInterval>()

        var jd = startJd
        var guard = 0

        while (jd < endJd && guard++ < 5) {

            val moonLon = moonLongitudeDeg(jd, swissEph)
            val sunLon = sunLongitudeDeg(jd, swissEph)

            val phase = (moonLon - sunLon + 360.0) % 360.0
            val tithiIndex = floor(phase / 12.0).toInt()

            val intervalStart = findTithiStartTime(
                jd,
                tithiIndex,
                swissEph
            )

            val intervalEnd = findTithiEndTime(
                jd,
                tithiIndex,
                swissEph
            )

            tithiIntervals.add(
                PanchangamInterval(
                    index = tithiIndex,
                    start = julianDayUtToLocalDttm(intervalStart),
                    end = julianDayUtToLocalDttm(intervalEnd)
                )
            )
            if (intervalEnd >= endJd) break
            jd = intervalEnd + 0.000001
        }

        // -------------------------------------------------
        // NAKSHATRA INTERVALS
        // -------------------------------------------------

        val nakshatraIntervals = mutableListOf<PanchangamInterval>()

        jd = startJd
        guard = 0

        while (jd < endJd && guard++ < 5) {

            val moonLon = moonLongitudeDeg(jd, swissEph)
            val nakshatraIndex =
                floor(moonLon / (360.0 / 27.0)).toInt()

            val intervalStart = findNakshatraStartTime(
                jd,
                nakshatraIndex,
                swissEph
            )

            val intervalEnd = findNakshatraEndTime(
                jd,
                swissEph
            )

            nakshatraIntervals.add(
                PanchangamInterval(
                    index = nakshatraIndex,
                    start = julianDayUtToLocalDttm(intervalStart),
                    end = julianDayUtToLocalDttm(intervalEnd)
                )
            )

            if (intervalEnd >= endJd) break
            jd = intervalEnd + 0.000001
        }

        // -------------------------------------------------
        // SUNRISE / SUNSET / MOONRISE
        // -------------------------------------------------

        val (sunriseJd, sunsetJd) = calculateSunriseSunset(
            swissEph,
            date.year,
            date.monthValue,
            date.dayOfMonth,
            Constants.userLocation.latitude,
            Constants.userLocation.longitude
        )

        val moonriseJd = calculateMoonrise(
            swissEph,
            date,
            geopos
        )

        ObservanceAstronomy(
            calculationTime = date.atTime(12, 5),
            tithiIntervals = tithiIntervals,
            nakshatraIntervals = nakshatraIntervals,
            sunrise = julianDayUtToLocalDttm(sunriseJd),
            sunset = julianDayUtToLocalDttm(sunsetJd),
            moonrise = moonriseJd?.let(::julianDayUtToLocalDttm)
        )
    }

    suspend fun calculateHinduCalendarDetails(currDttm: LocalDateTime): HinduCalendar = swissEphMutex.withLock {
        // Ensure Swiss Ephemeris is initialized. (Should be called by initialize() first)
        if (!::swissEph.isInitialized) {
            Log.e(TAG, "Swiss Ephemeris not initialized in calculateHinduCalendarDetails.")
            return@withLock HinduCalendar(calcDttm = currDttm)
        }

        Log.d(
            TAG,
            "*********PANCHANGAM INPUT TIME = $currDttm"
        )
        val geopos = Constants.userLocation.getGeoPosition()

        val error = StringBuffer()
        val result = DoubleArray(6)

        // --- STEP 1: Set Topocentric Coordinates ---
        // This is necessary to inform the library where the observer is.
        swissEph.swe_set_topo(geopos[0], geopos[1], geopos[2])

        swissEph.swe_calc_ut(julianDayUt(currDttm), SweConst.SE_MOON, SID_FLAGS, result, error)
        if (error.isNotEmpty()) Log.e(TAG, "Moon calc error at sunrise: $error")
        val moonLongitude = if (error.isEmpty()) result[0] else 0.0

        swissEph.swe_calc_ut(julianDayUt(currDttm), SweConst.SE_SUN, SID_FLAGS, result, error)
        if (error.isNotEmpty()) Log.e(TAG, "Sun calc error at sunrise: $error")
        val sunLongitude = if (error.isEmpty()) result[0] else 0.0

        // Thithi Calculation

        val lunarPhase = ((moonLongitude - sunLongitude) + 360.0) % 360.0
        val tithiIndex = floor(lunarPhase / 12.0).toInt()  // 0..29
        val paksha = if (tithiIndex < 15) Paksha.SHUKLA else Paksha.KRISHNA
        val baseIndex = tithiIndex % 15
        val thithi = when {
            paksha == Paksha.SHUKLA && baseIndex == 14 -> Thithi.PURNIMA
            paksha == Paksha.KRISHNA && baseIndex == 14 -> Thithi.AMAVASYA
            else -> Thithi.values()[baseIndex]
        }
        val tithiEndJd = findTithiEndTime(julianDayUt(currDttm), tithiIndex, swissEph)

        // Yoga Calculation

        val sunLon = (sunLongitude + 360.0) % 360.0
        val moonLon = (moonLongitude + 360.0) % 360.0
        val yogaAngle = (sunLon + moonLon) % 360.0
        val yogaIndex = floor(yogaAngle / YOGA_DEGREES).toInt()
        val safeYogaIndex = yogaIndex.coerceIn(0, 26)

        val yogaEndTimeJulian = findYogaEndTime(julianDayUt(currDttm), swissEph)
        val yoga = Yoga.entries[safeYogaIndex]

        // Ruthu and Ayanam calculation from sidereal Sun longitude

        val sunRasiIndex = (sunLon / 30.0).toInt().coerceIn(0, 11)

        // Every two consecutive solar Rasis form one Ruthu
        val ruthu = Ruthu.entries[sunRasiIndex / 2]

        // Uttarayanam: Makara through Mithuna
        // Dakshinayanam: Kataka through Dhanus
        val ayanam = if (sunRasiIndex >= 9 || sunRasiIndex <= 2) {
            Ayanam.UTTARAYANAM
        } else {
            Ayanam.DAKSHINAYANAM
        }

        // tamil month calculation
        val tamizhMonth = getTamilMonth(sunLon)

        // for tamil date and year
        val tamilCalendar = calculateTamilCalendar(
            currDttm = currDttm,
            sunLongitude = sunLon,
            swe = swissEph
        )

        // Amanta lunar month based on preceding New Moon
        val lunarMaasam = calculateLunarMaasam(julianDayUt(currDttm))

        Log.d(TAG, "LUNAR_MONTH: $currDttm -> $lunarMaasam")
        // Karana Calculation (simplified for now, based on Thithi)

        val karanaIndex = floor(lunarPhase / 6.0).toInt()  // 0..59
        val karana = when (karanaIndex) {
            // Fixed Karanas
            0 -> Karana.KIMSTHUGNA        // First half of Shukla Prathama
            57 -> Karana.SHAKUNI          // Krishna Chaturdashi 2nd half
            58 -> Karana.CHATUSHPADA      // Amavasya 1st half
            59 -> Karana.NAGA             // Amavasya 2nd half

            // Chara (moving) Karanas — repeat cycle of 7
            else -> {
                val charaKaranas = listOf(
                    Karana.BAVA,
                    Karana.BALAVA,
                    Karana.KAULAVA,
                    Karana.TAITILA,
                    Karana.GARAJA,
                    Karana.VANIJA,
                    Karana.VISHTI
                )
                charaKaranas[(karanaIndex - 1) % 7]
            }
        }

        val karanaEndJd = findKaranaEndTime(julianDayUt(currDttm), swissEph)

        // Nakshatra Calculation

        val NAK_DEG = 360.0 / 27.0  // 13.3333333333
        val nakshatraIndex = floor(moonLon / NAK_DEG).toInt()
        val safeNakIndex = nakshatraIndex.coerceIn(0, 26)
        val nakshatra = Nakshatra.entries[safeNakIndex]
        val nakOffset = moonLon % NAK_DEG
        val nakshatraPada = floor(nakOffset / (NAK_DEG / 4.0)).toInt() + 1
        val nakshatraEndTimeJulian = findNakshatraEndTime(julianDayUt(currDttm), swissEph)

        // chandrashtama Calculation

        val affectedJanmaRasi = getChandrashtamaRasi(moonLongitude)

        // sunrise and sunset calculation

        val (sunriseJd, sunsetJd) = calculateSunriseSunset(
            swissEph,
            currDttm.year,
            currDttm.monthValue,
            currDttm.dayOfMonth,
            Constants.userLocation.latitude,
            Constants.userLocation.longitude
        )

        val sunriseLocal = julianDayUtToLocalDttm(sunriseJd)
        val sunsetLocal = julianDayUtToLocalDttm(sunsetJd)

        // vaara calculation - perhaps the easiest of yall
        val vaara = computeVaaraFromSunrise(
            now = currDttm,
            sunrise = sunriseLocal
        )

        // compute nalla neram windows
        // todo , on nov 26,2026, i think this is not mature or correct
        //  enough to be included

        val nallaNeramWindows = StaticGowriNallaNeramMap.getValue(currDttm.dayOfWeek)
//        Log.d("NallaNeram", "${currDttm.dayOfWeek} windows: ${nallaNeramWindows}")

        // for calculating auspicious score, we need more accurate yama ,
        // rahu and gulikai kalams based on sunrise
        // todo now , sud also send properly args, this is a stop gap
        val (rahuKalam, yamaGandam, gulikai) =
            getRahuKaalamYamaGandamGulikaiPeriods(currDttm.dayOfWeek,
                sunriseLocal, sunsetLocal, useDynamic = false)

        // calculate score based on panchangam parameters
//        Log.i(TAG, "going to call calculateAuspiciousnessScore")
        //  if false , it is for futureday score calc so use only less args and new function
        val currentScore =
            calculateAuspiciousnessScore(
                thithi = thithi,
                nakshatra = nakshatra,
                yoga = yoga,
                karana = karana,
                vaara = vaara,
                rahuKalam = rahuKalam,
                yamaGandam = yamaGandam,
                nallaNeram = nallaNeramWindows,
                gulikai = gulikai,
                currentDttm = currDttm // passing it for rahu kalam , yama gandam calc and adjustment
            )

        val thithiEndTime = julianDayUtToLocalDttm(tithiEndJd)
        val nakshatraEndTime = julianDayUtToLocalDttm(nakshatraEndTimeJulian)

        val yogaEndTime = julianDayUtToLocalDttm(yogaEndTimeJulian)
        val karanaEndTime = julianDayUtToLocalDttm(karanaEndJd)

        // on 28 jan,2026 12 noon, priyam found a bug, i dont include rahu kalam and yama gandam
        // end times in this tho they fall within this timeframe
        var nextRefreshTime = getNextPanchangamRefreshTime(currDttm.toLocalDate(),
            thithiEndTime, nakshatraEndTime, yogaEndTime, karanaEndTime,
            rahuKalam, yamaGandam, nallaNeramWindows)

        // find if it is a muhurtha day
        // for this the thithi and nakshatra should be the ones that are at the time of sunrise
        // this function calculates scores wrt to currentDttm everything
        // but we need to know what nakshatra or thithi was there at the time of sunrise.
        // to pass to this function. we have nakshatraEndTime, thithiEndTime, sunriseLocal

        val sunriseThithi: Thithi
        val sunriseNakshatra: Nakshatra

        with(HinduCalendarAttr) {

            sunriseThithi =
                if (thithiEndTime.isBefore(sunriseLocal))
                    thithi.next()
                else
                    thithi

            sunriseNakshatra =
                if (nakshatraEndTime.isBefore(sunriseLocal))
                    nakshatra.next()
                else
                    nakshatra
        }
//        Log.d(TAG, "====calling isMuhurthaDay wth = $sunriseThithi , $sunriseNakshatra , $tamizhMonth, $vaara")

        val isMuhurthaDay = isMuhurthaDay(
            tamizhMonth,
            vaara,
            sunriseThithi,
            sunriseNakshatra
        )

        val app = applicationContext as NithyaDharmaApp
        val observances = app.observanceRepository.getObservances(
            currDttm.toLocalDate()
        )

//        Log.d("NallaNeram 1", "${currDttm.dayOfWeek} windows: ${nallaNeramWindows}")

        var currentHinduCalendar = HinduCalendar(
            calcDttm = currDttm,
            sunrise = sunriseLocal,
            sunset = sunsetLocal,
            tamilDay = tamilCalendar.tamilDay,
            samvatsara = tamilCalendar.samvatsara,
            ayanam = ayanam,
            ruthu = ruthu,
            maasam = tamizhMonth,
            lunarMaasam = lunarMaasam,
            paksha = paksha,
            vaara = vaara,
            thithi = thithi,
            thithiEndTime = thithiEndTime,
            nakshatra = nakshatra,
            nakshatraPaadha = nakshatraPada,
            nakshatraEndTime = nakshatraEndTime,
            chandrashtamaRasi = affectedJanmaRasi,
            yoga = yoga,
            yogaEndTime = yogaEndTime,
            karana = karana,
            karanaEndTime = karanaEndTime,
            expiryDttm = nextRefreshTime,
            muhurthaDay = isMuhurthaDay,
            score = currentScore,
            rahuKalam = rahuKalam,
            yamaGandam = yamaGandam,
            nallaNeram = nallaNeramWindows,
            gulikai = gulikai,
            observances = observances
        )

        return currentHinduCalendar

    } // end of dynamic panchangam

    private fun calculateLunarMaasam(currentJd: Double): LunarMonth? {

        // Returns the normalized Sun-Moon angular separation.
        // New Moon occurs when this angle crosses 360° -> 0°.
        fun getLunarPhase(jd: Double): Double? {

            val moonResult = DoubleArray(6)
            val sunResult = DoubleArray(6)

            val moonError = StringBuffer()
            val sunError = StringBuffer()

            val moonRet = swissEph.swe_calc_ut(
                jd,
                SweConst.SE_MOON,
                SID_FLAGS,
                moonResult,
                moonError
            )

            if (moonRet < 0 || moonError.isNotEmpty()) return null

            val sunRet = swissEph.swe_calc_ut(
                jd,
                SweConst.SE_SUN,
                SID_FLAGS,
                sunResult,
                sunError
            )

            if (sunRet < 0 || sunError.isNotEmpty()) return null

            return ((moonResult[0] - sunResult[0]) + 360.0) % 360.0
        }

        // Find the previous New Moon.
        // Scan backwards in half-day steps.
        var newerJd = currentJd
        var newerPhase = getLunarPhase(newerJd) ?: return null

        var olderJd = newerJd - 0.5
        var olderPhase = getLunarPhase(olderJd) ?: return null

        var found = false
        var attempts = 0

        while (attempts < 80) {

            // Phase has crossed 360° -> 0° between these two points.
            if (olderPhase > newerPhase + 180.0) {
                found = true
                break
            }

            newerJd = olderJd
            newerPhase = olderPhase

            olderJd -= 0.5
            olderPhase = getLunarPhase(olderJd) ?: return null

            attempts++
        }

        if (!found) {
            Log.e(TAG, "Could not find preceding New Moon for JD=$currentJd")
            return null
        }

        // Binary search for the exact New Moon.
        // olderJd is before conjunction; newerJd is after conjunction.
        var lowJd = olderJd
        var highJd = newerJd

        repeat(40) {

            val midJd = (lowJd + highJd) / 2.0
            val midPhase = getLunarPhase(midJd) ?: return null

            if (midPhase > 180.0) {
                lowJd = midJd
            } else {
                highJd = midJd
            }
        }

        val newMoonJd = (lowJd + highJd) / 2.0

        // Get sidereal Sun longitude at the New Moon.
        val sunResult = DoubleArray(6)
        val error = StringBuffer()

        val ret = swissEph.swe_calc_ut(
            newMoonJd,
            SweConst.SE_SUN,
            SID_FLAGS,
            sunResult,
            error
        )

        if (ret < 0 || error.isNotEmpty()) {
            Log.e(TAG, "Sun calculation failed at New Moon: $error")
            return null
        }

        val sunLonAtNewMoon = (sunResult[0] + 360.0) % 360.0
        val sunRasiIndex = (sunLonAtNewMoon / 30.0).toInt()

        // Amanta lunar month mapping:
        // Pisces New Moon -> Chaitra
        // Aries New Moon -> Vaishakha, and so on.
        return when (sunRasiIndex) {
            0 -> LunarMonth.VAISHAKHA
            1 -> LunarMonth.JYESHTHA
            2 -> LunarMonth.ASHADHA
            3 -> LunarMonth.SHRAVANA
            4 -> LunarMonth.BHADRAPADA
            5 -> LunarMonth.ASHVINA
            6 -> LunarMonth.KARTIKA
            7 -> LunarMonth.MARGASHIRSHA
            8 -> LunarMonth.PAUSHA
            9 -> LunarMonth.MAGHA
            10 -> LunarMonth.PHALGUNA
            11 -> LunarMonth.CHAITRA
            else -> null
        }
    }

    // ths creates next day or prev day observances and detailed calendar.
    suspend fun calculateDetailedCalendarDay(
        calcDate: LocalDate
    ): DetailedCalendarDay? {

        val zoneId = Constants.userLocation.zoneId
        val today = LocalDate.now(zoneId)

        // Today: calculate using the current time.
        // Past/future dates: use 00:05 AM consistently.
        val calculationTime = if (calcDate == today) {
            LocalDateTime.now(zoneId)
        } else {
            calcDate.atTime(0, 5) // lets do midnight + 5 mins so we dont miss out any early nak/thithi change
        }

        val hinduCalendar =
            calculateHinduCalendarDetails(currDttm = calculationTime)

        val observance =
            calculateObservanceAstronomy(calcDate)
                ?: return null

        return DetailedCalendarDay(
            date = calcDate,
            hinduCalendar = hinduCalendar,
            observance = observance
        )
    }

    fun calculateMoonrise(
        swe: SwissEph,
        date: LocalDate,
        geopos: DoubleArray
    ): Double? {

        val jd = julianDayUt(date.atStartOfDay())

        val moonrise = DblObj()
        val serr = StringBuffer()

        val ret = swe.swe_rise_trans(
            jd,
            SweConst.SE_MOON,
            null,
            SweConst.SEFLG_SWIEPH,
            SweConst.SE_CALC_RISE,
            geopos,
            0.0,
            0.0,
            moonrise,
            serr
        )

        if (ret < 0) {
            Log.w(
                "PanchangamCalculator",
                "Moonrise unavailable for $date: $serr"
            )
            return null
        }

        val moonriseJd = moonrise.`val`

        // Ensure the returned event belongs to the requested local date.
        val moonriseLocal = julianDayUtToLocalDttm(moonriseJd)

        return if (moonriseLocal.toLocalDate() == date) {
            moonriseJd
        } else {
            null
        }
    }

    fun findNakshatraStartTime(
        jdNow: Double,
        nakshatraIndex: Int,
        swe: SwissEph
    ): Double {

        val nakDeg = 360.0 / 27.0

        val currentLongitude = moonLongitudeDeg(jdNow, swe)

        val targetDistance =
            currentLongitude - (nakshatraIndex * nakDeg)

        if (targetDistance <= 0.000001) {
            return jdNow
        }

        var jdLow = jdNow - 0.5
        var jdHigh = jdNow

        // Find a lower Julian day before the Nakshatra boundary.
        while (true) {
            val longitude = moonLongitudeDeg(jdLow, swe)

            val distance =
                (currentLongitude - longitude + 360.0) % 360.0

            if (distance >= targetDistance) break

            jdLow -= 0.25
        }

        // Binary refinement.
        repeat(40) {
            val jdMid = (jdLow + jdHigh) / 2.0

            val longitudeMid = moonLongitudeDeg(jdMid, swe)

            val distanceMid =
                (currentLongitude - longitudeMid + 360.0) % 360.0

            if (distanceMid > targetDistance) {
                jdLow = jdMid
            } else {
                jdHigh = jdMid
            }
        }

        return (jdLow + jdHigh) / 2.0
    }

    fun findTithiStartTime(
        jdNow: Double,
        tithiIndex: Int,
        swe: SwissEph
    ): Double {

        val currentPhase = lunarPhaseDeg(jdNow, swe)
        val targetDistance = currentPhase - (tithiIndex * 12.0)

        if (targetDistance <= 0.000001) {
            return jdNow
        }

        var jdLow = jdNow - 0.5
        var jdHigh = jdNow

        // Find a lower Julian day before the Tithi boundary.
        while (true) {
            val phase = lunarPhaseDeg(jdLow, swe)
            val distance = (currentPhase - phase + 360.0) % 360.0

            if (distance >= targetDistance) break

            jdLow -= 0.25
        }

        // Binary refinement.
        repeat(40) {
            val jdMid = (jdLow + jdHigh) / 2.0

            val phaseMid = lunarPhaseDeg(jdMid, swe)
            val distanceMid =
                (currentPhase - phaseMid + 360.0) % 360.0

            if (distanceMid > targetDistance) {
                jdLow = jdMid
            } else {
                jdHigh = jdMid
            }
        }

        return (jdLow + jdHigh) / 2.0
    }

    private data class TamilCalendarResult(
        val tamilDay: Int,
        val samvatsara: Samvatsara? = null,
    )

    private fun calculateTamilCalendar(
        currDttm: LocalDateTime,
        sunLongitude: Double,
        swe: SwissEph
    ): TamilCalendarResult {

        val monthIndex = (sunLongitude / 30.0).toInt()
        val monthStartLongitude = monthIndex * 30.0

        // Find the previous solar ingress into this Tamil month.
        val jdNow = julianDayUt(currDttm)

        var jdLow = jdNow - 40.0
        var jdHigh = jdNow

        fun getSunLongitude(jd: Double): Double {
            val result = DoubleArray(6)
            val error = StringBuffer()

            swe.swe_calc_ut(
                jd,
                SweConst.SE_SUN,
                SID_FLAGS,
                result,
                error
            )

            if (error.isNotEmpty()) {
                throw IllegalStateException("Sun calculation failed: $error")
            }

            return (result[0] + 360.0) % 360.0
        }

        fun relativeLongitude(jd: Double): Double {
            return (
                    getSunLongitude(jd) - monthStartLongitude + 360.0
                    ) % 360.0
        }

        // Before ingress, the relative longitude is above 180 degrees.
        // After ingress, it is below 180 degrees.
        repeat(40) {
            val jdMid = (jdLow + jdHigh) / 2.0

            if (relativeLongitude(jdMid) > 180.0) {
                jdLow = jdMid
            } else {
                jdHigh = jdMid
            }
        }

        val ingressLocal = julianDayUtToLocalDttm(jdHigh)
        val ingressDate = ingressLocal.toLocalDate()

        // Tamil calendar day changes at sunrise.
        val (sunriseJd, _) = calculateSunriseSunset(
            swe,
            ingressDate.year,
            ingressDate.monthValue,
            ingressDate.dayOfMonth,
            Constants.userLocation.latitude,
            Constants.userLocation.longitude
        )

        val ingressSunrise = julianDayUtToLocalDttm(sunriseJd)

        val tamilMonthStartDate =
            if (ingressLocal.isAfter(ingressSunrise)) {
                ingressDate.plusDays(1)
            } else {
                ingressDate
            }

        val tamilDay =
            java.time.temporal.ChronoUnit.DAYS.between(
                tamilMonthStartDate,
                currDttm.toLocalDate()
            ).toInt() + 1

        // Tamil year: Chithirai through Margazhi belong to
        // the current Gregorian year; Thai through Panguni
        // belong to the previous Gregorian year.
        val tamilYear =
            if (monthIndex >= 9) currDttm.year - 1
            else currDttm.year

        // 1987-88 = Prabhava (index 0)
        val samvatsaraIndex =
            Math.floorMod(tamilYear - 1987, 60)

        val samvatsara = Samvatsara.entries[samvatsaraIndex]

        return TamilCalendarResult(
            tamilDay = tamilDay,
            samvatsara = samvatsara
        )
    }

    private fun getTamilMonth(sunLongitude: Double): TamilMonth {

        return when ((sunLongitude / 30.0).toInt()) {
            0 -> TamilMonth.CHITHIRAI
            1 -> TamilMonth.VAIKASI
            2 -> TamilMonth.AANI
            3 -> TamilMonth.AADI
            4 -> TamilMonth.AVANI
            5 -> TamilMonth.PURATTASI
            6 -> TamilMonth.IYPPASI
            7 -> TamilMonth.KARTHIGAI
            8 -> TamilMonth.MARGAZHI
            9 -> TamilMonth.THAI
            10 -> TamilMonth.MAASI
            11 -> TamilMonth.PANGUNI
            else -> error("Invalid Sun longitude: $sunLongitude")
        }
    }

    // chandrashtama Calculation
    private fun getChandrashtamaRasi(moonLongitude: Double): Rasi {

        val moonRasiIndex = (moonLongitude / RASI_DEGREES_PER_SEGMENT).toInt() % 12
        val affectedJanmaRasiIndex = (moonRasiIndex - 7 + 12) % 12
        val affectedJanmaRasi = Rasi.entries.getOrElse(affectedJanmaRasiIndex) { Rasi.MESHA }
//        Log.d(TAG, "getChandrashtamaRasi AffectedJanmaRasi = $affectedJanmaRasi")

        return affectedJanmaRasi
    }

    fun lunarPhaseDeg(jd: Double, swe: SwissEph): Double {
        val moon = DoubleArray(6)
        val sun = DoubleArray(6)

        swe.swe_calc(jd, SweConst.SE_MOON, SID_FLAGS, moon, null)
        swe.swe_calc(jd, SweConst.SE_SUN, SID_FLAGS, sun, null)

        return ((moon[0] - sun[0]) + 360.0) % 360.0
    }

    // this function uses the pancha anga + rahu kala , yama ganda , chandrashtama etc to arrive at a number,
    // weightage should be given as follows
    //    1. Nakshatra ⭐⭐⭐⭐⭐
    //    2. Tithi ⭐⭐⭐⭐
    //    3. Yoga ⭐⭐⭐
    //    4. Karana ⭐⭐
    //    5. Vaara ⭐
    //    Nakshatra → highest
    //    Tithi → high
    //    Yoga → medium
    //    Karana → low
    //    Vaara → lowest
    private fun calculateAuspiciousnessScore(
        thithi: Thithi,
        nakshatra: Nakshatra,
        yoga: Yoga,
        karana: Karana,
        vaara: Vaara,
        rahuKalam: TimeWindow,
        yamaGandam: TimeWindow,
        nallaNeram: List<TimeWindow>,
        gulikai: TimeWindow,
        currentDttm: LocalDateTime
    ): Int {
        var score = 0.0

        score += thithiScore(thithi)
        score += nakshatraScore(nakshatra)
        score += yogaScore(yoga)
        score += karanaScore(karana)
        score += vaaraScore(vaara)

        val currentTime = currentDttm.toLocalTime()

        // Optional bonus if you decide to re-enable Nalla Neram scoring:
        // if (nallaNeram.orEmpty().any { it.contains(currentTime) }) {
        //     score += 15.0
        // }

        if (rahuKalam.contains(currentTime)) {
            score -= 20.0
        }

        if (yamaGandam.contains(currentTime)) {
            score -= 20.0
        }

        if (gulikai.contains(currentTime)) {
            score -= 5.0
        }

        return ceil(score).toInt().coerceIn(1, 100)
    }

    fun isMuhurthaDay(
        tamilMonth: TamilMonth,
        vaara: Vaara,
        thithi: Thithi,
        nakshatra: Nakshatra
    ): Boolean {

        val allowedMonths = setOf(
            TamilMonth.CHITHIRAI,
            TamilMonth.VAIKASI,
            TamilMonth.AANI,
            TamilMonth.AVANI,
            TamilMonth.IYPPASI,
            TamilMonth.KARTHIGAI,
            TamilMonth.THAI,
            TamilMonth.MAASI,
            TamilMonth.PANGUNI
        )

        val allowedVaaras = setOf(
            Vaara.SOMA,
            Vaara.BUDHA,
            Vaara.GURU,
            Vaara.SHUKRA
        )

        // Rikta Tithis (Chaturthi, Navami, Chaturdashi) are excluded by default from this list
        val allowedThithis = setOf(
            Thithi.DWITIYA,
            Thithi.TRITIYA,
            Thithi.PANCHAMI,
            Thithi.SAPTAMI,
            Thithi.DASHAMI,
            Thithi.EKADASHI,
            Thithi.DWADASHI,
            Thithi.TRAYODASHI
        )

        val allowedNakshatras = setOf(
            Nakshatra.ROHINI,
            Nakshatra.MRIGASHIRSHA,
            Nakshatra.PUNARVASU,
            Nakshatra.PUSHYA,
            Nakshatra.UTTARA_PHALGUNI,
            Nakshatra.HASTHA,
            Nakshatra.SWAATHI,
            Nakshatra.CHITRA,
            Nakshatra.ANURADHA,
            Nakshatra.UTTARA_ASHADA,
            Nakshatra.UTTARA_BHADRAPADA,
            Nakshatra.REVATHI
        )

        val premiumSundayNakshatras = setOf(
            Nakshatra.ROHINI,
            Nakshatra.PUSHYA,
            Nakshatra.HASTHA,
            Nakshatra.SHATABHISHA,
            Nakshatra.REVATHI,
            Nakshatra.UTTARA_PHALGUNI
        )

        // 1. Avoid certain Tamil months entirely
        if (tamilMonth !in allowedMonths) {
            return false
        }

        // 2. Tuesday (Mangal) and Saturday (Shani) are strictly avoided for Subha Muhurthams
        if (vaara == Vaara.MANGAL || vaara == Vaara.SHANI) {
            return false
        }

        // 3. Rikta Tithi and Chaturthi Exclusion Filter
        // Standard Chaturthi (4th), Navami (9th), Chaturdashi (14th) along with Amavasya/Purnima cycles
        val isChaturthi = (thithi == Thithi.CHATURTHI)
        val isRiktaTithi = isChaturthi || (thithi == Thithi.NAVAMI) || (thithi == Thithi.CHATURDASHI)

        if (isRiktaTithi) {
            // Exception Rule: Thursday Chaturthi forms a neutralizing Siddha Yoga
            // If it is a Thursday Chaturthi, we let it bypass this elimination check.
            val isThursdayChaturthi = (isChaturthi && vaara == Vaara.GURU)
            if (!isThursdayChaturthi) {
                return false
            }
        }

        val hasGoodThithi = thithi in allowedThithis || (isChaturthi && vaara == Vaara.GURU)
        if (!hasGoodThithi) {
            return false
        }

        // 4. Dagdha Yoga (Burnt Day-Tithi Collisions) Check
        val isDagdhaDay = when (vaara) {
            Vaara.RAVI   -> thithi == Thithi.DWITIYA
            Vaara.SOMA   -> thithi == Thithi.CHATURTHI
            Vaara.MANGAL -> thithi == Thithi.PANCHAMI
            Vaara.BUDHA  -> thithi == Thithi.SHASHTI
            Vaara.GURU   -> thithi == Thithi.SAPTAMI
            Vaara.SHUKRA -> thithi == Thithi.ASHTAMI
            Vaara.SHANI  -> thithi == Thithi.NAVAMI
            else         -> false
        }
        if (isDagdhaDay) {
            return false
        }

        // 5. Sunday (Ravi) Constraint Filter (Check this BEFORE the generic weekday list)
        if (vaara == Vaara.RAVI) {
            val isGoodSundayNakshatra = nakshatra in premiumSundayNakshatras
//            Log.i(TAG, "--pass 4 (Sunday Branch: $isGoodSundayNakshatra) ---")
            return isGoodSundayNakshatra
        }

        // 6. Nakshatra Baseline Verification
        val hasGoodNakshatra = nakshatra in allowedNakshatras
        if (!hasGoodNakshatra) {
            return false
        }

        // 7. Monday, Wednesday, Thursday, Friday Output Finalization
        return vaara in allowedVaaras && nakshatra in allowedNakshatras
    }

} // end of object PanchangamCalculator

fun findTithiEndTime(
    jdStart: Double,
    tithiIndex: Int,
    swe: SwissEph
): Double {

    // Target Moon–Sun angle where this Thithi ends
    val targetPhase = (tithiIndex + 1) * 12.0

    val startPhase = lunarPhaseDeg(jdStart, swe)

    var jdLow = jdStart
    var jdHigh = jdStart + 1.5   // safe upper bound (~36 hours)

    // Ensure jdHigh crosses the target phase (handle 360° wrap properly)
    while (true) {
        val phaseHigh = lunarPhaseDeg(jdHigh, swe)
        val delta = (phaseHigh - startPhase + 360.0) % 360.0

        if (startPhase + delta >= targetPhase) break
        jdHigh += 0.25   // step by 6 hours
    }

    // Binary search refinement (~1 second precision)
    repeat(40) {
        val jdMid = (jdLow + jdHigh) / 2.0
        val phaseMid = lunarPhaseDeg(jdMid, swe)
        val deltaMid = (phaseMid - startPhase + 360.0) % 360.0

        if (startPhase + deltaMid < targetPhase) {
            jdLow = jdMid
        } else {
            jdHigh = jdMid
        }
    }

    return (jdLow + jdHigh) / 2.0
}

fun findNakshatraEndTime(
    jdStart: Double,
    swe: SwissEph
): Double {

    val NAK_DEG = 360.0 / 27.0

    val startLon = moonLongitudeDeg(jdStart, swe)   // 0..360
    val startIndex = floor(startLon / NAK_DEG).toInt()
    val targetLon = (startIndex + 1) * NAK_DEG

    var jdLow = jdStart
    var jdHigh = jdStart + 1.2   // Nakshatra max ~24 hrs (safe)

    // Ensure upper bound crosses target longitude (handle 360 wrap)
    while (true) {
        val lonHigh = moonLongitudeDeg(jdHigh, swe)
        val delta = (lonHigh - startLon + 360.0) % 360.0

        if (startLon + delta >= targetLon) break
        jdHigh += 0.25   // step 6 hours
    }

    // Binary refinement (~1 second accuracy)
    repeat(40) {
        val jdMid = (jdLow + jdHigh) / 2.0
        val lonMid = moonLongitudeDeg(jdMid, swe)
        val deltaMid = (lonMid - startLon + 360.0) % 360.0

        if (startLon + deltaMid < targetLon) {
            jdLow = jdMid
        } else {
            jdHigh = jdMid
        }
    }

    return (jdLow + jdHigh) / 2.0
}

/**
 * Test mock for findYogaEndTime.
 * Returns a Julian Day (JD) timestamp set to exactly 1 minute,12 secs  after jdStart.
 */
fun findYogaEndTimeForTest(
    jdStart: Double,
    swe: SwissEph? = null // Made optional since ephemeris isn't needed for mock
): Double {
    val ONE_MINUTE_IN_DAYS = 5 / 1440.0 // 24 * 60 = 1440 minutes in a day
    return jdStart + ONE_MINUTE_IN_DAYS
}

fun findYogaEndTime(
    jdStart: Double,
    swe: SwissEph
): Double {

    val YOGA_DEG = 360.0 / 27.0

    val sunLonStart = sunLongitudeDeg(jdStart, swe)
    val moonLonStart = moonLongitudeDeg(jdStart, swe)
    val startSum = (sunLonStart + moonLonStart) % 360.0

    val startIndex = floor(startSum / YOGA_DEG).toInt()
    val targetAngle = (startIndex + 1) * YOGA_DEG

    var jdLow = jdStart
    var jdHigh = jdStart + 1.2   // Yoga < 24h (safe)

    // Ensure boundary crossing (wrap-safe)
    while (true) {
        val sumHigh =
            (sunLongitudeDeg(jdHigh, swe) + moonLongitudeDeg(jdHigh, swe)) % 360.0

        val delta = (sumHigh - startSum + 360.0) % 360.0
        if (startSum + delta >= targetAngle) break

        jdHigh += 0.25   // 6-hour step
    }

    // Binary refinement
    repeat(40) {
        val jdMid = (jdLow + jdHigh) / 2.0
        val sumMid =
            (sunLongitudeDeg(jdMid, swe) + moonLongitudeDeg(jdMid, swe)) % 360.0

        val deltaMid = (sumMid - startSum + 360.0) % 360.0

        if (startSum + deltaMid < targetAngle) {
            jdLow = jdMid
        } else {
            jdHigh = jdMid
        }
    }

    return (jdLow + jdHigh) / 2.0
}

fun findKaranaEndTime(
    jdStart: Double,
    swe: SwissEph
): Double {

    val startPhase = lunarPhaseDeg(jdStart, swe)   // 0..360
    val karanaIndex = floor(startPhase / 6.0).toInt()
    val targetPhase = (karanaIndex + 1) * 6.0

    var jdLow = jdStart
    var jdHigh = jdStart + 0.8   // Karana < ~12 hours (safe)

    // Ensure boundary crossing (wrap-safe)
    while (true) {
        val phaseHigh = lunarPhaseDeg(jdHigh, swe)
        val delta = (phaseHigh - startPhase + 360.0) % 360.0

        if (startPhase + delta >= targetPhase) break
        jdHigh += 0.125   // 3-hour step
    }

    // Binary refinement (~1 second)
    repeat(40) {
        val jdMid = (jdLow + jdHigh) / 2.0
        val phaseMid = lunarPhaseDeg(jdMid, swe)
        val deltaMid = (phaseMid - startPhase + 360.0) % 360.0

        if (startPhase + deltaMid < targetPhase) {
            jdLow = jdMid
        } else {
            jdHigh = jdMid
        }
    }

    return (jdLow + jdHigh) / 2.0
}

fun moonLongitudeDeg(jdUt: Double, swe: SwissEph): Double {
    val xx = DoubleArray(6)
    swe.swe_calc_ut(
        jdUt,
        SweConst.SE_MOON,
        SID_FLAGS,
        xx,
        null
    )
    return (xx[0] + 360.0) % 360.0
}

fun sunLongitudeDeg(jdUt: Double, swe: SwissEph): Double {
    val xx = DoubleArray(6)
    swe.swe_calc_ut(
        jdUt,
        SweConst.SE_SUN,
        SID_FLAGS,
        xx,
        null
    )
    return (xx[0] + 360.0) % 360.0
}

fun calculateSunriseSunset(
    swe: SwissEph,
    year: Int,
    month: Int,
    day: Int,
    latitude: Double,
    longitude: Double
): Pair<Double, Double> {

    // Julian Day at 0h UT
    val sd = SweDate(year, month, day, 0.0, SweDate.SE_GREG_CAL)
    val jd = sd.julDay

    // Geo position: [longitude, latitude, altitude]
    val geopos = doubleArrayOf(
        longitude,
        latitude,
        0.0
    )

    val flags = SweConst.SEFLG_SWIEPH
    val serr = StringBuffer()

    val sunrise = DblObj()
    val sunset = DblObj()

    // Sunrise
    val retRise = swe.swe_rise_trans(
        jd,
        SweConst.SE_SUN,
        null,
        flags,
        SweConst.SE_CALC_RISE,
        geopos,
        0.0,
        0.0,
        sunrise,
        serr
    )

    // Sunset
    val retSet = swe.swe_rise_trans(
        jd,
        SweConst.SE_SUN,
        null,
        flags,
        SweConst.SE_CALC_SET,
        geopos,
        0.0,
        0.0,
        sunset,
        serr
    )

    if (retRise < 0 || retSet < 0) {
        throw RuntimeException("Rise/Set error: $serr")
    }

    val sunriseJD: Double = sunrise.`val`
    val sunsetJD: Double = sunset.`val`

    return Pair(sunriseJD, sunsetJD)
}

fun calculateStaticRahuYamaGulikai(
    dayOfWeek: DayOfWeek
): Triple<TimeWindow, TimeWindow, TimeWindow> {
    return Triple(
        StaticRahuKalamMap.getValue(dayOfWeek),
        StaticYamaGandamMap.getValue(dayOfWeek),
        StaticGulikaiKalamMap.getValue(dayOfWeek)
    )
}

fun calculateDynamicRahuYamaGulikai(
    sunrise: LocalDateTime,
    sunset: LocalDateTime
): Triple<TimeWindow, TimeWindow, TimeWindow> {
    val rahuSegmentMap = mapOf(
        DayOfWeek.SUNDAY to 8,
        DayOfWeek.MONDAY to 2,
        DayOfWeek.TUESDAY to 7,
        DayOfWeek.WEDNESDAY to 5,
        DayOfWeek.THURSDAY to 6,
        DayOfWeek.FRIDAY to 4,
        DayOfWeek.SATURDAY to 3
    )

    val yamaSegmentMap = mapOf(
        DayOfWeek.SUNDAY to 5,
        DayOfWeek.MONDAY to 4,
        DayOfWeek.TUESDAY to 3,
        DayOfWeek.WEDNESDAY to 2,
        DayOfWeek.THURSDAY to 1,
        DayOfWeek.FRIDAY to 7,
        DayOfWeek.SATURDAY to 6
    )

    val gulikaiSegmentMap = mapOf(
        DayOfWeek.SUNDAY to 6,
        DayOfWeek.MONDAY to 5,
        DayOfWeek.TUESDAY to 4,
        DayOfWeek.WEDNESDAY to 3,
        DayOfWeek.THURSDAY to 2,
        DayOfWeek.FRIDAY to 1,
        DayOfWeek.SATURDAY to 7
    )

    val dayOfWeek = sunrise.dayOfWeek
    val segmentMinutes = Duration.between(sunrise, sunset).toMinutes() / 8

    fun segmentWindow(segmentMap: Map<DayOfWeek, Int>): TimeWindow {
        val segmentIndex = segmentMap[dayOfWeek] ?: 1
        val start = sunrise.plusMinutes((segmentIndex - 1) * segmentMinutes)
        val end = start.plusMinutes(segmentMinutes)
        return TimeWindow(start.toLocalTime(), end.toLocalTime())
    }

    return Triple(
        segmentWindow(rahuSegmentMap),
        segmentWindow(yamaSegmentMap),
        segmentWindow(gulikaiSegmentMap)
    )
}

fun getRahuKaalamYamaGandamGulikaiPeriods(
    dayOfWeek: DayOfWeek,
    sunrise: LocalDateTime,
    sunset: LocalDateTime,
    useDynamic: Boolean
): Triple<TimeWindow, TimeWindow, TimeWindow> {
    return if (useDynamic) {
        // Calls your original dynamic function
        calculateDynamicRahuYamaGulikai(sunrise, sunset)
    } else {
        // Calls the static mapping function
        calculateStaticRahuYamaGulikai(dayOfWeek)
    }
}

private fun getNextPanchangamRefreshTime(
    calcDate: LocalDate,
    thithiEndTime: LocalDateTime,
    nakshatraEndTime: LocalDateTime,
    yogaEndTime: LocalDateTime,
    karanaEndTime: LocalDateTime,
    rahuKalam: TimeWindow,
    yamaGandam: TimeWindow,
    nallaNeramWindows: List<TimeWindow>,
    now: LocalDateTime = LocalDateTime.now(Constants.userLocation.zoneId)
): LocalDateTime {

    val baseTimes = listOfNotNull(
        thithiEndTime,
        nakshatraEndTime,
        yogaEndTime,
        karanaEndTime,
        calcDate.atTime(rahuKalam.start),
        calcDate.atTime(rahuKalam.end),
        calcDate.atTime(yamaGandam.start),
        calcDate.atTime(yamaGandam.end)
    )

    // Keep Nalla Neram commented out just as you had it:
    // val nallaTimes = nallaNeramWindows.flatMap { window ->
    //     listOf(
    //         calcDate.atTime(window.start),
    //         calcDate.atTime(window.end)
    //     )
    // }

    val nextChange = baseTimes
        .filter { it.isAfter(now) }
        .minOrNull()

    val fallbackNextRefresh = calcDate.plusDays(1).atTime(6, 0)

    return nextChange
        ?: fallbackNextRefresh.takeIf { it.isAfter(now) }
        ?: now.plusHours(6)
}
