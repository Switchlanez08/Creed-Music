package com.switchlanez08.lunarmusic.ui.theme

import androidx.compose.ui.graphics.Color

data class AppColors(
    val isOledDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceCard: Color,
    val surfaceGrouped: Color,
    val floatingBar: Color,
    val pillFill: Color,
    val ink: Color,
    val softInk: Color,
    val faintInk: Color,
    val border: Color,
    val divider: Color,
    val accent: Color,
    val onAccent: Color
)

val OledBwColors = AppColors(
    isOledDark = true,
    background = Color(0xFF000000),
    surface = Color(0xFF000000),
    surfaceCard = Color(0xFF121212),
    surfaceGrouped = Color(0xFF0A0A0A),
    floatingBar = Color(0xFF141414).copy(alpha = 0.90f),
    pillFill = Color.White.copy(alpha = 0.12f),
    ink = Color(0xFFFFFFFF),
    softInk = Color.White.copy(alpha = 0.72f),
    faintInk = Color.White.copy(alpha = 0.50f),
    border = Color.White.copy(alpha = 0.18f),
    divider = Color.White.copy(alpha = 0.12f),
    accent = Color(0xFFFFFFFF),
    onAccent = Color(0xFF000000)
)

val LightBwColors = AppColors(
    isOledDark = false,
    background = Color(0xFFFFFFFF),
    surface = Color(0xFFFFFFFF),
    surfaceCard = Color(0xFFF2F2F7),
    surfaceGrouped = Color(0xFFF2F2F7),
    floatingBar = Color.White.copy(alpha = 0.85f),
    pillFill = Color.Black.copy(alpha = 0.08f),
    ink = Color(0xFF000000),
    softInk = Color.Black.copy(alpha = 0.70f),
    faintInk = Color.Black.copy(alpha = 0.55f),
    border = Color.Black.copy(alpha = 0.12f),
    divider = Color.Black.copy(alpha = 0.08f),
    accent = Color(0xFF000000),
    onAccent = Color(0xFFFFFFFF)
)
