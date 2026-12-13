package com.kaii.photos

import androidx.compose.ui.unit.IntSize
import com.kaii.photos.helpers.editing.CroppingAspectRatio
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.ObjectInputStream
import java.io.ObjectOutputStream

class CroppingAspectRatioTest {
    private val source = IntSize(1920, 1080)

    @Test
    fun customSelectionsKeepTheEnteredPairAcrossSerialization() {
        val landscape = requireNotNull(CroppingAspectRatio.custom("7", "5", source))
        val portrait = requireNotNull(CroppingAspectRatio.custom("5", "7", source))
        assertNotEquals(landscape, portrait)
        assertEquals(7f / 5f, landscape.ratio, 0f)
        assertEquals(5f / 7f, portrait.ratio, 0f)
        assertNotEquals(landscape, CroppingAspectRatio.custom("14", "10", source))
        assertNotEquals(CroppingAspectRatio.Square, CroppingAspectRatio.custom("1", "1", source))

        val bytes = ByteArrayOutputStream()
        ObjectOutputStream(bytes).use { it.writeObject(portrait) }
        val restored = ObjectInputStream(ByteArrayInputStream(bytes.toByteArray())).use {
            it.readObject() as CroppingAspectRatio
        }
        assertEquals(portrait, restored)
        assertEquals(CroppingAspectRatio.Preset.Custom, restored.preset)
        assertEquals(5, restored.width)
        assertEquals(7, restored.height)
    }

    @Test
    fun customRequiresPositiveWholeNumbersForBothFields() {
        for (invalid in listOf("", " ", "0", "-1", "+1", "1.5", "1e2", "a", "2147483648")) {
            assertNull(CroppingAspectRatio.custom(invalid, "5", source))
            assertNull(CroppingAspectRatio.custom("7", invalid, source))
        }
        assertNull(CroppingAspectRatio.custom("7", "5", IntSize.Zero))
    }

    @Test
    fun onePixelLimitsUseTheQuotientAndOriginalDimensions() {
        assertNotNull(CroppingAspectRatio.custom("3840", "2", source))
        assertNotNull(CroppingAspectRatio.custom("2", "2160", source))
        assertNull(CroppingAspectRatio.custom("3841", "2", source))
        assertNull(CroppingAspectRatio.custom("2", "2161", source))
        assertNotNull(CroppingAspectRatio.custom("2147483647", "2147483647", source))
    }

    @Test
    fun byImageIsSpecificToEachSourceAndRetainsItsPreset() {
        val landscape = requireNotNull(CroppingAspectRatio.ByImage.resolve(source))
        val portrait = requireNotNull(CroppingAspectRatio.ByImage.resolve(IntSize(1080, 1920)))
        assertEquals(CroppingAspectRatio.Preset.ByImage, landscape.preset)
        assertEquals(16f / 9f, landscape.ratio, 0f)
        assertEquals(9f / 16f, portrait.ratio, 0f)
        assertNotEquals(CroppingAspectRatio.SixteenByNine, landscape)
        assertNull(CroppingAspectRatio.ByImage.resolve(IntSize.Zero))
        assertEquals(CroppingAspectRatio.FreeForm, CroppingAspectRatio.FreeForm.resolve(source))
    }
}
