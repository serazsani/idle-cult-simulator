package com.example.idlecultsimulator.game

/**
 * Calculates earnings and conversions gained while the player was offline.
 */
object OfflineProgressCalculator {

    data class OfflineResult(
        val addedMoney: Double,
        val addedFaith: Double,
        val newlyConvertedFollowers: Long,
        val simulatedTimeSec: Double
    )

    /**
     * Simulates game state updates for the offline duration up to [maxOfflineHours].
     */
    fun calculateOfflineProgress(
        offlineDurationSec: Double,
        maxOfflineHours: Double,
        initialFollowers: Long,
        totalSettlementResidents: Long,
        activePreachers: Int,
        preacherIntervalSec: Double,
        worshipPerTap: Double,
        maxWorship: Double,
        followerIntervalSec: Double,
        incomePerFollower: Double,
        moneyMultiplier: Double = 1.0,
        faithMultiplier: Double = 1.0,
        targetsPerAction: Int = 1
    ): OfflineResult {
        val maxAllowedSec = maxOfflineHours * 3600.0
        val simTime = offlineDurationSec.coerceIn(0.0, maxAllowedSec)
        if (simTime <= 0.0) {
            return OfflineResult(0.0, 0.0, 0L, 0.0)
        }

        var currentFollowers = initialFollowers
        var unconvertedCount = (totalSettlementResidents - initialFollowers).coerceAtLeast(0L)
        var totalMoneyGained = 0.0
        var totalFaithGained = 0.0
        var totalNewlyConverted = 0L

        // Step simulation in 1.0 second intervals for accuracy
        val stepSec = 1.0
        var elapsed = 0.0

        var followerTimer = 0.0
        var preacherTimer = 0.0
        var accumulatedWorship = 0.0

        while (elapsed < simTime) {
            elapsed += stepSec
            followerTimer += stepSec
            preacherTimer += stepSec

            // 1. Process Preacher Conversions
            if (activePreachers > 0 && unconvertedCount > 0L && preacherTimer >= preacherIntervalSec) {
                preacherTimer %= preacherIntervalSec
                val effectivePreachers = activePreachers.toLong()

                // Each preacher adds worship to targetsPerAction residents
                val totalWorshipAdded = effectivePreachers * targetsPerAction * worshipPerTap
                accumulatedWorship += totalWorshipAdded

                val residentsConvertedInTick = (accumulatedWorship / maxWorship).toLong().coerceAtMost(unconvertedCount)

                if (residentsConvertedInTick > 0L) {
                    accumulatedWorship -= (residentsConvertedInTick * maxWorship)
                    unconvertedCount -= residentsConvertedInTick
                    currentFollowers += residentsConvertedInTick
                    totalNewlyConverted += residentsConvertedInTick
                }
            }

            // 2. Process Follower Income
            if (currentFollowers > 0L && followerTimer >= followerIntervalSec) {
                followerTimer %= followerIntervalSec
                val (m, f) = BinomialYieldCalculator.calculateYield(
                    followers = currentFollowers,
                    yieldPerFollower = incomePerFollower,
                    globalMultiplier = 1.0
                )
                totalMoneyGained += m * moneyMultiplier
                totalFaithGained += f * faithMultiplier
            }
        }

        return OfflineResult(
            addedMoney = totalMoneyGained,
            addedFaith = totalFaithGained,
            newlyConvertedFollowers = totalNewlyConverted,
            simulatedTimeSec = simTime
        )
    }
}
