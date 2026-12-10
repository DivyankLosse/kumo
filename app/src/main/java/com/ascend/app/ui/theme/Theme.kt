package com.ascend.app.ui.theme

import android.provider.Settings
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ascend.app.R
import com.ascend.app.data.prefs.ThemeMode
import com.ascend.app.domain.Category

/** "Bold Sunrise" palette (DESIGN.md §2). Names kept from v1.0 so existing screens keep compiling. */
object Palette {
    val Ink = Color(0xFF0E1222)
    val Ink1 = Color(0xFF151A2D)
    val Ink2 = Color(0xFF1C2238)
    val Ink3 = Color(0xFF252C46)
    val Ink4 = Color(0xFF2F3755)
    val Cream = Color(0xFFFBF7EF)
    val Cream1 = Color(0xFFF4EEE2)
    val Cream2 = Color(0xFFEEE6D6)
    val Cream3 = Color(0xFFE7DDCA)
    val Cream4 = Color(0xFFDFD3BD)
    val Butter = Color(0xFFFFC93C)
    val ButterPale = Color(0xFFFFE7A3)
    val Sky = Color(0xFF8FB4FF)
    val DeepSky = Color(0xFF5E8BF0)
    val Blush = Color(0xFFFF9A7A)
    val Sage = Color(0xFF5AD3B4)
    val Lilac = Color(0xFFC2A8FF)
    val Peach = Color(0xFFFFB27A)
    val MoneyUp = Color(0xFF5AD39A)
    val MoneyDown = Color(0xFFFF8A80)
}

private val DarkScheme = darkColorScheme(
    primary = Palette.Butter, onPrimary = Color(0xFF2A1F00),
    primaryContainer = Color(0xFF3D3108), onPrimaryContainer = Color(0xFFFFE7A3),
    secondary = Palette.Sky, onSecondary = Color(0xFF0A2556),
    secondaryContainer = Color(0xFF1D3466), onSecondaryContainer = Color(0xFFD9E4FF),
    tertiary = Palette.Blush, onTertiary = Color(0xFF4A1405),
    tertiaryContainer = Color(0xFF5E2414), onTertiaryContainer = Color(0xFFFFDBD0),
    background = Palette.Ink, onBackground = Color(0xFFEEF0F8),
    surface = Palette.Ink, onSurface = Color(0xFFEEF0F8),
    surfaceVariant = Palette.Ink3, onSurfaceVariant = Color(0xFFB7C0D8),
    surfaceContainerLowest = Color(0xFF0A0D19), surfaceContainerLow = Palette.Ink1,
    surfaceContainer = Palette.Ink2, surfaceContainerHigh = Palette.Ink3, surfaceContainerHighest = Palette.Ink4,
    outline = Color(0xFF5B6585), outlineVariant = Color(0xFF2E3655),
    error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
    inverseSurface = Palette.Cream, inverseOnSurface = Palette.Ink, inversePrimary = Color(0xFF8A6100),
)

private val LightScheme = lightColorScheme(
    primary = Color(0xFF8A6100), onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE08A), onPrimaryContainer = Color(0xFF2A1F00),
    secondary = Color(0xFF2F5BB8), onSecondary = Color.White,
    secondaryContainer = Color(0xFFD9E4FF), onSecondaryContainer = Color(0xFF0A2556),
    tertiary = Color(0xFFB4452A), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFDBD0), onTertiaryContainer = Color(0xFF3B0D02),
    background = Palette.Cream, onBackground = Color(0xFF1D1B16),
    surface = Palette.Cream, onSurface = Color(0xFF1D1B16),
    surfaceVariant = Palette.Cream3, onSurfaceVariant = Color(0xFF4E4839),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Palette.Cream1,
    surfaceContainer = Palette.Cream2, surfaceContainerHigh = Palette.Cream3, surfaceContainerHighest = Palette.Cream4,
    outline = Color(0xFF80786A), outlineVariant = Color(0xFFD3C8B3),
    error = Color(0xFFB3261E), onError = Color.White,
    inverseSurface = Palette.Ink, inverseOnSurface = Palette.Cream, inversePrimary = Palette.Butter,
)

/** Domain hues: small marks only (icons, capsules, chart series). Light mode uses deeper tones for contrast. */
@Immutable
data class CategoryColors(val dark: Boolean) {
    fun of(c: Category): Color = when (c) {
        Category.CAREER -> if (dark) Palette.Sky else Color(0xFF2F5BB8)
        Category.ACADEMICS -> if (dark) Palette.Butter else Color(0xFF8A6100)
        Category.FITNESS -> if (dark) Palette.Blush else Color(0xFFB4452A)
        Category.HEALTH -> if (dark) Palette.Sage else Color(0xFF1F7A63)
        Category.POSTURE -> if (dark) Color(0xFF7FD8E8) else Color(0xFF14707F)
        Category.GROOMING -> if (dark) Palette.Peach else Color(0xFF9A4C10)
        Category.COMMUNICATION -> if (dark) Palette.Lilac else Color(0xFF5B3FB0)
        Category.SOCIAL -> if (dark) Color(0xFFFF9CCB) else Color(0xFF9C2F68)
        Category.COLLEGE -> if (dark) Color(0xFF8C95AE) else Color(0xFF5E6680)
        Category.COMMUTE -> if (dark) Color(0xFF8C95AE) else Color(0xFF5E6680)
        Category.PERSONAL -> if (dark) Color(0xFFE6D3B3) else Color(0xFF6B5634)
    }
    val moneyUp: Color get() = if (dark) Palette.MoneyUp else Color(0xFF1F7A4C)
    val moneyDown: Color get() = if (dark) Palette.MoneyDown else Color(0xFFB3261E)
}

val LocalCategoryColors = staticCompositionLocalOf { CategoryColors(true) }
val LocalIsDark = staticCompositionLocalOf { true }
val LocalReduceMotion = staticCompositionLocalOf { false }

private fun variable(res: Int, weight: Int) = Font(
    res, weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

/** Bundled OFL variable fonts (licenses in assets/licenses), so they work offline on every device. */
val DisplayFamily = FontFamily(
    variable(R.font.bricolage_grotesque, 500), variable(R.font.bricolage_grotesque, 600),
    variable(R.font.bricolage_grotesque, 700), variable(R.font.bricolage_grotesque, 800),
)
val BodyFamily = FontFamily(
    variable(R.font.figtree, 400), variable(R.font.figtree, 500),
    variable(R.font.figtree, 600), variable(R.font.figtree, 700),
)

private const val Tnum = "tnum"

val AscendTypography = Typography(
    displayLarge = TextStyle(fontFamily = DisplayFamily, fontWeight = FontWeight.ExtraBold, fontSize = 56.sp, lineHeight = 58.sp, letterSpacing = (-1.6).sp, fontFeatureSettings = Tnum),
    displayMedium = TextStyle(fontFamily = DisplayFamily, fontWeight = FontWeight.Bold, fontSize = 44.sp, lineHeight = 48.sp, letterSpacing = (-1.2).sp, fontFeatureSettings = Tnum),
    displaySmall = TextStyle(fontFamily = DisplayFamily, fontWeight = FontWeight.Bold, fontSize = 34.sp, lineHeight = 38.sp, letterSpacing = (-0.8).sp, fontFeatureSettings = Tnum),
    headlineLarge = TextStyle(fontFamily = DisplayFamily, fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 34.sp, letterSpacing = (-0.6).sp),
    headlineMedium = TextStyle(fontFamily = DisplayFamily, fontWeight = FontWeight.SemiBold, fontSize = 26.sp, lineHeight = 30.sp, letterSpacing = (-0.4).sp),
    headlineSmall = TextStyle(fontFamily = DisplayFamily, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 28.sp, letterSpacing = (-0.2).sp),
    titleLarge = TextStyle(fontFamily = DisplayFamily, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 28.sp, letterSpacing = (-0.2).sp),
    titleMedium = TextStyle(fontFamily = BodyFamily, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    titleSmall = TextStyle(fontFamily = BodyFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontFamily = BodyFamily, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = BodyFamily, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = BodyFamily, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontFamily = BodyFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp, fontFeatureSettings = Tnum),
    labelMedium = TextStyle(fontFamily = BodyFamily, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 18.sp, fontFeatureSettings = Tnum),
    labelSmall = TextStyle(fontFamily = BodyFamily, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 16.sp, fontFeatureSettings = Tnum),
)

/** Radius scale 12 / 20 / 32 / full (DESIGN.md §4). */
val AscendShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

/**
 * Local spring tokens for hand-written animations. Component motion comes from the theme's
 * expressive MotionScheme; reduce-motion collapses everything here to an instant snap.
 */
object Motion {
    fun <T> snappy(reduce: Boolean): AnimationSpec<T> = if (reduce) snap() else spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMedium)
    fun <T> gentle(reduce: Boolean): AnimationSpec<T> = if (reduce) snap() else spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessLow)
    fun <T> bouncy(reduce: Boolean): AnimationSpec<T> = if (reduce) snap() else spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMediumLow)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AscendTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    val context = LocalContext.current
    val reduceMotion = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    CompositionLocalProvider(
        LocalCategoryColors provides CategoryColors(dark),
        LocalIsDark provides dark,
        LocalReduceMotion provides reduceMotion,
    ) {
        MaterialExpressiveTheme(
            colorScheme = if (dark) DarkScheme else LightScheme,
            motionScheme = if (reduceMotion) MotionScheme.standard() else MotionScheme.expressive(),
            typography = AscendTypography,
            shapes = AscendShapes,
            content = content,
        )
    }
}
