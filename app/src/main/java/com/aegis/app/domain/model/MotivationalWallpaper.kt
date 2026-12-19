package com.aegis.app.domain.model

import androidx.compose.ui.graphics.Color

/**
 * Model representing a motivational wallpaper quote item displayed on restriction screens.
 */
data class MotivationalWallpaper(
    val id: String,
    val quote: String,
    val author: String = "Ekagra Focus",
    val category: String = "Discipline",
    val isCustom: Boolean = false,
    val gradientColorStart: Long = 0xFF1E1B4BL,
    val gradientColorEnd: Long = 0xFF312E81L
) {
    companion object {
        val PRESET_WALLPAPERS = listOf(
            MotivationalWallpaper(
                id = "preset_1",
                quote = "We must all suffer one of two things: the pain of discipline or the pain of regret.",
                author = "Jim Rohn",
                category = "Discipline",
                isCustom = false,
                gradientColorStart = 0xFF1A0A2EL,
                gradientColorEnd = 0xFF3B0764L
            ),
            MotivationalWallpaper(
                id = "preset_2",
                quote = "Focus is a matter of deciding what things you're NOT going to do.",
                author = "John Carmack",
                category = "Focus",
                isCustom = false,
                gradientColorStart = 0xFF0F172AL,
                gradientColorEnd = 0xFF1E293BL
            ),
            MotivationalWallpaper(
                id = "preset_3",
                quote = "Your future is created by what you do today, not tomorrow.",
                author = "Robert Kiyosaki",
                category = "Action",
                isCustom = false,
                gradientColorStart = 0xFF064E3BL,
                gradientColorEnd = 0xFF022C22L
            ),
            MotivationalWallpaper(
                id = "preset_4",
                quote = "You have power over your mind - not outside events. Realize this, and you will find strength.",
                author = "Marcus Aurelius",
                category = "Stoicism",
                isCustom = false,
                gradientColorStart = 0xFF451A03L,
                gradientColorEnd = 0xFF1C1917L
            ),
            MotivationalWallpaper(
                id = "preset_5",
                quote = "The difference between who you are and who you want to be is what you do.",
                author = "Bill Phillips",
                category = "Growth",
                isCustom = false,
                gradientColorStart = 0xFF701A75L,
                gradientColorEnd = 0xFF4C0519L
            ),
            MotivationalWallpaper(
                id = "preset_6",
                quote = "Do not squander time, for that is the stuff life is made of.",
                author = "Benjamin Franklin",
                category = "Time & Life",
                isCustom = false,
                gradientColorStart = 0xFF172554L,
                gradientColorEnd = 0xFF0F172AL
            ),
            MotivationalWallpaper(
                id = "preset_7",
                quote = "Every instant of distraction is a piece of your ambition traded away.",
                author = "Ekagra Wisdom",
                category = "Mindset",
                isCustom = false,
                gradientColorStart = 0xFF312E81L,
                gradientColorEnd = 0xFF1E1B4BL
            ),
            MotivationalWallpaper(
                id = "preset_8",
                quote = "Mastering others is strength. Mastering yourself is true power.",
                author = "Lao Tzu",
                category = "Self-Control",
                isCustom = false,
                gradientColorStart = 0xFF14532DL,
                gradientColorEnd = 0xFF064E3BL
            )
        )
    }
}
