package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import com.example.data.EmotionTone

val ObsidianVoid = Color(0xFF090D16)
val ObsidianSurface = Color(0xFF111827)
val ObsidianElevated = Color(0xFF172136)
val ObsidianBorder = Color(0xFF23304A)

val ElectricCyan = Color(0xFF00E5FF)
val SoftIndigo = Color(0xFF818CF8)
val EmeraldVault = Color(0xFF10B981)
val AmberShield = Color(0xFFF59E0B)
val RoseEmpathy = Color(0xFFFB7185)
val VioletCurious = Color(0xFFA855F7)

val TextPrimary = Color(0xFFF1F5F9)
val TextSecondary = Color(0xFF94A3B8)
val TextMuted = Color(0xFF64748B)

fun EmotionTone.accentColor(): Color = when (this) {
    EmotionTone.CALM -> ElectricCyan
    EmotionTone.CURIOUS -> VioletCurious
    EmotionTone.FOCUSED -> SoftIndigo
    EmotionTone.EMPATHETIC -> RoseEmpathy
    EmotionTone.JOYFUL -> EmeraldVault
    EmotionTone.PROTECTIVE -> AmberShield
}
