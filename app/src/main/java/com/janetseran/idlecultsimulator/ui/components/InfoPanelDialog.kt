package com.janetseran.idlecultsimulator.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.janetseran.idlecultsimulator.R
import com.janetseran.idlecultsimulator.ui.theme.BrightPurpleBorder
import com.janetseran.idlecultsimulator.ui.theme.DarkBackground
import com.janetseran.idlecultsimulator.ui.theme.DarkCardBackground
import com.janetseran.idlecultsimulator.ui.theme.MoneyYellow

/**
 * InfoPanelDialog displays game information in a scrollable panel.
 * Format for entries: <Reference Picture> <info text>
 * Opens from an (i) icon in the top right corner of the settlement screen town viewer.
 * Has an (x) close button in its top right corner.
 * Scrollable and covers the screen area between the top currency bar and bottom tab bar.
 */
@Composable
fun InfoPanelDialog(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = DarkBackground),
            modifier = modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.85f)
                .border(2.dp, BrightPurpleBorder, RoundedCornerShape(16.dp))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                // Top Header Row with Title and (x) Close Button in top right corner
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "GAME INFO",
                        color = MoneyYellow,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = Color.White
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Scrollable container for game information entries
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(Color.Black.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                        .border(1.dp, BrightPurpleBorder.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                        .padding(12.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    InfoPanelItem(
                        imageResId = R.drawable.settlement_info,
                        infoText = "Tap residents on the Settlement lanes to convert them into followers!\nPreachers automatically tap them for you."
                    )
                    InfoPanelItem(
                        imageResId = R.drawable.follower_icon,
                        infoText = "Each follower has a 50/50 chance of producing either Money ($) or Faith (✧) at a fixed interval."
                    )
                    InfoPanelItem(
                        imageResId = R.drawable.sacrifice_info,
                        infoText = "Once every resident in a Settlement is converted, you can sacrifice it to progress to the next one!\nThis provides Money ($) and Faith (✧)."
                    )
                    InfoPanelItem(
                        imageResId = R.drawable.preacher_icon,
                        infoText = "Preachers automatically convert residents at a fixed interval, each targeting one lane."
                    )
                    InfoPanelItem(
                        imageResId = R.drawable.super_preacher_icon,
                        infoText = "Super preachers can target more than one lane with their auto-conversion!"
                    )
                    InfoPanelItem(
                        imageResId = R.drawable.summon_info,
                        infoText = "When you collect at least 500 total followers, you can Summon the Great One.\nThis resets your progress, but awards Eldritch Points which provide a 1% boost to all income and can be spent on upgrades."
                    )
                    InfoPanelItem(
                        imageResId = R.drawable.chest,
                        infoText = "After unlocking the Compound, you can obtain items from Care Packages.\nCare packages have a 2% chance to give 25 Care Packages, guaranteed after 70."
                    )
                }
            }
        }
    }
}

/**
 * Utility layout component for displaying an info entry formatted as:
 * <Reference Picture> <info text>
 */
@Composable
fun InfoPanelItem(
    modifier: Modifier = Modifier,
    imageResId: Int? = null,
    painter: Painter? = null,
    infoText: String = ""
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(DarkCardBackground, RoundedCornerShape(8.dp))
            .border(1.dp, BrightPurpleBorder.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // <Reference Picture>
        Box(
            modifier = Modifier
                .size(64.dp)
                .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                .border(1.dp, BrightPurpleBorder.copy(alpha = 0.3f), RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center
        ) {
            when {
                painter != null -> {
                    Image(
                        painter = painter,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                imageResId != null -> {
                    Image(
                        painter = painterResource(id = imageResId),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                else -> {
                    // Placeholder picture icon if no image provided
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = "Reference Picture Placeholder",
                        tint = Color.Gray,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        // <info text>
        Text(
            text = infoText,
            color = Color.White,
            fontSize = 14.sp,
            lineHeight = 18.sp,
            modifier = Modifier.weight(1f)
        )
    }
}
