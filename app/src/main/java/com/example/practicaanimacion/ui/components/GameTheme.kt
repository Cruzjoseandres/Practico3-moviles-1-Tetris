package com.example.practicaanimacion.ui.components

import android.graphics.Color

object GameTheme {
    val names = listOf("Neon Cyber", "Retro GameBoy", "Vaporwave", "Matrix")
    private val backgrounds = listOf("#0f111a", "#0f380f", "#24143e", "#020e06")
    private val palettes = listOf(
        listOf("#ff1744", "#00ff88", "#486bff", "#ffe600", "#ed44ff", "#00e5ff", "#ff9800"),
        listOf("#9bbc0f", "#8bac0f", "#306230", "#cadc80"),
        listOf("#ff71ce", "#01cdfe", "#05ffa1", "#b967ff", "#fffb96"),
        listOf("#00ff41", "#008f11", "#76ff8a", "#38bf55")
    ).map { palette -> palette.map(Color::parseColor) }
    fun background(theme: Int): Int = Color.parseColor(backgrounds[theme.coerceIn(0, 3)])
    fun swatches(theme: Int): List<Int> = palettes[theme.coerceIn(0, 3)]
    fun color(original: Int, theme: Int): Int {
        val palette = palettes[theme.coerceIn(0, 3)]
        return palette[(original.toLong() and 0xffffff).rem(palette.size).toInt()]
    }
}
