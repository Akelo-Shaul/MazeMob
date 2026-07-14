package com.shaulakelo.mazemob

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.nativeCanvas

/**
 * Draws a diamond gem (💎) centred at [center] at [sizePx] tall.  Used as the goal
 * marker in Classic mode (the gem-earning mode), rendered via the platform canvas
 * so no image asset needs to be bundled.  Shared by both the orthogonal and polar
 * maze renderers so the goal looks identical across shapes.
 */
fun DrawScope.drawGem(center: Offset, sizePx: Float) {
    val paint = android.graphics.Paint().apply {
        textSize = sizePx
        textAlign = android.graphics.Paint.Align.CENTER
        isAntiAlias = true
    }
    // Centre the emoji vertically on its text box.
    val baselineY = center.y - (paint.descent() + paint.ascent()) / 2f
    drawContext.canvas.nativeCanvas.drawText("💎", center.x, baselineY, paint)
}
