package com.example.idlecultsimulator.game

import kotlin.math.floor
import kotlin.math.pow

/**
 * Handles "Summon the Great One" prestige calculations and Eldritch Points rewards.
 */
object PrestigeSystem {

    const val MIN_TOTAL_CONVERTED_FOR_PRESTIGE: Long = 500L

    /**
     * Calculates Eldritch Points (✦) awarded on prestige based on total converted residents in the current run
     * and Occult Book bonus (+2% additive per book).
     */
    fun calculateEldritchPoints(totalRunConverted: Long, occultBookCount: Int = 0): Long {
        if (totalRunConverted < MIN_TOTAL_CONVERTED_FOR_PRESTIGE) return 0L
        val ratio = totalRunConverted.toDouble() / MIN_TOTAL_CONVERTED_FOR_PRESTIGE.toDouble()
        val basePoints = 1.2 * ratio.pow(0.68)
        val bonusMultiplier = 1.0 + (occultBookCount * 0.02)
        val points = floor(basePoints * bonusMultiplier)
        return points.toLong()
    }

    /**
     * Checks if the player can perform "Summon the Great One".
     */
    fun canPerformPrestige(totalRunConverted: Long): Boolean {
        return totalRunConverted >= MIN_TOTAL_CONVERTED_FOR_PRESTIGE
    }
}
