package com.notrch.app.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

@Composable
fun Modifier.glassBackground(base: Color = MaterialTheme.colorScheme.surface): Modifier {
    val dark = isSystemInDarkTheme()
    val mint = if (dark) Color(0xFF1B8378) else Color(0xFF6DE0C8)
    val blue = MaterialTheme.colorScheme.primary
    val lilac = if (dark) Color(0xFF7662AB) else Color(0xFFBFA7F9)
    return background(base).drawWithCache {
        fun glow(color: Color, alpha: Float, x: Float, y: Float) = Brush.radialGradient(
            colors = listOf(color.copy(alpha = alpha), color.copy(alpha = 0f)),
            center = Offset(size.width * x, size.height * y),
            radius = size.minDimension.coerceAtLeast(1f) * 0.94f,
        )
        val top = glow(mint, 0.46f, 0.04f, 0.04f)
        val middle = glow(lilac, 0.29f, 1.03f, 0.49f)
        val bottom = glow(blue, 0.15f, 0.18f, 1.1f)
        onDrawBehind {
            drawRect(top)
            drawRect(middle)
            drawRect(bottom)
        }
    }
}

@Composable
fun Modifier.glass(shape: Shape = CircleShape, tint: Color = Color.Transparent): Modifier {
    val dark = isSystemInDarkTheme()
    val white = Color.White
    val fill = Brush.linearGradient(
        if (dark) listOf(white.copy(0.14f), white.copy(0.045f))
        else listOf(white.copy(0.81f), white.copy(0.41f)),
    )
    val edge = Brush.linearGradient(
        listOf(
            white.copy(if (dark) 0.38f else 0.98f),
            MaterialTheme.colorScheme.onSurface.copy(0.07f),
            white.copy(if (dark) 0.16f else 0.82f),
        ),
    )
    return clip(shape).background(fill).background(tint).border(1.dp, edge, shape)
}
