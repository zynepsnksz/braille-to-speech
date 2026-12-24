package com.brailleokuyucu.app.recognition

import com.brailleokuyucu.app.recognition.RecognitionException.Kind
import org.json.JSONException
import org.json.JSONObject

/** Yönergenin 4. bölümündeki JSON yapısını okur. Sözleşme: docs/ENTEGRASYON.md */
object RecognitionJson {

    fun parse(body: String): RecognitionResult {
        val json = try {
            JSONObject(body)
        } catch (e: JSONException) {
            throw RecognitionException(Kind.BAD_RESPONSE, cause = e)
        }
        val success = json.opt("success") as? Boolean
            ?: throw RecognitionException(Kind.BAD_RESPONSE)
        val message = json.stringOrNull("message")
        val text = json.stringOrNull("text")

        if (!success || text == null) throw RecognitionException(Kind.NOTHING_FOUND, message)

        return RecognitionResult(
            text = text,
            confidence = json.scoreOrNull("confidence"),
            characters = json.characters(),
            message = message,
        )
    }

    private fun JSONObject.characters(): List<RecognizedCharacter> {
        val array = optJSONArray("characters") ?: return emptyList()
        return (0 until array.length()).mapNotNull { i ->
            val item = array.optJSONObject(i) ?: return@mapNotNull null
            val char = item.opt("char") as? String ?: return@mapNotNull null
            RecognizedCharacter(char, item.scoreOrNull("confidence"))
        }
    }

    private fun JSONObject.stringOrNull(key: String): String? =
        (opt(key) as? String)?.takeIf { it.isNotBlank() }

    private fun JSONObject.scoreOrNull(key: String): Double? =
        (opt(key) as? Number)?.toDouble()?.takeIf { it in 0.0..1.0 }
}
