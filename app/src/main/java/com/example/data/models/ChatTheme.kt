package com.example.data.models

import androidx.compose.ui.graphics.Color

data class ChatThemePreset(
    val id: String,
    val name: String,
    val backgroundColor: Color,
    val isDark: Boolean,
    val previewColor: Color
)

data class BubbleAccentPalette(
    val id: String,
    val name: String,
    val startColor: Color,
    val endColor: Color,
    val tintColor: Color
)

object ChatThemeManager {
    val BUBBLE_ACCENTS = listOf(
        BubbleAccentPalette(
            id = "emerald",
            name = "Emerald Cyan",
            startColor = Color(0xFF008A6E),
            endColor = Color(0xFF00BFA5),
            tintColor = Color(0xFF00A884)
        ),
        BubbleAccentPalette(
            id = "sapphire",
            name = "Royal Sapphire",
            startColor = Color(0xFF0061CC),
            endColor = Color(0xFF0099FF),
            tintColor = Color(0xFF007AFF)
        ),
        BubbleAccentPalette(
            id = "coral",
            name = "Sunset Coral",
            startColor = Color(0xFFD84315),
            endColor = Color(0xFFFF7043),
            tintColor = Color(0xFFE65100)
        ),
        BubbleAccentPalette(
            id = "violet",
            name = "Violet Prism",
            startColor = Color(0xFF6A1B9A),
            endColor = Color(0xFF9C4DCC),
            tintColor = Color(0xFF7E57C2)
        ),
        BubbleAccentPalette(
            id = "graphite",
            name = "Obsidian Slate",
            startColor = Color(0xFF263238),
            endColor = Color(0xFF455A64),
            tintColor = Color(0xFF37474F)
        )
    )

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
        ),
        ChatThemePreset(
            id = "custom_wallpaper",
            name = "Custom Photo",
            backgroundColor = Color(0xFF0F1922),
            isDark = true,
            previewColor = Color(0xFF00A884)
        )
    )

    fun getPresetById(id: String): ChatThemePreset {
        return PRESETS.firstOrNull { it.id == id } ?: PRESETS.first()
    }

    fun getBubbleAccentById(id: String): BubbleAccentPalette {
        return BUBBLE_ACCENTS.firstOrNull { it.id == id } ?: BUBBLE_ACCENTS.first()
    }
}
