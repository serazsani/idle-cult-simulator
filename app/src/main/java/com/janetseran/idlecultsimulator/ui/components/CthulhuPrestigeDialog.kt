package com.janetseran.idlecultsimulator.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.janetseran.idlecultsimulator.ui.NumberFormatMode
import com.janetseran.idlecultsimulator.ui.NumberFormatter
import com.janetseran.idlecultsimulator.R
import com.janetseran.idlecultsimulator.ui.theme.BrightPurpleBorder
import com.janetseran.idlecultsimulator.ui.theme.EldritchGreen

object CthulhuDissatisfactionQuotes {
    val QUOTES = listOf(
        "I have eaten larger breakfasts.",
        "An acceptable rounding error.",
        "An almost perceptible amount.",
        "A pathetic offering, yet I shall indulge.",
        "Barely enough to notice from the void.",
        "Is this all your pitiful realm can muster?",
        "A minor crumb for an immortal maw.",
        "I have slumbered through greater tributes.",
        "Trifling souls... but they will suffice.",
        "A meager ripple in the cosmic ocean."
    )

    fun getRandomQuote(): String {
        return QUOTES.random()
    }
}

@Composable
fun CthulhuPrestigeDialog(
    pointsGained: Long,
    numberFormatMode: NumberFormatMode,
    onConfirmPrestige: () -> Unit,
    onDismiss: () -> Unit
) {
    val randomQuote = remember { CthulhuDissatisfactionQuotes.getRandomQuote() }

    Dialog(onDismissRequest = onDismiss) {
        CthulhuPrestigeDialogContent(
            randomQuote = randomQuote,
            pointsGained = pointsGained,
            numberFormatMode = numberFormatMode,
            onConfirmPrestige = onConfirmPrestige,
            onDismiss = onDismiss
        )
    }
}

@Composable
fun CthulhuPrestigeDialogContent(
    randomQuote: String,
    pointsGained: Long,
    numberFormatMode: NumberFormatMode,
    onConfirmPrestige: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth(0.92f)
            .height(380.dp)
            .clip(RoundedCornerShape(16.dp))
            .border(2.5.dp, BrightPurpleBorder, RoundedCornerShape(16.dp))
    ) {
        // Background popup image (contains graphic frame, built-in X button, and quote space)
        Image(
            painter = painterResource(id = R.drawable.cthulhu_popup),
            contentDescription = "Cthulhu Popup Background",
            contentScale = ContentScale.FillBounds,
            modifier = Modifier.matchParentSize()
        )

        // 1. Transparent Clickable Box over the built-in X button (top-right area)
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 8.dp, end = 8.dp)
                .size(48.dp)
                .clickable { onDismiss() }
        )

        // 2. Main Content: Quote Space + Clickable "Summon for [elder_sign] X" Action Button
        Column(
            modifier = Modifier
                .matchParentSize()
                .padding(top = 214.dp, bottom = 34.dp, start = 24.dp, end = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Dissatisfaction Quote Text Space
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp)
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "\"$randomQuote\"",
                    color = Color.LightGray,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 18.sp
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Action Button: "Summon for <elder_sign icon> <points earned number>"
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.85f)
                    .height(44.dp)
                    .clickable {
                        onConfirmPrestige()
                        onDismiss()
                    },
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Gain ",
                        color = EldritchGreen,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                    Image(
                        painter = painterResource(id = R.drawable.elder_sign),
                        contentDescription = null,
                        modifier = Modifier.size(19.dp),
                        colorFilter = ColorFilter.tint(EldritchGreen)
                    )
                    Text(
                        text = " ${NumberFormatter.format(pointsGained.toDouble(),numberFormatMode)}$",
                        color = EldritchGreen,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }
            }
        }
    }
}

@Preview
@Composable
fun CthulhuPrestigeDialogPreview() {
    CthulhuPrestigeDialogContent(
        randomQuote = "Is this all your pitiful realm can muster?",
        pointsGained = 1250L,
        numberFormatMode = NumberFormatMode.STANDARD,
        onConfirmPrestige = {},
        onDismiss = {}
    )
}
