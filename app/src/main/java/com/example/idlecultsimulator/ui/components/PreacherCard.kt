package com.example.idlecultsimulator.ui.components

import android.graphics.BitmapFactory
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.idlecultsimulator.R
import com.example.idlecultsimulator.game.PreacherManager
import com.example.idlecultsimulator.ui.NumberFormatMode
import com.example.idlecultsimulator.ui.NumberFormatter
import com.example.idlecultsimulator.ui.theme.BrightPurpleBorder
import com.example.idlecultsimulator.ui.theme.FaithPurple
import com.example.idlecultsimulator.ui.theme.MoneyYellow

@Composable
fun PreacherCard(
    unlockedPreachersCount: Int,
    activePreachersCount: Int,
    currentFollowersCount: Long,
    numberFormatMode: NumberFormatMode,
    onUnlockPreacher: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val followerBitmap = remember(context) {
        try {
            context.assets.open("sprites/follower/follower_idle.png").use { stream ->
                BitmapFactory.decodeStream(stream)?.asImageBitmap()
            }
        } catch (e: Exception) {
            null
        }
    }

    val requirementForNext = PreacherManager.calculateRequirementForPreacher(unlockedPreachersCount)
    val canUnlock = currentFollowersCount >= requirementForNext

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(84.dp)
            .border(1.5.dp, if (canUnlock) BrightPurpleBorder else Color.Gray.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
            .clickable(enabled = canUnlock) { onUnlockPreacher() }
    ) {
        // Background card frame
        Image(
            painter = painterResource(id = R.drawable.preacher_button),
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            modifier = Modifier
                .matchParentSize()
                .alpha(if (canUnlock) 1.0f else 0.55f)
        )

        // Dark overlay if locked
        if (!canUnlock) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Color.Black.copy(alpha = 0.35f))
            )
        }

        Row(
            modifier = Modifier
                .matchParentSize()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left: Name and details
            Column(modifier = Modifier.weight(1.0f)) {
                Text(
                    text = "Unlock Preacher (${unlockedPreachersCount} Unlocked, ${activePreachersCount} Active)",
                    color = MoneyYellow,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Preachers convert residents in assigned lanes every 5s",
                    color = Color.LightGray,
                    fontSize = 11.sp,
                    lineHeight = 13.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(6.dp))

            // Right: Centered requirement cost box
            Box(
                modifier = Modifier
                    .width(100.dp)
                    .fillMaxHeight(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Requires",
                        color = Color.LightGray,
                        fontSize = 10.sp
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (followerBitmap != null) {
                            Image(
                                bitmap = followerBitmap,
                                contentDescription = "Follower",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                        }
                        Text(
                            text = NumberFormatter.format(requirementForNext.toDouble(), numberFormatMode),
                            color = if (canUnlock) FaithPurple else Color.Gray,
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
