package com.sd.nithyadharma.util

import android.content.Context
import android.util.Log
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDate


@Serializable
data class WisdomQuote(
    val dayOfYear: Int = 0,
    val originalText: String = "",
    val meaning: Map<String, String> = emptyMap(),
    val source: Map<String, String> = emptyMap()
) {
    fun meaningFor(langCode: String): String {
        val code = langCode.uppercase()
        return meaning[code]
            ?: meaning["EN"]
            ?: meaning.values.firstOrNull().orEmpty()
    }

    fun sourceFor(langCode: String): String {
        val code = langCode.uppercase()
        return source[code]
            ?: source["EN"]
            ?: source.values.firstOrNull().orEmpty()
    }
}

object QuoteOfTheDay {
    private val jsonParser = Json { ignoreUnknownKeys = true }
    private var appContext: Context? = null
    private var rawResId: Int? = null
    private var cachedQuotes: List<WisdomQuote>? = null
    private const val TAG = "QuoteOfTheDay"

    private val fallbackQuote = WisdomQuote(
        dayOfYear = 0,
        originalText = "A calm mind makes every step lighter.",
        meaning = mapOf(
            "EN" to "A calm mind makes every step lighter.",
            "TA" to "அமைதியான மனம் ஒவ்வொரு அடியையும் எளிதாக்கும்."
        ),
        source = mapOf(
            "EN" to "Sriram Subramanian",
            "TA" to "ஸ்ரீராம் சுப்பிரமணியன்"
        )
    )

    fun init(context: Context, resId: Int) {
        appContext = context.applicationContext
        rawResId = resId
    }

    @Synchronized
    private fun getOrLoadQuotes(): List<WisdomQuote> {
        cachedQuotes?.let {
            Log.d(TAG, "Returning cached quotes: size=${it.size}")
            return it
        }

        val ctx = appContext
        val resId = rawResId
        if (ctx == null || resId == null) {
            Log.e(TAG, "Not initialized yet: appContext=${ctx != null}, rawResId=$resId")
            return emptyList()
        }

        val loaded = try {
            val rawText = ctx.resources
                .openRawResource(resId)
                .bufferedReader()
                .use { it.readText() }
            Log.d(TAG, "Read raw resource length=${rawText.length}, startsWith=${rawText.trimStart().firstOrNull()}")

            val parsed = jsonParser.decodeFromString<List<WisdomQuote>>(rawText)
            Log.d(TAG, "Decoded quotes count=${parsed.size}")
            parsed
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load or parse quotes JSON", e)
            emptyList()
        }

        cachedQuotes = loaded
        return loaded
    }

    fun quoteForDay(dayOfYear: Int = LocalDate.now().dayOfYear): WisdomQuote {
        val quotes = getOrLoadQuotes()
        if (quotes.isEmpty()) return fallbackQuote
        val zeroBasedIndex = dayOfYear - 1
        val index = Math.floorMod(zeroBasedIndex.toLong(), quotes.size)
        return quotes[index]
    }

}