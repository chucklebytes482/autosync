package runee.`fun`.autosync

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Test
import runee.`fun`.autosync.ui.theme.DarkBackground
import runee.`fun`.autosync.ui.theme.DarkError
import runee.`fun`.autosync.ui.theme.DarkPrimary
import runee.`fun`.autosync.ui.theme.GeistFamily
import runee.`fun`.autosync.ui.theme.GeistMonoFamily
import runee.`fun`.autosync.ui.theme.LightBackground
import runee.`fun`.autosync.ui.theme.LightPrimary
import runee.`fun`.autosync.ui.theme.LightSuccess
import runee.`fun`.autosync.ui.theme.LightWarning
import runee.`fun`.autosync.ui.theme.SyncBebasShapes
import runee.`fun`.autosync.ui.theme.SyncBebasTypography

/**
 * Pagar regresi token UI netral monokrom (plan/stddev/06-ui.md §2-4):
 * warna dari brand/tokens.json, tipografi Geist, bentuk tombol 10dp/dialog 24dp.
 */
class ThemeTokenTest {

    @Test
    fun lightTokensMatchBrand() {
        assertEquals(Color(0xFF111827), LightPrimary)
        assertEquals(Color(0xFFFFFFFF), LightBackground)
        assertEquals(Color(0xFF15803D), LightSuccess)
        assertEquals(Color(0xFFB45309), LightWarning)
    }

    @Test
    fun darkTokensMatchBrand() {
        assertEquals(Color(0xFFF3F4F6), DarkPrimary)
        assertEquals(Color(0xFF121417), DarkBackground)
        assertEquals(Color(0xFFF87171), DarkError)
    }

    @Test
    fun typographyUsesGeistScale() {
        assertEquals(GeistFamily, SyncBebasTypography.titleLarge.fontFamily)
        assertEquals(FontWeight.Medium, SyncBebasTypography.titleLarge.fontWeight)
        assertEquals(22.sp, SyncBebasTypography.titleLarge.fontSize)
        assertEquals(GeistFamily, SyncBebasTypography.bodyMedium.fontFamily)
        assertEquals(14.sp, SyncBebasTypography.bodyMedium.fontSize)
        assertEquals(GeistMonoFamily, SyncBebasTypography.labelSmall.fontFamily)
        assertEquals(11.sp, SyncBebasTypography.labelSmall.fontSize)
    }

    @Test
    fun shapesUseButtonAndDialogRadius() {
        assertEquals(RoundedCornerShape(10.dp), SyncBebasShapes.medium)
        assertEquals(RoundedCornerShape(24.dp), SyncBebasShapes.large)
    }

    @Test
    fun guideUrlFromConfig() {
        assertEquals("https://runee.fun/autosync.html", Config.GUIDE_URL)
    }
}
