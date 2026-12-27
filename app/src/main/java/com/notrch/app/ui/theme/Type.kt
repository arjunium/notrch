package com.notrch.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.notrch.app.R

private fun inter(weight: FontWeight) = Font(
    resId = R.font.inter,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

private val Inter = FontFamily(
    inter(FontWeight.Normal),
    inter(FontWeight.Medium),
    inter(FontWeight.SemiBold),
    inter(FontWeight.Bold),
)

private fun type(size: Int, line: Int, weight: FontWeight, tracking: Float) = TextStyle(
    fontFamily = Inter,
    fontSize = size.sp,
    lineHeight = line.sp,
    fontWeight = weight,
    letterSpacing = tracking.sp,
)

private fun TextStyle.stronger() = copy(
    fontWeight = when (fontWeight) {
        FontWeight.Normal -> FontWeight.Medium
        FontWeight.Medium -> FontWeight.SemiBold
        else -> FontWeight.Bold
    },
)

internal val NotrchTypography = Typography(
    displayLarge = type(56, 64, FontWeight.Bold, -1.2f),
    displayMedium = type(45, 52, FontWeight.Bold, -1f),
    displaySmall = type(36, 44, FontWeight.Bold, -0.8f),
    headlineLarge = type(32, 40, FontWeight.Bold, -0.7f),
    headlineMedium = type(28, 35, FontWeight.SemiBold, -0.6f),
    headlineSmall = type(25, 32, FontWeight.SemiBold, -0.5f),
    titleLarge = type(22, 28, FontWeight.SemiBold, -0.4f),
    titleMedium = type(17, 23, FontWeight.SemiBold, -0.3f),
    titleSmall = type(15, 20, FontWeight.SemiBold, -0.2f),
    bodyLarge = type(17, 24, FontWeight.Normal, -0.2f),
    bodyMedium = type(15, 21, FontWeight.Normal, -0.1f),
    bodySmall = type(13, 18, FontWeight.Normal, 0f),
    labelLarge = type(15, 20, FontWeight.Medium, -0.15f),
    labelMedium = type(13, 18, FontWeight.Medium, -0.05f),
    labelSmall = type(12, 16, FontWeight.Medium, 0f),
).run {
    copy(
        displayLargeEmphasized = displayLarge.stronger(),
        displayMediumEmphasized = displayMedium.stronger(),
        displaySmallEmphasized = displaySmall.stronger(),
        headlineLargeEmphasized = headlineLarge.stronger(),
        headlineMediumEmphasized = headlineMedium.stronger(),
        headlineSmallEmphasized = headlineSmall.stronger(),
        titleLargeEmphasized = titleLarge.stronger(),
        titleMediumEmphasized = titleMedium.stronger(),
        titleSmallEmphasized = titleSmall.stronger(),
        bodyLargeEmphasized = bodyLarge.stronger(),
        bodyMediumEmphasized = bodyMedium.stronger(),
        bodySmallEmphasized = bodySmall.stronger(),
        labelLargeEmphasized = labelLarge.stronger(),
        labelMediumEmphasized = labelMedium.stronger(),
        labelSmallEmphasized = labelSmall.stronger(),
    )
}
