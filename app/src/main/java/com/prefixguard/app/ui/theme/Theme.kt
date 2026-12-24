package com.prefixguard.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val TealPrimary = Color(0xFF0F4C5C)
private val TealContainer = Color(0xFFCDE9F0)
private val OnTealContainer = Color(0xFF06252E)
private val MintSecondary = Color(0xFF136F63)
private val MintContainer = Color(0xFFC9EDE6)
private val AmberTertiary = Color(0xFFC47A16)
private val BlockRed = Color(0xFFBA1A1A)
private val BlockRedContainer = Color(0xFFFFDAD6)

private val LightColors = lightColorScheme(
    primary = TealPrimary,
    onPrimary = Color.White,
    primaryContainer = TealContainer,
    onPrimaryContainer = OnTealContainer,
    secondary = MintSecondary,
    onSecondary = Color.White,
    secondaryContainer = MintContainer,
    onSecondaryContainer = Color(0xFF042620),
    tertiary = AmberTertiary,
    onTertiary = Color.White,
    error = BlockRed,
    errorContainer = BlockRedContainer,
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF6F8F9),
    onBackground = Color(0xFF141C1F),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF141C1F),
    surfaceVariant = Color(0xFFE7EEF0),
    onSurfaceVariant = Color(0xFF415056),
    outline = Color(0xFF6F7E84),
    outlineVariant = Color(0xFFC2CFD3)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7AD0E6),
    onPrimary = Color(0xFF003542),
    primaryContainer = Color(0xFF0E4D5E),
    onPrimaryContainer = Color(0xFFCDE9F0),
    secondary = Color(0xFF7CDAC9),
    onSecondary = Color(0xFF00382F),
    secondaryContainer = Color(0xFF0E5146),
    onSecondaryContainer = Color(0xFFC9EDE6),
    tertiary = Color(0xFFF5B85B),
    onTertiary = Color(0xFF472A00),
    error = Color(0xFFFFB4AB),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF0E1416),
    onBackground = Color(0xFFDEE4E6),
    surface = Color(0xFF141B1E),
    onSurface = Color(0xFFDEE4E6),
    surfaceVariant = Color(0xFF212C30),
    onSurfaceVariant = Color(0xFFBAC8CD),
    outline = Color(0xFF839398),
    outlineVariant = Color(0xFF39464B)
)

private val PrefixGuardTypography = Typography(
    headlineSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.25).sp
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontFamily = FontFamily.SansSerif,
        letterSpacing = 0.4.sp
    )
)

@Composable
fun PrefixGuardTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = PrefixGuardTypography,
        content = content
    )
}
