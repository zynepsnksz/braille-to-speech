package com.brailleokuyucu.app.recognition

import com.brailleokuyucu.app.recognition.RecognitionException.Kind
import java.io.IOException
import java.net.HttpURLConnection
import java.net.MalformedURLException
import java.net.SocketTimeoutException
import java.net.URL
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Görüntüyü REST ile modüle gönderir. Sözleşme: docs/ENTEGRASYON.md */
class HttpRecognizer(
    private val baseUrl: String,
    private val connectTimeoutMs: Int = 5_000,
    private val readTimeoutMs: Int = 30_000,
) : BrailleRecognizer {

    override suspend fun recognize(image: PreparedImage): RecognitionResult = request("recognize") {
        val boundary = "braille-${UUID.randomUUID()}"
        val head = "--$boundary\r\n" +
            "Content-Disposition: form-data; name=\"image\"; filename=\"page.jpg\"\r\n" +
            "Content-Type: image/jpeg\r\n\r\n"
        val tail = "\r\n--$boundary--\r\n"

        requestMethod = "POST"
        doOutput = true
        setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
        setFixedLengthStreamingMode(head.length + image.jpeg.size + tail.length)
        outputStream.use {
            it.write(head.toByteArray())
            it.write(image.jpeg)
            it.write(tail.toByteArray())
        }
        requireOk()
        RecognitionJson.parse(inputStream.bufferedReader().use { it.readText() })
    }

    /** Ayarlar ekranındaki "Bağlantıyı dene" için. */
    suspend fun checkHealth() = request("health") { requireOk() }

    private fun HttpURLConnection.requireOk() {
        if (responseCode !in 200..299) throw RecognitionException(Kind.SERVER_ERROR)
    }

    private suspend fun <T> request(path: String, block: HttpURLConnection.() -> T): T =
        withContext(Dispatchers.IO) {
            val url = try {
                URL("${normalizeAddress(baseUrl)}/$path")
            } catch (e: MalformedURLException) {
                throw RecognitionException(Kind.BAD_ADDRESS, cause = e)
            }
            if (url.host.isNullOrBlank()) throw RecognitionException(Kind.BAD_ADDRESS)

            var connection: HttpURLConnection? = null
            try {
                connection = url.openConnection() as HttpURLConnection
                connection.connectTimeout = connectTimeoutMs
                connection.readTimeout = readTimeoutMs
                connection.block()
            } catch (e: SocketTimeoutException) {
                throw RecognitionException(Kind.TIMEOUT, cause = e)
            } catch (e: IOException) {
                throw RecognitionException(Kind.NO_CONNECTION, cause = e)
            } catch (e: IllegalArgumentException) { // ör. geçersiz port
                throw RecognitionException(Kind.BAD_ADDRESS, cause = e)
            } finally {
                connection?.disconnect()
            }
        }

    companion object {
        /** "192.168.1.20:8000/" yazılsa da çalışsın. */
        fun normalizeAddress(input: String): String {
            val trimmed = input.trim()
            val full = if (trimmed.isEmpty() || "://" in trimmed) trimmed else "http://$trimmed"
            return full.trimEnd('/')
        }
    }
}
