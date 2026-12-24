package com.brailleokuyucu.app.speech

data class SpeechChunk(val start: Int, val text: String)

/**
 * Android konuşma motoru tek seferde yaklaşık 4000 karakter kabul eder. Uzun metni cümle, olmazsa
 * boşluk sınırından böler; [SpeechChunk.start] parçanın asıl metindeki yeridir.
 */
fun chunkForSpeech(text: String, from: Int = 0, maxLength: Int = 3_000): List<SpeechChunk> {
    val chunks = mutableListOf<SpeechChunk>()
    var start = from.coerceIn(0, text.length)
    while (start < text.length) {
        val limit = minOf(start + maxLength, text.length)
        val end = if (limit == text.length) limit else {
            val window = text.substring(start, limit)
            val sentence = window.indexOfLast { it in ".!?\n" }
            val space = window.indexOfLast { it.isWhitespace() }
            when {
                sentence > 0 -> start + sentence + 1
                space > 0 -> start + space + 1
                else -> limit
            }
        }
        val part = text.substring(start, end)
        if (part.isNotBlank()) chunks += SpeechChunk(start, part)
        start = end
    }
    return chunks
}
