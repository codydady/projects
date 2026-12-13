package com.sd.nithyadharma.util

import android.content.Context
import android.speech.tts.TextToSpeech
import android.util.Log
import com.sd.nithyadharma.model.NDLanguage
import java.util.*

object TTSManager : TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = null
    private var isInitialized = false
    private var pendingText: String? = null

    fun initialize(context: Context) {
        if (tts == null) {
            tts = TextToSpeech(context.applicationContext, this)
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale.UK
            isInitialized = true
            pendingText?.let {
                speak(it)
                pendingText = null
            }
        }
    }

//    fun speak(text: String) {
//        if (isInitialized) {
//            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, null)
//        } else {
//            pendingText = text
//        }
//    }

    fun speak(text: String, lang: NDLanguage? = null) {
        Log.d("TTS_DEBUG", "TTS received:\n$text")
        if (isInitialized) {
            lang?.let { applyLanguage(it) }
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, null)
        } else {
            pendingText = text
        }
    }

    fun isSpeaking(): Boolean = isInitialized && (tts?.isSpeaking == true)

    fun stop() {
        pendingText = null
        if (isInitialized) {
            tts?.stop()
        }
    }

    fun speakNumber(number: Int) {
        speak(number.toString())
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        isInitialized = false
        pendingText = null
    }

    private fun applyLanguage(lang: NDLanguage) {
        val engine = tts ?: return
        val targetLocale = when (lang) {
            NDLanguage.TA -> Locale("ta", "IN")
            NDLanguage.KA -> Locale("kn", "IN")
            NDLanguage.HI -> Locale("hi", "IN")
            NDLanguage.EN -> Locale.UK
        }
        val availability = engine.isLanguageAvailable(targetLocale)
        if (availability >= TextToSpeech.LANG_AVAILABLE) {
            engine.language = targetLocale
        } else {
            engine.language = Locale.UK
        }
    }
}
