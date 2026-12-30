package com.chainhabits.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

/** Warning text has to be readable everywhere it is drawn: 4.5:1, the WCAG AA minimum. */
class ContrastTest {
    @Test
    fun `warning text is readable on cards and on the warning tint`() {
        val pairs =
            listOf(
                LightMosaicColors.warningText to BoneCard,
                LightMosaicColors.warningText to LightMosaicColors.warningSurface,
                DarkMosaicColors.warningText to CharcoalCard,
                DarkMosaicColors.warningText to DarkMosaicColors.warningSurface,
            )
        pairs.forEach { (text, surface) ->
            val ratio = contrast(text, surface)
            assertTrue("$text on $surface is only $ratio", ratio >= AA)
        }
    }

    private fun contrast(
        a: Color,
        b: Color,
    ): Float {
        val (dark, light) = listOf(a.luminance(), b.luminance()).sorted()
        return (light + FLARE) / (dark + FLARE)
    }

    private companion object {
        const val AA = 4.5f
        const val FLARE = 0.05f
    }
}
