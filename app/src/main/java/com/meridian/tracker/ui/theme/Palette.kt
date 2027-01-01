package com.meridian.tracker.ui.theme

import androidx.compose.ui.graphics.Color

/** One complete set of Meridian colours. */
class Palette(
    val dark: Boolean,
    val bg: Color,
    val surface: Color,
    val surface2: Color,
    val stroke: Color,
    val hairline: Color,
    val text: Color,
    val muted: Color,
    val faint: Color,
    val accent: Color,
    val accentDim: Color,
    val onAccent: Color,
    val danger: Color,
    val bar: Color,
    /** Bars and lines in charts. A touch livelier than [accent], which has to work for small text. */
    val chart: Color,
    /** Tint for the "selected" container in pickers and dialogs. */
    val accentContainer: Color,
    /** The pine hill behind the Record hero, the streak card and selected chips, and text on it. */
    val pine: Color,
    val onPine: Color,
    val onPineMuted: Color,
    val contour: Color,
    /** Sun yellow: the one main action on a screen, and highlights on pine. */
    val sun: Color,
    val onSun: Color,
    /** Ember: effort, heart rate and your route on the map. */
    val ember: Color,
    val emberSoft: Color,
    val route: Color,
    /** Behind the hard part of a guided workout. Dark enough for white text in both themes. */
    val push: Color = Color(0xFFB8410F),
)

/** The trail at night: deep forest greens, lit by the same sun yellow. */
val DarkPalette = Palette(
    dark = true,
    bg = Color(0xFF0D1613),
    surface = Color(0xFF16211D),
    surface2 = Color(0xFF22312B),
    stroke = Color(0xFF3A4F45),
    hairline = Color(0xFF293831),
    text = Color(0xFFF0F5EC),
    muted = Color(0xFFA3B6AB),
    faint = Color(0xFF83978C),
    accent = Color(0xFF3DB58C),
    accentDim = Color(0xFF2A7A5E),
    onAccent = Color(0xFF0D1613),
    danger = Color(0xFFFF8585),
    bar = Color(0xFF245E4B),
    chart = Color(0xFF2FA37C),
    accentContainer = Color(0xFF1A4A3A),
    pine = Color(0xFF1A4A3A),
    onPine = Color(0xFFF3F8EF),
    onPineMuted = Color(0xFFCFE2D7),
    contour = Color(0xFF2F6A55),
    sun = Color(0xFFFFDA57),
    onSun = Color(0xFF12231C),
    ember = Color(0xFFFF9A6B),
    emberSoft = Color(0xFF3A2318),
    route = Color(0xFFF0733A),
)

/** A trail map in morning sun. */
val LightPalette = Palette(
    dark = false,
    bg = Color(0xFFF0F4EC),
    surface = Color(0xFFFFFFFF),
    surface2 = Color(0xFFE4EBDF),
    stroke = Color(0xFFC3D0BF),
    hairline = Color(0xFFDAE3D6),
    text = Color(0xFF12231C),
    muted = Color(0xFF4C5E54),
    faint = Color(0xFF66786D),
    accent = Color(0xFF0E6B4D),
    accentDim = Color(0xFF5FA88C),
    onAccent = Color(0xFFFFFFFF),
    danger = Color(0xFFB3261E),
    bar = Color(0xFF9CCDB9),
    chart = Color(0xFF12805C),
    accentContainer = Color(0xFFD3E8DC),
    pine = Color(0xFF17503E),
    onPine = Color(0xFFF3F8EF),
    onPineMuted = Color(0xFFCFE2D7),
    contour = Color(0xFF2E6F59),
    sun = Color(0xFFFFD23F),
    onSun = Color(0xFF12231C),
    ember = Color(0xFFB8410F),
    emberSoft = Color(0xFFFBE6DB),
    route = Color(0xFFCF4F17),
)

/** What the athlete picked in Settings. */
enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark");

    fun resolve(systemDark: Boolean): Palette = when (this) {
        SYSTEM -> if (systemDark) DarkPalette else LightPalette
        LIGHT -> LightPalette
        DARK -> DarkPalette
    }
}
