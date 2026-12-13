package com.sd.nithyadharma.util

import android.util.Log
import com.sd.nithyadharma.model.HinduCalendarAttr.HinduCalendar
import com.sd.nithyadharma.model.HinduCalendarAttr.Rasi
import com.sd.nithyadharma.model.HinduCalendarAttr.ayanamName
import com.sd.nithyadharma.model.HinduCalendarAttr.karanaName
import com.sd.nithyadharma.model.HinduCalendarAttr.maasamName
import com.sd.nithyadharma.model.HinduCalendarAttr.nakshatraName
import com.sd.nithyadharma.model.HinduCalendarAttr.observanceName
import com.sd.nithyadharma.model.HinduCalendarAttr.pakshaName
import com.sd.nithyadharma.model.HinduCalendarAttr.ruthuName
import com.sd.nithyadharma.model.HinduCalendarAttr.samvatsaraName
import com.sd.nithyadharma.model.HinduCalendarAttr.thithiName
import com.sd.nithyadharma.model.HinduCalendarAttr.vaaraName
import com.sd.nithyadharma.model.HinduCalendarAttr.yogaName
import com.sd.nithyadharma.model.NDLanguage
import com.sd.nithyadharma.util.CommonFunctions.getRelativeDayPrefix
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAccessor
import java.util.Locale

object MorningBriefingHelper {

    private data class ScriptTemplates(
        val greeting: String,
        val today: String,
        val samvatsara: String,
        val ayana: String,
        val ruthu: String,
        val paksha: String,
        val thithi: String,
        val nakshatra: String,
        val yoga: String,
        val karana: String,
        val chandrashtama: String,
        val rahu: String,
        val nalla: String,
        val observances: String
    )

    private val scriptTemplates = mapOf(
        NDLanguage.EN to ScriptTemplates(
            "Namaste %s.",
            "Today is %s, %s %s.",
            "The Samvatsara is %s.",
            "The ayana is %s.",
            "The season is %s.",
            "The paksha is %s.",
            "Tithi is %s until %s.",
            "Nakshatra is %s until %s.",
            "Yoga is %s.",
            "Karana is %s.",
            "Chandrashtama is active for your rasi today, so take extra care.",
            "Rahu Kalam is %s.",
            "Nalla Neram is %s.",
            "Today's observances are: %s."
        ),
        NDLanguage.TA to ScriptTemplates(
            "வணக்கம் %s.",
            "இன்று %s, %s %s.",
            "இந்த ஆண்டின் பெயர் %s.",
            "அயனம் %s.",
            "ருது %s.",
            "பட்சம் %s.",
            "திதி %s %s வரை.",
            "நட்சத்திரம் %s %s வரை.",
            "யோகம் %s.",
            "கரணம் %s.",
            "இன்று உங்களுக்கு சந்திராஷ்டமம், கவனமாக இருக்கவும்.",
            "ராகு காலம் %s.",
            "நல்ல நேரம் %s.",
            "இன்றைய விசேஷங்கள்: %s."
        ),
        NDLanguage.KA to ScriptTemplates(
            "ನಮಸ್ಕಾರ %s.",
            "ಇಂದು %s, %s %s.",
            "ಈ ವರ್ಷದ ಸಂವತ್ಸರ %s.",
            "ಅಯನ %s.",
            "ಋತು %s.",
            "ಪಕ್ಷ %s.",
            "ತಿಥಿ %s %s ವರೆಗೆ.",
            "ನಕ್ಷತ್ರ %s %s ವರೆಗೆ.",
            "ಯೋಗ %s.",
            "ಕರಣ %s.",
            "ಇಂದು ನಿಮಗೆ ಚಂದ್ರಾಷ್ಟಮವಿದೆ, ಜಾಗರೂಕರಾಗಿರಿ.",
            "ರಾಹು ಕಾಲ %s.",
            "ಒಳ್ಳೆಯ ಸಮಯ %s.",
            "ಇಂದಿನ ವಿಶೇಷಗಳು: %s."
        ),
        NDLanguage.HI to ScriptTemplates(
            "नमस्कार %s।",
            "आज %s, %s %s।",
            "इस वर्ष का संवत्सर %s है।",
            "अयन %s है।",
            "ऋतु %s है।",
            "पक्ष %s है।",
            "तिथि %s %s तक।",
            "नक्षत्र %s %s तक।",
            "योग %s है।",
            "करण %s है।",
            "आज आपके लिए चंद्राष्टम है, इसलिए सावधान रहें।",
            "राहु काल %s।",
            "शुभ समय %s।",
            "आज के विशेष पर्व और व्रत: %s।"
        )
    )

    private val spokenTimeFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("K:mm", Locale.ENGLISH)

    private fun LocalDateTime.toSpokenTime(
        referenceDate: LocalDate,
        currentLang: NDLanguage
    ): String {
        val time = format(spokenTimeFormatter).replace(":00", "")
        val timePeriod = getTimePeriod(hour, currentLang)

        val relativeDay = getRelativeDayPrefix(
            toLocalDate(),
            referenceDate,
            currentLang
        )
        val spokenTime = if (currentLang == NDLanguage.TA) {
            prepareTamilTts(time)
        } else {
            time
        }

        return relativeDay + timePeriod + " " + spokenTime
    }

    fun toggle(
        calendar: HinduCalendar?,
        lang: NDLanguage,
        referenceDate: LocalDate,
        userName: String = "",
        userRasi: Rasi? = null,
        isSpeaking: () -> Boolean,
        stopSpeaking: () -> Unit,
        speakText: (String, NDLanguage) -> Unit
    ) {
        if (isSpeaking()) {
            stopSpeaking()
            return
        }

        val script = calendar?.let {
            buildScript(it, lang, referenceDate, userName, userRasi)
        } ?: return

        Log.d("TTS_DEBUG", "Speaking script:\n$script")
        speakText(script, lang)
    }

    fun buildScript(
        hindCal: HinduCalendar,
        currentLang: NDLanguage,
        referenceDate: LocalDate,
        userName: String = "",
        userRasi: Rasi? = null
    ): String {

        val t = scriptTemplates[currentLang] ?: scriptTemplates.getValue(NDLanguage.EN)

        val samvatsara = hindCal.samvatsara?.let {
            samvatsaraName(it, currentLang)
        }.orEmpty()

        val ayanam = hindCal.ayanam?.let {
            ayanamName(it, currentLang)
        }.orEmpty()

        val ruthu = hindCal.ruthu?.let {
            ruthuName(it, currentLang)
        }.orEmpty()

        val monthName = hindCal.maasam?.let {
            maasamName(it, currentLang)
        }.orEmpty()

        val paksha = hindCal.paksha?.let {
            pakshaName(it, currentLang)
        }.orEmpty()

        val dayName = hindCal.vaara?.let {
            vaaraName(it, currentLang)
        }.orEmpty()

        val thithiName = hindCal.thithi?.let {
            thithiName(it, currentLang)
        }.orEmpty()

        val nakshatraName = hindCal.nakshatra?.let {
            nakshatraName(it, currentLang)
        }.orEmpty()

        val yoga = hindCal.yoga?.let {
            yogaName(it, currentLang)
        }.orEmpty()

        val karana = hindCal.karana?.let {
            karanaName(it, currentLang)
        }.orEmpty()

        val dayNum = hindCal.tamilDay?.toString().orEmpty()

        // These helpers must use referenceDate to identify tomorrow's events.
        val thithiEnd = hindCal.thithiEndTime?.toSpokenTime(referenceDate, currentLang)
        val nakshatraEnd = hindCal.nakshatraEndTime?.toSpokenTime(referenceDate, currentLang)
        Log.d("Panchangam", "NAKSHATRA endTime=${hindCal.nakshatraEndTime} ,nakshatraEnd text $nakshatraEnd ")

        val isChandrashtama =
            userRasi != null && hindCal.chandrashtamaRasi == userRasi

        val rahuText = hindCal.rahuKalam?.let {
            formatRange(it.start, it.end, currentLang)
        }
        Log.d("Panchangam", "rahuText is $rahuText")

        val nallaText = hindCal.nallaNeram?.firstOrNull()?.let {
            formatRange(it.start, it.end, currentLang)
        }

        val observanceText = hindCal.observances
            .map { observanceName(it, currentLang) }
            .distinct()
            .joinToString(", ")

        return buildString {

            fun add(template: String, vararg args: Any?) {
                append(String.format(Locale.ROOT, template, *args))
                append(' ')
            }

            fun hasValue(value: String) =
                value.isNotBlank() && value != "—"

            if (userName.isNotBlank()) {
                add(t.greeting, userName)
            }

            if (hasValue(dayName)) {
                add(t.today, dayName, monthName, dayNum)
            }

            if (hasValue(samvatsara)) add(t.samvatsara, samvatsara)
            if (hasValue(ayanam)) add(t.ayana, ayanam)
            if (hasValue(ruthu)) add(t.ruthu, ruthu)
            if (hasValue(paksha)) add(t.paksha, paksha)

            if (hasValue(thithiName)) {
                add(t.thithi, thithiName, thithiEnd?.let { " $it" } ?: "")
            }

            if (hasValue(nakshatraName)) {
                add(t.nakshatra, nakshatraName, nakshatraEnd?.let { " $it" } ?: "")
            }

            if (hasValue(yoga)) add(t.yoga, yoga)
            if (hasValue(karana)) add(t.karana, karana)

            if (!rahuText.isNullOrBlank()) add(t.rahu, rahuText)
            if (!nallaText.isNullOrBlank()) add(t.nalla, nallaText)

            if (observanceText.isNotBlank()) {
                add(t.observances, observanceText)
            }

            if (isChandrashtama) {
                append(t.chandrashtama).append(' ')
            }

        }.trim()
    }

    private fun prepareTamilTts(text: String): String {
        return text.replace(Regex("""(\d{1,2}):(\d{2})""")) { match ->
            val hour = match.groupValues[1].toInt()
            val minute = match.groupValues[2].toInt()

            val hourText = when (hour) {
                0 -> "பன்னிரண்டு"
                1 -> "ஒரு"
                2 -> "இரண்டு"
                3 -> "மூன்று"
                4 -> "நான்கு"
                5 -> "ஐந்து"
                6 -> "ஆறு"
                7 -> "ஏழு"
                8 -> "எட்டு"
                9 -> "ஒன்பது"
                10 -> "பத்து"
                11 -> "பதினொன்று"
                12 -> "பன்னிரண்டு"
                else -> hour.toString()
            }

            // imp since hour is mapped , tamils fine even if all minutes aint mapped
            if (minute == 0) {
                "$hourText மணி"
            } else {
                val minuteText = when (minute) {
                    15 -> "பதினைந்து"
                    30 -> "முப்பது"
                    45 -> "நாற்பத்தைந்து"
                    else -> minute.toString()
                }
                "$hourText மணி $minuteText நிமிடங்கள்"
            }
        }
    }

    private fun formatRange(
        start: LocalTime,
        end: LocalTime,
        lang: NDLanguage
    ): String {
        val s = start.format(DateTimeFormatter.ofPattern("h:mm", Locale.ENGLISH))
        val e = end.format(DateTimeFormatter.ofPattern("h:mm", Locale.ENGLISH))

        val startPeriod = getTimePeriod(start.hour, lang)
        val endPeriod = getTimePeriod(end.hour, lang)

        return when (lang) {
//            NDLanguage.TA ->
//                if (startPeriod == endPeriod)
//                    "$startPeriod $s முதல் $e வரை"
//                else
//                    "$startPeriod $s முதல் $endPeriod $e வரை"
            NDLanguage.TA ->
                prepareTamilTts(
                    if (startPeriod == endPeriod)
                        "$startPeriod $s முதல் $e வரை"
                    else
                        "$startPeriod $s முதல் $endPeriod $e வரை"
                )

            NDLanguage.KA ->
                if (startPeriod == endPeriod)
                    "$startPeriod $s ರಿಂದ $e ವರೆಗೆ"
                else
                    "$startPeriod $s ರಿಂದ $endPeriod $e ವರೆಗೆ"

            NDLanguage.HI ->
                if (startPeriod == endPeriod)
                    "$startPeriod $s से $e तक"
                else
                    "$startPeriod $s से $endPeriod $e तक"

            NDLanguage.EN ->
                if (startPeriod == endPeriod)
                    "from $s $startPeriod to $e $endPeriod"
                else
                    "from $s $startPeriod to $e $endPeriod"
        }
    }

    private fun getTimePeriod(hour: Int, lang: NDLanguage): String =
        when (lang) {
//            NDLanguage.EN -> if (hour < 12) "AM" else "PM"

            NDLanguage.EN -> when (hour) {
                in 4..11 -> "Morning"
                in 12..15 -> "Afternoon"
                in 16..18 -> "Evening"
                else -> "Night"
            }
            NDLanguage.TA -> when (hour) {
                in 4..11 -> "காலை"
                in 12..15 -> "பிற்பகல்"
                in 16..18 -> "மாலை"
                else -> "இரவு"
            }
            NDLanguage.KA -> when (hour) {
                in 4..11 -> "ಬೆಳಿಗ್ಗೆ"
                in 12..15 -> "ಮಧ್ಯಾಹ್ನ"
                in 16..18 -> "ಸಂಜೆ"
                else -> "ರಾತ್ರಿ"
            }

            NDLanguage.HI -> when (hour) {
                in 4..11 -> "सुबह"
                in 12..15 -> "दोपहर"
                in 16..18 -> "शाम"
                else -> "रात"
            }
        }
}