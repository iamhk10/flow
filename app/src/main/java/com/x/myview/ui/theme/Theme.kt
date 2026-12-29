package com.x.myview.ui.theme

import android.app.Activity
import android.graphics.Typeface
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Typography
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import androidx.core.view.WindowCompat
import com.x.myview.data.AppLook
import com.x.myview.data.healthLike
import com.x.myview.data.AppSettings
import com.x.myview.data.DesignStyle
import com.x.myview.data.DisplayFont
import com.x.myview.data.FontOption
import com.x.myview.data.ThemeMode

class AccentOption(val name: String, val color: Color)

val ACCENTS = listOf(
    AccentOption("Violet", Color(0xFFB69CFF)),
    AccentOption("Pink", Color(0xFFFF6FB5)),
    AccentOption("Blue", Color(0xFF6EA8FF)),
    AccentOption("Teal", Color(0xFF3DD6C6)),
    AccentOption("Green", Color(0xFF7BDC8A)),
    AccentOption("Orange", Color(0xFFFFA14A)),
    AccentOption("Red", Color(0xFFFF6B6B)),
    AccentOption("Gold", Color(0xFFFFC24A)),
    AccentOption("Indigo", Color(0xFF8C9EFF)),
    AccentOption("Silver", Color(0xFFC9CCD8)),
)

/** Colours a habit or exercise can use. Stored as an index. */
val ITEM_COLORS = listOf(
    Color(0xFFB69CFF), Color(0xFFFF6FB5), Color(0xFF6EA8FF), Color(0xFF3DD6C6),
    Color(0xFF7BDC8A), Color(0xFFFFC24A), Color(0xFFFF8A4A), Color(0xFFFF6B6B),
)

fun itemColor(index: Int): Color = ITEM_COLORS[index.coerceIn(0, ITEM_COLORS.lastIndex)]

val WaterBlue = Color(0xFF4DB8FF)
val FireOrange = Color(0xFFFF9A3D)
val StepsTeal = Color(0xFF3DD6C6)

/** The one accent of the Bento look: Electric Indigo, used for the main action and active states only. */
val ElectricIndigo = Color(0xFF6366F1)

/** Vitality look: one warm orange accent, a green for "go", and a ring colour for each daily number. */
val VitalityOrange: Color get() = ThemeState.accent // the main accent of the chosen design
val VitalityGreen = Color(0xFF3F8F5F)
val VitalityAmber = Color(0xFFC98A1B)
val VitalityRed = Color(0xFFB5443A)
val VitalityBlue = Color(0xFF4A6FA5)
val VitalityViolet = Color(0xFF6C5FA7)

/** Nothing look: light almond paper, near-black ink, one red accent. */
val NothingRed: Color get() = ThemeState.accent
val NothingInk = Color(0xFF1B1A17)
val AlmondPage = Color(0xFFF1E7D5)
val AlmondCard = Color(0xFFFBF7EE)
val AlmondLine = Color(0xFFDCCFB6)

/** The hero panels (profile, update pop-up, share): ink for Nothing, a rich accent gradient for the other designs. */
fun nothingHeroBrush(): androidx.compose.ui.graphics.Brush =
    androidx.compose.ui.graphics.Brush.linearGradient(listOf(ThemeState.heroA, ThemeState.heroB))

/** The colours that many screens read directly. FlowTheme updates them when the design or mode changes. */
object ThemeState {
    var accent by mutableStateOf(Color(0xFFD71921))
    var heroA by mutableStateOf(Color(0xFF1B1A17))
    var heroB by mutableStateOf(Color(0xFF2E2B26))
}

enum class NavMark { DOT, PILL, NONE }

/** Everything that makes one phone maker's look different from another. */
class DesignSpec(
    val style: DesignStyle,
    val blurb: String,
    val accentLight: Color,
    val accentDark: Color,
    val cardRadius: Dp,
    val border: Boolean,
    val navRadius: Dp,
    val navMark: NavMark,
    val lightBg: Color,
    val lightCard: Color,
    val lightLine: Color,
    val lightInk: Color,
    val lightMuted: Color,
    val darkBg: Color,
    val darkCard: Color,
    val darkLine: Color,
    val darkInk: Color,
    val darkMuted: Color,
    val heroA: Color,
    val heroB: Color,
)

fun designSpec(style: DesignStyle): DesignSpec = when (style) {
    DesignStyle.NOTHING -> DesignSpec(
        style, "Almond paper, ink black and one red accent. Thin outlines and round dots.",
        Color(0xFFD71921), Color(0xFFFF3B43), 28.dp, true, 26.dp, NavMark.DOT,
        AlmondPage, AlmondCard, AlmondLine, NothingInk, Color(0xFF6B6558),
        Color(0xFF0A0A0A), Color(0xFF161616), Color(0xFF2A2A2A), Color(0xFFF4F1EA), Color(0xFFA9A59B),
        Color(0xFF1B1A17), Color(0xFF2E2B26),
    )
    DesignStyle.APPLE -> DesignSpec(
        style, "iOS style: grouped grey sheet, white cards, system blue, soft rounded corners.",
        Color(0xFF007AFF), Color(0xFF0A84FF), 20.dp, false, 22.dp, NavMark.NONE,
        Color(0xFFF2F2F7), Color.White, Color(0xFFE5E5EA), Color(0xFF000000), Color(0xFF6C6C70),
        Color(0xFF000000), Color(0xFF1C1C1E), Color(0xFF38383A), Color.White, Color(0xFF98989F),
        Color(0xFF0A84FF), Color(0xFF5E5CE6),
    )
    DesignStyle.SAMSUNG -> DesignSpec(
        style, "One UI style: big round cards, calm light grey, clear blue, pill highlight on the bar.",
        Color(0xFF0381FE), Color(0xFF3E91FF), 32.dp, false, 30.dp, NavMark.PILL,
        Color(0xFFF3F3F3), Color.White, Color(0xFFE3E3E3), Color(0xFF111111), Color(0xFF6A6A6A),
        Color(0xFF000000), Color(0xFF1D1D1F), Color(0xFF2E2E30), Color(0xFFF2F2F2), Color(0xFF9A9A9E),
        Color(0xFF1F6FFF), Color(0xFF0A4FD0),
    )
    DesignStyle.HUAWEI -> DesignSpec(
        style, "HarmonyOS style: cool light grey, flat white cards, Huawei blue, clean tight corners.",
        Color(0xFF0A59F7), Color(0xFF3D82FF), 24.dp, false, 16.dp, NavMark.NONE,
        Color(0xFFF1F3F5), Color.White, Color(0xFFE1E5EA), Color(0xFF182431), Color(0xFF5E6B79),
        Color(0xFF000000), Color(0xFF1C1C1E), Color(0xFF2C2C2E), Color(0xFFE6EAF0), Color(0xFF8E98A5),
        Color(0xFF0A59F7), Color(0xFF3D82FF),
    )
    DesignStyle.OPPO -> DesignSpec(
        style, "ColorOS style: warm soft white, fresh green accent, smooth round shapes.",
        Color(0xFF00A86B), Color(0xFF2FD98A), 26.dp, false, 28.dp, NavMark.DOT,
        Color(0xFFF4F5F3), Color.White, Color(0xFFE4E7E2), Color(0xFF1A1C1A), Color(0xFF686D68),
        Color(0xFF0B0D0B), Color(0xFF181B18), Color(0xFF2A2E2A), Color(0xFFEEF2EE), Color(0xFF9AA39A),
        Color(0xFF00A86B), Color(0xFF007F52),
    )
}

val LocalDesign = staticCompositionLocalOf { designSpec(DesignStyle.NOTHING) }

val LocalIsDark = staticCompositionLocalOf { true }

/** Which overall look is active (cards, background and titles change with it). */
val LocalLook = staticCompositionLocalOf { AppLook.MIDNIGHT }

/** Brushed-silver edge colour and the deep violet used by the Midnight look. */
val Silver = Color(0xFFDADDE9)
val DeepViolet = Color(0xFF241257)

/** Fonts for a few special places (Android ships them all, nothing is downloaded). */
val ScriptFont: FontFamily = FontFamily(Typeface.create("serif", Typeface.BOLD_ITALIC))
val QuoteFont: FontFamily = FontFamily(Typeface.create("serif", Typeface.ITALIC))
val NumberFont: FontFamily = FontFamily(Typeface.create("sans-serif", Typeface.BOLD))
val BlackFont: FontFamily = FontFamily(Typeface.create("sans-serif-black", Typeface.NORMAL))

/** Big numbers use the condensed font, except in the Bento look which keeps one clean sans-serif. */
@Composable
fun statFont(): FontFamily? = if (LocalLook.current == AppLook.BENTO || LocalLook.current.healthLike) null else NumberFont

/** Whether taps give a small vibration (a setting). */
val LocalHapticsOn = staticCompositionLocalOf { true }

/** Font families that every Android phone already has. */
fun fontFamilyFor(option: FontOption): FontFamily = when (option) {
    FontOption.DEFAULT -> FontFamily.Default
    FontOption.SERIF -> FontFamily.Serif
}

fun displayFamilyFor(option: DisplayFont, text: FontFamily): FontFamily = when (option) {
    DisplayFont.BLACK -> BlackFont
    DisplayFont.SERIF -> FontFamily(Typeface.create("serif", Typeface.BOLD))
}

/**
 * Material typography with the chosen fonts and size scale. Big headings and the larger titles use the
 * display font, everything else the body font.
 */
private fun buildTypography(text: FontFamily, display: FontFamily, scale: Float, tabular: Boolean = false): Typography {
    val base = Typography()
    fun TextStyle.styled(bold: Boolean = false, family: FontFamily = text): TextStyle = copy(
        fontFamily = family,
        fontFeatureSettings = if (tabular) "tnum" else fontFeatureSettings,
        fontSize = fontSize * scale,
        lineHeight = lineHeight * scale,
        fontWeight = if (bold) FontWeight.Bold else fontWeight,
        letterSpacing = if (bold) (-0.4).sp else letterSpacing,
    )
    return Typography(
        displayLarge = base.displayLarge.styled(true, display),
        displayMedium = base.displayMedium.styled(true, display),
        displaySmall = base.displaySmall.styled(true, display),
        headlineLarge = base.headlineLarge.styled(true, display),
        headlineMedium = base.headlineMedium.styled(true, display),
        headlineSmall = base.headlineSmall.styled(true, display),
        titleLarge = base.titleLarge.styled(false, display),
        titleMedium = base.titleMedium.styled(false, display),
        titleSmall = base.titleSmall.styled(),
        bodyLarge = base.bodyLarge.styled(),
        bodyMedium = base.bodyMedium.styled(),
        bodySmall = base.bodySmall.styled(),
        labelLarge = base.labelLarge.styled(),
        labelMedium = base.labelMedium.styled(),
        labelSmall = base.labelSmall.styled(),
    )
}
val LocalGlass = staticCompositionLocalOf { false }

/** Height of the floating nav bar plus margins, so scrolling lists can leave room under them. */
val LocalBottomInset = staticCompositionLocalOf { 0.dp }

fun onColorFor(c: Color): Color = if (c.luminance() > 0.5f) Color(0xFF1B1530) else Color.White

private fun tuneAccent(seed: Color, dark: Boolean): Color {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(seed.toArgb(), hsl)
    if (hsl[1] > 0.12f) hsl[1] = hsl[1].coerceIn(0.35f, 0.95f)
    hsl[2] = if (dark) hsl[2].coerceIn(0.62f, 0.78f) else hsl[2].coerceIn(0.32f, 0.48f)
    return Color(ColorUtils.HSLToColor(hsl))
}

/** Google Health style: soft blue Material tones, tinted hero area, white cards on a pale sheet. */
private fun buildHealthScheme(dark: Boolean, amoled: Boolean): ColorScheme {
    return if (dark) {
        val bg = if (amoled) Color.Black else Color(0xFF101418)
        darkColorScheme(
            primary = Color(0xFFA8C7FA),
            onPrimary = Color(0xFF062E6F),
            primaryContainer = Color(0xFF2D4F7C),
            onPrimaryContainer = Color(0xFFD3E3FD),
            secondary = Color(0xFF4FD8C9),
            onSecondary = Color(0xFF003732),
            secondaryContainer = Color(0xFF0B3B35),
            onSecondaryContainer = Color(0xFFC7EFE8),
            tertiary = Color(0xFFD0BCFF),
            onTertiary = Color(0xFF381E72),
            tertiaryContainer = Color(0xFF352B52),
            onTertiaryContainer = Color(0xFFE8DEF8),
            background = bg,
            onBackground = Color(0xFFE3E3E3),
            surface = bg,
            onSurface = Color(0xFFE3E3E3),
            surfaceVariant = Color(0xFF2B3036),
            onSurfaceVariant = Color(0xFFC4C7C5),
            surfaceTint = Color(0xFFA8C7FA),
            outline = Color(0xFF8E918F),
            outlineVariant = Color(0xFF2B3036),
            surfaceContainerLowest = Color(0xFF0B0E12),
            surfaceContainerLow = Color(0xFF181C21),
            surfaceContainer = Color(0xFF1B2026),
            surfaceContainerHigh = Color(0xFF1B1F24),
            surfaceContainerHighest = Color(0xFF262B31),
            error = Color(0xFFF2B8B5),
        )
    } else {
        lightColorScheme(
            primary = Color(0xFF0B57D0),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFD3E3FD),
            onPrimaryContainer = Color(0xFF001D35),
            secondary = Color(0xFF00897B),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFC7EFE8),
            onSecondaryContainer = Color(0xFF00201C),
            tertiary = Color(0xFF6750A4),
            onTertiary = Color.White,
            tertiaryContainer = Color(0xFFE8DEF8),
            onTertiaryContainer = Color(0xFF1D192B),
            background = Color(0xFFF8FAFD),
            onBackground = Color(0xFF1F1F1F),
            surface = Color(0xFFF8FAFD),
            onSurface = Color(0xFF1F1F1F),
            surfaceVariant = Color(0xFFE1E3E1),
            onSurfaceVariant = Color(0xFF444746),
            surfaceTint = Color(0xFF0B57D0),
            outline = Color(0xFF747775),
            outlineVariant = Color(0xFFE1E3E1),
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = Color(0xFFF2F6FC),
            surfaceContainer = Color(0xFFF0F4F9),
            surfaceContainerHigh = Color(0xFFE9EEF6),
            surfaceContainerHighest = Color(0xFFDDE3EA),
            error = Color(0xFFB3261E),
        )
    }
}

/** The Apple, Samsung, Huawei and Oppo styles: the same structure, each with its own colours. */
private fun buildDesignScheme(dark: Boolean, amoled: Boolean, d: DesignSpec): ColorScheme {
    val accent = if (dark) d.accentDark else d.accentLight
    val bg = if (dark) (if (amoled) Color.Black else d.darkBg) else d.lightBg
    val card = if (dark) d.darkCard else d.lightCard
    val line = if (dark) d.darkLine else d.lightLine
    val ink = if (dark) d.darkInk else d.lightInk
    val muted = if (dark) d.darkMuted else d.lightMuted
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = accent,
        onPrimary = onColorFor(accent),
        primaryContainer = lerp(card, accent, if (dark) 0.30f else 0.16f),
        onPrimaryContainer = ink,
        secondary = if (dark) Color(0xFF7FC79B) else Color(0xFF2E9A55),
        onSecondary = if (dark) Color(0xFF002111) else Color.White,
        secondaryContainer = lerp(card, Color(0xFF34C759), if (dark) 0.28f else 0.16f),
        onSecondaryContainer = ink,
        tertiary = if (dark) Color(0xFFFFB340) else Color(0xFFE08A00),
        onTertiary = if (dark) Color(0xFF3A2A00) else Color.White,
        tertiaryContainer = lerp(card, Color(0xFFFF9500), if (dark) 0.28f else 0.16f),
        onTertiaryContainer = ink,
        background = bg,
        onBackground = ink,
        surface = bg,
        onSurface = ink,
        surfaceVariant = lerp(bg, ink, 0.07f),
        onSurfaceVariant = muted,
        surfaceTint = accent,
        outline = muted,
        outlineVariant = line,
        surfaceContainerLowest = card,
        surfaceContainerLow = lerp(bg, card, 0.5f),
        surfaceContainer = lerp(bg, card, 0.75f),
        surfaceContainerHigh = card,
        surfaceContainerHighest = lerp(card, ink, 0.07f),
        error = if (dark) Color(0xFFFFB4AB) else Color(0xFFD93025),
    )
}

/** Nothing look: light almond paper with off-white cards and ink text (dark: pure black with grey cards). Red accent. */
private fun buildVitalityScheme(dark: Boolean, amoled: Boolean): ColorScheme {
    val accent = NothingRed
    return if (dark) {
        val bg = if (amoled) Color.Black else Color(0xFF0A0A0A)
        val card = Color(0xFF161616)
        darkColorScheme(
            primary = Color(0xFFFF3B43),
            onPrimary = Color.White,
            primaryContainer = Color(0xFF4A0D10),
            onPrimaryContainer = Color(0xFFFFD9DA),
            secondary = Color(0xFF7FC79B),
            onSecondary = Color(0xFF002111),
            secondaryContainer = Color(0xFF123A24),
            onSecondaryContainer = Color(0xFFC4F2D4),
            tertiary = Color(0xFFE5B24A),
            onTertiary = Color(0xFF3A2A00),
            tertiaryContainer = Color(0xFF4A3A10),
            onTertiaryContainer = Color(0xFFFFE9B5),
            background = bg,
            onBackground = Color(0xFFF4F1EA),
            surface = bg,
            onSurface = Color(0xFFF4F1EA),
            surfaceVariant = Color(0xFF242424),
            onSurfaceVariant = Color(0xFFA9A59B),
            surfaceTint = accent,
            outline = Color(0xFF6E6A62),
            outlineVariant = Color(0xFF2A2A2A),
            surfaceContainerLowest = Color(0xFF050505),
            surfaceContainerLow = Color(0xFF101010),
            surfaceContainer = Color(0xFF131313),
            surfaceContainerHigh = card,
            surfaceContainerHighest = Color(0xFF202020),
            error = Color(0xFFFFB4AB),
        )
    } else {
        lightColorScheme(
            primary = NothingRed,
            onPrimary = Color.White,
            primaryContainer = Color(0xFFF7D6D2),
            onPrimaryContainer = Color(0xFF410004),
            secondary = Color(0xFF3F8F5F),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFD9EBDD),
            onSecondaryContainer = Color(0xFF00391A),
            tertiary = Color(0xFFC98A1B),
            onTertiary = Color.White,
            tertiaryContainer = Color(0xFFF4E2B8),
            onTertiaryContainer = Color(0xFF3F2C00),
            background = AlmondPage,
            onBackground = NothingInk,
            surface = AlmondPage,
            onSurface = NothingInk,
            surfaceVariant = Color(0xFFE6D9C2),
            onSurfaceVariant = Color(0xFF6B6558),
            surfaceTint = accent,
            outline = Color(0xFF9A907D),
            outlineVariant = AlmondLine,
            surfaceContainerLowest = Color(0xFFFFFCF6),
            surfaceContainerLow = Color(0xFFF7F0E2),
            surfaceContainer = Color(0xFFF5EDDD),
            surfaceContainerHigh = AlmondCard,
            surfaceContainerHighest = Color(0xFFEADFCA),
            error = Color(0xFFB3261E),
        )
    }
}

/** A soft pastel colour pair used for one area of the app (steps, workout, habits, water ...). */
class Tone(val container: Color, val accent: Color)

/** Pastel tones of the Health look: "teal" (steps), "orange" (workout), "purple" (habits, sleep), "blue" (water). */
@Composable
fun healthTone(name: String): Tone {
    val dark = LocalIsDark.current
    return when (name) {
        "teal" -> if (dark) Tone(Color(0xFF0B3B35), Color(0xFF4FD8C9)) else Tone(Color(0xFFC7EFE8), Color(0xFF00796B))
        "orange" -> if (dark) Tone(Color(0xFF4A2A0F), Color(0xFFFFB77C)) else Tone(Color(0xFFFFE0C2), Color(0xFFB3541E))
        "purple" -> if (dark) Tone(Color(0xFF352B52), Color(0xFFD0BCFF)) else Tone(Color(0xFFE8DEF8), Color(0xFF6750A4))
        else -> if (dark) Tone(Color(0xFF173A62), Color(0xFFA8C7FA)) else Tone(Color(0xFFD3E3FD), Color(0xFF0B57D0))
    }
}

/** The tinted area at the top of a Health tab. */
fun healthHeroColor(dark: Boolean): Color = if (dark) Color(0xFF0F2744) else Color(0xFFD3E3FD)

/** Bento look: charcoal background, slate cards, white text, a single Electric Indigo accent. */
private fun buildBentoScheme(dark: Boolean, amoled: Boolean): ColorScheme {
    val accent = ElectricIndigo
    return if (dark) {
        val bg = if (amoled) Color.Black else Color(0xFF0D0F12)
        val card = Color(0xFF16191F)
        val text = Color(0xFFF8FAFC)
        val muted = Color(0xFF94A3B8)
        darkColorScheme(
            primary = accent,
            onPrimary = Color.White,
            primaryContainer = lerp(card, accent, 0.30f),
            onPrimaryContainer = Color(0xFFE0E7FF),
            secondary = Color(0xFFA5B4FC),
            onSecondary = Color(0xFF111827),
            tertiary = Color(0xFFA5B4FC),
            background = bg,
            onBackground = text,
            surface = bg,
            onSurface = text,
            surfaceVariant = Color(0xFF1D2128),
            onSurfaceVariant = muted,
            surfaceTint = accent,
            outline = Color(0xFF64748B),
            outlineVariant = Color(0xFF262B33),
            surfaceContainerLowest = Color(0xFF0A0C0F),
            surfaceContainerLow = Color(0xFF12151A),
            surfaceContainer = Color(0xFF14171C),
            surfaceContainerHigh = card,
            surfaceContainerHighest = Color(0xFF1D2128),
            error = Color(0xFFFCA5A5),
        )
    } else {
        val bg = Color(0xFFF3F4F8)
        val text = Color(0xFF0F172A)
        lightColorScheme(
            primary = accent,
            onPrimary = Color.White,
            primaryContainer = Color(0xFFE0E7FF),
            onPrimaryContainer = Color(0xFF312E81),
            secondary = Color(0xFF4F46E5),
            onSecondary = Color.White,
            tertiary = Color(0xFF4F46E5),
            background = bg,
            onBackground = text,
            surface = bg,
            onSurface = text,
            surfaceVariant = Color(0xFFE8EAF0),
            onSurfaceVariant = Color(0xFF64748B),
            surfaceTint = accent,
            outline = Color(0xFF94A3B8),
            outlineVariant = Color(0xFFE2E5EC),
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = Color(0xFFFAFAFC),
            surfaceContainer = Color(0xFFF8F9FB),
            surfaceContainerHigh = Color.White,
            surfaceContainerHighest = Color(0xFFEEF0F5),
            error = Color(0xFFB3261E),
        )
    }
}

private fun buildScheme(seed: Color, dark: Boolean, amoled: Boolean, midnight: Boolean): ColorScheme {
    val accent = tuneAccent(seed, dark)
    return if (dark) {
        val bg = if (amoled) Color.Black else if (midnight) lerp(Color(0xFF07060C), accent, 0.045f) else lerp(Color(0xFF0B0B12), accent, 0.07f)
        val onSurface = Color(0xFFEDEAF3)
        darkColorScheme(
            primary = accent,
            onPrimary = onColorFor(accent),
            primaryContainer = lerp(bg, accent, 0.38f),
            onPrimaryContainer = lerp(accent, Color.White, 0.65f),
            secondary = lerp(accent, Color.White, 0.35f),
            onSecondary = onColorFor(lerp(accent, Color.White, 0.35f)),
            tertiary = lerp(accent, Color.White, 0.2f),
            background = bg,
            onBackground = onSurface,
            surface = bg,
            onSurface = onSurface,
            surfaceVariant = lerp(bg, Color.White, 0.09f),
            onSurfaceVariant = Color(0xFFB9B5C6),
            surfaceTint = accent,
            outline = Color(0xFF7F7A8E),
            outlineVariant = lerp(bg, Color.White, 0.16f),
            surfaceContainerLowest = lerp(bg, Color.Black, 0.3f),
            surfaceContainerLow = lerp(bg, Color.White, 0.03f),
            surfaceContainer = lerp(bg, Color.White, 0.06f),
            surfaceContainerHigh = lerp(bg, Color.White, 0.09f),
            surfaceContainerHighest = lerp(bg, Color.White, 0.12f),
            error = Color(0xFFFFB4AB),
        )
    } else {
        val bg = lerp(Color(0xFFF8F6FC), accent, 0.06f)
        val onSurface = Color(0xFF1A1823)
        lightColorScheme(
            primary = accent,
            onPrimary = onColorFor(accent),
            primaryContainer = lerp(bg, accent, 0.28f),
            onPrimaryContainer = lerp(accent, Color.Black, 0.6f),
            secondary = lerp(accent, Color.Black, 0.15f),
            onSecondary = onColorFor(lerp(accent, Color.Black, 0.15f)),
            tertiary = lerp(accent, Color.Black, 0.25f),
            background = bg,
            onBackground = onSurface,
            surface = bg,
            onSurface = onSurface,
            surfaceVariant = lerp(bg, Color.Black, 0.06f),
            onSurfaceVariant = Color(0xFF5B5768),
            surfaceTint = accent,
            outline = Color(0xFF8A8598),
            outlineVariant = lerp(bg, Color.Black, 0.14f),
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = lerp(bg, Color.White, 0.5f),
            surfaceContainer = lerp(bg, Color.Black, 0.03f),
            surfaceContainerHigh = lerp(bg, Color.Black, 0.06f),
            surfaceContainerHighest = lerp(bg, Color.Black, 0.09f),
            error = Color(0xFFB3261E),
        )
    }
}

private fun ColorScheme.toAmoled(): ColorScheme = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0A0A0A),
    surfaceContainer = Color(0xFF111111),
    surfaceContainerHigh = Color(0xFF181818),
    surfaceContainerHighest = Color(0xFF202020),
)

@Composable
fun FlowTheme(settings: AppSettings, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val dark = when (settings.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.AMOLED -> true
    }
    val amoled = settings.themeMode == ThemeMode.AMOLED
    val health = settings.look.healthLike
    val vitality = settings.look == AppLook.VITALITY
    val bento = settings.look == AppLook.BENTO
    val useWallpaper = settings.dynamicColor && !bento && !health && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val target = ACCENTS[settings.accentIndex.coerceIn(0, ACCENTS.lastIndex)].color
    val seed by animateColorAsState(target, tween(400), label = "accent")

    val scheme = if (useWallpaper) {
        val base = if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        if (amoled) base.toAmoled() else base
    } else {
        remember(seed, dark, amoled, settings.look, settings.design) {
            if (vitality) {
                if (settings.design == DesignStyle.NOTHING) buildVitalityScheme(dark, amoled)
                else buildDesignScheme(dark, amoled, designSpec(settings.design))
            }
            else if (health) buildHealthScheme(dark, amoled)
            else if (bento) buildBentoScheme(dark, amoled)
            else buildScheme(seed, dark, amoled, settings.look == AppLook.MIDNIGHT)
        }
    }

    // Screens read the accent and the hero colours straight from ThemeState, so keep it in step with the design.
    val design = designSpec(settings.design)
    remember(settings.design, dark) {
        ThemeState.accent = if (dark) design.accentDark else design.accentLight
        ThemeState.heroA = if (dark && settings.design == DesignStyle.NOTHING) Color(0xFF26231F) else design.heroA
        ThemeState.heroB = design.heroB
        0
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        DisposableEffect(dark) {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !dark
                controller.isAppearanceLightNavigationBars = !dark
            }
            onDispose { }
        }
    }

    val typography = remember(settings.fontOption, settings.displayFont, settings.textSize, bento, health) {
        val text = fontFamilyFor(settings.fontOption)
        // Bento keeps one clean sans-serif everywhere, with tabular (equal width) digits.
        val display = if (bento || health) text else displayFamilyFor(settings.displayFont, text)
        buildTypography(text, display, settings.textSize.scale, tabular = bento || health)
    }

    CompositionLocalProvider(
        LocalIsDark provides dark,
        LocalGlass provides settings.glass,
        LocalHapticsOn provides settings.haptics,
        LocalLook provides settings.look,
        LocalDesign provides design,
    ) {
        MaterialTheme(colorScheme = scheme, typography = typography) {
            // Text and icons outside a Surface default to black. Providing the content colour here
            // keeps every screen readable in light, dark, AMOLED and wallpaper-colour modes.
            CompositionLocalProvider(LocalContentColor provides scheme.onBackground, content = content)
        }
    }
}

@Composable
fun bottomInset(): Dp = LocalBottomInset.current
