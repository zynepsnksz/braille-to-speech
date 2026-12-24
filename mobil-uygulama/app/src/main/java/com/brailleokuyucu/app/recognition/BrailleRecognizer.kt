package com.brailleokuyucu.app.recognition

/**
 * Mobil uygulama ile görüntü işleme modülü arasındaki tek sınır.
 *
 * Uygulamanın geri kalanı yalnızca bu arayüzü tanır. Modül sunucuda da çalışsa telefona da
 * gömülse, yeni bir [BrailleRecognizer] yazmak yeterlidir; ekranlar değişmez.
 */
interface BrailleRecognizer {
    /** @throws RecognitionException kullanıcıya anlatılabilecek her hata için */
    suspend fun recognize(image: PreparedImage): RecognitionResult
}

/** Modüle gönderilmeye hazır, dik duran JPEG. */
class PreparedImage(val jpeg: ByteArray, val width: Int, val height: Int)

data class RecognitionResult(
    val text: String,
    /** 0..1 arası; modül bildirmediyse null. */
    val confidence: Double?,
    val characters: List<RecognizedCharacter> = emptyList(),
    val message: String? = null,
    /** Metin gerçek görüntüden değil örnek moddan geldiyse true. */
    val isDemo: Boolean = false,
) {
    /**
     * [text] içinde emin olunamayan karakterlerin konumları. Modül boşlukları ve satır sonlarını
     * listelemez, büyük harf ve sayı işaretlerini boş karakter olarak verir. Bunun dışında liste
     * metinle örtüşmüyorsa yanlış harfi işaretlemektense boş döner.
     */
    val uncertainRanges: List<IntRange> by lazy {
        var offset = 0
        val ranges = mutableListOf<IntRange>()
        for (c in characters) {
            if (c.char.isBlank()) continue
            while (offset < text.length && text[offset].isWhitespace()) offset++
            if (!text.startsWith(c.char, offset)) return@lazy emptyList()
            val range = offset until offset + c.char.length
            offset += c.char.length
            if (c.confidence != null && c.confidence < CHARACTER_THRESHOLD) ranges += range
        }
        if (text.substring(offset).isBlank()) ranges else emptyList()
    }

    val isLowConfidence: Boolean get() = confidence != null && confidence < TEXT_THRESHOLD

    companion object {
        // Başlangıç değerleridir, ölçüme dayanmaz. Zeynep'in test sonuçlarına göre ayarlanmalı.
        const val CHARACTER_THRESHOLD = 0.6
        const val TEXT_THRESHOLD = 0.7
    }
}

data class RecognizedCharacter(val char: String, val confidence: Double?)

class RecognitionException(
    val kind: Kind,
    /** Modülün kendi açıklaması, varsa kullanıcıya olduğu gibi gösterilir. */
    val detail: String? = null,
    cause: Throwable? = null,
) : Exception(detail ?: kind.name, cause) {
    enum class Kind { NOTHING_FOUND, NO_CONNECTION, TIMEOUT, SERVER_ERROR, BAD_RESPONSE, BAD_ADDRESS, MODULE_ERROR }
}
