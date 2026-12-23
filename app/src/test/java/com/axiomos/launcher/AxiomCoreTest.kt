package com.axiomos.launcher

import com.axiomos.launcher.nativecore.AxiomRustBridge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AxiomCoreTest {

    @Test
    fun fuzzySearchPrioritizesExactAndPrefix() {
        val exact = AxiomRustBridge.fuzzyScore("settings", "Settings")
        val prefix = AxiomRustBridge.fuzzyScore("set", "Settings")
        val miss = AxiomRustBridge.fuzzyScore("xyzzy", "Settings")
        assertEquals(1000, exact)
        assertTrue(prefix in 700..999)
        assertEquals(0, miss)
    }

    @Test
    fun spotlightMathEvaluatesCleanly() {
        assertEquals(384.0, AxiomRustBridge.evalMath("24 * 16") ?: -1.0, 0.001)
        assertEquals(384.0, AxiomRustBridge.evalMath("24 × 16") ?: -1.0, 0.001)
        assertNull(AxiomRustBridge.evalMath("10 / 0"))
        assertNull(AxiomRustBridge.evalMath("9876543210"))
    }

    @Test
    fun widgetSampleSizeRespectsApi37Cap() {
        val sample = AxiomRustBridge.widgetSampleSize(4000, 3000, 400, 300, 1080, 2400)
        assertTrue(sample >= 4)
    }
}
