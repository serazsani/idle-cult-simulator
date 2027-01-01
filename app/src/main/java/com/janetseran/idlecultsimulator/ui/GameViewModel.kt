package com.janetseran.idlecultsimulator.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.janetseran.idlecultsimulator.auth.GoogleAccountState
import com.janetseran.idlecultsimulator.auth.GoogleAccountUser
import com.janetseran.idlecultsimulator.auth.GoogleAuthManager
import com.janetseran.idlecultsimulator.game.CompoundItem
import com.janetseran.idlecultsimulator.game.GameEngine
import com.janetseran.idlecultsimulator.game.GameSaveManager
import com.janetseran.idlecultsimulator.game.GameState
import com.janetseran.idlecultsimulator.game.GoogleDriveSaveManager
import com.janetseran.idlecultsimulator.game.OfflineProgressCalculator
import com.janetseran.idlecultsimulator.game.UpgradeCategory
import com.janetseran.idlecultsimulator.game.VersionNote
import com.janetseran.idlecultsimulator.game.VersionNotes
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class GameViewModel(application: Application) : AndroidViewModel(application) {

    val engine = GameEngine()
    val gameState: StateFlow<GameState> = engine.gameState

    private val saveManager = GameSaveManager(application)
    val googleAuthManager = GoogleAuthManager(application)
    private val googleDriveSaveManager = GoogleDriveSaveManager(application)

    private val _numberFormatMode = MutableStateFlow(NumberFormatMode.STANDARD)
    val numberFormatMode: StateFlow<NumberFormatMode> = _numberFormatMode.asStateFlow()

    private val _offlineResult = MutableStateFlow<OfflineProgressCalculator.OfflineResult?>(null)
    val offlineResult: StateFlow<OfflineProgressCalculator.OfflineResult?> = _offlineResult.asStateFlow()

    private val _showDailyReward = MutableStateFlow(false)
    val showDailyReward: StateFlow<Boolean> = _showDailyReward.asStateFlow()

    private val _isDailyRewardCombined = MutableStateFlow(false)
    val isDailyRewardCombined: StateFlow<Boolean> = _isDailyRewardCombined.asStateFlow()

    private val _showUpdateNotes = MutableStateFlow(false)
    val showUpdateNotes: StateFlow<Boolean> = _showUpdateNotes.asStateFlow()

    private val _carePackageReward = MutableStateFlow<List<CompoundItem>?>(null)
    val carePackageReward: StateFlow<List<CompoundItem>?> = _carePackageReward.asStateFlow()

    private val _googleAccountState = MutableStateFlow(GoogleAccountState())
    val googleAccountState: StateFlow<GoogleAccountState> = _googleAccountState.asStateFlow()

    private val _showGoogleStartupPrompt = MutableStateFlow(false)
    val showGoogleStartupPrompt: StateFlow<Boolean> = _showGoogleStartupPrompt.asStateFlow()

    private val _cloudSaveStatus = MutableStateFlow<String?>(null)
    val cloudSaveStatus: StateFlow<String?> = _cloudSaveStatus.asStateFlow()

    private val _isCloudOperationInProgress = MutableStateFlow(false)
    val isCloudOperationInProgress: StateFlow<Boolean> = _isCloudOperationInProgress.asStateFlow()

    var versionName: String = "1.0"
        private set

    var updateNotes: List<VersionNote> = emptyList()
        private set

    init {
        // Load Google Account State
        val savedInfo = saveManager.loadGoogleAccountInfo()
        _googleAccountState.value = GoogleAccountState(
            isConnected = savedInfo.isConnected,
            email = savedInfo.email,
            displayName = savedInfo.displayName,
            iconImageUri = savedInfo.iconUri
        )

        if (!savedInfo.isConnected) {
            _showGoogleStartupPrompt.value = true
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

                val offlineSec = (now - savedData.lastSavedTimestamp) / 1000.0

                if (offlineSec >= 1.0) {
                    val result = engine.applyOfflineProgress(offlineSec)

                    if (result.addedMoney > 0.0 || result.addedFaith > 0.0 || result.newlyConvertedFollowers > 0L || result.totalSacrificesPerformed > 0L) {
                        _offlineResult.value = result
                    }
                }

                if (_offlineResult.value != null && isEligible) {
                    _isDailyRewardCombined.value = true
                    _showDailyReward.value = false
                } else if (_offlineResult.value == null && isEligible) {
                    _showDailyReward.value = true
                    _isDailyRewardCombined.value = false
                } else {
                    _isDailyRewardCombined.value = false
                }
            }
        } else {
            // First time opening the game after installing: greet instantly with daily login reward & set tutorial step 1!
            _showDailyReward.value = true
            _isDailyRewardCombined.value = false
            engine.setTutorialStep(1)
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
        if (_showDailyReward.value || _offlineResult.value != null || _isDailyRewardCombined.value) {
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
        if (_isDailyRewardCombined.value) {
            _isDailyRewardCombined.value = false
            if (engine.claimDailyReward()) {
                evaluateQuestsAndShowToasts()
            }
        }
        _offlineResult.value = null
        saveGame()
    }

    fun claimDailyReward() {
        _showDailyReward.value = false
        if (engine.claimDailyReward()) {
            evaluateQuestsAndShowToasts()
            saveGame()
        }
    }

    fun simulateOfflineProgress(offlineDurationSec: Double) {
        val result = engine.applyOfflineProgress(offlineDurationSec)
        _isDailyRewardCombined.value = false
        _offlineResult.value = result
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
                totalResidents = com.janetseran.idlecultsimulator.game.GameConfig.calculateMaxResidents(1),
                unconvertedResidents = com.janetseran.idlecultsimulator.game.GameConfig.calculateMaxResidents(1),
                convertedFollowers = 0L,
                bonusFollowers = 0L,
                totalRunConverted = 0L,
                totalAllTimeConverted = 0L,
                unlockedPreachers = 0,
                upgrades = com.janetseran.idlecultsimulator.game.GameConfig.createDefaultUpgrades(),
                compoundItems = com.janetseran.idlecultsimulator.game.GameConfig.createDefaultCompoundItems(),
                quests = com.janetseran.idlecultsimulator.game.GameConfig.createDefaultQuests(),
                achievements = com.janetseran.idlecultsimulator.game.GameConfig.createDefaultAchievements(),
                hasConvertedEntireSettlementInOneGo = false,
                maxWorldlyUpgradeCostPaid = 0.0,
                maxSuperUpgradeCostPaid = 0.0,
                maxRunFollowersAtSummon = 0L,
                totalSacrifices = 0L,
                totalSummons = 0L,
                totalEldritchObtained = 0L,
                totalDailyChestsClaimed = 0L,
                lastDailyRewardClaimedTimestamp = 0L,
                lastSavedTimestamp = now,
                numberFormatModeStr = NumberFormatMode.STANDARD.name,
                isAutoSacrificeActive = false,
                tutorialStep = 1
            )
        )
        _numberFormatMode.value = NumberFormatMode.STANDARD
        _isDailyRewardCombined.value = false
        _offlineResult.value = null
        _showDailyReward.value = true
    }

    fun advanceTutorialFromStep2() {
        engine.advanceTutorialFromStep2()
        saveGame()
    }

    fun advanceTutorialFromStep3() {
        engine.advanceTutorialFromStep3()
        saveGame()
    }

    fun advanceTutorialFromStep4() {
        engine.advanceTutorialFromStep4()
        saveGame()
    }

    fun completeTutorial() {
        engine.completeTutorial()
        saveGame()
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
        val rewards = engine.openChest()
        if (rewards.isNotEmpty()) {
            _carePackageReward.value = rewards
            saveGame()
        }
    }

    fun dismissCarePackageReward() {
        _carePackageReward.value = null
    }

    fun setCommendationsUnlocked(unlocked: Boolean) {
        engine.setCommendationsUnlocked(unlocked)
        saveGame()
    }

    fun setCommendationUnlocked(id: String, unlocked: Boolean) {
        engine.setCommendationUnlocked(id, unlocked)
        saveGame()
    }

    fun applyCommendationsAndPrestige(commendationsMap: Map<String, Boolean>, remainingPoints: Int) {
        engine.applyCommendations(commendationsMap, remainingPoints)
        engine.summonGreatOnePrestige(force = true)
        saveGame()
    }

    fun onOpenEldritchTab() {
        engine.onOpenEldritchTab()
        saveGame()
    }

    fun onDismissCommendationIconHighlight() {
        engine.onDismissCommendationIconHighlight()
        saveGame()
    }

    fun setBrandNameGearUnlocked(unlocked: Boolean) {
        setCommendationUnlocked("c_brand_name_gear", unlocked)
    }

    fun setBoomingBusinessUnlocked(unlocked: Boolean) {
        setCommendationUnlocked("c_booming_business", unlocked)
    }

    fun setHowLoudCanTheyGetUnlocked(unlocked: Boolean) {
        setCommendationUnlocked("c_how_loud_can_they_get", unlocked)
    }

    fun setVipSacrificeUnlocked(unlocked: Boolean) {
        setCommendationUnlocked("c_vip_sacrifice", unlocked)
    }

    fun dismissUpdateNotes() {
        _showUpdateNotes.value = false
    }

    fun checkGoogleAuthOnStartup(context: Context) {
        val lastAccount = googleAuthManager.getLastSignedInAccount()
        if (lastAccount != null) {
            _googleAccountState.value = _googleAccountState.value.copy(
                isConnected = true,
                email = lastAccount.email,
                displayName = lastAccount.displayName,
                iconImageUri = lastAccount.photoUrl,
                isLoading = false,
                errorMessage = null
            )
            _showGoogleStartupPrompt.value = false
            saveManager.saveGoogleAccountState(
                true,
                lastAccount.email,
                lastAccount.displayName,
                lastAccount.photoUrl
            )
        }
    }

    fun onGoogleSignInResult(result: Result<GoogleAccountUser>) {
        _showGoogleStartupPrompt.value = false
        result.fold(
            onSuccess = { user ->
                _googleAccountState.value = GoogleAccountState(
                    isConnected = true,
                    email = user.email,
                    displayName = user.displayName,
                    iconImageUri = user.photoUrl,
                    isLoading = false,
                    errorMessage = null
                )
                saveManager.saveGoogleAccountState(true, user.email, user.displayName, user.photoUrl)
            },
            onFailure = { error ->
                _googleAccountState.value = GoogleAccountState(
                    isConnected = false,
                    isLoading = false,
                    errorMessage = error.localizedMessage ?: "Google Sign-In failed"
                )
                saveManager.saveGoogleAccountState(false, null, null, null)
            }
        )
    }

    fun disconnectGoogleAccount() {
        googleAuthManager.signOut {
            _googleAccountState.value = GoogleAccountState(isConnected = false)
            saveManager.saveGoogleAccountState(false, null, null, null)
            _cloudSaveStatus.value = null
        }
    }

    fun dismissGoogleStartupPrompt() {
        _showGoogleStartupPrompt.value = false
    }

    fun uploadSaveToCloud() {
        viewModelScope.launch {
            _isCloudOperationInProgress.value = true
            _cloudSaveStatus.value = "Uploading save to Google Drive..."
            saveGame()
            val jsonString = saveManager.exportSaveToJson()
            val result = googleDriveSaveManager.uploadSaveToCloud(jsonString)
            result.fold(
                onSuccess = {
                    _cloudSaveStatus.value = "Successfully uploaded to Google Drive!"
                    _isCloudOperationInProgress.value = false
                },
                onFailure = { error ->
                    _cloudSaveStatus.value = "Cloud upload failed: ${error.localizedMessage}"
                    _isCloudOperationInProgress.value = false
                }
            )
        }
    }

    fun restoreSaveFromCloud() {
        viewModelScope.launch {
            _isCloudOperationInProgress.value = true
            _cloudSaveStatus.value = "Downloading save from Google Drive..."
            val result = googleDriveSaveManager.downloadSaveFromCloud()
            result.fold(
                onSuccess = { jsonString ->
                    if (!jsonString.isNullOrEmpty()) {
                        saveManager.importSaveFromJson(jsonString)
                        val loaded = saveManager.loadGame()
                        if (loaded != null) {
                            engine.loadState(loaded)
                            _cloudSaveStatus.value = "Successfully restored save from Google Drive!"
                        } else {
                            _cloudSaveStatus.value = "Restored cloud save file was invalid."
                        }
                    } else {
                        _cloudSaveStatus.value = "No cloud save found in Google Drive."
                    }
                    _isCloudOperationInProgress.value = false
                },
                onFailure = { error ->
                    _cloudSaveStatus.value = "Cloud restore failed: ${error.localizedMessage}"
                    _isCloudOperationInProgress.value = false
                }
            )
        }
    }

    fun clearCloudSaveStatus() {
        _cloudSaveStatus.value = null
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
