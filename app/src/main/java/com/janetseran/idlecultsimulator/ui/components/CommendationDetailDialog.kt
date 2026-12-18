package com.janetseran.idlecultsimulator.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.janetseran.idlecultsimulator.R
import com.janetseran.idlecultsimulator.game.Commendation
import com.janetseran.idlecultsimulator.game.GameConfig
import com.janetseran.idlecultsimulator.ui.theme.BrightCommendationGreen
import com.janetseran.idlecultsimulator.ui.theme.BrightPurpleBorder
import com.janetseran.idlecultsimulator.ui.theme.DarkCardBackground
import com.janetseran.idlecultsimulator.ui.theme.EldritchGreen

/**
 * Maps a commendation ID to its corresponding drawable resource.
 */
fun getCommendationDrawableId(id: String): Int {
    return when (id) {
        "c_rocket_surgery" -> R.drawable.c_rocket_surgery
        "c_brand_name_gear" -> R.drawable.c_brand_name_gear
        "c_booming_business" -> R.drawable.c_booming_business
        "c_vip_sacrifice" -> R.drawable.c_vip_sacrifice
        "c_how_loud_can_they_get" -> R.drawable.c_how_loud_can_they_get
        else -> R.drawable.commendations_icon
    }
}

@Composable
fun CommendationDetailDialog(
    commendation: Commendation,
    isUnlockedInDraft: Boolean,
    canActivate: Boolean,
    canDeactivate: Boolean,
    activationDisabledReason: String?,
    onActivate: () -> Unit,
    onDeactivate: () -> Unit,
    onDismiss: () -> Unit
) {
    val allCommendations = remember { GameConfig.createDefaultCommendations() }
    val prereqNames = remember(commendation) {
        commendation.prerequisiteIds.mapNotNull { id ->
            allCommendations.find { it.id == id }?.name
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            colors = CardDefaults.cardColors(containerColor = DarkCardBackground),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .border(2.dp, BrightPurpleBorder, RoundedCornerShape(12.dp))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Node Icon in Frame
                Box(
                    modifier = Modifier.size(80.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.commendation_background),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize()
                    )
                    Image(
                        painter = painterResource(id = getCommendationDrawableId(commendation.id)),
                        contentDescription = commendation.name,
                        modifier = Modifier.size(52.dp)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Name
                Text(
                    text = commendation.name,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Description
                Text(
                    text = commendation.description,
                    color = Color.LightGray,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 18.sp
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Status & Prerequisites
                if (isUnlockedInDraft) {
                    Text(
                        text = "Status: ACTIVATED",
                        color = BrightCommendationGreen,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                } else if (prereqNames.isNotEmpty()) {
                    Text(
                        text = "Requires: ${prereqNames.joinToString(", ")}",
                        color = Color.Yellow.copy(alpha = 0.9f),
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Cost: ${commendation.cost} Point",
                    color = Color.Cyan,
                    fontSize = 13.sp
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Action Button (Activate / Deactivate)
                if (isUnlockedInDraft) {
                    Button(
                        onClick = onDeactivate,
                        enabled = canDeactivate,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFB71C1C),
                            disabledContainerColor = Color.Gray.copy(alpha = 0.4f)
                        ),
                        modifier = Modifier.fillMaxWidth(0.9f)
                    ) {
                        Text(
                            text = if (canDeactivate) "Deactivate (+1 Point)" else "Cannot Deactivate",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }
                } else {
                    Button(
                        onClick = onActivate,
                        enabled = canActivate,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EldritchGreen,
                            disabledContainerColor = Color.Gray.copy(alpha = 0.4f)
                        ),
                        modifier = Modifier.fillMaxWidth(0.9f)
                    ) {
                        Text(
                            text = if (canActivate) "Activate (-1 Point)" else "Locked",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }
                }

                // Disabled reason text
                if (activationDisabledReason != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = activationDisabledReason,
                        color = Color(0xFFFF8A80),
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Close Button
                TextButton(onClick = onDismiss) {
                    Text(text = "Close", color = Color.LightGray, fontSize = 14.sp)
                }
            }
        }
    }
}
