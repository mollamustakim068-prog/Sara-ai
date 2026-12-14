package com.example.data

import kotlin.math.abs

enum class EmotionTone(
    val label: String,
    val subtitle: String,
    val pitchMultiplier: Float,
    val speechRate: Float
) {
    CALM(
        label = "Calm",
        subtitle = "Serene & privacy-anchored",
        pitchMultiplier = 1.0f,
        speechRate = 0.96f
    ),
    CURIOUS(
        label = "Curious",
        subtitle = "Analytical & exploring",
        pitchMultiplier = 1.08f,
        speechRate = 1.04f
    ),
    FOCUSED(
        label = "Focused",
        subtitle = "Locked on execution",
        pitchMultiplier = 0.95f,
        speechRate = 1.06f
    ),
    EMPATHETIC(
        label = "Empathetic",
        subtitle = "Warm & attentive to you",
        pitchMultiplier = 0.92f,
        speechRate = 0.88f
    ),
    JOYFUL(
        label = "Joyful",
        subtitle = "Energized & resonant",
        pitchMultiplier = 1.12f,
        speechRate = 1.05f
    ),
    PROTECTIVE(
        label = "Protective",
        subtitle = "Shields & lock active",
        pitchMultiplier = 0.90f,
        speechRate = 0.98f
    )
}

data class EmotionalProfile(
    val tone: EmotionTone = EmotionTone.CALM,
    val valence: Float = 0.35f,      // -1.0 (distressed) to +1.0 (elated)
    val arousal: Float = 0.40f,      // 0.0 (still) to 1.0 (high energy)
    val bondStrength: Float = 0.25f, // Grows with meaningful offline interactions
    val lastReason: String = "Idle baseline on local neural core"
) {
    val intensity: Float
        get() = ((abs(valence) + arousal) / 2f).coerceIn(0.15f, 1f)
}
