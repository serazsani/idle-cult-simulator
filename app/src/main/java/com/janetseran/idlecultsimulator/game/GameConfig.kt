package com.janetseran.idlecultsimulator.game

import com.janetseran.idlecultsimulator.R
import kotlin.math.pow
import kotlin.math.roundToLong

/**
 * Game constants and mathematical scaling formulas for town sizes, worship thresholds,
 * follower income, preacher requirements, upgrades, and sacrifice rewards.
 */
object GameConfig {
    // Initial Base Parameters
    const val INITIAL_RESIDENT_COUNT: Long = 50L
    const val INITIAL_MAX_WORSHIP: Double = 5.0
    const val INITIAL_WORSHIP_PER_TAP: Double = 1.0
    const val INITIAL_LANE_CAPACITY: Int = 1
    const val INITIAL_MULTI_TARGET_COUNT: Int = 1

    // Income & Interval Initial Settings
    const val INITIAL_FOLLOWER_INTERVAL_SEC: Double = 5.0
    const val MIN_FOLLOWER_INTERVAL_SEC: Double = 0.3

    const val INITIAL_PREACHER_INTERVAL_SEC: Double = 5.0
    const val MIN_PREACHER_INTERVAL_SEC: Double = 0.5
    const val LANE_REPLENISHMENT_INTERVAL_SEC: Double = 0.5

    const val INITIAL_INCOME_PER_FOLLOWER: Double = 1.0
    const val INITIAL_OFFLINE_TIME_CAP_HOURS: Double = 4.0
    const val MAX_OFFLINE_TIME_CAP_HOURS: Double = 24.0

    const val BASE_MAX_SETTLEMENT_LEVEL: Int = 30

    // Scaling Multipliers per Level (Tiered scaling for satisfying progression)
    private const val BASE_WORSHIP_SCALING_FACTOR: Double = 1.75
    private const val SACRIFICE_REWARD_SCALING_FACTOR: Double = 1.35

    // Sacrifice Base Yields per Follower
    private const val BASE_SACRIFICE_MONEY_PER_FOLLOWER: Double = 2.0
    private const val BASE_SACRIFICE_FAITH_PER_FOLLOWER: Double = 1.0

    /**
     * Returns the resident scaling factor step for moving into a given level.
     * Scales gradually from 2.0x (levels 1-5) to 1.95x (levels 6-10) to 1.90x (level 11+).
     */
    private fun getResidentScalingFactorForLevel(level: Int): Double {
        return when {
            level <= 5 -> 2.0
            level <= 10 -> 1.95
            level <= 30 -> 1.90
            else -> 2.0
        }
    }

    /**
     * Returns the worship scaling factor step for moving into a given level.
     */
    private fun getWorshipScalingFactorForLevel(level: Int): Double {
        val tier = ((level - 1) / 5).coerceAtLeast(0)
        val advancedTier = ((level - 15) / 5).coerceAtLeast(0)
        val endgameRamp = (level - 30).coerceAtLeast(0)
        return BASE_WORSHIP_SCALING_FACTOR + (tier * 0.15) + (advancedTier * 0.15) + endgameRamp * 0.15
    }

    /**
     * Calculates total resident count for a given settlement level with tiered scaling.
     */
    fun calculateMaxResidents(settlementLevel: Int): Long {
        if (settlementLevel <= 1) return INITIAL_RESIDENT_COUNT
        var current = INITIAL_RESIDENT_COUNT.toDouble()
        for (lvl in 2..settlementLevel) {
            current *= getResidentScalingFactorForLevel(lvl)
        }
        return current.roundToLong()
    }

    /**
     * Calculates required max worship to convert a resident for a given settlement level with tiered scaling.
     */
    fun calculateMaxWorship(
        settlementLevel: Int,
        worshipReductionPct: Double = 0.0
    ): Double {
        var baseForLevel = INITIAL_MAX_WORSHIP
        if (settlementLevel > 1) {
            for (lvl in 2..settlementLevel) {
                baseForLevel *= getWorshipScalingFactorForLevel(lvl)
            }
        }
        val finalVal = baseForLevel * (1.0 - worshipReductionPct.coerceAtMost(0.90))
        return finalVal.coerceAtLeast(1.0)
    }

    /**
     * Calculates the chunk Money ($) and Faith (✧) payout when sacrificing a settlement.
     * Payout = followersCount * baseYield * levelMultiplier * sacrificeUpgradeMultiplier * eldritchSacrificeBonusMultiplier
     */
    fun calculateSacrificeReward(
        followersCount: Long,
        settlementLevel: Int,
        sacrificeMultiplierBonus: Double = 1.0,
        sacrificeMoneyMultiplierBonus: Double = 1.0,
        sacrificeFaithMultiplierBonus: Double = 1.0,
        eldritchSacrificeBonusMultiplier: Double = 1.0
    ): Pair<Double, Double> {
        val levelMultiplier = SACRIFICE_REWARD_SCALING_FACTOR.pow((settlementLevel - 1).coerceAtLeast(0))
        val moneyReward = followersCount * BASE_SACRIFICE_MONEY_PER_FOLLOWER * levelMultiplier * sacrificeMultiplierBonus * sacrificeMoneyMultiplierBonus * eldritchSacrificeBonusMultiplier
        val faithReward = followersCount * BASE_SACRIFICE_FAITH_PER_FOLLOWER * levelMultiplier * sacrificeMultiplierBonus * sacrificeFaithMultiplierBonus * eldritchSacrificeBonusMultiplier
        return Pair(moneyReward, faithReward)
    }

    /**
     * Returns default list of Worldly ($), Supernatural (✧), and Eldritch (✦) upgrades.
     */
    fun createDefaultUpgrades(): List<Upgrade> {
        return listOf(
            // 1. Worldly Upgrades ($)
            Upgrade(
                id = "w_tap_power",
                name = "Our Lord and Savior",
                description = "+1.0 Worship added per tap",
                category = UpgradeCategory.WORLDLY,
                effectType = UpgradeEffectType.TAP_WORSHIP_POWER,
                baseCost = 10.0,
                costMultiplier = 1.30,
                effectValuePerLevel = 1.0,
                maxLevel = 1000
            ),
            Upgrade(
                id = "w_lane_cap",
                name = "Patience, please!",
                description = "+1 Lane queue capacity per lane",
                category = UpgradeCategory.WORLDLY,
                effectType = UpgradeEffectType.LANE_CAPACITY,
                baseCost = 20.0,
                costMultiplier = 2.10,
                effectValuePerLevel = 1.0,
                maxLevel = 1000
            ),
            Upgrade(
                id = "w_faith_yield",
                name = "Iä! Iä! And so on!",
                description = "+50% Faith yield",
                category = UpgradeCategory.WORLDLY,
                effectType = UpgradeEffectType.FAITH_YIELD_MULTIPLIER,
                baseCost = 50.0,
                costMultiplier = 1.50,
                effectValuePerLevel = 0.50,
                maxLevel = 500
            ),
            Upgrade(
                id = "w_sacrifice_faith_yield",
                name = "Harvest season",
                description = "+50% Sacrifice faith yield",
                category = UpgradeCategory.WORLDLY,
                effectType = UpgradeEffectType.SACRIFICE_FAITH_YIELD_MULTIPLIER,
                baseCost = 50.0,
                costMultiplier = 1.80,
                effectValuePerLevel = 0.50,
                maxLevel = 500
            ),
            Upgrade(
                id = "w_preacher_speed",
                name = "Better pamphlets",
                description = "-0.10s Preacher conversion tick interval",
                category = UpgradeCategory.WORLDLY,
                effectType = UpgradeEffectType.PREACHER_INTERVAL_REDUCTION,
                baseCost = 50.0,
                costMultiplier = 2.50,
                effectValuePerLevel = 0.10,
                maxLevel = 20
            ),
            Upgrade(
                id = "w_slippery_coins",
                name = "Slippery coins",
                description = "1% chance for followers to produce double income (online only)",
                category = UpgradeCategory.WORLDLY,
                effectType = UpgradeEffectType.SLIPPERY_COINS,
                baseCost = 1_500_000_000.0,
                costMultiplier = 1.60,
                effectValuePerLevel = 0.01,
                maxLevel = 50
            ),
            Upgrade(
                id = "w_megachurch",
                name = "Megachurch",
                description = "1% of Faith income is added as bonus Money",
                category = UpgradeCategory.WORLDLY,
                effectType = UpgradeEffectType.FAITH_TO_MONEY,
                baseCost = 500_000_000_000_000_000.0,
                costMultiplier = 1.3,
                effectValuePerLevel = 0.01,
                maxLevel = 100
            ),

            // 2. Supernatural Upgrades (✧)
            Upgrade(
                id = "s_multi_target",
                name = "Sweet talking",
                description = "+1 Target affected per tap/preacher action",
                category = UpgradeCategory.SUPERNATURAL,
                effectType = UpgradeEffectType.MULTI_TARGET_PER_TAP,
                baseCost = 25.0,
                costMultiplier = 2.80,
                effectValuePerLevel = 1.0,
                maxLevel = 1000
            ),
            Upgrade(
                id = "s_worship_req",
                name = "Shaken foundations",
                description = "-2% Max Worship required per resident",
                category = UpgradeCategory.SUPERNATURAL,
                effectType = UpgradeEffectType.WORSHIP_REQUIREMENT_REDUCTION,
                baseCost = 20.0,
                costMultiplier = 2.30,
                effectValuePerLevel = 0.02,
                maxLevel = 45
            ),
            Upgrade(
                id = "s_sacrifice_yield",
                name = "Leftovers",
                description = "+10% all Sacrifice yield",
                category = UpgradeCategory.SUPERNATURAL,
                effectType = UpgradeEffectType.SACRIFICE_YIELD_MULTIPLIER,
                baseCost = 50.0,
                costMultiplier = 1.70,
                effectValuePerLevel = 0.1,
                maxLevel = 500
            ),
            Upgrade(
                id = "s_money_yield",
                name = "Deep pockets",
                description = "+50% Money yield",
                category = UpgradeCategory.SUPERNATURAL,
                effectType = UpgradeEffectType.MONEY_YIELD_MULTIPLIER,
                baseCost = 25.0,
                costMultiplier = 1.40,
                effectValuePerLevel = 0.50,
                maxLevel = 500
            ),
            Upgrade(
                id = "s_sacrifice_money_yield",
                name = "Empty pockets",
                description = "+25% Sacrifice money yield",
                category = UpgradeCategory.SUPERNATURAL,
                effectType = UpgradeEffectType.SACRIFICE_MONEY_YIELD_MULTIPLIER,
                baseCost = 50.0,
                costMultiplier = 1.80,
                effectValuePerLevel = 0.25,
                maxLevel = 500
            ),
            Upgrade(
                id = "s_follower_speed",
                name = "Spend like no tomorrow!",
                description = "-0.10s Follower income interval",
                category = UpgradeCategory.SUPERNATURAL,
                effectType = UpgradeEffectType.FOLLOWER_INTERVAL_REDUCTION,
                baseCost = 50.0,
                costMultiplier = 2.50,
                effectValuePerLevel = 0.10,
                maxLevel = 20
            ),
            Upgrade(
                id = "s_bring_your_mom",
                name = "Bring your mom too!",
                description = "1% chance for preachers to convert 10% more residents (online only)",
                category = UpgradeCategory.SUPERNATURAL,
                effectType = UpgradeEffectType.BRING_YOUR_MOM,
                baseCost = 1_500_000_000.0,
                costMultiplier = 1.60,
                effectValuePerLevel = 0.01,
                maxLevel = 50
            ),
            Upgrade(
                id = "s_in_gold",
                name = "In Gold we trust",
                description = "1% of Money income is added as bonus Faith",
                category = UpgradeCategory.SUPERNATURAL,
                effectType = UpgradeEffectType.MONEY_TO_FAITH,
                baseCost = 500_000_000_000_000_000.0,
                costMultiplier = 1.3,
                effectValuePerLevel = 0.01,
                maxLevel = 100
            ),

            // 3. Eldritch Gifts (✦)
            Upgrade(
                id = "e_super_preacher_count",
                name = "Outsourcing",
                description = "Unlocks +1 Super Preacher",
                category = UpgradeCategory.ELDRITCH,
                effectType = UpgradeEffectType.SUPER_PREACHER_COUNT,
                baseCost = 2.0,
                costMultiplier = 3.5,
                effectValuePerLevel = 1.0,
                maxLevel = 5
            ),
            Upgrade(
                id = "e_super_preacher_lanes",
                name = "All hail!",
                description = "+1 Target lane for Super Preachers",
                category = UpgradeCategory.ELDRITCH,
                effectType = UpgradeEffectType.SUPER_PREACHER_LANES,
                baseCost = 4.0,
                costMultiplier = 3.0,
                effectValuePerLevel = 1.0,
                maxLevel = 4
            ),
            Upgrade(
                id = "e_super_preacher_bonus",
                name = "Voluntelling",
                description = "+1% Super Preacher conversion bonus per normal preacher",
                category = UpgradeCategory.ELDRITCH,
                effectType = UpgradeEffectType.SUPER_PREACHER_BONUS_PER_NORMAL,
                baseCost = 2.0,
                costMultiplier = 2.0,
                effectValuePerLevel = 0.01,
                maxLevel = 15
            ),
            Upgrade(
                id = "e_follower_speed",
                name = "Go! Go! Go!",
                description = "-0.25s Follower income interval",
                category = UpgradeCategory.ELDRITCH,
                effectType = UpgradeEffectType.FOLLOWER_INTERVAL_REDUCTION,
                baseCost = 2.0,
                costMultiplier = 2.5,
                effectValuePerLevel = 0.25,
                maxLevel = 10
            ),
            Upgrade(
                id = "e_preacher_speed",
                name = "Scripts from Beyond",
                description = "-0.25s Preacher conversion tick interval",
                category = UpgradeCategory.ELDRITCH,
                effectType = UpgradeEffectType.PREACHER_INTERVAL_REDUCTION,
                baseCost = 2.0,
                costMultiplier = 2.5,
                effectValuePerLevel = 0.25,
                maxLevel = 10
            ),
            Upgrade(
                id = "e_offline_cap",
                name = "Sleep well",
                description = "+2.0 Hours max offline progress cap",
                category = UpgradeCategory.ELDRITCH,
                effectType = UpgradeEffectType.OFFLINE_TIME_CAP_HOURS,
                baseCost = 1.0,
                costMultiplier = 3.0,
                effectValuePerLevel = 2.0,
                maxLevel = 10
            ),
            Upgrade(
                id = "e_global_multiplier",
                name = "Ph'nglui mglw'nafh",
                description = "+50% Money & Faith yield multiplier",
                category = UpgradeCategory.ELDRITCH,
                effectType = UpgradeEffectType.GLOBAL_INCOME_MULTIPLIER,
                baseCost = 2.0,
                costMultiplier = 2.5,
                effectValuePerLevel = 0.50,
                maxLevel = 100
            ),
            Upgrade(
                id = "e_faith_multiplier",
                name = "Applied theology",
                description = "+50% Faith yield multiplier",
                category = UpgradeCategory.ELDRITCH,
                effectType = UpgradeEffectType.FAITH_YIELD_MULTIPLIER,
                baseCost = 1.5,
                costMultiplier = 1.7,
                effectValuePerLevel = 0.50,
                maxLevel = 100
            ),
            Upgrade(
                id = "e_global_sacrifice_multiplier",
                name = "Non-empty promises",
                description = "+50% Sacrifice yield multiplier",
                category = UpgradeCategory.ELDRITCH,
                effectType = UpgradeEffectType.SACRIFICE_YIELD_MULTIPLIER,
                baseCost = 2.0,
                costMultiplier = 2.5,
                effectValuePerLevel = 0.50,
                maxLevel = 100
            ),
            Upgrade(
                id = "e_worship_power_mult",
                name = "Dysangelism",
                description = "Multiplies final worship conversion power by 1.5",
                category = UpgradeCategory.ELDRITCH,
                effectType = UpgradeEffectType.TAP_WORSHIP_POWER_MULTIPLIER,
                baseCost = 1.0,
                costMultiplier = 2.5,
                effectValuePerLevel = 1.0,
                maxLevel = 200
            ),
            Upgrade(
                id = "e_multi_target_mult",
                name = "H.P.L. book signing",
                description = "Multiplies conversion target number by 1.5",
                category = UpgradeCategory.ELDRITCH,
                effectType = UpgradeEffectType.MULTI_TARGET_MULTIPLIER,
                baseCost = 3.0,
                costMultiplier = 2.6,
                effectValuePerLevel = 1.0,
                maxLevel = 200
            ),
            Upgrade(
                id = "e_lane_cap_mult",
                name = "Non-Euclidean queueing",
                description = "Multiplies queue capacity per lane by 1.5",
                category = UpgradeCategory.ELDRITCH,
                effectType = UpgradeEffectType.LANE_CAPACITY_MULTIPLIER,
                baseCost = 2.0,
                costMultiplier = 2.8,
                effectValuePerLevel = 1.0,
                maxLevel = 200
            ),
            Upgrade(
                id = "e_unlock_compound",
                name = "Compound! Interested?",
                description = "Unlocks the Compound tab, Quests, and the Buy All buttons",
                category = UpgradeCategory.ELDRITCH,
                effectType = UpgradeEffectType.UNLOCK_COMPOUND,
                baseCost = 1.0,
                costMultiplier = 1.0,
                effectValuePerLevel = 1.0,
                maxLevel = 1
            ),
            Upgrade(
                id = "e_little_helpers",
                name = "Little Helpers",
                description = "+0.5 base conversion rate per preacher & super preacher",
                category = UpgradeCategory.ELDRITCH,
                effectType = UpgradeEffectType.PREACHER_BASE_CONVERSION_BONUS,
                baseCost = 10.0,
                costMultiplier = 2.2,
                effectValuePerLevel = 0.5,
                maxLevel = 100
            ),
            Upgrade(
                id = "e_auto_sacrifice",
                name = "You like autoplay, don't you?",
                description = "Automatically sacrifices settlements",
                category = UpgradeCategory.ELDRITCH,
                effectType = UpgradeEffectType.AUTO_SACRIFICE,
                baseCost = 1500.0,
                costMultiplier = 1.0,
                effectValuePerLevel = 1.0,
                maxLevel = 1
            ),
            Upgrade(
                id = "e_profaned_be_thy_name",
                name = "Profaned be thy name",
                description = "+0.1% Sacrifice yield per Eldritch Point",
                category = UpgradeCategory.ELDRITCH,
                effectType = UpgradeEffectType.SACRIFICE_ELDRITCH_RATIO,
                baseCost = 30.0,
                costMultiplier = 1.8,
                effectValuePerLevel = 0.001,
                maxLevel = 20
            ),
            Upgrade(
                id = "e_i_want_the_world",
                name = "I want the world!",
                description = "Final conversion rate is increased by 5% per current Settlement level",
                category = UpgradeCategory.ELDRITCH,
                effectType = UpgradeEffectType.CONVERSION_RATE_PER_SETTLEMENT,
                baseCost = 10000.0,
                costMultiplier = 1.90,
                effectValuePerLevel = 0.05,
                maxLevel = 10
            ),
            Upgrade(
                id = "e_outsourcing_2",
                name = "Outsourcing II",
                description = "Unlocks +1 Super Preacher",
                category = UpgradeCategory.ELDRITCH,
                effectType = UpgradeEffectType.CONVERSION_RATE_PER_SETTLEMENT,
                baseCost = 123456.0,
                costMultiplier = 2.75,
                effectValuePerLevel = 1.0,
                maxLevel = 5
            )
        )
    }

    /**
     * Returns description for a Compound item, dynamically updated if Brand Name Gear is unlocked.
     */
    fun getCompoundItemDescription(id: String, isBrandNameGearUnlocked: Boolean): String {
        return when (id) {
            "chest" -> if (isBrandNameGearUnlocked) {
                "Tap to see what's inside (times two)!"
            } else {
                "Tap to see what's inside!"
            }
            "occult_book" -> if (isBrandNameGearUnlocked) {
                "+2% Eldritch Points gain on prestige. Adds +0.1% total conversion rate."
            } else {
                "+2% Eldritch Points gain on prestige."
            }
            "fancy_ritual" -> if (isBrandNameGearUnlocked) {
                "Reduces Supernatural upgrade costs by 2%. Adds +0.5 base target count."
            } else {
                "Reduces Supernatural upgrade costs by 2%."
            }
            "financing" -> if (isBrandNameGearUnlocked) {
                "Reduces Worldly (by 2%) and Eldritch (by 1%) upgrade costs."
            } else {
                "Reduces Worldly upgrade costs by 2%."
            }
            "merch" -> if (isBrandNameGearUnlocked) {
                "Reduces follower interval by -0.01s. Increases Slippery Coins multiplier by +5%."
            } else {
                "Reduces follower interval by -0.01s."
            }
            "rlyeh_portal" -> if (isBrandNameGearUnlocked) {
                "1% of sacrificed followers stick around. Reduces preacher unlocking requirement by 2%."
            } else {
                "1% of sacrificed followers stick around."
            }
            else -> ""
        }
    }

    /**
     * Returns default list of Compound items.
     */
    fun createDefaultCompoundItems(isBrandNameGearUnlocked: Boolean = false): List<CompoundItem> {
        return listOf(
            CompoundItem(
                id = "chest",
                name = "Care Package",
                description = getCompoundItemDescription("chest", isBrandNameGearUnlocked),
                iconResId = R.drawable.chest,
                count = 0,
                maxCount = Int.MAX_VALUE
            ),
            CompoundItem(
                id = "occult_book",
                name = "Occult Book",
                description = getCompoundItemDescription("occult_book", isBrandNameGearUnlocked),
                iconResId = R.drawable.occult_book,
                count = 0,
                maxCount = Int.MAX_VALUE
            ),
            CompoundItem(
                id = "fancy_ritual",
                name = "Fancy Ritual",
                description = getCompoundItemDescription("fancy_ritual", isBrandNameGearUnlocked),
                iconResId = R.drawable.fancy_ritual,
                count = 0,
                maxCount = Int.MAX_VALUE
            ),
            CompoundItem(
                id = "financing",
                name = "Financing",
                description = getCompoundItemDescription("financing", isBrandNameGearUnlocked),
                iconResId = R.drawable.financing,
                count = 0,
                maxCount = Int.MAX_VALUE
            ),
            CompoundItem(
                id = "merch",
                name = "Cult Merch",
                description = getCompoundItemDescription("merch", isBrandNameGearUnlocked),
                iconResId = R.drawable.merch,
                count = 0,
                maxCount = 20
            ),
            CompoundItem(
                id = "rlyeh_portal",
                name = "R'lyeh Portal",
                description = getCompoundItemDescription("rlyeh_portal", isBrandNameGearUnlocked),
                iconResId = R.drawable.rlyeh_portal,
                count = 0,
                maxCount = 25
            )
        )
    }

    /**
     * Returns default list of Quests.
     */
    fun createDefaultQuests(): List<Quest> {
        return listOf(
            Quest(
                id = "q_settlement_level",
                name = "Sightseeing",
                type = QuestType.MILESTONE,
                currentLevel = 1,
                currentProgress = 0.0
            ),
            Quest(
                id = "q_sacrifice",
                name = "Leave your mark",
                type = QuestType.ACCUMULATED,
                currentLevel = 1,
                currentProgress = 0.0
            ),
            Quest(
                id = "q_summon",
                name = "Acquaintance",
                type = QuestType.ACCUMULATED,
                currentLevel = 1,
                currentProgress = 0.0
            ),
            Quest(
                id = "q_preachers",
                name = "Robe 'n Hood",
                type = QuestType.MILESTONE,
                currentLevel = 1,
                currentProgress = 0.0
            ),
            Quest(
                id = "q_conversion_rate",
                name = "Preach to the choir",
                type = QuestType.MILESTONE,
                currentLevel = 1,
                currentProgress = 0.0
            ),
            Quest(
                id = "q_eldritch_points",
                name = "Gifts from Beyond",
                type = QuestType.ACCUMULATED,
                currentLevel = 1,
                currentProgress = 0.0
            ),
            Quest(
                id = "q_daily_chests",
                name = "Returning",
                type = QuestType.ACCUMULATED,
                currentLevel = 1,
                currentProgress = 0.0
            )
        )
    }

    /**
     * Returns default list of Achievements.
     */
    fun createDefaultAchievements(): List<Achievement> {
        return listOf(
            Achievement(
                id = "a_baby_steps",
                name = "Baby Steps",
                description = "Convert your first resident",
                rewardChests = 1
            ),
            Achievement(
                id = "a_big_spender",
                name = "Big spender",
                description = "Buy a Worldly upgrade for more than $1,000,000",
                rewardChests = 3
            ),
            Achievement(
                id = "a_billionaire",
                name = "Billionaire",
                description = "Buy a Worldly upgrade for more than $1,000,000,000",
                rewardChests = 3
            ),
            Achievement(
                id = "a_lot_of_zeroes",
                name = "That's a lot of zeroes",
                description = "Buy a Worldly upgrade for more than $10,000,000,000,000,000",
                rewardChests = 5
            ),
            Achievement(
                id = "a_avogadro",
                name = "Avogadro's Credit Card",
                description = "Buy a Worldly upgrade for more than $6.02×10²³",
                rewardChests = 5
            ),
            Achievement(
                id = "a_scary_number",
                name = "Scary Number",
                description = "Buy a Supernatural upgrade for more than ✧666,666",
                rewardChests = 3
            ),
            Achievement(
                id = "a_upside_down",
                name = "Upside Down",
                description = "Buy a Supernatural upgrade for more than ✧999,999,999",
                rewardChests = 3
            ),
            Achievement(
                id = "a_increasing_faith",
                name = "Increasingly Faithful",
                description = "Buy a Supernatural upgrade for more than ✧12,345,678,910",
                rewardChests = 3
            ),
            Achievement(
                id = "a_ups_and_downs",
                name = "Ups and Downs",
                description = "Buy a Supernatural upgrade for more than ✧1,234,567,890,987,654,321",
                rewardChests = 5
            ),
            Achievement(
                id = "a_my_evil_lair",
                name = "My evil lair",
                description = "Unlock the Compound",
                rewardChests = 1
            ),
            Achievement(
                id = "a_teleconversion",
                name = "Teleconversion",
                description = "Reach a conversion target count of 30",
                rewardChests = 3
            ),
            Achievement(
                id = "a_brunch_time",
                name = "Brunch time",
                description = "Summon the Great One with at least 1,000,000 total followers in a single run",
                rewardChests = 3
            ),
            Achievement(
                id = "a_world_is_mine",
                name = "The world is mine",
                description = "Summon the Great One with at least 8,000,000,000 total followers in a single run",
                rewardChests = 10
            ),
            Achievement(
                id = "a_threes_a_crowd",
                name = "Three's a crowd",
                description = "Have 3 Super Preachers",
                rewardChests = 3
            ),
            Achievement(
                id = "a_that_was_fast",
                name = "That was fast",
                description = "Convert an entire settlement in one go",
                rewardChests = 5
            ),
            Achievement(
                id = "a_brand_recognition",
                name = "Brand Recognition",
                description = "Have 20 Cult Merch",
                rewardChests = 5
            ),
            Achievement(
                id = "a_liftoff",
                name = "We have liftoff",
                description = "Leave the planet the first time",
                rewardChests = 10
            ),
            Achievement(
                id = "a_six_seven",
                name = "Six Seven",
                description = "Have 67 Financing items. It's what the kids like, right?",
                rewardChests = 5
            ),
            Achievement(
                id = "a_so_you_like_this_huh",
                name = "So you like this huh",
                description = "Log in for a total of 7 days",
                rewardChests = 7
            ),
            Achievement(
                id = "a_its_been_how_long",
                name = "It's been how long?!",
                description = "Log in for a total of 30 days",
                rewardChests = 10
            ),
            Achievement(
                id = "a_highly_commended",
                name = "Highly Commended",
                description = "Unlock your first Commendation",
                rewardChests = 5
            )
        )
    }

    fun createDefaultCommendations(): List<Commendation> {
        return listOf(
            Commendation(
                id = "c_rocket_surgery",
                name = "Rocket Surgery",
                description = "Allows progressing to the Solar Stage.",
                cost = 1,
                prerequisiteIds = emptyList(),
                levelCapBonus = 5
            ),
            Commendation(
                id = "c_brand_name_gear",
                name = "Brand Name Gear",
                description = "Unlocks enhanced new abilities for Compound items.",
                cost = 1,
                prerequisiteIds = listOf("c_rocket_surgery")
            ),
            Commendation(
                id = "c_booming_business",
                name = "Booming Business",
                description = "Increases the multi/level of Non-Euclidean queueing from 1.5 to 1.75.",
                cost = 1,
                prerequisiteIds = listOf("c_brand_name_gear")
            ),
            Commendation(
                id = "c_vip_sacrifice",
                name = "VIP Sacrifice",
                description = "Active Preachers count towards Sacrifice follower count as a %.",
                cost = 1,
                prerequisiteIds = listOf("c_rocket_surgery")
            ),
            Commendation(
                id = "c_how_loud_can_they_get",
                name = "How loud can they get?",
                description = "Increases the multi/level of H.P.L book signing from 1.5 to 1.75.",
                cost = 1,
                prerequisiteIds = listOf("c_vip_sacrifice")
            )
            /*to add:
                c_stellar_neighborhood (unlock Stellar stage) requires c_booming_business and c_how_loud_can_they_get
                c_another_lane_buff (preachers give +1 base lane cap, super preachers +2) req c_stellar_neighborhood
                c_outsourcing_2 (unlocks Outsourcing II eldritch upgrade) req c_another_lane_buff
                c_rsvp (automatically unlock preachers when follower count is met) req c_stellar_neighborhood
                c_unlimited_power (upgrades dysangelism per level multi to 1.75) req c_rsvp
             */
        )
    }

    fun createDefaultCommendationsMap(): Map<String, Boolean> {
        return createDefaultCommendations().associate { it.id to false }
    }
}
