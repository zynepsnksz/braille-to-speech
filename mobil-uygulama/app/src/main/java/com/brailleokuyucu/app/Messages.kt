package com.brailleokuyucu.app

import com.brailleokuyucu.app.recognition.RecognitionException
import com.brailleokuyucu.app.recognition.RecognitionException.Kind
import com.brailleokuyucu.app.recognition.RecognitionResult

/** Hem ekranda gösterilen hem sesli söylenen cümleler. */
object Messages {
    const val CAMERA_READY =
        "Kamera hazır. Telefonu sayfanın yaklaşık bir karış üzerinde düz tutun. " +
            "Çekmek için ekranın altına dokunun ya da ses kısma tuşuna basın."
    const val CAMERA_READY_SHORT = "Kamera hazır."
    const val PERMISSION_NEEDED =
        "Kamera izni gerekiyor. Ekranın altındaki Kameraya izin ver düğmesine dokunun."
    const val PROCESSING = "Fotoğraf alındı, okunuyor."
    const val CANCELLED = "İptal edildi."
    const val IMAGE_UNREADABLE = "Fotoğraf açılamadı. Yeniden deneyin."
    const val CAPTURE_FAILED = "Fotoğraf çekilemedi. Yeniden deneyin."
    const val DEMO = "Örnek sonuç. Fotoğraf okunmadı."

    fun forError(e: RecognitionException): String = when (e.kind) {
        Kind.NOTHING_FOUND -> e.detail
            ?: "Braille yazı bulunamadı. Sayfayı ortalayıp ışığı yandan verin ve yeniden deneyin."
        Kind.NO_CONNECTION ->
            "Sunucuya ulaşılamadı. Telefonun aynı ağda, sunucunun açık olduğunu kontrol edin."
        Kind.TIMEOUT -> "Sunucu zamanında yanıt vermedi. Sunucu adresini ve ağı kontrol edip yeniden deneyin."
        Kind.SERVER_ERROR -> "Sunucu fotoğrafı işlerken hata verdi. Yeniden deneyin."
        Kind.BAD_RESPONSE -> "Sunucudan beklenmeyen bir yanıt geldi."
        Kind.MODULE_ERROR -> "Fotoğraf işlenirken hata oluştu. Yeniden çekmeyi deneyin."
        Kind.BAD_ADDRESS -> "Sunucu adresi eksik ya da hatalı. Ayarlardan düzeltin."
    }

    /** Metinden önce söylenecek uyarı; belirsizlik sessizce geçilmez. */
    fun noticeFor(result: RecognitionResult): String? = buildList {
        if (result.isDemo) add(DEMO)
        if (result.isLowConfidence) add("Dikkat, bu okuma güvenilir olmayabilir.")
        val uncertain = result.uncertainRanges.size
        if (uncertain > 0) add("$uncertain karakterden emin olunamadı.")
        result.message?.let { add(it) }
    }.joinToString(" ").ifEmpty { null }
}
