package com.brailleokuyucu.app

import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.brailleokuyucu.app.ui.AppTheme
import com.brailleokuyucu.app.ui.CameraScreen
import com.brailleokuyucu.app.ui.ProcessingScreen
import com.brailleokuyucu.app.ui.ResultScreen
import com.brailleokuyucu.app.ui.SettingsScreen
import kotlinx.coroutines.flow.MutableSharedFlow

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()
    private val shutterKey = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent { AppTheme { Surface { App() } } }
    }

    @Composable
    private fun App() {
        val screen by viewModel.screen.collectAsStateWithLifecycle()
        val settings by viewModel.settings.collectAsStateWithLifecycle()
        val connectionTest by viewModel.connectionTest.collectAsStateWithLifecycle()
        val speech by viewModel.speech.collectAsStateWithLifecycle()

        // Sayfayı hizalarken ya da dinlerken ekran kararmasın.
        LaunchedEffect(Unit) { window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }

        when (val current = screen) {
            is Screen.Camera -> CameraScreen(
                notice = current.notice,
                shutterKey = shutterKey,
                onReady = viewModel::onCameraReady,
                onPermissionNeeded = viewModel::onPermissionNeeded,
                onCaptured = viewModel::onPhotoCaptured,
                onCaptureFailed = viewModel::onCaptureFailed,
                onPicked = viewModel::onPhotoPicked,
                onOpenSettings = viewModel::openSettings,
            )

            Screen.Processing -> {
                BackHandler(onBack = viewModel::cancelProcessing)
                ProcessingScreen(onCancel = viewModel::cancelProcessing)
            }

            is Screen.Result -> {
                BackHandler(onBack = viewModel::newPhoto)
                ResultScreen(
                    result = current.result,
                    elapsedMs = current.elapsedMs,
                    speech = speech,
                    onToggleReading = viewModel::toggleReading,
                    onReadFromStart = viewModel::readFromStart,
                    onNewPhoto = viewModel::newPhoto,
                    onInstallVoice = ::installVoice,
                )
            }

            Screen.Settings -> {
                BackHandler(onBack = viewModel::newPhoto)
                SettingsScreen(
                    settings = settings,
                    connectionTest = connectionTest,
                    onChange = viewModel::updateSettings,
                    onTestConnection = viewModel::testConnection,
                    onPreviewRate = viewModel::previewSpeechRate,
                    onBack = viewModel::newPhoto,
                )
            }
        }
    }

    private fun installVoice() {
        try {
            startActivity(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA))
        } catch (e: ActivityNotFoundException) {
            startActivity(Intent(android.provider.Settings.ACTION_SETTINGS))
        }
    }

    /** Kamera ekranında ses kısma tuşu deklanşördür; diğer ekranlarda olağan işini yapar. */
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN && viewModel.screen.value is Screen.Camera) {
            if (event.repeatCount == 0) shutterKey.tryEmit(Unit)
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onResume() {
        super.onResume()
        viewModel.onAppResumed()
    }

    override fun onStop() {
        super.onStop()
        viewModel.onAppHidden()
    }
}
