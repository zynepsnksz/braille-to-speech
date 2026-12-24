package com.brailleokuyucu.app.recognition

import android.content.Context
import com.brailleokuyucu.app.recognition.RecognitionException.Kind
import com.chaquo.python.PyException
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * Zeynep'in Python modülünü telefonun içinde çalıştırır; internet gerekmez, fotoğraf cihazdan
 * çıkmaz. Python tarafı: src/main/python/app_bridge.py
 */
class DeviceRecognizer(context: Context) : BrailleRecognizer {
    private val appContext = context.applicationContext

    /** İlk okumayı bekletmemek için Python ve OpenCV'yi önceden yükler. */
    suspend fun warmUp() {
        withContext(worker) { runCatching { bridge() } }
    }

    override suspend fun recognize(image: PreparedImage): RecognitionResult = withContext(worker) {
        ensureActive() // sıradayken iptal edildiyse boşuna çalışmasın
        val json = try {
            bridge().callAttr("read", image.jpeg).toString()
        } catch (e: PyException) {
            throw RecognitionException(Kind.MODULE_ERROR, cause = e)
        }
        RecognitionJson.parse(json)
    }

    private fun bridge() = synchronized(lock) {
        if (!Python.isStarted()) Python.start(AndroidPlatform(appContext))
        Python.getInstance().getModule("app_bridge")
    }

    private companion object {
        val lock = Any()

        /** Python çağrısı yarıda kesilemez; işler aynı anda değil sırayla yürür. */
        @OptIn(ExperimentalCoroutinesApi::class)
        val worker = Dispatchers.Default.limitedParallelism(1)
    }
}
