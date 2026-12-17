package com.sano.fasting.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KairoMotionTest {

    @Test
    fun quantizePhaseRespectsBoundsAndClampsOutOfRange() {
        assertEquals(0f, quantizePhase(0f, periodMs = 1000), 0.0001f)
        assertEquals(1f, quantizePhase(1f, periodMs = 1000), 0.0001f)
        assertEquals(0f, quantizePhase(-0.25f, periodMs = 1000), 0.0001f)
        assertEquals(1f, quantizePhase(1.75f, periodMs = 1000), 0.0001f)
    }

    @Test
    fun quantizePhaseHas24StepsAt24FpsFor1000MsPeriod() {
        val periodMs = 1000
        val distinctBelowOne = (0 until 1000)
            .map { i -> quantizePhase(i / 1000f, periodMs = periodMs) }
            .distinct()

        assertEquals(24, distinctBelowOne.size)
        assertEquals(0f, quantizePhase(0.5f / 24f, periodMs = periodMs), 0.0001f)
        assertEquals(1f / 24f, quantizePhase(1.0f / 24f, periodMs = periodMs), 0.0001f)
        assertEquals(23f / 24f, quantizePhase(23.5f / 24f, periodMs = periodMs), 0.0001f)
    }

    @Test
    fun quantizePhaseEnforcesMinimum12StepsForShortPeriods() {
        val shortPeriodMs = 200
        val distinctBelowOne = (0 until 1000)
            .map { i -> quantizePhase(i / 1000f, periodMs = shortPeriodMs) }
            .distinct()

        assertEquals(12, distinctBelowOne.size)
        assertEquals(0f, quantizePhase(0.5f / 12f, periodMs = shortPeriodMs), 0.0001f)
        assertEquals(1f / 12f, quantizePhase(1.1f / 12f, periodMs = shortPeriodMs), 0.0001f)
    }

    @Test
    fun quantizePhaseIsMonotonicallyNonDecreasing() {
        var previous = -1f
        for (i in 0..200) {
            val phase = i / 200f
            val quantized = quantizePhase(phase, periodMs = 2600)
            assertTrue("Expected $quantized >= $previous at phase $phase", quantized >= previous)
            previous = quantized
        }
    }

    @Test
    fun quantizeRangeMapsAndClampsWithinMinMax() {
        val min = 0.94f
        val max = 1.06f
        assertEquals(min, quantizeRange(0.80f, min, max, periodMs = 2600), 0.0001f)
        assertEquals(max, quantizeRange(1.20f, min, max, periodMs = 2600), 0.0001f)
        assertEquals(min, quantizeRange(min, min, max, periodMs = 2600), 0.0001f)
        assertEquals(max, quantizeRange(max, min, max, periodMs = 2600), 0.0001f)
    }
}
