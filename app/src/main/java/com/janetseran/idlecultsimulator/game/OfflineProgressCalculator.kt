package com.janetseran.idlecultsimulator.game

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
        val preacherProgressSec: Double = 0.0,
        val finalSettlementLevel: Int = 1,
        val finalConvertedFollowers: Long = 0L,
        val finalUnconvertedResidents: Long = 0L,
        val finalTotalResidents: Long = 0L,
        val totalSacrificesPerformed: Long = 0L,
        val finalBonusFollowers: Long = 0L,
        val isAutoSacrificeUnlocked: Boolean = false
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
        initialPreacherProgressSec: Double = 0.0,
        isAutoSacrificeEnabled: Boolean = false,
        initialSettlementLevel: Int = 1,
        highestSettlementLevel: Int = initialSettlementLevel,
        sacrificeMultiplierBonus: Double = 1.0,
        sacrificeMoneyMultiplierBonus: Double = 1.0,
        sacrificeFaithMultiplierBonus: Double = 1.0,
        eldritchSacrificeBonusMultiplier: Double = 1.0,
        rlyehPortalCount: Int = 0,
        worshipReductionPct: Double = 0.0,
        isAutoSacrificeUnlocked: Boolean = false,
        faithToMoney: Double = 0.0,
        moneyToFaith: Double = 0.0
    ): OfflineResult {
        val maxAllowedSec = maxOfflineHours * 3600.0
        val simTime = offlineDurationSec.coerceIn(0.0, maxAllowedSec)

        var currentSettlementLevel = initialSettlementLevel
        var currentTotalResidents = totalSettlementResidents
        var currentMaxWorship = maxWorship
        var currentConverted = initialConvertedFollowers.coerceIn(0L, currentTotalResidents)
        var unconvertedCount = (currentTotalResidents - currentConverted).coerceAtLeast(0L)
        var currentBonusFollowers = bonusFollowersCount
        var totalSacrificesPerformed = 0L

        if (simTime <= 0.0) {
            return OfflineResult(
                addedMoney = 0.0,
                addedFaith = 0.0,
                newlyConvertedFollowers = 0L,
                simulatedTimeSec = 0.0,
                followerProgressSec = initialFollowerProgressSec,
                preacherProgressSec = initialPreacherProgressSec,
                finalSettlementLevel = currentSettlementLevel,
                finalConvertedFollowers = currentConverted,
                finalUnconvertedResidents = unconvertedCount,
                finalTotalResidents = currentTotalResidents,
                totalSacrificesPerformed = 0L,
                finalBonusFollowers = currentBonusFollowers,
                isAutoSacrificeUnlocked = isAutoSacrificeUnlocked
            )
        }

        val effFollowerInterval = followerIntervalSec.coerceAtLeast(GameConfig.MIN_FOLLOWER_INTERVAL_SEC)
        val effPreacherInterval = preacherIntervalSec.coerceAtLeast(GameConfig.MIN_PREACHER_INTERVAL_SEC)

        var totalMoneyGained = 0.0
        var totalFaithGained = 0.0
        var totalNewlyConverted = 0L

        var followerTimer = initialFollowerProgressSec.coerceIn(0.0, effFollowerInterval)
        var preacherTimer = initialPreacherProgressSec.coerceIn(0.0, effPreacherInterval)
        var accumulatedConversionPower = 0.0

        fun computePowerPerTick(currMaxWorship: Double): Double {
            val normalWorshipRatio = if (currMaxWorship > 0.0) (worshipPerTap / currMaxWorship).coerceAtMost(1.0) else 1.0
            val normalPowerPerTick = activePreachers.toDouble() * targetsPerAction * normalWorshipRatio

            val superPreacherWorship = worshipPerTap * (1.0 + activePreachers * superPreacherBonusPerNormal)
            val superWorshipRatio = if (currMaxWorship > 0.0) (superPreacherWorship / currMaxWorship).coerceAtMost(1.0) else 1.0
            val superPowerPerTick = superPreachersCount.toDouble() * superPreacherLanesCount * targetsPerAction * superWorshipRatio

            return normalPowerPerTick + superPowerPerTick
        }

        var powerPerPreacherTick = computePowerPerTick(currentMaxWorship)

        fun tryAutoSacrifice(): Boolean {
            if (isAutoSacrificeUnlocked && isAutoSacrificeEnabled && currentSettlementLevel < highestSettlementLevel && unconvertedCount <= 0L && currentConverted > 0L) {
                val (mReward, fReward) = GameConfig.calculateSacrificeReward(
                    followersCount = currentConverted,
                    settlementLevel = currentSettlementLevel,
                    sacrificeMultiplierBonus = sacrificeMultiplierBonus,
                    sacrificeMoneyMultiplierBonus = sacrificeMoneyMultiplierBonus,
                    sacrificeFaithMultiplierBonus = sacrificeFaithMultiplierBonus,
                    eldritchSacrificeBonusMultiplier = eldritchSacrificeBonusMultiplier
                )
                totalMoneyGained += mReward
                totalFaithGained += fReward

                val portalCount = rlyehPortalCount.coerceAtMost(25)
                currentBonusFollowers = kotlin.math.floor(currentConverted * (portalCount * 0.01)).toLong()

                currentSettlementLevel++
                totalSacrificesPerformed++

                currentTotalResidents = GameConfig.calculateMaxResidents(currentSettlementLevel)
                currentMaxWorship = GameConfig.calculateMaxWorship(currentSettlementLevel, worshipReductionPct)

                currentConverted = 0L
                unconvertedCount = currentTotalResidents
                accumulatedConversionPower = 0.0
                powerPerPreacherTick = computePowerPerTick(currentMaxWorship)
                return true
            }
            return false
        }

        tryAutoSacrifice()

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

                val totalFollowers = currentConverted + currentBonusFollowers
                if (totalFollowers > 0L) {
                    val (m, f) = BinomialYieldCalculator.calculateYield(
                        followers = totalFollowers,
                        yieldPerFollower = incomePerFollower,
                        globalMultiplier = 1.0
                    )
                    totalMoneyGained += m * moneyMultiplier + faithToMoney * (f * faithMultiplier)
                    totalFaithGained += f * faithMultiplier + moneyToFaith * (m * moneyMultiplier)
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

                tryAutoSacrifice()
            }
        }

        return OfflineResult(
            addedMoney = totalMoneyGained,
            addedFaith = totalFaithGained,
            newlyConvertedFollowers = totalNewlyConverted,
            simulatedTimeSec = simTime,
            followerProgressSec = followerTimer.coerceIn(0.0, effFollowerInterval),
            preacherProgressSec = preacherTimer.coerceIn(0.0, effPreacherInterval),
            finalSettlementLevel = currentSettlementLevel,
            finalConvertedFollowers = currentConverted,
            finalUnconvertedResidents = unconvertedCount,
            finalTotalResidents = currentTotalResidents,
            totalSacrificesPerformed = totalSacrificesPerformed,
            finalBonusFollowers = currentBonusFollowers,
            isAutoSacrificeUnlocked = isAutoSacrificeUnlocked
        )
    }
}
