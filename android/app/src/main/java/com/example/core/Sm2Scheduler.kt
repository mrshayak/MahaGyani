package com.example.core

import kotlin.math.max
import kotlin.math.roundToInt

/**
 * SM-2 Spaced Repetition Scheduler for MahaGyani Revision Bank Flashcards.
 * Quality ratings: 1 = Again, 3 = Hard, 4 = Good, 5 = Easy.
 */
data class Sm2State(
    val easeFactor: Double = 2.5,
    val intervalDays: Int = 0,
    val repetitions: Int = 0,
    val nextReviewEpochMs: Long = 0L,
)

object Sm2Scheduler {
    private const val DAY_MS = 86_400_000L

    fun review(current: Sm2State, quality: Int, nowMs: Long = System.currentTimeMillis()): Sm2State {
        val q = quality.coerceIn(0, 5)
        var ef = current.easeFactor
        var reps = current.repetitions
        val nextInterval: Int

        if (q < 3) {
            reps = 0
            nextInterval = 1
        } else {
            nextInterval = when (reps) {
                0 -> 1
                1 -> 6
                else -> max(1, (current.intervalDays * ef).roundToInt())
            }
            reps += 1
            ef += (0.1 - (5 - q) * (0.08 + (5 - q) * 0.02))
            if (ef < 1.3) ef = 1.3
        }

        val roundedEf = ((ef * 100.0).roundToInt()) / 100.0
        return Sm2State(
            easeFactor = roundedEf,
            intervalDays = nextInterval,
            repetitions = reps,
            nextReviewEpochMs = nowMs + nextInterval * DAY_MS,
        )
    }
}
