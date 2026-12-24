package com.brailleokuyucu.app.image

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import com.brailleokuyucu.app.recognition.PreparedImage
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Fotoğrafı modüle gönderilecek biçime getirir: EXIF yönü uygulanmış, uzun kenarı en çok
 * [MAX_SIDE] piksel olan JPEG. Bunun dışında hiçbir iyileştirme yapmaz; ön işleme görüntü
 * işleme modülünün işidir.
 */
object ImagePreparer {
    const val MAX_SIDE = 2400
    private const val JPEG_QUALITY = 92

    suspend fun prepare(source: ImageDecoder.Source): PreparedImage = withContext(Dispatchers.IO) {
        val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val scale = MAX_SIDE.toFloat() / max(info.size.width, info.size.height)
            if (scale < 1f) {
                decoder.setTargetSize(
                    (info.size.width * scale).roundToInt().coerceAtLeast(1),
                    (info.size.height * scale).roundToInt().coerceAtLeast(1),
                )
            }
        }
        try {
            val out = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
            PreparedImage(out.toByteArray(), bitmap.width, bitmap.height)
        } finally {
            bitmap.recycle()
        }
    }
}
