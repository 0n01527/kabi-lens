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
    /** [photo] = the upright photo, kept in memory only while the result is shown (v1.17 FR-204 numbered boxes). */
    data class Done(val outcome: ScanOutcome, val photo: Bitmap? = null) : ScanUi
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

    /** v1.17 FR-204: the whole-photo result, so the learner can go back to it after picking a number. */
    private var whole: ScanOutcome? = null
    /** The part of the photo the current answer is about (aiming frame or picked spot); null = the whole photo. */
    private var focus: com.signswipe.core.domain.scan.Area? = null

    /**
     * Reads one photo; a second shot while reading is ignored. The bitmap is never saved: it stays in memory only
     * while its result is on screen (numbered boxes, Ask AI). v1.17 FR-204: [frame] = the aiming frame on the photo
     * (camera); null for a gallery photo.
     */
    fun read(bitmap: Bitmap, rotationDegrees: Int, frame: com.signswipe.core.domain.scan.Area? = null) {
        if (_state.value == ScanUi.Reading) return
        _state.value = ScanUi.Reading
        job = viewModelScope.launch {
            _state.value = try {
                val out = match.withBoxes(reader.readLines(bitmap, rotationDegrees), frame)
                val upright = if (rotationDegrees == 0) bitmap else rotate(bitmap, rotationDegrees)
                photo = upright
                whole = out
                focus = when {
                    out.framed -> frame
                    out.spot != null -> out.spots.firstOrNull { it.number == out.spot }?.box
                    else -> null
                }
                _ai.value = aiFor(out)
                ScanUi.Done(out, upright.takeIf { out.spots.size >= 2 })
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                ScanUi.Failed
            }
        }
    }

    /** v1.17 FR-204: the learner tapped number [n] on the photo — read only that sign. */
    fun selectSpot(n: Int) {
        val all = whole ?: return
        val spot = all.spots.firstOrNull { it.number == n } ?: return
        val done = _state.value as? ScanUi.Done ?: return
        val out = match.forSpot(all, spot)
        focus = spot.box
        _ai.value = AiUi.Hidden
        _state.value = done.copy(outcome = out)
        viewModelScope.launch { _ai.value = aiFor(out) }
    }

    /** AI is offered only when the free on-device match found nothing for sure (FR-180: credits are spent last;
     *  v1.16 FR-202: a close guess is not an answer, so the AI can check it). */
    private suspend fun aiFor(out: ScanOutcome): AiUi =
        if (out.found.isEmpty() && explain != null && aiStatus != null) AiUi.Ready(aiStatus.invoke()) else AiUi.Hidden

    /** The AI card says whether only part of the photo is sent. */
    val sendsPart: Boolean get() = focus != null

    /** FR-180: send the current photo to the AI once; a second tap while asking is ignored. */
    fun askAi() {
        val shot = photo ?: return
        val done = _state.value as? ScanUi.Done ?: return
        val ask = explain ?: return
        if (_ai.value == AiUi.Asking) return
        if (_ai.value == AiUi.Hidden) return // a sign was found: AI is not offered, so it never costs a request (FR-180)
        _ai.value = AiUi.Asking
        // v1.17 FR-204: only the sign being asked about (frame or picked number) is sent — sharper and smaller
        val part = focus?.let { crop(shot, it) } ?: shot
        viewModelScope.launch {
            _ai.value = AiUi.Answered(ask(toJpeg(part), done.outcome.lines, lang()))
        }
    }

    /** The photo could not be taken or decoded. */
    fun failed() { _state.value = ScanUi.Failed }

    fun again() {
        job?.cancel()
        photo = null
        whole = null
        focus = null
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

/** v1.17 FR-204: [a] (fractions) widened by 15% on each side so the AI sees the whole board, clamped to the photo. */
internal fun crop(b: Bitmap, a: com.signswipe.core.domain.scan.Area): Bitmap {
    val mx = a.width * 0.15f
    val my = a.height * 0.15f
    val l = ((a.left - mx) * b.width).toInt().coerceIn(0, b.width - 1)
    val t = ((a.top - my) * b.height).toInt().coerceIn(0, b.height - 1)
    val r = ((a.right + mx) * b.width).toInt().coerceIn(l + 1, b.width)
    val bt = ((a.bottom + my) * b.height).toInt().coerceIn(t + 1, b.height)
    return Bitmap.createBitmap(b, l, t, r - l, bt - t)
}

private fun rotate(b: Bitmap, degrees: Int): Bitmap =
    Bitmap.createBitmap(b, 0, 0, b.width, b.height, android.graphics.Matrix().apply { postRotate(degrees.toFloat()) }, true)
