package com.janetseran.idlecultsimulator.ui.components

import android.graphics.BitmapFactory
import android.graphics.Shader
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.NativePaint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import com.janetseran.idlecultsimulator.R

@Composable
fun MenuBackgroundTile(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val tileBitmap = remember(context) {
        BitmapFactory.decodeResource(context.resources, R.drawable.menu_background_tile)
    }

    if (tileBitmap == null) return

    val paint = remember(tileBitmap) {
        NativePaint().apply {
            isAntiAlias = true
            shader = android.graphics.BitmapShader(
                tileBitmap,
                Shader.TileMode.REPEAT,
                Shader.TileMode.REPEAT
            )
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        drawIntoCanvas { canvas ->
            canvas.nativeCanvas.drawPaint(paint)
        }
    }
}
