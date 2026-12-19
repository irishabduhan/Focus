package com.aegis.app.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.aegis.app.domain.model.MotivationalWallpaper
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID
import kotlin.random.Random

/**
 * Repository for managing motivational wallpapers and quotes displayed during restricted times.
 * Supports shuffling, persistence, enabling/disabling, and adding custom quotes.
 */
class MotivationalRepository(context: Context) {

    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val gson = Gson()

    private val _isWallpapersEnabled = MutableStateFlow(prefs.getBoolean(KEY_ENABLED, true))
    val isWallpapersEnabled: StateFlow<Boolean> = _isWallpapersEnabled.asStateFlow()

    private val _wallpapers = MutableStateFlow<List<MotivationalWallpaper>>(emptyList())
    val wallpapers: StateFlow<List<MotivationalWallpaper>> = _wallpapers.asStateFlow()

    init {
        loadWallpapers()
    }

    private fun loadWallpapers() {
        val customJson = prefs.getString(KEY_CUSTOM_WALLPAPERS, null)
        val customList: List<MotivationalWallpaper> = if (!customJson.isNullOrBlank()) {
            try {
                val type = object : TypeToken<List<MotivationalWallpaper>>() {}.type
                gson.fromJson(customJson, type) ?: emptyList()
            } catch (e: Exception) {
                emptyList()
            }
        } else {
            emptyList()
        }

        _wallpapers.value = MotivationalWallpaper.PRESET_WALLPAPERS + customList
    }

    fun setWallpapersEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ENABLED, enabled).apply()
        _isWallpapersEnabled.value = enabled
    }

    fun addCustomWallpaper(quote: String, author: String = "My Note", category: String = "Personal"): MotivationalWallpaper {
        val colors = GRADIENT_PRESETS[Random.nextInt(GRADIENT_PRESETS.size)]
        val newWallpaper = MotivationalWallpaper(
            id = "custom_" + UUID.randomUUID().toString(),
            quote = quote.trim(),
            author = author.trim().ifEmpty { "My Note" },
            category = category.trim().ifEmpty { "Personal" },
            isCustom = true,
            gradientColorStart = colors.first,
            gradientColorEnd = colors.second
        )

        val currentCustom = _wallpapers.value.filter { it.isCustom }.toMutableList()
        currentCustom.add(newWallpaper)

        prefs.edit().putString(KEY_CUSTOM_WALLPAPERS, gson.toJson(currentCustom)).apply()
        _wallpapers.value = MotivationalWallpaper.PRESET_WALLPAPERS + currentCustom
        return newWallpaper
    }

    fun deleteCustomWallpaper(id: String) {
        val currentCustom = _wallpapers.value.filter { it.isCustom && it.id != id }
        prefs.edit().putString(KEY_CUSTOM_WALLPAPERS, gson.toJson(currentCustom)).apply()
        _wallpapers.value = MotivationalWallpaper.PRESET_WALLPAPERS + currentCustom
    }

    fun getRandomWallpaper(excludeId: String? = null): MotivationalWallpaper {
        val available = _wallpapers.value.ifEmpty { MotivationalWallpaper.PRESET_WALLPAPERS }
        if (available.size == 1) return available.first()
        val filtered = available.filter { it.id != excludeId }
        val pool = filtered.ifEmpty { available }
        return pool.random()
    }

    companion object {
        private const val PREFS_NAME = "aegis_motivational_prefs"
        private const val KEY_ENABLED = "wallpapers_enabled"
        private const val KEY_CUSTOM_WALLPAPERS = "custom_wallpapers_json"

        private val GRADIENT_PRESETS = listOf(
            Pair(0xFF1E1B4BL, 0xFF312E81L),
            Pair(0xFF0F172AL, 0xFF1E293BL),
            Pair(0xFF064E3BL, 0xFF022C22L),
            Pair(0xFF451A03L, 0xFF1C1917L),
            Pair(0xFF701A75L, 0xFF4C0519L),
            Pair(0xFF172554L, 0xFF0F172AL),
            Pair(0xFF312E81L, 0xFF1E1B4BL),
            Pair(0xFF14532DL, 0xFF064E3BL)
        )
    }
}
