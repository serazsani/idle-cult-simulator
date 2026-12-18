package com.janetseran.idlecultsimulator.game

/**
 * Data class representing a Commendation feature unlockable with Commendation Points.
 * @property prerequisiteIds List of preceding commendation IDs required to unlock this one (empty for top-level root node).
 */
data class Commendation(
    val id: String,
    val name: String,
    val description: String,
    val cost: Int = 1,
    var isUnlocked: Boolean = false,
    val prerequisiteIds: List<String> = emptyList(),
    val levelCapBonus: Int = 0
)
