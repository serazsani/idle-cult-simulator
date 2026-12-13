package com.example.idlecultsimulator.ui

import android.app.Activity
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.idlecultsimulator.auth.PlayGamesAccountState
import com.example.idlecultsimulator.auth.PlayGamesAuthManager
import com.example.idlecultsimulator.game.CompoundItem
import com.example.idlecultsimulator.game.GameEngine
import com.example.idlecultsimulator.game.GameSaveManager
import com.example.idlecultsimulator.game.GameState
import com.example.idlecultsimulator.game.OfflineProgressCalculator
import com.example.idlecultsimulator.game.UpgradeCategory
import com.example.idlecultsimulator.game.VersionNote
import com.example.idlecultsimulator.game.VersionNotes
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

    private val _showUpdateNotes = MutableStateFlow(false)
    val showUpdateNotes: StateFlow<Boolean> = _showUpdateNotes.asStateFlow()

    private val _carePackageReward = MutableStateFlow<CompoundItem?>(null)
    val carePackageReward: StateFlow<CompoundItem?> = _carePackageReward.asStateFlow()

    private val _playGamesAccountState = MutableStateFlow(PlayGamesAccountState())
    val playGamesAccountState: StateFlow<PlayGamesAccountState> = _playGamesAccountState.asStateFlow()

    private val _showPlayGamesStartupPrompt = MutableStateFlow(false)
    val showPlayGamesStartupPrompt: StateFlow<Boolean> = _showPlayGamesStartupPrompt.asStateFlow()

    var versionName: String = "1.0"
        private set

    var updateNotes: List<VersionNote> = emptyList()
        private set

    private var hasPendingDailyReward = false

    init {
        // Load Play Games Account State
        val savedPgInfo = saveManager.loadPlayGamesAccountInfo()
        _playGamesAccountState.value = PlayGamesAccountState(
            isConnected = savedPgInfo.isConnected,
            playerId = savedPgInfo.playerId,
            displayName = savedPgInfo.displayName,
            iconImageUri = savedPgInfo.iconUri
        )

        if (!savedPgInfo.isConnected) {
            _showPlayGamesStartupPrompt.value = true
        }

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

        // 2. Check for App Updates
        val (currentVersionCode, versionStr) = getPackageVersionInfo()
        versionName = versionStr
        var lastSeenVersion = saveManager.getLastSeenVersionName()

        if (lastSeenVersion == null && (saveManager.getLastSeenVersionCode() > 0 || savedData != null)) {
            // Player is upgrading from an older version prior to versionName string tracking!
            lastSeenVersion = "1.00"
        }

        val missedNotes = VersionNotes.getNotesSince(lastSeenVersion, currentVersionName = versionStr)
        if (missedNotes.isNotEmpty()) {
            updateNotes = missedNotes
            _showUpdateNotes.value = true
        }

        saveManager.saveLastSeenVersionName(versionStr)
        saveManager.saveLastSeenVersionCode(currentVersionCode)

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
                achievements = com.example.idlecultsimulator.game.GameConfig.createDefaultAchievements(),
                hasConvertedEntireSettlementInOneGo = false,
                maxWorldlyUpgradeCostPaid = 0.0,
                maxRunFollowersAtSummon = 0L,
                totalSacrifices = 0L,
                totalSummons = 0L,
                totalEldritchObtained = 0L,
                totalDailyChestsClaimed = 0L,
                lastDailyRewardClaimedTimestamp = 0L,
                lastSavedTimestamp = now,
                numberFormatModeStr = NumberFormatMode.STANDARD.name,
                isAutoSacrificeActive = false
            )
        )
        _numberFormatMode.value = NumberFormatMode.STANDARD
        hasPendingDailyReward = false
        _showDailyReward.value = true
    }

    fun setAutoSacrificeActive(active: Boolean) {
        engine.setAutoSacrificeActive(active)
        saveGame()
    }

    private fun evaluateQuestsAndShowToasts() {
        val questToasts = engine.evaluateQuests()
        val achievementToasts = engine.evaluateAchievements()
        (questToasts + achievementToasts).forEach { msg ->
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

    fun buyAllUpgrades(category: UpgradeCategory) {
        if (engine.buyAllUpgrades(category)) {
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
        val reward = engine.openChest()
        if (reward != null) {
            _carePackageReward.value = reward
            saveGame()
        }
    }

    fun dismissCarePackageReward() {
        _carePackageReward.value = null
    }

    fun dismissUpdateNotes() {
        _showUpdateNotes.value = false
    }

    fun checkPlayGamesAuthOnStartup(activity: Activity) {
        PlayGamesAuthManager.checkAuthentication(activity) { isConnected, playerId, displayName, iconUri, errorMsg ->
            _playGamesAccountState.value = _playGamesAccountState.value.copy(
                isConnected = isConnected,
                playerId = playerId ?: _playGamesAccountState.value.playerId,
                displayName = displayName ?: _playGamesAccountState.value.displayName,
                iconImageUri = iconUri ?: _playGamesAccountState.value.iconImageUri,
                isLoading = false,
                errorMessage = if (!isConnected) errorMsg else null
            )
            if (isConnected) {
                _showPlayGamesStartupPrompt.value = false
                saveManager.savePlayGamesAccountState(
                    true,
                    _playGamesAccountState.value.playerId,
                    _playGamesAccountState.value.displayName,
                    _playGamesAccountState.value.iconImageUri
                )
            }
        }
    }

    fun signInPlayGames(activity: Activity) {
        _showPlayGamesStartupPrompt.value = false
        _playGamesAccountState.value = _playGamesAccountState.value.copy(isLoading = true, errorMessage = null)
        PlayGamesAuthManager.signIn(activity) { isConnected, playerId, displayName, iconUri, errorMsg ->
            _playGamesAccountState.value = PlayGamesAccountState(
                isConnected = isConnected,
                playerId = playerId,
                displayName = displayName,
                iconImageUri = iconUri,
                isLoading = false,
                errorMessage = if (!isConnected) (errorMsg ?: "Could not connect to Google Play Games") else null
            )
            saveManager.savePlayGamesAccountState(isConnected, playerId, displayName, iconUri)
        }
    }

    fun disconnectPlayGames() {
        _playGamesAccountState.value = PlayGamesAccountState(isConnected = false)
        saveManager.savePlayGamesAccountState(false, null, null, null)
    }

    fun dismissPlayGamesStartupPrompt() {
        _showPlayGamesStartupPrompt.value = false
    }

    private fun getPackageVersionInfo(): Pair<Int, String> {
        return try {
            val context = getApplication<Application>()
            val pm = context.packageManager
            val pkgName = context.packageName
            val pInfo = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(pkgName, android.content.pm.PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(pkgName, 0)
            }
            val versionCode = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                pInfo.longVersionCode.toInt()
            } else {
                @Suppress("DEPRECATION")
                pInfo.versionCode
            }
            val versionName = pInfo.versionName ?: "1.0"
            Pair(versionCode, versionName)
        } catch (e: Exception) {
            Pair(1, "1.0")
        }
    }
}
