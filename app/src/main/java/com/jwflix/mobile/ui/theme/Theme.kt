package com.jwflix.mobile.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.jwflix.mobile.R

/** As cores de um tema. Os quatro temas são os mesmos do JWFlix de PC. */
@Immutable
data class Palette(
    val id: String,
    val label: String,
    val background: Color,
    val surface: Color,
    val surfaceHigh: Color,
    val line: Color,
    val text: Color,
    val soft: Color,
    val accent: Color,
    val accentLight: Color,
    val onAccent: Color = Color.White,
    val error: Color = Color(0xFFFFA99B),
)

val Palettes = listOf(
    Palette(
        "azul", "Azul", Color(0xFF08101F), Color(0xFF101B30), Color(0xFF192743), Color(0xFF273858),
        Color(0xFFF0F4FB), Color(0xFF9DABC4), Color(0xFF2467EB), Color(0xFF62A5FF),
    ),
    Palette(
        "roxo", "Roxo", Color(0xFF110B1E), Color(0xFF1C1430), Color(0xFF291E44), Color(0xFF3B2D5E),
        Color(0xFFF5F1FB), Color(0xFFAFA3C8), Color(0xFF7C42E8), Color(0xFFB58CFF),
    ),
    Palette(
        "verde", "Verde", Color(0xFF071512), Color(0xFF0F221D), Color(0xFF17312A), Color(0xFF25463D),
        Color(0xFFEFF8F5), Color(0xFF9BB8AF), Color(0xFF0B7D5F), Color(0xFF3FD6A8),
    ),
    Palette(
        "dourado", "Dourado", Color(0xFF12100C), Color(0xFF1E1B15), Color(0xFF2C271D), Color(0xFF40392A),
        Color(0xFFF8F4EA), Color(0xFFB9AF9A), Color(0xFFE6AD3C), Color(0xFFF5C866), Color(0xFF1D1605),
    ),
)

fun paletteOf(id: String): Palette = Palettes.firstOrNull { it.id == id } ?: Palettes.first()

private val Bricolage = FontFamily(
    Font(R.font.bricolage_600, FontWeight.SemiBold),
    Font(R.font.bricolage_700, FontWeight.Bold),
    Font(R.font.bricolage_800, FontWeight.ExtraBold),
)
private val Figtree = FontFamily(
    Font(R.font.figtree_400, FontWeight.Normal),
    Font(R.font.figtree_500, FontWeight.Medium),
    Font(R.font.figtree_600, FontWeight.SemiBold),
    Font(R.font.figtree_700, FontWeight.Bold),
)

object Type {
    val hero = TextStyle(fontFamily = Bricolage, fontWeight = FontWeight.ExtraBold, fontSize = 32.sp, lineHeight = 34.sp, letterSpacing = (-0.6).sp)
    val screen = TextStyle(fontFamily = Bricolage, fontWeight = FontWeight.ExtraBold, fontSize = 30.sp, lineHeight = 34.sp, letterSpacing = (-0.6).sp)
    val section = TextStyle(fontFamily = Bricolage, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 24.sp, letterSpacing = (-0.2).sp)
    val item = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 19.sp)
    val body = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp)
    val label = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 18.sp)
    val small = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 17.sp)
    val tiny = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, lineHeight = 14.sp)
}

val LocalPalette = staticCompositionLocalOf { Palettes.first() }

/** Atalho: `palette.accent` em qualquer composable. */
val palette: Palette
    @Composable get() = LocalPalette.current

@Composable
fun JWFlixTheme(themeId: String, content: @Composable () -> Unit) {
    val colors = paletteOf(themeId)
    CompositionLocalProvider(LocalPalette provides colors) {
        MaterialTheme(
            colorScheme = darkColorScheme(
                primary = colors.accentLight,
                onPrimary = colors.onAccent,
                background = colors.background,
                onBackground = colors.text,
                surface = colors.surface,
                onSurface = colors.text,
                surfaceContainerLow = colors.surface,
                surfaceContainerHigh = colors.surfaceHigh,
                onSurfaceVariant = colors.soft,
                outline = colors.line,
                error = colors.error,
            ),
            content = content,
        )
    }
}
