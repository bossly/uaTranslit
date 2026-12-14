package ua.bossly.tools.translit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.bossly.tools.translit.ocr.CropBounds
import ua.bossly.tools.translit.ocr.NormalizedRect
import ua.bossly.tools.translit.ocr.TesseractTextRecognizer
import ua.bossly.tools.translit.ocr.computeCropBounds

class OcrUnitTest {

    @Test
    fun isMeaningfulText_rejectsBlankAndNoise() {
        assertFalse(TesseractTextRecognizer.isMeaningfulText(""))
        assertFalse(TesseractTextRecognizer.isMeaningfulText("   \n\t  "))
        assertFalse(TesseractTextRecognizer.isMeaningfulText("... --- ___ !!!"))
    }

    @Test
    fun isMeaningfulText_acceptsUkrainianAndDigits() {
        assertTrue(TesseractTextRecognizer.isMeaningfulText("Привіт, світе!"))
        assertTrue(TesseractTextRecognizer.isMeaningfulText("Ґанок, єнот, їжак, іній"))
        assertTrue(TesseractTextRecognizer.isMeaningfulText("2026"))
    }

    @Test
    fun transliteration_handlesMultilineOcrText() {
        val stream = javaClass.getResourceAsStream("/passport_2010.csv")!!
        val transform = FileTransliteration(stream)
        val ocrInput = "Тарас\nШевченко\nКиїв, 1814"
        val expected = "Taras\nShevchenko\nKyiv, 1814"
        assertEquals(expected, WordTransformation.transform(ocrInput, transform))
    }

    @Test
    fun normalizedRect_isFullImage_detectsFullAndPartial() {
        assertTrue(NormalizedRect(0f, 0f, 1f, 1f).isFullImage())
        assertFalse(NormalizedRect(0.1f, 0.2f, 0.9f, 0.8f).isFullImage())
    }

    @Test
    fun computeCropBounds_mapsAndClampsSafely() {
        val bounds = computeCropBounds(
            imageWidth = 1000,
            imageHeight = 500,
            rect = NormalizedRect(left = 0.1f, top = 0.2f, right = 0.9f, bottom = 0.8f)
        )
        assertEquals(CropBounds(x = 100, y = 100, width = 800, height = 300), bounds)

        val clamped = computeCropBounds(
            imageWidth = 1000,
            imageHeight = 500,
            rect = NormalizedRect(left = -0.5f, top = 0.999f, right = 1.5f, bottom = 1.2f)
        )
        assertEquals(CropBounds(x = 0, y = 499, width = 1000, height = 1), clamped)
    }
}
