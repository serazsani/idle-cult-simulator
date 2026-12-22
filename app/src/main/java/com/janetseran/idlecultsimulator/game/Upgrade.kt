package com.janetseran.idlecultsimulator.game

import kotlin.math.pow

enum class UpgradeCategory {
    WORLDLY,     // Purchased with Money ($)
    SUPERNATURAL, // Purchased with Faith (✧)
    ELDRITCH     // Purchased with Eldritch Points (✦)
}

enum class UpgradeEffectType {
    // Worldly ($)
    TAP_WORSHIP_POWER,             // Increases worship added per tap
    LANE_CAPACITY,                 // Increases max queue size per lane
    FAITH_YIELD_MULTIPLIER,        // Money spent to increase Faith generation
    SACRIFICE_FAITH_YIELD_MULTIPLIER, // Money spent to increase Sacrifice Faith yield
    SLIPPERY_COINS,                // Follower tick double resource chance
    FAITH_TO_MONEY,                // A % of faith generation is added as money income

    // Supernatural (✧)
    MULTI_TARGET_PER_TAP,          // Increases residents converted per tap/action
    WORSHIP_REQUIREMENT_REDUCTION, // Reduces max worship required per resident
    MONEY_YIELD_MULTIPLIER,        // Faith spent to increase Money generation
    FOLLOWER_INTERVAL_REDUCTION,   // Reduces seconds per follower income tick
    PREACHER_INTERVAL_REDUCTION,   // Reduces seconds per preacher conversion tick
    SACRIFICE_YIELD_MULTIPLIER,    // Increases Money/Faith lump-sum payout on sacrifice
    SACRIFICE_MONEY_YIELD_MULTIPLIER, // Faith spent to increase Sacrifice Money yield
    BRING_YOUR_MOM,                // Preacher tick extra conversion chance
    MONEY_TO_FAITH,                // A % of money generation is added as faith income

    // Eldritch Gifts (✦)
    SUPER_PREACHER_COUNT,          // Unlocks Super Preachers (1 to 5 max)
    SUPER_PREACHER_LANES,          // Target lanes for Super Preachers (2 up to 6)
    SUPER_PREACHER_BONUS_PER_NORMAL, // Conversion bonus per normal preacher (+1% per preacher per level)
    OFFLINE_TIME_CAP_HOURS,        // Increases max offline progress cap (hours)
    GLOBAL_INCOME_MULTIPLIER,      // Multiplies all Money & Faith gains
    TAP_WORSHIP_POWER_MULTIPLIER,  // Doubling multiplier for worship added per action (2^level)
    MULTI_TARGET_MULTIPLIER,       // Doubling multiplier for targets affected per action (2^level)
    LANE_CAPACITY_MULTIPLIER,      // Doubling multiplier for lane queue capacity per lane (2^level)
    UNLOCK_COMPOUND,               // Unlocks the Compound tab (single-level)
    PREACHER_BASE_CONVERSION_BONUS, // Increases base conversion rate per preacher & super preacher
    AUTO_SACRIFICE,                // Unlocks auto-sacrifice feature when residents are fully converted
    SACRIFICE_ELDRITCH_RATIO,       // Increases sacrifice Eldritch Point bonus ratio (+0.1% per level)
    CONVERSION_RATE_PER_SETTLEMENT  //Increases final conversion rate based on current settlement level
}

/**
 * Data class representing an upgrade definition and its current level state.
 */
data class Upgrade(
    val id: String,
    val name: String,
    val description: String,
    val category: UpgradeCategory,
    val effectType: UpgradeEffectType,
    val baseCost: Double,
    val costMultiplier: Double = 1.15,
    val effectValuePerLevel: Double,
    val maxLevel: Int = 100,
    var currentLevel: Int = 0
) {
    val currentCost: Double
        get() = baseCost * costMultiplier.pow(currentLevel.toDouble())

    fun getCost(discountMultiplier: Double = 1.0): Double {
        return currentCost * discountMultiplier
    }

    val isMaxed: Boolean
        get() = currentLevel >= maxLevel

    val totalEffectValue: Double
        get() = currentLevel * effectValuePerLevel

    fun buyNextLevel(): Boolean {
        if (isMaxed) return false
        currentLevel++
        return true
    }
}
