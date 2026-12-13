
package com.sd.nithyadharma.util

import android.util.Log
import com.sd.nithyadharma.model.HinduCalendarAttr.ObservanceEvent
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class ObservanceRepository(
    private val preferencesManager: PreferencesManager
) {

    private val mutex = Mutex()

    private data class DateRange(
        val start: LocalDate,
        val end: LocalDate
    )

    // ---------------------------------------------------------
    // READ ONLY: Fetch observances for a single date
    // ---------------------------------------------------------

    suspend fun getObservances(
        date: LocalDate
    ): List<ObservanceEvent> {

        return try {
            val storedCache = preferencesManager.getObservanceCache()

            val eventNames = storedCache[date.toString()]
                ?: return emptyList()

            eventNames.mapNotNull { name ->
                try {
                    ObservanceEvent.valueOf(name)
                } catch (e: IllegalArgumentException) {
                    Log.w(
                        "OBSERVANCE_CACHE",
                        "Invalid observance '$name' for $date"
                    )
                    null
                }
            }

        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(
                "OBSERVANCE_CACHE",
                "Failed to fetch observances for $date",
                e
            )
            emptyList()
        }
    }

    // ---------------------------------------------------------
    // CALCULATE: Fill missing dates in the rolling window
    // ---------------------------------------------------------

    suspend fun calculateMissingObservances() = mutex.withLock {

        val today = LocalDate.now(Constants.userLocation.zoneId)

        val windowStart = today.minusDays(
            Constants.DETAIL_CALENDAR_PRIOR_DAYS.toLong()
        )

        val windowEnd = today.plusDays(
            (Constants.OBSERVANCE_CALC_DAYS - 1).toLong()
        )

        val windowDates = (0 until
                Constants.OBSERVANCE_CALC_DAYS +
                Constants.DETAIL_CALENDAR_PRIOR_DAYS
                ).map {
                windowStart.plusDays(it.toLong())
            }

        Log.d(
            "OBSERVANCE_CACHE",
            "Checking window: $windowStart to $windowEnd"
        )

        // Read existing cache.
        val storedCache = preferencesManager.getObservanceCache()

        val cache = mutableMapOf<LocalDate, List<ObservanceEvent>>()
        var cacheChanged = false

        storedCache.forEach { (dateString, eventNames) ->

            val date = runCatching {
                LocalDate.parse(dateString)
            }.getOrNull()

            if (date == null) {
                cacheChanged = true
                return@forEach
            }

            val events = eventNames.mapNotNull { name ->
                runCatching {
                    ObservanceEvent.valueOf(name)
                }.getOrNull()
            }

            if (events.size != eventNames.size) {
                cacheChanged = true
            }

            cache[date] = events
        }

        // Identify missing dates in the required window.
        val missingDates = windowDates.filterNot {
            cache.containsKey(it)
        }

        Log.d(
            "OBSERVANCE_CACHE",
            "Missing dates: ${missingDates.size}"
        )

        if (missingDates.isNotEmpty()) {

            // Include neighbouring dates for cross-day rules.
            val expandedRanges = missingDates.map {
                DateRange(
                    start = it.minusDays(1),
                    end = it.plusDays(2)
                )
            }

            val mergedRanges = mergeRanges(expandedRanges)

            for (range in mergedRanges) {

                val days = mutableListOf<
                        com.sd.nithyadharma.model.HinduCalendarAttr.DetailedCalendarDay
                        >()

                var date = range.start

                while (!date.isAfter(range.end)) {

                    val day =
                        PanchangamCalculator.calculateDetailedCalendarDay(date)
                            ?: throw IllegalStateException(
                                "Failed to calculate observance astronomy for $date"
                            )

                    days.add(day)
                    date = date.plusDays(1)
                }

                // Apply existing observance matching rules.
                val matches = ObservanceMatcher.findObservances(days)

                // Cache only the missing target dates covered by this range.
                val datesToCache = missingDates.filter { missingDate ->
                    !missingDate.isBefore(range.start.plusDays(1)) &&
                            !missingDate.isAfter(range.end.minusDays(2))
                }

                val matchesByDate = matches
                    .filter { it.date in datesToCache }
                    .groupBy { it.date }

                datesToCache.forEach { targetDate ->

                    val events = matchesByDate[targetDate]
                        .orEmpty()
                        .sortedBy { it.matchedAt }
                        .map { it.event }
                        .distinct()

                    // Cache empty lists as well.
                    cache[targetDate] = events
                    cacheChanged = true
                }
            }
        }

        // Retain only the current rolling window.
        val persistentCache = cache.filterKeys {
            !it.isBefore(windowStart) &&
                    !it.isAfter(windowEnd)
        }

        if (persistentCache.size != cache.size) {
            cacheChanged = true
        }

        // Persist only when something changed.
        if (cacheChanged) {

            val serializableCache = persistentCache
                .toSortedMap()
                .mapKeys { it.key.toString() }
                .mapValues { (_, events) ->
                    events.map { it.name }
                }

            preferencesManager.saveObservanceCache(serializableCache)

            Log.d(
                "OBSERVANCE_CACHE",
                "Cache saved: ${serializableCache.size} dates"
            )

        } else {
            Log.d(
                "OBSERVANCE_CACHE",
                "Cache already complete. No calculation needed."
            )
        }
    }


    // ---------------------------------------------------------
    // Merge overlapping calculation ranges
    // ---------------------------------------------------------

    private fun mergeRanges(
        ranges: List<DateRange>
    ): List<DateRange> {

        if (ranges.isEmpty()) return emptyList()

        val sorted = ranges.sortedBy { it.start }
        val merged = mutableListOf<DateRange>()

        var current = sorted.first()

        for (next in sorted.drop(1)) {

            if (!next.start.isAfter(current.end.plusDays(1))) {

                current = DateRange(
                    start = current.start,
                    end = maxOf(current.end, next.end)
                )

            } else {
                merged.add(current)
                current = next
            }
        }

        merged.add(current)

        return merged
    }

    suspend fun getCachedObservances(
        startDate: LocalDate,
        numberOfDays: Int
    ): Map<LocalDate, List<ObservanceEvent>> {

        val storedCache = preferencesManager.getObservanceCache()

        return (0 until numberOfDays).mapNotNull { offset ->

            val date = startDate.plusDays(offset.toLong())
            val eventNames = storedCache[date.toString()] ?: return@mapNotNull null

            val events = eventNames.mapNotNull { name ->
                runCatching {
                    ObservanceEvent.valueOf(name)
                }.getOrNull()
            }

            date to events
        }.toMap()
    }

}
