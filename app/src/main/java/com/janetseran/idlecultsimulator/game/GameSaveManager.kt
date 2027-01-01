package com.janetseran.idlecultsimulator.game

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlin.math.pow

class GameSaveManager(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("idle_cult_save", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_HAS_SAVE = "has_save_data"
        private const val KEY_SETTLEMENT_LEVEL = "settlement_level"
        private const val KEY_MONEY = "money"
        private const val KEY_FAITH = "faith"
        private const val KEY_ELDRITCH_POINTS = "eldritch_points"
        private const val KEY_TOTAL_RESIDENTS = "total_residents"
        private const val KEY_UNCONVERTED_RESIDENTS = "unconverted_residents"
        private const val KEY_CONVERTED_FOLLOWERS = "converted_followers"
        private const val KEY_BONUS_FOLLOWERS = "bonus_followers"
        private const val KEY_TOTAL_RUN_CONVERTED = "total_run_converted"
        private const val KEY_TOTAL_ALL_TIME_CONVERTED = "total_all_time_converted"
        private const val KEY_UNLOCKED_PREACHERS = "unlocked_preachers"
        private const val KEY_NUMBER_FORMAT_MODE = "number_format_mode"
        private const val KEY_LAST_SAVED_TIMESTAMP = "last_saved_timestamp"
        private const val KEY_UPGRADE_PREFIX = "upgrade_level_"
        private const val KEY_ITEM_PREFIX = "item_count_"
        private const val KEY_QUEST_LEVEL_PREFIX = "quest_level_"
        private const val KEY_QUEST_PROGRESS_PREFIX = "quest_progress_"
        private const val KEY_ACHIEVEMENT_UNLOCKED_PREFIX = "achievement_unlocked_"
        private const val KEY_ACHIEVEMENT_TIMESTAMP_PREFIX = "achievement_timestamp_"
        private const val KEY_HAS_CONVERTED_ENTIRE_SETTLEMENT_IN_ONE_GO = "has_converted_entire_settlement_in_one_go"
        private const val KEY_MAX_WORLDLY_UPGRADE_COST = "max_worldly_upgrade_cost"
        private const val KEY_MAX_SUPER_UPGRADE_COST = "max_super_upgrade_cost"
        private const val KEY_MAX_RUN_FOLLOWERS_AT_SUMMON = "max_run_followers_at_summon"
        private const val KEY_TOTAL_SACRIFICES = "total_sacrifices"
        private const val KEY_TOTAL_SUMMONS = "total_summons"
        private const val KEY_TOTAL_ELDRITCH_OBTAINED = "total_eldritch_obtained"
        private const val KEY_TOTAL_DAILY_CHESTS_CLAIMED = "total_daily_chests_claimed"
        private const val KEY_LAST_DAILY_REWARD_CLAIMED_TIMESTAMP = "last_daily_reward_claimed_timestamp"
        private const val KEY_CHESTS_SINCE_LAST_JACKPOT = "chests_since_last_jackpot"
        private const val KEY_IS_AUTO_SACRIFICE_ACTIVE = "is_auto_sacrifice_active"
        private const val KEY_TUTORIAL_STEP = "tutorial_step"
        private const val KEY_LAST_SEEN_VERSION_CODE = "last_seen_version_code"
        private const val KEY_LAST_SEEN_VERSION_NAME = "last_seen_version_name"
        private const val KEY_PLAY_GAMES_CONNECTED = "play_games_connected"
        private const val KEY_PLAY_GAMES_PLAYER_ID = "play_games_player_id"
        private const val KEY_PLAY_GAMES_DISPLAY_NAME = "play_games_display_name"
        private const val KEY_PLAY_GAMES_ICON_URI = "play_games_icon_uri"
        private const val KEY_COMMENDATION_POINTS = "commendation_points"
        private const val KEY_IS_COMMENDATIONS_UNLOCKED = "is_commendations_unlocked"
        private const val KEY_COMMENDATION_PREFIX = "commendation_unlocked_"
        private const val KEY_HIGHEST_SACRIFICED_LEVEL = "highest_sacrificed_level"
        private const val KEY_IS_LEVEL_CAP_SACRIFICED = "is_level_cap_sacrificed"
        private const val KEY_IS_COMMENDATION_TAB_HIGHLIGHT_ACTIVE = "is_commendation_tab_highlight_active"
        private const val KEY_IS_COMMENDATION_ICON_HIGHLIGHT_ACTIVE = "is_commendation_icon_highlight_active"
    }

    fun getLastSeenVersionCode(): Int {
        return prefs.getInt(KEY_LAST_SEEN_VERSION_CODE, 0)
    }

    fun saveLastSeenVersionCode(versionCode: Int) {
        prefs.edit { putInt(KEY_LAST_SEEN_VERSION_CODE, versionCode) }
    }

    fun getLastSeenVersionName(): String? {
        return prefs.getString(KEY_LAST_SEEN_VERSION_NAME, null)
    }

    fun saveLastSeenVersionName(versionName: String) {
        prefs.edit { putString(KEY_LAST_SEEN_VERSION_NAME, versionName) }
    }

    fun saveGoogleAccountState(isConnected: Boolean, email: String?, displayName: String?, iconUri: String?) {
        prefs.edit {
            putBoolean(KEY_PLAY_GAMES_CONNECTED, isConnected)
            putString(KEY_PLAY_GAMES_PLAYER_ID, email)
            putString(KEY_PLAY_GAMES_DISPLAY_NAME, displayName)
            putString(KEY_PLAY_GAMES_ICON_URI, iconUri)
        }
    }

    fun loadGoogleAccountInfo(): GoogleAccountSavedInfo {
        return GoogleAccountSavedInfo(
            isConnected = prefs.getBoolean(KEY_PLAY_GAMES_CONNECTED, false),
            email = prefs.getString(KEY_PLAY_GAMES_PLAYER_ID, null),
            displayName = prefs.getString(KEY_PLAY_GAMES_DISPLAY_NAME, null),
            iconUri = prefs.getString(KEY_PLAY_GAMES_ICON_URI, null)
        )
    }

    fun hasSaveData(): Boolean {
        return prefs.getBoolean(KEY_HAS_SAVE, false)
    }

    fun saveGame(state: GameState, numberFormatModeName: String) {
        prefs.edit {
            putBoolean(KEY_HAS_SAVE, true)
            putInt(KEY_SETTLEMENT_LEVEL, state.settlementLevel)
            putString(KEY_MONEY, state.money.toString())
            putString(KEY_FAITH, state.faith.toString())
            putLong(KEY_ELDRITCH_POINTS, state.eldritchPoints)
            putLong(KEY_TOTAL_RESIDENTS, state.totalResidentsInSettlement)
            putLong(KEY_UNCONVERTED_RESIDENTS, state.unconvertedResidentsCount)
            putLong(KEY_CONVERTED_FOLLOWERS, state.convertedFollowersCount)
            putLong(KEY_BONUS_FOLLOWERS, state.bonusFollowersCount)
            putLong(KEY_TOTAL_RUN_CONVERTED, state.totalRunConvertedResidents)
            putLong(KEY_TOTAL_ALL_TIME_CONVERTED, state.totalAllTimeConvertedResidents)
            putInt(KEY_UNLOCKED_PREACHERS, state.unlockedPreachersCount)
            putString(KEY_NUMBER_FORMAT_MODE, numberFormatModeName)
            putLong(KEY_LAST_SAVED_TIMESTAMP, System.currentTimeMillis())

            putLong(KEY_TOTAL_SACRIFICES, state.totalSacrificesCount)
            putLong(KEY_TOTAL_SUMMONS, state.totalSummonsCount)
            putLong(KEY_TOTAL_ELDRITCH_OBTAINED, state.totalEldritchPointsObtained)
            putLong(KEY_TOTAL_DAILY_CHESTS_CLAIMED, state.totalDailyChestsClaimed)
            putLong(KEY_LAST_DAILY_REWARD_CLAIMED_TIMESTAMP, state.lastDailyRewardClaimedTimestamp)
            putInt(KEY_CHESTS_SINCE_LAST_JACKPOT, state.chestsSinceLastJackpot)

            state.upgrades.forEach { upgrade ->
                putInt("$KEY_UPGRADE_PREFIX${upgrade.id}", upgrade.currentLevel)
            }

            state.compoundItems.forEach { item ->
                putInt("$KEY_ITEM_PREFIX${item.id}", item.count)
            }

            state.quests.forEach { quest ->
                putInt("$KEY_QUEST_LEVEL_PREFIX${quest.id}", quest.currentLevel)
                putString("$KEY_QUEST_PROGRESS_PREFIX${quest.id}", quest.currentProgress.toString())
            }

            state.achievements.forEach { achievement ->
                putBoolean("$KEY_ACHIEVEMENT_UNLOCKED_PREFIX${achievement.id}", achievement.isUnlocked)
                putLong("$KEY_ACHIEVEMENT_TIMESTAMP_PREFIX${achievement.id}", achievement.unlockedTimestamp)
            }
            putBoolean(KEY_HAS_CONVERTED_ENTIRE_SETTLEMENT_IN_ONE_GO, state.hasConvertedEntireSettlementInOneGo)
            putString(KEY_MAX_WORLDLY_UPGRADE_COST, state.maxWorldlyUpgradeCostPaid.toString())
            putString(KEY_MAX_SUPER_UPGRADE_COST, state.maxSuperUpgradeCostPaid.toString())
            putLong(KEY_MAX_RUN_FOLLOWERS_AT_SUMMON, state.maxRunFollowersAtSummon)
            putBoolean(KEY_IS_AUTO_SACRIFICE_ACTIVE, state.isAutoSacrificeActive)
            putInt(KEY_TUTORIAL_STEP, state.tutorialStep)
            putInt(KEY_COMMENDATION_POINTS, state.commendationPoints)
            putBoolean(KEY_IS_COMMENDATIONS_UNLOCKED, state.isCommendationsUnlocked)
            putInt(KEY_HIGHEST_SACRIFICED_LEVEL, state.highestSacrificedLevel)
            putBoolean(KEY_IS_LEVEL_CAP_SACRIFICED, state.isLevelCapSacrificed)
            putBoolean(KEY_IS_COMMENDATION_TAB_HIGHLIGHT_ACTIVE, state.isCommendationTabHighlightActive)
            putBoolean(KEY_IS_COMMENDATION_ICON_HIGHLIGHT_ACTIVE, state.isCommendationIconHighlightActive)
            state.commendations.forEach { (id, isUnlocked) ->
                putBoolean("$KEY_COMMENDATION_PREFIX$id", isUnlocked)
            }
        }
    }

    fun loadNumberFormatMode(): String {
        return prefs.getString(KEY_NUMBER_FORMAT_MODE, "STANDARD") ?: "STANDARD"
    }

    fun loadGame(): LoadedData? {
        if (!hasSaveData()) return null

        val level = prefs.getInt(KEY_SETTLEMENT_LEVEL, 1)
        val money = prefs.getString(KEY_MONEY, "0.0")?.toDoubleOrNull() ?: 0.0
        val faith = prefs.getString(KEY_FAITH, "0.0")?.toDoubleOrNull() ?: 0.0
        val eldritchPoints = prefs.getLong(KEY_ELDRITCH_POINTS, 0L)
        val totalResidents = prefs.getLong(KEY_TOTAL_RESIDENTS, GameConfig.calculateMaxResidents(level))
        val unconverted = prefs.getLong(KEY_UNCONVERTED_RESIDENTS, totalResidents)
        val converted = prefs.getLong(KEY_CONVERTED_FOLLOWERS, 0L)
        val bonusFollowers = prefs.getLong(KEY_BONUS_FOLLOWERS, 0L)
        val totalRunConverted = prefs.getLong(KEY_TOTAL_RUN_CONVERTED, 0L)
        val totalAllTimeConverted = prefs.getLong(KEY_TOTAL_ALL_TIME_CONVERTED, 0L)
        val unlockedPreachers = prefs.getInt(KEY_UNLOCKED_PREACHERS, 0)
        val lastSavedTimestamp = prefs.getLong(KEY_LAST_SAVED_TIMESTAMP, 0L)
        val numberFormatModeStr = loadNumberFormatMode()

        val totalSacrifices = prefs.getLong(KEY_TOTAL_SACRIFICES, 0L)
        val totalSummons = prefs.getLong(KEY_TOTAL_SUMMONS, 0L)
        val totalEldritchObtained = prefs.getLong(KEY_TOTAL_ELDRITCH_OBTAINED, 0L)
        val totalDailyChestsClaimed = prefs.getLong(KEY_TOTAL_DAILY_CHESTS_CLAIMED, 0L)
        val lastDailyRewardClaimed = prefs.getLong(KEY_LAST_DAILY_REWARD_CLAIMED_TIMESTAMP, 0L)
        val chestsSinceLastJackpot = prefs.getInt(KEY_CHESTS_SINCE_LAST_JACKPOT, 0)

        val savedMaxWorldlyCost = prefs.getString(KEY_MAX_WORLDLY_UPGRADE_COST, "0.0")?.toDoubleOrNull() ?: 0.0
        val savedMaxSuperCost = prefs.getString(KEY_MAX_SUPER_UPGRADE_COST, "0.0")?.toDoubleOrNull() ?: 0.0
        val savedMaxRunFollowersAtSummon = prefs.getLong(KEY_MAX_RUN_FOLLOWERS_AT_SUMMON, 0L)
        val hasConvertedEntireSettlementInOneGo = prefs.getBoolean(KEY_HAS_CONVERTED_ENTIRE_SETTLEMENT_IN_ONE_GO, false)
        val isAutoSacrificeActive = prefs.getBoolean(KEY_IS_AUTO_SACRIFICE_ACTIVE, false)
        val tutorialStep = if (prefs.contains(KEY_TUTORIAL_STEP)) {
            prefs.getInt(KEY_TUTORIAL_STEP, 1)
        } else {
            6 // Completed for existing legacy saves
        }

        val defaultUpgrades = GameConfig.createDefaultUpgrades()
        defaultUpgrades.forEach { upgrade ->
            val savedLevel = prefs.getInt("$KEY_UPGRADE_PREFIX${upgrade.id}", 0)
            upgrade.currentLevel = savedLevel
        }

        val commendationPoints = prefs.getInt(KEY_COMMENDATION_POINTS, 0)
        val isCommendationsUnlocked = prefs.getBoolean(KEY_IS_COMMENDATIONS_UNLOCKED, false)
        val highestSacrificedLevel = prefs.getInt(KEY_HIGHEST_SACRIFICED_LEVEL, 0)
        val isLevelCapSacrificed = prefs.getBoolean(KEY_IS_LEVEL_CAP_SACRIFICED, false)
        val isCommendationTabHighlightActive = prefs.getBoolean(KEY_IS_COMMENDATION_TAB_HIGHLIGHT_ACTIVE, false)
        val isCommendationIconHighlightActive = prefs.getBoolean(KEY_IS_COMMENDATION_ICON_HIGHLIGHT_ACTIVE, false)

        val commendationsMap = GameConfig.createDefaultCommendationsMap().toMutableMap()

        prefs.all.keys.filter { it.startsWith(KEY_COMMENDATION_PREFIX) }.forEach { key ->
            val id = key.removePrefix(KEY_COMMENDATION_PREFIX)
            commendationsMap[id] = prefs.getBoolean(key, false)
        }

        val isBrandNameGearUnlocked = commendationsMap["c_brand_name_gear"] == true

        val defaultItems = GameConfig.createDefaultCompoundItems(isBrandNameGearUnlocked)
        defaultItems.forEach { item ->
            val savedCount = prefs.getInt("$KEY_ITEM_PREFIX${item.id}", 0)
            item.count = savedCount
        }

        val defaultQuests = GameConfig.createDefaultQuests()
        defaultQuests.forEach { quest ->
            val savedLevel = prefs.getInt("$KEY_QUEST_LEVEL_PREFIX${quest.id}", 1)
            val savedProgress = prefs.getString("$KEY_QUEST_PROGRESS_PREFIX${quest.id}", "0.0")?.toDoubleOrNull() ?: 0.0
            quest.currentLevel = savedLevel
            quest.currentProgress = savedProgress
        }

        val defaultAchievements = GameConfig.createDefaultAchievements()
        defaultAchievements.forEach { achievement ->
            val unlocked = prefs.getBoolean("$KEY_ACHIEVEMENT_UNLOCKED_PREFIX${achievement.id}", false)
            val timestamp = prefs.getLong("$KEY_ACHIEVEMENT_TIMESTAMP_PREFIX${achievement.id}", 0L)
            achievement.isUnlocked = unlocked
            achievement.unlockedTimestamp = timestamp
        }

        var calculatedMaxWorldlyCost = savedMaxWorldlyCost
        if (calculatedMaxWorldlyCost == 0.0) {
            val financingCount = defaultItems.find { it.id == "financing" }?.count ?: 0
            val discountMultiplier = 0.98.pow(financingCount.toDouble())
            defaultUpgrades.filter { it.category == UpgradeCategory.WORLDLY && it.currentLevel > 0 }.forEach { up ->
                for (lvl in 1..up.currentLevel) {
                    val cost = up.baseCost * up.costMultiplier.pow((lvl - 1).toDouble()) * discountMultiplier
                    if (cost > calculatedMaxWorldlyCost) {
                        calculatedMaxWorldlyCost = cost
                    }
                }
            }
        }

        var calculatedMaxSuperCost = savedMaxSuperCost
        if (calculatedMaxSuperCost == 0.0) {
            val fancyRitualCount = defaultItems.find { it.id == "fancy_ritual" }?.count ?: 0
            val discountMultiplier = 0.98.pow(fancyRitualCount.toDouble())
            defaultUpgrades.filter { it.category == UpgradeCategory.SUPERNATURAL && it.currentLevel > 0 }.forEach { up ->
                for (lvl in 1..up.currentLevel) {
                    val cost = up.baseCost * up.costMultiplier.pow((lvl - 1).toDouble()) * discountMultiplier
                    if (cost > calculatedMaxSuperCost) {
                        calculatedMaxSuperCost = cost
                    }
                }
            }
        }

        return LoadedData(
            settlementLevel = level,
            money = money,
            faith = faith,
            eldritchPoints = eldritchPoints,
            totalResidents = totalResidents,
            unconvertedResidents = unconverted,
            convertedFollowers = converted,
            bonusFollowers = bonusFollowers,
            totalRunConverted = totalRunConverted,
            totalAllTimeConverted = totalAllTimeConverted,
            unlockedPreachers = unlockedPreachers,
            upgrades = defaultUpgrades,
            compoundItems = defaultItems,
            quests = defaultQuests,
            achievements = defaultAchievements,
            hasConvertedEntireSettlementInOneGo = hasConvertedEntireSettlementInOneGo,
            maxWorldlyUpgradeCostPaid = calculatedMaxWorldlyCost,
            maxSuperUpgradeCostPaid = calculatedMaxSuperCost,
            maxRunFollowersAtSummon = savedMaxRunFollowersAtSummon,
            totalSacrifices = totalSacrifices,
            totalSummons = totalSummons,
            totalEldritchObtained = totalEldritchObtained,
            totalDailyChestsClaimed = totalDailyChestsClaimed,
            lastDailyRewardClaimedTimestamp = lastDailyRewardClaimed,
            chestsSinceLastJackpot = chestsSinceLastJackpot,
            lastSavedTimestamp = lastSavedTimestamp,
            numberFormatModeStr = numberFormatModeStr,
            isAutoSacrificeActive = isAutoSacrificeActive,
            tutorialStep = tutorialStep,
            commendationPoints = commendationPoints,
            isCommendationsUnlocked = isCommendationsUnlocked,
            commendations = commendationsMap,
            highestSacrificedLevel = highestSacrificedLevel,
            isLevelCapSacrificed = isLevelCapSacrificed,
            isCommendationTabHighlightActive = isCommendationTabHighlightActive,
            isCommendationIconHighlightActive = isCommendationIconHighlightActive
        )
    }

    fun clearSave() {
        prefs.edit { clear() }
    }

    fun exportSaveToJson(): String {
        val json = org.json.JSONObject()
        prefs.all.forEach { (key, value) ->
            if (value != null) {
                json.put(key, value)
            }
        }
        return json.toString()
    }

    fun importSaveFromJson(jsonString: String) {
        val json = org.json.JSONObject(jsonString)
        prefs.edit {
            clear()
            val keys = json.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val value = json.get(key)
                when (value) {
                    is Boolean -> putBoolean(key, value)
                    is Int -> putInt(key, value)
                    is Long -> putLong(key, value)
                    is Float -> putFloat(key, value)
                    is Double -> putString(key, value.toString())
                    is String -> putString(key, value)
                    else -> putString(key, value.toString())
                }
            }
        }
    }

    data class GoogleAccountSavedInfo(
        val isConnected: Boolean,
        val email: String?,
        val displayName: String?,
        val iconUri: String?
    )

    data class LoadedData(
        val settlementLevel: Int,
        val money: Double,
        val faith: Double,
        val eldritchPoints: Long,
        val totalResidents: Long,
        val unconvertedResidents: Long,
        val convertedFollowers: Long,
        val bonusFollowers: Long,
        val totalRunConverted: Long,
        val totalAllTimeConverted: Long,
        val unlockedPreachers: Int,
        val upgrades: List<Upgrade>,
        val compoundItems: List<CompoundItem>,
        val quests: List<Quest>,
        val achievements: List<Achievement>,
        val hasConvertedEntireSettlementInOneGo: Boolean = false,
        val maxWorldlyUpgradeCostPaid: Double,
        val maxSuperUpgradeCostPaid: Double = 0.0,
        val maxRunFollowersAtSummon: Long,
        val totalSacrifices: Long,
        val totalSummons: Long,
        val totalEldritchObtained: Long,
        val totalDailyChestsClaimed: Long,
        val lastDailyRewardClaimedTimestamp: Long,
        val chestsSinceLastJackpot: Int = 0,
        val lastSavedTimestamp: Long,
        val numberFormatModeStr: String,
        val isAutoSacrificeActive: Boolean = false,
        val tutorialStep: Int = 1,
        val commendationPoints: Int = 0,
        val isCommendationsUnlocked: Boolean = false,
        val commendations: Map<String, Boolean> = emptyMap(),
        val highestSacrificedLevel: Int = 0,
        val isLevelCapSacrificed: Boolean = false,
        val isCommendationTabHighlightActive: Boolean = false,
        val isCommendationIconHighlightActive: Boolean = false
    )
}
