package com.brailleokuyucu.app.recognition

import kotlinx.coroutines.delay

/**
 * Ekranları ve seslendirmeyi göstermek için örnek kaynak. Görüntüye HİÇ bakmaz, her seferinde
 * aynı metni verir; sonuç ekranda ve seslendirmede "örnek" olarak belirtilir.
 */
class DemoRecognizer : BrailleRecognizer {

    override suspend fun recognize(image: PreparedImage): RecognitionResult {
        delay(1_500)
        return RecognitionResult(
            text = TEXT,
            confidence = 0.94,
            characters = TEXT.mapIndexed { i, c ->
                RecognizedCharacter(c.toString(), if (i == UNCERTAIN_INDEX) 0.41 else 0.96)
            },
            isDemo = true,
        )
    }

    companion object {
        const val TEXT = "Merhaba dünya. Bugün hava güneşli, ağaçlar çiçek açtı. " +
            "Işığa doğru yürüyen çocuk, 3 kitap ile eve döndü."

        /** Belirsiz karakterin nasıl gösterildiği görülebilsin diye: "çiçek" kelimesinin k'si. */
        val UNCERTAIN_INDEX = TEXT.indexOf("çiçek") + 4
    }
}
