package com.brailleokuyucu.app

import com.brailleokuyucu.app.speech.chunkForSpeech
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeechChunkerTest {
    @Test
    fun `kisa metin bolunmez`() =
        assertEquals(listOf("Merhaba."), chunkForSpeech("Merhaba.").map { it.text })

    @Test
    fun `uzun metin cumleden bolunur ve hicbir sey kaybolmaz`() {
        val text = "Birinci cümle. İkinci cümle biraz uzun! Boşluksuzuzunkelimeboşluksuz son"
        val chunks = chunkForSpeech(text, maxLength = 20)
        assertEquals("Birinci cümle.", chunks.first().text)
        assertEquals(text, chunks.joinToString("") { it.text })
        assertTrue(chunks.all { it.text.length <= 20 })
        chunks.forEach { assertEquals(it.text, text.substring(it.start, it.start + it.text.length)) }
    }

    @Test
    fun `kaldigi yerden devam eder`() {
        val chunk = chunkForSpeech("bir iki üç", from = 4).single()
        assertEquals(4, chunk.start)
        assertEquals("iki üç", chunk.text)
    }

    @Test
    fun `bos metin parca uretmez`() = assertTrue(chunkForSpeech("  \n").isEmpty())
}
