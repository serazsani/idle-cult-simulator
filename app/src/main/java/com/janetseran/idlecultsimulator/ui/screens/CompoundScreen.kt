package com.janetseran.idlecultsimulator.ui.screens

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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.janetseran.idlecultsimulator.R
import com.janetseran.idlecultsimulator.game.GameState
import com.janetseran.idlecultsimulator.ui.NumberFormatMode
import com.janetseran.idlecultsimulator.ui.components.CompoundItemCard
import com.janetseran.idlecultsimulator.ui.components.MenuBackgroundTile

@Composable
fun CompoundScreen(
    gameState: GameState,
    numberFormatMode: NumberFormatMode,
    onOpenChest: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize()) {
        MenuBackgroundTile()

        Column(modifier = Modifier.fillMaxSize()) {
            // Header Image
            Image(
                painter = painterResource(id = R.drawable.compound_header),
                contentDescription = "Compound Header",
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(90.dp)
            )

            // Scrollable list of items
            val chestItem = gameState.compoundItems.find { it.id == "chest" }
            val otherUnlockedItems = gameState.compoundItems
                .filter { it.id != "chest" && it.count > 0 }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp)
            ) {
                // 1. Pinned Top Item: Chest (Care Package)
                if (chestItem != null) {
                    item {
                        CompoundItemCard(
                            item = chestItem,
                            onClick = if (chestItem.count > 0) onOpenChest else null,
                            modifier = Modifier.padding(vertical = 6.dp)
                        )
                    }
                }

                // 2. Unlocked Items (count > 0)
                items(otherUnlockedItems) { item ->
                    CompoundItemCard(
                        item = item,
                        onClick = null,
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
