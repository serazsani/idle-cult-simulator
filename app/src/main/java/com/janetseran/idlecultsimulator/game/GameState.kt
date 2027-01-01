package com.janetseran.idlecultsimulator.game

import kotlin.math.pow

/**
 * Immutable snapshot of the entire game state.
 */
data class GameState(
    val settlementLevel: Int = 1,
    val stage: SettlementStage = SettlementStage.VILLAGE,
    val money: Double = 0.0,
    val faith: Double = 0.0,
    val eldritchPoints: Long = 0L,

    val totalResidentsInSettlement: Long = GameConfig.INITIAL_RESIDENT_COUNT,
    val unconvertedResidentsCount: Long = GameConfig.INITIAL_RESIDENT_COUNT,
    val convertedFollowersCount: Long = 0L,
    val bonusFollowersCount: Long = 0L,
    val totalRunConvertedResidents: Long = 0L,
    val totalAllTimeConvertedResidents: Long = 0L,

    val unlockedPreachersCount: Int = 0,
    val activePreachersCount: Int = 0,
    val superPreachersCount: Int = 0,
    val superPreacherLanesCount: Int = 2,
    val superPreacherBonusPerNormal: Double = 0.0,

    val laneCapacity: Int = GameConfig.INITIAL_LANE_CAPACITY,
    val multiTargetCount: Int = GameConfig.INITIAL_MULTI_TARGET_COUNT,

    val worshipPerTap: Double = GameConfig.INITIAL_WORSHIP_PER_TAP,
    val currentMaxWorship: Double = GameConfig.INITIAL_MAX_WORSHIP,
    val worshipReductionPct: Double = 0.0,

    val followerTickIntervalSec: Double = GameConfig.INITIAL_FOLLOWER_INTERVAL_SEC,
    val preacherTickIntervalSec: Double = GameConfig.INITIAL_PREACHER_INTERVAL_SEC,
    val resourcePerFollower: Double = GameConfig.INITIAL_INCOME_PER_FOLLOWER,
    val moneyYieldMultiplier: Double = 1.0,
    val faithYieldMultiplier: Double = 1.0,
    val globalIncomeMultiplier: Double = 1.0,
    val sacrificeMultiplierBonus: Double = 1.0,
    val sacrificeMoneyMultiplierBonus: Double = 1.0,
    val sacrificeFaithMultiplierBonus: Double = 1.0,
    val sacrificeEldritchRatioBonus: Double = 0.0,
    val slipperyCoinsChance: Double = 0.0,
    val bringYourMomChance: Double = 0.0,
    val faithToMoney: Double = 0.0,
    val moneyToFaith: Double = 0.0,

    val maxOfflineHours: Double = GameConfig.INITIAL_OFFLINE_TIME_CAP_HOURS,
    val isCompoundUnlocked: Boolean = false,
    val isAutoSacrificeUnlocked: Boolean = false,
    val isAutoSacrificeActive: Boolean = false,

    val followerIncomeProgressSec: Double = 0.0,
    val preacherIncomeProgressSec: Double = 0.0,
    val laneReplenishmentProgressSec: Double = 0.0,

    val lastConvertedLane: Int = -1,
    val lastConvertedLanes: List<Int> = emptyList(),
    val conversionEventId: Long = 0L,

    val upgrades: List<Upgrade> = GameConfig.createDefaultUpgrades(),
    val compoundItems: List<CompoundItem> = GameConfig.createDefaultCompoundItems(),
    val quests: List<Quest> = GameConfig.createDefaultQuests(),
    val achievements: List<Achievement> = GameConfig.createDefaultAchievements(),
    val hasConvertedEntireSettlementInOneGo: Boolean = false,
    val maxWorldlyUpgradeCostPaid: Double = 0.0,
    val maxSuperUpgradeCostPaid: Double = 0.0,
    val maxRunFollowersAtSummon: Long = 0L,
    val totalSacrificesCount: Long = 0L,
    val totalSummonsCount: Long = 0L,
    val totalEldritchPointsObtained: Long = 0L,
    val totalDailyChestsClaimed: Long = 0L,
    val lastDailyRewardClaimedTimestamp: Long = 0L,
    val chestsSinceLastJackpot: Int = 0,
    val tutorialStep: Int = 1,
    val isStep3Active: Boolean = false,
    val laneResidentsCount: List<Long> = listOf(0L, 0L, 0L, 0L, 0L, 0L),
    val activeResidents: List<Resident> = emptyList(),

    val commendationPoints: Int = 0,
    val isCommendationsUnlocked: Boolean = false,
    val commendations: Map<String, Boolean> = GameConfig.createDefaultCommendationsMap(),

    val highestSacrificedLevel: Int = 0,
    val isLevelCapSacrificed: Boolean = false,
    val isCommendationTabHighlightActive: Boolean = false,
    val isCommendationIconHighlightActive: Boolean = false
) {
    val maxSettlementLevelCap: Int
        get() {
            val bonus = GameConfig.createDefaultCommendations()
                .filter { isCommendationUnlocked(it.id) }
                .sumOf { it.levelCapBonus }
            return GameConfig.BASE_MAX_SETTLEMENT_LEVEL + bonus
        }

    fun isCommendationUnlocked(id: String): Boolean = commendations[id] == true

    fun isCommendationAvailable(commendation: Commendation): Boolean {
        if (commendation.prerequisiteIds.isEmpty()) return true
        return commendation.prerequisiteIds.all { isCommendationUnlocked(it) }
    }

    fun copyWithCommendation(id: String, unlocked: Boolean): GameState {
        val updated = commendations.toMutableMap()
        updated[id] = unlocked
        return copy(commendations = updated)
    }
    val financingCount: Int
        get() = compoundItems.find { it.id == "financing" }?.count ?: 0

    val fancyRitualCount: Int
        get() = compoundItems.find { it.id == "fancy_ritual" }?.count ?: 0

    val occultBookCount: Int
        get() = compoundItems.find { it.id == "occult_book" }?.count ?: 0

    val merchCount: Int
        get() = compoundItems.find { it.id == "merch" }?.count ?: 0

    val rlyehPortalCount: Int
        get() = compoundItems.find { it.id == "rlyeh_portal" }?.count ?: 0

    val slipperyCoinsMultiplier: Double
        get() = if (isCommendationUnlocked("c_brand_name_gear")) {
            2.0 * (1.0 + 0.05 * merchCount.coerceAtMost(20))
        } else {
            2.0
        }

    val nextPreacherRequirement: Long
        get() = PreacherManager.calculateRequirementForPreacher(
            unlockedPreachersCount,
            rlyehPortalCount,
            isCommendationUnlocked("c_brand_name_gear")
        )

    fun getUpgradeCost(upgrade: Upgrade): Double {
        val discountMultiplier = when (upgrade.category) {
            UpgradeCategory.WORLDLY -> 0.98.pow(financingCount.toDouble())
            UpgradeCategory.SUPERNATURAL -> 0.98.pow(fancyRitualCount.toDouble())
            UpgradeCategory.ELDRITCH -> if (isCommendationUnlocked("c_brand_name_gear")) 0.99.pow(financingCount.toDouble()) else 1.0
        }
        return upgrade.getCost(discountMultiplier)
    }

    /**
     * Determines if an upgrade is unlocked and visible in the upgrade UI list.
     */
    fun isUpgradeVisible(upgrade: Upgrade): Boolean {
        return when (upgrade.id) {
            "w_slippery_coins" -> upgrades.find { it.id == "s_follower_speed" }?.isMaxed == true
            "s_bring_your_mom" -> upgrades.find { it.id == "w_preacher_speed" }?.isMaxed == true
            "w_megachurch" -> upgrades.find { it.id == "w_slippery_coins"}?.isMaxed == true
            "s_in_gold" -> upgrades.find { it.id == "s_bring_your_mom"}?.isMaxed == true
            "e_outsourcing_2" -> isCommendationUnlocked("c_outsourcing_2")
            else -> true
        }
    }

    val totalEffectiveFollowers: Long
        get() = convertedFollowersCount + bonusFollowersCount

    /**
     * Income multiplier factor (+1% per total eldritch point gained, spent or unspent).
     */
    val eldritchIncomeBonusMultiplier: Double
        get() = 1.0 + (maxOf(totalEldritchPointsObtained, eldritchPoints) * 0.01)

    /**
     * Sacrifice income multiplier factor (+1% base + bonus per level per total eldritch point gained).
     */
    val eldritchSacrificeBonusMultiplier: Double
        get() = 1.0 + (maxOf(totalEldritchPointsObtained, eldritchPoints) * (0.01 + sacrificeEldritchRatioBonus))

    /**
     * Final calculated Money multiplier including global, worldly/supernatural upgrades, and eldritch points bonus.
     */
    val finalMoneyMultiplier: Double
        get() = globalIncomeMultiplier * moneyYieldMultiplier * eldritchIncomeBonusMultiplier

    /**
     * Final calculated Faith multiplier including global, worldly/supernatural upgrades, and eldritch points bonus.
     */
    val finalFaithMultiplier: Double
        get() = globalIncomeMultiplier * faithYieldMultiplier * eldritchIncomeBonusMultiplier

    /**
     * Final calculated Sacrifice Money multiplier.
     */
    val finalSacrificeMoneyMultiplier: Double
        get() = sacrificeMultiplierBonus * sacrificeMoneyMultiplierBonus * eldritchSacrificeBonusMultiplier

    /**
     * Final calculated Sacrifice Faith multiplier.
     */
    val finalSacrificeFaithMultiplier: Double
        get() = sacrificeMultiplierBonus * sacrificeFaithMultiplierBonus * eldritchSacrificeBonusMultiplier

    /**
     * Sacrifice option becomes available when all residents in the current settlement are converted.
     */
    val canSacrifice: Boolean
        get() = (unconvertedResidentsCount <= 0L) && (convertedFollowersCount > 0L)

    /**
     * Highest settlement level ever reached across all runs (tracked for the Sightseeing quest).
     */
    val highestSettlementLevel: Int
        get() = maxOf(
            settlementLevel,
            quests.find { it.id == "q_settlement_level" }?.currentProgress?.toInt() ?: 1
        )

    /**
     * Indicates whether the player is currently below their furthest progress level.
     */
    val isBelowFurthestLevel: Boolean
        get() = settlementLevel < highestSettlementLevel

    /**
     * Prestige option ("Summon the Great One") becomes available when total run conversions >= 500.
     */
    val canPrestige: Boolean
        get() = PrestigeSystem.canPerformPrestige(totalRunConvertedResidents)

    /**
     * Eldritch Points that will be awarded if "Summon the Great One" is performed now.
     */
    val pendingEldritchPointsOnPrestige: Long
        get() = PrestigeSystem.calculateEldritchPoints(
            totalRunConverted = totalRunConvertedResidents,
            occultBookCount = occultBookCount,
            activePreachersCount = activePreachersCount,
            isVipSacrificeUnlocked = isCommendationUnlocked("c_vip_sacrifice")
        )

    /**
     * Indicates if the game flow is paused during tutorial steps 1, 2, 3 (when active), and 4.
     */
    val isTutorialPaused: Boolean
        get() = when (tutorialStep) {
            1 -> true
            2 -> true
            3 -> isStep3Active
            4 -> true
            else -> false
        }

    /**
     * Indicates if tutorial step 5 highlight should be active on the Eldritch Gifts tab.
     */
    val isStep5HighlightActive: Boolean
        get() = tutorialStep == 5 && totalRunConvertedResidents >= 500
}

