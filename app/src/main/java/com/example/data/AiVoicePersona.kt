package com.example.data

enum class AiVoicePersona(
    val displayName: String,
    val subtitle: String,
    val basePitch: Float,
    val baseRate: Float
) {
    SARA(
        displayName = "Sara",
        subtitle = "Girl Voice • Crisp & Empathetic",
        basePitch = 1.18f,
        baseRate = 1.02f
    ),
    VENOM(
        displayName = "Venom",
        subtitle = "Deep Symbiote Voice • Dark & Resonant",
        basePitch = 0.58f,
        baseRate = 0.86f
    );

    companion object {
        fun fromNameSafe(raw: String?): AiVoicePersona =
            entries.firstOrNull { it.name == raw } ?: SARA
    }
}
