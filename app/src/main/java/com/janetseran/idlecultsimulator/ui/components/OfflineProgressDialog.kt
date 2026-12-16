package com.janetseran.idlecultsimulator.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.janetseran.idlecultsimulator.R
import com.janetseran.idlecultsimulator.game.OfflineProgressCalculator
import com.janetseran.idlecultsimulator.ui.NumberFormatMode
import com.janetseran.idlecultsimulator.ui.NumberFormatter
import com.janetseran.idlecultsimulator.ui.theme.BrightPurpleBorder
import com.janetseran.idlecultsimulator.ui.theme.DarkBackground
import com.janetseran.idlecultsimulator.ui.theme.FaithPurple
import com.janetseran.idlecultsimulator.ui.theme.MoneyYellow

@Composable
fun OfflineProgressDialog(
    offlineResult: OfflineProgressCalculator.OfflineResult,
    numberFormatMode: NumberFormatMode,
    hasDailyReward: Boolean = false,
    onClaim: () -> Unit,
    modifier: Modifier = Modifier
) {
    Dialog(onDismissRequest = onClaim) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = DarkBackground),
            modifier = modifier
                .fillMaxWidth()
                .border(2.dp, BrightPurpleBorder, RoundedCornerShape(16.dp))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "WELCOME BACK!",
                    color = MoneyYellow,
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp
                )

                Spacer(modifier = Modifier.height(4.dp))

                val formattedTime = formatTimeDuration(offlineResult.simulatedTimeSec)
                Text(
                    text = "Your cult worked hard while you were away ($formattedTime)",
                    color = Color.LightGray,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(bottom = 16.dp)
                )

                // Results Container
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                        .border(1.dp, BrightPurpleBorder.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Money Gained
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Money Earned",
                            color = Color.White,
                            fontSize = 14.sp
                        )
                        Text(
                            text = "+ $ ${NumberFormatter.format(offlineResult.addedMoney, numberFormatMode)}",
                            color = MoneyYellow,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }

                    // Faith Gained
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Faith Earned",
                            color = Color.White,
                            fontSize = 14.sp
                        )
                        Text(
                            text = "+ ✧ ${NumberFormatter.format(offlineResult.addedFaith, numberFormatMode)}",
                            color = FaithPurple,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }

                    // Followers Converted
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Followers Converted",
                            color = Color.White,
                            fontSize = 14.sp
                        )
                        Text(
                            text = "+ ${NumberFormatter.format(offlineResult.newlyConvertedFollowers.toDouble(), numberFormatMode)}",
                            color = Color.Cyan,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }

                    // Levels Auto-Progressed (if auto-sacrifice is unlocked)
                    if (offlineResult.isAutoSacrificeUnlocked) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Auto-Sacrifice:",
                                color = Color.White,
                                fontSize = 14.sp
                            )
                            Text(
                                text = "${offlineResult.totalSacrificesPerformed}",
                                color = Color(0xFF4CAF50),
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                        }
                    }
                }

                // Daily Reward Container (if daily reward applies)
                if (hasDailyReward) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                            .border(1.dp, MoneyYellow.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                            .padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "DAILY LOGIN REWARD",
                            color = MoneyYellow,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.chest),
                                contentDescription = "Care Package",
                                modifier = Modifier.size(52.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "You got a Care Package!",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Claim Button
                Button(
                    onClick = onClaim,
                    colors = ButtonDefaults.buttonColors(containerColor = FaithPurple),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .border(1.5.dp, BrightPurpleBorder, RoundedCornerShape(10.dp))
                ) {
                    Text(
                        text = if (hasDailyReward) "CLAIM ALL REWARDS" else "CLAIM REWARDS",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }
            }
        }
    }
}

private fun formatTimeDuration(seconds: Double): String {
    val totalSec = seconds.toLong()
    val hours = totalSec / 3600
    val minutes = (totalSec % 3600) / 60
    val secs = totalSec % 60

    return when {
        hours > 0 -> "${hours}h ${minutes}m ${secs}s"
        minutes > 0 -> "${minutes}m ${secs}s"
        else -> "${secs}s"
    }
}
