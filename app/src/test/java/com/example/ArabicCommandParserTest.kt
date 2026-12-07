package com.example

import com.example.local.ArabicNormalizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArabicCommandParserTest {

    @Test
    fun `extracts wake word and command without space`() {
        val result = ArabicNormalizer.extractWakeAndCommand("ياذكي افتح الوتس")
        assertTrue(result.wakeDetected)
        assertEquals("افتح الوتس", result.commandAfterWake)
    }

    @Test
    fun `extracts wake word and caller check`() {
        val result = ArabicNormalizer.extractWakeAndCommand("يا ذكي من المتصل")
        assertTrue(result.wakeDetected)
        assertEquals("من المتصل", result.commandAfterWake)
    }

    @Test
    fun `normalizes alif maqsura and ta marbuta in call answer command`() {
        val result = ArabicNormalizer.extractWakeAndCommand("ياذكي رد علا المكالمه")
        assertTrue(result.wakeDetected)
        assertEquals("رد علا المكالمه", result.commandAfterWake)
    }

    @Test
    fun `detects wake word alone`() {
        val result = ArabicNormalizer.extractWakeAndCommand("يا ذكي")
        assertTrue(result.wakeDetected)
        assertEquals("", result.commandAfterWake)
    }

    @Test
    fun `ignores unrelated background speech`() {
        val result = ArabicNormalizer.extractWakeAndCommand("مرحبا كيف حالك اليوم")
        assertFalse(result.wakeDetected)
    }
}
