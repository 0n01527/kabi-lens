package com.signswipe.app.adapter.ocr

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Port for v1.5 FR-140: reads the lines of text in a photo. Tests use a fake; the app uses ML Kit. */
fun interface TextReader {
    suspend fun read(bitmap: Bitmap, rotationDegrees: Int): List<String>
}

/**
 * On-device Korean OCR (ML Kit, model bundled in the APK). Nothing leaves the phone: the app has no INTERNET
 * permission, and the photo is only held in memory while it is read.
 */
class MlKitTextReader : TextReader {
    private val client by lazy { TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build()) }

    override suspend fun read(bitmap: Bitmap, rotationDegrees: Int): List<String> = suspendCancellableCoroutine { cont ->
        client.process(InputImage.fromBitmap(bitmap, rotationDegrees))
            .addOnSuccessListener { text -> cont.resume(text.textBlocks.flatMap { b -> b.lines.map { it.text } }) }
            .addOnFailureListener { cont.resumeWithException(it) }
    }
}

/** Loads a picked gallery photo, upright and no larger than [maxSide] px (OCR does not need more, memory does). */
object PhotoLoader {
    fun load(resolver: ContentResolver, uri: Uri, maxSide: Int = 2048): Bitmap? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
                val side = maxOf(info.size.width, info.size.height)
                if (side > maxSide) decoder.setTargetSampleSize((side + maxSide - 1) / maxSide)
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / sample > maxSide) sample *= 2
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }
        }
    }.getOrNull()
}
