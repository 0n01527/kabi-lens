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

class ScanViewModel(
    private val reader: TextReader,
    private val match: MatchScannedText,
    makeSpeaker: (CoroutineScope) -> Speaker?,
) : ViewModel() {
    private val _state = MutableStateFlow<ScanUi>(ScanUi.Aiming)
    val state: StateFlow<ScanUi> = _state.asStateFlow()
    val speaker: Speaker? = makeSpeaker(viewModelScope)
    private var job: Job? = null

    /** Reads one photo; a second shot while reading is ignored. The bitmap is dropped as soon as it is read (never saved). */
    fun read(bitmap: Bitmap, rotationDegrees: Int) {
        if (_state.value == ScanUi.Reading) return
        _state.value = ScanUi.Reading
        job = viewModelScope.launch {
            _state.value = try {
                ScanUi.Done(match(reader.read(bitmap, rotationDegrees)))
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                ScanUi.Failed
            }
        }
    }

    /** The photo could not be taken or decoded. */
    fun failed() { _state.value = ScanUi.Failed }

    fun again() {
        job?.cancel()
        speaker?.stop()
        _state.value = ScanUi.Aiming
    }

    fun say(text: String) = speaker?.speak(text, manual = true)

    override fun onCleared() { speaker?.stop() }
}
