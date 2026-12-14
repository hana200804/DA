package com.signa.app.ui.drive.components

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import java.util.Locale

/** Owns a single drive's speech queue. All state is accessed on the main thread. */
internal class DriveSpeech(
    private val context: Context,
    private val onUnavailable: () -> Unit
) : AutoCloseable {
    private data class Message(val text: String, val urgent: Boolean, val expiresAt: Long)

    private val main = Handler(Looper.getMainLooper())
    private val pending = ArrayDeque<Message>()
    private val vietnamese = Locale.forLanguageTag("vi-VN")
    private val remainingEngines = ArrayDeque(
        listOf(null) + context.packageManager.queryIntentServices(Intent(TextToSpeech.Engine.INTENT_ACTION_TTS_SERVICE), 0)
            .map { it.serviceInfo.packageName }.distinct()
    )
    private var ready = false
    private var closed = false
    private var engine: TextToSpeech? = null
    private var connection = 0L
    private var sequence = 0L
    private var speaking: String? = null
    init {
        tryNextEngine()
    }

    private fun tryNextEngine() {
        ready = false
        engine?.shutdown()
        engine = null
        val generation = ++connection
        if (remainingEngines.isEmpty()) {
            pending.clear()
            onUnavailable()
            return
        }
        val requested = remainingEngines.removeFirst()
        engine = TextToSpeech(context, { result ->
            main.post {
                if (!closed && generation == connection) initialize(requested, result)
            }
        }, requested)
    }

    private fun initialize(requested: String?, result: Int) {
        val tts = engine ?: return
        val engineName = requested ?: tts.defaultEngine
        if (result == TextToSpeech.SUCCESS && requested == null) remainingEngines.remove(engineName)
        if (result != TextToSpeech.SUCCESS || !setVietnameseVoice(tts)) {
            Log.i(TAG, "Không dùng được giọng tiếng Việt từ ${engineName ?: "mặc định"}")
            tryNextEngine()
            return
        }
        ready = true
        Log.i(TAG, "Giọng tiếng Việt sẵn sàng từ ${engineName ?: "mặc định"}")
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String) = Unit
            override fun onDone(utteranceId: String) = complete(utteranceId)
            @Deprecated("Required by UtteranceProgressListener")
            override fun onError(utteranceId: String) = onError(utteranceId, TextToSpeech.ERROR)

            override fun onError(utteranceId: String, errorCode: Int) {
                Log.w(TAG, "Bộ đọc báo lỗi $errorCode")
                complete(utteranceId)
            }
        })
        playNext()
    }

    private fun setVietnameseVoice(tts: TextToSpeech): Boolean {
        val voices = tts.voices.orEmpty().filter {
            it.locale.language == vietnamese.language &&
                TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty()
        }.sortedBy { it.isNetworkConnectionRequired }
        if (voices.any { tts.setVoice(it) == TextToSpeech.SUCCESS }) return true
        if (tts.setLanguage(vietnamese) < TextToSpeech.LANG_AVAILABLE) return false
        val selected = tts.voice ?: return false
        return selected.locale.language == vietnamese.language &&
            TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in selected.features.orEmpty()
    }

    fun enqueue(text: String, urgent: Boolean) {
        if (closed) return
        val now = SystemClock.elapsedRealtime()
        pending.removeAll { it.expiresAt <= now || (urgent && it.urgent) }
        val message = Message(text, urgent, now + 5_000L)
        if (urgent) {
            speaking = null
            if (ready) engine?.stop()
            pending.addFirst(message)
        } else {
            if (pending.size >= 4) {
                val oldestSign = pending.indexOfFirst { !it.urgent }
                if (oldestSign < 0) return
                pending.removeAt(oldestSign)
            }
            pending.addLast(message)
        }
        playNext()
    }

    private fun complete(id: String) {
        main.post {
            if (speaking == id) {
                speaking = null
                playNext()
            }
        }
    }

    private fun playNext() {
        if (!ready || speaking != null) return
        val now = SystemClock.elapsedRealtime()
        while (pending.isNotEmpty()) {
            val next = pending.removeFirst()
            if (next.expiresAt <= now) continue
            val id = (++sequence).toString()
            if (engine?.speak(next.text, TextToSpeech.QUEUE_FLUSH, null, id) == TextToSpeech.SUCCESS) {
                speaking = id
                return
            }
        }
    }

    fun stop() {
        pending.clear()
        speaking = null
        if (ready) engine?.stop()
    }

    override fun close() {
        stop()
        closed = true
        ready = false
        engine?.shutdown()
        engine = null
    }

    private companion object {
        const val TAG = "SignaDriveSpeech"
    }
}
