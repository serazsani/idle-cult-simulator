package com.janetseran.idlecultsimulator.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.janetseran.idlecultsimulator.R
import com.janetseran.idlecultsimulator.game.GameState
import com.janetseran.idlecultsimulator.game.UpgradeCategory
import com.janetseran.idlecultsimulator.ui.NumberFormatMode
import com.janetseran.idlecultsimulator.ui.NumberFormatter
import com.janetseran.idlecultsimulator.ui.components.CthulhuPrestigeDialog
import com.janetseran.idlecultsimulator.ui.components.MenuBackgroundTile
import com.janetseran.idlecultsimulator.ui.components.UpgradeCard
import com.janetseran.idlecultsimulator.ui.theme.BrightCommendationGreen
import com.janetseran.idlecultsimulator.ui.theme.EldritchGreen

@Composable
fun EldritchGiftsScreen(
    gameState: GameState,
    numberFormatMode: NumberFormatMode,
    onBuyUpgrade: (String) -> Unit,
    onSummonGreatOne: () -> Unit,
    onApplyCommendationsAndPrestige: (newCommendations: Map<String, Boolean>, newPoints: Int) -> Unit = { _, _ -> },
    onDismissCommendationIconHighlight: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showPrestigeDialog by remember { mutableStateOf(false) }
    var isCommendationsOpen by remember { mutableStateOf(false) }
    var currentDraftPoints by remember(gameState.commendationPoints) { mutableIntStateOf(gameState.commendationPoints) }

    Box(modifier = modifier.fillMaxSize()) {
        MenuBackgroundTile()

        Column(modifier = Modifier.fillMaxSize()) {
            // 1. Header Image
            Image(
                painter = painterResource(id = R.drawable.eldritch_header),
                contentDescription = "Eldritch Header",
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(90.dp)
            )

            // 2. Current Eldritch Points & Commendation Points
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "Eldritch Points: ",
                    color = EldritchGreen,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
                Image(
                    painter = painterResource(id = R.drawable.elder_sign),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    colorFilter = ColorFilter.tint(EldritchGreen)
                )
                Text(
                    text = " ${NumberFormatter.format(gameState.eldritchPoints.toDouble(), numberFormatMode)}",
                    color = EldritchGreen,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )

                if (gameState.isCommendationsUnlocked) {
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = "Commendation: ",
                        color = BrightCommendationGreen,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    Text(
                        text = "${if (isCommendationsOpen) currentDraftPoints else gameState.commendationPoints}",
                        color = BrightCommendationGreen,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }
            }

            // 3. Either Commendation Skill Tree OR Normal Eldritch Upgrade List
            if (isCommendationsOpen) {
                CommendationTreeView(
                    initialCommendations = gameState.commendations,
                    initialPoints = gameState.commendationPoints,
                    onBack = { isCommendationsOpen = false },
                    onApplyAndSummon = { newCommendations, newPoints ->
                        onApplyCommendationsAndPrestige(newCommendations, newPoints)
                        isCommendationsOpen = false
                    },
                    onDraftPointsChanged = { updatedPoints ->
                        currentDraftPoints = updatedPoints
                    }
                )
            } else {
                val eldritchUpgrades = gameState.upgrades
                    .filter { it.category == UpgradeCategory.ELDRITCH && gameState.isUpgradeVisible(it) }
                    .sortedWith(compareBy({ it.isMaxed }, { gameState.getUpgradeCost(it) }))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp)
                ) {
                    // Pinned Summon Button at top of list (Row with Commendations icon button if unlocked)
                    item {
                        val canSummon = gameState.canPrestige
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(84.dp)
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(if (gameState.isCommendationsUnlocked) 0.8f else 1.0f)
                                    .fillMaxHeight()
                                    .clickable(enabled = canSummon) { showPrestigeDialog = true },
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.summon_button),
                                    contentDescription = "Summon the Great One",
                                    contentScale = ContentScale.FillBounds,
                                    modifier = Modifier
                                        .matchParentSize()
                                        .alpha(if (canSummon) 1.0f else 0.55f)
                                )

                                if (!canSummon) {
                                    Box(
                                        modifier = Modifier
                                            .matchParentSize()
                                            .background(Color.Black.copy(alpha = 0.35f))
                                    )
                                }

                                Text(
                                    text = "Summon the Great One",
                                    color = EldritchGreen,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 17.sp
                                )
                            }

                            if (gameState.isCommendationsUnlocked) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .weight(0.2f)
                                        .fillMaxHeight()
                                        .then(
                                            if (gameState.isCommendationIconHighlightActive) {
                                                Modifier
                                                    .border(2.5.dp, Color(0xFFFFD700), RoundedCornerShape(8.dp))
                                                    .padding(2.dp)
                                            } else Modifier
                                        )
                                        .clickable {
                                            if (gameState.isCommendationIconHighlightActive) {
                                                onDismissCommendationIconHighlight()
                                            }
                                            isCommendationsOpen = !isCommendationsOpen
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.commendations_icon),
                                        contentDescription = "Commendations",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        }
                    }

                    // Eldritch Upgrades in cost ascending order
                    items(eldritchUpgrades) { upgrade ->
                        UpgradeCard(
                            upgrade = upgrade,
                            upgradeCost = gameState.getUpgradeCost(upgrade),
                            currentCurrencyAmount = gameState.eldritchPoints.toDouble(),
                            numberFormatMode = numberFormatMode,
                            onBuy = onBuyUpgrade,
                            modifier = Modifier.padding(vertical = 6.dp)
                        )
                    }

                    item {
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }
        }

        // Cthulhu Prestige Dialog
        if (showPrestigeDialog) {
            CthulhuPrestigeDialog(
                pointsGained = gameState.pendingEldritchPointsOnPrestige,
                numberFormatMode = numberFormatMode,
                onConfirmPrestige = { onSummonGreatOne() },
                onDismiss = { showPrestigeDialog = false }
            )
        }
    }
}
