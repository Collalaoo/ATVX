package app.atvx.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import app.atvx.data.AppSettings

private val LightColors = lightColorScheme(
    primary = Color(0xFF5B3FBF),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE7DDFF),
    onPrimaryContainer = Color(0xFF1B0056),
    secondary = Color(0xFF00857A),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFB2F0E6),
    onSecondaryContainer = Color(0xFF00201C),
    tertiary = Color(0xFFC8462F),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDAD3),
    onTertiaryContainer = Color(0xFF3B0900),
    background = Color(0xFFFFFBFF),
    onBackground = Color(0xFF1C1B1F),
    surface = Color(0xFFFFFBFF),
    onSurface = Color(0xFF1C1B1F),
    surfaceVariant = Color(0xFFE7E0EC),
    onSurfaceVariant = Color(0xFF49454F),
    outline = Color(0xFF79747E),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFCBBEFF),
    onPrimary = Color(0xFF2D0A7E),
    primaryContainer = Color(0xFF432A9E),
    onPrimaryContainer = Color(0xFFE7DDFF),
    secondary = Color(0xFF7BD8CC),
    onSecondary = Color(0xFF003731),
    secondaryContainer = Color(0xFF005048),
    onSecondaryContainer = Color(0xFFB2F0E6),
    tertiary = Color(0xFFFFB4A5),
    onTertiary = Color(0xFF5F1500),
    tertiaryContainer = Color(0xFF862011),
    onTertiaryContainer = Color(0xFFFFDAD3),
    background = Color(0xFF131218),
    onBackground = Color(0xFFE6E1E9),
    surface = Color(0xFF131218),
    onSurface = Color(0xFFE6E1E9),
    surfaceVariant = Color(0xFF49454F),
    onSurfaceVariant = Color(0xFFCAC4D0),
    outline = Color(0xFF938F99),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AtvxTheme(settings: AppSettings, content: @Composable () -> Unit) {
    val dark = when (settings.themeMode) {
        "light" -> false
        "dark" -> true
        else -> isSystemInDarkTheme()
    }
    val context = LocalContext.current

    val colorScheme = when {
        settings.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> DarkColors
        else -> LightColors
    }

    val motion = if (settings.expressiveMotion) MotionScheme.expressive() else MotionScheme.standard()

    MaterialExpressiveTheme(
        colorScheme = colorScheme,
        motionScheme = motion,
        shapes = AppShapes,
        content = content,
    )
}
