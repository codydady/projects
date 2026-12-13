package com.sd.nithyadharma.util

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonDeserializer
import kotlinx.coroutines.flow.firstOrNull
import com.google.gson.JsonPrimitive
import com.google.gson.JsonSerializer
import com.sd.nithyadharma.model.BreathingTimings
import com.sd.nithyadharma.model.CustomerInfo
import com.sd.nithyadharma.model.HinduCalendarAttr
import com.sd.nithyadharma.model.HinduCalendarAttr.Rasi
import com.sd.nithyadharma.model.NDLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.coroutines.cancellation.CancellationException

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "user_preferences")

class PreferencesManager(context: Context) {

    private val appContext = context.applicationContext ?: context
    private val dataStore = appContext.dataStore

    companion object {
        private const val TAG = "PreferencesManager"
    }

    // --- Saved Cards Keys ---
    private val SAVED_CARDS_MAP_KEY = stringPreferencesKey("saved_cards_map")

    private val gson: Gson = GsonBuilder()
        .registerTypeAdapter(LocalDateTime::class.java, JsonSerializer<LocalDateTime> { src, _, _ ->
            if (src == null) null else JsonPrimitive(src.toString())
        })
        .registerTypeAdapter(LocalDateTime::class.java, JsonDeserializer { json, _, _ ->
            if (json == null || json.isJsonNull || !json.isJsonPrimitive) {
                null
            } else {
                val raw = json.asString
                if (raw.isEmpty()) null
                else runCatching { LocalDateTime.parse(raw) }.getOrNull()
            }
        })
        .registerTypeAdapter(LocalTime::class.java, JsonSerializer<LocalTime> { src, _, _ ->
            if (src == null) null else JsonPrimitive(src.toString())
        })
        .registerTypeAdapter(LocalTime::class.java, JsonDeserializer { json, _, _ ->
            if (json == null || json.isJsonNull || !json.isJsonPrimitive) {
                null
            } else {
                val raw = json.asString
                if (raw.isEmpty()) null
                else runCatching { LocalTime.parse(raw) }.getOrNull()
            }
        })
        .create()

    private fun safePreferencesFlow(): Flow<Preferences> {
        return dataStore.data.catch { e ->
            if (e is CancellationException) throw e
            if (e is IOException) {
                Log.e(TAG, "Error reading DataStore preferences", e)
                emit(emptyPreferences())
            } else {
                throw e
            }
        }
    }

    /**
     * Saves or updates a card in the map stored in DataStore.
     * Stored as a JSON Map of String (cardId) -> String (jsonPayload).
     */
    suspend fun saveCardMetadata(cardId: String, jsonPayload: String) {
        try {
            dataStore.edit { preferences ->
                val currentMapJson = preferences[SAVED_CARDS_MAP_KEY] ?: "{}"
                val currentMap: MutableMap<String, String> = parseCardsMap(currentMapJson).toMutableMap()
                currentMap[cardId] = jsonPayload
                val mapToSave: Map<String, String> = currentMap
                preferences[SAVED_CARDS_MAP_KEY] = Json.encodeToString(mapToSave)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save card metadata for $cardId", e)
        }
    }

    suspend fun getCardMetadata(cardId: String): String? {
        return try {
            val preferences = safePreferencesFlow().first()
            val currentMapJson = preferences[SAVED_CARDS_MAP_KEY] ?: "{}"
            parseCardsMap(currentMapJson)[cardId]
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to get card metadata for $cardId", e)
            null
        }
    }

    suspend fun getAllCardMetadataMap(): Map<String, String> {
        return try {
            val preferences = safePreferencesFlow().first()
            val currentMapJson = preferences[SAVED_CARDS_MAP_KEY] ?: "{}"
            parseCardsMap(currentMapJson)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to get all card metadata", e)
            emptyMap()
        }
    }

    suspend fun removeCardMetadata(cardId: String) {
        Log.i(TAG, "entered removeCardMetadata cardid - $cardId")
        try {
            dataStore.edit { preferences ->
                val currentMapJson = preferences[SAVED_CARDS_MAP_KEY] ?: "{}"
                val currentMap: MutableMap<String, String> = parseCardsMap(currentMapJson).toMutableMap()
                if (currentMap.remove(cardId) != null) {
                    val mapToSave: Map<String, String> = currentMap
                    preferences[SAVED_CARDS_MAP_KEY] = Json.encodeToString(mapToSave)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to remove card metadata for $cardId", e)
        }
    }

    fun getAllCardsMetadata(): Flow<List<String>> {
        return safePreferencesFlow().map { preferences ->
            val currentMapJson = preferences[SAVED_CARDS_MAP_KEY] ?: "{}"
            val currentMap = parseCardsMap(currentMapJson)
            currentMap.values.toList()
        }
    }

    suspend fun clearAllCards() {
        try {
            dataStore.edit { preferences ->
                preferences[SAVED_CARDS_MAP_KEY] = "{}"
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to clear all cards", e)
        }
    }

    private fun parseCardsMap(rawJson: String): Map<String, String> {
        return try {
            val decoded: Map<String, String> = Json.decodeFromString(rawJson)
            decoded
        } catch (e: Exception) {
            Log.e(TAG, "Failed to parse cards map", e)
            emptyMap()
        }
    }

    // --- Existing Keys ---
    private val FIREBASE_EMAIL_ID = stringPreferencesKey("firebase_auth_email")

    private val EARLY_REMINDER_KEY = intPreferencesKey("early_reminder")
    private val ALERT_INTERVAL_KEY = intPreferencesKey("alert_interval")
    private val FINAL_COUNT_KEY = intPreferencesKey("final_count")
    private val HIDE_VISITED_TEMPLE = booleanPreferencesKey("hide_visited_temples")
    private val SHOW_ONLY_MARKED_TEMPLE = booleanPreferencesKey("show_only_marked_temples")

    private val SELECTED_LANGUAGE = stringPreferencesKey("selected_language")
    private val COUNTER_KEY = intPreferencesKey("counter_value")
    private val DELETED_TEMPLE_IDS_KEY = stringPreferencesKey("to_be_deleted_temple_ids")

    private val CUSTOMER_NAME = stringPreferencesKey("customer_name")
    private val CUSTOMER_EMAIL = stringPreferencesKey("customer_email")
    private val CUSTOMER_PHONE = stringPreferencesKey("customer_phone")
    private val CUSTOMER_ADDRESS1 = stringPreferencesKey("customer_address1")
    private val CUSTOMER_ADDRESS2 = stringPreferencesKey("customer_address2")
    private val CUSTOMER_CITY = stringPreferencesKey("customer_city")
    private val CUSTOMER_STATE = stringPreferencesKey("customer_state")
    private val CUSTOMER_PINCODE = stringPreferencesKey("customer_pincode")
    private val CUSTOMER_DTOB_KEY = stringPreferencesKey("customer_dttm_birth")
    private val CUSTOMER_LAT_KEY = stringPreferencesKey("customer_birth_lat")
    private val CUSTOMER_LON_KEY = stringPreferencesKey("customer_birth_lon")
    private val CUSTOMER_RASI_KEY = stringPreferencesKey("customer_rasi")

    private val INHALE_KEY = floatPreferencesKey("inhale_time")
    private val HOLD_KEY = floatPreferencesKey("hold_time")
    private val EXHALE_KEY = floatPreferencesKey("exhale_time")
    private val PAUSE_KEY = floatPreferencesKey("pause_time")

    private val TODAYS_CALENDAR = stringPreferencesKey("todays_calendar")
    private val OBSERVANCE_CACHE_KEY = stringPreferencesKey("observance_cache")

    private val USER_POINTS = stringPreferencesKey("customer_points")

    suspend fun setUserPoints(points: Int) {
        val safePoints = points.coerceAtLeast(0)
        dataStore.edit { prefs ->
            prefs[USER_POINTS] = safePoints.toString()
        }
    }

    fun getUserPoints(): Flow<Int> {
        return dataStore.data
            .catch { e ->
                if (e is IOException) emit(emptyPreferences()) else throw e
            }
            .map { prefs ->
                prefs[USER_POINTS]?.trim()?.toIntOrNull() ?: 0
            }
    }

    suspend fun getUserPointsFirst(): Int {
        return getUserPoints().firstOrNull() ?: 0
    }

    suspend fun incrementUserPoints(delta: Int): Int {
        if (delta == 0) return getUserPointsFirst()
        var updated = 0
        dataStore.edit { prefs ->
            val current = prefs[USER_POINTS]?.trim()?.toIntOrNull() ?: 0
            updated = (current + delta).coerceAtLeast(0)
            prefs[USER_POINTS] = updated.toString()
        }
        return updated
    }


    suspend fun getObservanceCache(): Map<String, List<String>> {
        return try {
            val preferences = safePreferencesFlow().first()
            val json = preferences[OBSERVANCE_CACHE_KEY] ?: "{}"
            val decoded: Map<String, List<String>> = Json.decodeFromString(json)
            decoded
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to read observance cache", e)
            emptyMap()
        }
    }

    suspend fun saveObservanceCache(cache: Map<String, List<String>>) {
        try {
            val json: String = Json.encodeToString(cache)
            dataStore.edit { preferences ->
                preferences[OBSERVANCE_CACHE_KEY] = json
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save observance cache", e)
            throw e
        }
    }

    fun getHinduCalendar(): Flow<HinduCalendarAttr.HinduCalendar?> {
        return safePreferencesFlow().map { preferences ->
            val json = preferences[TODAYS_CALENDAR] ?: return@map null
            try {
                gson.fromJson(json, HinduCalendarAttr.HinduCalendar::class.java)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to parse HinduCalendar for today", e)
                null
            }
        }
    }

    private val dataStoreMutex = Mutex()

    suspend fun setHinduCalendar(
        hinduCalendar: HinduCalendarAttr.HinduCalendar
    ) {
        dataStoreMutex.withLock {
            try {
                val jsonString = gson.toJson(hinduCalendar)

                dataStore.edit { preferences ->
                    preferences[TODAYS_CALENDAR] = jsonString
                }

                Log.d(
                    TAG,
                    "Saved today's calendar: date=${hinduCalendar.calcDttm.toLocalDate()}, " +
                            "expiry=${hinduCalendar.expiryDttm}"
                )

            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to save HinduCalendar for today", e)
                throw e
            }
        }
    }

    suspend fun saveBreathingTimings(inhale: Float, hold: Float, exhale: Float, pause: Float) {
        try {
            dataStore.edit { preferences ->
                preferences[INHALE_KEY] = inhale
                preferences[HOLD_KEY] = hold
                preferences[EXHALE_KEY] = exhale
                preferences[PAUSE_KEY] = pause
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save breathing timings", e)
        }
    }

    fun getInhaleTime(): Flow<Float> = safePreferencesFlow().map { preferences ->
        preferences[INHALE_KEY] ?: 6f
    }

    fun getHoldTime(): Flow<Float> = safePreferencesFlow().map { preferences ->
        preferences[HOLD_KEY] ?: 10.5f
    }

    fun getExhaleTime(): Flow<Float> = safePreferencesFlow().map { preferences ->
        preferences[EXHALE_KEY] ?: 12f
    }

    fun getPauseTime(): Flow<Float> = safePreferencesFlow().map { preferences ->
        preferences[PAUSE_KEY] ?: 0.01f
    }

    fun getBreathingTimings(): Flow<BreathingTimings> = safePreferencesFlow().map { preferences ->
        BreathingTimings(
            inhale = preferences[INHALE_KEY] ?: 6f,
            hold = preferences[HOLD_KEY] ?: 10.5f,
            exhale = preferences[EXHALE_KEY] ?: 12f,
            pause = preferences[PAUSE_KEY] ?: 0.01f
        )
    }

    suspend fun saveCustomerInfo(info: CustomerInfo) {
        try {
            dataStore.edit { preferences ->
                preferences[CUSTOMER_NAME] = info.name
                preferences[CUSTOMER_EMAIL] = info.email
                preferences[CUSTOMER_PHONE] = info.phone
                preferences[CUSTOMER_ADDRESS1] = info.address1
                preferences[CUSTOMER_ADDRESS2] = info.address2
                preferences[CUSTOMER_CITY] = info.city
                preferences[CUSTOMER_STATE] = info.state
                preferences[CUSTOMER_PINCODE] = info.pincode
                preferences[CUSTOMER_DTOB_KEY] = info.dttmOfBirth
                preferences[CUSTOMER_LAT_KEY] = info.lat
                preferences[CUSTOMER_LON_KEY] = info.lon
                preferences[CUSTOMER_RASI_KEY] = info.rasi.name
            }
            Log.d(TAG, "Saved CustomerInfo: $info")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save CustomerInfo", e)
        }
    }

    fun getCustomerInfo(): Flow<CustomerInfo> = safePreferencesFlow().map { preferences ->
        val rasiString = preferences[CUSTOMER_RASI_KEY] ?: Rasi.MESHA.name
        val parsedRasi = runCatching { Rasi.valueOf(rasiString) }.getOrDefault(Rasi.MESHA)

        CustomerInfo(
            name = preferences[CUSTOMER_NAME] ?: "",
            email = preferences[CUSTOMER_EMAIL] ?: "",
            phone = preferences[CUSTOMER_PHONE] ?: "",
            address1 = preferences[CUSTOMER_ADDRESS1] ?: "",
            address2 = preferences[CUSTOMER_ADDRESS2] ?: "",
            city = preferences[CUSTOMER_CITY] ?: "",
            state = preferences[CUSTOMER_STATE] ?: "",
            pincode = preferences[CUSTOMER_PINCODE] ?: "",
            dttmOfBirth = preferences[CUSTOMER_DTOB_KEY] ?: "",
            lat = preferences[CUSTOMER_LAT_KEY] ?: "",
            lon = preferences[CUSTOMER_LON_KEY] ?: "",
            rasi = parsedRasi
        )
    }

    fun getAndroidLoginEmail(): Flow<String> = safePreferencesFlow().map { preferences ->
        preferences[FIREBASE_EMAIL_ID] ?: "couldnt@get.email"
    }

    suspend fun addDeletedTempleId(templeId: String) {
        try {
            dataStore.edit { preferences ->
                val currentIdsString = preferences[DELETED_TEMPLE_IDS_KEY] ?: ""
                val currentIds = currentIdsString.split(",").filter { it.isNotBlank() }.toMutableSet()
                if (currentIds.add(templeId)) {
                    preferences[DELETED_TEMPLE_IDS_KEY] = currentIds.joinToString(",")
                    Log.d(TAG, "Added deleted temple ID: $templeId. Current list: ${preferences[DELETED_TEMPLE_IDS_KEY]}")
                } else {
                    Log.d(TAG, "Temple ID $templeId already in deleted list. No change.")
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to add deleted temple ID $templeId", e)
        }
    }

    fun getDeletedTempleIds(): Flow<String> = safePreferencesFlow().map { preferences ->
        preferences[DELETED_TEMPLE_IDS_KEY] ?: ""
    }

    suspend fun clearDeletedTempleIds() {
        try {
            dataStore.edit { preferences ->
                preferences[DELETED_TEMPLE_IDS_KEY] = ""
                Log.d(TAG, "Cleared all deleted temple IDs.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to clear deleted temple IDs", e)
        }
    }

    suspend fun saveCounterValue(count: Int) {
        try {
            dataStore.edit { preferences ->
                preferences[COUNTER_KEY] = count
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save counter value", e)
        }
    }

    fun getCounterValue(): Flow<Int> = safePreferencesFlow().map { preferences ->
        preferences[COUNTER_KEY] ?: 0
    }

    suspend fun saveSelectedLanguage(lang: NDLanguage) {
        try {
            dataStore.edit { preferences ->
                preferences[SELECTED_LANGUAGE] = lang.name
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save selected language", e)
        }
    }

    fun getSelectedLanguage(): Flow<NDLanguage> = safePreferencesFlow().map { preferences ->
        val langName = preferences[SELECTED_LANGUAGE] ?: Constants.DEFAULT_APP_LANGUAGE.name
        try {
            NDLanguage.valueOf(langName)
        } catch (e: Exception) {
            NDLanguage.EN
        }
    }

    suspend fun saveEarlyReminder(days: Int) {
        try {
            dataStore.edit { preferences ->
                preferences[EARLY_REMINDER_KEY] = days
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save early reminder", e)
        }
    }

    suspend fun saveAlertInterval(interval: Int) {
        try {
            dataStore.edit { preferences ->
                preferences[ALERT_INTERVAL_KEY] = interval
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save alert interval", e)
        }
    }

    suspend fun saveFinalCount(count: Int) {
        try {
            dataStore.edit { preferences ->
                preferences[FINAL_COUNT_KEY] = count
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save final count", e)
        }
    }

    suspend fun saveHideVisitedTemples(isChecked: Boolean) {
        try {
            dataStore.edit { preferences ->
                preferences[HIDE_VISITED_TEMPLE] = isChecked
            }
            Log.d(TAG, "Saved hide visited temple: $isChecked")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save hide visited temples", e)
        }
    }

    suspend fun saveShowOnlyMarkedTemples(isChecked: Boolean) {
        try {
            dataStore.edit { preferences ->
                preferences[SHOW_ONLY_MARKED_TEMPLE] = isChecked
            }
            Log.d(TAG, "Saved show only marked temple: $isChecked")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save show only marked temples", e)
        }
    }

    fun getEarlyReminder(): Flow<Int> = safePreferencesFlow().map { preferences ->
        preferences[EARLY_REMINDER_KEY] ?: Constants.DEFAULT_EARLY_REMINDER_DAYS
    }

    fun getAlertInterval(): Flow<Int> = safePreferencesFlow().map { preferences ->
        preferences[ALERT_INTERVAL_KEY] ?: Constants.DEFAULT_ALERT_INTERVAL
    }

    fun getFinalCount(): Flow<Int> = safePreferencesFlow().map { preferences ->
        preferences[FINAL_COUNT_KEY] ?: Constants.DEFAULT_FINAL_COUNT
    }

    fun getHideVisitedTemples(): Flow<Boolean> = safePreferencesFlow().map { preferences ->
        preferences[HIDE_VISITED_TEMPLE] ?: true
    }

    fun getShowOnlyMarkedTemples(): Flow<Boolean> = safePreferencesFlow().map { preferences ->
        preferences[SHOW_ONLY_MARKED_TEMPLE] ?: true
    }
}