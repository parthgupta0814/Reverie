package com.parth.reverie.features.rituals.breathing

enum class BreathPhase(
    val label: String,
    val durationSeconds: Int,
    val spokenInstruction: String,
) {
    INHALE("Inhale", 5, "Inhale..."),
    HOLD("Hold", 4, "Hold..."),
    EXHALE("Exhale", 5, "Exhale slowly..."),
    ;
}

data class BreathingPhaseSnapshot(
    val phase: BreathPhase,
    val phaseElapsedSeconds: Float,
    val phaseRemainingSeconds: Int,
    val phaseProgress: Float,
    val scaleFraction: Float,
    val cycleIndex: Int = 0,
) {
    val cycleNumber: Int get() = cycleIndex + 1
}

/**
 * Pure monotonic-time phase calculator for the 5-4-5 breathing cycle.
 * Using elapsed real time guarantees the timer remains accurate even after backgrounding.
 */
object BreathingCycleCalculator {
    const val INHALE_SEC = 5
    const val HOLD_SEC = 4
    const val EXHALE_SEC = 5
    const val TOTAL_CYCLE_SEC = INHALE_SEC + HOLD_SEC + EXHALE_SEC // 14s

    fun snapshotAtElapsedMs(elapsedMs: Long): BreathingPhaseSnapshot {
        val safeMs = elapsedMs.coerceAtLeast(0L)
        val cycleMs = TOTAL_CYCLE_SEC * 1000L
        val cycleIndex = (safeMs / cycleMs).toInt()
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
                    cycleIndex = cycleIndex,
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
                    cycleIndex = cycleIndex,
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
                    cycleIndex = cycleIndex,
                )
            }
        }
    }
}

/**
 * Pure tracker guaranteeing every (cycleIndex, phase) spoken cue triggers exactly once
 * at the true phase transition, never repeats mid-phase, and never fires stale cues after
 * returning from background.
 */
class BreathingPhaseTransitionTracker {
    private var lastCycleIndex: Int = -1
    private var lastPhase: BreathPhase? = null

    fun reset() {
        lastCycleIndex = -1
        lastPhase = null
    }

    /**
     * Updates the tracker to match [snapshot] without emitting a cue (used on lifecycle resume).
     */
    fun syncSilently(snapshot: BreathingPhaseSnapshot) {
        lastCycleIndex = snapshot.cycleIndex
        lastPhase = snapshot.phase
    }

    /**
     * Returns the newly entered [BreathPhase] if this snapshot crosses into a new phase or cycle,
     * otherwise returns null.
     */
    fun onSnapshot(snapshot: BreathingPhaseSnapshot): BreathPhase? {
        if (snapshot.cycleIndex == lastCycleIndex && snapshot.phase == lastPhase) {
            return null
        }
        lastCycleIndex = snapshot.cycleIndex
        lastPhase = snapshot.phase
        return snapshot.phase
    }
}
