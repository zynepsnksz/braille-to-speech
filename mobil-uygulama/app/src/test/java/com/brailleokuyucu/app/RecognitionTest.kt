package com.brailleokuyucu.app

import com.brailleokuyucu.app.recognition.DemoRecognizer
import com.brailleokuyucu.app.recognition.HttpRecognizer
import com.brailleokuyucu.app.recognition.PreparedImage
import com.brailleokuyucu.app.recognition.RecognitionException
import com.brailleokuyucu.app.recognition.RecognitionException.Kind
import com.brailleokuyucu.app.recognition.RecognitionJson
import com.brailleokuyucu.app.recognition.RecognitionResult
import com.brailleokuyucu.app.recognition.RecognizedCharacter
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class RecognitionJsonTest {
    private fun failure(body: String) =
        assertThrows(RecognitionException::class.java) { RecognitionJson.parse(body) }

    @Test
    fun `yonergedeki ornek yanit okunur`() {
        val result = RecognitionJson.parse(
            """{"success":true,"text":"Merhaba dünya","confidence":0.94,"characters":[],"message":null}""",
        )
        assertEquals("Merhaba dünya", result.text)
        assertEquals(0.94, result.confidence!!, 0.0)
        assertNull(result.message)
        assertNull(Messages.noticeFor(result))
    }

    @Test
    fun `karakter guvenleri okunur ve dusuk olan isaretlenir`() {
        val result = RecognitionJson.parse(
            """{"success":true,"text":"ışı","characters":[
               {"char":"ı","confidence":0.9},{"char":"ş","confidence":0.3},{"char":"ı"}]}""",
        )
        assertEquals(listOf(1..1), result.uncertainRanges)
        assertNull(result.confidence)
    }

    @Test
    fun `basarisiz yanitta modulun mesaji korunur`() {
        val e = failure("""{"success":false,"text":"","message":"Görüntü bulanık"}""")
        assertEquals(Kind.NOTHING_FOUND, e.kind)
        assertEquals("Görüntü bulanık", Messages.forError(e))
    }

    @Test
    fun `bos metin basari sayilmaz`() {
        assertEquals(Kind.NOTHING_FOUND, failure("""{"success":true,"text":"  "}""").kind)
        assertEquals(Kind.NOTHING_FOUND, failure("""{"success":true,"text":null}""").kind)
    }

    @Test
    fun `bozuk yanit ayirt edilir`() {
        assertEquals(Kind.BAD_RESPONSE, failure("<html>").kind)
        assertEquals(Kind.BAD_RESPONSE, failure("{}").kind)
    }

    @Test
    fun `aralik disi guven yok sayilir`() {
        assertNull(RecognitionJson.parse("""{"success":true,"text":"a","confidence":94}""").confidence)
    }
}

class RecognitionResultTest {
    @Test
    fun `karakterler metinle ortusmuyorsa isaretleme yapilmaz`() {
        val result = RecognitionResult("abc", 0.9, listOf(RecognizedCharacter("x", 0.1)))
        assertTrue(result.uncertainRanges.isEmpty())
    }

    @Test
    fun `modulun atladigi bosluklar ve isaret hucreleri isaretlemeyi kaydirmaz`() {
        val characters = listOf("" to 0.2, "A" to 0.9, "b" to 0.3, "c" to 0.9, "□" to 0.0)
            .map { (char, confidence) -> RecognizedCharacter(char, confidence) }
        val result = RecognitionResult("Ab\nc  □", 0.5, characters)
        assertEquals(listOf(1..1, 6..6), result.uncertainRanges)
        assertTrue(result.copy(text = "Ab\nc  □x").uncertainRanges.isEmpty())
    }

    @Test
    fun `belirsizlik ve ornek mod sesli uyariya girer`() = runBlocking {
        val demo = DemoRecognizer().recognize(PreparedImage(ByteArray(0), 1, 1))
        val notice = Messages.noticeFor(demo)!!
        assertTrue(notice.startsWith("Örnek sonuç"))
        assertTrue("1 karakterden emin olunamadı" in notice)
        assertEquals("k", demo.text.substring(demo.uncertainRanges.single()))
    }

    @Test
    fun `dusuk genel guven uyari uretir`() {
        assertTrue("güvenilir olmayabilir" in Messages.noticeFor(RecognitionResult("a", 0.5))!!)
    }
}

class HttpRecognizerTest {
    private val image = PreparedImage(byteArrayOf(-1, -40, 7, 7, -1, -39), 1, 1)

    private fun withServer(block: suspend (MockWebServer, HttpRecognizer) -> Unit) {
        MockWebServer().use { server ->
            server.start()
            val recognizer = HttpRecognizer("${server.hostName}:${server.port}/", 1_000, 500)
            runBlocking { block(server, recognizer) }
        }
    }

    private suspend fun failureOf(block: suspend () -> Unit): Kind = try {
        block()
        throw AssertionError("hata bekleniyordu")
    } catch (e: RecognitionException) {
        e.kind
    }

    @Test
    fun `gorsel sozlesmedeki gibi gonderilir`() = withServer { server, recognizer ->
        server.enqueue(MockResponse().setBody("""{"success":true,"text":"ağaç"}"""))
        assertEquals("ağaç", recognizer.recognize(image).text)

        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/recognize", request.path)
        val boundary = request.getHeader("Content-Type")!!.substringAfter("boundary=")
        val body = request.body.readByteArray().toString(Charsets.ISO_8859_1)
        val jpeg = image.jpeg.toString(Charsets.ISO_8859_1)
        assertEquals(
            "--$boundary\r\nContent-Disposition: form-data; name=\"image\"; filename=\"page.jpg\"\r\n" +
                "Content-Type: image/jpeg\r\n\r\n$jpeg\r\n--$boundary--\r\n",
            body,
        )
    }

    @Test
    fun `sunucu hatasi`() = withServer { server, recognizer ->
        server.enqueue(MockResponse().setResponseCode(500))
        assertEquals(Kind.SERVER_ERROR, failureOf { recognizer.recognize(image) })
    }

    @Test
    fun `zaman asimi`() = withServer { server, recognizer ->
        server.enqueue(MockResponse().setBody("{}").setHeadersDelay(2, TimeUnit.SECONDS))
        assertEquals(Kind.TIMEOUT, failureOf { recognizer.recognize(image) })
    }

    @Test
    fun `kapali sunucu`() = withServer { server, recognizer ->
        server.shutdown()
        assertEquals(Kind.NO_CONNECTION, failureOf { recognizer.recognize(image) })
    }

    @Test
    fun `hatali adresler`() = runBlocking {
        for (address in listOf("", "http://", "abc://x", "host:port")) {
            assertEquals(address, Kind.BAD_ADDRESS, failureOf { HttpRecognizer(address).checkHealth() })
        }
    }
}
