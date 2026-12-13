package com.sd.nithyadharma.model

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sd.nithyadharma.NithyaDharmaApp
import com.sd.nithyadharma.cards.CardModel
import com.sd.nithyadharma.dao.CardRepository
import com.sd.nithyadharma.model.HinduCalendarAttr.HinduCalendar
import com.sd.nithyadharma.model.HinduCalendarAttr.Rasi
import com.sd.nithyadharma.util.AlarmSlotNotificationHelpers
import com.sd.nithyadharma.util.Constants
import com.sd.nithyadharma.util.FirebaseAppAnalytics
import com.sd.nithyadharma.util.ObservanceRepository
import com.sd.nithyadharma.util.PanchangamCalculator
import com.sd.nithyadharma.util.PreferencesManager
import com.sd.nithyadharma.util.SlotManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.coroutines.cancellation.CancellationException

class MainViewModel(
    private val preferencesManager: PreferencesManager,
    private val observanceRepository: ObservanceRepository
) : ViewModel() {

    companion object {
        private const val TAG = "MainViewModel"
    }

    // todo works when someone clicks the logo - remove later

    // todo works when someone clicks the title - remove later
    suspend fun testingDummyTitle() {
        Log.d(TAG, "testing testingDummyRatingCardMaker")
        try {
            AlarmSlotNotificationHelpers.addGreetingCard(preferencesManager)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Error creating dummy greeting card", e)
        }
    }

    // todo works when someone clicks the motto - remove later
    suspend fun testingDummyMotto() {
        Log.d(TAG, "testing ss testingDummyRasiPalanCardMaker, user points = " + preferencesManager.getUserPoints().first())
    }

    suspend fun getUserPoints(): Int {
        return preferencesManager.getUserPoints().first()
    }

    // ----------------------------------
    // section 1 - customer info related
    // ----------------------------------

    val customerInfo: StateFlow<CustomerInfo?> = preferencesManager.getCustomerInfo()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = null
        )

    fun updateCustomerNameRasiLanguage(
        newName: String,
        newRasi: Rasi,
        language: NDLanguage
    ) {
        viewModelScope.launch {
            try {
                val currentInfo = customerInfo.value ?: CustomerInfo.EMPTY
                val updatedInfo = currentInfo.copy(
                    name = newName,
                    rasi = newRasi
                )
                preferencesManager.saveCustomerInfo(updatedInfo)
                preferencesManager.saveSelectedLanguage(language)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error updating customer info/language", e)
            }
        }

        val fbMsgString = "user $newName with rasi ${newRasi.toString().lowercase()} & lang ${language.toString().lowercase()} signed"

        try {
            FirebaseAppAnalytics.logCardLiked(
                "sign_in",
                fbMsgString
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error logging sign_in analytics event", e)
        }
    }

    fun saveCustomerInfo(info: CustomerInfo) {
        viewModelScope.launch {
            try {
                preferencesManager.saveCustomerInfo(info)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error saving customer info", e)
            }
        }
    }

    suspend fun getCustomerInfo(): CustomerInfo? {
        return try {
            preferencesManager.getCustomerInfo().firstOrNull()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Error fetching customer info", e)
            null
        }
    }

    // -------------------------------------------------------------------------------
    // section 2 - Daily Calendar: selected-date state , previously panchangam related
    // -------------------------------------------------------------------------------


    // -------------------------------------------------------------------------------
    // section 2 - Daily Calendar
    // -------------------------------------------------------------------------------

    private val _dailyCalendarDate =
        MutableStateFlow(LocalDate.now(Constants.userLocation.zoneId))

    val dailyCalendarDate = _dailyCalendarDate.asStateFlow()

    private val _dailyCalendar =
        MutableStateFlow<HinduCalendar?>(null)

    val dailyCalendar = _dailyCalendar.asStateFlow()

    private val _dailyCalendarLoading = MutableStateFlow(true)

    val dailyCalendarLoading = _dailyCalendarLoading.asStateFlow()

    // Remember the last actual date checked when the app resumes.
    private var lastKnownToday =
        LocalDate.now(Constants.userLocation.zoneId)

    // Date limits move along with the actual current date.
    val canMoveDailyCalendarBackward: Boolean
        get() = _dailyCalendarDate.value.isAfter(
            LocalDate.now(Constants.userLocation.zoneId)
                .minusDays(Constants.DETAIL_CALENDAR_PRIOR_DAYS.toLong())
        )

    val canMoveDailyCalendarForward: Boolean
        get() = _dailyCalendarDate.value.isBefore(
            LocalDate.now(Constants.userLocation.zoneId)
                .plusDays(Constants.DETAIL_CALENDAR_CALC_DAYS.toLong())
        )

    private var dailyCalendarJob: Job? = null

    init {
        calculateDailyCalendar(_dailyCalendarDate.value)

        // Observe changes made by the expiry alarm through Preferences.
        observeTodayHinduCalendar()
    }

    // Called when the app returns to the foreground.
    // Only move to today if the actual date has changed.
    fun onAppResumed() {
        val today = LocalDate.now(Constants.userLocation.zoneId)

        if (today != lastKnownToday) {
            lastKnownToday = today
            calculateDailyCalendar(today)
        }
    }

    // Observe today's persisted calendar.
    // The expiry receiver updates Preferences, which emits the new value.
    private fun observeTodayHinduCalendar() {
        viewModelScope.launch {
            preferencesManager.getHinduCalendar().collect { calendar ->

                val zoneId = Constants.userLocation.zoneId
                val today = LocalDate.now(zoneId)

                // Do not replace a past/future date being viewed.
                if (_dailyCalendarDate.value != today) return@collect

                val validCalendar = calendar?.takeIf {
                    it.calcDttm.toLocalDate() == today &&
                            LocalDateTime.now(zoneId).isBefore(it.expiryDttm)
                } ?: return@collect

                _dailyCalendar.value = validCalendar
            }
        }
    }

    fun moveDailyCalendarDate(days: Long) {
        val today = LocalDate.now(Constants.userLocation.zoneId)

        val minDate = today.minusDays(
            Constants.DETAIL_CALENDAR_PRIOR_DAYS.toLong()
        )
        val maxDate = today.plusDays(
            Constants.DETAIL_CALENDAR_CALC_DAYS.toLong()
        )

        val newDate = _dailyCalendarDate.value.plusDays(days)

        if (newDate.isBefore(minDate) || newDate.isAfter(maxDate)) return

        calculateDailyCalendar(newDate)
    }

    private fun calculateDailyCalendar(date: LocalDate) {
        _dailyCalendarDate.value = date
        _dailyCalendar.value = null
        _dailyCalendarLoading.value = true

        dailyCalendarJob?.cancel()

        dailyCalendarJob = viewModelScope.launch {
            try {
                NithyaDharmaApp.awaitEphemerisReady()

                val zoneId = Constants.userLocation.zoneId
                val now = LocalDateTime.now(zoneId)
                val today = now.toLocalDate()

                val result = withContext(Dispatchers.Default) {
                    if (date == today) {

                        val cached =
                            preferencesManager.getHinduCalendar().first()

                        val validCache = cached?.takeIf {
                            it.calcDttm.toLocalDate() == today &&
                                    now.isBefore(it.expiryDttm)
                        }

                        if (validCache != null) {
                            validCache
                        } else {
                            val fresh =
                                PanchangamCalculator.calculateHinduCalendarDetails(now)

                            preferencesManager.setHinduCalendar(fresh)
                            fresh
                        }

                    } else {
                        PanchangamCalculator.calculateDetailedCalendarDay(date)
                            ?.hinduCalendar
                    }
                }

                Log.d(
                    "---DailyCalendar",
                    "Loaded date=$date, result=$result"
                )

                if (_dailyCalendarDate.value == date) {
                    _dailyCalendar.value = result
                    _dailyCalendarLoading.value = false
                }

            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (_dailyCalendarDate.value == date) {
                    Log.e(
                        "DailyCalendar",
                        "Failed to calculate calendar for $date",
                        e
                    )
                    _dailyCalendar.value = null
                    _dailyCalendarLoading.value = false
                }
            }
        }
    }

    // ---------------------------------------
    // section 4 - slot configuration related
    // ---------------------------------------

    val currentSlot: StateFlow<TimeSlotConfig> = SlotManager.currentSlot

    // ----------------------------------
    // section 5 - language related
    // ----------------------------------

    val currentLang: StateFlow<NDLanguage> = preferencesManager.getSelectedLanguage()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = Constants.DEFAULT_APP_LANGUAGE
        )

    fun setLanguage(language: NDLanguage) {
        viewModelScope.launch {
            try {
                preferencesManager.saveSelectedLanguage(language)
                // lets log user language selection
                FirebaseAppAnalytics.logCardLiked(
                    "floating_menu",
                    "language changed to $language"
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error saving selected language", e)
            }
        }
    }

    // -------------------------------------------------------
    // section 6 - cards related (Delegated to CardRepository)
    // -------------------------------------------------------

    init {
        viewModelScope.launch {
            try {
                CardRepository.loadSavedCards(preferencesManager)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error loading saved cards on init", e)
            }
        }
    }

    val activeCards: StateFlow<List<CardModel>> = CardRepository.activeCards

    fun purgeExpiredCards() {
        viewModelScope.launch {
            try {
                CardRepository.purgeExpiredCards(preferencesManager)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error purging expired cards", e)
            }
        }
    }

    fun saveAndAddCard(newCard: CardModel) {
        viewModelScope.launch {
            try {
                CardRepository.saveAndAddCard(preferencesManager, newCard)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error saving and adding card", e)
            }
        }
    }

    fun dismissAndRemoveCard(cardId: String) {
        viewModelScope.launch {
            try {
                CardRepository.dismissAndRemoveCard(preferencesManager, cardId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error dismissing and removing card $cardId", e)
            }
        }
    }

    fun togglePinCard(cardId: String) {
        try {
            CardRepository.togglePinCard(cardId)
        } catch (e: Exception) {
            Log.e(TAG, "Error toggling pin for card $cardId", e)
        }
    }

    // ----------------------------------
    // section 7 - counter related
    // ----------------------------------

    val counterValue: StateFlow<Int> = preferencesManager.getCounterValue()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val alertInterval: StateFlow<Int> = preferencesManager.getAlertInterval()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 18)

    val finalCount: StateFlow<Int> = preferencesManager.getFinalCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 36)

    fun updateCounter(newCount: Int) {
        viewModelScope.launch {
            try {
                preferencesManager.saveCounterValue(newCount)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error updating counter", e)
            }
        }
    }

    fun updateCounterSettings(interval: Int, target: Int) {
        viewModelScope.launch {
            try {
                preferencesManager.saveAlertInterval(interval)
                preferencesManager.saveFinalCount(target)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error updating counter settings", e)
            }
        }
    }
}
