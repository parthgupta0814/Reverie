package com.reverie.app.features.rituals.breathing

enum class BreathPhase(val label: String, val durationSeconds: Int) {
    INHALE("Inhale", 4),
    HOLD("Hold", 4),
    EXHALE("Exhale", 6),
    ;
}

data class BreathingPhaseSnapshot(
    val phase: BreathPhase,
    val phaseElapsedSeconds: Float,
    val phaseRemainingSeconds: Int,
    val phaseProgress: Float,
    val scaleFraction: Float,
)

/**
 * Pure monotonic-time phase calculator for the 4-4-6 breathing cycle.
 * Using elapsed real time guarantees the timer remains accurate even after backgrounding.
 */
object BreathingCycleCalculator {
    const val INHALE_SEC = 4
    const val HOLD_SEC = 4
    const val EXHALE_SEC = 6
    const val TOTAL_CYCLE_SEC = INHALE_SEC + HOLD_SEC + EXHALE_SEC // 14s

    fun snapshotAtElapsedMs(elapsedMs: Long): BreathingPhaseSnapshot {
        val safeMs = elapsedMs.coerceAtLeast(0L)
        val cycleMs = TOTAL_CYCLE_SEC * 1000L
        val posMs = safeMs % cycleMs
        val posSec = posMs / 1000f

        return when {
            posSec < INHALE_SEC -> {
                val progress = (posSec / INHALE_SEC).coerceIn(0f, 1f)
                BreathingPhaseSnapshot(
                    phase = BreathPhase.INHALE,
                    phaseElapsedSeconds = posSec,
                    phaseRemainingSeconds = kotlin.math.ceil(INHALE_SEC - posSec).toInt().coerceAtLeast(1),
                    phaseProgress = progress,
                    scaleFraction = 0.55f + (0.45f * progress),
                )
            }
            posSec < INHALE_SEC + HOLD_SEC -> {
                val holdElapsed = posSec - INHALE_SEC
                val progress = (holdElapsed / HOLD_SEC).coerceIn(0f, 1f)
                BreathingPhaseSnapshot(
                    phase = BreathPhase.HOLD,
                    phaseElapsedSeconds = holdElapsed,
                    phaseRemainingSeconds = kotlin.math.ceil(HOLD_SEC - holdElapsed).toInt().coerceAtLeast(1),
                    phaseProgress = progress,
                    scaleFraction = 1.0f,
                )
            }
            else -> {
                val exhaleElapsed = posSec - (INHALE_SEC + HOLD_SEC)
                val progress = (exhaleElapsed / EXHALE_SEC).coerceIn(0f, 1f)
                BreathingPhaseSnapshot(
                    phase = BreathPhase.EXHALE,
                    phaseElapsedSeconds = exhaleElapsed,
                    phaseRemainingSeconds = kotlin.math.ceil(EXHALE_SEC - exhaleElapsed).toInt().coerceAtLeast(1),
                    phaseProgress = progress,
                    scaleFraction = 1.0f - (0.45f * progress),
                )
            }
        }
    }
}
