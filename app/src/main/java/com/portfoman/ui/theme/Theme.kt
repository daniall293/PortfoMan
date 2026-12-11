package com.portfoman.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

data class AppPalette(val id: String, val title: String, val primary: Color, val secondary: Color, val dark: Boolean)

val palettes = listOf(
    AppPalette("emerald", "زمردی", Color(0xFF087F65), Color(0xFF5CB89C), false),
    AppPalette("ocean", "اقیانوسی", Color(0xFF1769AA), Color(0xFF55A6D9), false),
    AppPalette("violet", "بنفش", Color(0xFF7652B5), Color(0xFFAB91D4), false),
    AppPalette("rose", "رزگلد", Color(0xFFB64D70), Color(0xFFE29AAE), false),
    AppPalette("amber", "کهربایی", Color(0xFF9A6410), Color(0xFFD5A448), false),
    AppPalette("midnight", "نیمه‌شب", Color(0xFF58C5A6), Color(0xFF83A7C9), true)
)

fun paletteById(id: String): AppPalette = palettes.firstOrNull { it.id == id } ?: palettes.first()
fun colorScheme(palette: AppPalette): ColorScheme = if (palette.dark) {
    darkColorScheme(primary = palette.primary, secondary = palette.secondary, background = Color(0xFF101416), surface = Color(0xFF192124), surfaceVariant = Color(0xFF263237))
} else {
    lightColorScheme(primary = palette.primary, secondary = palette.secondary, background = Color(0xFFF5F7F7), surface = Color(0xFFFFFFFF), surfaceVariant = Color(0xFFE8EFED))
}
