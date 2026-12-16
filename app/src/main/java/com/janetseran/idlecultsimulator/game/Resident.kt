package com.janetseran.idlecultsimulator.game

/**
 * Represents an individual town resident with worship progress and sprite layer metadata.
 */
data class Resident(
    val id: String,
    val laneIndex: Int = 0,
    var currentWorship: Double = 0.0,
    var maxWorship: Double = GameConfig.INITIAL_MAX_WORSHIP,
    var isConverted: Boolean = false,

    // Sprite asset layer indices for visual assembly
    val skinVariant: Int = 0,
    val hairVariant: Int = 0,
    val shirtVariant: Int = 0,
    val pantsVariant: Int = 0
) {
    /**
     * Adds worship points to this resident.
     * @return True if this tap caused the resident to convert to a follower.
     */
    fun addWorship(amount: Double): Boolean {
        if (isConverted) return false
        currentWorship += amount
        if (currentWorship >= maxWorship) {
            currentWorship = maxWorship
            isConverted = true
            return true
        }
        return false
    }
}
