package com.janetseran.idlecultsimulator.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.janetseran.idlecultsimulator.R
import com.janetseran.idlecultsimulator.ui.NumberFormatMode
import com.janetseran.idlecultsimulator.ui.NumberFormatter
import com.janetseran.idlecultsimulator.ui.theme.BrightPurpleBorder
import com.janetseran.idlecultsimulator.ui.theme.DarkBackground
import com.janetseran.idlecultsimulator.ui.theme.EldritchGreen
import com.janetseran.idlecultsimulator.ui.theme.FaithPurple
import com.janetseran.idlecultsimulator.ui.theme.MoneyYellow

@Composable
fun CurrencyBar(
    money: Double,
    faith: Double,
    eldritchPoints: Long,
    numberFormatMode: NumberFormatMode,
    isHighlighted: Boolean = false,
    modifier: Modifier = Modifier
) {
    val highlightModifier = if (isHighlighted) {
        Modifier
            .border(2.5.dp, androidx.compose.ui.graphics.Color(0xFFFFD700), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    } else {
        Modifier
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(DarkBackground.copy(alpha = 0.9f))
            .border(
                if (isHighlighted) 3.dp else 2.dp,
                if (isHighlighted) androidx.compose.ui.graphics.Color(0xFFFFD700) else BrightPurpleBorder,
                RoundedCornerShape(8.dp)
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = highlightModifier,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 1. Money ($)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "$ ",
                    color = MoneyYellow,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
                Text(
                    text = NumberFormatter.format(money, numberFormatMode),
                    color = MoneyYellow,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }

            // 2. Faith (✧)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "✧ ",
                    color = FaithPurple,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
                Text(
                    text = NumberFormatter.format(faith, numberFormatMode),
                    color = FaithPurple,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }
        }

        // 3. Eldritch Points (elder_sign)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(
                painter = painterResource(id = R.drawable.elder_sign),
                contentDescription = "Eldritch Points",
                modifier = Modifier.size(18.dp),
                colorFilter = ColorFilter.tint(EldritchGreen)
            )
            Text(
                text = " ${NumberFormatter.format(eldritchPoints.toDouble(), numberFormatMode)}",
                color = EldritchGreen,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            )
        }
    }
}
