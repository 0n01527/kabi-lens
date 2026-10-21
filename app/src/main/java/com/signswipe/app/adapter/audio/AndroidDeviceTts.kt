package com.signswipe.app.adapter.audio

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.signswipe.core.port.DeviceTts
import com.signswipe.core.port.PlayResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume

/** Android TextToSpeech in ko-KR, created on first use (FR-102/103). */
class AndroidDeviceTts(private val context: Context) : DeviceTts {
    private val initLock = Mutex()
    private var tts: TextToSpeech? = null
    private var ready = false
    private val pending = ConcurrentHashMap<String, (PlayResult) -> Unit>()
    private val counter = java.util.concurrent.atomic.AtomicLong(0)

    private suspend fun engine(): TextToSpeech? = initLock.withLock {
        tts?.let { return@withLock if (ready) it else null }
        val done = CompletableDeferred<Boolean>()
        val t = TextToSpeech(context.applicationContext) { status -> done.complete(status == TextToSpeech.SUCCESS) }
        tts = t
        ready = withTimeoutOrNull(INIT_TIMEOUT_MS) { done.await() } ?: false
        if (!ready) {
            runCatching { t.shutdown() }
            tts = null
            return@withLock null
        }
        t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String) = Unit
            override fun onDone(id: String) { pending.remove(id)?.invoke(PlayResult.COMPLETED) }
            override fun onStop(id: String, interrupted: Boolean) { pending.remove(id)?.invoke(PlayResult.STOPPED) }

            @Deprecated("Deprecated in Java")
            override fun onError(id: String) { pending.remove(id)?.invoke(PlayResult.FAILED) }
            override fun onError(id: String, errorCode: Int) { pending.remove(id)?.invoke(PlayResult.FAILED) }
        })
        t
    }

    override suspend fun isKoreanAvailable(): Boolean {
        val t = engine() ?: return false
        return runCatching { t.isLanguageAvailable(Locale.KOREA) >= TextToSpeech.LANG_AVAILABLE }.getOrDefault(false)
    }

    override suspend fun speak(text: String, rate: Float): PlayResult {
        val t = engine() ?: return PlayResult.FAILED
        val id = "u${counter.incrementAndGet()}"
        return suspendCancellableCoroutine { cont ->
            pending[id] = { r -> if (cont.isActive) cont.resume(r) }
            cont.invokeOnCancellation { pending.remove(id); runCatching { t.stop() } }
            val ok = runCatching {
                t.language = Locale.KOREA
                t.setSpeechRate(rate)
                t.speak(text, TextToSpeech.QUEUE_FLUSH, null, id) == TextToSpeech.SUCCESS
            }.getOrDefault(false)
            if (!ok) pending.remove(id)?.invoke(PlayResult.FAILED)
        }
    }

    override fun stop() {
        runCatching { tts?.stop() }
        // Some engines do not call onStop for flushed utterances: release every waiter.
        pending.keys.toList().forEach { pending.remove(it)?.invoke(PlayResult.STOPPED) }
    }

    private companion object {
        const val INIT_TIMEOUT_MS = 5_000L
    }
}
