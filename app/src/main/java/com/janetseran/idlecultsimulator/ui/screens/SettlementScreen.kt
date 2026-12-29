package com.janetseran.idlecultsimulator.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.janetseran.idlecultsimulator.game.Achievement
import com.janetseran.idlecultsimulator.game.GameState
import com.janetseran.idlecultsimulator.game.Quest
import com.janetseran.idlecultsimulator.graphics.TownCanvasView
import com.janetseran.idlecultsimulator.ui.NumberFormatMode
import com.janetseran.idlecultsimulator.ui.NumberFormatter
import com.janetseran.idlecultsimulator.ui.components.InfoPanelDialog
import com.janetseran.idlecultsimulator.ui.components.MenuBackgroundTile
import com.janetseran.idlecultsimulator.ui.theme.BrightCommendationGreen
import com.janetseran.idlecultsimulator.ui.theme.BrightPurpleBorder
import com.janetseran.idlecultsimulator.ui.theme.CompoundBlue
import com.janetseran.idlecultsimulator.ui.theme.DarkBackground
import com.janetseran.idlecultsimulator.ui.theme.DarkCardBackground
import com.janetseran.idlecultsimulator.ui.theme.MoneyYellow
import com.janetseran.idlecultsimulator.ui.theme.FaithPurple
import com.janetseran.idlecultsimulator.ui.theme.EldritchGreen
import java.util.Locale

@Composable
fun SettlementScreen(
    gameState: GameState,
    numberFormatMode: NumberFormatMode,
    onTapLane: (Int) -> Unit,
    onSacrifice: () -> Unit,
    onToggleAutoSacrifice: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var showInfoDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val preacherIconBitmap = remember(context) {
        try {
            context.assets.open("preacher_icon.png").use { stream ->
                BitmapFactory.decodeStream(stream)?.asImageBitmap()
            }
        } catch (e: Exception) {
            null
        }
    }
    val followerIconBitmap = remember(context) {
        try {
            context.assets.open("follower_icon.png").use { stream ->
                BitmapFactory.decodeStream(stream)?.asImageBitmap()
            }
        } catch (e: Exception) {
            null
        }
    }

    Box(
        modifier = modifier.fillMaxSize()
    ) {
        MenuBackgroundTile()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Status Info Header Bar inside Settlement view
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .background(DarkBackground.copy(alpha = 0.85f))
                    .border(1.dp, BrightPurpleBorder, RoundedCornerShape(6.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${gameState.stage.displayName} ${if (gameState.settlementLevel % 5 == 0) 5 else gameState.settlementLevel % 5}",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )

                // Preachers (Preacher Icon + X or X+Y)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (preacherIconBitmap != null) {
                        Image(
                            bitmap = preacherIconBitmap,
                            contentDescription = "Preachers",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                    }
                    val x = gameState.activePreachersCount
                    val y = gameState.superPreachersCount
                    val preacherText = if (y > 0) "$x+$y" else "$x"
                    Text(
                        text = preacherText,
                        color = FaithPurple,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }

                // Followers (Follower Icon + count)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (followerIconBitmap != null) {
                        Image(
                            bitmap = followerIconBitmap,
                            contentDescription = "Followers",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                    }
                    val followersText = if (gameState.bonusFollowersCount > 0L) {
                        "${NumberFormatter.format(gameState.convertedFollowersCount.toDouble(), numberFormatMode)} (+${NumberFormatter.format(gameState.bonusFollowersCount.toDouble(), numberFormatMode)}) / ${NumberFormatter.format(gameState.totalResidentsInSettlement.toDouble(), numberFormatMode)}"
                    } else {
                        "${NumberFormatter.format(gameState.convertedFollowersCount.toDouble(), numberFormatMode)} / ${NumberFormatter.format(gameState.totalResidentsInSettlement.toDouble(), numberFormatMode)}"
                    }
                    Text(
                        text = followersText,
                        color = MoneyYellow,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            }

            // Town Canvas Viewport (or Faded-to-Black Max Level Cap Screen)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                if (gameState.isLevelCapSacrificed) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(300.dp)
                            .background(Color.Black, RoundedCornerShape(8.dp))
                            .border(1.dp, BrightPurpleBorder, RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "That's all, folks!\nOr is it...?",
                            color = BrightCommendationGreen,
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            lineHeight = 30.sp
                        )
                    }
                } else {
                    TownCanvasView(
                        gameState = gameState,
                        onTapLane = onTapLane,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (gameState.isAutoSacrificeUnlocked) {
                        val isBelowFurthest = gameState.isBelowFurthestLevel
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(8.dp)
                                .background(
                                    color = DarkBackground.copy(alpha = 0.85f),
                                    shape = RoundedCornerShape(6.dp)
                                )
                                .border(1.dp, BrightPurpleBorder.copy(alpha = 0.8f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Checkbox(
                                checked = gameState.isAutoSacrificeActive,
                                onCheckedChange = onToggleAutoSacrifice,
                                enabled = isBelowFurthest,
                                colors = CheckboxDefaults.colors(
                                    checkedColor = FaithPurple,
                                    uncheckedColor = Color.LightGray,
                                    checkmarkColor = Color.White,
                                    disabledCheckedColor = FaithPurple.copy(alpha = 0.5f),
                                    disabledUncheckedColor = Color.Gray.copy(alpha = 0.5f)
                                ),
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Auto",
                                color = if (isBelowFurthest) Color.White else Color.Gray,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    }

                    // (i) Info Icon in top right corner of town viewer
                    IconButton(
                        onClick = { showInfoDialog = true },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .background(
                                color = DarkBackground.copy(alpha = 0.85f),
                                shape = RoundedCornerShape(6.dp)
                            )
                            .border(1.dp, BrightPurpleBorder.copy(alpha = 0.8f), RoundedCornerShape(6.dp))
                            .size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = "Game Info",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Sacrifice Settlement Button (if available and not at level cap after sacrifice)
            if (gameState.canSacrifice && !gameState.isLevelCapSacrificed) {
                Button(
                    onClick = onSacrifice,
                    colors = ButtonDefaults.buttonColors(containerColor = FaithPurple),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .border(2.dp, BrightPurpleBorder, RoundedCornerShape(8.dp))
                ) {
                    Text(
                        text = "SACRIFICE SETTLEMENT",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }
            }

            // Two-Tab Panel: Statistics & Quests
            SettlementPanelCard(
                gameState = gameState,
                numberFormatMode = numberFormatMode,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )

            Spacer(modifier = Modifier.height(12.dp))
        }

        if (showInfoDialog) {
            InfoPanelDialog(
                onDismiss = { showInfoDialog = false }
            )
        }
    }
}

@Composable
private fun SettlementPanelCard(
    gameState: GameState,
    numberFormatMode: NumberFormatMode,
    modifier: Modifier = Modifier
) {
    var selectedPanelTab by remember { mutableIntStateOf(0) }

    Column(
        modifier = modifier
            .background(DarkBackground.copy(alpha = 0.85f), RoundedCornerShape(10.dp))
            .border(1.5.dp, BrightPurpleBorder, RoundedCornerShape(10.dp))
            .padding(12.dp)
    ) {
        // Tab Header Buttons
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Tab 0: Statistics Button
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(36.dp)
                    .background(
                        if (selectedPanelTab == 0) BrightPurpleBorder else DarkCardBackground,
                        RoundedCornerShape(6.dp)
                    )
                    .border(
                        1.dp,
                        if (selectedPanelTab == 0) Color.White else BrightPurpleBorder.copy(alpha = 0.4f),
                        RoundedCornerShape(6.dp)
                    )
                    .clickable { selectedPanelTab = 0 },
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.BarChart,
                        contentDescription = "Statistics",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "STATISTICS",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            }

            // Tab 1: Quests Button
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(36.dp)
                    .background(
                        if (selectedPanelTab == 1) BrightPurpleBorder else DarkCardBackground,
                        RoundedCornerShape(6.dp)
                    )
                    .border(
                        1.dp,
                        if (selectedPanelTab == 1) Color.White else BrightPurpleBorder.copy(alpha = 0.4f),
                        RoundedCornerShape(6.dp)
                    )
                    .clickable { selectedPanelTab = 1 },
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "!",
                        color = MoneyYellow,
                        fontWeight = FontWeight.Black,
                        fontSize = 17.sp
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Q & A",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            }
        }

        // Tab Content
        if (selectedPanelTab == 0) {
            SettlementStatisticsContent(
                gameState = gameState,
                numberFormatMode = numberFormatMode
            )
        } else {
            QuestsTabContent(
                gameState = gameState,
                numberFormatMode = numberFormatMode
            )
        }
    }
}

@Composable
private fun SettlementStatisticsContent(
    gameState: GameState,
    numberFormatMode: NumberFormatMode
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatItem(
                label = "Conversion Rate",
                value = "${NumberFormatter.format(kotlin.math.floor(gameState.worshipPerTap), numberFormatMode)} worship",
                valueColor = FaithPurple,
                modifier = Modifier.weight(1f)
            )
            val totalQueueFormatted = NumberFormatter.format((gameState.laneCapacity * 6).toDouble(), numberFormatMode)
            val laneCapFormatted = NumberFormatter.format(gameState.laneCapacity.toDouble(), numberFormatMode)
            StatItem(
                label = "Total Lane Queue",
                value = "$totalQueueFormatted ($laneCapFormatted/lane)",
                valueColor = Color.White,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val targetCountFormatted = NumberFormatter.format(gameState.multiTargetCount.toDouble(), numberFormatMode)
            StatItem(
                label = "Conversion Target Count",
                value = "$targetCountFormatted resident(s)/lane",
                valueColor = Color.White,
                modifier = Modifier.weight(1f)
            )
            StatItem(
                label = "Followers This Prestige",
                value = NumberFormatter.format(gameState.totalRunConvertedResidents.toDouble(), numberFormatMode),
                valueColor = MoneyYellow,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatItem(
                label = "Follower Interval",
                value = String.format(Locale.US, "%.2fs", gameState.followerTickIntervalSec),
                valueColor = Color.White,
                modifier = Modifier.weight(1f)
            )
            StatItem(
                label = "Preacher Interval",
                value = String.format(Locale.US, "%.2fs", gameState.preacherTickIntervalSec),
                valueColor = Color.White,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val followerMoneyFormatted = formatMultiplier(gameState.finalMoneyMultiplier * 100.0, numberFormatMode)
            val followerFaithFormatted = formatMultiplier(gameState.finalFaithMultiplier * 100.0, numberFormatMode)
            val followerIncomeAnnotated = buildAnnotatedString {
                withStyle(SpanStyle(color = MoneyYellow)) {
                    append(followerMoneyFormatted)
                }
                withStyle(SpanStyle(color = Color.White)) {
                    append(" | ")
                }
                withStyle(SpanStyle(color = FaithPurple)) {
                    append(followerFaithFormatted)
                }
            }
            StatItem(
                label = "Follower Income Multi",
                annotatedValue = followerIncomeAnnotated,
                modifier = Modifier.weight(1f)
            )

            val sacMoneyFormatted = formatMultiplier(gameState.finalSacrificeMoneyMultiplier * 100.0, numberFormatMode)
            val sacFaithFormatted = formatMultiplier(gameState.finalSacrificeFaithMultiplier * 100.0, numberFormatMode)
            val sacrificeIncomeAnnotated = buildAnnotatedString {
                withStyle(SpanStyle(color = MoneyYellow)) {
                    append(sacMoneyFormatted)
                }
                withStyle(SpanStyle(color = Color.White)) {
                    append(" | ")
                }
                withStyle(SpanStyle(color = FaithPurple)) {
                    append(sacFaithFormatted)
                }
            }
            StatItem(
                label = "Sacrifice Income Multi",
                annotatedValue = sacrificeIncomeAnnotated,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val totalEldritchPoints = gameState.totalEldritchPointsObtained.toDouble()
            val totalEldritchPointFormatted = NumberFormatter.format(totalEldritchPoints, numberFormatMode)
            val eldritchBonusPct = gameState.occultBookCount * 2.0
            val eldritchBonusFormatted = NumberFormatter.format(eldritchBonusPct, numberFormatMode)
            StatItem(
                label = "Eldritch Points",
                value = "Total: $totalEldritchPointFormatted | Gain: +$eldritchBonusFormatted%",
                valueColor = EldritchGreen,
                modifier = Modifier.weight(1f)
            )


            StatItem(
                label = "Offline Time Cap",
                value = "${gameState.maxOfflineHours} h",
                valueColor = Color.White,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun QuestsTabContent(
    gameState: GameState,
    numberFormatMode: NumberFormatMode
) {
    val unlockedAchievements = gameState.achievements
        .filter { it.isUnlocked }
        .sortedByDescending { it.unlockedTimestamp }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (!gameState.isCompoundUnlocked) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Quests Locked",
                        color = Color.Gray,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Unlock the Compound in Eldritch Gifts to start earning Care Packages!",
                        color = Color.LightGray.copy(alpha = 0.7f),
                        fontSize = 12.sp
                    )
                }
            }
        } else {
            val sortedQuests = gameState.quests.sortedByDescending { it.completionRatio }

            sortedQuests.forEach { quest ->
                QuestItemCard(
                    quest = quest,
                    numberFormatMode = numberFormatMode
                )
            }
        }

        if (unlockedAchievements.isNotEmpty()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Achievements",
                color = MoneyYellow,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                modifier = Modifier.padding(vertical = 2.dp)
            )

            unlockedAchievements.forEach { achievement ->
                AchievementItemCard(
                    achievement = achievement
                )
            }
        }
    }
}

@Composable
private fun AchievementItemCard(
    achievement: Achievement
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(DarkCardBackground.copy(alpha = 0.9f), RoundedCornerShape(6.dp))
            .border(1.dp, MoneyYellow.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "✓ ${achievement.name}",
                color = MoneyYellow,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
            Text(
                text = "+${achievement.rewardChests} Care Package${if (achievement.rewardChests > 1) "s" else ""}",
                color = CompoundBlue,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = achievement.description,
            color = Color.LightGray,
            fontSize = 12.sp,
            lineHeight = 14.sp
        )
    }
}

@Composable
private fun QuestItemCard(
    quest: Quest,
    numberFormatMode: NumberFormatMode
) {
    val descriptionText = when (quest.id) {
        "q_settlement_level" -> "Reach Settlement Level ${quest.targetForCurrentLevel.toInt()} for the first time (+${quest.currentLevel} Care Package${if (quest.currentLevel > 1) "s" else ""})"
        "q_sacrifice" -> "Sacrifice ${quest.targetForCurrentLevel.toInt()} settlements"
        "q_summon" -> "Summon the Great One ${quest.targetForCurrentLevel.toInt()} time(s)"
        "q_preachers" -> "Own ${quest.targetForCurrentLevel.toInt()} preachers at once for the first time"
        "q_conversion_rate" -> "Reach ${NumberFormatter.format(quest.targetForCurrentLevel, numberFormatMode)} worship/tap conversion rate for the first time"
        "q_eldritch_points" -> "Obtain ${NumberFormatter.format(quest.targetForCurrentLevel, numberFormatMode)} Eldritch Points"
        "q_daily_chests" -> "Claim daily chests ${quest.targetForCurrentLevel.toInt()} times"
        else -> ""
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(DarkCardBackground.copy(alpha = 0.9f), RoundedCornerShape(6.dp))
            .border(1.dp, BrightPurpleBorder.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${quest.name} (Lvl ${quest.currentLevel})",
                color = CompoundBlue,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
            Text(
                text = "${NumberFormatter.format(quest.currentProgress, numberFormatMode)} / ${NumberFormatter.format(quest.targetForCurrentLevel, numberFormatMode)}",
                color = MoneyYellow,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = descriptionText,
            color = Color.LightGray,
            fontSize = 12.sp,
            lineHeight = 14.sp
        )
    }
}

@Composable
private fun StatItem(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(DarkCardBackground.copy(alpha = 0.9f), RoundedCornerShape(6.dp))
            .border(1.dp, BrightPurpleBorder.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            color = Color.LightGray,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            color = valueColor,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun StatItem(
    label: String,
    annotatedValue: AnnotatedString,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(DarkCardBackground.copy(alpha = 0.9f), RoundedCornerShape(6.dp))
            .border(1.dp, BrightPurpleBorder.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            color = Color.LightGray,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = annotatedValue,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

private fun formatMultiplier(pct: Double, mode: NumberFormatMode): String {
    return if (pct < 1000.0) {
        String.format(Locale.US, "%.1f%%", pct)
    } else {
        "${NumberFormatter.format(pct, mode)}%"
    }
}
