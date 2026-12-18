package com.janetseran.idlecultsimulator.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.janetseran.idlecultsimulator.R
import com.janetseran.idlecultsimulator.game.Commendation
import com.janetseran.idlecultsimulator.game.GameConfig
import com.janetseran.idlecultsimulator.ui.components.CommendationDetailDialog
import com.janetseran.idlecultsimulator.ui.components.getCommendationDrawableId
import com.janetseran.idlecultsimulator.ui.theme.BrightCommendationGreen
import com.janetseran.idlecultsimulator.ui.theme.EldritchGreen

@Composable
fun CommendationTreeView(
    initialCommendations: Map<String, Boolean>,
    initialPoints: Int,
    onBack: () -> Unit,
    onApplyAndSummon: (newCommendations: Map<String, Boolean>, newPoints: Int) -> Unit,
    onDraftPointsChanged: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val allCommendations = remember { GameConfig.createDefaultCommendations() }

    // Working draft state for the editing session
    val draftCommendations = remember(initialCommendations) {
        mutableStateMapOf<String, Boolean>().apply {
            putAll(initialCommendations)
        }
    }

    val initialUnlockedCount = remember(initialCommendations) { initialCommendations.count { it.value } }
    val currentUnlockedCount = draftCommendations.count { it.value }
    val draftPoints = initialPoints + initialUnlockedCount - currentUnlockedCount

    LaunchedEffect(draftPoints) {
        onDraftPointsChanged(draftPoints)
    }

    var selectedCommendation by remember { mutableStateOf<Commendation?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Skill Tree Canvas & Node Container
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(380.dp)
        ) {
            val totalWidthPx = constraints.maxWidth.toFloat()
            val totalHeightPx = constraints.maxHeight.toFloat()

            val nodeSizeDp = 72.dp
            val nodeSizePx = with(androidx.compose.ui.platform.LocalDensity.current) { nodeSizeDp.toPx() }

            // Node coordinates (Centers)
            // Tier 1: Rocket Surgery
            val c1X = totalWidthPx * 0.5f
            val c1Y = totalHeightPx * 0.15f

            // Tier 2: Brand Name Gear (Left), VIP Sacrifice (Right)
            val c2X = totalWidthPx * 0.25f
            val c2Y = totalHeightPx * 0.50f

            val c3X = totalWidthPx * 0.75f
            val c3Y = totalHeightPx * 0.50f

            // Tier 3: Booming Business (Left), How Loud Can They Get (Right)
            val c4X = totalWidthPx * 0.25f
            val c4Y = totalHeightPx * 0.85f

            val c5X = totalWidthPx * 0.75f
            val c5Y = totalHeightPx * 0.85f

            val activeColor = BrightCommendationGreen
            val availableColor = Color.White.copy(alpha = 0.7f)
            val lockedColor = Color.Gray.copy(alpha = 0.35f)

            // Draw Connection Lines
            Canvas(modifier = Modifier.fillMaxSize()) {
                fun drawConnection(childId: String, p1: Offset, p2: Offset, isParentUnlocked: Boolean) {
                    val isChildUnlocked = draftCommendations[childId] == true
                    val strokeWidth = if (isChildUnlocked) 8f else 4f
                    val color = when {
                        isChildUnlocked -> activeColor
                        isParentUnlocked -> availableColor
                        else -> lockedColor
                    }
                    drawLine(
                        color = color,
                        start = p1,
                        end = p2,
                        strokeWidth = strokeWidth,
                        cap = StrokeCap.Round
                    )
                }

                val p1 = Offset(c1X, c1Y)
                val p2 = Offset(c2X, c2Y)
                val p3 = Offset(c3X, c3Y)
                val p4 = Offset(c4X, c4Y)
                val p5 = Offset(c5X, c5Y)

                val c1Unlocked = draftCommendations["c_rocket_surgery"] == true
                val c2Unlocked = draftCommendations["c_brand_name_gear"] == true
                val c3Unlocked = draftCommendations["c_vip_sacrifice"] == true

                // Rocket Surgery -> Brand Name Gear
                drawConnection("c_brand_name_gear", p1, p2, c1Unlocked)
                // Rocket Surgery -> VIP Sacrifice
                drawConnection("c_vip_sacrifice", p1, p3, c1Unlocked)
                // Brand Name Gear -> Booming Business
                drawConnection("c_booming_business", p2, p4, c2Unlocked)
                // VIP Sacrifice -> How Loud Can They Get
                drawConnection("c_how_loud_can_they_get", p3, p5, c3Unlocked)
            }

            // Node Item composable placer helper
            @Composable
            fun PlaceNode(
                commendationId: String,
                centerX: Float,
                centerY: Float
            ) {
                val comm = allCommendations.find { it.id == commendationId } ?: return
                val isUnlocked = draftCommendations[commendationId] == true
                val prereqsMet = comm.prerequisiteIds.isEmpty() || comm.prerequisiteIds.all { draftCommendations[it] == true }
                val isAvailable = !isUnlocked && prereqsMet

                val density = androidx.compose.ui.platform.LocalDensity.current
                val leftDp = with(density) { (centerX - nodeSizePx / 2f).toDp() }
                val topDp = with(density) { (centerY - nodeSizePx / 2f).toDp() }

                Box(
                    modifier = Modifier
                        .offset(x = leftDp, y = topDp)
                        .size(nodeSizeDp)
                        .clickable { selectedCommendation = comm },
                    contentAlignment = Alignment.Center
                ) {
                    // Frame Plate Background
                    Image(
                        painter = painterResource(id = R.drawable.commendation_background),
                        contentDescription = comm.name,
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(if (isUnlocked || isAvailable) 1.0f else 0.45f)
                    )

                    // Inner Icon Image
                    Image(
                        painter = painterResource(id = getCommendationDrawableId(comm.id)),
                        contentDescription = comm.name,
                        modifier = Modifier
                            .size(46.dp)
                            .alpha(if (isUnlocked || isAvailable) 1.0f else 0.4f)
                    )

                    // Border / Status overlay
                    if (isUnlocked) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .border(2.5.dp, BrightCommendationGreen, CircleShape)
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(22.dp)
                                .background(BrightCommendationGreen, CircleShape)
                                .border(1.dp, Color.Black, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "✓",
                                color = Color.Black,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    } else if (isAvailable) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .border(2.dp, Color.White.copy(alpha = 0.9f), CircleShape)
                        )
                    } else {
                        // Lock Icon overlay
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.35f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Locked",
                                tint = Color.LightGray.copy(alpha = 0.8f),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            // Place all 5 Nodes
            PlaceNode("c_rocket_surgery", c1X, c1Y)
            PlaceNode("c_brand_name_gear", c2X, c2Y)
            PlaceNode("c_vip_sacrifice", c3X, c3Y)
            PlaceNode("c_booming_business", c4X, c4Y)
            PlaceNode("c_how_loud_can_they_get", c5X, c5Y)
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Bottom Action Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Back Button
            Button(
                onClick = onBack,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF424242)),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            ) {
                Text(
                    text = "Back",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            // Apply & Summon Button
            Button(
                onClick = {
                    onApplyAndSummon(draftCommendations.toMap(), draftPoints)
                },
                colors = ButtonDefaults.buttonColors(containerColor = EldritchGreen),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .weight(1.3f)
                    .height(48.dp)
            ) {
                Text(
                    text = "Apply & Summon",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center
                )
            }
        }
    }

    // Detail Pop-out Dialog
    selectedCommendation?.let { comm ->
        val isUnlocked = draftCommendations[comm.id] == true
        val prereqsMet = comm.prerequisiteIds.isEmpty() || comm.prerequisiteIds.all { draftCommendations[it] == true }
        val canActivate = !isUnlocked && prereqsMet && draftPoints >= comm.cost

        val activeChildren = allCommendations.filter { child ->
            child.prerequisiteIds.contains(comm.id) && draftCommendations[child.id] == true
        }
        val canDeactivate = isUnlocked && activeChildren.isEmpty()

        val disabledReason = when {
            !isUnlocked && !prereqsMet -> {
                val missingNames = comm.prerequisiteIds
                    .filter { draftCommendations[it] != true }
                    .mapNotNull { id -> allCommendations.find { it.id == id }?.name }
                "Requires: ${missingNames.joinToString(", ")}"
            }
            !isUnlocked && draftPoints < comm.cost -> "Not enough Commendation Points."
            isUnlocked && activeChildren.isNotEmpty() -> {
                "Cannot deactivate while dependent commendation (${activeChildren.first().name}) is active."
            }
            else -> null
        }

        CommendationDetailDialog(
            commendation = comm,
            isUnlockedInDraft = isUnlocked,
            canActivate = canActivate,
            canDeactivate = canDeactivate,
            activationDisabledReason = disabledReason,
            onActivate = {
                draftCommendations[comm.id] = true
                selectedCommendation = null
            },
            onDeactivate = {
                draftCommendations[comm.id] = false
                selectedCommendation = null
            },
            onDismiss = {
                selectedCommendation = null
            }
        )
    }
}
