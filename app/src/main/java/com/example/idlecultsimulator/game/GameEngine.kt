package com.example.idlecultsimulator.game

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.pow
import kotlin.random.Random

/**
 * Core engine managing game state mutations, ticks, multi-target conversions,
 * preachers, super preachers, upgrades, sacrifice, prestige, and offline progress calculations.
 */
class GameEngine(
    initialLevel: Int = 1
) {
    private val _gameState = MutableStateFlow(createInitialState(initialLevel))
    val gameState: StateFlow<GameState> = _gameState.asStateFlow()

    /**
     * Advances the game loop by [deltaTimeSec].
     * Handles follower income ticks and preacher/super preacher conversion ticks.
     */
    fun tick(deltaTimeSec: Double) {
        if (deltaTimeSec <= 0.0) return

        val currentState = _gameState.value
        val followers = currentState.totalEffectiveFollowers

        // 1. Follower Income Timer
        var newMoney = currentState.money
        var newFaith = currentState.faith
        var newFollowerProgress = currentState.followerIncomeProgressSec + deltaTimeSec
        val followerInterval = currentState.followerTickIntervalSec.coerceAtLeast(GameConfig.MIN_FOLLOWER_INTERVAL_SEC)

        if (followers > 0L && newFollowerProgress >= followerInterval) {
            val ticks = (newFollowerProgress / followerInterval).toInt()
            newFollowerProgress %= followerInterval

            repeat(ticks) {
                val (m, f) = BinomialYieldCalculator.calculateYield(
                    followers = followers,
                    yieldPerFollower = currentState.resourcePerFollower,
                    globalMultiplier = currentState.globalIncomeMultiplier
                )
                newMoney += m * currentState.moneyYieldMultiplier
                newFaith += f * currentState.faithYieldMultiplier
            }
        }

        // 2. Preacher & Super Preacher Conversion Timer
        var newPreacherProgress = currentState.preacherIncomeProgressSec + deltaTimeSec
        val preacherInterval = currentState.preacherTickIntervalSec.coerceAtLeast(GameConfig.MIN_PREACHER_INTERVAL_SEC)
        var currentUnconverted = currentState.unconvertedResidentsCount
        var currentConverted = currentState.convertedFollowersCount
        var currentRunConverted = currentState.totalRunConvertedResidents
        var currentAllTimeConverted = currentState.totalAllTimeConvertedResidents
        var lastConvertedLane = currentState.lastConvertedLane
        val convertedLanesThisTick = mutableListOf<Int>()

        val activePreachers = PreacherManager.getActivePreacherCount(
            unlockedPreachersCount = currentState.unlockedPreachersCount,
            currentSettlementFollowers = currentConverted
        )

        val activeSuperPreachers = currentState.superPreachersCount
        val updatedResidents = currentState.activeResidents.toMutableList()

        if ((activePreachers > 0 || activeSuperPreachers > 0) && currentUnconverted > 0L && newPreacherProgress >= preacherInterval) {
            val preacherTicks = (newPreacherProgress / preacherInterval).toInt()
            newPreacherProgress %= preacherInterval

            repeat(preacherTicks) {
                // A. Normal Preachers (1 lane per preacher, fallback to next available lane if preferred is empty)
                for (preacherIdx in 0 until activePreachers) {
                    if (currentUnconverted <= 0L) break
                    val preferredLane = PreacherManager.getTargetLaneForPreacher(preacherIdx)

                    var targetLane = -1
                    for (lOffset in 0 until 6) {
                        val candidateLane = (preferredLane + lOffset) % 6
                        if (updatedResidents.any { it.laneIndex == candidateLane && !it.isConverted }) {
                            targetLane = candidateLane
                            break
                        }
                    }

                    if (targetLane != -1) {
                        val targetsInLane = updatedResidents.filter { it.laneIndex == targetLane && !it.isConverted }
                            .take(currentState.multiTargetCount)

                        for (resident in targetsInLane) {
                            if (currentUnconverted <= 0L) break
                            val didConvert = resident.addWorship(currentState.worshipPerTap)
                            if (didConvert) {
                                currentUnconverted = (currentUnconverted - 1).coerceAtLeast(0L)
                                currentConverted++
                                currentRunConverted++
                                currentAllTimeConverted++
                                lastConvertedLane = targetLane
                                convertedLanesThisTick.add(targetLane)
                            }
                        }
                    }
                }

                // B. Super Preachers (Multiple lanes per super preacher + bonus per normal preacher)
                val superPreacherWorship = currentState.worshipPerTap * (1.0 + activePreachers * currentState.superPreacherBonusPerNormal)
                for (spIdx in 0 until activeSuperPreachers) {
                    if (currentUnconverted <= 0L) break
                    val laneCountToTarget = currentState.superPreacherLanesCount.coerceIn(2, 6)

                    var targetedLanesCount = 0
                    val preferredStartLane = spIdx % 6
                    for (lOffset in 0 until 6) {
                        if (currentUnconverted <= 0L) break
                        if (targetedLanesCount >= laneCountToTarget) break

                        val targetLane = (preferredStartLane + lOffset) % 6
                        val targetsInLane = updatedResidents.filter { it.laneIndex == targetLane && !it.isConverted }
                            .take(currentState.multiTargetCount)

                        if (targetsInLane.isNotEmpty()) {
                            targetedLanesCount++
                            for (resident in targetsInLane) {
                                if (currentUnconverted <= 0L) break
                                val didConvert = resident.addWorship(superPreacherWorship)
                                if (didConvert) {
                                    currentUnconverted = (currentUnconverted - 1).coerceAtLeast(0L)
                                    currentConverted++
                                    currentRunConverted++
                                    currentAllTimeConverted++
                                    lastConvertedLane = targetLane
                                    convertedLanesThisTick.add(targetLane)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (currentUnconverted <= 0L && updatedResidents.any { !it.isConverted }) {
            val unconvertedLeft = updatedResidents.filter { !it.isConverted }
            for (resident in unconvertedLeft) {
                resident.isConverted = true
                resident.currentWorship = currentState.currentMaxWorship
                convertedLanesThisTick.add(resident.laneIndex)
            }
        }

        // Process converted queue: remove converted residents and append new ones at back of lane if remaining
        processConvertedResidentsQueue(updatedResidents, currentUnconverted, currentState.currentMaxWorship)

        // Update recalculated active preachers
        val finalActivePreachers = PreacherManager.getActivePreacherCount(
            unlockedPreachersCount = currentState.unlockedPreachersCount,
            currentSettlementFollowers = currentConverted
        )

        _gameState.value = currentState.copy(
            money = newMoney,
            faith = newFaith,
            unconvertedResidentsCount = currentUnconverted,
            convertedFollowersCount = currentConverted,
            totalRunConvertedResidents = currentRunConverted,
            totalAllTimeConvertedResidents = currentAllTimeConverted,
            activePreachersCount = finalActivePreachers,
            followerIncomeProgressSec = newFollowerProgress,
            preacherIncomeProgressSec = newPreacherProgress,
            lastConvertedLane = lastConvertedLane,
            lastConvertedLanes = if (convertedLanesThisTick.isNotEmpty()) {
                if (currentUnconverted >= 5L) convertedLanesThisTick.distinct() else convertedLanesThisTick
            } else currentState.lastConvertedLanes,
            conversionEventId = if (convertedLanesThisTick.isNotEmpty()) currentState.conversionEventId + 1 else currentState.conversionEventId,
            activeResidents = updatedResidents
        )
    }

    /**
     * Forcibly converts any remaining unconverted resident sprites in active residents pool
     * and triggers their walk-out animations when the settlement is completely finished.
     */
    fun flushRemainingResidents(): Boolean {
        val currentState = _gameState.value
        val updatedResidents = currentState.activeResidents.toMutableList()
        val unconvertedLeft = updatedResidents.filter { !it.isConverted }
        if (unconvertedLeft.isEmpty()) return false

        val flushedLanes = mutableListOf<Int>()
        for (resident in unconvertedLeft) {
            resident.isConverted = true
            resident.currentWorship = currentState.currentMaxWorship
            flushedLanes.add(resident.laneIndex)
        }

        processConvertedResidentsQueue(updatedResidents, 0L, currentState.currentMaxWorship)

        _gameState.value = currentState.copy(
            activeResidents = updatedResidents,
            lastConvertedLanes = flushedLanes,
            conversionEventId = currentState.conversionEventId + 1
        )
        return true
    }

    /**
     * Taps resident(s) in a specific lane, adding worship points to up to [multiTargetCount] residents.
     */
    fun tapLane(laneIndex: Int) {
        val currentState = _gameState.value
        if (currentState.unconvertedResidentsCount <= 0L) {
            if (currentState.activeResidents.any { !it.isConverted }) {
                flushRemainingResidents()
            }
            return
        }

        val maxCanConvert = currentState.unconvertedResidentsCount.coerceAtMost(currentState.multiTargetCount.toLong()).toInt()
        if (maxCanConvert <= 0) return

        val targets = currentState.activeResidents
            .filter { it.laneIndex == laneIndex && !it.isConverted }
            .take(maxCanConvert)

        if (targets.isEmpty()) return

        var newlyConvertedCount = 0L
        val convertedLanesThisTap = mutableListOf<Int>()
        val updatedResidents = currentState.activeResidents.toMutableList()

        for (resident in targets) {
            val didConvert = resident.addWorship(currentState.worshipPerTap)
            if (didConvert) {
                newlyConvertedCount++
                convertedLanesThisTap.add(laneIndex)
            }
        }

        if (newlyConvertedCount > 0L) {
            val newUnconverted = (currentState.unconvertedResidentsCount - newlyConvertedCount).coerceAtLeast(0L)
            val newConverted = currentState.convertedFollowersCount + newlyConvertedCount
            val newRunConverted = currentState.totalRunConvertedResidents + newlyConvertedCount
            val newAllTimeConverted = currentState.totalAllTimeConvertedResidents + newlyConvertedCount

            if (newUnconverted <= 0L) {
                val unconvertedLeft = updatedResidents.filter { !it.isConverted }
                for (resident in unconvertedLeft) {
                    resident.isConverted = true
                    resident.currentWorship = currentState.currentMaxWorship
                    convertedLanesThisTap.add(resident.laneIndex)
                }
            }

            // Process converted queue: remove converted residents and append new ones at back of lane if remaining
            processConvertedResidentsQueue(updatedResidents, newUnconverted, currentState.currentMaxWorship)

            val updatedActivePreachers = PreacherManager.getActivePreacherCount(
                unlockedPreachersCount = currentState.unlockedPreachersCount,
                currentSettlementFollowers = newConverted
            )

            _gameState.value = currentState.copy(
                unconvertedResidentsCount = newUnconverted,
                convertedFollowersCount = newConverted,
                totalRunConvertedResidents = newRunConverted,
                totalAllTimeConvertedResidents = newAllTimeConverted,
                activePreachersCount = updatedActivePreachers,
                lastConvertedLane = laneIndex,
                lastConvertedLanes = if (newUnconverted >= 5L) listOf(laneIndex) else convertedLanesThisTap,
                conversionEventId = currentState.conversionEventId + 1,
                activeResidents = updatedResidents
            )
        } else {
            _gameState.value = currentState.copy(activeResidents = updatedResidents)
        }
    }

    private fun processConvertedResidentsQueue(
        updatedResidents: MutableList<Resident>,
        currentUnconverted: Long,
        maxWorship: Double
    ) {
        if (currentUnconverted <= 0L) {
            for (resident in updatedResidents) {
                if (!resident.isConverted) {
                    resident.isConverted = true
                    resident.currentWorship = maxWorship
                }
            }
        }

        val allConverted = updatedResidents.filter { it.isConverted }
        if (allConverted.isEmpty()) return

        val convertedList = if (currentUnconverted >= 5L) {
            // When queue is >= 5, only convert/replace the FIRST sprite in each lane per action, resetting extra converted sprites
            val convertedToProcess = mutableListOf<Resident>()
            val lanesHandled = mutableSetOf<Int>()

            for (resident in updatedResidents) {
                if (resident.isConverted) {
                    if (resident.laneIndex !in lanesHandled) {
                        lanesHandled.add(resident.laneIndex)
                        convertedToProcess.add(resident)
                    } else {
                        // Reset extra converted resident in the same lane so its sprite is preserved
                        resident.isConverted = false
                        resident.currentWorship = 0.0
                    }
                }
            }
            convertedToProcess
        } else {
            allConverted
        }

        updatedResidents.removeAll { it.isConverted }

        var unconvertedInList = updatedResidents.count { !it.isConverted }.toLong()

        for (converted in convertedList) {
            if (unconvertedInList < currentUnconverted) {
                updatedResidents.add(
                    Resident(
                        id = "resident_${Random.nextInt(100000, 999999)}",
                        laneIndex = converted.laneIndex,
                        maxWorship = maxWorship,
                        skinVariant = Random.nextInt(0, 5),
                        hairVariant = Random.nextInt(0, 5),
                        shirtVariant = Random.nextInt(0, 6),
                        pantsVariant = Random.nextInt(0, 5)
                    )
                )
                unconvertedInList++
            }
        }
    }

    /**
     * Taps the first available lane with unconverted residents.
     */
    fun tapFirstUnconvertedResident() {
        val currentState = _gameState.value
        val target = currentState.activeResidents.firstOrNull { !it.isConverted }
        if (target != null) {
            tapLane(target.laneIndex)
        }
    }

    /**
     * Unlocks the next preacher for free if available.
     */
    fun unlockNextPreacher(): Boolean {
        val currentState = _gameState.value
        val newUnlocked = currentState.unlockedPreachersCount + 1
        val newActive = PreacherManager.getActivePreacherCount(newUnlocked, currentState.convertedFollowersCount)

        _gameState.value = currentState.copy(
            unlockedPreachersCount = newUnlocked,
            activePreachersCount = newActive
        )
        return true
    }

    /**
     * Purchases an upgrade using Money ($), Faith (✧), or Eldritch Points (✦).
     */
    fun buyUpgrade(upgradeId: String): Boolean {
        val currentState = _gameState.value
        val upgrade = currentState.upgrades.find { it.id == upgradeId } ?: return false
        if (upgrade.isMaxed) return false

        val cost = currentState.getUpgradeCost(upgrade)

        when (upgrade.category) {
            UpgradeCategory.WORLDLY -> {
                if (currentState.money < cost) return false
                _gameState.value = currentState.copy(money = currentState.money - cost)
            }
            UpgradeCategory.SUPERNATURAL -> {
                if (currentState.faith < cost) return false
                _gameState.value = currentState.copy(faith = currentState.faith - cost)
            }
            UpgradeCategory.ELDRITCH -> {
                val eCost = cost.toLong()
                if (currentState.eldritchPoints < eCost) return false
                _gameState.value = currentState.copy(eldritchPoints = currentState.eldritchPoints - eCost)
            }
        }

        upgrade.buyNextLevel()
        recalculateUpgradeEffects()
        return true
    }

    /**
     * Consumes 1 Care Package (chest).
     * Has a 2% chance to award 2 new Care Packages, otherwise awards +1 to a random eligible non-chest item.
     */
    fun openChest(): Boolean {
        val currentState = _gameState.value
        val items = currentState.compoundItems.map { it.copy() }
        val chestItem = items.find { it.id == "chest" } ?: return false

        if (chestItem.count <= 0) return false

        chestItem.count--

        val isJackpot = Random.nextDouble() < 0.02
        if (isJackpot) {
            chestItem.count += 2
        } else {
            val eligibleItems = items.filter { it.id != "chest" && !it.isMaxed }
            if (eligibleItems.isNotEmpty()) {
                val selected = eligibleItems[Random.nextInt(eligibleItems.size)]
                selected.count++
            } else {
                chestItem.count++
            }
        }

        _gameState.value = currentState.copy(compoundItems = items)
        recalculateUpgradeEffects()
        return true
    }

    /**
     * Sacrifices current settlement (Soft Reset).
     * Grants Money & Faith rewards, advances level, and generates new resident pool.
     */
    fun sacrificeSettlement(): Boolean {
        val currentState = _gameState.value
        if (!currentState.canSacrifice) return false

        val currentFollowers = currentState.convertedFollowersCount
        val currentLevel = currentState.settlementLevel

        val (moneyReward, faithReward) = GameConfig.calculateSacrificeReward(
            followersCount = currentFollowers,
            settlementLevel = currentLevel,
            sacrificeMultiplierBonus = currentState.sacrificeMultiplierBonus
        )

        // R'lyeh Portal bonus follower retention (1% per portal up to max 25%)
        val portalCount = currentState.rlyehPortalCount.coerceAtMost(25)
        val bonusFollowers = kotlin.math.floor(currentFollowers * (portalCount * 0.01)).toLong()

        val nextLevel = currentLevel + 1
        val nextStage = SettlementStage.fromLevel(nextLevel)
        val nextTotalResidents = GameConfig.calculateMaxResidents(nextLevel)
        val nextMaxWorship = GameConfig.calculateMaxWorship(nextLevel, currentState.worshipReductionPct)

        val newResidentsPool = generateResidentsPool(
            count = nextTotalResidents,
            maxWorship = nextMaxWorship,
            laneCapacity = currentState.laneCapacity
        )

        val activePreachers = PreacherManager.getActivePreacherCount(
            unlockedPreachersCount = currentState.unlockedPreachersCount,
            currentSettlementFollowers = 0L // Resets to 0
        )

        val newTotalSacrifices = currentState.totalSacrificesCount + 1L

        _gameState.value = currentState.copy(
            settlementLevel = nextLevel,
            stage = nextStage,
            money = currentState.money + moneyReward,
            faith = currentState.faith + faithReward,
            totalResidentsInSettlement = nextTotalResidents,
            unconvertedResidentsCount = nextTotalResidents,
            convertedFollowersCount = 0L,
            bonusFollowersCount = bonusFollowers,
            totalSacrificesCount = newTotalSacrifices,
            currentMaxWorship = nextMaxWorship,
            activePreachersCount = activePreachers,
            followerIncomeProgressSec = 0.0,
            preacherIncomeProgressSec = 0.0,
            activeResidents = newResidentsPool
        )

        return true
    }

    /**
     * Performs "Summon the Great One" (Hard Reset / Prestige).
     * Resets settlement level, money, faith, normal preachers, worldly/supernatural upgrades.
     * Awards Eldritch Points and preserves Eldritch Gift upgrades & Super Preachers.
     */
    fun summonGreatOnePrestige(): Boolean {
        val currentState = _gameState.value
        if (!currentState.canPrestige) return false

        val pointsEarned = currentState.pendingEldritchPointsOnPrestige
        val newEldritchPoints = currentState.eldritchPoints + pointsEarned
        val newTotalSummons = currentState.totalSummonsCount + 1L
        val newTotalEldritchObtained = currentState.totalEldritchPointsObtained + pointsEarned

        // Reset non-eldritch upgrades
        currentState.upgrades.forEach { up ->
            if (up.category != UpgradeCategory.ELDRITCH) {
                up.currentLevel = 0
            }
        }

        val level1TotalResidents = GameConfig.calculateMaxResidents(1)
        val level1MaxWorship = GameConfig.calculateMaxWorship(1, 0.0)

        _gameState.value = GameState(
            settlementLevel = 1,
            stage = SettlementStage.VILLAGE,
            money = 0.0,
            faith = 0.0,
            eldritchPoints = newEldritchPoints,
            totalResidentsInSettlement = level1TotalResidents,
            unconvertedResidentsCount = level1TotalResidents,
            convertedFollowersCount = 0L,
            bonusFollowersCount = 0L,
            totalRunConvertedResidents = 0L,
            totalAllTimeConvertedResidents = currentState.totalAllTimeConvertedResidents,
            unlockedPreachersCount = 0,
            activePreachersCount = 0,
            currentMaxWorship = level1MaxWorship,
            upgrades = currentState.upgrades,
            compoundItems = currentState.compoundItems,
            quests = currentState.quests,
            totalSacrificesCount = currentState.totalSacrificesCount,
            totalSummonsCount = newTotalSummons,
            totalEldritchPointsObtained = newTotalEldritchObtained,
            totalDailyChestsClaimed = currentState.totalDailyChestsClaimed,
            lastDailyRewardClaimedTimestamp = currentState.lastDailyRewardClaimedTimestamp,
            activeResidents = generateResidentsPool(level1TotalResidents, level1MaxWorship, GameConfig.INITIAL_LANE_CAPACITY)
        )

        recalculateUpgradeEffects()
        return true
    }

    /**
     * Applies offline progress calculations up to max offline hours cap.
     */
    fun applyOfflineProgress(offlineDurationSec: Double) {
        val currentState = _gameState.value
        val result = OfflineProgressCalculator.calculateOfflineProgress(
            offlineDurationSec = offlineDurationSec,
            maxOfflineHours = currentState.maxOfflineHours,
            initialFollowers = currentState.totalEffectiveFollowers,
            totalSettlementResidents = currentState.totalResidentsInSettlement,
            activePreachers = currentState.activePreachersCount,
            preacherIntervalSec = currentState.preacherTickIntervalSec,
            worshipPerTap = currentState.worshipPerTap,
            maxWorship = currentState.currentMaxWorship,
            followerIntervalSec = currentState.followerTickIntervalSec,
            incomePerFollower = currentState.resourcePerFollower,
            globalIncomeMultiplier = currentState.globalIncomeMultiplier,
            targetsPerAction = currentState.multiTargetCount
        )

        if (result.simulatedTimeSec <= 0.0) return

        val newMoney = currentState.money + result.addedMoney
        val newFaith = currentState.faith + result.addedFaith
        val newConverted = currentState.convertedFollowersCount + result.newlyConvertedFollowers
        val newUnconverted = (currentState.unconvertedResidentsCount - result.newlyConvertedFollowers).coerceAtLeast(0L)
        val newRunConverted = currentState.totalRunConvertedResidents + result.newlyConvertedFollowers
        val newAllTimeConverted = currentState.totalAllTimeConvertedResidents + result.newlyConvertedFollowers

        val newActivePreachers = PreacherManager.getActivePreacherCount(
            unlockedPreachersCount = currentState.unlockedPreachersCount,
            currentSettlementFollowers = newConverted
        )

        val updatedResidents = currentState.activeResidents.toMutableList()
        val newlyConverted = result.newlyConvertedFollowers

        if (newlyConverted > 0L) {
            var remainingToMark = newlyConverted
            for (resident in updatedResidents) {
                if (remainingToMark <= 0L) break
                if (!resident.isConverted) {
                    resident.isConverted = true
                    resident.currentWorship = resident.maxWorship
                    remainingToMark--
                }
            }
            processConvertedResidentsQueue(updatedResidents, newUnconverted, currentState.currentMaxWorship)
        }

        // Ensure active residents pool does not contain more unconverted residents than newUnconverted
        var unconvertedInPool = updatedResidents.count { !it.isConverted }.toLong()
        if (unconvertedInPool > newUnconverted) {
            val it = updatedResidents.iterator()
            while (it.hasNext() && unconvertedInPool > newUnconverted) {
                val resident = it.next()
                if (!resident.isConverted) {
                    it.remove()
                    unconvertedInPool--
                }
            }
        }

        _gameState.value = currentState.copy(
            money = newMoney,
            faith = newFaith,
            convertedFollowersCount = newConverted,
            unconvertedResidentsCount = newUnconverted,
            totalRunConvertedResidents = newRunConverted,
            totalAllTimeConvertedResidents = newAllTimeConverted,
            activePreachersCount = newActivePreachers,
            activeResidents = updatedResidents
        )
    }

    /**
     * Recalculates stats derived from active upgrades.
     */
    private fun recalculateUpgradeEffects() {
        val currentState = _gameState.value

        var tapPowerBase = GameConfig.INITIAL_WORSHIP_PER_TAP
        var tapPowerMultLevel = 0
        var laneCapBase = GameConfig.INITIAL_LANE_CAPACITY
        var laneCapMultLevel = 0
        var faithYieldMult = 1.0

        var multiTargetBase = GameConfig.INITIAL_MULTI_TARGET_COUNT
        var multiTargetMultLevel = 0
        var worshipRedPct = 0.0
        var moneyYieldMult = 1.0
        var followerInterval = GameConfig.INITIAL_FOLLOWER_INTERVAL_SEC
        var preacherInterval = GameConfig.INITIAL_PREACHER_INTERVAL_SEC
        var sacrificeBonus = 1.0

        var superPreachers = 0
        var superPreacherLanes = 2
        var superPreacherBonusPerNormal = 0.0
        var offlineHours = GameConfig.INITIAL_OFFLINE_TIME_CAP_HOURS
        var globalMultiplier = 1.0
        var compoundUnlocked = false

        for (up in currentState.upgrades) {
            when (up.effectType) {
                // Worldly
                UpgradeEffectType.TAP_WORSHIP_POWER -> tapPowerBase += up.totalEffectValue
                UpgradeEffectType.LANE_CAPACITY -> laneCapBase += up.totalEffectValue.toInt()
                UpgradeEffectType.FAITH_YIELD_MULTIPLIER -> faithYieldMult += up.totalEffectValue

                // Supernatural
                UpgradeEffectType.MULTI_TARGET_PER_TAP -> multiTargetBase += up.totalEffectValue.toInt()
                UpgradeEffectType.WORSHIP_REQUIREMENT_REDUCTION -> worshipRedPct += up.totalEffectValue
                UpgradeEffectType.MONEY_YIELD_MULTIPLIER -> moneyYieldMult += up.totalEffectValue
                UpgradeEffectType.FOLLOWER_INTERVAL_REDUCTION -> followerInterval = (followerInterval - up.totalEffectValue).coerceAtLeast(GameConfig.MIN_FOLLOWER_INTERVAL_SEC)
                UpgradeEffectType.PREACHER_INTERVAL_REDUCTION -> preacherInterval = (preacherInterval - up.totalEffectValue).coerceAtLeast(GameConfig.MIN_PREACHER_INTERVAL_SEC)
                UpgradeEffectType.SACRIFICE_YIELD_MULTIPLIER -> sacrificeBonus += up.totalEffectValue

                // Eldritch
                UpgradeEffectType.TAP_WORSHIP_POWER_MULTIPLIER -> tapPowerMultLevel += up.currentLevel
                UpgradeEffectType.MULTI_TARGET_MULTIPLIER -> multiTargetMultLevel += up.currentLevel
                UpgradeEffectType.LANE_CAPACITY_MULTIPLIER -> laneCapMultLevel += up.currentLevel
                UpgradeEffectType.SUPER_PREACHER_COUNT -> superPreachers += up.totalEffectValue.toInt()
                UpgradeEffectType.SUPER_PREACHER_LANES -> superPreacherLanes += up.totalEffectValue.toInt()
                UpgradeEffectType.SUPER_PREACHER_BONUS_PER_NORMAL -> superPreacherBonusPerNormal += up.totalEffectValue
                UpgradeEffectType.OFFLINE_TIME_CAP_HOURS -> offlineHours = (offlineHours + up.totalEffectValue).coerceAtMost(GameConfig.MAX_OFFLINE_TIME_CAP_HOURS)
                UpgradeEffectType.GLOBAL_INCOME_MULTIPLIER -> globalMultiplier += up.totalEffectValue
                UpgradeEffectType.UNLOCK_COMPOUND -> compoundUnlocked = up.currentLevel >= 1
            }
        }

        val finalWorshipPerTap = tapPowerBase * 2.0.pow(tapPowerMultLevel.toDouble())
        val finalMultiTargetCount = (multiTargetBase * 2.0.pow(multiTargetMultLevel.toDouble())).toInt()
        val finalLaneCapacity = (laneCapBase * 2.0.pow(laneCapMultLevel.toDouble())).toInt()
        val newMaxWorship = GameConfig.calculateMaxWorship(currentState.settlementLevel, worshipRedPct)

        // Apply Cult Merch reduction (-0.01s per merch, up to 20 merch = -0.20s, min floor 0.30s)
        val merchCount = currentState.merchCount.coerceAtMost(20)
        val merchIntervalReduction = merchCount * 0.01
        val finalFollowerInterval = (followerInterval - merchIntervalReduction).coerceAtLeast(0.30)

        _gameState.value = currentState.copy(
            worshipPerTap = finalWorshipPerTap,
            laneCapacity = finalLaneCapacity,
            faithYieldMultiplier = faithYieldMult,
            multiTargetCount = finalMultiTargetCount,
            worshipReductionPct = worshipRedPct,
            moneyYieldMultiplier = moneyYieldMult,
            followerTickIntervalSec = finalFollowerInterval,
            preacherTickIntervalSec = preacherInterval,
            sacrificeMultiplierBonus = sacrificeBonus,
            superPreachersCount = superPreachers,
            superPreacherLanesCount = superPreacherLanes,
            superPreacherBonusPerNormal = superPreacherBonusPerNormal,
            maxOfflineHours = offlineHours,
            globalIncomeMultiplier = globalMultiplier,
            isCompoundUnlocked = compoundUnlocked,
            currentMaxWorship = newMaxWorship
        )
    }

    private fun createInitialState(level: Int): GameState {
        val stage = SettlementStage.fromLevel(level)
        val totalResidents = GameConfig.calculateMaxResidents(level)
        val maxWorship = GameConfig.calculateMaxWorship(level)
        val residentsPool = generateResidentsPool(totalResidents, maxWorship, GameConfig.INITIAL_LANE_CAPACITY)

        return GameState(
            settlementLevel = level,
            stage = stage,
            totalResidentsInSettlement = totalResidents,
            unconvertedResidentsCount = totalResidents,
            convertedFollowersCount = 0L,
            currentMaxWorship = maxWorship,
            activeResidents = residentsPool
        )
    }

    private fun generateResidentsPool(count: Long, maxWorship: Double, laneCapacity: Int): List<Resident> {
        val totalActiveInPool = (laneCapacity * 6).coerceAtLeast(18).coerceAtMost(60)
        val poolSize = count.coerceAtMost(totalActiveInPool.toLong()).toInt()

        return List(poolSize) { index ->
            Resident(
                id = "resident_$index",
                laneIndex = index % 6, // 6 lanes (0..5)
                maxWorship = maxWorship,
                skinVariant = Random.nextInt(0, 5),
                hairVariant = Random.nextInt(0, 5),
                shirtVariant = Random.nextInt(0, 6),
                pantsVariant = Random.nextInt(0, 5)
            )
        }
    }

    /**
     * Claims 1 daily Care Package (chest) and increments daily chests claimed counter if Compound is unlocked.
     */
    fun claimDailyReward(): Boolean {
        val currentState = _gameState.value
        val items = currentState.compoundItems.map { it.copy() }
        val chestItem = items.find { it.id == "chest" } ?: return false

        chestItem.count++
        val newTotalDailyChests = if (currentState.isCompoundUnlocked) {
            currentState.totalDailyChestsClaimed + 1L
        } else {
            currentState.totalDailyChestsClaimed
        }

        _gameState.value = currentState.copy(
            compoundItems = items,
            totalDailyChestsClaimed = newTotalDailyChests,
            lastDailyRewardClaimedTimestamp = System.currentTimeMillis()
        )
        evaluateQuests()
        return true
    }

    /**
     * Evaluates quest progress when Compound is unlocked.
     * Advances quest levels, awards +1 Care Package per level completed, and returns Toast notifications.
     */
    fun evaluateQuests(): List<String> {
        val currentState = _gameState.value
        if (!currentState.isCompoundUnlocked) return emptyList()

        val completedToasts = mutableListOf<String>()
        val updatedQuests = currentState.quests.map { it.copy() }
        var chestAwardedCount = 0

        for (quest in updatedQuests) {
            when (quest.id) {
                "q_settlement_level" -> {
                    quest.currentProgress = currentState.settlementLevel.toDouble()
                }
                "q_sacrifice" -> {
                    quest.currentProgress = currentState.totalSacrificesCount.toDouble()
                }
                "q_summon" -> {
                    quest.currentProgress = currentState.totalSummonsCount.toDouble()
                }
                "q_preachers" -> {
                    quest.currentProgress = currentState.unlockedPreachersCount.toDouble()
                }
                "q_conversion_rate" -> {
                    quest.currentProgress = currentState.worshipPerTap
                }
                "q_eldritch_points" -> {
                    quest.currentProgress = currentState.totalEldritchPointsObtained.toDouble()
                }
                "q_daily_chests" -> {
                    quest.currentProgress = currentState.totalDailyChestsClaimed.toDouble()
                }
            }

            while (quest.currentProgress >= quest.targetForCurrentLevel) {
                val completedLevel = quest.currentLevel
                quest.currentLevel++
                chestAwardedCount++
                completedToasts.add("${quest.name} Level $completedLevel completed!")
            }
        }

        val itemsChanged = updatedQuests != currentState.quests || chestAwardedCount > 0
        if (itemsChanged) {
            val updatedItems = currentState.compoundItems.map { it.copy() }
            val chestItem = updatedItems.find { it.id == "chest" }
            if (chestItem != null && chestAwardedCount > 0) {
                chestItem.count += chestAwardedCount
            }

            _gameState.value = currentState.copy(
                quests = updatedQuests,
                compoundItems = updatedItems
            )
        }

        return completedToasts
    }

    /**
     * Loads a saved state into the engine and recalculates upgrade effects.
     */
    fun loadState(loaded: GameSaveManager.LoadedData) {
        val stage = SettlementStage.fromLevel(loaded.settlementLevel)
        val maxWorship = GameConfig.calculateMaxWorship(loaded.settlementLevel)
        val activeResidentsPool = generateResidentsPoolForRestoredState(
            totalResidents = loaded.totalResidents,
            unconvertedResidents = loaded.unconvertedResidents,
            maxWorship = maxWorship,
            laneCapacity = GameConfig.INITIAL_LANE_CAPACITY
        )

        _gameState.value = GameState(
            settlementLevel = loaded.settlementLevel,
            stage = stage,
            money = loaded.money,
            faith = loaded.faith,
            eldritchPoints = loaded.eldritchPoints,
            totalResidentsInSettlement = loaded.totalResidents,
            unconvertedResidentsCount = loaded.unconvertedResidents,
            convertedFollowersCount = loaded.convertedFollowers,
            bonusFollowersCount = loaded.bonusFollowers,
            totalRunConvertedResidents = loaded.totalRunConverted,
            totalAllTimeConvertedResidents = loaded.totalAllTimeConverted,
            unlockedPreachersCount = loaded.unlockedPreachers,
            activePreachersCount = loaded.unlockedPreachers,
            currentMaxWorship = maxWorship,
            upgrades = loaded.upgrades,
            compoundItems = loaded.compoundItems,
            quests = loaded.quests,
            totalSacrificesCount = loaded.totalSacrifices,
            totalSummonsCount = loaded.totalSummons,
            totalEldritchPointsObtained = loaded.totalEldritchObtained,
            totalDailyChestsClaimed = loaded.totalDailyChestsClaimed,
            lastDailyRewardClaimedTimestamp = loaded.lastDailyRewardClaimedTimestamp,
            activeResidents = activeResidentsPool
        )

        recalculateUpgradeEffects()
    }

    private fun generateResidentsPoolForRestoredState(
        totalResidents: Long,
        unconvertedResidents: Long,
        maxWorship: Double,
        laneCapacity: Int
    ): List<Resident> {
        val totalActiveInPool = (laneCapacity * 6).coerceAtLeast(18).coerceAtMost(60)
        val unconvertedInPool = unconvertedResidents.coerceAtMost(totalActiveInPool.toLong()).toInt()

        return List(unconvertedInPool) { index ->
            Resident(
                id = "resident_$index",
                laneIndex = index % 6,
                maxWorship = maxWorship,
                skinVariant = Random.nextInt(0, 5),
                hairVariant = Random.nextInt(0, 5),
                shirtVariant = Random.nextInt(0, 6),
                pantsVariant = Random.nextInt(0, 5)
            )
        }
    }
}
