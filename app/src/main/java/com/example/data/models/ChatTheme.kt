package com.example.data.models

import androidx.compose.ui.graphics.Color

data class ChatThemePreset(
    val id: String,
    val name: String,
    val backgroundColor: Color,
    val isDark: Boolean,
    val previewColor: Color
)

object ChatThemeManager {
    val PRESETS = listOf(
        ChatThemePreset(
            id = "liquid_glass",
            name = "Liquid Glass",
            backgroundColor = Color.Transparent,
            isDark = false,
            previewColor = Color(0xFF008069)
        ),
        ChatThemePreset(
            id = "classic_beige",
            name = "Classic Beige",
            backgroundColor = Color(0xFFECE5DD),
            isDark = false,
            previewColor = Color(0xFFECE5DD)
        ),
        ChatThemePreset(
            id = "whatsapp_dark",
            name = "WhatsApp Dark",
            backgroundColor = Color(0xFF0B141A),
            isDark = true,
            previewColor = Color(0xFF0B141A)
        ),
        ChatThemePreset(
            id = "mint_green",
            name = "Mint Green",
            backgroundColor = Color(0xFFDCF8C6),
            isDark = false,
            previewColor = Color(0xFFDCF8C6)
        ),
        ChatThemePreset(
            id = "soft_lavender",
            name = "Soft Lavender",
            backgroundColor = Color(0xFFE8E5EC),
            isDark = false,
            previewColor = Color(0xFFE8E5EC)
        ),
        ChatThemePreset(
            id = "midnight_blue",
            name = "Midnight Blue",
            backgroundColor = Color(0xFF1C273A),
            isDark = true,
            previewColor = Color(0xFF1C273A)
        ),
        ChatThemePreset(
            id = "warm_amber",
            name = "Warm Amber",
            backgroundColor = Color(0xFFFFF8E7),
            isDark = false,
            previewColor = Color(0xFFFFF8E7)
        ),
        ChatThemePreset(
            id = "deep_teal",
            name = "Deep Teal",
            backgroundColor = Color(0xFF004D40),
            isDark = true,
            previewColor = Color(0xFF004D40)
        ),
        ChatThemePreset(
            id = "sunset_rose",
            name = "Sunset Rose",
            backgroundColor = Color(0xFFFDF0F0),
            isDark = false,
            previewColor = Color(0xFFFDF0F0)
        ),
        ChatThemePreset(
            id = "nordic_slate",
            name = "Nordic Slate",
            backgroundColor = Color(0xFF2E3440),
            isDark = true,
            previewColor = Color(0xFF2E3440)
        ),
        ChatThemePreset(
            id = "cyber_neon",
            name = "Cyber Neon",
            backgroundColor = Color(0xFF121212),
            isDark = true,
            previewColor = Color(0xFF121212)
        ),
        ChatThemePreset(
            id = "emerald_forest",
            name = "Emerald Forest",
            backgroundColor = Color(0xFF064E3B),
            isDark = true,
            previewColor = Color(0xFF064E3B)
        )
    )

    fun getPresetById(id: String): ChatThemePreset {
        return PRESETS.firstOrNull { it.id == id } ?: PRESETS.first()
    }
}
