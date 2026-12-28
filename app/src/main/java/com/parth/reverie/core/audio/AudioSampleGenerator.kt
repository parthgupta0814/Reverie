package com.parth.reverie.core.audio

import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

enum class FrequencyPreset(
    val id: String,
    val title: String,
    val subtitle: String,
    val leftHz: Double,
    val rightHz: Double,
    val requiresHeadphones: Boolean,
) {
    HZ_432(
        id = "hz_432",
        title = "432 Hz Tone",
        subtitle = "Soft ambient sine tone for quiet reflection",
        leftHz = 432.0,
        rightHz = 432.0,
        requiresHeadphones = false,
    ),
    HZ_528(
        id = "hz_528",
        title = "528 Hz Tone",
        subtitle = "Clear, warm harmonic tone for calm focus",
        leftHz = 528.0,
        rightHz = 528.0,
        requiresHeadphones = false,
    ),
    BINAURAL_6HZ(
        id = "binaural_6hz",
        title = "6 Hz Binaural Beat",
        subtitle = "200 Hz left / 206 Hz right stereo listening experience",
        leftHz = 200.0,
        rightHz = 206.0,
        requiresHeadphones = true,
    ),
    ;

    val beatDifferenceHz: Double get() = kotlin.math.abs(rightHz - leftHz)
}

/**
 * Pure PCM 16-bit stereo sample generator with phase continuity and smooth envelope ramping
 * to prevent clicks, pops, or clipping.
 */
class AudioSampleGenerator(
    val sampleRate: Int = 44_100,
    private val maxHeadroom: Double = 0.45,
) {
    private var leftPhase: Double = 0.0
    private var rightPhase: Double = 0.0
    private var envelope: Double = 0.0

    fun reset() {
        leftPhase = 0.0
        rightPhase = 0.0
        envelope = 0.0
    }

    /**
     * Generates interleaved stereo PCM 16-bit frames into [output].
     * @param fadeIn if true, smoothly ramps envelope toward [targetGain]; otherwise ramps down to 0.
     * @return current envelope value after generating the buffer.
     */
    fun fillStereoPcm16(
        output: ShortArray,
        leftHz: Double,
        rightHz: Double,
        targetGain: Double,
        fadeIn: Boolean,
        rampDurationMs: Double = 60.0,
    ): Double {
        val frames = output.size / 2
        val leftStep = (2.0 * PI * leftHz) / sampleRate
        val rightStep = (2.0 * PI * rightHz) / sampleRate
        val safeTarget = targetGain.coerceIn(0.0, 1.0) * maxHeadroom
        val rampStep = maxHeadroom / ((sampleRate * rampDurationMs) / 1000.0).coerceAtLeast(1.0)

        for (i in 0 until frames) {
            val goal = if (fadeIn) safeTarget else 0.0
            envelope = when {
                envelope < goal -> (envelope + rampStep).coerceAtMost(goal)
                envelope > goal -> (envelope - rampStep).coerceAtLeast(goal)
                else -> envelope
            }

            val leftSample = (sin(leftPhase) * envelope).coerceIn(-1.0, 1.0)
            val rightSample = (sin(rightPhase) * envelope).coerceIn(-1.0, 1.0)

            output[i * 2] = (leftSample * Short.MAX_VALUE).roundToInt().toShort()
            output[i * 2 + 1] = (rightSample * Short.MAX_VALUE).roundToInt().toShort()

            leftPhase += leftStep
            rightPhase += rightStep
            if (leftPhase >= 2.0 * PI) leftPhase -= 2.0 * PI
            if (rightPhase >= 2.0 * PI) rightPhase -= 2.0 * PI
        }
        return envelope
    }
}
