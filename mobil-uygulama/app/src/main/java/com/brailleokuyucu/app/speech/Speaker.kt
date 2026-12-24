package com.brailleokuyucu.app.speech

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class SpeechState(
    val availability: Availability = Availability.STARTING,
    /** Asıl metin (duyuru değil) okunuyorsa true. */
    val isReading: Boolean = false,
    /** Şu an söylenen kelimenin metindeki yeri. */
    val currentWord: IntRange? = null,
    /** Durdurulduğunda devam edilecek yer. */
    val resumeAt: Int = 0,
) {
    enum class Availability { STARTING, READY, NO_TURKISH_VOICE, NO_ENGINE }
}

/** Türkçe seslendirme. Motor hazır olmadan istenen son konuşma bekletilir, hazır olunca okunur. */
class Speaker(context: Context) {
    private val _state = MutableStateFlow(SpeechState())
    val state: StateFlow<SpeechState> = _state.asStateFlow()

    private var pending: (() -> Unit)? = null

    /** Her konuşma isteğinde artar; kesilmiş isteğin geç gelen geri çağrıları yok sayılır. */
    @Volatile
    private var session = 0

    private val tts = TextToSpeech(context.applicationContext) { status -> onInit(status) }

    private fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) {
            _state.update { it.copy(availability = SpeechState.Availability.NO_ENGINE) }
            return
        }
        selectTurkish()
        tts.setOnUtteranceProgressListener(listener)
        pending?.invoke()
        pending = null
    }

    /** Kullanıcı ses verisini kurup uygulamaya dönmüş olabilir; öne gelince yeniden denenir. */
    fun recheckVoice() {
        if (_state.value.availability == SpeechState.Availability.NO_TURKISH_VOICE) selectTurkish()
    }

    private fun selectTurkish() {
        val found = tts.setLanguage(Locale("tr", "TR")) >= TextToSpeech.LANG_AVAILABLE
        _state.update {
            it.copy(
                availability = if (found) SpeechState.Availability.READY
                else SpeechState.Availability.NO_TURKISH_VOICE,
            )
        }
    }

    fun setRate(rate: Float) {
        tts.setSpeechRate(rate)
    }

    /** Kısa durum bilgisi; süren konuşmayı keser. */
    fun announce(message: String) = whenReady {
        stop()
        tts.speak(message, TextToSpeech.QUEUE_FLUSH, null, "$session:$ANNOUNCEMENT")
    }

    /** [text]'i [from] konumundan okur. [notice] varsa metinden önce söylenir. */
    fun read(text: String, from: Int = 0, notice: String? = null) = whenReady {
        stop()
        val chunks = chunkForSpeech(text, from)
        if (chunks.isEmpty()) return@whenReady
        notice?.let { tts.speak(it, TextToSpeech.QUEUE_ADD, null, "$session:$ANNOUNCEMENT") }
        chunks.forEachIndexed { i, chunk ->
            val kind = if (i == chunks.lastIndex) LAST else MIDDLE
            tts.speak(chunk.text, TextToSpeech.QUEUE_ADD, null, "$session:$kind:${chunk.start}")
        }
        _state.update { it.copy(isReading = true, resumeAt = from) }
    }

    fun stop() {
        session++
        pending = null
        tts.stop()
        _state.update { it.copy(isReading = false, currentWord = null) }
    }

    fun resetPosition() = _state.update { it.copy(resumeAt = 0) }

    fun shutdown() {
        session++
        tts.shutdown()
    }

    private fun whenReady(action: () -> Unit) {
        when (_state.value.availability) {
            SpeechState.Availability.READY -> action()
            SpeechState.Availability.STARTING -> pending = {
                if (_state.value.availability == SpeechState.Availability.READY) action()
            }
            else -> Unit // Ekran, sesin neden çıkmadığını ayrıca gösterir.
        }
    }

    private val listener = object : UtteranceProgressListener() {
        private fun current(id: String): List<String>? =
            id.split(':').takeIf { it[0] == session.toString() }

        override fun onStart(utteranceId: String) = Unit

        override fun onRangeStart(utteranceId: String, start: Int, end: Int, frame: Int) {
            val offset = current(utteranceId)?.getOrNull(2)?.toInt() ?: return
            _state.update {
                it.copy(currentWord = offset + start until offset + end, resumeAt = offset + start)
            }
        }

        override fun onDone(utteranceId: String) {
            if (current(utteranceId)?.get(1) == LAST) finish()
        }

        @Deprecated("Eski Android sürümleri için gerekli")
        override fun onError(utteranceId: String) {
            if (current(utteranceId)?.get(1) in setOf(MIDDLE, LAST)) finish()
        }

        private fun finish() =
            _state.update { it.copy(isReading = false, currentWord = null, resumeAt = 0) }
    }

    private companion object {
        const val ANNOUNCEMENT = "a"
        const val MIDDLE = "m"
        const val LAST = "l"
    }
}
