package com.parth.reverie.core.audio

import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Pure PCM 16-bit stereo synthesizer generating an original, seamless, royalty-free
 * meditative ambient soundscape (warm detuned harmonic pad + slow LFO swell + subtle breeze).
 *
 * Uses continuous phase accumulators so it loops indefinitely without clicks or seams,
 * soft fade-in/out envelopes, and strict headroom limiting to prevent clipping.
 */
class AmbientSoundscapeGenerator(
    val sampleRate: Int = 44_100,
    private val maxHeadroom: Double = 0.42,
) {
    // Warm open-fifth / major-ninth harmonic pad frequencies (Hz)
    private data class PadVoice(
        val leftHz: Double,
        val rightHz: Double,
        val weight: Double,
        val lfoHz: Double,
        val lfoPhaseOffset: Double,
    )

    private val voices = listOf(
        // Root C3 (slight stereo warmth)
        PadVoice(130.81, 131.03, 0.34, 1.0 / 23.0, 0.0),
        // Perfect fifth G3
        PadVoice(196.00, 195.74, 0.26, 1.0 / 17.0, 1.4),
        // Soft octave C4
        PadVoice(261.63, 261.96, 0.20, 1.0 / 14.0, 2.7),
        // Ethereal ninth D4
        PadVoice(293.66, 293.30, 0.12, 1.0 / 29.0, 4.1),
        // Gentle shimmer E4
        PadVoice(329.63, 329.95, 0.08, 1.0 / 19.0, 5.2),
    )

    private val leftPhases = DoubleArray(voices.size)
    private val rightPhases = DoubleArray(voices.size)
    private val lfoPhases = DoubleArray(voices.size) { voices[it].lfoPhaseOffset }

    // Deterministic lightweight LCG noise filtered into a soft breeze texture
    private var noiseSeed: Long = 0x5EEDCAFE1234L
    private var breezeLeft: Double = 0.0
    private var breezeRight: Double = 0.0

    // Envelope state (0..1) and smoothed gain state (0..1)
    private var masterEnvelope: Double = 0.0
    private var smoothedGain: Double = 1.0

    fun reset() {
        leftPhases.fill(0.0)
        rightPhases.fill(0.0)
        for (i in voices.indices) {
            lfoPhases[i] = voices[i].lfoPhaseOffset
        }
        noiseSeed = 0x5EEDCAFE1234L
        breezeLeft = 0.0
        breezeRight = 0.0
        masterEnvelope = 0.0
        smoothedGain = 1.0
    }

    /**
     * Fills [output] with interleaved stereo 16-bit PCM frames.
     *
     * @param targetGain normalized gain (0f..1f) including user volume and ducking multiplier.
     * @param fadeIn true to swell master envelope smoothly toward 1.0; false to fade smoothly to 0.0.
     * @param fadeDurationMs duration of master fade-in/fade-out (default 2500 ms for gentle transitions).
     * @param gainSmoothingMs smoothing time constant for volume/ducking ramps (default 200 ms).
     * @return current master envelope value after writing the buffer.
     */
    fun fillStereoPcm16(
        output: ShortArray,
        targetGain: Float,
        fadeIn: Boolean,
        fadeDurationMs: Double = DEFAULT_FADE_DURATION_MS,
        gainSmoothingMs: Double = 220.0,
    ): Double {
        val frames = output.size / 2
        val twoPi = 2.0 * PI
        val invSampleRate = 1.0 / sampleRate
        val safeTargetGain = targetGain.toDouble().coerceIn(0.0, 1.0)
        val envStep = 1.0 / ((sampleRate * fadeDurationMs) / 1000.0).coerceAtLeast(1.0)
        val gainStep = 1.0 / ((sampleRate * gainSmoothingMs) / 1000.0).coerceAtLeast(1.0)

        for (i in 0 until frames) {
            // Master session fade-in / fade-out envelope
            masterEnvelope = if (fadeIn) {
                (masterEnvelope + envStep).coerceAtMost(1.0)
            } else {
                (masterEnvelope - envStep).coerceAtLeast(0.0)
            }

            // Smooth cosine-shaped gain curve (sounds noticeably warmer & gentler than raw linear)
            val shapedEnvelope = 0.5 - 0.5 * kotlin.math.cos(masterEnvelope * PI)

            // Smooth dynamic volume / ducking changes
            smoothedGain = when {
                smoothedGain < safeTargetGain -> (smoothedGain + gainStep).coerceAtMost(safeTargetGain)
                smoothedGain > safeTargetGain -> (smoothedGain - gainStep).coerceAtLeast(safeTargetGain)
                else -> safeTargetGain
            }

            var leftMix = 0.0
            var rightMix = 0.0

            for (v in voices.indices) {
                val voice = voices[v]
                // Organic breathing LFO swelling between 0.55 and 1.0
                val lfo = 0.775 + 0.225 * sin(lfoPhases[v])
                val w = voice.weight * lfo

                // Subtle 2nd harmonic warmth (very gentle 0.10 blend)
                val lSample = sin(leftPhases[v]) + 0.10 * sin(leftPhases[v] * 2.0)
                val rSample = sin(rightPhases[v]) + 0.10 * sin(rightPhases[v] * 2.0)

                leftMix += lSample * w
                rightMix += rSample * w

                leftPhases[v] += twoPi * voice.leftHz * invSampleRate
                rightPhases[v] += twoPi * voice.rightHz * invSampleRate
                lfoPhases[v] += twoPi * voice.lfoHz * invSampleRate

                if (leftPhases[v] >= twoPi) leftPhases[v] -= twoPi
                if (rightPhases[v] >= twoPi) rightPhases[v] -= twoPi
                if (lfoPhases[v] >= twoPi) lfoPhases[v] -= twoPi
            }

            // Very soft low-pass filtered breeze texture
            val whiteL = nextNoise()
            val whiteR = nextNoise()
            breezeLeft += (whiteL - breezeLeft) * 0.006
            breezeRight += (whiteR - breezeRight) * 0.006
            leftMix += breezeLeft * 0.18
            rightMix += breezeRight * 0.18

            val finalScale = shapedEnvelope * smoothedGain * maxHeadroom
            val outL = (leftMix * finalScale).coerceIn(-1.0, 1.0)
            val outR = (rightMix * finalScale).coerceIn(-1.0, 1.0)

            output[i * 2] = (outL * Short.MAX_VALUE).roundToInt().toShort()
            output[i * 2 + 1] = (outR * Short.MAX_VALUE).roundToInt().toShort()
        }
        return masterEnvelope
    }

    private fun nextNoise(): Double {
        noiseSeed = (noiseSeed * 6364136223846793005L + 1442695040888963407L)
        val normalized = ((noiseSeed ushr 16) and 0xFFFFL).toDouble() / 32767.5 - 1.0
        return normalized
    }

    companion object {
        const val DEFAULT_FADE_DURATION_MS: Double = 2_500.0
    }
}
