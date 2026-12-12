package com.example.idlecultsimulator.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.idlecultsimulator.R
import com.example.idlecultsimulator.game.CompoundItem
import com.example.idlecultsimulator.ui.theme.BrightPurpleBorder
import com.example.idlecultsimulator.ui.theme.CompoundBlue
import com.example.idlecultsimulator.ui.theme.MoneyYellow

@Composable
fun CompoundItemCard(
    item: CompoundItem,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isChest = item.id == "chest"
    val isAvailable = !isChest || item.count > 0

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(84.dp)
            .border(
                width = 1.5.dp,
                color = if (isAvailable) BrightPurpleBorder else Color.Gray.copy(alpha = 0.5f),
                shape = RoundedCornerShape(10.dp)
            )
            .then(
                if (onClick != null && isAvailable) {
                    Modifier.clickable { onClick() }
                } else Modifier
            )
    ) {
        // 1. Background image (compound_item_card block)
        Image(
            painter = painterResource(id = R.drawable.compound_item_card),
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            modifier = Modifier
                .matchParentSize()
                .alpha(if (isAvailable) 1.0f else 0.55f)
        )

        // 2. Dark overlay if unavailable (e.g. chest with count == 0)
        if (!isAvailable) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Color.Black.copy(alpha = 0.40f))
            )
        }

        // 3. Content Row
        Row(
            modifier = Modifier
                .matchParentSize()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left side smaller inner square box for Item Icon
            Box(
                modifier = Modifier
                    .size(68.dp)
                    .padding(4.dp),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = item.iconResId),
                    contentDescription = item.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(50.dp),
                    colorFilter = if (!isAvailable) ColorFilter.tint(Color.Gray.copy(alpha = 0.7f), blendMode = BlendMode.SrcIn) else null
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            // Right area: Name, Count, Description
            Column(
                modifier = Modifier
                    .weight(1.0f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.Center
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.name,
                        color = if (isAvailable) CompoundBlue else Color.LightGray,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val countText = if (item.maxCount < Int.MAX_VALUE) {
                        "x${item.count}/${item.maxCount}"
                    } else {
                        "x${item.count}"
                    }
                    Text(
                        text = countText,
                        color = if (isAvailable) MoneyYellow else Color.Gray,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = item.description,
                    color = if (isAvailable) Color.LightGray else Color.Gray,
                    fontSize = 12.sp,
                    lineHeight = 14.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
