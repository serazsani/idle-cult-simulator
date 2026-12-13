package com.example.idlecultsimulator.game

/**
 * Calculates earnings and conversions gained while the player was offline.
 */
object OfflineProgressCalculator {

    data class OfflineResult(
        val addedMoney: Double,
        val addedFaith: Double,
        val newlyConvertedFollowers: Long,
        val simulatedTimeSec: Double,
        val followerProgressSec: Double = 0.0,
        val preacherProgressSec: Double = 0.0
    )

    /**
     * Simulates game state updates for the offline duration up to [maxOfflineHours].
     * Uses event-driven step simulation to match online tick logic with exact accuracy.
     */
    fun calculateOfflineProgress(
        offlineDurationSec: Double,
        maxOfflineHours: Double,
        initialFollowers: Long = 0L,
        initialConvertedFollowers: Long = initialFollowers,
        bonusFollowersCount: Long = 0L,
        totalSettlementResidents: Long,
        activePreachers: Int,
        superPreachersCount: Int = 0,
        superPreacherLanesCount: Int = 2,
        superPreacherBonusPerNormal: Double = 0.0,
        preacherIntervalSec: Double,
        worshipPerTap: Double,
        maxWorship: Double,
        followerIntervalSec: Double,
        incomePerFollower: Double,
        moneyMultiplier: Double = 1.0,
        faithMultiplier: Double = 1.0,
        targetsPerAction: Int = 1,
        initialFollowerProgressSec: Double = 0.0,
        initialPreacherProgressSec: Double = 0.0
    ): OfflineResult {
        val maxAllowedSec = maxOfflineHours * 3600.0
        val simTime = offlineDurationSec.coerceIn(0.0, maxAllowedSec)
        if (simTime <= 0.0) {
            return OfflineResult(0.0, 0.0, 0L, 0.0, initialFollowerProgressSec, initialPreacherProgressSec)
        }

        val effFollowerInterval = followerIntervalSec.coerceAtLeast(GameConfig.MIN_FOLLOWER_INTERVAL_SEC)
        val effPreacherInterval = preacherIntervalSec.coerceAtLeast(GameConfig.MIN_PREACHER_INTERVAL_SEC)

        var currentConverted = initialConvertedFollowers.coerceIn(0L, totalSettlementResidents)
        var unconvertedCount = (totalSettlementResidents - currentConverted).coerceAtLeast(0L)

        var totalMoneyGained = 0.0
        var totalFaithGained = 0.0
        var totalNewlyConverted = 0L

        var followerTimer = initialFollowerProgressSec.coerceIn(0.0, effFollowerInterval)
        var preacherTimer = initialPreacherProgressSec.coerceIn(0.0, effPreacherInterval)
        var accumulatedConversionPower = 0.0

        // Calculate conversion power per preacher tick (in fraction of followers converted)
        // 1. Normal Preachers: each converts up to targetsPerAction * min(1.0, worshipPerTap / maxWorship)
        val normalWorshipRatio = if (maxWorship > 0.0) (worshipPerTap / maxWorship).coerceAtMost(1.0) else 1.0
        val normalPowerPerTick = activePreachers.toDouble() * targetsPerAction * normalWorshipRatio

        // 2. Super Preachers: each targets superPreacherLanesCount lanes
        val superPreacherWorship = worshipPerTap * (1.0 + activePreachers * superPreacherBonusPerNormal)
        val superWorshipRatio = if (maxWorship > 0.0) (superPreacherWorship / maxWorship).coerceAtMost(1.0) else 1.0
        val superPowerPerTick = superPreachersCount.toDouble() * superPreacherLanesCount * targetsPerAction * superWorshipRatio

        val powerPerPreacherTick = normalPowerPerTick + superPowerPerTick

        var elapsed = 0.0

        // Event-driven loop stepping precisely to each tick event or simTime end
        while (elapsed < simTime) {
            val timeToNextFollowerTick = effFollowerInterval - followerTimer
            val timeToNextPreacherTick = effPreacherInterval - preacherTimer
            val timeToSimEnd = simTime - elapsed

            val dt = minOf(timeToNextFollowerTick, timeToNextPreacherTick, timeToSimEnd).coerceAtLeast(0.0001)

            elapsed += dt
            followerTimer += dt
            preacherTimer += dt

            // 1. Process Follower Income when follower interval is reached (matches online tick order)
            if (followerTimer >= effFollowerInterval - 1e-9) {
                followerTimer -= effFollowerInterval

                val totalFollowers = currentConverted + bonusFollowersCount
                if (totalFollowers > 0L) {
                    val (m, f) = BinomialYieldCalculator.calculateYield(
                        followers = totalFollowers,
                        yieldPerFollower = incomePerFollower,
                        globalMultiplier = 1.0
                    )
                    totalMoneyGained += m * moneyMultiplier
                    totalFaithGained += f * faithMultiplier
                }
            }

            // 2. Process Preacher Conversions when preacher interval is reached (matches online tick order)
            if ((activePreachers > 0 || superPreachersCount > 0) && preacherTimer >= effPreacherInterval - 1e-9) {
                preacherTimer -= effPreacherInterval

                if (unconvertedCount > 0L && powerPerPreacherTick > 0.0) {
                    accumulatedConversionPower += powerPerPreacherTick
                    val residentsToConvert = accumulatedConversionPower.toLong().coerceAtMost(unconvertedCount)
                    if (residentsToConvert > 0L) {
                        accumulatedConversionPower -= residentsToConvert.toDouble()
                        unconvertedCount -= residentsToConvert
                        currentConverted += residentsToConvert
                        totalNewlyConverted += residentsToConvert
                    }
                }
            }
        }

        return OfflineResult(
            addedMoney = totalMoneyGained,
            addedFaith = totalFaithGained,
            newlyConvertedFollowers = totalNewlyConverted,
            simulatedTimeSec = simTime,
            followerProgressSec = followerTimer.coerceIn(0.0, effFollowerInterval),
            preacherProgressSec = preacherTimer.coerceIn(0.0, effPreacherInterval)
        )
    }
}
