package ua.bossly.tools.translit.ocr

import android.net.Uri

/**
 * Abstraction for extracting text from an image URI.
 */
interface TextRecognizer {
    suspend fun recognize(uri: Uri, cropRect: NormalizedRect? = null): OcrResult
}
