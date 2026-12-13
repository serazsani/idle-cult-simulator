package com.example.idlecultsimulator.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.idlecultsimulator.R
import com.example.idlecultsimulator.game.UpgradeCategory
import com.example.idlecultsimulator.ui.components.CarePackageRewardDialog
import com.example.idlecultsimulator.ui.components.CultStatusBar
import com.example.idlecultsimulator.ui.components.CurrencyBar
import com.example.idlecultsimulator.ui.components.DailyRewardDialog
import com.example.idlecultsimulator.ui.components.OfflineProgressDialog
import com.example.idlecultsimulator.ui.components.UpdateNotesDialog
import com.example.idlecultsimulator.ui.screens.CompoundScreen
import com.example.idlecultsimulator.ui.screens.EldritchGiftsScreen
import com.example.idlecultsimulator.ui.screens.SettingsScreen
import com.example.idlecultsimulator.ui.screens.SettlementScreen
import com.example.idlecultsimulator.ui.screens.SupernaturalUpgradesScreen
import com.example.idlecultsimulator.ui.screens.WorldlyUpgradesScreen
import com.example.idlecultsimulator.ui.theme.BlueGear
import com.example.idlecultsimulator.ui.theme.BrightPurpleBorder
import com.example.idlecultsimulator.ui.theme.CompoundBlue
import com.example.idlecultsimulator.ui.theme.DarkBackground
import com.example.idlecultsimulator.ui.theme.EldritchGreen
import com.example.idlecultsimulator.ui.theme.FaithPurple
import android.app.Activity
import androidx.compose.ui.platform.LocalContext
import com.example.idlecultsimulator.ui.components.CarePackageRewardDialog
import com.example.idlecultsimulator.ui.components.GooglePlayGamesDialog
import com.example.idlecultsimulator.ui.theme.MoneyYellow

@Composable
fun MainScreen(
    viewModel: GameViewModel = viewModel()
) {
    val gameState by viewModel.gameState.collectAsState()
    val numberFormatMode by viewModel.numberFormatMode.collectAsState()
    val offlineResult by viewModel.offlineResult.collectAsState()
    val showDailyReward by viewModel.showDailyReward.collectAsState()
    val showUpdateNotes by viewModel.showUpdateNotes.collectAsState()
    val carePackageReward by viewModel.carePackageReward.collectAsState()
    val playGamesAccountState by viewModel.playGamesAccountState.collectAsState()
    val showPlayGamesStartupPrompt by viewModel.showPlayGamesStartupPrompt.collectAsState()

    val context = LocalContext.current
    val activity = context as? Activity

    var selectedTab by remember { mutableIntStateOf(0) }

    carePackageReward?.let { reward ->
        CarePackageRewardDialog(
            item = reward,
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
            onClaim = { viewModel.dismissOfflineDialog() }
        )
    }

    if (showDailyReward) {
        DailyRewardDialog(
            onClaim = { viewModel.claimDailyReward() }
        )
    }

    if (showPlayGamesStartupPrompt && !showDailyReward && offlineResult == null && !showUpdateNotes) {
        GooglePlayGamesDialog(
            onSignIn = {
                activity?.let { viewModel.signInPlayGames(it) }
            },
            onDismiss = {
                viewModel.dismissPlayGamesStartupPrompt()
            }
        )
    }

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
                    onClick = { selectedTab = 0 },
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
                    onClick = { selectedTab = 1 },
                    icon = {
                        Text(
                            text = "$",
                            color = MoneyYellow,
                            fontWeight = FontWeight.Bold,
                            fontSize = 24.sp
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        indicatorColor = BrightPurpleBorder.copy(alpha = 0.4f)
                    )
                )

                // Tab 2: Supernatural (✧ Icon, Bright Purple)
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = {
                        Text(
                            text = "✧",
                            color = FaithPurple,
                            fontWeight = FontWeight.Bold,
                            fontSize = 24.sp
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        indicatorColor = BrightPurpleBorder.copy(alpha = 0.4f)
                    )
                )

                // Tab 3: Compound (Castle Icon, Middle-Blue if unlocked, Greyed out if locked)
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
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
                    onClick = { selectedTab = 4 },
                    icon = {
                        Image(
                            painter = painterResource(id = R.drawable.elder_sign),
                            contentDescription = "Eldritch",
                            modifier = Modifier.size(24.dp),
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
                    onClick = { selectedTab = 5 },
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
                    onSummonGreatOne = { viewModel.summonGreatOnePrestige() }
                )
                5 -> SettingsScreen(
                    currentFormatMode = numberFormatMode,
                    onFormatModeSelected = { viewModel.setNumberFormatMode(it) },
                    playGamesAccountState = playGamesAccountState,
                    onConnectPlayGames = { activity?.let { viewModel.signInPlayGames(it) } },
                    onDisconnectPlayGames = { viewModel.disconnectPlayGames() },
                    onSimulateOffline = { durationSec -> viewModel.simulateOfflineProgress(durationSec) },
                    onClearSave = { viewModel.clearSaveData() }
                )
            }
        }
    }
}
