package com.janetseran.idlecultsimulator.game

/**
 * Data class representing an Achievement in the game.
 * Achievements function like Quests, but are hidden until unlocked.
 * They give a one-time Care Package reward, have no levels, and are visible in the Quests list after unlocking.
 */
data class Achievement(
    val id: String,
    val name: String,
    val description: String,
    val rewardChests: Int,
    var isUnlocked: Boolean = false,
    var unlockedTimestamp: Long = 0L
)
