package com.example.idlecultsimulator.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.idlecultsimulator.R
import com.example.idlecultsimulator.game.GameState
import com.example.idlecultsimulator.game.UpgradeCategory
import com.example.idlecultsimulator.ui.NumberFormatMode
import com.example.idlecultsimulator.ui.NumberFormatter
import com.example.idlecultsimulator.ui.components.MenuBackgroundTile
import com.example.idlecultsimulator.ui.components.UpgradeCard
import com.example.idlecultsimulator.ui.theme.FaithPurple

@Composable
fun SupernaturalUpgradesScreen(
    gameState: GameState,
    numberFormatMode: NumberFormatMode,
    onBuyUpgrade: (String) -> Unit,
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

            // 2. Accumulated Faith Points display
            Text(
                text = "Accumulated Faith: ✧ ${NumberFormatter.format(gameState.faith, numberFormatMode)}",
                color = FaithPurple,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )

            // 3. Supernatural Upgrades sorted by cost (Maxed upgrades at bottom)
            val supernaturalUpgrades = gameState.upgrades
                .filter { it.category == UpgradeCategory.SUPERNATURAL }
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
