package com.openminis.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File

// Accent: iOS blue, desaturated. [T-android-accent-blue-parity]
//
// Was a teal (#2E8B8B / #4DD9D9) that predated iOS settling on blue. The hue
// now comes from iOS Assets.xcassets/AccentColor.colorset (sRGB components
// r0.212 g0.525 b0.933 -> #3686EE light, r0.329 g0.565 b0.894 -> #5490E4 dark),
// but iOS's saturation (84% / 73%) read as glaring on Android's darker
// surfaces, so SATURATION is dialled back ~30% with hue and lightness kept:
//   light  #3686EE  S84% L57%  ->  #528AD2  S59% L57%
//   dark   #5490E4  S73% L61%  ->  #6A94CE  S51% L61%
//
// Lightness is deliberately NOT raised, which is the other way to "lighten".
// It would have softened dark mode further but pushed light-mode contrast on
// white from 3.62 to 2.62 — below WCAG AA's 4.5 for text. Desaturating keeps
// dark mode at 5.93 (passing) and leaves light mode where it was.
//
// Names keep the `Teal` prefix only to avoid churning 90+ call sites; the
// value is the contract, not the name.
private val TealPrimary = Color(0xFF528AD2)
private val TealOnPrimary = Color(0xFFFFFFFF)
private val TealPrimaryContainer = Color(0xFFB2DFDB)
private val TealOnPrimaryContainer = Color(0xFF00332F)
private val TealSecondary = Color(0xFF4A6360)
private val TealOnSecondary = Color(0xFFFFFFFF)
private val TealSecondaryContainer = Color(0xFFCCE8E4)
private val TealOnSecondaryContainer = Color(0xFF05201D)
private val TealTertiary = Color(0xFF46617A)
private val TealOnTertiary = Color(0xFFFFFFFF)
private val TealTertiaryContainer = Color(0xFFCDE5FF)
private val TealOnTertiaryContainer = Color(0xFF001D32)
private val TealBackground = Color(0xFFF5FAFA)
private val TealOnBackground = Color(0xFF171D1C)
private val TealSurface = Color(0xFFF5FAFA)
private val TealOnSurface = Color(0xFF171D1C)
private val TealSurfaceVariant = Color(0xFFDAE5E2)
private val TealOnSurfaceVariant = Color(0xFF3F4947)
private val TealOutline = Color(0xFF6F7977)

private val TealDarkPrimary = Color(0xFF6A94CE)
private val TealDarkOnPrimary = Color(0xFF003737)
private val TealDarkPrimaryContainer = Color(0xFF1A6B6B)
private val TealDarkOnPrimaryContainer = Color(0xFFB2DFDB)
private val TealDarkSecondary = Color(0xFFB1CCC8)
private val TealDarkOnSecondary = Color(0xFF1C3532)
private val TealDarkSecondaryContainer = Color(0xFF334B48)
private val TealDarkOnSecondaryContainer = Color(0xFFCCE8E4)
private val TealDarkBackground = Color(0xFF0E1514)
private val TealDarkOnBackground = Color(0xFFDEE4E2)
private val TealDarkSurface = Color(0xFF0E1514)
private val TealDarkOnSurface = Color(0xFFDEE4E2)
private val TealDarkSurfaceVariant = Color(0xFF3F4947)
private val TealDarkOnSurfaceVariant = Color(0xFFBEC9C6)
private val TealDarkOutline = Color(0xFF899390)

// Neutral grouped-card surfaces (iOS-style system-grouped background).
// Override Material3's tonal `surfaceContainer*` so cards don't pick up the
// teal primary tint.
// Light: page = #F2F2F7 gray, card = white
// Dark:  page = #000, card = #1C1C1E
private val NeutralGroupedBg = Color(0xFFF2F2F7)
private val NeutralGroupedCard = Color(0xFFFFFFFF)
private val NeutralGroupedCardElevated = Color(0xFFF7F7FA)
private val NeutralOutline = Color(0xFFD1D1D6)

private val NeutralDarkGroupedBg = Color(0xFF000000)
private val NeutralDarkGroupedCard = Color(0xFF1C1C1E)
private val NeutralDarkGroupedCardElevated = Color(0xFF2C2C2E)
private val NeutralDarkOutline = Color(0xFF38383A)

private val LightColorScheme = lightColorScheme(
    primary = TealPrimary,
    onPrimary = TealOnPrimary,
    primaryContainer = TealPrimaryContainer,
    onPrimaryContainer = TealOnPrimaryContainer,
    secondary = TealSecondary,
    onSecondary = TealOnSecondary,
    secondaryContainer = TealSecondaryContainer,
    onSecondaryContainer = TealOnSecondaryContainer,
    tertiary = TealTertiary,
    onTertiary = TealOnTertiary,
    tertiaryContainer = TealTertiaryContainer,
    onTertiaryContainer = TealOnTertiaryContainer,
    background = NeutralGroupedBg,
    onBackground = TealOnBackground,
    surface = NeutralGroupedBg,
    onSurface = TealOnSurface,
    surfaceVariant = NeutralGroupedCard,
    onSurfaceVariant = TealOnSurfaceVariant,
    surfaceContainerLowest = NeutralGroupedBg,
    surfaceContainerLow = NeutralGroupedCard,
    surfaceContainer = NeutralGroupedCard,
    surfaceContainerHigh = NeutralGroupedCardElevated,
    surfaceContainerHighest = NeutralGroupedCardElevated,
    outline = NeutralOutline,
    outlineVariant = NeutralOutline,
)

private val DarkColorScheme = darkColorScheme(
    primary = TealDarkPrimary,
    onPrimary = TealDarkOnPrimary,
    primaryContainer = TealDarkPrimaryContainer,
    onPrimaryContainer = TealDarkOnPrimaryContainer,
    secondary = TealDarkSecondary,
    onSecondary = TealDarkOnSecondary,
    secondaryContainer = TealDarkSecondaryContainer,
    onSecondaryContainer = TealDarkOnSecondaryContainer,
    background = NeutralDarkGroupedBg,
    onBackground = TealDarkOnBackground,
    surface = NeutralDarkGroupedBg,
    onSurface = TealDarkOnSurface,
    surfaceVariant = NeutralDarkGroupedCard,
    onSurfaceVariant = TealDarkOnSurfaceVariant,
    surfaceContainerLowest = NeutralDarkGroupedBg,
    surfaceContainerLow = NeutralDarkGroupedCard,
    surfaceContainer = NeutralDarkGroupedCard,
    surfaceContainerHigh = NeutralDarkGroupedCardElevated,
    surfaceContainerHighest = NeutralDarkGroupedCardElevated,
    outline = NeutralDarkOutline,
    outlineVariant = NeutralDarkOutline,
)

// App-wide FAB accent color (warm beige, matching iOS New Chat button).
// Reads from ChatPalette so it follows the in-app theme override (theme_mode pref),
// not android.isSystemInDarkTheme(), which only tracks the system setting.
@Composable
fun minisFabColor(): Color = LocalChatPalette.current.fabAccent

// App-wide shape system — larger corners for a modern, friendly feel
// DropdownMenu uses extraSmall, Dialog uses extraLarge, BottomSheet uses extraLarge
private val MinisShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),   // DropdownMenu, Tooltip, OutlinedTextField default
    small = RoundedCornerShape(12.dp),        // Chip, TextField
    medium = RoundedCornerShape(20.dp),       // Card, Snackbar
    large = RoundedCornerShape(24.dp),        // NavigationDrawer
    extraLarge = RoundedCornerShape(28.dp),   // Dialog, BottomSheet
)

@Composable
fun MinisTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    fontScale: Float = 1f,
    content: @Composable () -> Unit,
) {
    // [minis-theme-center] Locally imported theme packs (壁纸 / 气泡 / 字体 / 输入栏).
    val themeSpec by MinisThemeCenter.active.collectAsState()
    val themeParts by MinisThemeCenter.parts.collectAsState()
    val themeUi = remember(themeSpec, themeParts) { MinisThemeUiState(themeSpec, themeParts) }
    val baseScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val colorScheme = remember(baseScheme, themeSpec) { baseScheme.withThemeAccent(themeSpec) }
    val themeFont = rememberThemeFontFamily(themeUi)
    val typography = scaledTypography(fontScale, themeFont)
    val chatPalette = if (darkTheme) DarkChatPalette else LightChatPalette
    val configuration = appThemeConfiguration(LocalConfiguration.current, darkTheme)

    MaterialTheme(
        colorScheme = colorScheme,
        shapes = MinisShapes,
        typography = typography,
    ) {
        CompositionLocalProvider(
            LocalConfiguration provides configuration,
            LocalChatPalette provides chatPalette,
            LocalMinisThemeUi provides themeUi,
            com.openminis.app.ui.chat.LocalGlassPolicy provides com.openminis.app.ui.chat.rememberGlassPolicy(),
            content = content,
        )
    }
}

/** Theme pack primary colour, when one is set. */
private fun androidx.compose.material3.ColorScheme.withThemeAccent(spec: MinisThemeSpec?): androidx.compose.material3.ColorScheme {
    val p = spec?.primaryColor ?: return this
    val c = Color(p)
    val luma = 0.299f * c.red + 0.587f * c.green + 0.114f * c.blue
    return copy(primary = c, onPrimary = if (luma > 0.55f) Color(0xFF101010) else Color.White)
}

/** The theme pack's font file as a Compose [FontFamily], or null when the font part is off. */
@Composable
private fun rememberThemeFontFamily(ui: MinisThemeUiState?): FontFamily? {
    val path = if (ui != null && ui.fontOn) {
        ui.spec?.let { s -> MinisThemeCenter.assetPath(s, s.fontFile) }
    } else null
    return remember(path) {
        if (path == null) null
        else runCatching { FontFamily(Font(File(path))) }.getOrNull()
    }
}

/**
 * [UI-261108-01] The composition's Configuration with the night mode of the
 * theme Minis actually uses. Compose's isSystemInDarkTheme() reads
 * LocalConfiguration's uiMode, and Material3's ModalBottomSheet uses it to set
 * its own dialog window's status and navigation bar icons. With the phone in
 * dark mode and Minis set to Light, every sheet turned the status bar icons
 * white over a light page (and the reverse with Minis set to Dark), although
 * the sheet does not cover the status bar. Resources (stringResource,
 * colorResource) read the Context, not this, so only theme decisions follow.
 */
@Composable
private fun appThemeConfiguration(base: android.content.res.Configuration, darkTheme: Boolean): android.content.res.Configuration {
    val mask = android.content.res.Configuration.UI_MODE_NIGHT_MASK
    val night = if (darkTheme) android.content.res.Configuration.UI_MODE_NIGHT_YES else android.content.res.Configuration.UI_MODE_NIGHT_NO
    return remember(base, darkTheme) {
        if (base.uiMode and mask == night) base
        else android.content.res.Configuration(base).apply { uiMode = (uiMode and mask.inv()) or night }
    }
}

/**
 * [T-multi-select-share] Re-themes a subtree light or dark regardless of the app's
 * own appearance, keeping the app's typography (font scale) and shapes. The chat
 * export uses it so a dark app can share a light page and the other way round:
 * every chat row reads its colours from MaterialTheme / LocalChatPalette.
 */
@Composable
fun MinisAppearance(darkTheme: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        shapes = MaterialTheme.shapes,
        typography = MaterialTheme.typography,
    ) {
        CompositionLocalProvider(
            LocalChatPalette provides if (darkTheme) DarkChatPalette else LightChatPalette,
            content = content,
        )
    }
}

private fun TextStyle.scale(factor: Float): TextStyle =
    if (factor == 1f) this else copy(fontSize = fontSize * factor)

/**
 * [T-fa-locale] Each paragraph takes its direction from its own text, but
 * stays left-aligned.
 *
 * The app keeps a left-to-right layout in every language (LocaleWrap.forceLtr),
 * and under an LTR layout Compose otherwise lays every paragraph out LTR too.
 * Persian or Arabic text that mixes in Latin words ("کلیدهای API و ورود با OAuth") then
 * comes out in left-to-right word order, which a Persian reader reads
 * scrambled. Content direction fixes the word order; Left (not Start, which
 * would follow an RTL paragraph to the right edge) keeps every label where it
 * sits today. For left-to-right text both are what it already had.
 * Mirrored settings screens swap Left for Right (SettingsRtl.mirroredTypography).
 */
private fun TextStyle.bidi(): TextStyle =
    copy(textDirection = TextDirection.Content, textAlign = TextAlign.Left)

private fun TextStyle.withThemeFont(factor: Float, fontFamily: FontFamily?): TextStyle {
    val s = scale(factor).bidi()
    return if (fontFamily == null) s else s.copy(fontFamily = fontFamily)
}

private fun scaledTypography(factor: Float, fontFamily: FontFamily? = null): Typography {
    val base = Typography()
    return Typography(
        displayLarge = base.displayLarge.withThemeFont(factor, fontFamily),
        displayMedium = base.displayMedium.withThemeFont(factor, fontFamily),
        displaySmall = base.displaySmall.withThemeFont(factor, fontFamily),
        headlineLarge = base.headlineLarge.withThemeFont(factor, fontFamily),
        headlineMedium = base.headlineMedium.withThemeFont(factor, fontFamily),
        headlineSmall = base.headlineSmall.withThemeFont(factor, fontFamily),
        titleLarge = base.titleLarge.withThemeFont(factor, fontFamily),
        titleMedium = base.titleMedium.withThemeFont(factor, fontFamily),
        titleSmall = base.titleSmall.withThemeFont(factor, fontFamily),
        bodyLarge = base.bodyLarge.withThemeFont(factor, fontFamily),
        bodyMedium = base.bodyMedium.withThemeFont(factor, fontFamily),
        bodySmall = base.bodySmall.withThemeFont(factor, fontFamily),
        labelLarge = base.labelLarge.withThemeFont(factor, fontFamily),
        labelMedium = base.labelMedium.withThemeFont(factor, fontFamily),
        labelSmall = base.labelSmall.withThemeFont(factor, fontFamily),
    )
}
