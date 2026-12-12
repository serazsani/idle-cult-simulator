package com.example.idlecultsimulator.game

import android.content.Context
import android.content.SharedPreferences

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
        private const val KEY_TOTAL_SACRIFICES = "total_sacrifices"
        private const val KEY_TOTAL_SUMMONS = "total_summons"
        private const val KEY_TOTAL_ELDRITCH_OBTAINED = "total_eldritch_obtained"
        private const val KEY_TOTAL_DAILY_CHESTS_CLAIMED = "total_daily_chests_claimed"
        private const val KEY_LAST_DAILY_REWARD_CLAIMED_TIMESTAMP = "last_daily_reward_claimed_timestamp"
    }

    fun hasSaveData(): Boolean {
        return prefs.getBoolean(KEY_HAS_SAVE, false)
    }

    fun saveGame(state: GameState, numberFormatModeName: String) {
        val editor = prefs.edit()
        editor.putBoolean(KEY_HAS_SAVE, true)
        editor.putInt(KEY_SETTLEMENT_LEVEL, state.settlementLevel)
        editor.putString(KEY_MONEY, state.money.toString())
        editor.putString(KEY_FAITH, state.faith.toString())
        editor.putLong(KEY_ELDRITCH_POINTS, state.eldritchPoints)
        editor.putLong(KEY_TOTAL_RESIDENTS, state.totalResidentsInSettlement)
        editor.putLong(KEY_UNCONVERTED_RESIDENTS, state.unconvertedResidentsCount)
        editor.putLong(KEY_CONVERTED_FOLLOWERS, state.convertedFollowersCount)
        editor.putLong(KEY_BONUS_FOLLOWERS, state.bonusFollowersCount)
        editor.putLong(KEY_TOTAL_RUN_CONVERTED, state.totalRunConvertedResidents)
        editor.putLong(KEY_TOTAL_ALL_TIME_CONVERTED, state.totalAllTimeConvertedResidents)
        editor.putInt(KEY_UNLOCKED_PREACHERS, state.unlockedPreachersCount)
        editor.putString(KEY_NUMBER_FORMAT_MODE, numberFormatModeName)
        editor.putLong(KEY_LAST_SAVED_TIMESTAMP, System.currentTimeMillis())

        editor.putLong(KEY_TOTAL_SACRIFICES, state.totalSacrificesCount)
        editor.putLong(KEY_TOTAL_SUMMONS, state.totalSummonsCount)
        editor.putLong(KEY_TOTAL_ELDRITCH_OBTAINED, state.totalEldritchPointsObtained)
        editor.putLong(KEY_TOTAL_DAILY_CHESTS_CLAIMED, state.totalDailyChestsClaimed)
        editor.putLong(KEY_LAST_DAILY_REWARD_CLAIMED_TIMESTAMP, state.lastDailyRewardClaimedTimestamp)

        state.upgrades.forEach { upgrade ->
            editor.putInt("$KEY_UPGRADE_PREFIX${upgrade.id}", upgrade.currentLevel)
        }

        state.compoundItems.forEach { item ->
            editor.putInt("$KEY_ITEM_PREFIX${item.id}", item.count)
        }

        state.quests.forEach { quest ->
            editor.putInt("$KEY_QUEST_LEVEL_PREFIX${quest.id}", quest.currentLevel)
            editor.putString("$KEY_QUEST_PROGRESS_PREFIX${quest.id}", quest.currentProgress.toString())
        }

        editor.apply()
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

        val defaultUpgrades = GameConfig.createDefaultUpgrades()
        defaultUpgrades.forEach { upgrade ->
            val savedLevel = prefs.getInt("$KEY_UPGRADE_PREFIX${upgrade.id}", 0)
            upgrade.currentLevel = savedLevel
        }

        val defaultItems = GameConfig.createDefaultCompoundItems()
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
            totalSacrifices = totalSacrifices,
            totalSummons = totalSummons,
            totalEldritchObtained = totalEldritchObtained,
            totalDailyChestsClaimed = totalDailyChestsClaimed,
            lastDailyRewardClaimedTimestamp = lastDailyRewardClaimed,
            lastSavedTimestamp = lastSavedTimestamp,
            numberFormatModeStr = numberFormatModeStr
        )
    }

    fun clearSave() {
        prefs.edit().clear().apply()
    }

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
        val totalSacrifices: Long,
        val totalSummons: Long,
        val totalEldritchObtained: Long,
        val totalDailyChestsClaimed: Long,
        val lastDailyRewardClaimedTimestamp: Long,
        val lastSavedTimestamp: Long,
        val numberFormatModeStr: String
    )
}
