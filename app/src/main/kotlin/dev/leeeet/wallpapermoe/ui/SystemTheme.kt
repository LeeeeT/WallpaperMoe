package dev.leeeet.wallpapermoe.ui

import android.app.WallpaperColors
import android.content.ContentResolver
import android.content.Context
import android.database.ContentObserver
import android.os.Build
import android.provider.Settings
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import com.materialkolor.dynamiccolor.ColorSpec.SpecVersion
import com.materialkolor.hct.Hct
import com.materialkolor.scheme.DynamicScheme
import com.materialkolor.scheme.SchemeContent
import com.materialkolor.scheme.SchemeExpressive
import com.materialkolor.scheme.SchemeFidelity
import com.materialkolor.scheme.SchemeFruitSalad
import com.materialkolor.scheme.SchemeMonochrome
import com.materialkolor.scheme.SchemeNeutral
import com.materialkolor.scheme.SchemeRainbow
import com.materialkolor.scheme.SchemeTonalSpot
import com.materialkolor.scheme.SchemeVibrant
import com.materialkolor.scheme.Variant
import dev.leeeet.wallpapermoe.service.ColorUpdate
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import org.json.JSONException
import org.json.JSONObject

class SystemTheme(val followsWallpaper: Boolean, val variant: Variant?, val appliedAt: Long)

fun systemThemes(context: Context): Flow<SystemTheme> = callbackFlow {
    val resolver = context.contentResolver
    val observer = object : ContentObserver(null) {
        override fun onChange(selfChange: Boolean) {
            trySend(readSystemTheme(resolver))
        }
    }
    resolver.registerContentObserver(Settings.Secure.getUriFor(OVERLAY_SETTING), false, observer)
    send(readSystemTheme(resolver))
    awaitClose { resolver.unregisterContentObserver(observer) }
}

private fun readSystemTheme(resolver: ContentResolver): SystemTheme {
    val settings = try {
        Settings.Secure.getString(resolver, OVERLAY_SETTING)?.let(::JSONObject) ?: JSONObject()
    } catch (e: JSONException) {
        JSONObject()
    }
    val source = settings.optString(COLOR_SOURCE, HOME_WALLPAPER)
    return SystemTheme(
        followsWallpaper = source == HOME_WALLPAPER || source == LOCK_WALLPAPER,
        variant = VARIANTS[settings.optString(THEME_STYLE, "TONAL_SPOT")],
        appliedAt = settings.optLong(APPLIED_AT),
    )
}

fun ColorUpdate.pendingScheme(theme: SystemTheme, dark: Boolean, contrast: Double): ColorScheme? {
    if (!theme.followsWallpaper || sentAt <= theme.appliedAt) return null
    val variant = theme.variant ?: return null
    return dynamicScheme(Hct.fromInt(themeSeed(colors)), variant, dark, contrast).toColorScheme()
}

private fun themeSeed(colors: WallpaperColors): Int =
    listOfNotNull(colors.primaryColor, colors.secondaryColor, colors.tertiaryColor)
        .map { it.toArgb() }
        .firstOrNull { Hct.fromInt(it).chroma >= MIN_CHROMA } ?: GOOGLE_BLUE

private fun dynamicScheme(seed: Hct, variant: Variant, dark: Boolean, contrast: Double): DynamicScheme {
    val spec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) SpecVersion.SPEC_2025 else SpecVersion.SPEC_2021
    return when (variant) {
        Variant.MONOCHROME -> SchemeMonochrome(seed, dark, contrast, spec)
        Variant.NEUTRAL -> SchemeNeutral(seed, dark, contrast, spec)
        Variant.TONAL_SPOT -> SchemeTonalSpot(seed, dark, contrast, spec)
        Variant.VIBRANT -> SchemeVibrant(seed, dark, contrast, spec)
        Variant.EXPRESSIVE -> SchemeExpressive(seed, dark, contrast, spec)
        Variant.FIDELITY -> SchemeFidelity(seed, dark, contrast, spec)
        Variant.CONTENT -> SchemeContent(seed, dark, contrast, spec)
        Variant.RAINBOW -> SchemeRainbow(seed, dark, contrast, spec)
        Variant.FRUIT_SALAD -> SchemeFruitSalad(seed, dark, contrast, spec)
    }
}

private fun DynamicScheme.toColorScheme() = ColorScheme(
    primary = Color(primary),
    onPrimary = Color(onPrimary),
    primaryContainer = Color(primaryContainer),
    onPrimaryContainer = Color(onPrimaryContainer),
    inversePrimary = Color(inversePrimary),
    secondary = Color(secondary),
    onSecondary = Color(onSecondary),
    secondaryContainer = Color(secondaryContainer),
    onSecondaryContainer = Color(onSecondaryContainer),
    tertiary = Color(tertiary),
    onTertiary = Color(onTertiary),
    tertiaryContainer = Color(tertiaryContainer),
    onTertiaryContainer = Color(onTertiaryContainer),
    background = Color(background),
    onBackground = Color(onBackground),
    surface = Color(surface),
    onSurface = Color(onSurface),
    surfaceVariant = Color(surfaceVariant),
    onSurfaceVariant = Color(onSurfaceVariant),
    surfaceTint = Color(surfaceTint),
    inverseSurface = Color(inverseSurface),
    inverseOnSurface = Color(inverseOnSurface),
    error = Color(error),
    onError = Color(onError),
    errorContainer = Color(errorContainer),
    onErrorContainer = Color(onErrorContainer),
    outline = Color(outline),
    outlineVariant = Color(outlineVariant),
    scrim = Color(scrim),
    surfaceBright = Color(surfaceBright),
    surfaceDim = Color(surfaceDim),
    surfaceContainer = Color(surfaceContainer),
    surfaceContainerHigh = Color(surfaceContainerHigh),
    surfaceContainerHighest = Color(surfaceContainerHighest),
    surfaceContainerLow = Color(surfaceContainerLow),
    surfaceContainerLowest = Color(surfaceContainerLowest),
    primaryFixed = Color(primaryFixed),
    primaryFixedDim = Color(primaryFixedDim),
    onPrimaryFixed = Color(onPrimaryFixed),
    onPrimaryFixedVariant = Color(onPrimaryFixedVariant),
    secondaryFixed = Color(secondaryFixed),
    secondaryFixedDim = Color(secondaryFixedDim),
    onSecondaryFixed = Color(onSecondaryFixed),
    onSecondaryFixedVariant = Color(onSecondaryFixedVariant),
    tertiaryFixed = Color(tertiaryFixed),
    tertiaryFixedDim = Color(tertiaryFixedDim),
    onTertiaryFixed = Color(onTertiaryFixed),
    onTertiaryFixedVariant = Color(onTertiaryFixedVariant),
)

private const val OVERLAY_SETTING = "theme_customization_overlay_packages"
private const val COLOR_SOURCE = "android.theme.customization.color_source"
private const val THEME_STYLE = "android.theme.customization.theme_style"
private const val APPLIED_AT = "_applied_timestamp"
private const val HOME_WALLPAPER = "home_wallpaper"
private const val LOCK_WALLPAPER = "lock_wallpaper"
private const val MIN_CHROMA = 5.0
private const val GOOGLE_BLUE = 0xFF1B6EF3.toInt()

private val VARIANTS = mapOf(
    "TONAL_SPOT" to Variant.TONAL_SPOT,
    "VIBRANT" to Variant.VIBRANT,
    "EXPRESSIVE" to Variant.EXPRESSIVE,
    "SPRITZ" to Variant.NEUTRAL,
    "RAINBOW" to Variant.RAINBOW,
    "FRUIT_SALAD" to Variant.FRUIT_SALAD,
    "CONTENT" to Variant.CONTENT,
    "MONOCHROMATIC" to Variant.MONOCHROME,
    "FIDELITY" to Variant.FIDELITY,
)
