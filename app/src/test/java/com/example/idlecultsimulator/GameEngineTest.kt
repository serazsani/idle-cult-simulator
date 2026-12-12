package com.example.idlecultsimulator

import com.example.idlecultsimulator.game.GameEngine
import com.example.idlecultsimulator.game.GameState
import com.example.idlecultsimulator.game.PrestigeSystem
import com.example.idlecultsimulator.game.Resident
import org.junit.Assert.assertEquals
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

        assertTrue(engine.buyUpgrade("e_worship_power_mult")) // Level 1 -> 2^1 = 2x
        assertEquals(2.0, engine.gameState.value.worshipPerTap, 0.001)

        assertTrue(engine.buyUpgrade("e_worship_power_mult")) // Level 2 -> 2^2 = 4x
        assertEquals(4.0, engine.gameState.value.worshipPerTap, 0.001)

        assertTrue(engine.buyUpgrade("e_worship_power_mult")) // Level 3 -> 2^3 = 8x
        assertEquals(8.0, engine.gameState.value.worshipPerTap, 0.001)
    }

    @Test
    fun testEldritchDoublingMultiTargetUpgrade() {
        val engine = GameEngine()
        // Base multi target count is 1
        assertEquals(1, engine.gameState.value.multiTargetCount)

        // Give Eldritch Points and buy Level 1 of e_multi_target_mult (Mass Conversion)
        val state = engine.gameState.value
        setGameState(engine, state.copy(eldritchPoints = 100L))

        assertTrue(engine.buyUpgrade("e_multi_target_mult")) // Level 1 -> 2^1 = 2x
        assertEquals(2, engine.gameState.value.multiTargetCount)

        assertTrue(engine.buyUpgrade("e_multi_target_mult")) // Level 2 -> 2^2 = 4x
        assertEquals(4, engine.gameState.value.multiTargetCount)

        assertTrue(engine.buyUpgrade("e_multi_target_mult")) // Level 3 -> 2^3 = 8x
        assertEquals(8, engine.gameState.value.multiTargetCount)
    }

    @Test
    fun testEldritchDoublingLaneCapacityUpgrade() {
        val engine = GameEngine()
        // Base lane capacity is 1
        assertEquals(1, engine.gameState.value.laneCapacity)

        // Give Eldritch Points and buy Level 1 of e_lane_cap_mult
        val state = engine.gameState.value
        setGameState(engine, state.copy(eldritchPoints = 100L))

        assertTrue(engine.buyUpgrade("e_lane_cap_mult")) // Level 1 -> 2^1 = 2x
        assertEquals(2, engine.gameState.value.laneCapacity)

        assertTrue(engine.buyUpgrade("e_lane_cap_mult")) // Level 2 -> 2^2 = 4x
        assertEquals(4, engine.gameState.value.laneCapacity)

        assertTrue(engine.buyUpgrade("e_lane_cap_mult")) // Level 3 -> 2^3 = 8x
        assertEquals(8, engine.gameState.value.laneCapacity)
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
            unconvertedResidentsCount = 50L,
            convertedFollowersCount = 0L,
            multiTargetCount = 3,
            worshipPerTap = 10.0
        ))

        engine.tapLane(0)

        val stateLargeQueue = engine.gameState.value
        // Mathematically 3 converted
        assertEquals(3L, stateLargeQueue.convertedFollowersCount)
        assertEquals(47L, stateLargeQueue.unconvertedResidentsCount)

        // Visually: only 1 sprite replaced (r1 removed), r2 and r3 kept in activeResidents
        val lane0ResidentsLarge = stateLargeQueue.activeResidents.filter { it.laneIndex == 0 }
        assertTrue(lane0ResidentsLarge.any { it.id == "r2" })
        assertTrue(lane0ResidentsLarge.any { it.id == "r3" })
        assertTrue(lane0ResidentsLarge.none { it.id == "r1" })

        // 2. Nearly empty queue (unconverted = 3 < 5)
        val r4 = Resident("r4", laneIndex = 0, maxWorship = 5.0)
        val r5 = Resident("r5", laneIndex = 0, maxWorship = 5.0)
        val r6 = Resident("r6", laneIndex = 0, maxWorship = 5.0)
        val customResidentsEmptying = mutableListOf(r4, r5, r6)

        setGameState(engine, stateLargeQueue.copy(
            activeResidents = customResidentsEmptying,
            unconvertedResidentsCount = 3L,
            multiTargetCount = 3,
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
        assertEquals(0L, engine.gameState.value.eldritchPoints)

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
        assertEquals(false, engine.openChest())

        // Set chest count = 5
        chestItem.count = 5
        setGameState(engine, state.copy(compoundItems = items))

        // Open 1 chest
        val opened = engine.openChest()
        assertTrue(opened)

        val newState = engine.gameState.value
        val newChestCount = newState.compoundItems.find { it.id == "chest" }!!.count
        val totalOtherItemsCount = newState.compoundItems.filter { it.id != "chest" }.sumOf { it.count }

        // Either jackpot (chest count becomes 6, totalOtherItems = 0) or normal reward (chest count becomes 4, totalOtherItems = 1)
        if (newChestCount == 6) {
            assertEquals(0, totalOtherItemsCount)
        } else {
            assertEquals(4, newChestCount)
            assertEquals(1, totalOtherItemsCount)
        }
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

        val worldlyUp = engine.gameState.value.upgrades.first { it.category == com.example.idlecultsimulator.game.UpgradeCategory.WORLDLY }
        val supernaturalUp = engine.gameState.value.upgrades.first { it.category == com.example.idlecultsimulator.game.UpgradeCategory.SUPERNATURAL }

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

        // Set state: Level 4 settlement, 3 preachers unlocked, compound unlocked (10 eldritch points)
        setGameState(engine, state.copy(
            eldritchPoints = 10L,
            settlementLevel = 4,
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
}



