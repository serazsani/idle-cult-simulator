package com.example.idlecultsimulator.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.idlecultsimulator.game.GameEngine
import com.example.idlecultsimulator.game.GameSaveManager
import com.example.idlecultsimulator.game.GameState
import com.example.idlecultsimulator.game.OfflineProgressCalculator
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class GameViewModel(application: Application) : AndroidViewModel(application) {

    val engine = GameEngine()
    val gameState: StateFlow<GameState> = engine.gameState

    private val saveManager = GameSaveManager(application)

    private val _numberFormatMode = MutableStateFlow(NumberFormatMode.STANDARD)
    val numberFormatMode: StateFlow<NumberFormatMode> = _numberFormatMode.asStateFlow()

    private val _offlineResult = MutableStateFlow<OfflineProgressCalculator.OfflineResult?>(null)
    val offlineResult: StateFlow<OfflineProgressCalculator.OfflineResult?> = _offlineResult.asStateFlow()

    private val _showDailyReward = MutableStateFlow(false)
    val showDailyReward: StateFlow<Boolean> = _showDailyReward.asStateFlow()

    private var hasPendingDailyReward = false

    init {
        // 1. Load saved game state if present
        val savedData = saveManager.loadGame()
        if (savedData != null) {
            engine.loadState(savedData)

            // Restore number format mode
            try {
                _numberFormatMode.value = NumberFormatMode.valueOf(savedData.numberFormatModeStr)
            } catch (e: Exception) {
                _numberFormatMode.value = NumberFormatMode.STANDARD
            }

            // Check midnight rollover and calculate offline progress
            if (savedData.lastSavedTimestamp > 0L) {
                val now = System.currentTimeMillis()
                val lastClaimed = savedData.lastDailyRewardClaimedTimestamp

                val isEligible = if (lastClaimed > 0L) {
                    isMidnightBetween(lastClaimed, now)
                } else {
                    // Fallback for saved games prior to lastDailyRewardClaimedTimestamp tracking
                    isMidnightBetween(savedData.lastSavedTimestamp, now)
                }

                if (isEligible) {
                    hasPendingDailyReward = true
                }

                val offlineSec = (now - savedData.lastSavedTimestamp) / 1000.0

                if (offlineSec >= 1.0) {
                    val preMoney = engine.gameState.value.money
                    val preFaith = engine.gameState.value.faith
                    val preConverted = engine.gameState.value.convertedFollowersCount

                    engine.applyOfflineProgress(offlineSec)

                    val postState = engine.gameState.value
                    val earnedMoney = postState.money - preMoney
                    val earnedFaith = postState.faith - preFaith
                    val earnedFollowers = postState.convertedFollowersCount - preConverted

                    if (earnedMoney > 0.0 || earnedFaith > 0.0 || earnedFollowers > 0L) {
                        _offlineResult.value = OfflineProgressCalculator.OfflineResult(
                            addedMoney = earnedMoney,
                            addedFaith = earnedFaith,
                            newlyConvertedFollowers = earnedFollowers,
                            simulatedTimeSec = offlineSec.coerceAtMost(postState.maxOfflineHours * 3600.0)
                        )
                    }
                }

                if (_offlineResult.value == null && hasPendingDailyReward) {
                    _showDailyReward.value = true
                    hasPendingDailyReward = false
                }
            }
        } else {
            // First time opening the game after installing: greet instantly with daily login reward!
            _showDailyReward.value = true
        }

        // 3. Game tick loop running on ViewModel scope with periodic auto-save
        viewModelScope.launch {
            var lastTime = System.currentTimeMillis()
            var tickCounter = 0
            while (true) {
                val now = System.currentTimeMillis()
                val deltaSec = (now - lastTime) / 1000.0
                lastTime = now
                engine.tick(deltaSec)
                evaluateQuestsAndShowToasts()

                // Check if midnight passed while app is open
                checkDailyRewardAvailability(now)

                tickCounter++
                if (tickCounter >= 50) { // Save every ~5 seconds (50 ticks * 100ms)
                    tickCounter = 0
                    saveGame()
                }

                delay(100) // tick 10 times per second
            }
        }
    }

    private fun checkDailyRewardAvailability(now: Long) {
        if (_showDailyReward.value || _offlineResult.value != null || hasPendingDailyReward) {
            return
        }
        val lastClaimed = engine.gameState.value.lastDailyRewardClaimedTimestamp
        if (lastClaimed > 0L && isMidnightBetween(lastClaimed, now)) {
            _showDailyReward.value = true
        }
    }

    private fun isMidnightBetween(lastSavedTimestamp: Long, currentTimestamp: Long): Boolean {
        if (lastSavedTimestamp <= 0L || currentTimestamp <= lastSavedTimestamp) return false
        val calSaved = java.util.Calendar.getInstance().apply { timeInMillis = lastSavedTimestamp }
        val calCurrent = java.util.Calendar.getInstance().apply { timeInMillis = currentTimestamp }

        val yearSaved = calSaved.get(java.util.Calendar.YEAR)
        val daySaved = calSaved.get(java.util.Calendar.DAY_OF_YEAR)

        val yearCurrent = calCurrent.get(java.util.Calendar.YEAR)
        val dayCurrent = calCurrent.get(java.util.Calendar.DAY_OF_YEAR)

        return (yearCurrent > yearSaved) || (yearCurrent == yearSaved && dayCurrent > daySaved)
    }

    fun saveGame() {
        saveManager.saveGame(engine.gameState.value, numberFormatMode.value.name)
    }

    fun dismissOfflineDialog() {
        _offlineResult.value = null
        if (hasPendingDailyReward) {
            _showDailyReward.value = true
            hasPendingDailyReward = false
        }
    }

    fun claimDailyReward() {
        _showDailyReward.value = false
        if (engine.claimDailyReward()) {
            evaluateQuestsAndShowToasts()
            saveGame()
        }
    }

    fun simulateOfflineProgress(offlineDurationSec: Double) {
        val preState = engine.gameState.value
        engine.applyOfflineProgress(offlineDurationSec)
        val postState = engine.gameState.value

        val earnedMoney = postState.money - preState.money
        val earnedFaith = postState.faith - preState.faith
        val earnedFollowers = postState.convertedFollowersCount - preState.convertedFollowersCount

        _offlineResult.value = OfflineProgressCalculator.OfflineResult(
            addedMoney = earnedMoney,
            addedFaith = earnedFaith,
            newlyConvertedFollowers = earnedFollowers,
            simulatedTimeSec = offlineDurationSec.coerceAtMost(postState.maxOfflineHours * 3600.0)
        )
        saveGame()
    }

    fun clearSaveData() {
        saveManager.clearSave()
        val now = System.currentTimeMillis()
        engine.loadState(
            GameSaveManager.LoadedData(
                settlementLevel = 1,
                money = 0.0,
                faith = 0.0,
                eldritchPoints = 0L,
                totalResidents = com.example.idlecultsimulator.game.GameConfig.calculateMaxResidents(1),
                unconvertedResidents = com.example.idlecultsimulator.game.GameConfig.calculateMaxResidents(1),
                convertedFollowers = 0L,
                bonusFollowers = 0L,
                totalRunConverted = 0L,
                totalAllTimeConverted = 0L,
                unlockedPreachers = 0,
                upgrades = com.example.idlecultsimulator.game.GameConfig.createDefaultUpgrades(),
                compoundItems = com.example.idlecultsimulator.game.GameConfig.createDefaultCompoundItems(),
                quests = com.example.idlecultsimulator.game.GameConfig.createDefaultQuests(),
                totalSacrifices = 0L,
                totalSummons = 0L,
                totalEldritchObtained = 0L,
                totalDailyChestsClaimed = 0L,
                lastDailyRewardClaimedTimestamp = 0L,
                lastSavedTimestamp = now,
                numberFormatModeStr = NumberFormatMode.STANDARD.name
            )
        )
        _numberFormatMode.value = NumberFormatMode.STANDARD
        hasPendingDailyReward = false
        _showDailyReward.value = true
    }

    private fun evaluateQuestsAndShowToasts() {
        val toasts = engine.evaluateQuests()
        toasts.forEach { msg ->
            android.widget.Toast.makeText(getApplication(), msg, android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    fun setNumberFormatMode(mode: NumberFormatMode) {
        _numberFormatMode.value = mode
        saveGame()
    }

    fun tapLane(laneIndex: Int) {
        engine.tapLane(laneIndex)
        evaluateQuestsAndShowToasts()
    }

    fun tapFirstUnconvertedResident() {
        engine.tapFirstUnconvertedResident()
        evaluateQuestsAndShowToasts()
    }

    fun buyUpgrade(upgradeId: String) {
        if (engine.buyUpgrade(upgradeId)) {
            evaluateQuestsAndShowToasts()
            saveGame()
        }
    }

    fun unlockNextPreacher() {
        if (engine.unlockNextPreacher()) {
            evaluateQuestsAndShowToasts()
            saveGame()
        }
    }

    fun sacrificeSettlement() {
        if (engine.sacrificeSettlement()) {
            evaluateQuestsAndShowToasts()
            saveGame()
        }
    }

    fun summonGreatOnePrestige() {
        if (engine.summonGreatOnePrestige()) {
            evaluateQuestsAndShowToasts()
            saveGame()
        }
    }

    fun openChest() {
        if (engine.openChest()) {
            saveGame()
        }
    }
}
