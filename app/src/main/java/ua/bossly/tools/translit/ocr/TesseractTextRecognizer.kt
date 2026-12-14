package ua.bossly.tools.translit.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.util.Log
import com.googlecode.tesseract.android.TessBaseAPI
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Offline Ukrainian Cyrillic OCR implementation backed by Tesseract4Android.
 */
class TesseractTextRecognizer(context: Context) : TextRecognizer {

    private val appContext = context.applicationContext

    override suspend fun recognize(uri: Uri, cropRect: NormalizedRect?): OcrResult = withContext(Dispatchers.IO) {
        val dataPath = try {
            ensureTessData()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to prepare tessdata", e)
            return@withContext OcrResult.Error(OcrErrorReason.ENGINE_INIT_FAILED)
        }

        val decodedBitmap = try {
            decodeScaledBitmap(uri)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to decode image from URI: $uri", e)
            return@withContext OcrResult.Error(OcrErrorReason.IMAGE_DECODE_FAILED)
        }

        if (decodedBitmap.width <= 0 || decodedBitmap.height <= 0) {
            decodedBitmap.recycle()
            return@withContext OcrResult.Error(OcrErrorReason.IMAGE_DECODE_FAILED)
        }

        val bitmap = if (cropRect != null && !cropRect.isFullImage()) {
            val bounds = computeCropBounds(decodedBitmap.width, decodedBitmap.height, cropRect)
            try {
                Bitmap.createBitmap(decodedBitmap, bounds.x, bounds.y, bounds.width, bounds.height)
                    .also { cropped ->
                        if (cropped !== decodedBitmap) {
                            decodedBitmap.recycle()
                        }
                    }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to crop bitmap", e)
                decodedBitmap.recycle()
                return@withContext OcrResult.Error(OcrErrorReason.IMAGE_DECODE_FAILED)
            }
        } else {
            decodedBitmap
        }

        val tessApi = TessBaseAPI()
        try {
            val initialized = tessApi.init(dataPath, LANGUAGE)
            if (!initialized) {
                Log.e(TAG, "TessBaseAPI.init failed for language $LANGUAGE")
                return@withContext OcrResult.Error(OcrErrorReason.ENGINE_INIT_FAILED)
            }

            tessApi.pageSegMode = TessBaseAPI.PageSegMode.PSM_AUTO
            tessApi.setImage(bitmap)

            val rawText = tessApi.utF8Text.orEmpty().trim()
            if (!isMeaningfulText(rawText)) {
                OcrResult.EmptyText
            } else {
                OcrResult.Success(rawText)
            }
        } catch (e: Exception) {
            Log.e(TAG, "OCR processing failed", e)
            OcrResult.Error(OcrErrorReason.UNEXPECTED)
        } finally {
            tessApi.recycle()
            bitmap.recycle()
        }
    }

    private suspend fun ensureTessData(): String = tessDataMutex.withLock {
        val baseDir = appContext.filesDir
        val tessDir = File(baseDir, TESSDATA_DIR)
        if (!tessDir.exists() && !tessDir.mkdirs()) {
            throw IllegalStateException("Unable to create tessdata directory: ${tessDir.absolutePath}")
        }

        val targetFile = File(tessDir, TRAINED_DATA_FILE)
        if (!targetFile.exists() || targetFile.length() == 0L) {
            val tempFile = File(tessDir, "$TRAINED_DATA_FILE.tmp")
            appContext.assets.open("$TESSDATA_DIR/$TRAINED_DATA_FILE").use { input ->
                tempFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            if (!tempFile.renameTo(targetFile)) {
                tempFile.delete()
                throw IllegalStateException("Unable to finalize traineddata file")
            }
        }
        baseDir.absolutePath
    }

    private fun decodeScaledBitmap(uri: Uri): Bitmap {
        val source = ImageDecoder.createSource(appContext.contentResolver, uri)
        return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val maxDim = max(info.size.width, info.size.height)
            if (maxDim > MAX_IMAGE_DIMENSION) {
                val scale = MAX_IMAGE_DIMENSION.toFloat() / maxDim.toFloat()
                decoder.setTargetSize(
                    (info.size.width * scale).roundToInt().coerceAtLeast(1),
                    (info.size.height * scale).roundToInt().coerceAtLeast(1)
                )
            }
        }
    }

    companion object {
        private const val TAG = "TesseractTextRecognizer"
        private const val TESSDATA_DIR = "tessdata"
        private const val LANGUAGE = "ukr"
        private const val TRAINED_DATA_FILE = "$LANGUAGE.traineddata"
        private const val MAX_IMAGE_DIMENSION = 2048
        private val tessDataMutex = Mutex()

        internal fun isMeaningfulText(text: String): Boolean =
            text.isNotBlank() && text.any { it.isLetterOrDigit() }
    }
}
