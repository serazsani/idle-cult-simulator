package com.janetseran.idlecultsimulator.game

import kotlin.math.pow

enum class QuestType {
    MILESTONE,    // Evaluated based on highest state reached
    ACCUMULATED   // Evaluated based on accumulated counters
}

/**
 * Data class representing a Quest and its level progression.
 */
data class Quest(
    val id: String,
    val name: String,
    val type: QuestType,
    var currentLevel: Int = 1,
    var currentProgress: Double = 0.0
) {
    fun getTargetForLevel(level: Int = currentLevel): Double {
        return when (id) {
            "q_settlement_level" -> (6 + 5 * (level - 1)).toDouble()
            "q_sacrifice" -> (5*(level*(level+1)/2)).toDouble()
            "q_summon" -> if (level <= 1) 1.0 else (5 * (level - 1)).toDouble()
            "q_preachers" -> if (level <= 1) 1.0 else (3 * (level - 1)).toDouble()
            "q_conversion_rate" -> if (level <= 250) (1.0 + (level - 1) / 10.0) * (25.0 * (level * (level + 1) / 2.0)) else 647.5 * 31375.0 * 1.8.pow(level-250) //levels beyond 250 scale exponentially to prevent explosion
            "q_eldritch_points" -> 10.0 * 5.0.pow((level - 1).toDouble())
            "q_daily_chests" -> (5 * level).toDouble()
            else -> 100.0
        }
    }

    val targetForCurrentLevel: Double
        get() = getTargetForLevel(currentLevel)

    val completionRatio: Double
        get() = (currentProgress / targetForCurrentLevel).coerceIn(0.0, 1.0)

}
