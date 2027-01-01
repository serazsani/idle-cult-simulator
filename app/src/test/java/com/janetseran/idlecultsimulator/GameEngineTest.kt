package com.janetseran.idlecultsimulator

import com.janetseran.idlecultsimulator.game.GameConfig
import com.janetseran.idlecultsimulator.game.GameEngine
import com.janetseran.idlecultsimulator.game.GameState
import com.janetseran.idlecultsimulator.game.OfflineProgressCalculator
import com.janetseran.idlecultsimulator.game.PreacherManager
import com.janetseran.idlecultsimulator.game.PrestigeSystem
import com.janetseran.idlecultsimulator.game.Quest
import com.janetseran.idlecultsimulator.game.QuestType
import com.janetseran.idlecultsimulator.game.Resident
import com.janetseran.idlecultsimulator.game.UpgradeCategory
import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlinx.coroutines.flow.MutableStateFlow

class GameEngineTest {

    private fun setGameState(engine: GameEngine, state: GameState) {
        val field = GameEngine::class.java.getDeclaredField("_gameState")
        field.isAccessible = true
        @Suppress("UNCHECKED_CAST")
        val stateFlow = field.get(engine) as MutableStateFlow<GameState>
        stateFlow.value = state
    }

    @Test
    fun testPreachersPersistAcrossSacrificeButResetOnPrestige() {
        val engine = GameEngine()

        // 1. Initially no preachers unlocked
        assertEquals(0, engine.gameState.value.unlockedPreachersCount)
        assertEquals(0, engine.gameState.value.activePreachersCount)

        // Set converted followers to 100 to meet requirement for preacher 1
        setGameState(engine, engine.gameState.value.copy(convertedFollowersCount = 100L))

        // 2. Unlock a preacher
        engine.unlockNextPreacher()
        assertEquals(1, engine.gameState.value.unlockedPreachersCount)
        assertEquals(1, engine.gameState.value.activePreachersCount)

        // Set state to ready for sacrifice (all converted)
        val state = engine.gameState.value
        setGameState(engine, state.copy(
            convertedFollowersCount = state.totalResidentsInSettlement,
            unconvertedResidentsCount = 0L
        ))

        assertTrue(engine.gameState.value.canSacrifice)
        val preSacrificePreachers = engine.gameState.value.unlockedPreachersCount

        // 3. Sacrifice Settlement to move to Settlement Lvl 2
        engine.sacrificeSettlement()

        // Preachers should be present on new settlement immediately!
        assertEquals(2, engine.gameState.value.settlementLevel)
        assertEquals(0L, engine.gameState.value.convertedFollowersCount)
        assertEquals(preSacrificePreachers, engine.gameState.value.unlockedPreachersCount)
        assertEquals(preSacrificePreachers, engine.gameState.value.activePreachersCount)

        // 4. Perform Prestige (Summon Great One)
        val postSacrificeState = engine.gameState.value
        setGameState(engine, postSacrificeState.copy(totalRunConvertedResidents = 600L))

        assertTrue(engine.gameState.value.canPrestige)
        engine.summonGreatOnePrestige()

        // Preachers should be reset on prestige
        assertEquals(1, engine.gameState.value.settlementLevel)
        assertEquals(0, engine.gameState.value.unlockedPreachersCount)
        assertEquals(0, engine.gameState.value.activePreachersCount)
    }

    @Test
    fun testPreacherFallbackTargetingWhenPreferredLaneIsEmpty() {
        val engine = GameEngine()
        engine.unlockNextPreacher() // 1 preacher, targets lane 0 by default

        val state = engine.gameState.value
        val customResidents = mutableListOf<Resident>()
        // Lane 0: 3 converted residents
        repeat(3) { i ->
            val r = Resident("l0_$i", laneIndex = 0, maxWorship = 5.0)
            r.addWorship(10.0) // Converted!
            customResidents.add(r)
        }
        // Lane 1: 3 unconverted residents
        repeat(3) { i ->
            val r = Resident("l1_$i", laneIndex = 1, maxWorship = 5.0)
            customResidents.add(r)
        }

        setGameState(engine, state.copy(
            activeResidents = customResidents,
            unconvertedResidentsCount = 3L,
            convertedFollowersCount = 3L,
            unlockedPreachersCount = 1,
            activePreachersCount = 1,
            preacherTickIntervalSec = 1.0,
            worshipPerTap = 5.0 // Converts in 1 tick
        ))

        // Tick engine past preacher interval
        engine.tick(1.1)

        // Preacher 0 (preferred lane 0) should have targeted lane 1 since lane 0 was empty!
        val updatedState = engine.gameState.value
        assertEquals(1, updatedState.lastConvertedLane)
        assertEquals(4L, updatedState.convertedFollowersCount)
    }

    @Test
    fun testOfflineProgressCalculation() {
        val engine = GameEngine()
        val init = engine.gameState.value
        setGameState(engine, init.copy(
            totalResidentsInSettlement = 500L,
            unconvertedResidentsCount = 400L,
            convertedFollowersCount = 100L
        ))
        engine.unlockNextPreacher() // 1 preacher

        val preConverted = engine.gameState.value.convertedFollowersCount

        // Apply 1 hour offline progress
        engine.applyOfflineProgress(3600.0)

        val postState = engine.gameState.value
        assertTrue(postState.convertedFollowersCount > preConverted)
    }

    @Test
    fun testEldritchDoublingWorshipPowerUpgrade() {
        val engine = GameEngine()
        // Base worship per tap is 1.0
        assertEquals(1.0, engine.gameState.value.worshipPerTap, 0.001)

        // Give Eldritch Points and buy Level 1 of e_worship_power_mult (Divine Conversion)
        val state = engine.gameState.value
        setGameState(engine, state.copy(eldritchPoints = 100L))

        assertTrue(engine.buyUpgrade("e_worship_power_mult")) // Level 1 -> 1.5^1 = 1.5x
        assertEquals(1.5, engine.gameState.value.worshipPerTap, 0.001)

        assertTrue(engine.buyUpgrade("e_worship_power_mult")) // Level 2 -> 1.5^2 = 2.25x
        assertEquals(2.25, engine.gameState.value.worshipPerTap, 0.001)

        assertTrue(engine.buyUpgrade("e_worship_power_mult")) // Level 3 -> 1.5^3 = 3.375x
        assertEquals(3.375, engine.gameState.value.worshipPerTap, 0.001)
    }

    @Test
    fun testLittleHelpersEldritchUpgrade() {
        val engine = GameEngine()
        // Base worshipPerTap initially is 1.0
        assertEquals(1.0, engine.gameState.value.worshipPerTap, 0.001)

        val upgrade = engine.gameState.value.upgrades.first { it.id == "e_little_helpers" }
        assertEquals("Little Helpers", upgrade.name)
        assertEquals(10.0, upgrade.baseCost, 0.001)
        assertEquals(2.2, upgrade.costMultiplier, 0.001)

        // Give Eldritch Points
        setGameState(engine, engine.gameState.value.copy(eldritchPoints = 1000L))

        // Level 1 cost = 10
        assertEquals(10.0, engine.gameState.value.getUpgradeCost(upgrade), 0.001)

        // Buy Little Helpers Level 1 with 0 preachers and 0 super preachers
        assertTrue(engine.buyUpgrade("e_little_helpers"))
        // Bonus per preacher = 0.5. With 0 preachers: 1.0 + 0.5 * 0 = 1.0
        assertEquals(1.0, engine.gameState.value.worshipPerTap, 0.001)

        // Unlock 1 normal preacher -> total preachers = 1. worshipPerTap becomes 1.0 + 0.5 * 1 = 1.5
        setGameState(engine, engine.gameState.value.copy(convertedFollowersCount = 1000L))
        engine.unlockNextPreacher()
        assertEquals(1.5, engine.gameState.value.worshipPerTap, 0.001)

        // Unlock 2nd normal preacher -> total preachers = 2. worshipPerTap becomes 1.0 + 0.5 * 2 = 2.0
        engine.unlockNextPreacher()
        assertEquals(2.0, engine.gameState.value.worshipPerTap, 0.001)

        // Buy 1 Super Preacher upgrade (e_super_preacher_count) -> total preachers = 2 normal + 1 super = 3
        assertTrue(engine.buyUpgrade("e_super_preacher_count"))
        assertEquals(2.5, engine.gameState.value.worshipPerTap, 0.001)

        // Buy 2nd level of Little Helpers -> bonus per preacher = 1.0. worshipPerTap becomes 1.0 + 1.0 * 3 = 4.0
        // Level 2 cost = 10 * 2.2 = 22
        val updatedUpgrade = engine.gameState.value.upgrades.first { it.id == "e_little_helpers" }
        assertEquals(22.0, engine.gameState.value.getUpgradeCost(updatedUpgrade), 0.001)
        assertTrue(engine.buyUpgrade("e_little_helpers"))
        assertEquals(4.0, engine.gameState.value.worshipPerTap, 0.001)

        // Buy multiplier upgrade "Dysangelism" (e_worship_power_mult) level 1 -> 1.5x multiplier applied after base
        assertTrue(engine.buyUpgrade("e_worship_power_mult"))
        // Base = 4.0, Multiplier = 1.5 -> 4.0 * 1.5 = 6.0
        assertEquals(6.0, engine.gameState.value.worshipPerTap, 0.001)
    }

    @Test
    fun testEldritchDoublingMultiTargetUpgrade() {
        val engine = GameEngine()
        // Base multi target count is 1
        assertEquals(1, engine.gameState.value.multiTargetCount)

        // Give Eldritch Points and buy Level 1 of e_multi_target_mult (Mass Conversion)
        val state = engine.gameState.value
        setGameState(engine, state.copy(eldritchPoints = 100L))

        assertTrue(engine.buyUpgrade("e_multi_target_mult")) // Level 1 -> 1.5^1 = 1x
        assertEquals(1, engine.gameState.value.multiTargetCount)

        assertTrue(engine.buyUpgrade("e_multi_target_mult")) // Level 2 -> 1.5^2 = 2x
        assertEquals(2, engine.gameState.value.multiTargetCount)

        assertTrue(engine.buyUpgrade("e_multi_target_mult")) // Level 3 -> 1.5^3 = 3x
        assertEquals(3, engine.gameState.value.multiTargetCount)
    }

    @Test
    fun testEldritchDoublingLaneCapacityUpgrade() {
        val engine = GameEngine()
        // Base lane capacity is 1
        assertEquals(1, engine.gameState.value.laneCapacity)

        // Give Eldritch Points and buy Level 1 of e_lane_cap_mult
        val state = engine.gameState.value
        setGameState(engine, state.copy(eldritchPoints = 100L))

        assertTrue(engine.buyUpgrade("e_lane_cap_mult")) // Level 1 -> 1.5^1 = 1x
        assertEquals(1, engine.gameState.value.laneCapacity)

        assertTrue(engine.buyUpgrade("e_lane_cap_mult")) // Level 2 -> 1.5^2 = 2x
        assertEquals(2, engine.gameState.value.laneCapacity)

        assertTrue(engine.buyUpgrade("e_lane_cap_mult")) // Level 3 -> 1.5^3 = 3x
        assertEquals(3, engine.gameState.value.laneCapacity)
    }

    @Test
    fun testEldritchPointsCalculationBump() {
        // At 500 converted -> 1 point
        assertEquals(1L, PrestigeSystem.calculateEldritchPoints(500L))
        // At 1200 converted -> 2 points
        assertEquals(2L, PrestigeSystem.calculateEldritchPoints(1200L))
        // At 2000 converted -> 3 points
        assertEquals(3L, PrestigeSystem.calculateEldritchPoints(2000L))
        // At 5000 converted -> 5 points
        assertEquals(5L, PrestigeSystem.calculateEldritchPoints(5000L))
    }

    @Test
    fun testMultipleLanesConvertedInSingleTickTrackedInState() {
        val engine = GameEngine()
        // Unlock 2 preachers targeting lane 0 and lane 1
        engine.unlockNextPreacher()
        engine.unlockNextPreacher()

        val state = engine.gameState.value
        val customResidents = mutableListOf<Resident>()
        // Lane 0: 1 unconverted resident
        customResidents.add(Resident("l0_0", laneIndex = 0, maxWorship = 5.0))
        // Lane 1: 1 unconverted resident
        customResidents.add(Resident("l1_0", laneIndex = 1, maxWorship = 5.0))

        setGameState(engine, state.copy(
            activeResidents = customResidents,
            unconvertedResidentsCount = 2L,
            convertedFollowersCount = 0L,
            unlockedPreachersCount = 2,
            activePreachersCount = 2,
            preacherTickIntervalSec = 1.0,
            worshipPerTap = 5.0 // Converts in 1 tick
        ))

        engine.tick(1.1)

        val updated = engine.gameState.value
        assertEquals(listOf(0, 1), updated.lastConvertedLanes)
        assertTrue(updated.conversionEventId > 0L)
    }

    @Test
    fun testSuperPreacherTargetsMultipleLanesWhenInitialLanesAreEmpty() {
        val engine = GameEngine()

        val state = engine.gameState.value
        val customResidents = mutableListOf<Resident>()
        // Lane 0: empty
        // Lane 1: empty
        // Lane 2: 1 unconverted resident
        customResidents.add(Resident("l2_0", laneIndex = 2, maxWorship = 5.0))
        // Lane 3: 1 unconverted resident
        customResidents.add(Resident("l3_0", laneIndex = 3, maxWorship = 5.0))

        setGameState(engine, state.copy(
            activeResidents = customResidents,
            unconvertedResidentsCount = 2L,
            convertedFollowersCount = 0L,
            superPreachersCount = 1,      // 1 super preacher (targets lane 0 & 1 initially)
            superPreacherLanesCount = 2,  // 2 target lanes
            preacherTickIntervalSec = 1.0,
            worshipPerTap = 5.0
        ))

        engine.tick(1.1)

        val updated = engine.gameState.value
        // Super Preacher should skip empty lanes 0 and 1, targeting BOTH non-empty lanes 2 and 3!
        assertEquals(listOf(2, 3), updated.lastConvertedLanes)
        assertEquals(2L, updated.convertedFollowersCount)
        assertEquals(0L, updated.unconvertedResidentsCount)
    }

    @Test
    fun testMultiTargetSpriteReplacementWhenQueueIsLargeVsNearlyEmpty() {
        val engine = GameEngine()

        // 1. Large queue (unconverted = 50 >= 5)
        val state = engine.gameState.value
        val r1 = Resident("r1", laneIndex = 0, maxWorship = 5.0)
        val r2 = Resident("r2", laneIndex = 0, maxWorship = 5.0)
        val r3 = Resident("r3", laneIndex = 0, maxWorship = 5.0)
        val customResidents = mutableListOf(r1, r2, r3)

        setGameState(engine, state.copy(
            activeResidents = customResidents,
            laneCapacity = 3,
            multiTargetCount = 3,
            unconvertedResidentsCount = 50L,
            convertedFollowersCount = 0L,
            worshipPerTap = 10.0
        ))

        engine.tapLane(0)

        val stateLargeQueue = engine.gameState.value
        // Mathematically 3 converted
        assertEquals(3L, stateLargeQueue.convertedFollowersCount)
        assertEquals(47L, stateLargeQueue.unconvertedResidentsCount)

        // Visually: pool synced to active unconverted resident sprites after replenishment tick
        engine.tick(0.5)
        val stateAfterReplenish = engine.gameState.value
        val lane0ResidentsLarge = stateAfterReplenish.activeResidents.filter { it.laneIndex == 0 && !it.isConverted }
        assertTrue(lane0ResidentsLarge.isNotEmpty())

        // 2. Nearly empty queue (unconverted = 3 < 5)
        val r4 = Resident("r4", laneIndex = 0, maxWorship = 5.0)
        val r5 = Resident("r5", laneIndex = 0, maxWorship = 5.0)
        val r6 = Resident("r6", laneIndex = 0, maxWorship = 5.0)
        val customResidentsEmptying = mutableListOf(r4, r5, r6)

        setGameState(engine, stateLargeQueue.copy(
            activeResidents = customResidentsEmptying,
            laneCapacity = 3,
            multiTargetCount = 3,
            unconvertedResidentsCount = 3L,
            worshipPerTap = 10.0
        ))

        engine.tapLane(0)

        val stateEmptying = engine.gameState.value
        assertEquals(6L, stateEmptying.convertedFollowersCount)
        assertEquals(0L, stateEmptying.unconvertedResidentsCount)

        // Visually: queue < 5 allowed all converted residents to be removed so queue drains
        val lane0ResidentsEmptying = stateEmptying.activeResidents.filter { it.laneIndex == 0 }
        assertEquals(0, lane0ResidentsEmptying.size)
    }

    @Test
    fun testFullOfflineConversionEmptiesLaneQueuesAndPreventsOverConversion() {
        val engine = GameEngine()
        setGameState(engine, engine.gameState.value.copy(convertedFollowersCount = 100L))
        engine.unlockNextPreacher() // 1 preacher

        val state = engine.gameState.value
        setGameState(engine, state.copy(
            unconvertedResidentsCount = 10L,
            convertedFollowersCount = 40L,
            totalResidentsInSettlement = 50L,
            preacherTickIntervalSec = 1.0,
            worshipPerTap = 5.0
        ))

        // Simulate 100 seconds offline -> converts remaining 10 residents
        engine.applyOfflineProgress(100.0)

        val postOfflineState = engine.gameState.value
        assertEquals(50L, postOfflineState.convertedFollowersCount)
        assertEquals(0L, postOfflineState.unconvertedResidentsCount)
        assertEquals(0, postOfflineState.activeResidents.filter { !it.isConverted }.size)

        // Tapping lane 0 should do nothing and cannot exceed total settlement population
        engine.tapLane(0)

        val postTapState = engine.gameState.value
        assertEquals(50L, postTapState.convertedFollowersCount)
        assertEquals(0L, postTapState.unconvertedResidentsCount)
    }

    @Test
    fun testCompoundUnlockUpgrade() {
        val engine = GameEngine()
        // Initially compound is locked
        assertEquals(false, engine.gameState.value.isCompoundUnlocked)

        // Give 10 Eldritch Points and buy Compound! upgrade
        val state = engine.gameState.value
        setGameState(engine, state.copy(eldritchPoints = 10L))

        assertTrue(engine.buyUpgrade("e_unlock_compound"))
        assertEquals(true, engine.gameState.value.isCompoundUnlocked)
        assertEquals(9L, engine.gameState.value.eldritchPoints)

        // Verify compound stays unlocked after prestige
        setGameState(engine, engine.gameState.value.copy(totalRunConvertedResidents = 600L))
        engine.summonGreatOnePrestige()
        assertEquals(true, engine.gameState.value.isCompoundUnlocked)
    }

    @Test
    fun testOpenChestConsumesChestAndAwardsItem() {
        val engine = GameEngine()
        val state = engine.gameState.value
        val items = state.compoundItems.map { it.copy() }
        val chestItem = items.find { it.id == "chest" }!!

        // Initially chest count is 0
        assertEquals(0, chestItem.count)
        setGameState(engine, state.copy(compoundItems = items))
        // Cannot open when count is 0
        assertTrue(engine.openChest().isEmpty())

        // Set chest count = 5
        chestItem.count = 5
        setGameState(engine, state.copy(compoundItems = items))

        // Open 1 chest
        val opened = engine.openChest()
        assertTrue(opened.isNotEmpty())

        val newState = engine.gameState.value
        val newChestCount = newState.compoundItems.find { it.id == "chest" }!!.count
        val totalOtherItemsCount = newState.compoundItems.filter { it.id != "chest" }.sumOf { it.count }

        // Since chestsSinceLastJackpot < 25 (0), jackpot is disabled; normal reward (chest count becomes 4, totalOtherItems = 1)
        assertEquals(4, newChestCount)
        assertEquals(1, totalOtherItemsCount)
        assertEquals(1, newState.chestsSinceLastJackpot)
    }

    @Test
    fun testJackpotDisabledWhenChestsSinceLastJackpotLessThan25() {
        val engine = GameEngine()
        val state = engine.gameState.value
        val items = state.compoundItems.map { it.copy() }
        val chestItem = items.find { it.id == "chest" }!!
        chestItem.count = 30
        setGameState(engine, state.copy(compoundItems = items, chestsSinceLastJackpot = 0))

        // Open 25 chests sequentially - none should be jackpot because chestsSinceLastJackpot starts at 0 (< 25)
        repeat(25) { i ->
            val prevCounter = engine.gameState.value.chestsSinceLastJackpot
            assertEquals(i, prevCounter)
            val rewards = engine.openChest()
            assertFalse("Chest opening $i should not roll jackpot when count < 25", rewards.any { it.id == "chest" })
            assertEquals(i + 1, engine.gameState.value.chestsSinceLastJackpot)
        }
        assertEquals(25, engine.gameState.value.chestsSinceLastJackpot)
    }

    @Test
    fun testJackpotGuaranteedWhenChestsSinceLastJackpotReaches70() {
        val engine = GameEngine()
        val state = engine.gameState.value
        val items = state.compoundItems.map { it.copy() }
        val chestItem = items.find { it.id == "chest" }!!
        chestItem.count = 1
        setGameState(engine, state.copy(compoundItems = items, chestsSinceLastJackpot = 70))

        val rewards = engine.openChest()
        assertTrue("Opening chest when chestsSinceLastJackpot >= 70 must guarantee jackpot", rewards.any { it.id == "chest" && it.count == 25 })
        assertEquals("Chests since last jackpot counter must reset to 0 after jackpot", 0, engine.gameState.value.chestsSinceLastJackpot)
        assertEquals(25, engine.gameState.value.compoundItems.find { it.id == "chest" }!!.count)
    }

    @Test
    fun testChestsSinceLastJackpotPersistsAcrossPrestige() {
        val engine = GameEngine()
        setGameState(engine, engine.gameState.value.copy(
            totalRunConvertedResidents = 600L,
            chestsSinceLastJackpot = 17
        ))
        engine.summonGreatOnePrestige()
        assertEquals(17, engine.gameState.value.chestsSinceLastJackpot)
    }

    @Test
    fun testOccultBookImprovesEldritchPointsOnPrestige() {
        // 500 conversions base -> 1 Eldritch point
        assertEquals(1L, PrestigeSystem.calculateEldritchPoints(500L, occultBookCount = 0))

        // 10 Occult books (+20% bonus -> 1.2 * 1.2 = 1.44 -> floor 1)
        assertEquals(1L, PrestigeSystem.calculateEldritchPoints(500L, occultBookCount = 10))

        // 5000 conversions base -> 5 Eldritch points
        assertEquals(5L, PrestigeSystem.calculateEldritchPoints(5000L, occultBookCount = 0))
        // 5000 conversions with 10 Occult books (+20% bonus -> 5.56 * 1.2 = 6.67 -> 6 points)
        assertEquals(6L, PrestigeSystem.calculateEldritchPoints(5000L, occultBookCount = 10))
    }

    @Test
    fun testFancyRitualAndFinancingDiscounts() {
        val engine = GameEngine()
        val state = engine.gameState.value
        val items = state.compoundItems.map { it.copy() }

        // Set 1 Fancy Ritual and 1 Financing
        items.find { it.id == "fancy_ritual" }!!.count = 1
        items.find { it.id == "financing" }!!.count = 1
        setGameState(engine, state.copy(compoundItems = items))

        val worldlyUp = engine.gameState.value.upgrades.first { it.category == com.janetseran.idlecultsimulator.game.UpgradeCategory.WORLDLY }
        val supernaturalUp = engine.gameState.value.upgrades.first { it.category == com.janetseran.idlecultsimulator.game.UpgradeCategory.SUPERNATURAL }

        // Worldly upgrade cost discounted by 0.98x
        assertEquals(worldlyUp.baseCost * 0.98, engine.gameState.value.getUpgradeCost(worldlyUp), 0.001)

        // Supernatural upgrade cost discounted by 0.98x
        assertEquals(supernaturalUp.baseCost * 0.98, engine.gameState.value.getUpgradeCost(supernaturalUp), 0.001)
    }

    @Test
    fun testCultMerchFollowerIntervalReductionAndMaxLimit() {
        val engine = GameEngine()
        val state = engine.gameState.value
        val items = state.compoundItems.map { it.copy() }

        val merchItem = items.find { it.id == "merch" }!!
        assertEquals(20, merchItem.maxCount)

        // Give 20 merch
        merchItem.count = 20
        setGameState(engine, state.copy(compoundItems = items))

        val recalcMethod = GameEngine::class.java.getDeclaredMethod("recalculateUpgradeEffects")
        recalcMethod.isAccessible = true
        recalcMethod.invoke(engine)

        // Base 5.0s - 0.20s (20 * 0.01s) = 4.80s
        assertEquals(4.80, engine.gameState.value.followerTickIntervalSec, 0.001)
    }

    @Test
    fun testMaxedItemsExcludedFromChestRoll() {
        val engine = GameEngine()
        val state = engine.gameState.value
        val items = state.compoundItems.map { it.copy() }

        // Max out all items EXCEPT Occult Book
        items.filter { it.id != "chest" && it.id != "occult_book" }.forEach { it.count = it.maxCount }
        items.find { it.id == "chest" }!!.count = 10
        items.find { it.id == "occult_book" }!!.count = 0

        setGameState(engine, state.copy(compoundItems = items))

        // Open chest non-jackpot -> MUST roll Occult Book because all other non-chest items are maxed!
        var openedBook = false
        repeat(20) {
            if (engine.gameState.value.compoundItems.find { it.id == "chest" }!!.count > 0) {
                engine.openChest()
                if (engine.gameState.value.compoundItems.find { it.id == "occult_book" }!!.count > 0) {
                    openedBook = true
                }
            }
        }
        assertTrue(openedBook)
    }

    @Test
    fun testItemsRetainedOnSacrificeAndPrestige() {
        val engine = GameEngine()
        val state = engine.gameState.value
        val items = state.compoundItems.map { it.copy() }

        items.find { it.id == "occult_book" }!!.count = 5
        items.find { it.id == "merch" }!!.count = 3
        setGameState(engine, state.copy(
            compoundItems = items,
            convertedFollowersCount = state.totalResidentsInSettlement,
            unconvertedResidentsCount = 0L
        ))

        // 1. Sacrifice settlement (soft reset)
        engine.sacrificeSettlement()
        assertEquals(5, engine.gameState.value.compoundItems.find { it.id == "occult_book" }!!.count)
        assertEquals(3, engine.gameState.value.compoundItems.find { it.id == "merch" }!!.count)

        // 2. Perform prestige (hard reset)
        val postSacrifice = engine.gameState.value
        setGameState(engine, postSacrifice.copy(totalRunConvertedResidents = 600L))

        engine.summonGreatOnePrestige()
        assertEquals(5, engine.gameState.value.compoundItems.find { it.id == "occult_book" }!!.count)
        assertEquals(3, engine.gameState.value.compoundItems.find { it.id == "merch" }!!.count)
    }

    @Test
    fun testRlyehPortalRetainsBonusFollowersOnSacrificeButNotOnPrestige() {
        val engine = GameEngine()
        val state = engine.gameState.value
        val items = state.compoundItems.map { it.copy() }

        // Give 10 R'lyeh Portals (10% bonus follower retention)
        val portalItem = items.find { it.id == "rlyeh_portal" }!!
        portalItem.count = 10

        // Set up 100 converted followers ready for sacrifice
        setGameState(engine, state.copy(
            compoundItems = items,
            convertedFollowersCount = 100L,
            unconvertedResidentsCount = 0L,
            totalResidentsInSettlement = 100L
        ))

        // Sacrifice settlement -> should retain 10% of 100 = 10 bonus followers for Lvl 2
        engine.sacrificeSettlement()
        assertEquals(2, engine.gameState.value.settlementLevel)
        assertEquals(0L, engine.gameState.value.convertedFollowersCount)
        assertEquals(10L, engine.gameState.value.bonusFollowersCount)
        assertEquals(10L, engine.gameState.value.totalEffectiveFollowers)

        // Perform prestige (Summon Great One) -> starting bonus followers reset to 0
        val postSacrificeState = engine.gameState.value
        setGameState(engine, postSacrificeState.copy(totalRunConvertedResidents = 600L))

        engine.summonGreatOnePrestige()
        assertEquals(1, engine.gameState.value.settlementLevel)
        assertEquals(0L, engine.gameState.value.convertedFollowersCount)
        assertEquals(0L, engine.gameState.value.bonusFollowersCount)
        assertEquals(0L, engine.gameState.value.totalEffectiveFollowers)
    }

    @Test
    fun testQuestsUnlockedWithCompoundMilestonesAndAccumulatedGoals() {
        val engine = GameEngine()
        val state = engine.gameState.value

        // 1. Before compound is unlocked, evaluateQuests does nothing
        assertEquals(emptyList<String>(), engine.evaluateQuests())
        assertEquals(0, engine.gameState.value.compoundItems.find { it.id == "chest" }!!.count)

        // Set state: Level 6 settlement, 3 preachers unlocked, compound unlocked (10 eldritch points)
        setGameState(engine, state.copy(
            eldritchPoints = 10L,
            settlementLevel = 6,
            unlockedPreachersCount = 3
        ))

        // Unlock Compound
        assertTrue(engine.buyUpgrade("e_unlock_compound"))
        assertTrue(engine.gameState.value.isCompoundUnlocked)

        // Evaluate quests -> Milestone quests (Expand the Realm Lvl 1: target 4, Holy Army Lvl 1 & 2: targets 1 & 3) should complete!
        val toasts = engine.evaluateQuests()
        assertTrue(toasts.isNotEmpty())

        val chestCount = engine.gameState.value.compoundItems.find { it.id == "chest" }!!.count
        assertTrue(chestCount >= 3) // At least 3 chests awarded for completed milestone levels!
    }

    @Test
    fun testFlushRemainingResidentsFlushesLeftoverSpritesAndTriggersAnimationEvent() {
        val engine = GameEngine()
        val state = engine.gameState.value

        // Setup a state where unconvertedResidentsCount is 1, but activeResidents has 6 resident sprites (1 in each lane)
        val residents = (0 until 6).map { lane ->
            Resident("r_$lane", laneIndex = lane, maxWorship = 5.0)
        }

        setGameState(engine, state.copy(
            activeResidents = residents,
            unconvertedResidentsCount = 1L,
            convertedFollowersCount = 99L,
            worshipPerTap = 10.0,
            conversionEventId = 10L
        ))

        // Tap lane 0 to convert the last unconverted resident in settlement
        engine.tapLane(0)

        val updated = engine.gameState.value
        assertEquals(0L, updated.unconvertedResidentsCount)
        assertEquals(100L, updated.convertedFollowersCount)

        // All resident sprites in activeResidents should be flushed out (0 unconverted standing residents left)
        assertEquals(0, updated.activeResidents.filter { !it.isConverted }.size)

        // Conversion event ID should increment and lastConvertedLanes should contain flushed lanes
        assertTrue(updated.conversionEventId > 10L)
        assertTrue(updated.lastConvertedLanes.isNotEmpty())
    }

    @Test
    fun testExplicitFlushRemainingResidentsFunction() {
        val engine = GameEngine()
        val state = engine.gameState.value

        // Setup a state with leftover standing residents when unconvertedResidentsCount is 0
        val residents = (0 until 6).map { lane ->
            Resident("r_$lane", laneIndex = lane, maxWorship = 5.0)
        }

        setGameState(engine, state.copy(
            activeResidents = residents,
            unconvertedResidentsCount = 0L,
            convertedFollowersCount = 100L,
            conversionEventId = 5L
        ))

        // Calling flushRemainingResidents explicitly forcibly converts remaining resident sprites and triggers animations
        val flushed = engine.flushRemainingResidents()
        assertTrue(flushed)

        val updated = engine.gameState.value
        assertEquals(0, updated.activeResidents.filter { !it.isConverted }.size)
        assertEquals(6L, updated.conversionEventId)
        assertEquals(listOf(0, 1, 2, 3, 4, 5), updated.lastConvertedLanes)

        // Calling it a second time returns false as no unconverted sprites remain
        val flushedAgain = engine.flushRemainingResidents()
        assertTrue(!flushedAgain)
    }

    @Test
    fun testClaimDailyRewardAndReturningQuestProgression() {
        val engine = GameEngine()
        val initialChestCount = engine.gameState.value.compoundItems.find { it.id == "chest" }!!.count
        assertEquals(0, initialChestCount)
        assertEquals(0L, engine.gameState.value.totalDailyChestsClaimed)

        // Unlock compound so quests evaluate
        val state = engine.gameState.value
        setGameState(engine, state.copy(
            eldritchPoints = 10L
        ))
        engine.buyUpgrade("e_unlock_compound")
        assertTrue(engine.gameState.value.isCompoundUnlocked)

        val returningQuest = engine.gameState.value.quests.find { it.id == "q_daily_chests" }!!
        assertEquals("Returning", returningQuest.name)
        assertEquals(1, returningQuest.currentLevel)
        assertEquals(5.0, returningQuest.targetForCurrentLevel, 0.001)

        // Claim 4 daily rewards
        repeat(4) {
            engine.claimDailyReward()
        }

        assertEquals(4, engine.gameState.value.compoundItems.find { it.id == "chest" }!!.count)
        assertEquals(4L, engine.gameState.value.totalDailyChestsClaimed)
        val qAfter4 = engine.gameState.value.quests.find { it.id == "q_daily_chests" }!!
        assertEquals(1, qAfter4.currentLevel)

        // Claim 5th daily reward -> Reaches 5 daily chests -> Level 1 completed, advances to level 2 (target 10), awards +1 bonus chest!
        engine.claimDailyReward()

        assertEquals(5L, engine.gameState.value.totalDailyChestsClaimed)
        val qAfter5 = engine.gameState.value.quests.find { it.id == "q_daily_chests" }!!
        assertEquals(2, qAfter5.currentLevel)
        assertEquals(10.0, qAfter5.targetForCurrentLevel, 0.001)
        // 5 claimed + 1 bonus chest from quest completion = 6 chests!
        assertEquals(6, engine.gameState.value.compoundItems.find { it.id == "chest" }!!.count)
    }

    @Test
    fun testClaimDailyRewardWhenCompoundIsLockedDoesNotIncrementQuestCounter() {
        val engine = GameEngine()
        assertTrue(!engine.gameState.value.isCompoundUnlocked)

        // Claim daily reward before compound is unlocked
        engine.claimDailyReward()

        // Daily chest is given (chest count = 1)
        assertEquals(1, engine.gameState.value.compoundItems.find { it.id == "chest" }!!.count)
        // Quest counter totalDailyChestsClaimed is NOT incremented (remains 0)
        assertEquals(0L, engine.gameState.value.totalDailyChestsClaimed)

        // Now unlock compound
        val state = engine.gameState.value
        setGameState(engine, state.copy(eldritchPoints = 10L))
        engine.buyUpgrade("e_unlock_compound")
        assertTrue(engine.gameState.value.isCompoundUnlocked)

        // Claim another daily reward after compound is unlocked
        engine.claimDailyReward()

        // Daily chest count becomes 2
        assertEquals(2, engine.gameState.value.compoundItems.find { it.id == "chest" }!!.count)
        // Quest counter totalDailyChestsClaimed is NOW incremented to 1
        assertEquals(1L, engine.gameState.value.totalDailyChestsClaimed)
    }

    @Test
    fun testDailyChestsClaimedPersistsAcrossPrestige() {
        val engine = GameEngine()
        assertEquals(0L, engine.gameState.value.lastDailyRewardClaimedTimestamp)

        // Unlock compound so quest counter increments
        val state = engine.gameState.value
        setGameState(engine, state.copy(eldritchPoints = 10L))
        engine.buyUpgrade("e_unlock_compound")

        repeat(3) {
            engine.claimDailyReward()
        }
        assertEquals(3L, engine.gameState.value.totalDailyChestsClaimed)
        val claimedTimestamp = engine.gameState.value.lastDailyRewardClaimedTimestamp
        assertTrue(claimedTimestamp > 0L)

        // Perform prestige
        val prestigeState = engine.gameState.value
        setGameState(engine, prestigeState.copy(totalRunConvertedResidents = 600L))
        assertTrue(engine.gameState.value.canPrestige)

        engine.summonGreatOnePrestige()

        // totalDailyChestsClaimed and lastDailyRewardClaimedTimestamp should persist across prestige
        assertEquals(3L, engine.gameState.value.totalDailyChestsClaimed)
        assertEquals(claimedTimestamp, engine.gameState.value.lastDailyRewardClaimedTimestamp)
    }

    @Test
    fun testTieredScalingForMaxWorshipAndResidents() {
        // Level 1: Base 50 residents, 5.0 max worship
        assertEquals(50L, com.janetseran.idlecultsimulator.game.GameConfig.calculateMaxResidents(1))
        assertEquals(5.0, com.janetseran.idlecultsimulator.game.GameConfig.calculateMaxWorship(1), 0.001)

        // Level 5: 800 residents (2.0^4), 46.89 max worship (1.75^4)
        assertEquals(800L, com.janetseran.idlecultsimulator.game.GameConfig.calculateMaxResidents(5))
        assertEquals(46.8945, com.janetseran.idlecultsimulator.game.GameConfig.calculateMaxWorship(5), 0.001)

        // Level 6: Resident factor drops to 1.95x (800 * 1.95 = 1560)
        // Worship factor is 1.90 (46.89453125 * 1.90 = 89.0996)
        assertEquals(1560L, com.janetseran.idlecultsimulator.game.GameConfig.calculateMaxResidents(6))
        assertEquals(89.0996, com.janetseran.idlecultsimulator.game.GameConfig.calculateMaxWorship(6), 0.001)

        // Level 10 (Town end): 22,556 residents
        assertEquals(22556L, com.janetseran.idlecultsimulator.game.GameConfig.calculateMaxResidents(10))
        assertEquals(1161.1550, com.janetseran.idlecultsimulator.game.GameConfig.calculateMaxWorship(10), 0.001)

        // Level 11 (City start): Resident factor drops to 1.90x (22556 * 1.90 = 42,856)
        assertEquals(42856L, com.janetseran.idlecultsimulator.game.GameConfig.calculateMaxResidents(11))
        assertEquals(2380.3678, com.janetseran.idlecultsimulator.game.GameConfig.calculateMaxWorship(11), 0.001)

        // Level 20 (Metro end): ~13.8M residents (13,829,264)
        assertEquals(13829264L, com.janetseran.idlecultsimulator.game.GameConfig.calculateMaxResidents(20))

        // Level 25 (Country end): ~342.4M residents (342,426,257)
        assertEquals(342426257L, com.janetseran.idlecultsimulator.game.GameConfig.calculateMaxResidents(25))

        // Level 30 (Planet end): ~8.478B residents (8,478,813,114)
        assertEquals(8478813114L, com.janetseran.idlecultsimulator.game.GameConfig.calculateMaxResidents(30))

        // Level 31+: Resident factor moves back up to 2.0x (8,478,813,114 * 2.0 = 16,957,626,228)
        assertEquals(16957626228L, com.janetseran.idlecultsimulator.game.GameConfig.calculateMaxResidents(31))

        // Worship requirement at L30 vs L31 has accelerated escalation (+0.15 step bonus)
        val worshipL30 = com.janetseran.idlecultsimulator.game.GameConfig.calculateMaxWorship(30)
        val worshipL31 = com.janetseran.idlecultsimulator.game.GameConfig.calculateMaxWorship(31)
        assertTrue(worshipL31 > worshipL30 * 2.5)
    }

    @Test
    fun testSightseeingQuestScalingChestRewards() {
        val engine = GameEngine()

        // Unlock compound so quests evaluate
        val state = engine.gameState.value
        setGameState(engine, state.copy(
            eldritchPoints = 10L,
            settlementLevel = 16 // Reaches Level 16 (triggers Sightseeing Level 1 target=6, Level 2 target=11, Level 3 target=16)
        ))
        engine.buyUpgrade("e_unlock_compound")

        val toasts = engine.evaluateQuests()
        assertTrue(toasts.any { it.contains("Sightseeing Level 1 completed") })
        assertTrue(toasts.any { it.contains("Sightseeing Level 2 completed! (+2 Care Packages)") })
        assertTrue(toasts.any { it.contains("Sightseeing Level 3 completed! (+3 Care Packages)") })

        val chestItem = engine.gameState.value.compoundItems.find { it.id == "chest" }!!
        // Sightseeing Lvl 1 (1 chest) + Sightseeing Lvl 2 (2 chests) + Sightseeing Lvl 3 (3 chests) = 6 chests from Sightseeing!
        assertTrue(chestItem.count >= 6)
    }

    @Test
    fun testConversionRateQuestTargetScaling() {
        val quest = Quest("q_conversion_rate", "Preach to the choir", QuestType.MILESTONE)
        // Verify smooth progression without spikes and proper parameter usage
        val t1 = quest.getTargetForLevel(1)
        val t2 = quest.getTargetForLevel(2)
        val t5 = quest.getTargetForLevel(5)
        val t6 = quest.getTargetForLevel(6)

        assertEquals(25.0, t1, 0.001)
        assertEquals(82.5, t2, 0.001)
        assertEquals(525.0, t5, 0.001)
        assertEquals(787.5, t6, 0.001)

        assertTrue(t2 > t1)
        assertTrue(t5 > t2)
        assertTrue(t6 > t5)

        // Verify that passing different levels works even when currentLevel differs
        quest.currentLevel = 10
        assertEquals(25.0, quest.getTargetForLevel(1), 0.001)
    }

    @Test
    fun testConversionNumbersTrackingWithLargeLaneCapacityAndTargetCount() {
        val engine = GameEngine()
        val state = engine.gameState.value

        val residents = List(108) { index ->
            Resident(
                id = "res_$index",
                laneIndex = index % 6,
                maxWorship = 100.0
            )
        }

        setGameState(engine, state.copy(
            laneCapacity = 18,
            multiTargetCount = 15,
            worshipPerTap = 500.0,
            currentMaxWorship = 100.0,
            unconvertedResidentsCount = 1000L,
            convertedFollowersCount = 0L,
            activeResidents = residents
        ))

        engine.tapLane(0)

        val updatedState = engine.gameState.value
        assertEquals(15L, updatedState.convertedFollowersCount)
        assertEquals(985L, updatedState.unconvertedResidentsCount)
    }

    @Test
    fun testConversionNumbersTrackingTargetGreaterThanLaneCapacity() {
        val engine = GameEngine()
        val state = engine.gameState.value

        val residents = List(108) { index ->
            Resident(
                id = "res_$index",
                laneIndex = index % 6,
                maxWorship = 100.0
            )
        }

        setGameState(engine, state.copy(
            laneCapacity = 18,
            multiTargetCount = 25,
            worshipPerTap = 500.0,
            currentMaxWorship = 100.0,
            unconvertedResidentsCount = 1000L,
            convertedFollowersCount = 0L,
            activeResidents = residents
        ))

        engine.tapLane(0)

        val updatedState = engine.gameState.value
        assertEquals(18L, updatedState.convertedFollowersCount)
        assertEquals(982L, updatedState.unconvertedResidentsCount)
    }

    @Test
    fun testPreacherConversionWithLargeLaneCapacityAndTargetCount() {
        val engine = GameEngine()
        val state = engine.gameState.value

        val residents = List(108) { index ->
            Resident(
                id = "res_$index",
                laneIndex = index % 6,
                maxWorship = 100.0
            )
        }

        setGameState(engine, state.copy(
            unlockedPreachersCount = 1,
            activePreachersCount = 1,
            preacherTickIntervalSec = 1.0,
            laneCapacity = 18,
            multiTargetCount = 15,
            worshipPerTap = 500.0,
            currentMaxWorship = 100.0,
            unconvertedResidentsCount = 1000L,
            convertedFollowersCount = 0L,
            activeResidents = residents
        ))

        engine.tick(1.0)

        val updatedState = engine.gameState.value
        assertEquals(15L, updatedState.convertedFollowersCount)
        assertEquals(985L, updatedState.unconvertedResidentsCount)
    }

    @Test
    fun testConversionNumbersTrackingByUpgradingLaneCapacityAndMultiTarget() {
        val engine = GameEngine()
        val state = engine.gameState.value
        setGameState(engine, state.copy(
            money = 1e12,
            faith = 1e12,
            totalResidentsInSettlement = 1000L,
            unconvertedResidentsCount = 1000L
        ))

        // Upgrade lane capacity 17 times (1 + 17 = 18)
        repeat(17) { engine.buyUpgrade("w_lane_cap") }
        assertEquals(18, engine.gameState.value.laneCapacity)

        // Upgrade multi target 14 times (1 + 14 = 15)
        repeat(14) { engine.buyUpgrade("s_multi_target") }
        assertEquals(15, engine.gameState.value.multiTargetCount)

        // Set high tap worship power
        val current = engine.gameState.value
        setGameState(engine, current.copy(worshipPerTap = 500.0, currentMaxWorship = 100.0))

        engine.tapLane(0)

        val updatedState = engine.gameState.value
        assertEquals(15L, updatedState.convertedFollowersCount)
        assertEquals(current.unconvertedResidentsCount - 15L, updatedState.unconvertedResidentsCount)
    }

    @Test
    fun testCrossLaneReplenishPreventionWhenOtherLanesHoldResidents() {
        val engine = GameEngine()
        val state = engine.gameState.value

        setGameState(engine, state.copy(
            laneCapacity = 10,
            multiTargetCount = 10,
            worshipPerTap = 500.0,
            currentMaxWorship = 100.0,
            unconvertedResidentsCount = 60L,
            convertedFollowersCount = 0L,
            laneResidentsCount = listOf(10L, 10L, 10L, 10L, 10L, 10L)
        ))

        // Convert lanes 0, 1, 2, 3 completely (40 residents total converted)
        engine.tapLane(0) // lane 0 -> 0 left in lane 0
        engine.tapLane(1) // lane 1 -> 0 left in lane 1
        engine.tapLane(2) // lane 2 -> 0 left in lane 2
        engine.tapLane(3) // lane 3 -> 0 left in lane 3

        val stateAfter4Lanes = engine.gameState.value
        assertEquals(40L, stateAfter4Lanes.convertedFollowersCount)
        assertEquals(20L, stateAfter4Lanes.unconvertedResidentsCount)
        assertEquals(listOf(0L, 0L, 0L, 0L, 10L, 10L), stateAfter4Lanes.laneResidentsCount)

        // Attempting to tap lane 0 again does NOTHING because lane 0 is empty and residents are in lanes 4 & 5
        engine.tapLane(0)
        val stateTapEmptyLane0 = engine.gameState.value
        assertEquals(40L, stateTapEmptyLane0.convertedFollowersCount)
        assertEquals(20L, stateTapEmptyLane0.unconvertedResidentsCount)
        assertEquals(listOf(0L, 0L, 0L, 0L, 10L, 10L), stateTapEmptyLane0.laneResidentsCount)

        // Tapping lane 4 converts 10
        engine.tapLane(4)
        val stateAfterLane4 = engine.gameState.value
        assertEquals(50L, stateAfterLane4.convertedFollowersCount)
        assertEquals(10L, stateAfterLane4.unconvertedResidentsCount)
        assertEquals(listOf(0L, 0L, 0L, 0L, 0L, 10L), stateAfterLane4.laneResidentsCount)

        // Tapping lane 5 converts the remaining 10
        engine.tapLane(5)
        val stateAfterLane5 = engine.gameState.value
        assertEquals(60L, stateAfterLane5.convertedFollowersCount)
        assertEquals(0L, stateAfterLane5.unconvertedResidentsCount)
        assertEquals(listOf(0L, 0L, 0L, 0L, 0L, 0L), stateAfterLane5.laneResidentsCount)
    }

    @Test
    fun testThrottledLaneReplenishmentAndFourthSlotRefill() {
        val engine = GameEngine()
        val state = engine.gameState.value

        val residents = mutableListOf<Resident>()
        repeat(5) { i ->
            residents.add(Resident("lane0_$i", laneIndex = 0, maxWorship = 5.0))
        }

        setGameState(engine, state.copy(
            laneCapacity = 10,
            multiTargetCount = 1,
            worshipPerTap = 5.0,
            currentMaxWorship = 5.0,
            unconvertedResidentsCount = 60L,
            convertedFollowersCount = 0L,
            laneResidentsCount = listOf(10L, 8L, 8L, 8L, 8L, 8L),
            activeResidents = residents
        ))

        // Initial displayed in lane 0 = 5
        assertEquals(5, engine.gameState.value.activeResidents.count { it.laneIndex == 0 && !it.isConverted })

        // Tap 1: converts resident 0. Displayed drops to 4. Math queue in lane 0 = 9 (>= 4).
        engine.tapLane(0)
        assertEquals(9L, engine.gameState.value.laneResidentsCount[0])
        assertEquals(4, engine.gameState.value.activeResidents.count { it.laneIndex == 0 && !it.isConverted })

        // Tap 2: converts resident 1. Displayed drops to 3, but since math queue >= 4, slot 4 is immediately refilled to 4.
        engine.tapLane(0)
        assertEquals(8L, engine.gameState.value.laneResidentsCount[0])
        assertEquals(4, engine.gameState.value.activeResidents.count { it.laneIndex == 0 && !it.isConverted })

        // Tick engine past 0.5s replenishment interval: lane 0 replenishes to capacity 10, active display refills to 5!
        engine.tick(0.5)
        assertEquals(10L, engine.gameState.value.laneResidentsCount[0])
        assertEquals(5, engine.gameState.value.activeResidents.count { it.laneIndex == 0 && !it.isConverted })
    }

    @Test
    fun testEldritchPointsIncomeBonusMultiplier() {
        val stateWith0 = GameState(totalEldritchPointsObtained = 0L)
        assertEquals(1.0, stateWith0.eldritchIncomeBonusMultiplier, 0.001)
        assertEquals(1.0, stateWith0.finalMoneyMultiplier, 0.001)
        assertEquals(1.0, stateWith0.finalFaithMultiplier, 0.001)

        // 5 points gained -> +5% multiplier (1.05x)
        val stateWith5 = GameState(totalEldritchPointsObtained = 5L)
        assertEquals(1.05, stateWith5.eldritchIncomeBonusMultiplier, 0.001)
        assertEquals(1.05, stateWith5.finalMoneyMultiplier, 0.001)
        assertEquals(1.05, stateWith5.finalFaithMultiplier, 0.001)

        // With 200% base money yield multiplier (moneyYieldMultiplier = 2.0), 5 points -> 210% (2.10x)
        val stateWith5AndUpgrade = GameState(
            totalEldritchPointsObtained = 5L,
            moneyYieldMultiplier = 2.0
        )
        assertEquals(2.10, stateWith5AndUpgrade.finalMoneyMultiplier, 0.001)
    }

    @Test
    fun testEldritchPointsIncomeBonusOnlineAndOffline() {
        val engineBase = GameEngine()
        val baseState = engineBase.gameState.value.copy(
            convertedFollowersCount = 100L,
            totalEldritchPointsObtained = 0L,
            followerIncomeProgressSec = 0.0,
            followerTickIntervalSec = 1.0
        )
        setGameState(engineBase, baseState)
        engineBase.tick(1.0)
        val moneyGainedBase = engineBase.gameState.value.money
        val faithGainedBase = engineBase.gameState.value.faith

        // Engine with 10 total eldritch points (+10% bonus on final yield)
        val engineBonus = GameEngine()
        val bonusState = baseState.copy(totalEldritchPointsObtained = 10L, money = 0.0, faith = 0.0)
        setGameState(engineBonus, bonusState)
        engineBonus.tick(1.0)
        val moneyGainedBonus = engineBonus.gameState.value.money
        val faithGainedBonus = engineBonus.gameState.value.faith

        // Total yield should be ~1.10x higher
        assertEquals((moneyGainedBase + faithGainedBase) * 1.10, moneyGainedBonus + faithGainedBonus, 0.001)

        // Test Offline progress as well
        val offlineResultBase = OfflineProgressCalculator.calculateOfflineProgress(
            offlineDurationSec = 3600.0,
            maxOfflineHours = 4.0,
            initialFollowers = 100L,
            totalSettlementResidents = 1000L,
            activePreachers = 0,
            preacherIntervalSec = 5.0,
            worshipPerTap = 1.0,
            maxWorship = 5.0,
            followerIntervalSec = 5.0,
            incomePerFollower = 1.0,
            moneyMultiplier = baseState.finalMoneyMultiplier,
            faithMultiplier = baseState.finalFaithMultiplier
        )

        val offlineResultBonus = OfflineProgressCalculator.calculateOfflineProgress(
            offlineDurationSec = 3600.0,
            maxOfflineHours = 4.0,
            initialFollowers = 100L,
            totalSettlementResidents = 1000L,
            activePreachers = 0,
            preacherIntervalSec = 5.0,
            worshipPerTap = 1.0,
            maxWorship = 5.0,
            followerIntervalSec = 5.0,
            incomePerFollower = 1.0,
            moneyMultiplier = bonusState.finalMoneyMultiplier,
            faithMultiplier = bonusState.finalFaithMultiplier
        )

        assertEquals((offlineResultBase.addedMoney + offlineResultBase.addedFaith) * 1.10,
            offlineResultBonus.addedMoney + offlineResultBonus.addedFaith, 0.001)
    }

    @Test
    fun testConversionTiedToMathematicalCapacityWhenActiveResidentsIsClampedToFiveVisualSprites() {
        val engine = GameEngine()
        val state = engine.gameState.value

        // In real runtime, activeResidents pool holds only 5 visual residents per lane (30 total)
        val visualResidents = MutableList(30) { index ->
            Resident(
                id = "res_$index",
                laneIndex = index % 6,
                maxWorship = 100.0
            )
        }

        setGameState(engine, state.copy(
            laneCapacity = 20,
            multiTargetCount = 20,
            worshipPerTap = 500.0,
            currentMaxWorship = 100.0,
            unconvertedResidentsCount = 1000L,
            convertedFollowersCount = 0L,
            laneResidentsCount = listOf(20L, 20L, 20L, 20L, 20L, 20L),
            activeResidents = visualResidents
        ))

        // Tap lane 0 with 20-resident capacity and 20 multiTargetCount, but only 5 visual residents in lane 0
        engine.tapLane(0)

        val updatedState = engine.gameState.value
        // Math says 20 residents convert, not clamped to 5 visual sprites
        assertEquals(20L, updatedState.convertedFollowersCount)
        assertEquals(980L, updatedState.unconvertedResidentsCount)
        assertEquals(0L, updatedState.laneResidentsCount[0])
    }

    @Test
    fun testPreacherConversionTiedToMathematicalCapacityWhenActiveResidentsIsClampedToFiveVisualSprites() {
        val engine = GameEngine()
        val state = engine.gameState.value

        val visualResidents = MutableList(30) { index ->
            Resident(
                id = "res_$index",
                laneIndex = index % 6,
                maxWorship = 100.0
            )
        }

        setGameState(engine, state.copy(
            unlockedPreachersCount = 1,
            activePreachersCount = 1,
            preacherTickIntervalSec = 1.0,
            laneCapacity = 20,
            multiTargetCount = 20,
            worshipPerTap = 500.0,
            currentMaxWorship = 100.0,
            unconvertedResidentsCount = 1000L,
            convertedFollowersCount = 0L,
            laneResidentsCount = listOf(20L, 20L, 20L, 20L, 20L, 20L),
            activeResidents = visualResidents
        ))

        engine.tick(1.0)

        val updatedState = engine.gameState.value
        assertEquals(20L, updatedState.convertedFollowersCount)
        assertEquals(980L, updatedState.unconvertedResidentsCount)
        // Replenishment tick (1.0s >= 0.5s) refilled lane 0 to capacity 20 from remaining 980 unconverted settlement residents
        assertEquals(20L, updatedState.laneResidentsCount[0])
    }

    @Test
    fun testPreacherConversionPartialWorshipAndLeftoverCarryoverAcrossTicks() {
        val engine = GameEngine()
        val state = engine.gameState.value

        val visualResidents = MutableList(30) { index ->
            Resident(
                id = "res_$index",
                laneIndex = index % 6,
                maxWorship = 100.0
            )
        }

        setGameState(engine, state.copy(
            unlockedPreachersCount = 1,
            activePreachersCount = 1,
            preacherTickIntervalSec = 1.0,
            laneCapacity = 20,
            multiTargetCount = 5,
            worshipPerTap = 40.0,
            currentMaxWorship = 100.0,
            unconvertedResidentsCount = 100L,
            convertedFollowersCount = 0L,
            laneResidentsCount = listOf(20L, 20L, 20L, 20L, 20L, 20L),
            activeResidents = visualResidents
        ))

        // Tick 1: 40 worship added to Lane 0 -> 40/100 (unconverted)
        engine.tick(1.0)
        var s = engine.gameState.value
        assertEquals(0L, s.convertedFollowersCount)
        assertEquals(100L, s.unconvertedResidentsCount)
        val frontLane0Tick1 = s.activeResidents.first { it.laneIndex == 0 && !it.isConverted }
        assertEquals(40.0, frontLane0Tick1.currentWorship, 0.001)

        // Tick 2: 40 more worship added -> 80/100 (unconverted)
        engine.tick(1.0)
        s = engine.gameState.value
        assertEquals(0L, s.convertedFollowersCount)
        assertEquals(100L, s.unconvertedResidentsCount)
        val frontLane0Tick2 = s.activeResidents.first { it.laneIndex == 0 && !it.isConverted }
        assertEquals(80.0, frontLane0Tick2.currentWorship, 0.001)

        // Tick 3: 40 more worship added -> 120 >= 100. Batch of 5 converts! Next batch starts fresh at 0.0 worship (no leftover spillover)
        engine.tick(1.0)
        s = engine.gameState.value
        assertEquals(5L, s.convertedFollowersCount)
        assertEquals(95L, s.unconvertedResidentsCount)
        val frontLane0Tick3 = s.activeResidents.first { it.laneIndex == 0 && !it.isConverted }
        assertEquals(0.0, frontLane0Tick3.currentWorship, 0.001)
    }

    @Test
    fun testAchievementsBabyStepsAndMyEvilLair() {
        val engine = GameEngine()
        val initialChests = engine.gameState.value.compoundItems.find { it.id == "chest" }?.count ?: 0
        assertEquals(0, initialChests)
        assertFalse(engine.gameState.value.isCompoundUnlocked)

        // 1. Convert first resident -> triggers "Baby Steps" (+1 chest even when compound locked)
        engine.tapLane(0)
        engine.tapLane(0)
        engine.tapLane(0)
        engine.tapLane(0)
        engine.tapLane(0)

        val babyStepsToasts = engine.evaluateAchievements()
        assertTrue(babyStepsToasts.any { it.contains("Baby Steps") })
        val babyStepsAch = engine.gameState.value.achievements.find { it.id == "a_baby_steps" }!!
        assertTrue(babyStepsAch.isUnlocked)
        val chestsAfterBabySteps = engine.gameState.value.compoundItems.find { it.id == "chest" }?.count ?: 0
        assertEquals(1, chestsAfterBabySteps)

        // 2. Unlock Compound -> triggers "My evil lair" (+1 chest)
        setGameState(engine, engine.gameState.value.copy(eldritchPoints = 10L))
        engine.buyUpgrade("e_unlock_compound")
        val lairToasts = engine.evaluateAchievements()
        assertTrue(lairToasts.any { it.contains("My evil lair") })
        val lairAch = engine.gameState.value.achievements.find { it.id == "a_my_evil_lair" }!!
        assertTrue(lairAch.isUnlocked)
        val chestsAfterLair = engine.gameState.value.compoundItems.find { it.id == "chest" }?.count ?: 0
        assertEquals(2, chestsAfterLair)
    }

    @Test
    fun testAchievementsBigSpenderAndBillionaire() {
        val engine = GameEngine()
        setGameState(engine, engine.gameState.value.copy(
            money = 2_000_000_000.0,
            maxWorldlyUpgradeCostPaid = 2_000_000.0
        ))

        var toasts = engine.evaluateAchievements()
        assertTrue(toasts.any { it.contains("Big spender") })
        assertFalse(toasts.any { it.contains("Billionaire") })

        val bigSpenderAch = engine.gameState.value.achievements.find { it.id == "a_big_spender" }!!
        assertTrue(bigSpenderAch.isUnlocked)

        setGameState(engine, engine.gameState.value.copy(
            maxWorldlyUpgradeCostPaid = 1_500_000_000.0
        ))

        toasts = engine.evaluateAchievements()
        assertTrue(toasts.any { it.contains("Billionaire") })
        val billionaireAch = engine.gameState.value.achievements.find { it.id == "a_billionaire" }!!
        assertTrue(billionaireAch.isUnlocked)
    }

    @Test
    fun testAchievementsSupernaturalFaithSpending() {
        val engine = GameEngine()
        setGameState(engine, engine.gameState.value.copy(
            maxSuperUpgradeCostPaid = 700_000.0
        ))

        var toasts = engine.evaluateAchievements()
        assertTrue(toasts.any { it.contains("Scary Number") })
        assertFalse(toasts.any { it.contains("Upside Down") })

        val scaryAch = engine.gameState.value.achievements.find { it.id == "a_scary_number" }!!
        assertTrue(scaryAch.isUnlocked)

        setGameState(engine, engine.gameState.value.copy(
            maxSuperUpgradeCostPaid = 1_000_000_000.0
        ))

        toasts = engine.evaluateAchievements()
        assertTrue(toasts.any { it.contains("Upside Down") })
        val upsideDownAch = engine.gameState.value.achievements.find { it.id == "a_upside_down" }!!
        assertTrue(upsideDownAch.isUnlocked)
    }

    @Test
    fun testAchievementsTeleconversionAndThreesACrowd() {
        val engine = GameEngine()
        setGameState(engine, engine.gameState.value.copy(
            multiTargetCount = 30,
            superPreachersCount = 3
        ))

        val toasts = engine.evaluateAchievements()
        assertTrue(toasts.any { it.contains("Teleconversion") })
        assertTrue(toasts.any { it.contains("Three's a crowd") })

        val teleAch = engine.gameState.value.achievements.find { it.id == "a_teleconversion" }!!
        val crowdAch = engine.gameState.value.achievements.find { it.id == "a_threes_a_crowd" }!!
        assertTrue(teleAch.isUnlocked)
        assertTrue(crowdAch.isUnlocked)
        assertEquals(3, teleAch.rewardChests)
        assertEquals(3, crowdAch.rewardChests)
    }

    @Test
    fun testAchievementsBrunchTimeAndTheWorldIsMineOnPrestige() {
        val engine = GameEngine()
        setGameState(engine, engine.gameState.value.copy(
            totalRunConvertedResidents = 8_500_000_000L
        ))

        assertTrue(engine.gameState.value.canPrestige)
        engine.summonGreatOnePrestige()

        val achievements = engine.gameState.value.achievements
        val brunchAch = achievements.find { it.id == "a_brunch_time" }!!
        val worldAch = achievements.find { it.id == "a_world_is_mine" }!!

        assertTrue(brunchAch.isUnlocked)
        assertTrue(worldAch.isUnlocked)
    }

    @Test
    fun testAchievementThatWasFast() {
        // 1. Partial conversion does not unlock "That was fast"
        val engine1 = GameEngine()
        engine1.tapLane(0)
        val toasts1 = engine1.evaluateAchievements()
        val ach1 = engine1.gameState.value.achievements.find { it.id == "a_that_was_fast" }!!
        assertFalse(ach1.isUnlocked)
        assertFalse(toasts1.any { it.contains("That was fast") })

        // 2. Converting entire settlement in one go unlocks "That was fast" (+5 chests)
        val engine2 = GameEngine()
        val totalResidents = engine2.gameState.value.totalResidentsInSettlement
        setGameState(engine2, engine2.gameState.value.copy(
            laneCapacity = totalResidents.toInt(),
            laneResidentsCount = listOf(totalResidents, 0L, 0L, 0L, 0L, 0L),
            multiTargetCount = totalResidents.toInt(),
            worshipPerTap = 100.0,
            currentMaxWorship = 5.0
        ))
        engine2.tapLane(0)
        assertEquals(0L, engine2.gameState.value.unconvertedResidentsCount)
        assertTrue(engine2.gameState.value.hasConvertedEntireSettlementInOneGo)

        val toasts2 = engine2.evaluateAchievements()
        val ach2 = engine2.gameState.value.achievements.find { it.id == "a_that_was_fast" }!!
        assertTrue(ach2.isUnlocked)
        assertEquals(5, ach2.rewardChests)
        assertTrue(toasts2.any { it.contains("That was fast") })
        val chests = engine2.gameState.value.compoundItems.find { it.id == "chest" }?.count ?: 0
        assertEquals(9, chests) // 1 (Baby Steps) + 3 (Teleconversion) + 5 (That was fast) = 9
    }

    @Test
    fun testConvertedEntireSettlementInOneGoPreacherAndOffline() {
        // 1. Offline progress should NOT unlock hasConvertedEntireSettlementInOneGo
        val engineOffline = GameEngine()
        setGameState(engineOffline, engineOffline.gameState.value.copy(
            unlockedPreachersCount = 1,
            activePreachersCount = 1,
            hasConvertedEntireSettlementInOneGo = false
        ))
        engineOffline.applyOfflineProgress(3600.0)
        assertEquals(0L, engineOffline.gameState.value.unconvertedResidentsCount)
        assertFalse(engineOffline.gameState.value.hasConvertedEntireSettlementInOneGo)

        // 2. Single preacher tick converting entire settlement in one tick DOES unlock it
        val engineSingleTick = GameEngine()
        val totalSingle = engineSingleTick.gameState.value.totalResidentsInSettlement
        setGameState(engineSingleTick, engineSingleTick.gameState.value.copy(
            unlockedPreachersCount = 1,
            activePreachersCount = 1,
            laneCapacity = totalSingle.toInt(),
            laneResidentsCount = listOf(totalSingle, 0L, 0L, 0L, 0L, 0L),
            multiTargetCount = totalSingle.toInt(),
            worshipPerTap = 100.0,
            currentMaxWorship = 5.0,
            preacherTickIntervalSec = 1.0,
            hasConvertedEntireSettlementInOneGo = false
        ))
        engineSingleTick.tick(1.0)
        assertEquals(0L, engineSingleTick.gameState.value.unconvertedResidentsCount)
        assertTrue(engineSingleTick.gameState.value.hasConvertedEntireSettlementInOneGo)

        // 3. Multi-tick preacher conversion over multiple ticks does NOT unlock it
        val engineMultiTick = GameEngine()
        val totalMulti = 10L
        setGameState(engineMultiTick, engineMultiTick.gameState.value.copy(
            totalResidentsInSettlement = totalMulti,
            unconvertedResidentsCount = totalMulti,
            convertedFollowersCount = 0L,
            unlockedPreachersCount = 1,
            activePreachersCount = 1,
            laneCapacity = 10,
            laneResidentsCount = listOf(10L, 0L, 0L, 0L, 0L, 0L),
            multiTargetCount = 1,
            worshipPerTap = 100.0,
            currentMaxWorship = 5.0,
            preacherTickIntervalSec = 1.0,
            hasConvertedEntireSettlementInOneGo = false
        ))
        engineMultiTick.tick(1.0)
        assertTrue(engineMultiTick.gameState.value.unconvertedResidentsCount > 0L)
        assertFalse(engineMultiTick.gameState.value.hasConvertedEntireSettlementInOneGo)

        repeat(10) {
            engineMultiTick.tick(1.0)
        }
        assertEquals(0L, engineMultiTick.gameState.value.unconvertedResidentsCount)
        assertFalse(engineMultiTick.gameState.value.hasConvertedEntireSettlementInOneGo)
    }

    @Test
    fun testNewRequestedAchievements() {
        val engine = GameEngine()
        val items = engine.gameState.value.compoundItems.map { it.copy() }
        items.find { it.id == "financing" }?.count = 67
        setGameState(engine, engine.gameState.value.copy(
            compoundItems = items,
            totalDailyChestsClaimed = 30L,
            commendations = mapOf("c_rocket_surgery" to true)
        ))

        val toasts = engine.evaluateAchievements()
        val sixSeven = engine.gameState.value.achievements.find { it.id == "a_six_seven" }!!
        val login7 = engine.gameState.value.achievements.find { it.id == "a_so_you_like_this_huh" }!!
        val login30 = engine.gameState.value.achievements.find { it.id == "a_its_been_how_long" }!!
        val commended = engine.gameState.value.achievements.find { it.id == "a_highly_commended" }!!

        assertTrue(sixSeven.isUnlocked)
        assertEquals(5, sixSeven.rewardChests)
        assertTrue(login7.isUnlocked)
        assertEquals(7, login7.rewardChests)
        assertTrue(login30.isUnlocked)
        assertEquals(10, login30.rewardChests)
        assertTrue(commended.isUnlocked)
        assertEquals(5, commended.rewardChests)

        assertTrue(toasts.any { it.contains("Six Seven") })
        assertTrue(toasts.any { it.contains("So you like this huh") })
        assertTrue(toasts.any { it.contains("It's been how long?!") })
        assertTrue(toasts.any { it.contains("Highly Commended") })
    }

    @Test
    fun testSacrificeYieldUpgrades() {
        val engine = GameEngine()

        // Verify initial sacrifice yield multiplier bonuses are 1.0
        assertEquals(1.0, engine.gameState.value.sacrificeFaithMultiplierBonus, 0.001)
        assertEquals(1.0, engine.gameState.value.sacrificeMoneyMultiplierBonus, 0.001)

        // Give money and buy Worldly upgrade for sacrifice faith yield (w_sacrifice_faith_yield)
        val state1 = engine.gameState.value
        setGameState(engine, state1.copy(money = 100.0))

        assertTrue(engine.buyUpgrade("w_sacrifice_faith_yield"))
        assertEquals(1.5, engine.gameState.value.sacrificeFaithMultiplierBonus, 0.001)
        assertEquals(1.0, engine.gameState.value.sacrificeMoneyMultiplierBonus, 0.001)

        // Give faith and buy Supernatural upgrade for sacrifice money yield (s_sacrifice_money_yield)
        val state2 = engine.gameState.value
        setGameState(engine, state2.copy(faith = 100.0))

        assertTrue(engine.buyUpgrade("s_sacrifice_money_yield"))
        assertEquals(1.5, engine.gameState.value.sacrificeFaithMultiplierBonus, 0.001)
        assertEquals(1.25, engine.gameState.value.sacrificeMoneyMultiplierBonus, 0.001)

        // Set state to ready for sacrifice (50 followers converted, settlement level 1)
        val state3 = engine.gameState.value
        setGameState(engine, state3.copy(
            convertedFollowersCount = 50L,
            unconvertedResidentsCount = 0L,
            money = 0.0,
            faith = 0.0
        ))

        assertTrue(engine.gameState.value.canSacrifice)
        assertTrue(engine.sacrificeSettlement())

        // Base sacrifice rewards for 50 followers at Lvl 1: Money = 50 * 2.0 = 100.0, Faith = 50 * 1.0 = 50.0
        // With 1.25x money bonus: Money payout = 100.0 * 1.25 = 125.0
        // With 1.5x faith bonus: Faith payout = 50.0 * 1.5 = 75.0
        assertEquals(125.0, engine.gameState.value.money, 0.001)
        assertEquals(75.0, engine.gameState.value.faith, 0.001)
    }

    @Test
    fun testEldritchPointBonusAppliesToSacrificeYield() {
        val engine = GameEngine()

        // Give 100 total Eldritch Points obtained
        val state = engine.gameState.value
        setGameState(engine, state.copy(
            eldritchPoints = 100L,
            totalEldritchPointsObtained = 100L,
            convertedFollowersCount = 50L,
            unconvertedResidentsCount = 0L,
            money = 0.0,
            faith = 0.0
        ))

        // 100 EP gives +100% bonus (2.0x multiplier) at 1% base ratio per EP
        assertEquals(2.0, engine.gameState.value.eldritchSacrificeBonusMultiplier, 0.001)
        assertEquals(2.0, engine.gameState.value.finalSacrificeMoneyMultiplier, 0.001)
        assertEquals(2.0, engine.gameState.value.finalSacrificeFaithMultiplier, 0.001)

        assertTrue(engine.sacrificeSettlement())

        // Base sacrifice rewards for 50 followers at Lvl 1: Money = 50 * 2.0 = 100.0, Faith = 50 * 1.0 = 50.0
        // With 2.0x eldritch bonus: Money = 200.0, Faith = 100.0
        assertEquals(200.0, engine.gameState.value.money, 0.001)
        assertEquals(100.0, engine.gameState.value.faith, 0.001)
    }

    @Test
    fun testProfanedBeThyNameUpgradeEffectAndCost() {
        val engine = GameEngine()

        // Find upgrade
        val upgrade = engine.gameState.value.upgrades.find { it.id == "e_profaned_be_thy_name" }
        assertNotNull(upgrade)
        assertEquals("Profaned be thy name", upgrade!!.name)
        assertEquals(30.0, upgrade.baseCost, 0.001)
        assertEquals(1.8, upgrade.costMultiplier, 0.001)
        assertEquals(20, upgrade.maxLevel)
        assertEquals(0.001, upgrade.effectValuePerLevel, 0.0001)

        // Set state with 1000 Eldritch Points
        val state = engine.gameState.value
        setGameState(engine, state.copy(
            eldritchPoints = 1000L,
            totalEldritchPointsObtained = 1000L
        ))

        // Level 0: 1000 EP at 1.0% ratio = +1000% bonus => multiplier = 11.0x
        assertEquals(0.0, engine.gameState.value.sacrificeEldritchRatioBonus, 0.0001)
        assertEquals(11.0, engine.gameState.value.eldritchSacrificeBonusMultiplier, 0.001)

        // Buy 1 level for 30 EP
        assertTrue(engine.buyUpgrade("e_profaned_be_thy_name"))
        // EP should decrease by 30 => 970 EP
        assertEquals(970L, engine.gameState.value.eldritchPoints)

        // Level 1: ratio bonus is +0.1% (0.001) => total ratio 1.1% (0.011)
        // 1000 total EP obtained at 1.1% ratio = +1100% bonus => multiplier = 12.0x
        assertEquals(0.001, engine.gameState.value.sacrificeEldritchRatioBonus, 0.0001)
        assertEquals(12.0, engine.gameState.value.eldritchSacrificeBonusMultiplier, 0.001)

        // Next level cost: 30 * 1.8 = 54
        val upAfter1 = engine.gameState.value.upgrades.first { it.id == "e_profaned_be_thy_name" }
        assertEquals(1, upAfter1.currentLevel)
        assertEquals(54.0, engine.gameState.value.getUpgradeCost(upAfter1), 0.001)

        // Max out the upgrade to level 20 (level 20 cost scaling requires ~39M EP total)
        setGameState(engine, engine.gameState.value.copy(eldritchPoints = 100_000_000L))
        var currentUp = engine.gameState.value.upgrades.first { it.id == "e_profaned_be_thy_name" }
        while (!currentUp.isMaxed) {
            assertTrue(engine.buyUpgrade("e_profaned_be_thy_name"))
            currentUp = engine.gameState.value.upgrades.first { it.id == "e_profaned_be_thy_name" }
        }

        val maxedUp = engine.gameState.value.upgrades.first { it.id == "e_profaned_be_thy_name" }
        assertEquals(20, maxedUp.currentLevel)
        assertTrue(maxedUp.isMaxed)

        // Reset points to 1000 so maxOf(totalEldritchPointsObtained, eldritchPoints) == 1000
        setGameState(engine, engine.gameState.value.copy(eldritchPoints = 1000L, totalEldritchPointsObtained = 1000L))

        // Level 20: ratio bonus is +2.0% (0.02) => total ratio 3.0% (0.03)
        // 1000 total EP obtained at 3.0% ratio = +3000% bonus => multiplier = 31.0x
        assertEquals(0.02, engine.gameState.value.sacrificeEldritchRatioBonus, 0.0001)
        assertEquals(31.0, engine.gameState.value.eldritchSacrificeBonusMultiplier, 0.001)
    }

    @Test
    fun testOfflineVsOnlineEquivalence() {
        val engineOnline = GameEngine()
        val engineOffline = GameEngine()

        val customState = engineOnline.gameState.value.copy(
            convertedFollowersCount = 100L,
            unconvertedResidentsCount = 400L,
            totalResidentsInSettlement = 500L,
            bonusFollowersCount = 50L,
            activePreachersCount = 2,
            superPreachersCount = 1,
            superPreacherLanesCount = 2,
            superPreacherBonusPerNormal = 0.05,
            followerTickIntervalSec = 0.5,
            preacherTickIntervalSec = 0.5,
            worshipPerTap = 5.0,
            currentMaxWorship = 5.0,
            multiTargetCount = 2,
            laneCapacity = 10,
            laneResidentsCount = listOf(10L, 10L, 10L, 10L, 10L, 10L),
            money = 0.0,
            faith = 0.0
        )

        setGameState(engineOnline, customState)
        setGameState(engineOffline, customState)

        // Run 100 seconds online in 0.1s steps
        repeat(1000) {
            engineOnline.tick(0.1)
        }

        // Run 100 seconds offline
        engineOffline.applyOfflineProgress(100.0)

        val onlineState = engineOnline.gameState.value
        val offlineState = engineOffline.gameState.value

        assertEquals(onlineState.convertedFollowersCount, offlineState.convertedFollowersCount)
        assertEquals(onlineState.unconvertedResidentsCount, offlineState.unconvertedResidentsCount)
        assertEquals(onlineState.money + onlineState.faith, offlineState.money + offlineState.faith, (onlineState.money + onlineState.faith) * 0.15)
    }

    @Test
    fun testBuyAllUpgradesRequiresCompoundUnlocked() {
        val engine = GameEngine()
        val state = engine.gameState.value.copy(
            isCompoundUnlocked = false,
            money = 10000.0,
            faith = 10000.0
        )
        setGameState(engine, state)

        assertFalse(engine.buyAllUpgrades(UpgradeCategory.WORLDLY))
        assertFalse(engine.buyAllUpgrades(UpgradeCategory.SUPERNATURAL))
    }

    @Test
    fun testBuyAllWorldlyUpgradesInCostAscendingOrder() {
        val engine = GameEngine()
        val initialMoney = 5000.0
        val state = engine.gameState.value.copy(
            isCompoundUnlocked = true,
            money = initialMoney
        )
        setGameState(engine, state)

        val success = engine.buyAllUpgrades(UpgradeCategory.WORLDLY)
        assertTrue(success)

        val updatedState = engine.gameState.value
        assertTrue("Money should be spent", updatedState.money < initialMoney)

        // Verify that worldly upgrades were upgraded
        val worldlyUpgrades = updatedState.upgrades.filter { it.category == UpgradeCategory.WORLDLY }
        val totalLevels = worldlyUpgrades.sumOf { it.currentLevel }
        assertTrue("At least one worldly upgrade level bought", totalLevels > 0)
    }

    @Test
    fun testBuyAllSupernaturalUpgradesInCostAscendingOrder() {
        val engine = GameEngine()
        val initialFaith = 5000.0
        val state = engine.gameState.value.copy(
            isCompoundUnlocked = true,
            faith = initialFaith
        )
        setGameState(engine, state)

        val success = engine.buyAllUpgrades(UpgradeCategory.SUPERNATURAL)
        assertTrue(success)

        val updatedState = engine.gameState.value
        assertTrue("Faith should be spent", updatedState.faith < initialFaith)

        // Verify that supernatural upgrades were upgraded
        val supernaturalUpgrades = updatedState.upgrades.filter { it.category == UpgradeCategory.SUPERNATURAL }
        val totalLevels = supernaturalUpgrades.sumOf { it.currentLevel }
        assertTrue("At least one supernatural upgrade level bought", totalLevels > 0)
    }

    @Test
    fun testAutoSacrificeUpgradeAndMechanics() {
        val engine = GameEngine()

        // 1. Verify auto-sacrifice upgrade exists in default upgrades
        val autoUpgrade = engine.gameState.value.upgrades.firstOrNull { it.id == "e_auto_sacrifice" }
        assertNotNull(autoUpgrade)
        assertEquals("You like autoplay, don't you?", autoUpgrade?.name)
        assertEquals(1500.0, autoUpgrade?.baseCost ?: 0.0, 0.001)
        assertEquals(1, autoUpgrade?.maxLevel ?: 0)
        assertFalse(engine.gameState.value.isAutoSacrificeUnlocked)
        assertFalse(engine.gameState.value.isAutoSacrificeActive)

        // 2. Buy auto-sacrifice upgrade
        setGameState(engine, engine.gameState.value.copy(eldritchPoints = 2000L))
        assertTrue(engine.buyUpgrade("e_auto_sacrifice"))
        assertTrue(engine.gameState.value.isAutoSacrificeUnlocked)

        // 3. Toggle auto-sacrifice to active
        engine.setAutoSacrificeActive(true)
        assertTrue(engine.gameState.value.isAutoSacrificeActive)

        // 4. Set settlement as 100% converted (canSacrifice == true) and set furthest level = 5
        val state = engine.gameState.value
        val questsWithFurthestLevel = state.quests.map {
            if (it.id == "q_settlement_level") it.copy(currentProgress = 5.0) else it
        }
        setGameState(engine, state.copy(
            convertedFollowersCount = state.totalResidentsInSettlement,
            unconvertedResidentsCount = 0L,
            quests = questsWithFurthestLevel
        ))
        assertTrue(engine.gameState.value.canSacrifice)
        assertEquals(1, engine.gameState.value.settlementLevel)
        assertTrue(engine.gameState.value.isBelowFurthestLevel)

        // 5. Tick engine -> auto-sacrifice should automatically trigger and advance settlement level to 2
        engine.tick(0.1)

        assertEquals(2, engine.gameState.value.settlementLevel)
        assertEquals(0L, engine.gameState.value.convertedFollowersCount)
        assertEquals(1L, engine.gameState.value.totalSacrificesCount)
        assertTrue(engine.gameState.value.money > 0.0)
        assertTrue(engine.gameState.value.faith > 0.0)
    }

    @Test
    fun testAutoSacrificeOfflineProgressRollsForward() {
        val engine = GameEngine()

        val questsWithFurthestLevel = engine.gameState.value.quests.map {
            if (it.id == "q_settlement_level") it.copy(currentProgress = 10.0) else it
        }
        // Unlock auto-sacrifice and set active
        setGameState(engine, engine.gameState.value.copy(
            eldritchPoints = 2000L,
            worshipPerTap = 50.0,
            unlockedPreachersCount = 5,
            activePreachersCount = 5,
            preacherTickIntervalSec = 0.5,
            quests = questsWithFurthestLevel
        ))
        assertTrue(engine.buyUpgrade("e_auto_sacrifice"))
        engine.setAutoSacrificeActive(true)

        // Simulate 2 hours offline with fast conversion rate and auto-sacrifice enabled
        engine.applyOfflineProgress(7200.0)

        val postState = engine.gameState.value
        assertTrue("Settlement level should roll forward offline", postState.settlementLevel > 1)
        assertTrue("Settlement level should not exceed furthest level (10)", postState.settlementLevel <= 10)
        assertTrue("Total sacrifices performed offline should be > 0", postState.totalSacrificesCount > 0L)
        assertTrue("Earned money from offline sacrifices", postState.money > 0.0)
        assertTrue("Earned faith from offline sacrifices", postState.faith > 0.0)
    }

    @Test
    fun testAutoSacrificeDisabledOnHighestLevel() {
        val engine = GameEngine()

        val questsWithHighestLevel5 = engine.gameState.value.quests.map {
            if (it.id == "q_settlement_level") it.copy(currentProgress = 5.0) else it
        }
        setGameState(engine, engine.gameState.value.copy(
            eldritchPoints = 2000L,
            settlementLevel = 5,
            quests = questsWithHighestLevel5
        ))
        assertTrue(engine.buyUpgrade("e_auto_sacrifice"))
        engine.setAutoSacrificeActive(true)

        assertEquals(5, engine.gameState.value.settlementLevel)
        assertEquals(5, engine.gameState.value.highestSettlementLevel)
        assertFalse("Should not be below furthest level when at highest level reached", engine.gameState.value.isBelowFurthestLevel)

        // 1. Set 100% converted on level 5
        val state = engine.gameState.value
        setGameState(engine, state.copy(
            convertedFollowersCount = state.totalResidentsInSettlement,
            unconvertedResidentsCount = 0L
        ))
        assertTrue(engine.gameState.value.canSacrifice)

        // 2. Tick engine -> auto-sacrifice must NOT trigger because we are on highest level reached
        engine.tick(0.1)
        assertEquals(5, engine.gameState.value.settlementLevel)
        assertEquals(0L, engine.gameState.value.totalSacrificesCount)

        // 3. Offline progress -> auto-sacrifice must NOT progress past level 5
        engine.applyOfflineProgress(7200.0)
        assertEquals(5, engine.gameState.value.settlementLevel)
    }

    @Test
    fun testSlipperyCoinsUpgradeVisibilityAndEffect() {
        val engine = GameEngine()
        val slipperyCoins = engine.gameState.value.upgrades.first { it.id == "w_slippery_coins" }
        val followerSpeed = engine.gameState.value.upgrades.first { it.id == "s_follower_speed" }

        // 1. Initially hidden because followerSpeed ("Spend like no tomorrow!") is not maxed
        assertFalse("Slippery coins should be hidden before s_follower_speed is maxed", engine.gameState.value.isUpgradeVisible(slipperyCoins))
        assertFalse("Cannot buy hidden upgrade", engine.buyUpgrade("w_slippery_coins"))

        // 2. Max out followerSpeed (level 20)
        followerSpeed.currentLevel = 20
        assertTrue("Slippery coins should be visible when s_follower_speed is maxed", engine.gameState.value.isUpgradeVisible(slipperyCoins))

        // 3. Buy Slippery coins upgrade
        val stateWithMoney = engine.gameState.value.copy(money = 2_000_000_000.0)
        setGameState(engine, stateWithMoney)
        assertTrue("Should buy Slippery coins upgrade when visible and affordable", engine.buyUpgrade("w_slippery_coins"))
        assertEquals(1, slipperyCoins.currentLevel)
        assertEquals(0.01, engine.gameState.value.slipperyCoinsChance, 0.0001)

        // Cost scaling check: base 1.5B, multiplier 1.6
        assertEquals(1_500_000_000.0 * 1.6, slipperyCoins.currentCost, 0.01)
        assertEquals(50, slipperyCoins.maxLevel)
    }

    @Test
    fun testBringYourMomUpgradeVisibilityAndEffect() {
        val engine = GameEngine()
        val bringYourMom = engine.gameState.value.upgrades.first { it.id == "s_bring_your_mom" }
        val preacherSpeed = engine.gameState.value.upgrades.first { it.id == "w_preacher_speed" }

        // 1. Initially hidden because preacherSpeed ("Better pamphlets") is not maxed
        assertFalse("Bring your mom too! should be hidden before w_preacher_speed is maxed", engine.gameState.value.isUpgradeVisible(bringYourMom))
        assertFalse("Cannot buy hidden upgrade", engine.buyUpgrade("s_bring_your_mom"))

        // 2. Max out preacherSpeed (level 20)
        preacherSpeed.currentLevel = 20
        assertTrue("Bring your mom too! should be visible when w_preacher_speed is maxed", engine.gameState.value.isUpgradeVisible(bringYourMom))

        // 3. Buy Bring your mom too! upgrade
        val stateWithFaith = engine.gameState.value.copy(faith = 2_000_000_000.0)
        setGameState(engine, stateWithFaith)
        assertTrue("Should buy Bring your mom too! upgrade when visible and affordable", engine.buyUpgrade("s_bring_your_mom"))
        assertEquals(1, bringYourMom.currentLevel)
        assertEquals(0.01, engine.gameState.value.bringYourMomChance, 0.0001)

        // Cost scaling check: base 1.5B, multiplier 1.6
        assertEquals(1_500_000_000.0 * 1.6, bringYourMom.currentCost, 0.01)
        assertEquals(50, bringYourMom.maxLevel)
    }

    @Test
    fun testBringYourMomConvertsFromUnqueuedPoolAndDoesNotUseLaneResidents() {
        val engine = GameEngine(initialTutorialStep = 6)
        val initialState = engine.gameState.value.copy(
            tutorialStep = 6,
            unconvertedResidentsCount = 61L,
            convertedFollowersCount = 0L,
            unlockedPreachersCount = 1,
            activePreachersCount = 1,
            bringYourMomChance = 1.0, // Guaranteed trigger
            worshipPerTap = 100.0,
            currentMaxWorship = 10.0, // Preacher will convert instantly
            preacherTickIntervalSec = 0.5,
            laneCapacity = 10,
            laneResidentsCount = listOf(10L, 10L, 10L, 10L, 10L, 10L) // 60 queued in lanes, 1 in un-queued pool
        )
        setGameState(engine, initialState)

        // Run 0.5s tick: preacher converts 1 resident in lane 0; Bring your mom converts 1 from unqueued pool.
        engine.tick(0.5)

        val stateAfterTick = engine.gameState.value

        // Preacher converted 1 resident from lane 0.
        // Bring your mom converted 1 extra resident from un-queued remaining pool (leaving 0 unqueued).
        // Total converted should be 2.
        assertEquals(2L, stateAfterTick.convertedFollowersCount)
        assertEquals(59L, stateAfterTick.unconvertedResidentsCount)

        // Lane 0 was decremented by preacher only (to 9). Since unqueued pool had only 1 which was used by Bring Your Mom,
        // no unassigned residents remain to replenish lane 0.
        // Total lane count is 59 (showing 1 resident consumed from lanes by preacher, and 1 consumed from unqueued pool).
        assertEquals(59L, stateAfterTick.laneResidentsCount.sum())
        assertEquals(listOf(9L, 10L, 10L, 10L, 10L, 10L), stateAfterTick.laneResidentsCount)
    }

    @Test
    fun testBringYourMomDoesNotTriggerWhenUnqueuedPoolIsEmpty() {
        val engine = GameEngine(initialTutorialStep = 6)
        val initialState = engine.gameState.value.copy(
            tutorialStep = 6,
            unconvertedResidentsCount = 60L,
            convertedFollowersCount = 0L,
            unlockedPreachersCount = 1,
            activePreachersCount = 1,
            bringYourMomChance = 1.0, // Guaranteed trigger if pool available
            worshipPerTap = 100.0,
            currentMaxWorship = 10.0,
            preacherTickIntervalSec = 0.5,
            laneCapacity = 10,
            laneResidentsCount = listOf(10L, 10L, 10L, 10L, 10L, 10L) // 60 residents in lanes, 0 un-queued pool!
        )
        setGameState(engine, initialState)

        // Run one preacher tick
        engine.tick(0.5)

        val stateAfterTick = engine.gameState.value

        // Preacher converted 1 resident from lane 0.
        // Bring your mom cannot convert extra because unqueued remaining pool is 0.
        // Total converted should be 1.
        assertEquals(1L, stateAfterTick.convertedFollowersCount)
        assertEquals(59L, stateAfterTick.unconvertedResidentsCount)
        assertEquals(59L, stateAfterTick.laneResidentsCount.sum())
    }

    @Test
    fun testMegachurchAndInGoldUpgradeVisibilityAndEffect() {
        val engine = GameEngine()
        val megachurch = engine.gameState.value.upgrades.first { it.id == "w_megachurch" }
        val slipperyCoins = engine.gameState.value.upgrades.first { it.id == "w_slippery_coins" }
        val inGold = engine.gameState.value.upgrades.first { it.id == "s_in_gold" }
        val bringYourMom = engine.gameState.value.upgrades.first { it.id == "s_bring_your_mom" }

        assertFalse("Megachurch should be hidden before w_slippery_coins is maxed", engine.gameState.value.isUpgradeVisible(megachurch))
        assertFalse("In gold we trust should be hidden before s_bring_your_mom is maxed", engine.gameState.value.isUpgradeVisible(inGold))

        slipperyCoins.currentLevel = 50
        bringYourMom.currentLevel = 50

        assertTrue("Megachurch should be visible when w_slippery_coins is maxed", engine.gameState.value.isUpgradeVisible(megachurch))
        assertTrue("In gold we trust should be visible when s_bring_your_mom is maxed", engine.gameState.value.isUpgradeVisible(inGold))

        val stateWithCurrency = engine.gameState.value.copy(
            money = 600_000_000_000_000_000.0,
            faith = 600_000_000_000_000_000.0
        )
        setGameState(engine, stateWithCurrency)

        assertTrue("Should buy Megachurch upgrade when visible and affordable", engine.buyUpgrade("w_megachurch"))
        assertEquals(1, megachurch.currentLevel)
        assertEquals(0.01, engine.gameState.value.faithToMoney, 0.0001)

        assertTrue("Should buy In gold we trust upgrade when visible and affordable", engine.buyUpgrade("s_in_gold"))
        assertEquals(1, inGold.currentLevel)
        assertEquals(0.01, engine.gameState.value.moneyToFaith, 0.0001)
    }

    @Test
    fun testOutsourcing2UpgradeVisibility() {
        val engine = GameEngine()
        val outsourcing2 = engine.gameState.value.upgrades.first { it.id == "e_outsourcing_2" }

        assertFalse("Outsourcing II should be hidden when c_outsourcing_2 commendation is locked", engine.gameState.value.isUpgradeVisible(outsourcing2))

        val stateWithCommendation = engine.gameState.value.copyWithCommendation("c_outsourcing_2", true)
        setGameState(engine, stateWithCommendation)

        assertTrue("Outsourcing II should be visible when c_outsourcing_2 commendation is unlocked", engine.gameState.value.isUpgradeVisible(outsourcing2))
    }

    @Test
    fun testOnlineOnlyUpgradesDoNotApplyInOfflineProgress() {
        val result = OfflineProgressCalculator.calculateOfflineProgress(
            offlineDurationSec = 10.0,
            maxOfflineHours = 4.0,
            initialFollowers = 100L,
            totalSettlementResidents = 1000L,
            activePreachers = 2,
            preacherIntervalSec = 5.0,
            worshipPerTap = 5.0,
            maxWorship = 5.0,
            followerIntervalSec = 5.0,
            incomePerFollower = 1.0
        )

        assertTrue(result.addedMoney > 0.0)
        assertTrue(result.newlyConvertedFollowers > 0L)
    }

    @Test
    fun testOfflineProgressResultIncludesAutoSacrificeUnlockedAndSacrificesCount() {
        val engine = GameEngine()
        val questsWithFurthestLevel = engine.gameState.value.quests.map {
            if (it.id == "q_settlement_level") it.copy(currentProgress = 5.0) else it
        }
        setGameState(engine, engine.gameState.value.copy(
            eldritchPoints = 2000L,
            worshipPerTap = 50.0,
            unlockedPreachersCount = 5,
            activePreachersCount = 5,
            preacherTickIntervalSec = 0.5,
            quests = questsWithFurthestLevel
        ))
        assertTrue(engine.buyUpgrade("e_auto_sacrifice"))
        engine.setAutoSacrificeActive(true)

        val result = engine.applyOfflineProgress(7200.0)
        assertTrue("isAutoSacrificeUnlocked should be true in result when unlocked", result.isAutoSacrificeUnlocked)
        assertTrue("totalSacrificesPerformed should be > 0", result.totalSacrificesPerformed > 0L)
    }

    @Test
    fun testOfflineProgressWithAutoSacrificeLockedIsFalseInResult() {
        val engine = GameEngine()
        val result = engine.applyOfflineProgress(3600.0)
        assertFalse("isAutoSacrificeUnlocked should be false when not unlocked", result.isAutoSacrificeUnlocked)
        assertEquals(0L, result.totalSacrificesPerformed)
    }

    @Test
    fun testAutoSacrificeOfflineProgressDoesNotTriggerWhenNotUnlocked() {
        val engine = GameEngine()
        val questsWithHighestLevel10 = engine.gameState.value.quests.map {
            if (it.id == "q_settlement_level") it.copy(currentProgress = 10.0) else it
        }
        val state = engine.gameState.value
        setGameState(engine, state.copy(
            settlementLevel = 1,
            quests = questsWithHighestLevel10,
            isAutoSacrificeActive = true,
            convertedFollowersCount = state.totalResidentsInSettlement,
            unconvertedResidentsCount = 0L
        ))
        assertFalse("Auto sacrifice should be locked", engine.gameState.value.isAutoSacrificeUnlocked)
        assertTrue("Auto sacrifice active setting is true", engine.gameState.value.isAutoSacrificeActive)
        assertTrue("Settlement level is below highest level", engine.gameState.value.isBelowFurthestLevel)

        val result = engine.applyOfflineProgress(3600.0)

        assertEquals("Should perform 0 sacrifices because feature is locked", 0L, result.totalSacrificesPerformed)
        assertEquals("Settlement level should remain 1", 1, result.finalSettlementLevel)
        assertEquals("Settlement level in engine state should remain 1", 1, engine.gameState.value.settlementLevel)
    }

    @Test
    fun testOfflineProgressCalculatorDirectCallRequiresBothUnlockedAndEnabled() {
        val resultLocked = OfflineProgressCalculator.calculateOfflineProgress(
            offlineDurationSec = 3600.0,
            maxOfflineHours = 4.0,
            initialSettlementLevel = 1,
            highestSettlementLevel = 10,
            totalSettlementResidents = 10L,
            initialConvertedFollowers = 10L,
            activePreachers = 1,
            preacherIntervalSec = 1.0,
            worshipPerTap = 1.0,
            maxWorship = 1.0,
            followerIntervalSec = 1.0,
            incomePerFollower = 1.0,
            isAutoSacrificeEnabled = true,
            isAutoSacrificeUnlocked = false
        )
        assertEquals(0L, resultLocked.totalSacrificesPerformed)
        assertEquals(1, resultLocked.finalSettlementLevel)

        val resultUnlocked = OfflineProgressCalculator.calculateOfflineProgress(
            offlineDurationSec = 3600.0,
            maxOfflineHours = 4.0,
            initialSettlementLevel = 1,
            highestSettlementLevel = 10,
            totalSettlementResidents = 10L,
            initialConvertedFollowers = 10L,
            activePreachers = 1,
            preacherIntervalSec = 1.0,
            worshipPerTap = 1.0,
            maxWorship = 1.0,
            followerIntervalSec = 1.0,
            incomePerFollower = 1.0,
            isAutoSacrificeEnabled = true,
            isAutoSacrificeUnlocked = true
        )
        assertTrue(resultUnlocked.totalSacrificesPerformed > 0L)
        assertTrue(resultUnlocked.finalSettlementLevel > 1)
    }

    @Test
    fun testTutorialStepFlow1Through5() {
        val engine = GameEngine(initialTutorialStep = 1)
        setGameState(engine, engine.gameState.value.copy(worshipPerTap = 10.0))

        // Step 1: Paused, top left resident highlight
        assertEquals(1, engine.gameState.value.tutorialStep)
        assertTrue(engine.gameState.value.isTutorialPaused)

        // Tapping other lanes in Step 1 should be ignored
        val initialUnconverted = engine.gameState.value.unconvertedResidentsCount
        engine.tapLane(1)
        assertEquals(initialUnconverted, engine.gameState.value.unconvertedResidentsCount)
        assertEquals(1, engine.gameState.value.tutorialStep)

        // Tapping lane 0 converts resident and advances to Step 2
        engine.tapLane(0)
        assertTrue(engine.gameState.value.convertedFollowersCount > 0)
        assertEquals(2, engine.gameState.value.tutorialStep)
        assertTrue(engine.gameState.value.isTutorialPaused)

        // Advance from Step 2 -> Step 3 (waiting for income)
        engine.advanceTutorialFromStep2()
        assertEquals(3, engine.gameState.value.tutorialStep)
        assertFalse(engine.gameState.value.isStep3Active)
        assertFalse(engine.gameState.value.isTutorialPaused)

        // Ensure sufficient followers so BinomialYieldCalculator produces income on tick
        setGameState(engine, engine.gameState.value.copy(convertedFollowersCount = 50L))
        assertEquals(3, engine.gameState.value.tutorialStep)
        assertFalse(engine.gameState.value.isStep3Active)

        // Tick game loop by 6.0s (exceeding initial 5.0s follower interval) to produce first income
        engine.tick(6.0)
        assertTrue(engine.gameState.value.money > 0.0 || engine.gameState.value.faith > 0.0)
        assertTrue(engine.gameState.value.isStep3Active)
        assertTrue(engine.gameState.value.isTutorialPaused)
        assertTrue(engine.gameState.value.isTutorialPaused)

        // Advance from Step 3 -> Step 4
        engine.advanceTutorialFromStep3()
        assertEquals(4, engine.gameState.value.tutorialStep)
        assertFalse(engine.gameState.value.isStep3Active)
        assertTrue(engine.gameState.value.isTutorialPaused)

        // Advance from Step 4 -> Step 5
        engine.advanceTutorialFromStep4()
        assertEquals(5, engine.gameState.value.tutorialStep)
        assertFalse(engine.gameState.value.isTutorialPaused)
        assertFalse(engine.gameState.value.isStep5HighlightActive)

        // In Step 5, when total run converted < 500, highlight is not active
        setGameState(engine, engine.gameState.value.copy(totalRunConvertedResidents = 499L))
        assertFalse(engine.gameState.value.isStep5HighlightActive)

        // When total run converted >= 500, highlight becomes active
        setGameState(engine, engine.gameState.value.copy(totalRunConvertedResidents = 500L))
        assertTrue(engine.gameState.value.isStep5HighlightActive)

        // Completing tutorial moves to Step 6
        engine.completeTutorial()
        assertEquals(6, engine.gameState.value.tutorialStep)
        assertFalse(engine.gameState.value.isStep5HighlightActive)
        assertFalse(engine.gameState.value.isTutorialPaused)
    }

    @Test
    fun testPrestigePreservesTutorialStep() {
        val engine = GameEngine(initialTutorialStep = 6)
        setGameState(engine, engine.gameState.value.copy(
            totalRunConvertedResidents = 500L,
            tutorialStep = 6
        ))

        assertTrue(engine.gameState.value.canPrestige)
        assertTrue(engine.summonGreatOnePrestige())

        assertEquals("Tutorial step 6 should be preserved after prestige", 6, engine.gameState.value.tutorialStep)
        assertFalse("Tutorial should not be paused after prestige", engine.gameState.value.isTutorialPaused)
    }

    @Test
    fun testBrandNameGearCarePackagesDoubleRoll() {
        val engine = GameEngine()
        val items = engine.gameState.value.compoundItems.map { it.copy() }
        val chestItem = items.find { it.id == "chest" }!!
        chestItem.count = 10
        setGameState(engine, engine.gameState.value.copyWithCommendation("c_brand_name_gear", false).copy(compoundItems = items))

        val resultSingle = engine.openChest()
        val countSingle = resultSingle.sumOf { it.count }
        assertEquals("Without Brand Name Gear, 1 chest awards 1 item (or 25 if jackpot)", if (resultSingle.any { it.id == "chest" && it.count == 25 }) 25 else 1, countSingle)

        engine.setBrandNameGearUnlocked(true)
        val itemsUnlocked = engine.gameState.value.compoundItems.map { it.copy() }
        val chestItemUnlocked = itemsUnlocked.find { it.id == "chest" }!!
        chestItemUnlocked.count = 10
        setGameState(engine, engine.gameState.value.copyWithCommendation("c_brand_name_gear", true).copy(compoundItems = itemsUnlocked))

        val resultDouble = engine.openChest()
        val countDouble = resultDouble.sumOf { it.count }
        assertEquals("With Brand Name Gear, 1 chest awards 2 items (or 25 if jackpot)", if (resultDouble.any { it.id == "chest" && it.count == 25 }) 25 else 2, countDouble)
    }

    @Test
    fun testBrandNameGearOccultBookBonus() {
        val engine = GameEngine()
        setGameState(engine, engine.gameState.value.copy(money = 1000.0))
        engine.buyUpgrade("w_tap_power") // base worshipPerTap = 2.0

        val items = engine.gameState.value.compoundItems.map { it.copy() }
        items.find { it.id == "occult_book" }!!.count = 10
        setGameState(engine, engine.gameState.value.copy(compoundItems = items))

        engine.setBrandNameGearUnlocked(false)
        val worshipLocked = engine.gameState.value.worshipPerTap
        assertEquals(2.0, worshipLocked, 0.001)

        engine.setBrandNameGearUnlocked(true)
        val worshipUnlocked = engine.gameState.value.worshipPerTap
        assertEquals(2.02, worshipUnlocked, 0.001)
    }

    @Test
    fun testBrandNameGearFancyRitualsBonus() {
        val engine = GameEngine()
        val items = engine.gameState.value.compoundItems.map { it.copy() }
        items.find { it.id == "fancy_ritual" }!!.count = 3
        setGameState(engine, engine.gameState.value.copyWithCommendation("c_brand_name_gear", false).copy(compoundItems = items))

        assertEquals(1, engine.gameState.value.multiTargetCount)

        engine.setBrandNameGearUnlocked(true)
        assertEquals(2, engine.gameState.value.multiTargetCount)
    }

    @Test
    fun testBrandNameGearFinancingEldritchDiscount() {
        val engine = GameEngine()
        val items = engine.gameState.value.compoundItems.map { it.copy() }
        items.find { it.id == "financing" }!!.count = 5
        setGameState(engine, engine.gameState.value.copyWithCommendation("c_brand_name_gear", false).copy(compoundItems = items))

        val eldritchUpgrade = engine.gameState.value.upgrades.find { it.category == UpgradeCategory.ELDRITCH }!!
        val costWithoutBrandName = engine.gameState.value.getUpgradeCost(eldritchUpgrade)
        assertEquals(eldritchUpgrade.baseCost, costWithoutBrandName, 0.001)

        engine.setBrandNameGearUnlocked(true)
        val costWithBrandName = engine.gameState.value.getUpgradeCost(eldritchUpgrade)
        val expectedCost = eldritchUpgrade.baseCost * 0.99.pow(5.0)
        assertEquals(expectedCost, costWithBrandName, 0.001)
    }

    @Test
    fun testBrandNameGearCultMerchSlipperyCoinsMultiplier() {
        val engine = GameEngine()
        val items = engine.gameState.value.compoundItems.map { it.copy() }
        items.find { it.id == "merch" }!!.count = 20
        setGameState(engine, engine.gameState.value.copyWithCommendation("c_brand_name_gear", false).copy(compoundItems = items))

        assertEquals(2.0, engine.gameState.value.slipperyCoinsMultiplier, 0.001)

        engine.setBrandNameGearUnlocked(true)
        assertEquals(4.0, engine.gameState.value.slipperyCoinsMultiplier, 0.001)
    }

    @Test
    fun testBrandNameGearRlyehPortalPreacherRequirementReduction() {
        val engine = GameEngine()
        val items = engine.gameState.value.compoundItems.map { it.copy() }
        items.find { it.id == "rlyeh_portal" }!!.count = 25
        setGameState(engine, engine.gameState.value.copyWithCommendation("c_brand_name_gear", false).copy(compoundItems = items))

        val baseReq = PreacherManager.calculateRequirementForPreacher(0)
        assertEquals(100L, baseReq)
        assertEquals(100L, engine.gameState.value.nextPreacherRequirement)

        engine.setBrandNameGearUnlocked(true)
        assertEquals(50L, engine.gameState.value.nextPreacherRequirement)
    }

    @Test
    fun testCompoundItemDescriptionsUpdateWithBrandNameGear() {
        val engine = GameEngine()
        val itemsLocked = engine.gameState.value.compoundItems
        assertTrue(itemsLocked.find { it.id == "occult_book" }!!.description.contains("+2% Eldritch Points"))
        assertFalse(itemsLocked.find { it.id == "occult_book" }!!.description.contains("total conversion rate"))

        engine.setBrandNameGearUnlocked(true)
        val itemsUnlocked = engine.gameState.value.compoundItems
        assertTrue(itemsUnlocked.find { it.id == "occult_book" }!!.description.contains("total conversion rate"))
        assertTrue(itemsUnlocked.find { it.id == "fancy_ritual" }!!.description.contains("base target count"))
        assertTrue(itemsUnlocked.find { it.id == "financing" }!!.description.contains("Eldritch"))
        assertTrue(itemsUnlocked.find { it.id == "merch" }!!.description.contains("Slippery Coins multiplier"))
        assertTrue(itemsUnlocked.find { it.id == "rlyeh_portal" }!!.description.contains("preacher unlocking requirement"))
    }

    @Test
    fun testBoomingBusinessSkillIncreasesLaneCapMultiplier() {
        val engine = GameEngine()
        val upgrades = engine.gameState.value.upgrades.map { it.copy() }
        upgrades.find { it.id == "e_lane_cap_mult" }!!.currentLevel = 2
        setGameState(engine, engine.gameState.value.copyWithCommendation("c_booming_business", false).copy(upgrades = upgrades))
        engine.setBoomingBusinessUnlocked(false)

        assertEquals(2, engine.gameState.value.laneCapacity)

        engine.setBoomingBusinessUnlocked(true)
        assertEquals(3, engine.gameState.value.laneCapacity)

        val upgradeDesc = engine.gameState.value.upgrades.find { it.id == "e_lane_cap_mult" }!!.description
        assertTrue(upgradeDesc.contains("by 1.75"))
    }

    @Test
    fun testHowLoudCanTheyGetSkillIncreasesMultiTargetMultiplier() {
        val engine = GameEngine()
        val upgrades = engine.gameState.value.upgrades.map { it.copy() }
        upgrades.find { it.id == "e_multi_target_mult" }!!.currentLevel = 2
        setGameState(engine, engine.gameState.value.copyWithCommendation("c_how_loud_can_they_get", false).copy(upgrades = upgrades))
        engine.setHowLoudCanTheyGetUnlocked(false)

        assertEquals(2, engine.gameState.value.multiTargetCount)

        engine.setHowLoudCanTheyGetUnlocked(true)
        assertEquals(3, engine.gameState.value.multiTargetCount)

        val upgradeDesc = engine.gameState.value.upgrades.find { it.id == "e_multi_target_mult" }!!.description
        assertTrue(upgradeDesc.contains("by 1.75"))
    }

    @Test
    fun testVipSacrificeSkillBonusEldritchPointsOnPrestige() {
        val engine = GameEngine()
        val runConverted = 100_000L
        val occultBooks = 0
        val preachers = 10

        val basePointsWithoutVip = PrestigeSystem.calculateEldritchPoints(
            totalRunConverted = runConverted,
            occultBookCount = occultBooks,
            activePreachersCount = preachers,
            isVipSacrificeUnlocked = false
        )

        val pointsWithVip = PrestigeSystem.calculateEldritchPoints(
            totalRunConverted = runConverted,
            occultBookCount = occultBooks,
            activePreachersCount = preachers,
            isVipSacrificeUnlocked = true
        )

        val expectedPointsWithVip = PrestigeSystem.calculateEldritchPoints(
            totalRunConverted = 110_000L,
            occultBookCount = occultBooks
        )

        assertEquals(expectedPointsWithVip, pointsWithVip)
        assertTrue("VIP Sacrifice should yield more Eldritch Points with active preachers", pointsWithVip > basePointsWithoutVip)

        setGameState(engine, engine.gameState.value.copyWithCommendation("c_vip_sacrifice", true).copy(
            totalRunConvertedResidents = runConverted,
            unlockedPreachersCount = preachers,
            activePreachersCount = preachers
        ))

        assertEquals(expectedPointsWithVip, engine.gameState.value.pendingEldritchPointsOnPrestige)
        assertEquals("Raw total run converted statistic should remain unchanged", runConverted, engine.gameState.value.totalRunConvertedResidents)
    }

    @Test
    fun testApplyCommendationsAndUpdatePoints() {
        val engine = GameEngine()
        val newCommendations = mapOf(
            "c_rocket_surgery" to true,
            "c_brand_name_gear" to true,
            "c_booming_business" to false,
            "c_vip_sacrifice" to false,
            "c_how_loud_can_they_get" to false
        )
        engine.applyCommendations(newCommendations, 3)

        assertEquals(3, engine.gameState.value.commendationPoints)
        assertTrue(engine.gameState.value.isCommendationUnlocked("c_rocket_surgery"))
        assertTrue(engine.gameState.value.isCommendationUnlocked("c_brand_name_gear"))
        assertFalse(engine.gameState.value.isCommendationUnlocked("c_booming_business"))
    }

    @Test
    fun testSummonGreatOnePrestigeForcedWhenUnderMinimumFollowers() {
        val engine = GameEngine()
        // Set converted followers to 50 (below minimum 500)
        setGameState(engine, engine.gameState.value.copy(
            totalRunConvertedResidents = 50L,
            settlementLevel = 5,
            money = 1000.0
        ))
        assertFalse(engine.gameState.value.canPrestige)

        // Standard prestige should fail
        val standardResult = engine.summonGreatOnePrestige(force = false)
        assertFalse(standardResult)
        assertEquals(5, engine.gameState.value.settlementLevel)

        // Forced prestige should succeed
        val forcedResult = engine.summonGreatOnePrestige(force = true)
        assertTrue(forcedResult)
        assertEquals(1, engine.gameState.value.settlementLevel)
        assertEquals(0.0, engine.gameState.value.money, 0.001)
    }

    @Test
    fun testSacrificeLevel30UnlocksCommendationsAndAwardsFirstPoint() {
        val engine = GameEngine()
        setGameState(engine, engine.gameState.value.copy(
            settlementLevel = 30,
            totalResidentsInSettlement = 100L,
            convertedFollowersCount = 100L,
            unconvertedResidentsCount = 0L,
            highestSacrificedLevel = 0,
            commendationPoints = 0,
            isCommendationsUnlocked = false
        ))

        val result = engine.sacrificeSettlement()
        assertTrue(result)

        val state = engine.gameState.value
        assertEquals("Level should remain 30 due to level cap", 30, state.settlementLevel)
        assertTrue("isLevelCapSacrificed should be true", state.isLevelCapSacrificed)
        assertTrue("isCommendationsUnlocked should be true", state.isCommendationsUnlocked)
        assertEquals("Should receive 1 commendation point", 1, state.commendationPoints)
        assertEquals("highestSacrificedLevel should be 30", 30, state.highestSacrificedLevel)
        assertTrue("Tab highlight should be active for tutorial", state.isCommendationTabHighlightActive)
    }

    @Test
    fun testSacrificeLevel30SecondTimeDoesNotAwardExtraPoint() {
        val engine = GameEngine()
        setGameState(engine, engine.gameState.value.copy(
            settlementLevel = 30,
            totalResidentsInSettlement = 100L,
            convertedFollowersCount = 100L,
            unconvertedResidentsCount = 0L,
            highestSacrificedLevel = 30,
            commendationPoints = 1,
            isCommendationsUnlocked = true
        ))

        val result = engine.sacrificeSettlement()
        assertTrue(result)

        val state = engine.gameState.value
        assertEquals("Should remain at 1 point because 30 was already sacrificed previously", 1, state.commendationPoints)
        assertEquals(30, state.highestSacrificedLevel)
    }

    @Test
    fun testSacrificeLevel31WithRocketSurgeryAwardsPointAndAdvancesLevel() {
        val engine = GameEngine()
        val commendations = engine.gameState.value.commendations.toMutableMap()
        commendations["c_rocket_surgery"] = true

        setGameState(engine, engine.gameState.value.copy(
            settlementLevel = 31,
            totalResidentsInSettlement = 100L,
            convertedFollowersCount = 100L,
            unconvertedResidentsCount = 0L,
            highestSacrificedLevel = 30,
            commendationPoints = 0,
            isCommendationsUnlocked = true,
            commendations = commendations
        ))

        assertEquals(35, engine.gameState.value.maxSettlementLevelCap)

        val result = engine.sacrificeSettlement()
        assertTrue(result)

        val state = engine.gameState.value
        assertEquals("Level should advance to 32", 32, state.settlementLevel)
        assertFalse("isLevelCapSacrificed should be false", state.isLevelCapSacrificed)
        assertEquals("highestSacrificedLevel should update to 31", 31, state.highestSacrificedLevel)
        assertEquals("Should earn 1 commendation point for level 31", 1, state.commendationPoints)
    }

    @Test
    fun testSacrificeLevel35WithRocketSurgeryTriggersLevelCapFadedScreenWithoutTutorialHighlight() {
        val engine = GameEngine()
        val commendations = engine.gameState.value.commendations.toMutableMap()
        commendations["c_rocket_surgery"] = true

        setGameState(engine, engine.gameState.value.copy(
            settlementLevel = 35,
            totalResidentsInSettlement = 100L,
            convertedFollowersCount = 100L,
            unconvertedResidentsCount = 0L,
            highestSacrificedLevel = 34,
            commendationPoints = 4,
            isCommendationsUnlocked = true,
            commendations = commendations
        ))

        val result = engine.sacrificeSettlement()
        assertTrue(result)

        val state = engine.gameState.value
        assertEquals("Level should remain 35", 35, state.settlementLevel)
        assertTrue("isLevelCapSacrificed should be true", state.isLevelCapSacrificed)
        assertEquals("highestSacrificedLevel should update to 35", 35, state.highestSacrificedLevel)
        assertEquals("Commendation points should increase to 5", 5, state.commendationPoints)
        assertFalse("Tutorial highlight should not be triggered for level 35", state.isCommendationTabHighlightActive)
    }

    @Test
    fun testLevel28PerformanceAndLaneReplenishment() {
        val engine = GameEngine(initialLevel = 28)
        val state = engine.gameState.value
        assertTrue("Level 28 total residents should be > 2 billion", state.totalResidentsInSettlement > 2_000_000_000L)

        val startTime = System.currentTimeMillis()
        engine.tick(0.5)
        val duration = System.currentTimeMillis() - startTime

        assertTrue("Level 28 tick should execute within 100ms", duration < 100)
        assertEquals(6, engine.gameState.value.laneResidentsCount.size)
        val expectedLaneSum = minOf(state.totalResidentsInSettlement, engine.gameState.value.laneCapacity.toLong() * 6)
        assertEquals(expectedLaneSum, engine.gameState.value.laneResidentsCount.sum())
    }

    @Test
    fun testPreacherAutoConversionPerformanceWithManyPreachers() {
        val engine = GameEngine(initialLevel = 28)
        setGameState(engine, engine.gameState.value.copy(
            unlockedPreachersCount = 30,
            activePreachersCount = 30,
            worshipPerTap = engine.gameState.value.currentMaxWorship
        ))

        val startTime = System.currentTimeMillis()
        // Run 20 preacher ticks
        repeat(20) {
            engine.tick(0.5)
        }
        val duration = System.currentTimeMillis() - startTime

        assertTrue("20 ticks with 30 preachers should complete within 200ms, actual: ${duration}ms", duration < 200)
        assertTrue("Preachers should have converted residents", engine.gameState.value.convertedFollowersCount > 0L)
    }
}





