package com.iyonzkasir.hardware

import android.media.AudioManager
import android.media.ToneGenerator
import java.util.concurrent.Executors

object AppSound {
    private val executor = Executors.newSingleThreadExecutor()
    private var generator: ToneGenerator? = null

    private fun getOrCreate(): ToneGenerator? {
        if (generator == null) {
            generator = runCatching { ToneGenerator(AudioManager.STREAM_NOTIFICATION, 85) }.getOrNull()
        }
        return generator
    }

    fun playClick() = playTone(ToneGenerator.TONE_PROP_BEEP, 45)

    fun playError() = playTone(ToneGenerator.TONE_PROP_NACK, 180)

    fun playSuccess() {
        executor.execute {
            runCatching {
                val tg = getOrCreate() ?: return@execute
                tg.startTone(ToneGenerator.TONE_PROP_BEEP, 90)
                Thread.sleep(130)
                tg.startTone(ToneGenerator.TONE_PROP_BEEP, 110)
            }
        }
    }

    private fun playTone(tone: Int, durationMs: Int) {
        executor.execute {
            runCatching {
                getOrCreate()?.startTone(tone, durationMs)
            }
        }
    }
}
