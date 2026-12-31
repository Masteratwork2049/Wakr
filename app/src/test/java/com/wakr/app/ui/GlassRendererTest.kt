package com.wakr.app.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class GlassRendererTest {
    @Test fun olderDevicesAndSoftwareRenderingUseMatte() {
        for (api in 26..30) assertEquals(GlassRenderer.MATTE, glassRenderer(api, true))
        for (api in 26..37) assertEquals(GlassRenderer.MATTE, glassRenderer(api, false))
    }

    @Test fun hardwareEffectsRespectPlatformBoundaries() {
        for (api in 31..32) assertEquals(GlassRenderer.BLUR, glassRenderer(api, true))
        for (api in 33..37) assertEquals(GlassRenderer.LENS, glassRenderer(api, true))
    }
}
