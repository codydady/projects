package com.sd.nithyadharma.util

import android.util.Log
import com.sd.nithyadharma.model.HinduCalendarAttr.DetailedCalendarDay
import com.sd.nithyadharma.model.HinduCalendarAttr.LunarMonth
import com.sd.nithyadharma.model.HinduCalendarAttr.ObservanceEvent
import com.sd.nithyadharma.model.HinduCalendarAttr.ObservanceMatch
import com.sd.nithyadharma.model.HinduCalendarAttr.PanchangamInterval
import com.sd.nithyadharma.model.HinduCalendarAttr.TamilMonth
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime

object ObservanceMatcher {

    // Zero-based Tithi indices.
    private const val SHUKLA_CHATURTHI = 3
    private const val SHUKLA_SASHTI = 5
    private const val SHUKLA_ASHTAMI = 7
    private const val SHUKLA_NAVAMI = 8

    private const val SHUKLA_TRITIYA = 2
    private const val SHUKLA_EKADASHI = 10
    private const val SHUKLA_DWADASHI = 11
    private const val SHUKLA_TRAYODASHI = 12
    private const val POURNAMI = 14

    private const val KRITTIKA_NAKSHATRA = 2
    private const val POOSAM_NAKSHATRA = 7
    private const val PURVA_PHALGUNI_NAKSHATRA = 10
    private const val DHANISHTA_NAKSHATRA = 22

    private const val KRISHNA_CHATURTHI = 18
    private const val KRISHNA_ASHTAMI = 22
    private const val KRISHNA_EKADASHI = 25
    private const val KRISHNA_DWADASHI = 26
    private const val KRISHNA_TRAYODASHI = 27
    private const val KRISHNA_CHATURDASHI = 28
    private const val AMAVASYA = 29

    // Shukla Paksha
    private const val SHUKLA_PRATHAMA = 0
    private const val SHUKLA_PANCHAMI = 4
    private const val SHUKLA_DASHAMI = 9

    // Krishna Paksha
    private const val KRISHNA_PANCHAMI = 19

    // Nakshatra indices (zero-based)
    private const val MAGHA_NAKSHATRA = 9
    private const val UTTARA_PHALGUNI_NAKSHATRA = 11
    private const val VISHAKHA_NAKSHATRA = 15
    private const val AARDHRA_NAKSHATRA = 5

    private const val ENABLE_CANDIDATE_LOGGING = true

    fun findObservances(days: List<DetailedCalendarDay>): List<ObservanceMatch> {
        if (days.isEmpty()) return emptyList()

        val sortedDays = days.sortedBy { it.date }
        val results = mutableListOf<ObservanceMatch>()

        sortedDays.forEachIndexed { index, day ->
            val astronomy = day.observance
            val sunrise = astronomy.sunrise
            val sunset = astronomy.sunset
            val moonrise = astronomy.moonrise
            val tithiIntervals = astronomy.tithiIntervals
            val sunriseTithi = sunrise?.let { findTithiAt(tithiIntervals, it) }

            checkAmavasai(results, day, tithiIntervals, sunrise, sunset)
            checkPournami(results, day, sunriseTithi, sunrise)
            checkPradosham(results, day, tithiIntervals, sunset)
            checkSankataharaChaturthi(results, day, tithiIntervals, moonrise)
            checkGaneshChaturthi(results, day, tithiIntervals, sunrise, sunset)

            // Sunrise-based observances.
            checkSashti(results, day, sunriseTithi, sunrise)
            checkTheipiraiAshtami(results, sortedDays, index, day, sunriseTithi, sunrise)
            checkAshtami(results, sortedDays, index, day, tithiIntervals, sunrise, sunset)

            // Nishita observances share the same calculated midpoint.
            val nextDay = sortedDays.getOrNull(index + 1)
                ?.takeIf { it.date == day.date.plusDays(1) }
            checkNishitaObservances(results, day, tithiIntervals, sunset, nextDay?.observance?.sunrise)

            checkKrithigai(results, day, astronomy.nakshatraIntervals, sunset)
            checkThaiPoosam(results, day, astronomy.nakshatraIntervals, sunrise)
            checkAadiPooram(results, day, astronomy.nakshatraIntervals, sunrise)
            checkAvaniAvittam(results, day, astronomy.nakshatraIntervals, sunrise)
            checkRamaNavami(results, day, tithiIntervals, sunrise, sunset)
            checkAkshayaTritiya(results, day, tithiIntervals, sunrise, sunset)

            // -----------------------------------------
            // ADDITIONAL TAMIL / HINDU OBSERVANCES
            // -----------------------------------------

            checkThaiAmavasai(results, day, tithiIntervals, sunrise, sunset)
            checkHanumathJayanthi(results, day, sunriseTithi, sunrise)
            checkVasanthaPanchami(results, day, sunriseTithi, sunrise)
            checkMaasiMagam(results, day, astronomy.nakshatraIntervals, sunrise)
            checkKaradaiyanNonbu(results, day, nextDay, sunriseTithi)
            checkTeluguNewYear(results, day, tithiIntervals, sunrise, sunset)
            checkPanguniUthiram(results, day, astronomy.nakshatraIntervals, sunrise)
            checkChitraPournami(results, day, sunriseTithi, sunrise)
            checkVaigasiVisagam(results, day, astronomy.nakshatraIntervals, sunrise)
            checkAadiAmavasai(results, day, tithiIntervals, sunrise, sunset)
            checkVaralakshmiViratham(results, sortedDays, day)
            checkMahalayaAmavasai(results, day, tithiIntervals, sunrise, sunset)
            checkNavarathiriArambam(results, day, sunriseTithi, sunrise)
            checkSaraswathiPoojai(results, day, sunriseTithi, sunrise)
            checkVijayaDasami(results, day, sunriseTithi, sunrise)
            checkDeepavali(results, day, sunriseTithi, sunrise)
            checkKandhaSashtiArambam(results, day, sunriseTithi, sunrise)
            checkKarthigaiDeepam(results, day, astronomy.nakshatraIntervals, sunset)
            checkVaikundaEkadasi(results, day, sunriseTithi, sunrise)
            checkAarudraDarshanam(results, day, astronomy.nakshatraIntervals, sunrise)
            checkTyagarajarAradhanai(results, day, sunriseTithi, sunrise)

            // Tamil-calendar observances.
            checkPongal(results, day, sunriseTithi, sunrise)
            checkMaattuPongal(results, day, sunriseTithi, sunrise)
            checkKaanumPongal(results, day, sunriseTithi, sunrise)
            checkBhogi(results, day, sortedDays.getOrNull(index + 1), sunriseTithi)
            checkTamilNewYear(results, day, sunriseTithi, sunrise)
            checkAadiPerukku(results, day, sunriseTithi, sunrise)
            checkKoodaravalli(results, day, sunriseTithi, sunrise)
        }

        // Ekadashi is evaluated across the complete date range because its
        // Smarta rule depends on consecutive sunrise times.
        addSmartaEkadashiMatches(sortedDays, results)

        return results
    }

    private fun checkVaralakshmiViratham(
        results: MutableList<ObservanceMatch>,
        sortedDays: List<DetailedCalendarDay>,
        day: DetailedCalendarDay
    ) {
        if (day.date.dayOfWeek != DayOfWeek.FRIDAY) return
        if (day.hinduCalendar.maasam != TamilMonth.AVANI) return

        val sunrise = day.observance.sunrise ?: return

        // Find the actual tithi prevailing at sunrise on this date.
        val currentTithi = findTithiAt(
            day.observance.tithiIntervals,
            sunrise
        ) ?: return

        addMatch(
            results,
            ObservanceEvent.VARALAKSHMI_VIRATHAM,
            day.date,
            currentTithi,
            sunrise,
            log = true,
            isDuplicate = {
                it.event == ObservanceEvent.VARALAKSHMI_VIRATHAM &&
                        it.date == day.date
            }
        )
    }

    private fun checkTamilTithiEvent(
        results: MutableList<ObservanceMatch>,
        day: DetailedCalendarDay,
        sunriseTithi: PanchangamInterval?,
        sunrise: LocalDateTime?,
        month: TamilMonth,
        tithiIndex: Int,
        event: ObservanceEvent
    ) {
        if (day.hinduCalendar.maasam != month) return
        if (sunriseTithi?.index != tithiIndex || sunrise == null) return

        addMatch(
            results, event, day.date, sunriseTithi, sunrise,
            log = true,
            isDuplicate = {
                it.event == event && it.date == day.date
            }
        )
    }

    private fun checkLunarTithiEvent(
        results: MutableList<ObservanceMatch>,
        day: DetailedCalendarDay,
        sunriseTithi: PanchangamInterval?,
        sunrise: LocalDateTime?,
        month: LunarMonth,
        tithiIndex: Int,
        event: ObservanceEvent
    ) {
        if (day.hinduCalendar.lunarMaasam != month) return
        if (sunriseTithi?.index != tithiIndex || sunrise == null) return

        addMatch(
            results, event, day.date, sunriseTithi, sunrise,
            log = true,
            isDuplicate = {
                it.event == event && it.date == day.date
            }
        )
    }

    private fun checkTamilNakshatraEvent(
        results: MutableList<ObservanceMatch>,
        day: DetailedCalendarDay,
        intervals: List<PanchangamInterval>,
        referenceTime: LocalDateTime?,
        month: TamilMonth,
        nakshatraIndex: Int,
        event: ObservanceEvent
    ) {
        if (referenceTime == null) return
        if (day.hinduCalendar.maasam != month) return

        val nakshatra = findNakshatraAt(intervals, referenceTime) ?: return
        if (nakshatra.index != nakshatraIndex) return

        addMatch(
            results, event, day.date, nakshatra, referenceTime,
            log = true,
            isDuplicate = {
                it.event == event && it.date == day.date
            }
        )
    }

    private fun checkTamilAmavasaiEvent(
        results: MutableList<ObservanceMatch>,
        day: DetailedCalendarDay,
        intervals: List<PanchangamInterval>,
        sunrise: LocalDateTime?,
        sunset: LocalDateTime?,
        month: TamilMonth,
        event: ObservanceEvent
    ) {
        if (sunrise == null || sunset == null) return
        if (day.hinduCalendar.maasam != month) return

        val (amavasya, matchedAt) =
            findAmavasyaInAparahna(intervals, sunrise, sunset) ?: return

        addMatch(
            results, event, day.date, amavasya, matchedAt,
            log = true,
            isDuplicate = {
                it.event == event && it.date == day.date
            }
        )
    }

    // Amavasai: Amavasya must overlap Aparahna.
    private fun checkAmavasai(
        results: MutableList<ObservanceMatch>,
        day: DetailedCalendarDay,
        intervals: List<PanchangamInterval>,
        sunrise: LocalDateTime?,
        sunset: LocalDateTime?
    ) {
        if (sunrise == null || sunset == null) return

        findAmavasyaInAparahna(intervals, sunrise, sunset)?.let { (interval, matchedAt) ->
            addMatch(
                results, ObservanceEvent.AMAVASAI, day.date, interval, matchedAt,
                isDuplicate = {
                    it.event == ObservanceEvent.AMAVASAI &&
                            it.matchedAt >= interval.start &&
                            it.matchedAt < interval.end
                }
            )
        }
    }

    // Thai Amavasai: Amavasya in Tamil Thai.
    private fun checkThaiAmavasai(
        results: MutableList<ObservanceMatch>,
        day: DetailedCalendarDay,
        intervals: List<PanchangamInterval>,
        sunrise: LocalDateTime?,
        sunset: LocalDateTime?
    ) {
        checkTamilAmavasaiEvent(
            results, day, intervals, sunrise, sunset,
            TamilMonth.THAI, ObservanceEvent.THAI_AMAVASAI
        )
    }

    // Vasantha Panchami: Magha Shukla Panchami.
    private fun checkVasanthaPanchami(
        results: MutableList<ObservanceMatch>,
        day: DetailedCalendarDay,
        sunriseTithi: PanchangamInterval?,
        sunrise: LocalDateTime?
    ) {
        checkLunarTithiEvent(
            results, day, sunriseTithi, sunrise,
            LunarMonth.MAGHA, SHUKLA_PANCHAMI,
            ObservanceEvent.VASANTHA_PANCHAMI
        )
    }

    // Maasi Magam: Magha Nakshatra in Tamil Maasi.
    private fun checkMaasiMagam(
        results: MutableList<ObservanceMatch>,
        day: DetailedCalendarDay,
        intervals: List<PanchangamInterval>,
        sunrise: LocalDateTime?
    ) {
        checkTamilNakshatraEvent(
            results, day, intervals, sunrise,
            TamilMonth.MAASI, MAGHA_NAKSHATRA,
            ObservanceEvent.MAASI_MAGAM
        )
    }

    // Karadaiyan Nonbu: last day of Maasi, immediately before Panguni 1.
    private fun checkKaradaiyanNonbu(
        results: MutableList<ObservanceMatch>,
        day: DetailedCalendarDay,
        followingDay: DetailedCalendarDay?,
        sunriseTithi: PanchangamInterval?
    ) {
        val isKaradaiyanDay =
            day.hinduCalendar.maasam == TamilMonth.MAASI &&
                    followingDay != null &&
                    followingDay.date == day.date.plusDays(1) &&
                    followingDay.hinduCalendar.maasam == TamilMonth.PANGUNI &&
                    followingDay.hinduCalendar.tamilDay == 1

        if (!isKaradaiyanDay || sunriseTithi == null) return

        addMatch(
            results, ObservanceEvent.KARADAYAN_NONBU,
            day.date, sunriseTithi, day.date.atStartOfDay(),
            log = true,
            isDuplicate = {
                it.event == ObservanceEvent.KARADAYAN_NONBU &&
                        it.date == day.date
            }
        )
    }

    // Telugu New Year: Chaitra Shukla Prathama.
    private fun checkTeluguNewYear(
        results: MutableList<ObservanceMatch>,
        day: DetailedCalendarDay,
        tithiIntervals: List<PanchangamInterval>,
        sunrise: LocalDateTime?,
        sunset: LocalDateTime?
    ) {
        if (day.hinduCalendar.lunarMaasam != LunarMonth.CHAITRA) return

        val rise = sunrise ?: return
        val set = sunset ?: return

        val prathama = findTithiOverlapping(
            tithiIntervals,
            rise,
            set,
            setOf(SHUKLA_PRATHAMA)
        ) ?: return

        addMatch(
            results,
            ObservanceEvent.TELUGU_NEW_YEAR,
            day.date,
            prathama,
            maxOf(rise, prathama.start),
            log = true,
            isDuplicate = {
                it.event == ObservanceEvent.TELUGU_NEW_YEAR &&
                        it.date == day.date
            }
        )
    }

    // Panguni Uthiram: Uttara Phalguni in Tamil Panguni.
    private fun checkPanguniUthiram(
        results: MutableList<ObservanceMatch>,
        day: DetailedCalendarDay,
        intervals: List<PanchangamInterval>,
        sunrise: LocalDateTime?
    ) {
        checkTamilNakshatraEvent(
            results, day, intervals, sunrise,
            TamilMonth.PANGUNI, UTTARA_PHALGUNI_NAKSHATRA,
            ObservanceEvent.PANGUNI_UTHIRAM
        )
    }

    // Chitra Pournami: Pournami at sunrise in Tamil Chithirai.
    private fun checkChitraPournami(
        results: MutableList<ObservanceMatch>,
        day: DetailedCalendarDay,
        sunriseTithi: PanchangamInterval?,
        sunrise: LocalDateTime?
    ) {
        checkTamilTithiEvent(
            results, day, sunriseTithi, sunrise,
            TamilMonth.CHITHIRAI, POURNAMI,
            ObservanceEvent.CHITRA_POURNAMI
        )
    }

    // Vaikasi Visagam: Vishakha Nakshatra in Tamil Vaikasi.
    private fun checkVaigasiVisagam(
        results: MutableList<ObservanceMatch>,
        day: DetailedCalendarDay,
        intervals: List<PanchangamInterval>,
        sunrise: LocalDateTime?
    ) {
        checkTamilNakshatraEvent(
            results, day, intervals, sunrise,
            TamilMonth.VAIKASI, VISHAKHA_NAKSHATRA,
            ObservanceEvent.VAIGASI_VISAGAM
        )
    }

    // Aadi Amavasai.
    private fun checkAadiAmavasai(
        results: MutableList<ObservanceMatch>,
        day: DetailedCalendarDay,
        intervals: List<PanchangamInterval>,
        sunrise: LocalDateTime?,
        sunset: LocalDateTime?
    ) {
        checkTamilAmavasaiEvent(
            results, day, intervals, sunrise, sunset,
            TamilMonth.AADI, ObservanceEvent.AADI_AMAVASAI
        )
    }

    // Mahalaya Amavasai: Amavasya in Tamil Purattasi.
    private fun checkMahalayaAmavasai(
        results: MutableList<ObservanceMatch>,
        day: DetailedCalendarDay,
        intervals: List<PanchangamInterval>,
        sunrise: LocalDateTime?,
        sunset: LocalDateTime?
    ) {
        checkTamilAmavasaiEvent(
            results, day, intervals, sunrise, sunset,
            TamilMonth.PURATTASI, ObservanceEvent.MAHALAYA_AMAVASAI
        )
    }

    // Navarathiri begins: Ashvina Shukla Prathama.
    private fun checkNavarathiriArambam(
        results: MutableList<ObservanceMatch>,
        day: DetailedCalendarDay,
        sunriseTithi: PanchangamInterval?,
        sunrise: LocalDateTime?
    ) {
        checkLunarTithiEvent(
            results, day, sunriseTithi, sunrise,
            LunarMonth.ASHVINA, SHUKLA_PRATHAMA,
            ObservanceEvent.NAVARATHIRI_AARAMBAM
        )
    }

    // Saraswathi Poojai: Navami during the Ashvina Navarathiri period.
    private fun checkSaraswathiPoojai(
        results: MutableList<ObservanceMatch>,
        day: DetailedCalendarDay,
        sunriseTithi: PanchangamInterval?,
        sunrise: LocalDateTime?
    ) {
        if (day.hinduCalendar.lunarMaasam != LunarMonth.ASHVINA) return

        val sunset = day.observance.sunset ?: return
        val daySunrise = sunrise ?: return

        val navami = day.observance.tithiIntervals.firstOrNull { interval ->
            interval.index == SHUKLA_NAVAMI &&
                    interval.start.toLocalDate() == day.date &&
                    interval.start < sunset &&
                    interval.end > daySunrise
        } ?: return

        addMatch(
            results,
            ObservanceEvent.SARASWATHI_POOJAI,
            day.date,
            navami,
            maxOf(navami.start, daySunrise),
            log = true,
            isDuplicate = {
                it.event == ObservanceEvent.SARASWATHI_POOJAI &&
                        it.date == day.date
            }
        )
    }

    // Vijaya Dasami: Ashvina Shukla Dashami.
    private fun checkVijayaDasami(
        results: MutableList<ObservanceMatch>,
        day: DetailedCalendarDay,
        sunriseTithi: PanchangamInterval?,
        sunrise: LocalDateTime?
    ) {
        if (day.hinduCalendar.lunarMaasam != LunarMonth.ASHVINA) return

        val sunset = day.observance.sunset ?: return
        val daySunrise = sunrise ?: return

        val dashami = day.observance.tithiIntervals.firstOrNull { interval ->
            interval.index == SHUKLA_DASHAMI &&
                    interval.start.toLocalDate() == day.date &&
                    interval.start < sunset &&
                    interval.end > daySunrise
        } ?: return

        addMatch(
            results,
            ObservanceEvent.VIJAYA_DASAMI,
            day.date,
            dashami,
            maxOf(dashami.start, daySunrise),
            log = true,
            isDuplicate = {
                it.event == ObservanceEvent.VIJAYA_DASAMI &&
                        it.date == day.date
            }
        )
    }

    // Deepavali: Krishna Chaturdashi at sunrise in Tamil Aippasi.
    private fun checkDeepavali(
        results: MutableList<ObservanceMatch>,
        day: DetailedCalendarDay,
        sunriseTithi: PanchangamInterval?,
        sunrise: LocalDateTime?
    ) {
        checkTamilTithiEvent(
            results, day, sunriseTithi, sunrise,
            TamilMonth.IYPPASI, KRISHNA_CHATURDASHI,
            ObservanceEvent.DEEPAVALI
        )
    }

    // Kandha Sashti begins: Kartika Shukla Prathama.
    private fun checkKandhaSashtiArambam(
        results: MutableList<ObservanceMatch>,
        day: DetailedCalendarDay,
        sunriseTithi: PanchangamInterval?,
        sunrise: LocalDateTime?
    ) {
        checkLunarTithiEvent(
            results, day, sunriseTithi, sunrise,
            LunarMonth.KARTIKA, SHUKLA_PRATHAMA,
            ObservanceEvent.KANDHA_SASHTI_AARAMBAM
        )
    }

    // Karthigai Deepam: Krittika at sunset during Tamil Karthigai.
    private fun checkKarthigaiDeepam(
        results: MutableList<ObservanceMatch>,
        day: DetailedCalendarDay,
        intervals: List<PanchangamInterval>,
        sunset: LocalDateTime?
    ) {
        checkTamilNakshatraEvent(
            results, day, intervals, sunset,
            TamilMonth.KARTHIGAI, KRITTIKA_NAKSHATRA,
            ObservanceEvent.KARTHIGAI_DEEPAM
        )
    }

    // Vaikunda Ekadasi: Shukla Ekadasi in Tamil Margazhi.
    private fun checkVaikundaEkadasi(
        results: MutableList<ObservanceMatch>,
        day: DetailedCalendarDay,
        sunriseTithi: PanchangamInterval?,
        sunrise: LocalDateTime?
    ) {
        checkTamilTithiEvent(
            results, day, sunriseTithi, sunrise,
            TamilMonth.MARGAZHI, SHUKLA_EKADASHI,
            ObservanceEvent.VAIKUNDA_EKADASI
        )
    }

    // Aarudra Darshanam: Ardra Nakshatra in Tamil Margazhi.
    private fun checkAarudraDarshanam(
        results: MutableList<ObservanceMatch>,
        day: DetailedCalendarDay,
        intervals: List<PanchangamInterval>,
        sunrise: LocalDateTime?
    ) {
        checkTamilNakshatraEvent(
            results, day, intervals, sunrise,
            TamilMonth.MARGAZHI, AARDHRA_NAKSHATRA,
            ObservanceEvent.AARUDRA_DARSHANAM
        )
    }

    // Tyagarajar Aradhanai: Pausha Krishna Panchami.
    private fun checkTyagarajarAradhanai(
        results: MutableList<ObservanceMatch>,
        day: DetailedCalendarDay,
        sunriseTithi: PanchangamInterval?,
        sunrise: LocalDateTime?
    ) {
        if (day.hinduCalendar.lunarMaasam != LunarMonth.PAUSHA) return

        val panchami = sunriseTithi
            ?.takeIf { it.index == KRISHNA_PANCHAMI }
            ?: return

        if (panchami.start.toLocalDate() != day.date) return

        addMatch(
            results,
            ObservanceEvent.TYAGARAJAR_ARADHANAI,
            day.date,
            panchami,
            panchami.start,
            log = true,
            isDuplicate = {
                it.event == ObservanceEvent.TYAGARAJAR_ARADHANAI &&
                        it.date == day.date
            }
        )
    }
    // Pournami: Pournami must be present at sunrise.
    private fun checkPournami(
        results: MutableList<ObservanceMatch>,
        day: DetailedCalendarDay,
        sunriseTithi: PanchangamInterval?,
        sunrise: LocalDateTime?
    ) {
        if (sunriseTithi?.index != POURNAMI || sunrise == null) return
        addMatch(results, ObservanceEvent.POUNAMI, day.date, sunriseTithi, sunrise)
    }

    // Pradosham: Trayodashi must be prevailing at sunset.
    private fun checkPradosham(
        results: MutableList<ObservanceMatch>,
        day: DetailedCalendarDay,
        intervals: List<PanchangamInterval>,
        sunset: LocalDateTime?
    ) {
        if (sunset == null) return

        val pradoshaTithi = intervals.firstOrNull { interval ->
            (interval.index == SHUKLA_TRAYODASHI ||
                    interval.index == KRISHNA_TRAYODASHI) &&
                    !sunset.isBefore(interval.start) &&
                    sunset.isBefore(interval.end)
        } ?: return

        addMatch(results, ObservanceEvent.PRADOSHAM, day.date, pradoshaTithi, sunset)
    }

    // Sankatahara Chaturthi: Krishna Chaturthi must be present at moonrise.
    private fun checkSankataharaChaturthi(
        results: MutableList<ObservanceMatch>,
        day: DetailedCalendarDay,
        intervals: List<PanchangamInterval>,
        moonrise: LocalDateTime?
    ) {
        if (moonrise == null) return

        val moonriseTithi = findTithiAt(intervals, moonrise)
        if (moonriseTithi?.index != KRISHNA_CHATURTHI) return

        addMatch(
            results, ObservanceEvent.SANKATAHARA_CHATURTHI,
            day.date, moonriseTithi, moonrise
        )
    }

    // Ganesh Chaturthi: Shukla Chaturthi must overlap Madhyahna.
    private fun checkGaneshChaturthi(
        results: MutableList<ObservanceMatch>,
        day: DetailedCalendarDay,
        intervals: List<PanchangamInterval>,
        sunrise: LocalDateTime?,
        sunset: LocalDateTime?
    ) {
        if (sunrise == null || sunset == null) return
//        Log.d(
//            "checkGaneshChaturthi",
//            "GaneshChaturthi check: date=${day.date}, " +
//                    "lunarMaasam=${day.hinduCalendar.lunarMaasam}"
//        )
        if (day.hinduCalendar.lunarMaasam != LunarMonth.BHADRAPADA) return

        val madhyahna = getMadhyahnaWindow(sunrise, sunset) ?: return
        val chaturthi = findTithiOverlapping(
            intervals, madhyahna.start, madhyahna.end, setOf(SHUKLA_CHATURTHI)
        ) ?: return

        addMatch(
            results, ObservanceEvent.GANESH_CHATURTHI, day.date, chaturthi,
            maxOf(chaturthi.start, madhyahna.start),
            log = true,
            isDuplicate = {
                it.event == ObservanceEvent.GANESH_CHATURTHI && it.date == day.date
            }
        )
    }

    // Shukla Ashtami: assign it to the first day on which it overlaps daylight.
    // This avoids a duplicate when the same tithi overlaps two consecutive days.
    private fun checkAshtami(
        results: MutableList<ObservanceMatch>,
        sortedDays: List<DetailedCalendarDay>,
        index: Int,
        day: DetailedCalendarDay,
        intervals: List<PanchangamInterval>,
        sunrise: LocalDateTime?,
        sunset: LocalDateTime?
    ) {
        if (sunrise == null || sunset == null) return

        val ashtami = intervals.firstOrNull { interval ->
            interval.index == SHUKLA_ASHTAMI &&
                    interval.start.isBefore(sunset) &&
                    interval.end.isAfter(sunrise)
        } ?: return

        val overlapsPreviousDay = index > 0 &&
                sortedDays[index - 1].let { previousDay ->
                    val previousSunrise = previousDay.observance.sunrise
                    val previousSunset = previousDay.observance.sunset

                    previousSunrise != null &&
                            previousSunset != null &&
                            ashtami.start.isBefore(previousSunset) &&
                            ashtami.end.isAfter(previousSunrise)
                }

        if (overlapsPreviousDay) return

        addMatch(
            results,
            ObservanceEvent.ASHTAMI,
            day.date,
            ashtami,
            maxOf(ashtami.start, sunrise),
            log = true,
            isDuplicate = {
                it.event == ObservanceEvent.ASHTAMI && it.date == day.date
            }
        )
    }

    // Theipirai Ashtami: Krishna Ashtami at sunrise, only on its first sunrise.
    private fun checkTheipiraiAshtami(
        results: MutableList<ObservanceMatch>,
        sortedDays: List<DetailedCalendarDay>,
        index: Int,
        day: DetailedCalendarDay,
        sunriseTithi: PanchangamInterval?,
        sunrise: LocalDateTime?
    ) {
        if (sunriseTithi?.index != KRISHNA_ASHTAMI || sunrise == null) return
        if (isSameTithiAtPreviousSunrise(sortedDays, index, KRISHNA_ASHTAMI)) return

        addMatch(
            results, ObservanceEvent.THEIPIRAI_ASHTAMI,
            day.date, sunriseTithi, sunrise,
            log = true,
            isDuplicate = {
                it.event == ObservanceEvent.THEIPIRAI_ASHTAMI && it.date == day.date
            }
        )
    }

    // Sashti: Shukla Sashti at sunrise; Iyyappasi is labelled Kandha Sashti.
    private fun checkSashti(
        results: MutableList<ObservanceMatch>,
        day: DetailedCalendarDay,
        sunriseTithi: PanchangamInterval?,
        sunrise: LocalDateTime?
    ) {
        if (sunriseTithi?.index != SHUKLA_SASHTI || sunrise == null) return

        val event = if (day.hinduCalendar.maasam == TamilMonth.IYPPASI) {
            ObservanceEvent.KANDHA_SASHTI
        } else {
            ObservanceEvent.SASHTI
        }

        addMatch(
            results, event, day.date, sunriseTithi, sunrise,
            log = true,
            isDuplicate = {
                it.event == event && it.date == day.date
            }
        )
    }

    // Monthly Shivaratri, Maha Shivaratri and Gokulashtami use Nishita midpoint.
    private fun checkNishitaObservances(
        results: MutableList<ObservanceMatch>,
        day: DetailedCalendarDay,
        intervals: List<PanchangamInterval>,
        sunset: LocalDateTime?,
        nextSunrise: LocalDateTime?
    ) {
        if (sunset == null || nextSunrise == null) return

        val nishita = getNishitaWindow(sunset, nextSunrise) ?: return
        val midpointTithi = findTithiAt(intervals, nishita.midpoint) ?: return

        checkMaasaShivaratri(results, day, midpointTithi, nishita.midpoint)
        checkMahaShivaratri(results, day, midpointTithi, nishita.midpoint)
        checkGokulashtami(results, day, midpointTithi, nishita.midpoint)
    }

    // Maasa Shivaratri: Krishna Chaturdashi at Nishita midpoint.
    private fun checkMaasaShivaratri(
        results: MutableList<ObservanceMatch>,
        day: DetailedCalendarDay,
        midpointTithi: PanchangamInterval,
        nishitaMidpoint: LocalDateTime
    ) {
        if (midpointTithi.index != KRISHNA_CHATURDASHI) return

        addMatch(
            results, ObservanceEvent.MAASA_SHIVARATRI,
            day.date, midpointTithi, nishitaMidpoint,
            log = true,
            isDuplicate = {
                it.event == ObservanceEvent.MAASA_SHIVARATRI && it.date == day.date
            }
        )
    }

    // Maha Shivaratri: the Maasa Shivaratri rule restricted to Tamil Maasi.
    private fun checkMahaShivaratri(
        results: MutableList<ObservanceMatch>,
        day: DetailedCalendarDay,
        midpointTithi: PanchangamInterval,
        nishitaMidpoint: LocalDateTime
    ) {
        if (midpointTithi.index != KRISHNA_CHATURDASHI ||
            day.hinduCalendar.maasam != TamilMonth.MAASI
        ) return

        addMatch(
            results, ObservanceEvent.MAHA_SHIVARATRI,
            day.date, midpointTithi, nishitaMidpoint,
            log = true,
            isDuplicate = {
                it.event == ObservanceEvent.MAHA_SHIVARATRI && it.date == day.date
            }
        )
    }

    private fun checkHanumathJayanthi(
        results: MutableList<ObservanceMatch>,
        day: DetailedCalendarDay,
        sunriseTithi: PanchangamInterval?,
        sunrise: LocalDateTime?
    ) {
        // Hanumath Jayanthi: Margazhi Amavasya
        // The Amavasya tithi must be present at sunrise.
        if (sunriseTithi == null || sunrise == null ||
            sunriseTithi.index != 29 ||
            day.hinduCalendar.maasam != TamilMonth.MARGAZHI
        ) return

        addMatch(
            results,
            ObservanceEvent.HANUMATH_JAYANTHI,
            day.date,
            sunriseTithi,
            sunrise,
            log = true,
            isDuplicate = {
                it.event == ObservanceEvent.HANUMATH_JAYANTHI &&
                        it.date == day.date
            }
        )
    }

    // Gokulashtami: Krishna Ashtami at Nishita, restricted to Tamil Avani.
    private fun checkGokulashtami(
        results: MutableList<ObservanceMatch>,
        day: DetailedCalendarDay,
        midpointTithi: PanchangamInterval,
        nishitaMidpoint: LocalDateTime
    ) {
        if (midpointTithi.index != KRISHNA_ASHTAMI ||
            day.hinduCalendar.maasam != TamilMonth.AVANI
        ) return

        addMatch(
            results, ObservanceEvent.GOKULASHTAMI,
            day.date, midpointTithi, nishitaMidpoint,
            log = true,
            isDuplicate = {
                it.event == ObservanceEvent.GOKULASHTAMI && it.date == day.date
            }
        )
    }

    // Krithigai: Krittika Nakshatra must be present at sunset.
    private fun checkKrithigai(
        results: MutableList<ObservanceMatch>,
        day: DetailedCalendarDay,
        nakshatraIntervals: List<PanchangamInterval>,
        sunset: LocalDateTime?
    ) {
        if (sunset == null) return

        val nakshatra = findNakshatraAt(nakshatraIntervals, sunset) ?: return
        if (nakshatra.index != KRITTIKA_NAKSHATRA) return

        addMatch(
            results, ObservanceEvent.KRITHIGAI, day.date, nakshatra, sunset,
            log = true
        )
    }

    // Thai Poosam: Poosam Nakshatra must be present at sunrise during Thai.
    private fun checkThaiPoosam(
        results: MutableList<ObservanceMatch>,
        day: DetailedCalendarDay,
        nakshatraIntervals: List<PanchangamInterval>,
        sunrise: LocalDateTime?
    ) {
        if (sunrise == null ||
            day.hinduCalendar.maasam != TamilMonth.THAI
        ) return

        val nakshatra = findNakshatraAt(nakshatraIntervals, sunrise) ?: return
        if (nakshatra.index != POOSAM_NAKSHATRA) return

        addMatch(
            results,
            ObservanceEvent.THAI_POOSAM,
            day.date,
            nakshatra,
            sunrise,
            log = true
        )
    }

    // Aadi Pooram: Pooram Nakshatra must be present at sunrise during Aadi.
    private fun checkAadiPooram(
        results: MutableList<ObservanceMatch>,
        day: DetailedCalendarDay,
        nakshatraIntervals: List<PanchangamInterval>,
        sunrise: LocalDateTime?
    ) {
        if (sunrise == null ||
            day.hinduCalendar.maasam != TamilMonth.AADI
        ) return

        val nakshatra = findNakshatraAt(nakshatraIntervals, sunrise) ?: return
        if (nakshatra.index != PURVA_PHALGUNI_NAKSHATRA) return

        addMatch(
            results,
            ObservanceEvent.AADI_POORAM,
            day.date,
            nakshatra,
            sunrise,
            log = true
        )
    }

    // Avani Avittam: Avittam Nakshatra at sunrise during Avani.
    private fun checkAvaniAvittam(
        results: MutableList<ObservanceMatch>,
        day: DetailedCalendarDay,
        nakshatraIntervals: List<PanchangamInterval>,
        sunrise: LocalDateTime?
    ) {
        if (sunrise == null ||
            day.hinduCalendar.maasam != TamilMonth.AVANI
        ) return

        val nakshatra = findNakshatraAt(nakshatraIntervals, sunrise) ?: return
        if (nakshatra.index != DHANISHTA_NAKSHATRA) return

        addMatch(
            results,
            ObservanceEvent.AAVANI_AVITTAM,
            day.date,
            nakshatra,
            sunrise,
            log = true
        )
    }

    // Rama Navami: Chaitra Shukla Navami during Madhyahna.
    private fun checkRamaNavami(
        results: MutableList<ObservanceMatch>,
        day: DetailedCalendarDay,
        intervals: List<PanchangamInterval>,
        sunrise: LocalDateTime?,
        sunset: LocalDateTime?
    ) {
        if (sunrise == null || sunset == null) return

        // Rama Navami belongs to Chaitra lunar month.
        if (day.hinduCalendar.lunarMaasam != LunarMonth.CHAITRA) return

        val madhyahna = getMadhyahnaWindow(sunrise, sunset) ?: return

        val navami = findTithiOverlapping(
            intervals,
            madhyahna.start,
            madhyahna.end,
            setOf(SHUKLA_NAVAMI)
        ) ?: return

        addMatch(
            results,
            ObservanceEvent.SRI_RAMA_NAVAMI,
            day.date,
            navami,
            maxOf(navami.start, madhyahna.start),
            log = true,
            isDuplicate = {
                it.event == ObservanceEvent.SRI_RAMA_NAVAMI &&
                        it.date == day.date
            }
        )
    }

    private fun checkAkshayaTritiya(
        results: MutableList<ObservanceMatch>,
        day: DetailedCalendarDay,
        intervals: List<PanchangamInterval>,
        sunrise: LocalDateTime?,
        sunset: LocalDateTime?
    ) {
        if (sunrise == null || sunset == null) return
        if (day.hinduCalendar.lunarMaasam != LunarMonth.VAISHAKHA) return

        val madhyahna = getMadhyahnaWindow(sunrise, sunset) ?: return

        val tritiya = findTithiOverlapping(
            intervals,
            madhyahna.start,
            madhyahna.end,
            setOf(SHUKLA_TRITIYA)
        ) ?: return

        addMatch(
            results,
            ObservanceEvent.AKSHAYA_TRITIYA,
            day.date,
            tritiya,
            maxOf(tritiya.start, sunrise),
            log = true,
            isDuplicate = {
                it.event == ObservanceEvent.AKSHAYA_TRITIYA &&
                        it.date == day.date
            }
        )
    }

    // Pongal: Thai 1.
    private fun checkPongal(
        results: MutableList<ObservanceMatch>,
        day: DetailedCalendarDay,
        sunriseTithi: PanchangamInterval?,
        sunrise: LocalDateTime?
    ) {
        checkTamilDateEvent(
            results, day, sunriseTithi, sunrise,
            TamilMonth.THAI, 1, ObservanceEvent.PONGAL
        )
    }

    // Maattu Pongal: Thai 2.
    private fun checkMaattuPongal(
        results: MutableList<ObservanceMatch>,
        day: DetailedCalendarDay,
        sunriseTithi: PanchangamInterval?,
        sunrise: LocalDateTime?
    ) {
        checkTamilDateEvent(
            results, day, sunriseTithi, sunrise,
            TamilMonth.THAI, 2, ObservanceEvent.MAATTU_PONGAL
        )
    }

    // Kaanum Pongal: Thai 3.
    private fun checkKaanumPongal(
        results: MutableList<ObservanceMatch>,
        day: DetailedCalendarDay,
        sunriseTithi: PanchangamInterval?,
        sunrise: LocalDateTime?
    ) {
        checkTamilDateEvent(
            results, day, sunriseTithi, sunrise,
            TamilMonth.THAI, 3, ObservanceEvent.KAANUM_PONGAL
        )
    }

    // Bhogi: the day immediately before Thai 1; do not assume Margazhi has 30 days.
    private fun checkBhogi(
        results: MutableList<ObservanceMatch>,
        day: DetailedCalendarDay,
        followingDay: DetailedCalendarDay?,
        sunriseTithi: PanchangamInterval?
    ) {
        val isBhogi = followingDay != null &&
                followingDay.date == day.date.plusDays(1) &&
                followingDay.hinduCalendar.maasam == TamilMonth.THAI &&
                followingDay.hinduCalendar.tamilDay == 1

        if (!isBhogi || sunriseTithi == null) return

        addMatch(
            results, ObservanceEvent.BHOGI, day.date,
            sunriseTithi, day.date.atStartOfDay()
        )
    }

    // Tamil New Year: Chithirai 1.
    private fun checkTamilNewYear(
        results: MutableList<ObservanceMatch>,
        day: DetailedCalendarDay,
        sunriseTithi: PanchangamInterval?,
        sunrise: LocalDateTime?
    ) {
        checkTamilDateEvent(
            results, day, sunriseTithi, sunrise,
            TamilMonth.CHITHIRAI, 1, ObservanceEvent.TAMIL_NEW_YEAR
        )
    }

    // Aadi Perukku: Aadi 18.
    private fun checkAadiPerukku(
        results: MutableList<ObservanceMatch>,
        day: DetailedCalendarDay,
        sunriseTithi: PanchangamInterval?,
        sunrise: LocalDateTime?
    ) {
        checkTamilDateEvent(
            results, day, sunriseTithi, sunrise,
            TamilMonth.AADI, 18, ObservanceEvent.AADI_PERUKKU
        )
    }

    // Koodaravalli: Margazhi 27.
    private fun checkKoodaravalli(
        results: MutableList<ObservanceMatch>,
        day: DetailedCalendarDay,
        sunriseTithi: PanchangamInterval?,
        sunrise: LocalDateTime?
    ) {
        checkTamilDateEvent(
            results, day, sunriseTithi, sunrise,
            TamilMonth.MARGAZHI, 27, ObservanceEvent.KOODARAVALLI
        )
    }

    // Shared implementation for observances fixed to a Tamil month and day.
    private fun checkTamilDateEvent(
        results: MutableList<ObservanceMatch>,
        day: DetailedCalendarDay,
        sunriseTithi: PanchangamInterval?,
        sunrise: LocalDateTime?,
        month: TamilMonth,
        tamilDay: Int,
        event: ObservanceEvent
    ) {
        if (day.hinduCalendar.maasam != month ||
            day.hinduCalendar.tamilDay != tamilDay ||
            sunriseTithi == null ||
            sunrise == null
        ) return

        addMatch(results, event, day.date, sunriseTithi, sunrise)
    }

    // Adds the match and optionally logs/checks for duplicates in one place.
    // A custom duplicate predicate preserves the different rules used by each event.
    private fun addMatch(
        results: MutableList<ObservanceMatch>,
        event: ObservanceEvent,
        date: LocalDate,
        interval: PanchangamInterval,
        matchedAt: LocalDateTime,
        log: Boolean = false,
        isDuplicate: ((ObservanceMatch) -> Boolean)? = null
    ) {
        if (log && ENABLE_CANDIDATE_LOGGING) {
            logCandidate(event.name, date, interval, matchedAt)
        }

        if (isDuplicate?.let { predicate -> results.any(predicate) } == true) return

        results.add(
            ObservanceMatch(
                event = event,
                date = date,
                matchedAt = matchedAt,
                tithiIndex = interval.index
            )
        )
    }

    private fun isSameTithiAtPreviousSunrise(
        sortedDays: List<DetailedCalendarDay>,
        index: Int,
        tithiIndex: Int
    ): Boolean {
        if (index <= 0) return false

        val previousDay = sortedDays[index - 1]
        val previousSunrise = previousDay.observance.sunrise ?: return false

        val previousTithi = findTithiAt(
            previousDay.observance.tithiIntervals,
            previousSunrise
        )

        return previousTithi?.index == tithiIndex
    }

    private data class TimeWindow(
        val start: LocalDateTime,
        val end: LocalDateTime
    )

    private data class NishitaWindow(
        val start: LocalDateTime,
        val end: LocalDateTime,
        val midpoint: LocalDateTime
    )

    private fun getNishitaWindow(
        sunset: LocalDateTime,
        nextSunrise: LocalDateTime
    ): NishitaWindow? {
        val nightDuration = Duration.between(sunset, nextSunrise)
        if (nightDuration.isZero || nightDuration.isNegative) return null

        // Nishita is the 8th of 15 equal portions of the night.
        val start = sunset.plus(nightDuration.multipliedBy(7).dividedBy(15))
        val end = sunset.plus(nightDuration.multipliedBy(8).dividedBy(15))

        return NishitaWindow(
            start = start,
            end = end,
            midpoint = start.plus(Duration.between(start, end).dividedBy(2))
        )
    }

    private fun getAparahnaWindow(
        sunrise: LocalDateTime,
        sunset: LocalDateTime
    ): TimeWindow? = getDayPartWindow(sunrise, sunset, 3, 4)

    private fun getMadhyahnaWindow(
        sunrise: LocalDateTime,
        sunset: LocalDateTime
    ): TimeWindow? = getDayPartWindow(sunrise, sunset, 2, 3)

    private fun getDayPartWindow(
        sunrise: LocalDateTime,
        sunset: LocalDateTime,
        startFifth: Long,
        endFifth: Long
    ): TimeWindow? {
        val daylight = Duration.between(sunrise, sunset)
        if (daylight.isZero || daylight.isNegative) return null

        val oneFifth = daylight.dividedBy(5)
        return TimeWindow(
            start = sunrise.plus(oneFifth.multipliedBy(startFifth)),
            end = sunrise.plus(oneFifth.multipliedBy(endFifth))
        )
    }

    private fun findAmavasyaInAparahna(
        intervals: List<PanchangamInterval>,
        sunrise: LocalDateTime,
        sunset: LocalDateTime
    ): Pair<PanchangamInterval, LocalDateTime>? {
        val aparahna = getAparahnaWindow(sunrise, sunset) ?: return null
        val amavasya = intervals.firstOrNull {
            it.index == AMAVASYA && it.start < aparahna.end && it.end > aparahna.start
        } ?: return null

        return amavasya to maxOf(amavasya.start, aparahna.start)
    }

    private fun findTithiAt(
        intervals: List<PanchangamInterval>,
        time: LocalDateTime
    ): PanchangamInterval? = intervals.firstOrNull {
        !time.isBefore(it.start) && time.isBefore(it.end)
    }

    private fun findNakshatraAt(
        intervals: List<PanchangamInterval>,
        time: LocalDateTime
    ): PanchangamInterval? = intervals.firstOrNull {
        !time.isBefore(it.start) && time.isBefore(it.end)
    }

    private fun findTithiOverlapping(
        intervals: List<PanchangamInterval>,
        start: LocalDateTime,
        end: LocalDateTime,
        allowedIndices: Set<Int>
    ): PanchangamInterval? = intervals.firstOrNull {
        it.index in allowedIndices && it.start < end && it.end > start
    }

    private fun logCandidate(
        event: String,
        date: LocalDate,
        interval: PanchangamInterval,
        referenceTime: LocalDateTime
    ) {
        Log.d(
            "OBS_CANDIDATE",
            "$date | $event | Tithi/Nakshatra=${interval.index} | " +
                    "Start=${interval.start} | End=${interval.end} | Reference=$referenceTime"
        )
    }

    private fun addSmartaEkadashiMatches(
        days: List<DetailedCalendarDay>,
        results: MutableList<ObservanceMatch>
    ) {
        val allIntervals = days
            .flatMap { it.observance.tithiIntervals }
            .distinctBy { it.index to it.start }
            .sortedBy { it.start }

        val sortedSunrises = days
            .mapNotNull { day -> day.observance.sunrise?.let { day.date to it } }
            .sortedBy { it.second }

        val ekadashiIntervals = allIntervals.filter {
            it.index == SHUKLA_EKADASHI || it.index == KRISHNA_EKADASHI
        }

        for (ekadashi in ekadashiIntervals) {
            val ekadashiSunrises = sortedSunrises.filter { (_, sunrise) ->
                !sunrise.isBefore(ekadashi.start) && sunrise.isBefore(ekadashi.end)
            }

            // Kshaya Ekadashi: no sunrise occurs during the Ekadashi interval.
            if (ekadashiSunrises.isEmpty()) {
                val startDate = ekadashi.start.toLocalDate()
                if (days.any { it.date == startDate }) {
                    addMatch(
                        results, ObservanceEvent.EKADASI, startDate,
                        ekadashi, ekadashi.start
                    )
                }
                continue
            }

            // Vriddhi Ekadashi: observe on the first of the two sunrise dates.
            if (ekadashiSunrises.size >= 2) {
                val (fastingDate, fastingSunrise) = ekadashiSunrises.first()
                addMatch(
                    results, ObservanceEvent.EKADASI, fastingDate,
                    ekadashi, fastingSunrise
                )
                continue
            }

            // One sunrise: normal Ekadashi or Trisparsha case.
            val (normalDate, normalSunrise) = ekadashiSunrises.first()
            val nextSunriseEntry = sortedSunrises.firstOrNull {
                it.second.isAfter(ekadashi.end)
            }

            var fastingDate = normalDate
            var fastingSunrise = normalSunrise

            if (nextSunriseEntry != null) {
                val nextSunrise = nextSunriseEntry.second
                val dwadashiIndex = if (ekadashi.index == SHUKLA_EKADASHI) {
                    SHUKLA_DWADASHI
                } else {
                    KRISHNA_DWADASHI
                }
                val trayodashiIndex = if (ekadashi.index == SHUKLA_EKADASHI) {
                    SHUKLA_TRAYODASHI
                } else {
                    KRISHNA_TRAYODASHI
                }

                val nextSunriseTithi = findTithiAt(allIntervals, nextSunrise)
                val dwadashiInterval = allIntervals.firstOrNull {
                    it.index == dwadashiIndex &&
                            it.start >= ekadashi.end &&
                            it.end > ekadashi.end &&
                            it.start < nextSunrise
                }

                val isTrisparsha = nextSunriseTithi?.index == trayodashiIndex &&
                        dwadashiInterval != null &&
                        !dwadashiInterval.end.isAfter(nextSunrise)

                if (isTrisparsha) {
                    // Trisparsha: move the Smartha fast to the preceding Dashami sunrise.
                    sortedSunrises.lastOrNull { it.second.isBefore(ekadashi.start) }?.let {
                        fastingDate = it.first
                        fastingSunrise = it.second
                    }
                }
            }

            addMatch(
                results, ObservanceEvent.EKADASI, fastingDate,
                ekadashi, fastingSunrise
            )
        }
    }
}
