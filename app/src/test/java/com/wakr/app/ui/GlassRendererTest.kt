package com.wakr.app.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class GlassRendererTest {
    @Test fun sheetLensKeepsTheDeleteAndLocationCornerRadii() {
        for (radius in listOf(28.dp, 32.dp)) {
            val outline = RoundedCornerShape(topStart = radius, topEnd = radius)
            assertSame(outline, glassSheetShape(outline))
        }
    }

    @Test fun plainRectangleCannotReachTheSheetLens() {
        val fallback = glassSheetShape(RectangleShape)
        assertEquals(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp), fallback)
    }

    @Test fun olderDevicesAndSoftwareRenderingUseMatte() {
        for (api in 26..30) assertEquals(GlassRenderer.MATTE, glassRenderer(api, true))
        for (api in 26..37) assertEquals(GlassRenderer.MATTE, glassRenderer(api, false))
    }

    @Test fun hardwareEffectsRespectPlatformBoundaries() {
        for (api in 31..32) assertEquals(GlassRenderer.BLUR, glassRenderer(api, true))
        for (api in 33..37) assertEquals(GlassRenderer.LENS, glassRenderer(api, true))
    }
}
