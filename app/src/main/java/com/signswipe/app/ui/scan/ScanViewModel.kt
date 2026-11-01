package com.signswipe.app.ui.scan

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.signswipe.app.adapter.ocr.TextReader
import com.signswipe.app.ui.audio.Speaker
import com.signswipe.core.application.MatchScannedText
import com.signswipe.core.domain.scan.ScanOutcome
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/** SCR-60 states (FR-140~142). */
sealed interface ScanUi {
    data object Aiming : ScanUi
    data object Reading : ScanUi
    data class Done(val outcome: ScanOutcome) : ScanUi
    data object Failed : ScanUi
}

/** v1.10 FR-180~182: the "Ask AI" card under a result the phone could not match. */
sealed interface AiUi {
    data object Hidden : AiUi
    data class Ready(val status: com.signswipe.core.application.AiStatus) : AiUi
    data object Asking : AiUi
    data class Answered(val answer: com.signswipe.core.application.AiAnswer) : AiUi
}

class ScanViewModel(
    private val reader: TextReader,
    private val match: MatchScannedText,
    makeSpeaker: (CoroutineScope) -> Speaker?,
    private val explain: com.signswipe.core.application.ExplainWithAi? = null,
    private val aiStatus: com.signswipe.core.application.GetAiStatus? = null,
    private val lang: suspend () -> com.signswipe.core.domain.model.Lang = { com.signswipe.core.domain.model.Lang.EN },
    private val toJpeg: (Bitmap) -> ByteArray = ::jpegForAi,
) : ViewModel() {
    private val _state = MutableStateFlow<ScanUi>(ScanUi.Aiming)
    val state: StateFlow<ScanUi> = _state.asStateFlow()
    private val _ai = MutableStateFlow<AiUi>(AiUi.Hidden)
    val ai: StateFlow<AiUi> = _ai.asStateFlow()
    /** The last photo, kept in memory only while its result is on screen, so "Ask AI" can send it. Never written to disk. */
    private var photo: Bitmap? = null
    val speaker: Speaker? = makeSpeaker(viewModelScope)
    private var job: Job? = null

    /** Reads one photo; a second shot while reading is ignored. The bitmap is dropped as soon as it is read (never saved). */
    fun read(bitmap: Bitmap, rotationDegrees: Int) {
        if (_state.value == ScanUi.Reading) return
        _state.value = ScanUi.Reading
        job = viewModelScope.launch {
            _state.value = try {
                ScanUi.Done(match(reader.read(bitmap, rotationDegrees))).also { done ->
                    // AI is offered only when the free on-device match found nothing for sure (FR-180: credits are spent last;
                    // v1.16 FR-202: a close guess is not an answer, so the AI can check it).
                    if (done.outcome.found.isEmpty() && explain != null && aiStatus != null) {
                        photo = if (rotationDegrees == 0) bitmap else rotate(bitmap, rotationDegrees)
                        _ai.value = AiUi.Ready(aiStatus.invoke())
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                ScanUi.Failed
            }
        }
    }

    /** FR-180: send the current photo to the AI once; a second tap while asking is ignored. */
    fun askAi() {
        val shot = photo ?: return
        val done = _state.value as? ScanUi.Done ?: return
        val ask = explain ?: return
        if (_ai.value == AiUi.Asking) return
        _ai.value = AiUi.Asking
        viewModelScope.launch {
            _ai.value = AiUi.Answered(ask(toJpeg(shot), done.outcome.lines, lang()))
        }
    }

    /** The photo could not be taken or decoded. */
    fun failed() { _state.value = ScanUi.Failed }

    fun again() {
        job?.cancel()
        photo = null
        _ai.value = AiUi.Hidden
        speaker?.stop()
        _state.value = ScanUi.Aiming
    }

    fun say(text: String) = speaker?.speak(text, manual = true)

    override fun onCleared() { speaker?.stop(); photo = null }
}

/** FR-180: the photo sent to the AI is shrunk to 768px on the long side (enough for a sign, fewer tokens = fewer credits). */
fun jpegForAi(b: Bitmap): ByteArray {
    val scale = 768f / maxOf(b.width, b.height)
    val small = if (scale < 1f) Bitmap.createScaledBitmap(b, (b.width * scale).toInt().coerceAtLeast(1), (b.height * scale).toInt().coerceAtLeast(1), true) else b
    return java.io.ByteArrayOutputStream().use { out -> small.compress(Bitmap.CompressFormat.JPEG, 80, out); out.toByteArray() }
}

private fun rotate(b: Bitmap, degrees: Int): Bitmap =
    Bitmap.createBitmap(b, 0, 0, b.width, b.height, android.graphics.Matrix().apply { postRotate(degrees.toFloat()) }, true)
