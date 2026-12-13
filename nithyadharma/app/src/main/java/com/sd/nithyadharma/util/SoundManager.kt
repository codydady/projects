package com.sd.nithyadharma.util

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.util.Log
import androidx.annotation.RawRes
import com.sd.nithyadharma.R
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArraySet

enum class AppSound(@RawRes val resId: Int) {
    KUDUK(R.raw.smallkuduk),
    THREE_BELLS(R.raw.nd_temple_3_bells)
}

class SoundManager private constructor(context: Context) {
    private val appContext: Context = context.applicationContext

    private val audioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(4)
        .setAudioAttributes(audioAttributes)
        .build()

    private val soundIdMap = ConcurrentHashMap<AppSound, Int>()
    private val loadedSounds = CopyOnWriteArraySet<Int>()
    private val pendingPlays = CopyOnWriteArraySet<AppSound>()

    init {
        soundPool.setOnLoadCompleteListener { _, soundId, status ->
            if (status == 0) {
                loadedSounds.add(soundId)

                // If a play request came in before loading completed, play it now
                val sound = soundIdMap.entries.find { it.value == soundId }?.key
                if (sound != null && pendingPlays.remove(sound)) {
                    soundPool.play(soundId, 1f, 1f, 1, 0, 1f)
                }
            } else {
                Log.e(TAG, "Failed to load soundId: $soundId, status: $status")
            }
        }

        // Preload all raw resources on manager creation
        AppSound.entries.forEach { sound ->
            val soundId = soundPool.load(appContext, sound.resId, 1)
            if (soundId != 0) {
                soundIdMap[sound] = soundId
            }
        }
    }

    fun play(sound: AppSound) {
        val soundId = soundIdMap[sound]
        if (soundId != null && loadedSounds.contains(soundId)) {
            soundPool.play(soundId, 1f, 1f, 1, 0, 1f)
        } else {
            pendingPlays.add(sound)
        }
    }

    fun playKuduk() = play(AppSound.KUDUK)
    fun playThreeBells() = play(AppSound.THREE_BELLS)

    companion object {
        private const val TAG = "SoundManager"

        @Volatile
        private var instance: SoundManager? = null

        fun getInstance(context: Context): SoundManager =
            instance ?: synchronized(this) {
                instance ?: SoundManager(context.applicationContext).also { instance = it }
            }
    }
}