package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Instagram-authentic Brand & Story Ring Gradient
val SunsetAmber = Color(0xFFF58529)
val SunsetCoral = Color(0xFFFA5D5D)
val SunsetRose = Color(0xFFDD2A7B)
val SunsetViolet = Color(0xFF8134AF)
val SunsetPlum = Color(0xFF515BD4)

val BrandBlue = Color(0xFF0095F6)
val BrandBluePressed = Color(0xFF007ACC)
val HeartRed = Color(0xFFFF3040)
val VerifiedBlue = Color(0xFF2563EB)
val MomoYellow = Color(0xFFFFCB05)
val MomoDark = Color(0xFF1A1A1A)
val CreatorGold = Color(0xFFF5A623)

// Light Theme Surfaces (crisp Instagram pure white)
val LightBackground = Color(0xFFFFFFFF)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFEFEFEF)
val LightOutline = Color(0xFFDBDBDB)
val LightOnBackground = Color(0xFF000000)
val LightOnSurfaceVariant = Color(0xFF737373)

// Dark Theme Surfaces (crisp Instagram pure OLED black)
val DarkBackground = Color(0xFF000000)
val DarkSurface = Color(0xFF000000)
val DarkSurfaceVariant = Color(0xFF262626)
val DarkOutline = Color(0xFF262626)
val DarkOnBackground = Color(0xFFFFFFFF)
val DarkOnSurfaceVariant = Color(0xFFA8A8A8)

val TuraburaneStoryBrush = Brush.sweepGradient(
    colors = listOf(
        Color(0xFFFFFFFF),
        Color(0xFFD4D4D8),
        Color(0xFF3F3F46),
        Color(0xFF000000),
        Color(0xFF3F3F46),
        Color(0xFFD4D4D8),
        Color(0xFFFFFFFF)
    )
)

val TuraburaneLinearBrush = Brush.linearGradient(
    colors = listOf(
        SunsetAmber,
        SunsetRose,
        SunsetViolet
    )
)
