package com.brailleokuyucu.app

import android.app.Application
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.SystemClock
import android.view.accessibility.AccessibilityManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.brailleokuyucu.app.image.ImagePreparer
import com.brailleokuyucu.app.recognition.BrailleRecognizer
import com.brailleokuyucu.app.recognition.DemoRecognizer
import com.brailleokuyucu.app.recognition.DeviceRecognizer
import com.brailleokuyucu.app.recognition.HttpRecognizer
import com.brailleokuyucu.app.recognition.RecognitionException
import com.brailleokuyucu.app.recognition.RecognitionResult
import com.brailleokuyucu.app.settings.AppSettings
import com.brailleokuyucu.app.settings.SettingsStore
import com.brailleokuyucu.app.settings.Source
import com.brailleokuyucu.app.speech.Speaker
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface Screen {
    /** @param notice son denemeden kalan hata ya da bilgi */
    data class Camera(val notice: String? = null) : Screen
    data object Processing : Screen
    data class Result(val result: RecognitionResult, val elapsedMs: Long) : Screen
    data object Settings : Screen
}

sealed interface ConnectionTest {
    data object Running : ConnectionTest
    data class Done(val ok: Boolean, val message: String) : ConnectionTest
}

class MainViewModel(private val app: Application) : AndroidViewModel(app) {
    private val store = SettingsStore(app)
    private val accessibility = app.getSystemService(AccessibilityManager::class.java)
    private val speaker = Speaker(app)
    private var instructionsGiven = false
    private var work: Job? = null
    private var connectionJob: Job? = null

    private val _screen = MutableStateFlow<Screen>(Screen.Camera())
    val screen = _screen.asStateFlow()

    private val _settings = MutableStateFlow(store.load())
    val settings = _settings.asStateFlow()

    private val _connectionTest = MutableStateFlow<ConnectionTest?>(null)
    val connectionTest = _connectionTest.asStateFlow()

    val speech = speaker.state

    private val deviceRecognizer = DeviceRecognizer(app)

    init {
        if (_settings.value.source == Source.DEVICE) {
            viewModelScope.launch { deviceRecognizer.warmUp() }
        }
    }

    /**
     * TalkBack açıkken durum bilgilerini zaten o okur (ekrandaki canlı bölgeler). Uygulama da
     * konuşursa iki ses üst üste biner; bu yüzden yalnızca TalkBack kapalıyken konuşulur.
     */
    private val talkBackOn get() = accessibility.isTouchExplorationEnabled

    private fun announce(message: String) {
        if (!talkBackOn) speaker.announce(message)
    }

    /** Uzun yönerge yalnızca ilk açılışta; her yeni sayfada tekrarlanmaz. */
    fun onCameraReady() {
        announce(if (instructionsGiven) Messages.CAMERA_READY_SHORT else Messages.CAMERA_READY)
        instructionsGiven = true
    }

    fun onPermissionNeeded() = announce(Messages.PERMISSION_NEEDED)

    fun onPhotoCaptured(file: File) = process(ImageDecoder.createSource(file)) { file.delete() }

    fun onPhotoPicked(uri: Uri) = process(ImageDecoder.createSource(app.contentResolver, uri))

    fun onCaptureFailed() = backToCamera(Messages.CAPTURE_FAILED)

    private fun process(source: ImageDecoder.Source, cleanUp: () -> Unit = {}) {
        work?.cancel()
        _screen.value = Screen.Processing
        announce(Messages.PROCESSING)
        work = viewModelScope.launch {
            val failure = try {
                val image = ImagePreparer.prepare(source)
                val started = SystemClock.elapsedRealtime()
                val result = recognizer().recognize(image)
                showResult(result, SystemClock.elapsedRealtime() - started)
                return@launch
            } catch (e: RecognitionException) {
                Messages.forError(e)
            } catch (e: IOException) {
                Messages.IMAGE_UNREADABLE
            } catch (e: SecurityException) { // seçilen fotoğrafa erişim kalkmış olabilir
                Messages.IMAGE_UNREADABLE
            } finally {
                cleanUp()
            }
            // İptal edilmiş isteğin geç gelen hatası, yeni fotoğrafın sonucunu ezmesin.
            ensureActive()
            backToCamera(failure)
        }
    }

    private fun recognizer(): BrailleRecognizer = with(_settings.value) {
        when (source) {
            Source.DEVICE -> deviceRecognizer
            Source.SERVER -> HttpRecognizer(serverAddress)
            Source.DEMO -> DemoRecognizer()
        }
    }

    private fun showResult(result: RecognitionResult, elapsedMs: Long) {
        speaker.stop()
        speaker.resetPosition()
        _screen.value = Screen.Result(result, elapsedMs)
        if (_settings.value.readAutomatically && !talkBackOn) readFromStart()
    }

    private fun backToCamera(notice: String) {
        _screen.value = Screen.Camera(notice)
        announce(notice)
    }

    fun cancelProcessing() {
        work?.cancel()
        backToCamera(Messages.CANCELLED)
    }

    fun newPhoto() {
        speaker.stop()
        _screen.value = Screen.Camera()
    }

    fun readFromStart() {
        val result = (_screen.value as? Screen.Result)?.result ?: return
        speaker.setRate(_settings.value.speechRate)
        speaker.read(result.text, notice = Messages.noticeFor(result))
    }

    fun toggleReading() {
        val result = (_screen.value as? Screen.Result)?.result ?: return
        val state = speech.value
        when {
            state.isReading -> speaker.stop()
            state.resumeAt == 0 -> readFromStart()
            else -> {
                speaker.setRate(_settings.value.speechRate)
                speaker.read(result.text, from = state.resumeAt)
            }
        }
    }

    fun openSettings() {
        speaker.stop()
        _connectionTest.value = null
        _screen.value = Screen.Settings
    }

    fun updateSettings(change: AppSettings.() -> AppSettings) {
        val old = _settings.value
        val new = old.change()
        _settings.value = new
        store.save(new)
        if (old.serverAddress != new.serverAddress) {
            connectionJob?.cancel()
            _connectionTest.value = null
        }
    }

    fun previewSpeechRate() {
        speaker.setRate(_settings.value.speechRate)
        speaker.announce("Metinler bu hızda okunacak.")
    }

    fun testConnection() {
        connectionJob?.cancel()
        _connectionTest.value = ConnectionTest.Running
        connectionJob = viewModelScope.launch {
            val outcome = try {
                HttpRecognizer(_settings.value.serverAddress).checkHealth()
                ConnectionTest.Done(true, "Sunucuya bağlanıldı.")
            } catch (e: RecognitionException) {
                val message = if (e.kind == RecognitionException.Kind.SERVER_ERROR) {
                    "Sunucu yanıt verdi ama /health adresi hata döndürdü."
                } else {
                    Messages.forError(e)
                }
                ConnectionTest.Done(false, message)
            }
            ensureActive()
            _connectionTest.value = outcome
            announce(outcome.message)
        }
    }

    fun onAppResumed() = speaker.recheckVoice()

    /** Ekran kapanınca ya da başka uygulamaya geçince konuşma sürmesin. */
    fun onAppHidden() = speaker.stop()

    override fun onCleared() = speaker.shutdown()
}
