package com.janetseran.idlecultsimulator.game

/**
 * Data class representing a Compound item.
 */
data class CompoundItem(
    val id: String,
    val name: String,
    val description: String,
    val iconResId: Int,
    var count: Int = 0,
    val maxCount: Int = Int.MAX_VALUE
) {
    val isMaxed: Boolean
        get() = count >= maxCount
}
