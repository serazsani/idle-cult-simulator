package com.janetseran.idlecultsimulator.game

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.pow
import kotlin.math.roundToLong
import kotlin.random.Random

/**
 * Core engine managing game state mutations, ticks, multi-target conversions,
 * preachers, super preachers, upgrades, sacrifice, prestige, and offline progress calculations.
 */
class GameEngine(
    initialLevel: Int = 1,
    initialTutorialStep: Int = 6
) {
    private val _gameState = MutableStateFlow(createInitialState(initialLevel, initialTutorialStep))
    val gameState: StateFlow<GameState> = _gameState.asStateFlow()

    /**
     * Advances the game loop by [deltaTimeSec].
     * Handles follower income ticks and preacher/super preacher conversion ticks.
     */
    fun tick(deltaTimeSec: Double) {
        if (deltaTimeSec <= 0.0) return

        val currentState = _gameState.value
        if (currentState.isTutorialPaused) return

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
                    globalMultiplier = 1.0
                )
                val doubleMultiplier = if (currentState.slipperyCoinsChance > 0.0 && Random.nextDouble() < currentState.slipperyCoinsChance) {
                    currentState.slipperyCoinsMultiplier
                } else {
                    1.0
                }
                newMoney += m * currentState.finalMoneyMultiplier * doubleMultiplier + currentState.faithToMoney * (f * currentState.finalFaithMultiplier * doubleMultiplier)
                newFaith += f * currentState.finalFaithMultiplier * doubleMultiplier + currentState.moneyToFaith * (m * currentState.finalMoneyMultiplier * doubleMultiplier)
            }
        }

        // 2. Preacher & Super Preacher Conversion Timer
        var newPreacherProgress = currentState.preacherIncomeProgressSec + deltaTimeSec
        val preacherInterval = currentState.preacherTickIntervalSec.coerceAtLeast(GameConfig.MIN_PREACHER_INTERVAL_SEC)
        val totalResidentsInSettlement = currentState.totalResidentsInSettlement
        var currentUnconverted = currentState.unconvertedResidentsCount
        var currentConverted = currentState.convertedFollowersCount
        var currentRunConverted = currentState.totalRunConvertedResidents
        var currentAllTimeConverted = currentState.totalAllTimeConvertedResidents
        var lastConvertedLane = currentState.lastConvertedLane
        val convertedLanesThisTick = mutableListOf<Int>()
        var convertedEntireSettlementInOneGo = currentState.hasConvertedEntireSettlementInOneGo

        val activePreachers = PreacherManager.getActivePreacherCount(
            unlockedPreachersCount = currentState.unlockedPreachersCount,
            currentSettlementFollowers = currentConverted
        )

        val activeSuperPreachers = currentState.superPreachersCount
        val updatedResidents = currentState.activeResidents.toMutableList()
        val updatedLaneCounts = getOrInitLaneCounts(currentState).toMutableList()

        if ((activePreachers > 0 || activeSuperPreachers > 0) && currentUnconverted > 0L && newPreacherProgress >= preacherInterval) {
            val preacherTicks = (newPreacherProgress / preacherInterval).toInt()
            newPreacherProgress %= preacherInterval

            repeat(preacherTicks) {
                val unconvertedAtStartOfTick = currentUnconverted
                val convertedAtStartOfTick = currentConverted

                // A. Normal Preachers (1 lane per preacher, fallback to next available lane if preferred is empty)
                for (preacherIdx in 0 until activePreachers) {
                    if (currentUnconverted <= 0L) break
                    val preferredLane = PreacherManager.getTargetLaneForPreacher(preacherIdx)

                    var targetLane = -1
                    for (lOffset in 0 until 6) {
                        val candidateLane = (preferredLane + lOffset) % 6
                        if (updatedLaneCounts[candidateLane] > 0L) {
                            targetLane = candidateLane
                            break
                        }
                    }

                    if (targetLane != -1) {
                        val maxCanConvertInLane = updatedLaneCounts[targetLane]
                            .coerceAtMost(currentState.multiTargetCount.toLong())
                            .coerceAtMost(currentUnconverted)
                            .toInt()

                        if (maxCanConvertInLane > 0) {
                            val convertedInThisAction = performLaneConversion(
                                targetLane = targetLane,
                                worshipPower = currentState.worshipPerTap,
                                maxCanConvert = maxCanConvertInLane,
                                currentMaxWorship = currentState.currentMaxWorship,
                                updatedResidents = updatedResidents
                            )

                            if (convertedInThisAction > 0L) {
                                currentUnconverted = (currentUnconverted - convertedInThisAction).coerceAtLeast(0L)
                                currentConverted += convertedInThisAction
                                currentRunConverted += convertedInThisAction
                                currentAllTimeConverted += convertedInThisAction
                                lastConvertedLane = targetLane
                                convertedLanesThisTick.add(targetLane)
                                updatedLaneCounts[targetLane] = (updatedLaneCounts[targetLane] - convertedInThisAction).coerceAtLeast(0L)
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
                        if (updatedLaneCounts[targetLane] > 0L) {
                            val maxCanConvertInLane = updatedLaneCounts[targetLane]
                                .coerceAtMost(currentState.multiTargetCount.toLong())
                                .coerceAtMost(currentUnconverted)
                                .toInt()

                            if (maxCanConvertInLane > 0) {
                                targetedLanesCount++
                                val convertedInThisAction = performLaneConversion(
                                    targetLane = targetLane,
                                    worshipPower = superPreacherWorship,
                                    maxCanConvert = maxCanConvertInLane,
                                    currentMaxWorship = currentState.currentMaxWorship,
                                    updatedResidents = updatedResidents
                                )

                                if (convertedInThisAction > 0L) {
                                    currentUnconverted = (currentUnconverted - convertedInThisAction).coerceAtLeast(0L)
                                    currentConverted += convertedInThisAction
                                    currentRunConverted += convertedInThisAction
                                    currentAllTimeConverted += convertedInThisAction
                                    lastConvertedLane = targetLane
                                    convertedLanesThisTick.add(targetLane)
                                    updatedLaneCounts[targetLane] = (updatedLaneCounts[targetLane] - convertedInThisAction).coerceAtLeast(0L)
                                }
                            }
                        }
                    }
                }

                // C. "Bring your mom too!" Extra Conversion Check (from un-queued remaining resident pool)
                val convertedInThisTick = currentConverted - convertedAtStartOfTick
                val unqueuedRemainingPool = (currentUnconverted - updatedLaneCounts.sum()).coerceAtLeast(0L)
                if (convertedInThisTick > 0L && unqueuedRemainingPool > 0L && currentState.bringYourMomChance > 0.0) {
                    if (Random.nextDouble() < currentState.bringYourMomChance) {
                        val extraToConvert = (convertedInThisTick * 0.10).roundToLong().coerceAtLeast(1L).coerceAtMost(unqueuedRemainingPool)
                        if (extraToConvert > 0L) {
                            currentUnconverted = (currentUnconverted - extraToConvert).coerceAtLeast(0L)
                            currentConverted += extraToConvert
                            currentRunConverted += extraToConvert
                            currentAllTimeConverted += extraToConvert
                        }
                    }
                }

                if (totalResidentsInSettlement > 0L && unconvertedAtStartOfTick == totalResidentsInSettlement && currentUnconverted == 0L) {
                    convertedEntireSettlementInOneGo = true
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

        // 3. Lane Replenishment Timer (0.5s cycle)
        var newReplenishmentProgress = currentState.laneReplenishmentProgressSec + deltaTimeSec
        val replenishmentInterval = GameConfig.LANE_REPLENISHMENT_INTERVAL_SEC
        val isReplenishTick = newReplenishmentProgress >= replenishmentInterval || currentUnconverted <= 0L

        val finalReplenishedLaneCounts: List<Long>
        val syncedActiveResidents: List<Resident>

        if (isReplenishTick) {
            if (newReplenishmentProgress >= replenishmentInterval) {
                newReplenishmentProgress %= replenishmentInterval
            }
            finalReplenishedLaneCounts = calculateReplenishedLaneCounts(
                updatedLaneCounts,
                currentUnconverted,
                currentState.laneCapacity.toLong()
            )
            processConvertedResidentsQueue(updatedResidents, currentUnconverted, currentState.currentMaxWorship)
            syncedActiveResidents = syncActiveResidentsPool(updatedResidents, finalReplenishedLaneCounts, currentState.currentMaxWorship, currentState.laneCapacity)
        } else {
            finalReplenishedLaneCounts = updatedLaneCounts
            processConvertedResidentsQueue(updatedResidents, currentUnconverted, currentState.currentMaxWorship)
            syncedActiveResidents = syncActiveResidentsPoolThrottled(updatedResidents, updatedLaneCounts, currentUnconverted, currentState.currentMaxWorship, currentState.laneCapacity)
        }

        // Update recalculated active preachers
        val finalActivePreachers = PreacherManager.getActivePreacherCount(
            unlockedPreachersCount = currentState.unlockedPreachersCount,
            currentSettlementFollowers = currentConverted
        )

        val isStep3Triggered = currentState.tutorialStep == 3 && !currentState.isStep3Active && (newMoney > 0.0 || newFaith > 0.0)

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
            laneReplenishmentProgressSec = newReplenishmentProgress,
            hasConvertedEntireSettlementInOneGo = convertedEntireSettlementInOneGo,
            lastConvertedLane = lastConvertedLane,
            lastConvertedLanes = if (convertedLanesThisTick.isNotEmpty()) {
                if (currentUnconverted >= 5L) convertedLanesThisTick.distinct() else convertedLanesThisTick
            } else currentState.lastConvertedLanes,
            conversionEventId = if (convertedLanesThisTick.isNotEmpty()) currentState.conversionEventId + 1 else currentState.conversionEventId,
            laneResidentsCount = finalReplenishedLaneCounts,
            activeResidents = syncedActiveResidents,
            isStep3Active = isStep3Triggered
        )

        val stateAfterTick = _gameState.value
        if (stateAfterTick.isAutoSacrificeUnlocked && stateAfterTick.isAutoSacrificeActive && stateAfterTick.isBelowFurthestLevel && stateAfterTick.canSacrifice) {
            sacrificeSettlement()
        }
    }

    /**
     * Toggles or sets auto-sacrifice active state.
     */
    fun setAutoSacrificeActive(active: Boolean) {
        _gameState.value = _gameState.value.copy(isAutoSacrificeActive = active)
    }

    /**
     * Forcibly converts any remaining unconverted resident sprites in active residents pool
     * and triggers their walk-out animations when the settlement is completely finished.
     */
    fun flushRemainingResidents(): Boolean {
        val currentState = _gameState.value
        val updatedResidents = currentState.activeResidents.toMutableList()
        val unconvertedLeft = updatedResidents.filter { !it.isConverted }
        if (unconvertedLeft.isEmpty() && currentState.laneResidentsCount.all { it <= 0L }) return false

        val flushedLanes = mutableListOf<Int>()
        for (resident in unconvertedLeft) {
            resident.isConverted = true
            resident.currentWorship = currentState.currentMaxWorship
            flushedLanes.add(resident.laneIndex)
        }

        processConvertedResidentsQueue(updatedResidents, 0L, currentState.currentMaxWorship)

        _gameState.value = currentState.copy(
            laneResidentsCount = listOf(0L, 0L, 0L, 0L, 0L, 0L),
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
        if (currentState.tutorialStep == 1 && laneIndex != 0) return

        if (currentState.unconvertedResidentsCount <= 0L) {
            if (currentState.activeResidents.any { !it.isConverted }) {
                flushRemainingResidents()
            }
            return
        }

        val initialUnconverted = currentState.unconvertedResidentsCount
        val totalResidents = currentState.totalResidentsInSettlement
        val currentLaneCounts = getOrInitLaneCounts(currentState)
        val availableInLane = currentLaneCounts.getOrElse(laneIndex) { 0L }
        if (availableInLane <= 0L) return

        val maxCanConvert = currentState.unconvertedResidentsCount
            .coerceAtMost(currentState.multiTargetCount.toLong())
            .coerceAtMost(availableInLane)
            .toInt()

        if (maxCanConvert <= 0) return

        val updatedResidents = currentState.activeResidents.toMutableList()

        val newlyConvertedCount = performLaneConversion(
            targetLane = laneIndex,
            worshipPower = currentState.worshipPerTap,
            maxCanConvert = maxCanConvert,
            currentMaxWorship = currentState.currentMaxWorship,
            updatedResidents = updatedResidents
        )

        if (newlyConvertedCount > 0L) {
            val convertedLanesThisTap = mutableListOf(laneIndex)
            val newUnconverted = (currentState.unconvertedResidentsCount - newlyConvertedCount).coerceAtLeast(0L)
            val newConverted = currentState.convertedFollowersCount + newlyConvertedCount
            val newRunConverted = currentState.totalRunConvertedResidents + newlyConvertedCount
            val newAllTimeConverted = currentState.totalAllTimeConvertedResidents + newlyConvertedCount

            val updatedLaneCounts = currentLaneCounts.toMutableList()
            updatedLaneCounts[laneIndex] = (updatedLaneCounts[laneIndex] - newlyConvertedCount).coerceAtLeast(0L)

            if (newUnconverted <= 0L) {
                val unconvertedLeft = updatedResidents.filter { !it.isConverted }
                for (resident in unconvertedLeft) {
                    resident.isConverted = true
                    resident.currentWorship = currentState.currentMaxWorship
                    convertedLanesThisTap.add(resident.laneIndex)
                }
            }

            // Process converted queue: remove converted residents
            processConvertedResidentsQueue(updatedResidents, newUnconverted, currentState.currentMaxWorship)
            val syncedActiveResidents = if (newUnconverted <= 0L) {
                syncActiveResidentsPool(updatedResidents, listOf(0L, 0L, 0L, 0L, 0L, 0L), currentState.currentMaxWorship, currentState.laneCapacity)
            } else {
                syncActiveResidentsPoolThrottled(updatedResidents, updatedLaneCounts, newUnconverted, currentState.currentMaxWorship, currentState.laneCapacity)
            }

            val updatedActivePreachers = PreacherManager.getActivePreacherCount(
                unlockedPreachersCount = currentState.unlockedPreachersCount,
                currentSettlementFollowers = newConverted
            )

            val convertedEntireSettlementInOneGo = currentState.hasConvertedEntireSettlementInOneGo ||
                (totalResidents > 0L && initialUnconverted == totalResidents && newUnconverted == 0L)

            val nextTutorialStep = if (currentState.tutorialStep == 1) 2 else currentState.tutorialStep

            _gameState.value = currentState.copy(
                unconvertedResidentsCount = newUnconverted,
                convertedFollowersCount = newConverted,
                totalRunConvertedResidents = newRunConverted,
                totalAllTimeConvertedResidents = newAllTimeConverted,
                activePreachersCount = updatedActivePreachers,
                hasConvertedEntireSettlementInOneGo = convertedEntireSettlementInOneGo,
                lastConvertedLane = laneIndex,
                lastConvertedLanes = if (newUnconverted >= 5L) listOf(laneIndex) else convertedLanesThisTap,
                conversionEventId = currentState.conversionEventId + 1,
                laneResidentsCount = if (newUnconverted <= 0L) listOf(0L, 0L, 0L, 0L, 0L, 0L) else updatedLaneCounts,
                activeResidents = syncedActiveResidents,
                tutorialStep = nextTutorialStep
            )
        } else {
            _gameState.value = currentState.copy(activeResidents = updatedResidents)
        }
    }

    /**
     * Converts or adds worship to residents in [targetLane] up to [maxCanConvert].
     * Uses the mathematical count [maxCanConvert] for total converted followers, while updating
     * the visible resident sprites in [updatedResidents] for animations.
     * @return Number of mathematical residents converted in this action.
     */
    private fun performLaneConversion(
        targetLane: Int,
        worshipPower: Double,
        maxCanConvert: Int,
        currentMaxWorship: Double,
        updatedResidents: MutableList<Resident>
    ): Long {
        if (maxCanConvert <= 0) return 0L

        var frontResident: Resident? = null
        for (i in 0 until updatedResidents.size) {
            val r = updatedResidents[i]
            if (r.laneIndex == targetLane && !r.isConverted) {
                frontResident = r
                break
            }
        }

        val currentWorship = frontResident?.currentWorship ?: 0.0
        val newWorship = currentWorship + worshipPower

        if (newWorship >= currentMaxWorship) {
            if (frontResident != null) {
                frontResident.isConverted = true
                frontResident.currentWorship = currentMaxWorship
                var convertedCount = 1
                for (i in 0 until updatedResidents.size) {
                    if (convertedCount >= maxCanConvert) break
                    val r = updatedResidents[i]
                    if (r.laneIndex == targetLane && !r.isConverted) {
                        r.isConverted = true
                        r.currentWorship = currentMaxWorship
                        convertedCount++
                    }
                }
            }
            return maxCanConvert.toLong()
        } else {
            if (frontResident == null) {
                frontResident = Resident(
                    id = "resident_${Random.nextInt(100000, 999999)}",
                    laneIndex = targetLane,
                    maxWorship = currentMaxWorship,
                    currentWorship = 0.0,
                    skinVariant = Random.nextInt(0, 5),
                    hairVariant = Random.nextInt(0, 5),
                    shirtVariant = Random.nextInt(0, 6),
                    pantsVariant = Random.nextInt(0, 5)
                )
                updatedResidents.add(frontResident)
            }
            frontResident.currentWorship = newWorship
            var updatedCount = 1
            for (i in 0 until updatedResidents.size) {
                if (updatedCount >= maxCanConvert) break
                val r = updatedResidents[i]
                if (r.laneIndex == targetLane && !r.isConverted) {
                    r.currentWorship = newWorship
                    updatedCount++
                }
            }
            return 0L
        }
    }

    private fun getOrInitLaneCounts(currentState: GameState): List<Long> {
        val totalUnconverted = currentState.unconvertedResidentsCount
        if (totalUnconverted <= 0L) {
            return listOf(0L, 0L, 0L, 0L, 0L, 0L)
        }
        val countsFromActive = (0 until 6).map { laneIdx ->
            currentState.activeResidents.count { it.laneIndex == laneIdx && !it.isConverted }.toLong()
        }
        if (countsFromActive.sum() == totalUnconverted) {
            return countsFromActive.map { it.coerceAtMost(currentState.laneCapacity.toLong()) }
        }
        val result = if (currentState.laneResidentsCount.size == 6) {
            val sum = currentState.laneResidentsCount.sum()
            val capacity = currentState.laneCapacity.toLong()
            if (sum == totalUnconverted || (sum >= capacity && sum <= totalUnconverted)) {
                currentState.laneResidentsCount.toMutableList()
            } else {
                calculateReplenishedLaneCounts(
                    currentState.laneResidentsCount,
                    totalUnconverted,
                    currentState.laneCapacity.toLong()
                ).toMutableList()
            }
        } else {
            calculateReplenishedLaneCounts(
                listOf(0L, 0L, 0L, 0L, 0L, 0L),
                totalUnconverted,
                currentState.laneCapacity.toLong()
            ).toMutableList()
        }

        for (i in 0 until 6) {
            if (countsFromActive[i] > result[i]) {
                result[i] = countsFromActive[i].coerceAtMost(currentState.laneCapacity.toLong())
            }
        }
        return result
    }

    private fun calculateReplenishedLaneCounts(
        currentLaneCounts: List<Long>,
        totalUnconverted: Long,
        laneCapacity: Long
    ): List<Long> {
        if (totalUnconverted <= 0L) return listOf(0L, 0L, 0L, 0L, 0L, 0L)

        val updated = if (currentLaneCounts.size == 6) currentLaneCounts.toMutableList() else MutableList(6) { 0L }

        // Clamp individual lanes to laneCapacity and totalUnconverted
        for (i in 0 until 6) {
            updated[i] = updated[i].coerceAtMost(laneCapacity).coerceAtMost(totalUnconverted)
        }

        val currentSum = updated.sum()

        // If sum exceeds totalUnconverted (e.g. after conversions), reduce from lanes right-to-left
        if (currentSum > totalUnconverted) {
            var excess = currentSum - totalUnconverted
            for (i in 5 downTo 0) {
                if (excess <= 0L) break
                val reduce = updated[i].coerceAtMost(excess)
                updated[i] -= reduce
                excess -= reduce
            }
        }

        // Distribute unassigned residents evenly (round-robin) to lanes with space (< laneCapacity)
        var unassigned = totalUnconverted - updated.sum()
        while (unassigned > 0L) {
            val spaceLanes = (0 until 6).filter { updated[it] < laneCapacity }
            if (spaceLanes.isEmpty()) break

            val k = spaceLanes.size.toLong()
            val minRem = spaceLanes.minOf { laneCapacity - updated[it] }

            val share = unassigned / k
            val addPerLane = minOf(share, minRem)

            if (addPerLane > 0L) {
                for (laneIdx in spaceLanes) {
                    updated[laneIdx] += addPerLane
                }
                unassigned -= k * addPerLane
            } else {
                for (laneIdx in spaceLanes) {
                    if (unassigned <= 0L) break
                    updated[laneIdx]++
                    unassigned--
                }
            }
        }
        return updated
    }

    private fun syncActiveResidentsPool(
        existingResidents: List<Resident>,
        laneCounts: List<Long>,
        maxWorship: Double,
        laneCapacity: Int = GameConfig.INITIAL_LANE_CAPACITY
    ): List<Resident> {
        val result = existingResidents.toMutableList()

        for (laneIdx in 0 until 6) {
            val targetVisual = laneCounts.getOrElse(laneIdx) { 0L }.coerceAtMost(5L).coerceAtMost(laneCapacity.toLong()).toInt()
            val currentUnconvertedInLane = result.filter { it.laneIndex == laneIdx && !it.isConverted }

            if (currentUnconvertedInLane.size > targetVisual) {
                var excess = currentUnconvertedInLane.size - targetVisual
                val it = result.iterator()
                while (it.hasNext() && excess > 0) {
                    val r = it.next()
                    if (r.laneIndex == laneIdx && !r.isConverted) {
                        it.remove()
                        excess--
                    }
                }
            } else if (currentUnconvertedInLane.size < targetVisual) {
                val needed = targetVisual - currentUnconvertedInLane.size
                repeat(needed) {
                    result.add(
                        Resident(
                            id = "resident_${Random.nextInt(100000, 999999)}",
                            laneIndex = laneIdx,
                            maxWorship = maxWorship,
                            skinVariant = Random.nextInt(0, 5),
                            hairVariant = Random.nextInt(0, 5),
                            shirtVariant = Random.nextInt(0, 6),
                            pantsVariant = Random.nextInt(0, 5)
                        )
                    )
                }
            }
        }
        return result
    }

    private fun syncActiveResidentsPoolThrottled(
        existingResidents: List<Resident>,
        laneCounts: List<Long>,
        totalUnconverted: Long,
        maxWorship: Double,
        laneCapacity: Int = GameConfig.INITIAL_LANE_CAPACITY
    ): List<Resident> {
        val result = existingResidents.toMutableList()
        if (totalUnconverted <= 0L) return result

        for (laneIdx in 0 until 6) {
            val mathQueueInLane = laneCounts.getOrElse(laneIdx) { 0L }
            val currentUnconvertedInLane = result.count { it.laneIndex == laneIdx && !it.isConverted }
            val maxAllowed = mathQueueInLane.coerceAtMost(5L).coerceAtMost(laneCapacity.toLong()).toInt()

            if (currentUnconvertedInLane > maxAllowed) {
                var excess = currentUnconvertedInLane - maxAllowed
                val it = result.iterator()
                while (it.hasNext() && excess > 0) {
                    val r = it.next()
                    if (r.laneIndex == laneIdx && !r.isConverted) {
                        it.remove()
                        excess--
                    }
                }
            } else if (mathQueueInLane > 0L && currentUnconvertedInLane < minOf(4, maxAllowed)) {
                val targetCount = minOf(4, maxAllowed)
                val needed = targetCount - currentUnconvertedInLane
                repeat(needed) {
                    result.add(
                        Resident(
                            id = "resident_${Random.nextInt(100000, 999999)}",
                            laneIndex = laneIdx,
                            maxWorship = maxWorship,
                            skinVariant = Random.nextInt(0, 5),
                            hairVariant = Random.nextInt(0, 5),
                            shirtVariant = Random.nextInt(0, 6),
                            pantsVariant = Random.nextInt(0, 5)
                        )
                    )
                }
            }
        }
        return result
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

        updatedResidents.removeAll { it.isConverted }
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
        val req = currentState.nextPreacherRequirement
        if (currentState.convertedFollowersCount < req) return false

        val newUnlocked = currentState.unlockedPreachersCount + 1
        val newActive = PreacherManager.getActivePreacherCount(newUnlocked, currentState.convertedFollowersCount)

        _gameState.value = currentState.copy(
            unlockedPreachersCount = newUnlocked,
            activePreachersCount = newActive
        )
        recalculateUpgradeEffects()
        return true
    }

    /**
     * Purchases an upgrade using Money ($), Faith (✧), or Eldritch Points (✦).
     */
    fun buyUpgrade(upgradeId: String): Boolean {
        val currentState = _gameState.value
        val upgrade = currentState.upgrades.find { it.id == upgradeId } ?: return false
        if (!currentState.isUpgradeVisible(upgrade)) return false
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
        if (upgrade.category == UpgradeCategory.WORLDLY) {
            val updatedState = _gameState.value
            val newMax = maxOf(updatedState.maxWorldlyUpgradeCostPaid, cost)
            _gameState.value = updatedState.copy(maxWorldlyUpgradeCostPaid = newMax)
        } else if (upgrade.category == UpgradeCategory.SUPERNATURAL) {
            val updatedState = _gameState.value
            val newMax = maxOf(updatedState.maxSuperUpgradeCostPaid, cost)
            _gameState.value = updatedState.copy(maxSuperUpgradeCostPaid = newMax)
        }
        recalculateUpgradeEffects()
        return true
    }

    /**
     * Purchases upgrades of the specified category in cost-ascending order as long as currency allows.
     * Keeps buying increasing levels of upgrades dynamically.
     * Requires Compound to be unlocked.
     */
    fun buyAllUpgrades(category: UpgradeCategory): Boolean {
        val currentState = _gameState.value
        if (!currentState.isCompoundUnlocked) return false

        var boughtAny = false
        while (true) {
            val state = _gameState.value
            val cheapestUpgrade = state.upgrades
                .filter { it.category == category && !it.isMaxed && state.isUpgradeVisible(it) }
                .minByOrNull { state.getUpgradeCost(it) } ?: break

            val cost = state.getUpgradeCost(cheapestUpgrade)
            val currentCurrency = when (category) {
                UpgradeCategory.WORLDLY -> state.money
                UpgradeCategory.SUPERNATURAL -> state.faith
                UpgradeCategory.ELDRITCH -> state.eldritchPoints.toDouble()
            }

            if (currentCurrency < cost) break

            if (!buyUpgrade(cheapestUpgrade.id)) break
            boughtAny = true
        }
        return boughtAny
    }

    /**
     * Consumes 1 Care Package (chest).
     * Has a 2% chance to award 25 new Care Packages, otherwise awards random eligible non-chest items.
     * Safeguards: disabled if fewer than 25 chests opened since last jackpot; guaranteed after 50 chests with no jackpot.
     * With Brand Name Gear unlocked, non-jackpot rolls twice for 2 random items instead of 1.
     * Returns list of items awarded, or empty list if chest cannot be opened.
     */
    fun openChest(): List<CompoundItem> {
        val currentState = _gameState.value
        val items = currentState.compoundItems.map { it.copy() }
        val chestItem = items.find { it.id == "chest" } ?: return emptyList()

        if (chestItem.count <= 0) return emptyList()

        chestItem.count--

        val resultRewards = mutableListOf<CompoundItem>()
        val currentChestsSinceJackpot = currentState.chestsSinceLastJackpot
        val isJackpot = when {
            currentChestsSinceJackpot < 25 -> false
            currentChestsSinceJackpot >= 70 -> true
            else -> Random.nextDouble() < 0.02
        }

        val nextChestsSinceJackpot = if (isJackpot) 0 else currentChestsSinceJackpot + 1

        if (isJackpot) {
            chestItem.count += 25
            resultRewards.add(chestItem.copy(count = 25))
        } else {
            val rolls = if (currentState.isCommendationUnlocked("c_brand_name_gear")) 2 else 1
            val itemCountsGained = mutableMapOf<String, Int>()

            repeat(rolls) {
                val eligibleItems = items.filter { it.id != "chest" && !it.isMaxed }
                if (eligibleItems.isNotEmpty()) {
                    val selected = eligibleItems[Random.nextInt(eligibleItems.size)]
                    selected.count++
                    itemCountsGained[selected.id] = (itemCountsGained[selected.id] ?: 0) + 1
                } else {
                    chestItem.count++
                    itemCountsGained[chestItem.id] = (itemCountsGained[chestItem.id] ?: 0) + 1
                }
            }

            for ((itemId, qty) in itemCountsGained) {
                val baseItem = items.find { it.id == itemId } ?: continue
                resultRewards.add(baseItem.copy(count = qty))
            }
        }

        _gameState.value = currentState.copy(
            compoundItems = items,
            chestsSinceLastJackpot = nextChestsSinceJackpot
        )
        recalculateUpgradeEffects()
        return resultRewards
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
            sacrificeMultiplierBonus = currentState.sacrificeMultiplierBonus,
            sacrificeMoneyMultiplierBonus = currentState.sacrificeMoneyMultiplierBonus,
            sacrificeFaithMultiplierBonus = currentState.sacrificeFaithMultiplierBonus,
            eldritchSacrificeBonusMultiplier = currentState.eldritchSacrificeBonusMultiplier
        )

        // R'lyeh Portal bonus follower retention (1% per portal up to max 25%)
        val portalCount = currentState.rlyehPortalCount.coerceAtMost(25)
        val bonusFollowers = kotlin.math.floor(currentFollowers * (portalCount * 0.01)).toLong()

        val maxCap = currentState.maxSettlementLevelCap
        val isAtCap = currentLevel >= maxCap

        val nextLevel = if (isAtCap) currentLevel else currentLevel + 1
        val nextStage = SettlementStage.fromLevel(nextLevel)
        val nextTotalResidents = GameConfig.calculateMaxResidents(nextLevel)
        val nextMaxWorship = GameConfig.calculateMaxWorship(nextLevel, currentState.worshipReductionPct)

        val newLaneCounts = calculateReplenishedLaneCounts(
            listOf(0L, 0L, 0L, 0L, 0L, 0L),
            nextTotalResidents,
            currentState.laneCapacity.toLong()
        )
        val newResidentsPool = syncActiveResidentsPool(emptyList(), newLaneCounts, nextMaxWorship)

        val activePreachers = PreacherManager.getActivePreacherCount(
            unlockedPreachersCount = currentState.unlockedPreachersCount,
            currentSettlementFollowers = 0L // Resets to 0
        )

        val newTotalSacrifices = currentState.totalSacrificesCount + 1L

        val prevHighestSacrificed = currentState.highestSacrificedLevel
        var newHighestSacrificed = prevHighestSacrificed
        var pointsToAdd = 0
        var unlockCommendationsNow = currentState.isCommendationsUnlocked
        var triggerCommendationTabHighlight = currentState.isCommendationTabHighlightActive

        if (currentLevel >= 30 && currentLevel > prevHighestSacrificed) {
            val baseline = maxOf(29, prevHighestSacrificed)
            pointsToAdd = currentLevel - baseline
            newHighestSacrificed = currentLevel

            if (!currentState.isCommendationsUnlocked) {
                unlockCommendationsNow = true
                triggerCommendationTabHighlight = true
            }
        }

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
            laneResidentsCount = newLaneCounts,
            activeResidents = newResidentsPool,
            highestSacrificedLevel = newHighestSacrificed,
            isLevelCapSacrificed = isAtCap,
            commendationPoints = currentState.commendationPoints + pointsToAdd,
            isCommendationsUnlocked = unlockCommendationsNow,
            isCommendationTabHighlightActive = triggerCommendationTabHighlight
        )
        recalculateUpgradeEffects()
        evaluateQuests()

        return true
    }

    /**
     * Performs "Summon the Great One" (Hard Reset / Prestige).
     * Resets settlement level, money, faith, normal preachers, worldly/supernatural upgrades.
     * Awards Eldritch Points and preserves Eldritch Gift upgrades & Super Preachers.
     */
    fun summonGreatOnePrestige(force: Boolean = false): Boolean {
        val currentState = _gameState.value
        if (!force && !currentState.canPrestige) return false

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

        val newLaneCounts = calculateReplenishedLaneCounts(
            listOf(0L, 0L, 0L, 0L, 0L, 0L),
            level1TotalResidents,
            GameConfig.INITIAL_LANE_CAPACITY.toLong()
        )
        val newResidentsPool = syncActiveResidentsPool(emptyList(), newLaneCounts, level1MaxWorship)

        val newMaxRunFollowersAtSummon = maxOf(currentState.maxRunFollowersAtSummon, currentState.totalRunConvertedResidents)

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
            achievements = currentState.achievements,
            maxWorldlyUpgradeCostPaid = currentState.maxWorldlyUpgradeCostPaid,
            maxSuperUpgradeCostPaid = currentState.maxSuperUpgradeCostPaid,
            maxRunFollowersAtSummon = newMaxRunFollowersAtSummon,
            totalSacrificesCount = currentState.totalSacrificesCount,
            totalSummonsCount = newTotalSummons,
            totalEldritchPointsObtained = newTotalEldritchObtained,
            totalDailyChestsClaimed = currentState.totalDailyChestsClaimed,
            lastDailyRewardClaimedTimestamp = currentState.lastDailyRewardClaimedTimestamp,
            chestsSinceLastJackpot = currentState.chestsSinceLastJackpot,
            isAutoSacrificeActive = currentState.isAutoSacrificeActive,
            tutorialStep = currentState.tutorialStep,
            laneResidentsCount = newLaneCounts,
            activeResidents = newResidentsPool,
            commendationPoints = currentState.commendationPoints,
            isCommendationsUnlocked = currentState.isCommendationsUnlocked,
            commendations = currentState.commendations,
            highestSacrificedLevel = currentState.highestSacrificedLevel,
            isLevelCapSacrificed = false,
            isCommendationTabHighlightActive = currentState.isCommendationTabHighlightActive,
            isCommendationIconHighlightActive = currentState.isCommendationIconHighlightActive
        )

        recalculateUpgradeEffects()
        evaluateAchievements()
        return true
    }

    /**
     * Applies offline progress calculations up to max offline hours cap.
     */
    fun applyOfflineProgress(offlineDurationSec: Double): OfflineProgressCalculator.OfflineResult {
        val currentState = _gameState.value
        val result = OfflineProgressCalculator.calculateOfflineProgress(
            offlineDurationSec = offlineDurationSec,
            maxOfflineHours = currentState.maxOfflineHours,
            initialConvertedFollowers = currentState.convertedFollowersCount,
            bonusFollowersCount = currentState.bonusFollowersCount,
            totalSettlementResidents = currentState.totalResidentsInSettlement,
            activePreachers = currentState.activePreachersCount,
            superPreachersCount = currentState.superPreachersCount,
            superPreacherLanesCount = currentState.superPreacherLanesCount,
            superPreacherBonusPerNormal = currentState.superPreacherBonusPerNormal,
            preacherIntervalSec = currentState.preacherTickIntervalSec,
            worshipPerTap = currentState.worshipPerTap,
            maxWorship = currentState.currentMaxWorship,
            followerIntervalSec = currentState.followerTickIntervalSec,
            incomePerFollower = currentState.resourcePerFollower,
            moneyMultiplier = currentState.finalMoneyMultiplier,
            faithMultiplier = currentState.finalFaithMultiplier,
            targetsPerAction = currentState.multiTargetCount,
            initialFollowerProgressSec = currentState.followerIncomeProgressSec,
            initialPreacherProgressSec = currentState.preacherIncomeProgressSec,
            isAutoSacrificeEnabled = currentState.isAutoSacrificeActive,
            initialSettlementLevel = currentState.settlementLevel,
            highestSettlementLevel = currentState.highestSettlementLevel,
            sacrificeMultiplierBonus = currentState.sacrificeMultiplierBonus,
            sacrificeMoneyMultiplierBonus = currentState.sacrificeMoneyMultiplierBonus,
            sacrificeFaithMultiplierBonus = currentState.sacrificeFaithMultiplierBonus,
            eldritchSacrificeBonusMultiplier = currentState.eldritchSacrificeBonusMultiplier,
            rlyehPortalCount = currentState.rlyehPortalCount,
            worshipReductionPct = currentState.worshipReductionPct,
            isAutoSacrificeUnlocked = currentState.isAutoSacrificeUnlocked,
            faithToMoney = currentState.faithToMoney,
            moneyToFaith = currentState.moneyToFaith
        )

        if (result.simulatedTimeSec <= 0.0) return result

        val newMoney = currentState.money + result.addedMoney
        val newFaith = currentState.faith + result.addedFaith
        val newSettlementLevel = result.finalSettlementLevel
        val nextStage = SettlementStage.fromLevel(newSettlementLevel)
        val newTotalResidents = result.finalTotalResidents
        val newUnconverted = result.finalUnconvertedResidents
        val newConverted = result.finalConvertedFollowers
        val newBonusFollowers = result.finalBonusFollowers
        val newRunConverted = currentState.totalRunConvertedResidents + result.newlyConvertedFollowers
        val newAllTimeConverted = currentState.totalAllTimeConvertedResidents + result.newlyConvertedFollowers
        val newTotalSacrifices = currentState.totalSacrificesCount + result.totalSacrificesPerformed
        val nextMaxWorship = GameConfig.calculateMaxWorship(newSettlementLevel, currentState.worshipReductionPct)

        val newLaneCounts = calculateReplenishedLaneCounts(
            listOf(0L, 0L, 0L, 0L, 0L, 0L),
            newUnconverted,
            currentState.laneCapacity.toLong()
        )
        val updatedResidents = syncActiveResidentsPool(emptyList(), newLaneCounts, nextMaxWorship)

        val newActivePreachers = PreacherManager.getActivePreacherCount(
            unlockedPreachersCount = currentState.unlockedPreachersCount,
            currentSettlementFollowers = newConverted
        )

        val convertedEntireSettlementInOneGo = currentState.hasConvertedEntireSettlementInOneGo

        _gameState.value = currentState.copy(
            settlementLevel = newSettlementLevel,
            stage = nextStage,
            money = newMoney,
            faith = newFaith,
            totalResidentsInSettlement = newTotalResidents,
            unconvertedResidentsCount = newUnconverted,
            convertedFollowersCount = newConverted,
            bonusFollowersCount = newBonusFollowers,
            totalRunConvertedResidents = newRunConverted,
            totalAllTimeConvertedResidents = newAllTimeConverted,
            totalSacrificesCount = newTotalSacrifices,
            currentMaxWorship = nextMaxWorship,
            activePreachersCount = newActivePreachers,
            followerIncomeProgressSec = result.followerProgressSec,
            preacherIncomeProgressSec = result.preacherProgressSec,
            hasConvertedEntireSettlementInOneGo = convertedEntireSettlementInOneGo,
            laneResidentsCount = newLaneCounts,
            activeResidents = updatedResidents
        )
        recalculateUpgradeEffects()
        evaluateQuests()
        return result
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
        var faithToMoneyPcnt = 0.0

        var multiTargetBase = GameConfig.INITIAL_MULTI_TARGET_COUNT
        var multiTargetMultLevel = 0
        var worshipRedPct = 0.0
        var moneyYieldMult = 1.0
        var followerInterval = GameConfig.INITIAL_FOLLOWER_INTERVAL_SEC
        var preacherInterval = GameConfig.INITIAL_PREACHER_INTERVAL_SEC
        var sacrificeBonus = 1.0
        var sacrificeMoneyBonus = 1.0
        var sacrificeFaithBonus = 1.0
        var moneyToFaithPcnt = 0.0

        var superPreachers = 0
        var superPreacherLanes = 2
        var superPreacherBonusPerNormal = 0.0
        var offlineHours = GameConfig.INITIAL_OFFLINE_TIME_CAP_HOURS
        var globalMultiplier = 1.0
        var compoundUnlocked = false
        var autoSacrificeUnlocked = false
        var preacherBaseBonusPerPreacher = 0.0
        var slipperyCoinsChance = 0.0
        var bringYourMomChance = 0.0
        var sacrificeEldritchRatioBonus = 0.0
        var conversionRatePerSettlementLevel = 0.0

        for (up in currentState.upgrades) {
            when (up.effectType) {
                // Worldly
                UpgradeEffectType.TAP_WORSHIP_POWER -> tapPowerBase += up.totalEffectValue
                UpgradeEffectType.LANE_CAPACITY -> laneCapBase += up.totalEffectValue.toInt()
                UpgradeEffectType.FAITH_YIELD_MULTIPLIER -> faithYieldMult += up.totalEffectValue
                UpgradeEffectType.SACRIFICE_FAITH_YIELD_MULTIPLIER -> sacrificeFaithBonus += up.totalEffectValue
                UpgradeEffectType.SLIPPERY_COINS -> slipperyCoinsChance += up.totalEffectValue
                UpgradeEffectType.FAITH_TO_MONEY -> faithToMoneyPcnt += up.totalEffectValue

                // Supernatural
                UpgradeEffectType.MULTI_TARGET_PER_TAP -> multiTargetBase += up.totalEffectValue.toInt()
                UpgradeEffectType.WORSHIP_REQUIREMENT_REDUCTION -> worshipRedPct += up.totalEffectValue
                UpgradeEffectType.MONEY_YIELD_MULTIPLIER -> moneyYieldMult += up.totalEffectValue
                UpgradeEffectType.FOLLOWER_INTERVAL_REDUCTION -> followerInterval = (followerInterval - up.totalEffectValue).coerceAtLeast(GameConfig.MIN_FOLLOWER_INTERVAL_SEC)
                UpgradeEffectType.PREACHER_INTERVAL_REDUCTION -> preacherInterval = (preacherInterval - up.totalEffectValue).coerceAtLeast(GameConfig.MIN_PREACHER_INTERVAL_SEC)
                UpgradeEffectType.SACRIFICE_YIELD_MULTIPLIER -> sacrificeBonus += up.totalEffectValue
                UpgradeEffectType.SACRIFICE_MONEY_YIELD_MULTIPLIER -> sacrificeMoneyBonus += up.totalEffectValue
                UpgradeEffectType.BRING_YOUR_MOM -> bringYourMomChance += up.totalEffectValue
                UpgradeEffectType.MONEY_TO_FAITH -> moneyToFaithPcnt += up.totalEffectValue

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
                UpgradeEffectType.PREACHER_BASE_CONVERSION_BONUS -> preacherBaseBonusPerPreacher += up.totalEffectValue
                UpgradeEffectType.AUTO_SACRIFICE -> autoSacrificeUnlocked = up.currentLevel >= 1
                UpgradeEffectType.SACRIFICE_ELDRITCH_RATIO -> sacrificeEldritchRatioBonus += up.totalEffectValue
                UpgradeEffectType.CONVERSION_RATE_PER_SETTLEMENT -> conversionRatePerSettlementLevel += up.totalEffectValue
            }
        }

        if (currentState.isCommendationUnlocked("c_brand_name_gear")) {
            multiTargetBase += (currentState.fancyRitualCount * 0.5).toInt()
        }

        val totalPreachers = currentState.unlockedPreachersCount + superPreachers
        tapPowerBase += preacherBaseBonusPerPreacher * totalPreachers

        val worshipMultFactor = if (currentState.isCommendationUnlocked("c_unlimited_power")) 1.75 else 1.5

        val baseWorshipPerTap = tapPowerBase * worshipMultFactor.pow(tapPowerMultLevel.toDouble()) * (1 + conversionRatePerSettlementLevel * currentState.settlementLevel)
        val finalWorshipPerTap = if (currentState.isCommendationUnlocked("c_brand_name_gear")) {
            baseWorshipPerTap * (1.0 + 0.001 * currentState.occultBookCount)
        } else {
            baseWorshipPerTap
        }

        if (currentState.isCommendationUnlocked("c_another_lane_buff"))
            laneCapBase += currentState.activePreachersCount + currentState.superPreachersCount * 2

        val multiTargetMultFactor = if (currentState.isCommendationUnlocked("c_how_loud_can_they_get")) 1.75 else 1.5
        val laneCapMultFactor = if (currentState.isCommendationUnlocked("c_booming_business")) 1.75 else 1.5

        val finalMultiTargetCount = (multiTargetBase * multiTargetMultFactor.pow(multiTargetMultLevel.toDouble())).toInt()
        val finalLaneCapacity = (laneCapBase * laneCapMultFactor.pow(laneCapMultLevel.toDouble())).toInt()
        val newMaxWorship = GameConfig.calculateMaxWorship(currentState.settlementLevel, worshipRedPct)

        // Apply Cult Merch reduction (-0.01s per merch, up to 20 merch = -0.20s, min floor 0.30s)
        val merchCount = currentState.merchCount.coerceAtMost(20)
        val merchIntervalReduction = merchCount * 0.01
        val finalFollowerInterval = (followerInterval - merchIntervalReduction).coerceAtLeast(0.30)

        val updatedCompoundItems = currentState.compoundItems.map { item ->
            val desc = GameConfig.getCompoundItemDescription(item.id, currentState.isCommendationUnlocked("c_brand_name_gear"))
            if (item.description != desc) item.copy(description = desc) else item
        }

        val updatedUpgrades = currentState.upgrades.map { upgrade ->
            when (upgrade.id) {
                "e_lane_cap_mult" -> {
                    val targetDesc = if (currentState.isCommendationUnlocked("c_booming_business")) {
                        "Multiplies queue capacity per lane by 1.75"
                    } else {
                        "Multiplies queue capacity per lane by 1.5"
                    }
                    if (upgrade.description != targetDesc) upgrade.copy(description = targetDesc) else upgrade
                }
                "e_multi_target_mult" -> {
                    val targetDesc = if (currentState.isCommendationUnlocked("c_how_loud_can_they_get")) {
                        "Multiplies conversion target number by 1.75"
                    } else {
                        "Multiplies conversion target number by 1.5"
                    }
                    if (upgrade.description != targetDesc) upgrade.copy(description = targetDesc) else upgrade
                }
                "e_worship_power_mult" -> {
                    val targetDesc = if (currentState.isCommendationUnlocked("c_unlimited_power")) {
                        "Multiplies final worship conversion power by 1.75"
                    } else {
                        "Multiplies final worship conversion power by 1.5"
                    }
                    if (upgrade.description != targetDesc) upgrade.copy(description = targetDesc) else upgrade
                }
                else -> upgrade
            }
        }

        val updatedLaneCounts = calculateReplenishedLaneCounts(
            currentState.laneResidentsCount,
            currentState.unconvertedResidentsCount,
            finalLaneCapacity.toLong()
        )
        val updatedActiveResidents = syncActiveResidentsPool(
            currentState.activeResidents,
            updatedLaneCounts,
            newMaxWorship
        )

        _gameState.value = currentState.copy(
            worshipPerTap = finalWorshipPerTap,
            laneCapacity = finalLaneCapacity,
            faithYieldMultiplier = faithYieldMult,
            faithToMoney = faithToMoneyPcnt,
            moneyToFaith = moneyToFaithPcnt,
            multiTargetCount = finalMultiTargetCount,
            worshipReductionPct = worshipRedPct,
            moneyYieldMultiplier = moneyYieldMult,
            followerTickIntervalSec = finalFollowerInterval,
            preacherTickIntervalSec = preacherInterval,
            sacrificeMultiplierBonus = sacrificeBonus,
            sacrificeMoneyMultiplierBonus = sacrificeMoneyBonus,
            sacrificeFaithMultiplierBonus = sacrificeFaithBonus,
            sacrificeEldritchRatioBonus = sacrificeEldritchRatioBonus,
            slipperyCoinsChance = slipperyCoinsChance,
            bringYourMomChance = bringYourMomChance,
            superPreachersCount = superPreachers,
            superPreacherLanesCount = superPreacherLanes,
            superPreacherBonusPerNormal = superPreacherBonusPerNormal,
            maxOfflineHours = offlineHours,
            globalIncomeMultiplier = globalMultiplier,
            isCompoundUnlocked = compoundUnlocked,
            isAutoSacrificeUnlocked = autoSacrificeUnlocked,
            currentMaxWorship = newMaxWorship,
            upgrades = updatedUpgrades,
            compoundItems = updatedCompoundItems,
            laneResidentsCount = updatedLaneCounts,
            activeResidents = updatedActiveResidents
        )
    }

    private fun createInitialState(level: Int, tutorialStep: Int = 6): GameState {
        val stage = SettlementStage.fromLevel(level)
        val totalResidents = GameConfig.calculateMaxResidents(level)
        val maxWorship = GameConfig.calculateMaxWorship(level)
        val initialLaneCounts = calculateReplenishedLaneCounts(
            listOf(0L, 0L, 0L, 0L, 0L, 0L),
            totalResidents,
            GameConfig.INITIAL_LANE_CAPACITY.toLong()
        )
        val residentsPool = generateResidentsPool(totalResidents, maxWorship, GameConfig.INITIAL_LANE_CAPACITY)

        return GameState(
            settlementLevel = level,
            stage = stage,
            totalResidentsInSettlement = totalResidents,
            unconvertedResidentsCount = totalResidents,
            convertedFollowersCount = 0L,
            currentMaxWorship = maxWorship,
            laneResidentsCount = initialLaneCounts,
            activeResidents = residentsPool,
            tutorialStep = tutorialStep
        )
    }

    private fun generateResidentsPool(count: Long, maxWorship: Double, laneCapacity: Int): List<Resident> {
        val totalActiveInPool = (laneCapacity * 6).coerceAtLeast(18)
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
        val updatedQuests = currentState.quests.map { quest ->
            if (quest.id == "q_settlement_level") {
                quest.copy(currentProgress = maxOf(quest.currentProgress, currentState.settlementLevel.toDouble()))
            } else quest
        }

        if (!currentState.isCompoundUnlocked) {
            if (updatedQuests != currentState.quests) {
                _gameState.value = currentState.copy(quests = updatedQuests)
            }
            return emptyList()
        }

        val completedToasts = mutableListOf<String>()
        var chestAwardedCount = 0

        for (quest in updatedQuests) {
            when (quest.id) {
                "q_settlement_level" -> {
                    // Milestone progress updated above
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
                val chestsForThisLevel = if (quest.id == "q_settlement_level" || quest.id == "q_preachers" || quest.id == "q_daily_chests") completedLevel else 1
                chestAwardedCount += chestsForThisLevel
                val bonusText = if (chestsForThisLevel > 1) " (+$chestsForThisLevel Care Packages)" else ""
                completedToasts.add("${quest.name} Level $completedLevel completed!$bonusText")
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
     * Evaluates achievement progress (runs even if Compound is not unlocked yet).
     * Awards Care Packages and returns Toast notifications.
     */
    fun evaluateAchievements(): List<String> {
        val currentState = _gameState.value
        val completedToasts = mutableListOf<String>()
        val updatedAchievements = currentState.achievements.map { it.copy() }
        var chestAwardedCount = 0

        for (achievement in updatedAchievements) {
            if (achievement.isUnlocked) continue

            val shouldUnlock = when (achievement.id) {
                "a_baby_steps" -> currentState.totalAllTimeConvertedResidents >= 1L
                "a_big_spender" -> currentState.maxWorldlyUpgradeCostPaid > 1_000_000.0
                "a_billionaire" -> currentState.maxWorldlyUpgradeCostPaid > 1_000_000_000.0
                "a_lot_of_zeroes" -> currentState.maxWorldlyUpgradeCostPaid > 1E16
                "a_avogadro" -> currentState.maxWorldlyUpgradeCostPaid > 6.02E23
                "a_scary_number" -> currentState.maxSuperUpgradeCostPaid > 666_666.0
                "a_upside_down" -> currentState.maxSuperUpgradeCostPaid > 999_999_999.0
                "a_increasing_faith" -> currentState.maxSuperUpgradeCostPaid > 12_345_678_910.0
                "a_ups_and_downs" -> currentState.maxSuperUpgradeCostPaid > 1.2345678909876544E18
                "a_my_evil_lair" -> currentState.isCompoundUnlocked
                "a_teleconversion" -> currentState.multiTargetCount >= 30
                "a_brunch_time" -> currentState.maxRunFollowersAtSummon >= 1_000_000L
                "a_world_is_mine" -> currentState.maxRunFollowersAtSummon >= 8_000_000_000L
                "a_threes_a_crowd" -> currentState.superPreachersCount >= 3
                "a_that_was_fast" -> currentState.hasConvertedEntireSettlementInOneGo
                "a_brand_recognition" -> currentState.merchCount >= 20
                "a_liftoff" -> currentState.settlementLevel >= 31
                "a_six_seven" -> currentState.financingCount >= 67
                "a_so_you_like_this_huh" -> currentState.totalDailyChestsClaimed >= 7L
                "a_its_been_how_long" -> currentState.totalDailyChestsClaimed >= 30L
                "a_highly_commended" -> currentState.commendations.values.any { it }
                else -> false
            }

            if (shouldUnlock) {
                achievement.isUnlocked = true
                achievement.unlockedTimestamp = System.currentTimeMillis()
                chestAwardedCount += achievement.rewardChests
                val chestText = if (achievement.rewardChests > 1) "${achievement.rewardChests} Care Packages" else "1 Care Package"
                completedToasts.add("Achievement: ${achievement.name}! (+$chestText)")
            }
        }

        val itemsChanged = updatedAchievements != currentState.achievements || chestAwardedCount > 0
        if (itemsChanged) {
            val updatedItems = currentState.compoundItems.map { it.copy() }
            val chestItem = updatedItems.find { it.id == "chest" }
            if (chestItem != null && chestAwardedCount > 0) {
                chestItem.count += chestAwardedCount
            }

            _gameState.value = currentState.copy(
                achievements = updatedAchievements,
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
            achievements = loaded.achievements,
            hasConvertedEntireSettlementInOneGo = loaded.hasConvertedEntireSettlementInOneGo,
            maxWorldlyUpgradeCostPaid = loaded.maxWorldlyUpgradeCostPaid,
            maxSuperUpgradeCostPaid = loaded.maxSuperUpgradeCostPaid,
            maxRunFollowersAtSummon = loaded.maxRunFollowersAtSummon,
            totalSacrificesCount = loaded.totalSacrifices,
            totalSummonsCount = loaded.totalSummons,
            totalEldritchPointsObtained = loaded.totalEldritchObtained,
            totalDailyChestsClaimed = loaded.totalDailyChestsClaimed,
            lastDailyRewardClaimedTimestamp = loaded.lastDailyRewardClaimedTimestamp,
            chestsSinceLastJackpot = loaded.chestsSinceLastJackpot,
            isAutoSacrificeActive = loaded.isAutoSacrificeActive,
            tutorialStep = loaded.tutorialStep,
            activeResidents = activeResidentsPool,
            commendationPoints = loaded.commendationPoints,
            isCommendationsUnlocked = loaded.isCommendationsUnlocked,
            commendations = loaded.commendations,
            highestSacrificedLevel = loaded.highestSacrificedLevel,
            isLevelCapSacrificed = loaded.isLevelCapSacrificed,
            isCommendationTabHighlightActive = loaded.isCommendationTabHighlightActive,
            isCommendationIconHighlightActive = loaded.isCommendationIconHighlightActive
        )

        recalculateUpgradeEffects()
        evaluateAchievements()
    }

    fun advanceTutorialFromStep2() {
        val current = _gameState.value
        if (current.tutorialStep == 2) {
            _gameState.value = current.copy(
                tutorialStep = 3,
                isStep3Active = false
            )
        }
    }

    fun advanceTutorialFromStep3() {
        val current = _gameState.value
        if (current.tutorialStep == 3 && current.isStep3Active) {
            _gameState.value = current.copy(
                tutorialStep = 4,
                isStep3Active = false
            )
        }
    }

    fun advanceTutorialFromStep4() {
        val current = _gameState.value
        if (current.tutorialStep == 4) {
            _gameState.value = current.copy(
                tutorialStep = 5
            )
        }
    }

    fun completeTutorial() {
        val current = _gameState.value
        if (current.tutorialStep == 5) {
            _gameState.value = current.copy(
                tutorialStep = 6
            )
        }
    }

    fun setTutorialStep(step: Int) {
        _gameState.value = _gameState.value.copy(tutorialStep = step)
    }

    fun setCommendationPoints(points: Int) {
        _gameState.value = _gameState.value.copy(commendationPoints = points)
    }

    fun setCommendationsUnlocked(unlocked: Boolean) {
        _gameState.value = _gameState.value.copy(isCommendationsUnlocked = unlocked)
        recalculateUpgradeEffects()
    }

    fun setCommendationUnlocked(id: String, unlocked: Boolean) {
        val updated = _gameState.value.commendations.toMutableMap()
        updated[id] = unlocked
        _gameState.value = _gameState.value.copy(commendations = updated)
        recalculateUpgradeEffects()
    }

    fun applyCommendations(commendationsMap: Map<String, Boolean>, remainingPoints: Int) {
        _gameState.value = _gameState.value.copy(
            commendations = commendationsMap,
            commendationPoints = remainingPoints
        )
        recalculateUpgradeEffects()
    }

    fun setBrandNameGearUnlocked(unlocked: Boolean) = setCommendationUnlocked("c_brand_name_gear", unlocked)

    fun setBoomingBusinessUnlocked(unlocked: Boolean) = setCommendationUnlocked("c_booming_business", unlocked)

    fun setHowLoudCanTheyGetUnlocked(unlocked: Boolean) = setCommendationUnlocked("c_how_loud_can_they_get", unlocked)

    fun setVipSacrificeUnlocked(unlocked: Boolean) = setCommendationUnlocked("c_vip_sacrifice", unlocked)

    fun onOpenEldritchTab() {
        if (_gameState.value.isCommendationTabHighlightActive) {
            _gameState.value = _gameState.value.copy(
                isCommendationTabHighlightActive = false,
                isCommendationIconHighlightActive = true
            )
        }
    }

    fun onDismissCommendationIconHighlight() {
        if (_gameState.value.isCommendationIconHighlightActive) {
            _gameState.value = _gameState.value.copy(
                isCommendationIconHighlightActive = false
            )
        }
    }

    private fun generateResidentsPoolForRestoredState(
        totalResidents: Long,
        unconvertedResidents: Long,
        maxWorship: Double,
        laneCapacity: Int
    ): List<Resident> {
        val totalActiveInPool = (laneCapacity * 6).coerceAtLeast(18)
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
