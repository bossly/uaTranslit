package ua.bossly.tools.translit.ocr

/**
 * Categorized failure reasons for image OCR processing.
 */
enum class OcrErrorReason {
    IMAGE_DECODE_FAILED,
    ENGINE_INIT_FAILED,
    UNEXPECTED
}

/**
 * Result of running OCR on an image URI.
 */
sealed class OcrResult {
    data class Success(val text: String) : OcrResult()
    data object EmptyText : OcrResult()
    data class Error(val reason: OcrErrorReason) : OcrResult()
}
