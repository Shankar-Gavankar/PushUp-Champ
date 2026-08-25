package com.pushupchamp.app.vision

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

/**
 * Android equivalent of the original project's multithreaded native TTS
 * announcer (win32com SAPI5 + background thread + queue). Android's
 * TextToSpeech is already asynchronous and internally queues utterances,
 * so QUEUE_ADD gives us the same "announce counts without blocking the
 * camera thread" behavior with far less code.
 */
class TtsAnnouncer(context: Context) {

    private var ready = false

    private val tts: TextToSpeech = TextToSpeech(context.applicationContext) { status ->
        if (status == TextToSpeech.SUCCESS) {
            ready = true
        }
    }

    init {
        tts.language = Locale.US
    }

    fun announceCount(count: Int) {
        if (!ready) return
        tts.speak(count.toString(), TextToSpeech.QUEUE_ADD, null, "rep_$count")
    }

    fun announce(text: String) {
        if (!ready) return
        tts.speak(text, TextToSpeech.QUEUE_ADD, null, "msg_${text.hashCode()}")
    }

    fun shutdown() {
        tts.stop()
        tts.shutdown()
    }
}
