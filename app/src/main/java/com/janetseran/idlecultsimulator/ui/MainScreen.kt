package com.janetseran.idlecultsimulator.ui

import android.app.Activity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Castle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.janetseran.idlecultsimulator.R
import com.janetseran.idlecultsimulator.game.UpgradeCategory
import com.janetseran.idlecultsimulator.ui.components.CarePackageRewardDialog
import com.janetseran.idlecultsimulator.ui.components.CultStatusBar
import com.janetseran.idlecultsimulator.ui.components.CurrencyBar
import com.janetseran.idlecultsimulator.ui.components.DailyRewardDialog
import com.janetseran.idlecultsimulator.ui.components.GooglePlayGamesDialog
import com.janetseran.idlecultsimulator.ui.components.OfflineProgressDialog
import com.janetseran.idlecultsimulator.ui.components.UpdateNotesDialog
import com.janetseran.idlecultsimulator.ui.screens.CompoundScreen
import com.janetseran.idlecultsimulator.ui.screens.EldritchGiftsScreen
import com.janetseran.idlecultsimulator.ui.screens.SettingsScreen
import com.janetseran.idlecultsimulator.ui.screens.SettlementScreen
import com.janetseran.idlecultsimulator.ui.screens.SupernaturalUpgradesScreen
import com.janetseran.idlecultsimulator.ui.screens.WorldlyUpgradesScreen
import com.janetseran.idlecultsimulator.ui.theme.BlueGear
import com.janetseran.idlecultsimulator.ui.theme.BrightPurpleBorder
import com.janetseran.idlecultsimulator.ui.theme.CompoundBlue
import com.janetseran.idlecultsimulator.ui.theme.DarkBackground
import com.janetseran.idlecultsimulator.ui.theme.EldritchGreen
import com.janetseran.idlecultsimulator.ui.theme.FaithPurple
import com.janetseran.idlecultsimulator.ui.theme.MoneyYellow

@Composable
fun MainScreen(
    viewModel: GameViewModel = viewModel(),
    onLaunchGoogleSignIn: () -> Unit = {}
) {
    val gameState by viewModel.gameState.collectAsState()
    val numberFormatMode by viewModel.numberFormatMode.collectAsState()
    val offlineResult by viewModel.offlineResult.collectAsState()
    val showDailyReward by viewModel.showDailyReward.collectAsState()
    val isDailyRewardCombined by viewModel.isDailyRewardCombined.collectAsState()
    val showUpdateNotes by viewModel.showUpdateNotes.collectAsState()
    val carePackageReward by viewModel.carePackageReward.collectAsState()
    val googleAccountState by viewModel.googleAccountState.collectAsState()
    val showGoogleStartupPrompt by viewModel.showGoogleStartupPrompt.collectAsState()
    val cloudSaveStatus by viewModel.cloudSaveStatus.collectAsState()
    val isCloudOperationInProgress by viewModel.isCloudOperationInProgress.collectAsState()

    val context = LocalContext.current
    val activity = context as? Activity

    var selectedTab by remember { mutableIntStateOf(0) }

    // Step 3 auto-switch tab to settlement if not active tab
    LaunchedEffect(gameState.isStep3Active) {
        if (gameState.isStep3Active && selectedTab != 0) {
            selectedTab = 0
        }
    }

    carePackageReward?.let { reward ->
        CarePackageRewardDialog(
            items = reward,
            onClaim = { viewModel.dismissCarePackageReward() }
        )
    }

    if (showUpdateNotes) {
        UpdateNotesDialog(
            versionName = viewModel.versionName,
            versionNotes = viewModel.updateNotes,
            onDismiss = { viewModel.dismissUpdateNotes() }
        )
    }

    // Offline progress dialog when returning to app or testing offline progress
    offlineResult?.let { result ->
        OfflineProgressDialog(
            offlineResult = result,
            numberFormatMode = numberFormatMode,
            hasDailyReward = isDailyRewardCombined,
            onClaim = { viewModel.dismissOfflineDialog() }
        )
    }

    if (showDailyReward && offlineResult == null) {
        DailyRewardDialog(
            onClaim = { viewModel.claimDailyReward() }
        )
    }

    if (showGoogleStartupPrompt && !showDailyReward && offlineResult == null && !showUpdateNotes) {
        GooglePlayGamesDialog(
            onSignIn = onLaunchGoogleSignIn,
            onDismiss = {
                viewModel.dismissGoogleStartupPrompt()
            }
        )
    }

    val isStartupDialogActive = showDailyReward || offlineResult != null || showUpdateNotes || showGoogleStartupPrompt

    val onSelectNavTab: (Int) -> Unit = { tabIndex ->
        if (!gameState.isTutorialPaused && !gameState.isStep3Active) {
            selectedTab = tabIndex
            if (gameState.isStep5HighlightActive && tabIndex == 4) {
                viewModel.completeTutorial()
            }
            if (gameState.isCommendationTabHighlightActive && tabIndex == 4) {
                viewModel.onOpenEldritchTab()
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            topBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(DarkBackground)
                        .statusBarsPadding()
                ) {
                    CultStatusBar(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                    CurrencyBar(
                        money = gameState.money,
                        faith = gameState.faith,
                        eldritchPoints = gameState.eldritchPoints,
                        numberFormatMode = numberFormatMode,
                        isHighlighted = (gameState.tutorialStep == 3 && gameState.isStep3Active),
                        modifier = Modifier
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                }
            },
            bottomBar = {
                NavigationBar(
                    containerColor = DarkBackground,
                    windowInsets = WindowInsets.navigationBars,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, BrightPurpleBorder)
                ) {
                    // Tab 0: Settlement (House Icon, White)
                    NavigationBarItem(
                        selected = selectedTab == 0,
                        onClick = { onSelectNavTab(0) },
                        icon = {
                            Icon(
                                imageVector = Icons.Default.Home,
                                contentDescription = "Settlement",
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            indicatorColor = BrightPurpleBorder.copy(alpha = 0.4f)
                        )
                    )

                    // Tab 1: Worldly ($ Icon, Yellow)
                    NavigationBarItem(
                        selected = selectedTab == 1,
                        onClick = { onSelectNavTab(1) },
                        icon = {
                            Text(
                                text = "$",
                                color = MoneyYellow,
                                fontWeight = FontWeight.Bold,
                                fontSize = 24.sp,
                                modifier = if (gameState.tutorialStep == 4) {
                                    Modifier
                                        .border(2.5.dp, Color(0xFFFFD700), RoundedCornerShape(6.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                } else Modifier
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            indicatorColor = BrightPurpleBorder.copy(alpha = 0.4f)
                        )
                    )

                    // Tab 2: Supernatural (✧ Icon, Bright Purple)
                    NavigationBarItem(
                        selected = selectedTab == 2,
                        onClick = { onSelectNavTab(2) },
                        icon = {
                            Text(
                                text = "✧",
                                color = FaithPurple,
                                fontWeight = FontWeight.Bold,
                                fontSize = 24.sp,
                                modifier = if (gameState.tutorialStep == 4) {
                                    Modifier
                                        .border(2.5.dp, Color(0xFFFFD700), RoundedCornerShape(6.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                } else Modifier
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            indicatorColor = BrightPurpleBorder.copy(alpha = 0.4f)
                        )
                    )

                    // Tab 3: Compound (Castle Icon, Middle-Blue if unlocked, Greyed out if locked)
                    NavigationBarItem(
                        selected = selectedTab == 3,
                        onClick = { onSelectNavTab(3) },
                        enabled = gameState.isCompoundUnlocked,
                        icon = {
                            Icon(
                                imageVector = Icons.Default.Castle,
                                contentDescription = "Compound",
                                tint = if (gameState.isCompoundUnlocked) CompoundBlue else Color.Gray,
                                modifier = Modifier.size(24.dp)
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            indicatorColor = BrightPurpleBorder.copy(alpha = 0.4f)
                        )
                    )

                    // Tab 4: Eldritch Gifts (Elder Sign Icon, Green 008800)
                    NavigationBarItem(
                        selected = selectedTab == 4,
                        onClick = { onSelectNavTab(4) },
                        icon = {
                            Image(
                                painter = painterResource(id = R.drawable.elder_sign),
                                contentDescription = "Eldritch",
                                modifier = Modifier
                                    .size(24.dp)
                                    .then(
                                        if (gameState.isStep5HighlightActive || gameState.isCommendationTabHighlightActive) {
                                            Modifier
                                                .border(2.5.dp, Color(0xFFFFD700), RoundedCornerShape(6.dp))
                                                .padding(2.dp)
                                        } else Modifier
                                    ),
                                colorFilter = ColorFilter.tint(EldritchGreen)
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            indicatorColor = BrightPurpleBorder.copy(alpha = 0.4f)
                        )
                    )

                    // Tab 5: Settings (Gear Icon, Blue)
                    NavigationBarItem(
                        selected = selectedTab == 5,
                        onClick = { onSelectNavTab(5) },
                        icon = {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Settings",
                                tint = BlueGear,
                                modifier = Modifier.size(24.dp)
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            indicatorColor = BrightPurpleBorder.copy(alpha = 0.4f)
                        )
                    )
                }
            },
            containerColor = DarkBackground
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(DarkBackground)
            ) {
                when (selectedTab) {
                    0 -> SettlementScreen(
                        gameState = gameState,
                        numberFormatMode = numberFormatMode,
                        onTapLane = { laneIndex -> viewModel.tapLane(laneIndex) },
                        onSacrifice = { viewModel.sacrificeSettlement() },
                        onToggleAutoSacrifice = { enabled -> viewModel.setAutoSacrificeActive(enabled) }
                    )
                    1 -> WorldlyUpgradesScreen(
                        gameState = gameState,
                        numberFormatMode = numberFormatMode,
                        onBuyUpgrade = { viewModel.buyUpgrade(it) },
                        onBuyAllUpgrades = { viewModel.buyAllUpgrades(UpgradeCategory.WORLDLY) },
                        onUnlockPreacher = { viewModel.unlockNextPreacher() }
                    )
                    2 -> SupernaturalUpgradesScreen(
                        gameState = gameState,
                        numberFormatMode = numberFormatMode,
                        onBuyUpgrade = { viewModel.buyUpgrade(it) },
                        onBuyAllUpgrades = { viewModel.buyAllUpgrades(UpgradeCategory.SUPERNATURAL) }
                    )
                    3 -> CompoundScreen(
                        gameState = gameState,
                        numberFormatMode = numberFormatMode,
                        onOpenChest = { viewModel.openChest() }
                    )
                    4 -> EldritchGiftsScreen(
                        gameState = gameState,
                        numberFormatMode = numberFormatMode,
                        onBuyUpgrade = { viewModel.buyUpgrade(it) },
                        onSummonGreatOne = { viewModel.summonGreatOnePrestige() },
                        onApplyCommendationsAndPrestige = { newCommendations, newPoints ->
                            viewModel.applyCommendationsAndPrestige(newCommendations, newPoints)
                        },
                        onDismissCommendationIconHighlight = {
                            viewModel.onDismissCommendationIconHighlight()
                        }
                    )
                    5 -> SettingsScreen(
                        currentFormatMode = numberFormatMode,
                        maxOfflineHours = gameState.maxOfflineHours,
                        onFormatModeSelected = { viewModel.setNumberFormatMode(it) },
                        googleAccountState = googleAccountState,
                        cloudSaveStatus = cloudSaveStatus,
                        isCloudOperationInProgress = isCloudOperationInProgress,
                        onConnectGoogle = onLaunchGoogleSignIn,
                        onDisconnectGoogle = { viewModel.disconnectGoogleAccount() },
                        onUploadSaveToCloud = { viewModel.uploadSaveToCloud() },
                        onRestoreSaveFromCloud = { viewModel.restoreSaveFromCloud() },
                        onSimulateOffline = { durationSec -> viewModel.simulateOfflineProgress(durationSec) },
                        onClearSave = { viewModel.clearSaveData() }
                    )
                }
            }
        }

        // Step 5 & Commendations Floating Tooltip Overlay above Tab 4 (Eldritch Gifts)
        val showTab4Tooltip = gameState.isStep5HighlightActive || gameState.isCommendationTabHighlightActive
        if (showTab4Tooltip) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 60.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
                val totalWidth = maxWidth
                // Tab 4 center is at ~75% of screen width (5th item out of 6 equal-width tabs)
                val tab4CenterX = totalWidth * 0.75f

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .background(DarkBackground.copy(alpha = 0.95f), RoundedCornerShape(8.dp))
                            .border(2.dp, Color(0xFFFFD700), RoundedCornerShape(8.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = if (gameState.isCommendationTabHighlightActive) "Commendations Unlocked!" else "You have enough followers to Summon!",
                            color = MoneyYellow,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.TopStart
                    ) {
                        Text(
                            text = "▼",
                            color = Color(0xFFFFD700),
                            fontSize = 14.sp,
                            modifier = Modifier.offset(x = tab4CenterX - 6.dp)
                        )
                    }
                }
            }
        }

        // Full-screen Tap Interceptor Overlays for Tutorial Steps 2, 3, 4
        if (!isStartupDialogActive) {
            if (gameState.tutorialStep == 2) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures {
                                viewModel.advanceTutorialFromStep2()
                            }
                        }
                )
            } else if (gameState.tutorialStep == 3 && gameState.isStep3Active) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures {
                                viewModel.advanceTutorialFromStep3()
                            }
                        }
                )
            } else if (gameState.tutorialStep == 4) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures {
                                viewModel.advanceTutorialFromStep4()
                            }
                        }
                )
            }
        }
    }
}
