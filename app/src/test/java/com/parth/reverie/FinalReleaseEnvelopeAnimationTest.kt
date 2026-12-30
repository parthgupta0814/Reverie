package com.parth.reverie

import com.parth.reverie.features.timecapsule.components.EnvelopeGeometryCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FinalReleaseEnvelopeAnimationTest {

    @Test
    fun flapMovesBehindLetterRightAtHingeLineWithoutJumpOrClipping() {
        val screenSizes = listOf(
            300f to 184f,
            360f to 224f,
            420f to 238f,
            720f to 420f,
        )
        for ((w, h) in screenSizes) {
            val closed = EnvelopeGeometryCalculator.compute(w, h, 0f)
            assertFalse("Flap must be in front when closed", closed.isFlapBehindLetter)
            assertFalse("Letter should be hidden when sealed", closed.letterVisible)
            assertEquals(1f, closed.sealAlpha, 0.001f)

            val justBeforeHinge = EnvelopeGeometryCalculator.compute(w, h, 0.49f)
            assertFalse(justBeforeHinge.isFlapBehindLetter)
            assertEquals("Wax seal must fade before hinge", 0f, justBeforeHinge.sealAlpha, 0.001f)

            val atHinge = EnvelopeGeometryCalculator.compute(w, h, 0.50f)
            assertTrue("Flap switches behind letter at top hinge", atHinge.isFlapBehindLetter)
            assertEquals("Flap tip must sit flat on top edge at 0.5", atHinge.top, atHinge.flapTipY, 0.5f)
            assertTrue("Letter must be visible once flap clears front", atHinge.letterVisible)

            val openedMid = EnvelopeGeometryCalculator.compute(w, h, 0.78f)
            assertTrue("Flap MUST remain behind letter at 0.78", openedMid.isFlapBehindLetter)
            assertTrue("Letter must be visible at 0.78", openedMid.letterVisible)
            assertTrue("Letter rises above envelope top lip", openedMid.sheetTop < openedMid.top)

            val fullyOpen = EnvelopeGeometryCalculator.compute(w, h, 1.0f)
            assertTrue("Flap MUST remain behind letter when fully open", fullyOpen.isFlapBehindLetter)
            assertTrue("Flap tip stays inside canvas top bound", fullyOpen.flapTipY >= 4f)
            assertTrue("Letter stays inside canvas top bound", fullyOpen.sheetTop >= 4f)
            assertTrue("Envelope bottom stays inside canvas bound", fullyOpen.bottom <= h + 0.5f)
            assertTrue("Letter emerges above envelope top lip", fullyOpen.sheetTop < fullyOpen.top)
            assertTrue("Letter stays lower than open flap tip for readable layering", fullyOpen.sheetTop > fullyOpen.flapTipY)
            assertTrue("Letter is higher when open than at mid-open", fullyOpen.sheetTop < openedMid.sheetTop)
        }
    }

    @Test
    fun openProgressIsClampedSafely() {
        val below = EnvelopeGeometryCalculator.compute(360f, 224f, -0.5f)
        val zero = EnvelopeGeometryCalculator.compute(360f, 224f, 0f)
        assertEquals(zero, below)

        val above = EnvelopeGeometryCalculator.compute(360f, 224f, 1.8f)
        val one = EnvelopeGeometryCalculator.compute(360f, 224f, 1f)
        assertEquals(one, above)
    }

    @Test
    fun letterEmergesMonotonicallyFromTuckedToRevealed() {
        val progressSteps = listOf(0.55f, 0.60f, 0.70f, 0.85f, 0.92f, 1.0f)
        val tops = progressSteps.map { EnvelopeGeometryCalculator.compute(360f, 224f, it).sheetTop }
        for (i in 0 until tops.size - 1) {
            assertTrue("Expected letter to rise monotonically at step $i (${tops[i]} -> ${tops[i + 1]})", tops[i + 1] <= tops[i])
        }
    }
}
