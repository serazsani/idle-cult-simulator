package com.janetseran.idlecultsimulator.graphics

import android.graphics.Bitmap
import android.graphics.Rect
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.janetseran.idlecultsimulator.game.GameState
import com.janetseran.idlecultsimulator.game.Resident
import com.janetseran.idlecultsimulator.game.SettlementStage
import com.janetseran.idlecultsimulator.ui.theme.BrightPurpleBorder
import com.janetseran.idlecultsimulator.ui.theme.DarkBackground
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.sign

data class WalkingFollowerAnimation(
    val laneIndex: Int,
    val isLeftLane: Boolean,
    var progressSec: Float = 0f
)

@Composable
fun TownCanvasView(
    gameState: GameState,
    onTapLane: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    // Active walking follower animations
    val activeWalkingFollowers = remember { mutableStateListOf<WalkingFollowerAnimation>() }
    val residentVisualPositions = remember { mutableStateMapOf<String, Float>() }

    // Track last handled conversion event ID to prevent playing walk-out animations on initial screen load / tab switch
    var lastHandledEventId by remember { mutableLongStateOf(gameState.conversionEventId) }

    // Track conversions to spawn walking followers on all affected lanes
    LaunchedEffect(gameState.conversionEventId) {
        if (gameState.conversionEventId > lastHandledEventId) {
            lastHandledEventId = gameState.conversionEventId

            val lanesToAnimate = if (gameState.unconvertedResidentsCount >= 5L) {
                gameState.lastConvertedLanes.distinct()
            } else {
                gameState.lastConvertedLanes
            }

            val laneCountMap = mutableMapOf<Int, Int>()
            for (targetLane in lanesToAnimate) {
                if (targetLane in 0..5) {
                    val countOnLane = laneCountMap.getOrDefault(targetLane, 0)
                    laneCountMap[targetLane] = countOnLane + 1
                    activeWalkingFollowers.add(
                        WalkingFollowerAnimation(
                            laneIndex = targetLane,
                            isLeftLane = targetLane < 3,
                            progressSec = -countOnLane * 0.15f
                        )
                    )
                }
            }
        }
    }

    // Continuous animation frame ticker loop
    var animTimeSec by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(33) // ~30 fps loop
            animTimeSec += 0.033f

            val it = activeWalkingFollowers.iterator()
            while (it.hasNext()) {
                val f = it.next()
                f.progressSec += 0.033f
                if (f.progressSec > 1.5f) {
                    it.remove()
                }
            }
        }
    }

    // Load backdrop bitmap
    val backdropAsset = "sprites/backdrops/${gameState.stage.backdropAssetKey}.png"
    val backdropBmp = remember(gameState.stage.backdropAssetKey) {
        SpriteBitmapLoader.getBitmap(context, backdropAsset)
    }

    // Load Preacher & Follower bitmaps
    val preacherIdleBmp = remember { SpriteBitmapLoader.getBitmap(context, "sprites/preacher/preacher_idle.png") }
    val preacherPreachBmp = remember { SpriteBitmapLoader.getBitmap(context, "sprites/preacher/preacher_preach.png") }
    val superPreacherIdleBmp = remember { SpriteBitmapLoader.getBitmap(context, "sprites/preacher/super_preacher_idle.png") }
    val superPreacherPreachBmp = remember { SpriteBitmapLoader.getBitmap(context, "sprites/preacher/super_preacher_preach.png") }

    val followerRightBmp = remember { SpriteBitmapLoader.getBitmap(context, "sprites/follower/follower_walk_right.png") }
    val followerLeftBmp = remember { SpriteBitmapLoader.getFlippedBitmap(context, "sprites/follower/follower_walk_right.png") }

    val backdropAspectRatio = if (backdropBmp != null && backdropBmp.width > 0 && backdropBmp.height > 0) {
        backdropBmp.width.toFloat() / backdropBmp.height.toFloat()
    } else {
        16f / 9f
    }

    BoxWithConstraints(
        modifier = modifier
            .aspectRatio(backdropAspectRatio)
            .border(2.dp, BrightPurpleBorder, RoundedCornerShape(12.dp))
            .clip(RoundedCornerShape(12.dp))
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(gameState.stage.backdropAssetKey, backdropBmp, gameState.tutorialStep, gameState.isTutorialPaused) {
                    detectTapGestures { tapOffset ->
                        val width = size.width.toFloat()
                        val height = size.height.toFloat()

                        val bgRect = RectF(0f, 0f, width, height)

                        val isPlanet = gameState.stage.backdropAssetKey == "planet"
                        val laneYFactors = if (isPlanet) {
                            floatArrayOf(0.28f, 0.50f, 0.72f)
                        } else {
                            floatArrayOf(0.35f, 0.52f, 0.70f)
                        }

                        val isLeft = tapOffset.x < bgRect.centerX()

                        var closestRowIndex = 0
                        var minDistanceY = Float.MAX_VALUE
                        for (i in 0 until 3) {
                            val laneY = bgRect.top + bgRect.height() * laneYFactors[i]
                            val dist = abs(tapOffset.y - laneY)
                            if (dist < minDistanceY) {
                                minDistanceY = dist
                                closestRowIndex = i
                            }
                        }

                        val selectedLane = if (isLeft) closestRowIndex else closestRowIndex + 3
                        if (gameState.tutorialStep == 1) {
                            if (selectedLane == 0) {
                                onTapLane(0)
                            }
                        } else if (!gameState.isTutorialPaused) {
                            onTapLane(selectedLane)
                        }
                    }
                }
        ) {
        val width = size.width
        val height = size.height

        if (width <= 0f || height <= 0f) return@Canvas

        // 1. Aspect ratio matches backdrop image, so bgRect fills canvas
        val bgRect = RectF(0f, 0f, width, height)

        // Draw Stage Backdrop
        if (backdropBmp != null) {
            drawIntoCanvas { canvas ->
                val srcRect = Rect(0, 0, backdropBmp.width, backdropBmp.height)
                canvas.nativeCanvas.drawBitmap(backdropBmp, srcRect, bgRect, null)
            }
        } else {
            drawRect(Color(0xFF1E132D))
        }

        val isPlanetOrAbove = gameState.stage.ordinal >= SettlementStage.PLANET.ordinal
        val laneYFactors = if (isPlanetOrAbove) {
            floatArrayOf(0.28f, 0.50f, 0.72f)
        } else {
            floatArrayOf(0.35f, 0.52f, 0.70f)
        }

        val spriteScale = (if (isPlanetOrAbove) bgRect.height() * 0.12f else bgRect.height() * 0.14f).coerceAtLeast(60f)

        // Clean up visual positions for residents no longer active
        val activeIds = gameState.activeResidents.map { it.id }.toSet()
        residentVisualPositions.keys.retainAll(activeIds)

        // 2. Draw Residents in 6 Lanes
        for (laneIdx in 0 until 6) {
            val isLeftLane = laneIdx < 3
            val laneRowIndex = laneIdx % 3
            val laneY = bgRect.top + bgRect.height() * laneYFactors[laneRowIndex]

            val unconvertedInLane = gameState.activeResidents.filter { it.laneIndex == laneIdx && !it.isConverted }
            val visibleCount = unconvertedInLane.size.coerceAtMost(gameState.laneCapacity).coerceAtMost(5)

            val frontX = if (isLeftLane) {
                bgRect.left + bgRect.width() * 0.32f
            } else {
                bgRect.left + bgRect.width() * 0.68f
            }
            val spacing = if (isLeftLane) -spriteScale * 0.55f else spriteScale * 0.55f

            for (qIdx in 0 until visibleCount) {
                val resident = unconvertedInLane[qIdx]
                val targetX = frontX + (qIdx * spacing)

                val currentX = residentVisualPositions[resident.id]
                val posX = if (currentX == null) {
                    val startX = frontX + ((qIdx + 2.0f) * spacing)
                    residentVisualPositions[resident.id] = startX
                    startX
                } else {
                    val diff = targetX - currentX
                    val moveStep = spriteScale * 0.12f
                    val newX = if (abs(diff) <= moveStep) {
                        targetX
                    } else {
                        currentX + (diff.sign * moveStep)
                    }
                    residentVisualPositions[resident.id] = newX
                    newX
                }

                val diffFromTarget = abs(targetX - posX)
                val stateSuffix = if (diffFromTarget > 2.0f) "walk_right" else "idle"
                val isRightBound = isLeftLane

                drawLayeredResident(
                    context = context,
                    canvasScope = this,
                    resident = resident,
                    stateSuffix = stateSuffix,
                    isRightBound = isRightBound,
                    posX = posX,
                    posY = laneY,
                    spriteSize = spriteScale,
                    animTimeSec = animTimeSec
                )
            }

            // Draw Worship Progress Bar
            if (unconvertedInLane.isNotEmpty()) {
                val frontResident = unconvertedInLane[0]
                val progress = (frontResident.currentWorship / frontResident.maxWorship).coerceIn(0.0, 1.0).toFloat()

                val barWidth = spriteScale * 0.8f
                val barHeight = 8.dp.toPx()
                val barX = frontX - (barWidth / 2f)
                val barY = laneY - spriteScale * 0.65f

                drawRect(
                    color = Color.Black.copy(alpha = 0.75f),
                    topLeft = Offset(barX, barY),
                    size = Size(barWidth, barHeight)
                )

                drawRect(
                    color = Color(0xFFFFD700),
                    topLeft = Offset(barX, barY),
                    size = Size(barWidth * progress, barHeight)
                )

                drawRect(
                    color = Color(0xFF8E24AA),
                    topLeft = Offset(barX, barY),
                    size = Size(barWidth, barHeight),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5.dp.toPx())
                )
            }
        }

        // 3. Draw Converted Followers Walking Out on specific lane converted
        for (fAnim in activeWalkingFollowers) {
            if (fAnim.progressSec < 0f) continue
            val laneIdx = fAnim.laneIndex
            val isLeftLane = fAnim.isLeftLane
            val laneRowIndex = laneIdx % 3
            val laneY = bgRect.top + bgRect.height() * laneYFactors[laneRowIndex]

            val progressRatio = (fAnim.progressSec / 1.5f).coerceIn(0f, 1f)
            val walkDist = bgRect.width() * 0.35f

            val followerX = if (isLeftLane) {
                (bgRect.left + bgRect.width() * 0.32f) - (progressRatio * walkDist)
            } else {
                (bgRect.left + bgRect.width() * 0.68f) + (progressRatio * walkDist)
            }

            val fBmp = if (isLeftLane) followerRightBmp else followerLeftBmp
            if (fBmp != null) {
                val frameCount = getSpriteFrameCount(fBmp)
                val frameIndex = (animTimeSec * 8f).toInt() % frameCount
                val srcRect = getFrameSrcRect(fBmp, frameIndex, frameCount)

                drawIntoCanvas { canvas ->
                    val dstRect = RectF(
                        followerX - spriteScale / 2f,
                        laneY - spriteScale / 2f,
                        followerX + spriteScale / 2f,
                        laneY + spriteScale / 2f
                    )
                    canvas.nativeCanvas.drawBitmap(fBmp, srcRect, dstRect, null)
                }
            }
        }

        // 4. Draw Central Preachers & Super Preachers (5x5 grid, max 25)
        val maxVisualPreachers = 25
        val superPreachersCount = gameState.superPreachersCount.coerceAtMost(maxVisualPreachers)
        val normalPreachersCount = gameState.activePreachersCount.coerceAtMost(maxVisualPreachers - superPreachersCount)
        val totalVisualPreachers = (normalPreachersCount + superPreachersCount).coerceAtMost(maxVisualPreachers)

        if (totalVisualPreachers > 0) {
            val centerX = bgRect.left + bgRect.width() * 0.5f
            val centerY = bgRect.top + bgRect.height() * 0.50f
            val isPreaching = gameState.preacherIncomeProgressSec < 0.5f

            // Preacher frames are 48x48 whereas resident/follower frames are 32x32.
            // Scaling by 1.5 (48/32) makes preacher pixels 1:1 visually matching resident/follower size.
            val preacherScale = spriteScale * 1.25f
            val gridStep = spriteScale * 0.38f
            val cols = 5
            val totalRows = (totalVisualPreachers + cols - 1) / cols

            var renderedCount = 0

            // Draw Normal Preachers
            repeat(normalPreachersCount) {
                val pBmp = if (isPreaching) (preacherPreachBmp ?: preacherIdleBmp) else preacherIdleBmp
                if (pBmp != null) {
                    val frameCount = getSpriteFrameCount(pBmp)
                    val frameIndex = (animTimeSec * 6f).toInt() % frameCount
                    val srcRect = getFrameSrcRect(pBmp, frameIndex, frameCount)

                    val row = renderedCount / cols
                    val col = renderedCount % cols
                    val itemsInRow = minOf(cols, totalVisualPreachers - row * cols)

                    val offsetX = (col - (itemsInRow - 1) / 2.0f) * gridStep
                    val offsetY = (row - (totalRows - 1) / 2.0f) * gridStep

                    val px = centerX + offsetX
                    val py = centerY + offsetY

                    drawIntoCanvas { canvas ->
                        val dstRect = RectF(
                            px - preacherScale / 2f,
                            py - preacherScale / 2f,
                            px + preacherScale / 2f,
                            py + preacherScale / 2f
                        )
                        canvas.nativeCanvas.drawBitmap(pBmp, srcRect, dstRect, null)
                    }
                    renderedCount++
                }
            }

            // Draw Super Preachers
            repeat(superPreachersCount) {
                val spBmp = if (isPreaching) (superPreacherPreachBmp ?: superPreacherIdleBmp) else superPreacherIdleBmp
                if (spBmp != null) {
                    val frameCount = getSpriteFrameCount(spBmp)
                    val frameIndex = (animTimeSec * 6f).toInt() % frameCount
                    val srcRect = getFrameSrcRect(spBmp, frameIndex, frameCount)

                    val row = renderedCount / cols
                    val col = renderedCount % cols
                    val itemsInRow = minOf(cols, totalVisualPreachers - row * cols)

                    val offsetX = (col - (itemsInRow - 1) / 2.0f) * gridStep
                    val offsetY = (row - (totalRows - 1) / 2.0f) * gridStep

                    val px = centerX + offsetX
                    val py = centerY + offsetY

                    drawIntoCanvas { canvas ->
                        val dstRect = RectF(
                            px - preacherScale / 2f,
                            py - preacherScale / 2f,
                            px + preacherScale / 2f,
                            py + preacherScale / 2f
                        )
                        canvas.nativeCanvas.drawBitmap(spBmp, srcRect, dstRect, null)
                    }
                    renderedCount++
                }
            }
        }

        // Draw Highlights for Tutorial Steps 1 & 2
        if (gameState.tutorialStep == 1) {
            val frontX = bgRect.left + bgRect.width() * 0.32f
            val laneY = bgRect.top + bgRect.height() * laneYFactors[0]
            val rectSize = spriteScale * 1.2f
            drawRoundRect(
                color = Color(0xFFFFD700),
                topLeft = Offset(frontX - rectSize / 2f, laneY - rectSize / 2f),
                size = Size(rectSize, rectSize),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(8.dp.toPx()),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3.5.dp.toPx())
            )
        } else if (gameState.tutorialStep == 2) {
            val followerAnim = activeWalkingFollowers.find { it.laneIndex == 0 }
            val laneY = bgRect.top + bgRect.height() * laneYFactors[0]
            val followerX = if (followerAnim != null) {
                val progressRatio = (followerAnim.progressSec / 1.5f).coerceIn(0f, 1f)
                val walkDist = bgRect.width() * 0.35f
                (bgRect.left + bgRect.width() * 0.32f) - (progressRatio * walkDist)
            } else {
                bgRect.left + bgRect.width() * 0.32f
            }
            val rectSize = spriteScale * 1.2f
            drawRoundRect(
                color = Color(0xFFFFD700),
                topLeft = Offset(followerX - rectSize / 2f, laneY - rectSize / 2f),
                size = Size(rectSize, rectSize),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(8.dp.toPx()),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3.5.dp.toPx())
            )
        }
    }

    // Floating Tutorial Text Popups
    if (gameState.tutorialStep == 1) {
        Box(
            modifier = Modifier
                .offset(x = maxWidth * 0.36f, y = maxHeight * 0.16f)
                .background(DarkBackground.copy(alpha = 0.95f), RoundedCornerShape(8.dp))
                .border(2.dp, Color(0xFFFFD700), RoundedCornerShape(8.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Text(
                text = "Tap the Resident to convert him!",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp
            )
        }
    } else if (gameState.tutorialStep == 2) {
        Box(
            modifier = Modifier
                .offset(x = maxWidth * 0.04f, y = maxHeight * 0.12f)
                .background(DarkBackground.copy(alpha = 0.95f), RoundedCornerShape(8.dp))
                .border(2.dp, Color(0xFFFFD700), RoundedCornerShape(8.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Text(
                text = "You gained your first follower! \nTap to continue",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp
            )
        }
    } else if (gameState.tutorialStep == 3 && gameState.isStep3Active) {
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(12.dp)
                .background(DarkBackground.copy(alpha = 0.95f), RoundedCornerShape(8.dp))
                .border(2.dp, Color(0xFFFFD700), RoundedCornerShape(8.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Text(
                text = "Followers produce money and faith periodically. \nTap to continue",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
        }
    } else if (gameState.tutorialStep == 4) {
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(12.dp)
                .background(DarkBackground.copy(alpha = 0.95f), RoundedCornerShape(8.dp))
                .border(2.dp, Color(0xFFFFD700), RoundedCornerShape(8.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Text(
                text = "Money and Faith can be spent on upgrades. \nTap to continue",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}
}

/**
 * Calculates sprite sheet horizontal frame count based on aspect ratio (width / height).
 */
private fun getSpriteFrameCount(bitmap: Bitmap): Int {
    if (bitmap.height <= 0) return 1
    val ratio = bitmap.width / bitmap.height
    return if (ratio >= 1) ratio else 1
}

/**
 * Computes source sub-rectangle for current animation frame.
 */
private fun getFrameSrcRect(bitmap: Bitmap, frameIndex: Int, frameCount: Int): Rect {
    val frameWidth = bitmap.width / frameCount
    val safeFrame = if (frameCount > 0) frameIndex % frameCount else 0
    val left = safeFrame * frameWidth
    return Rect(left, 0, left + frameWidth, bitmap.height)
}

/**
 * Draws layered resident components with frame cropping.
 */
private fun drawLayeredResident(
    context: android.content.Context,
    canvasScope: androidx.compose.ui.graphics.drawscope.DrawScope,
    resident: Resident,
    stateSuffix: String,
    isRightBound: Boolean,
    posX: Float,
    posY: Float,
    spriteSize: Float,
    animTimeSec: Float
) {
    val skinVariant = resident.skinVariant % 5
    val hairVariant = resident.hairVariant % 5
    val shirtVariant = resident.shirtVariant % 6
    val pantsVariant = resident.pantsVariant % 5

    val skinPath = "sprites/resident_skin/skin_${skinVariant}_0_${stateSuffix}.png"
    val hairPath = "sprites/resident_hair/hair_${hairVariant}_0_${stateSuffix}.png"
    val shirtPath = "sprites/resident_shirt/shirt_${shirtVariant}_0_${stateSuffix}.png"
    val pantsPath = "sprites/resident_pants/pants_${pantsVariant}_0_${stateSuffix}.png"

    val layers = listOf(skinPath, hairPath, shirtPath, pantsPath)

    canvasScope.drawIntoCanvas { canvas ->
        val dstRect = RectF(
            posX - spriteSize / 2f,
            posY - spriteSize / 2f,
            posX + spriteSize / 2f,
            posY + spriteSize / 2f
        )

        for (layerPath in layers) {
            val bmp = if (isRightBound) {
                SpriteBitmapLoader.getBitmap(context, layerPath)
            } else {
                SpriteBitmapLoader.getFlippedBitmap(context, layerPath)
            }

            if (bmp != null) {
                val frameCount = getSpriteFrameCount(bmp)
                val frameIndex = (animTimeSec * 8f).toInt() % frameCount
                val srcRect = getFrameSrcRect(bmp, frameIndex, frameCount)
                canvas.nativeCanvas.drawBitmap(bmp, srcRect, dstRect, null)
            }
        }
    }
}
