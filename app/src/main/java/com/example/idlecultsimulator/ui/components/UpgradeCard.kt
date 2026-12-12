package com.example.idlecultsimulator.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.idlecultsimulator.R
import com.example.idlecultsimulator.game.Upgrade
import com.example.idlecultsimulator.game.UpgradeCategory
import com.example.idlecultsimulator.ui.NumberFormatMode
import com.example.idlecultsimulator.ui.NumberFormatter
import com.example.idlecultsimulator.ui.theme.BrightPurpleBorder
import com.example.idlecultsimulator.ui.theme.EldritchGreen
import com.example.idlecultsimulator.ui.theme.FaithPurple
import com.example.idlecultsimulator.ui.theme.MoneyYellow

@Composable
fun UpgradeCard(
    upgrade: Upgrade,
    currentCurrencyAmount: Double,
    numberFormatMode: NumberFormatMode,
    onBuy: (String) -> Unit,
    modifier: Modifier = Modifier,
    upgradeCost: Double = upgrade.currentCost
) {
    val effectiveCost = if (upgrade.category == UpgradeCategory.ELDRITCH) {
        upgradeCost.toLong().toDouble()
    } else {
        upgradeCost
    }

    val canAfford = !upgrade.isMaxed && currentCurrencyAmount >= effectiveCost

    val bgDrawable = when (upgrade.category) {
        UpgradeCategory.WORLDLY -> R.drawable.worldly_upgrade
        UpgradeCategory.SUPERNATURAL -> R.drawable.supernatural_upgrade
        UpgradeCategory.ELDRITCH -> R.drawable.eldritch_upgrade
    }

    val currencySymbol = when (upgrade.category) {
        UpgradeCategory.WORLDLY -> "$"
        UpgradeCategory.SUPERNATURAL -> "✧"
        UpgradeCategory.ELDRITCH -> "✦"
    }

    val currencyColor = when (upgrade.category) {
        UpgradeCategory.WORLDLY -> MoneyYellow
        UpgradeCategory.SUPERNATURAL -> FaithPurple
        UpgradeCategory.ELDRITCH -> EldritchGreen
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(84.dp)
            .border(1.5.dp, if (canAfford) BrightPurpleBorder else Color.Gray.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
            .clickable(enabled = canAfford) { onBuy(upgrade.id) }
    ) {
        // 1. Background image
        Image(
            painter = painterResource(id = bgDrawable),
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            modifier = Modifier
                .matchParentSize()
                .alpha(if (canAfford) 1.0f else 0.55f)
        )

        // Dark overlay if unaffordable
        if (!canAfford) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Color.Black.copy(alpha = 0.35f))
            )
        }

        // 2. Content Row: Name/Description (Left weight) + Centered Cost (Right dedicated box)
        Row(
            modifier = Modifier
                .matchParentSize()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left area: Name & Description (constrained so it never overflows into cost area)
            Column(
                modifier = Modifier.weight(1.0f)
            ) {
                Text(
                    text = "${upgrade.name} (Lvl ${upgrade.currentLevel})",
                    color = currencyColor,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = upgrade.description,
                    color = Color.LightGray,
                    fontSize = 11.sp,
                    lineHeight = 13.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(6.dp))

            // Right area: Perfectly centered Cost section
            Box(
                modifier = Modifier
                    .width(100.dp)
                    .fillMaxHeight(),
                contentAlignment = Alignment.Center
            ) {
                if (upgrade.isMaxed) {
                    Text(
                        text = "MAX",
                        color = MoneyYellow,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (upgrade.category == UpgradeCategory.ELDRITCH) {
                            Image(
                                painter = painterResource(id = R.drawable.elder_sign),
                                contentDescription = null,
                                modifier = Modifier.size(15.dp),
                                colorFilter = ColorFilter.tint(if (canAfford) currencyColor else Color.Gray)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                        } else {
                            Text(
                                text = "$currencySymbol ",
                                color = if (canAfford) currencyColor else Color.Gray,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                        Text(
                            text = NumberFormatter.format(effectiveCost, numberFormatMode),
                            color = if (canAfford) currencyColor else Color.Gray,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
