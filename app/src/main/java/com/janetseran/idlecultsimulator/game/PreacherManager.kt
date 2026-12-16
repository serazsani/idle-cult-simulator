package com.janetseran.idlecultsimulator.game

import kotlin.math.pow
import kotlin.math.roundToLong

/**
 * Manages Preacher requirement calculations, active preacher tracking, and conversion targeting.
 */
object PreacherManager {

    /**
     * Calculates the required converted followers in the current settlement
     * to unlock the preacher at [preacherIndex] (0-indexed).
     * Formula: round(100 * 1.75^n * (1 - rlyehPortalDiscount))
     */
    fun calculateRequirementForPreacher(
        preacherIndex: Int,
        rlyehPortalCount: Int = 0,
        isBrandNameGearUnlocked: Boolean = false
    ): Long {
        if (preacherIndex < 0) return 0L
        val baseReq = 100.0 * 1.75.pow(preacherIndex.toDouble())
        val discountPct = if (isBrandNameGearUnlocked) {
            (rlyehPortalCount.coerceAtMost(25) * 0.02)
        } else 0.0
        val req = baseReq * (1.0 - discountPct)
        return req.roundToLong()
    }

    /**
     * Determines how many unlocked preachers are currently ACTIVE given the current
     * converted followers count in the settlement. Unlocked preachers remain active
     * across settlement sacrifices (only reset on prestige).
     */
    fun getActivePreacherCount(
        unlockedPreachersCount: Int,
        currentSettlementFollowers: Long
    ): Int {
        return unlockedPreachersCount
    }

    /**
     * Gets target lane index (0..5) for a given preacher index.
     * Preachers 0..5 target lanes 0..5. Preachers 6+ wrap around.
     */
    fun getTargetLaneForPreacher(preacherIndex: Int): Int {
        return preacherIndex % 6
    }
}
