package com.janetseran.idlecultsimulator.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.janetseran.idlecultsimulator.R
import com.janetseran.idlecultsimulator.game.GameState
import com.janetseran.idlecultsimulator.game.UpgradeCategory
import com.janetseran.idlecultsimulator.ui.NumberFormatMode
import com.janetseran.idlecultsimulator.ui.NumberFormatter
import com.janetseran.idlecultsimulator.ui.components.BuyAllButton
import com.janetseran.idlecultsimulator.ui.components.MenuBackgroundTile
import com.janetseran.idlecultsimulator.ui.components.UpgradeCard
import com.janetseran.idlecultsimulator.ui.theme.FaithPurple

@Composable
fun SupernaturalUpgradesScreen(
    gameState: GameState,
    numberFormatMode: NumberFormatMode,
    onBuyUpgrade: (String) -> Unit,
    onBuyAllUpgrades: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize()) {
        MenuBackgroundTile()

        Column(modifier = Modifier.fillMaxSize()) {
            // 1. Header Image
            Image(
                painter = painterResource(id = R.drawable.supernatural_header),
                contentDescription = "Supernatural Header",
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(90.dp)
            )

            // 2. Accumulated Faith Points display & Buy All button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Accumulated Faith: ✧ ${NumberFormatter.format(gameState.faith, numberFormatMode)}",
                    color = FaithPurple,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )

                if (gameState.isCompoundUnlocked) {
                    Spacer(modifier = Modifier.width(8.dp))
                    BuyAllButton(
                        drawableResId = R.drawable.super_buyall,
                        textColor = FaithPurple,
                        onClick = onBuyAllUpgrades
                    )
                }
            }

            // 3. Supernatural Upgrades sorted by cost (Maxed upgrades at bottom)
            val supernaturalUpgrades = gameState.upgrades
                .filter { it.category == UpgradeCategory.SUPERNATURAL && gameState.isUpgradeVisible(it) }
                .sortedWith(compareBy({ it.isMaxed }, { gameState.getUpgradeCost(it) }))

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp)
            ) {
                items(supernaturalUpgrades) { upgrade ->
                    UpgradeCard(
                        upgrade = upgrade,
                        upgradeCost = gameState.getUpgradeCost(upgrade),
                        currentCurrencyAmount = gameState.faith,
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
}
