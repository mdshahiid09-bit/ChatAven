package com.chataven.android.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.chataven.android.domain.AppThemeMode

// 10 Nebula Synth Tokens
object NebulaColors {
    val VelvetVoid = Color(0xFF080510)
    val NebulaGlass = Color(0xFF181228)
    val NebulaSurfaceHigh = Color(0xFF221A38)
    val VioletCore = Color(0xFF8B5CF6)
    val DeepViolet = Color(0xFF7C3AED)
    val NovaRose = Color(0xFFEC4899)
    val SkyGlow = Color(0xFF38BDF8)
    val TextPrimary = Color(0xFFF5F3FF)
    val TextMuted = Color(0xFFA297B8)
    val GlassBorder = Color(0x33A78BFA)
    val Success = Color(0xFF10B981)
    val Danger = Color(0xFFEF4444)

    // Matched Light Counterpart
    val LightCanvas = Color(0xFFF6F4FC)
    val LightSurface = Color(0xFFFFFFFF)
    val LightSurfaceAlt = Color(0xFFEDE8FA)
    val LightText = Color(0xFF161028)
    val LightMuted = Color(0xFF5D5475)
}

private val NebulaDarkScheme = darkColorScheme(
    primary = NebulaColors.VioletCore,
    onPrimary = Color(0xFFFFFFFF),
    secondary = NebulaColors.NovaRose,
    onSecondary = Color(0xFFFFFFFF),
    tertiary = NebulaColors.SkyGlow,
    background = NebulaColors.VelvetVoid,
    onBackground = NebulaColors.TextPrimary,
    surface = NebulaColors.NebulaGlass,
    onSurface = NebulaColors.TextPrimary,
    surfaceVariant = NebulaColors.NebulaSurfaceHigh,
    onSurfaceVariant = NebulaColors.TextMuted,
    outline = NebulaColors.GlassBorder,
    error = NebulaColors.Danger,
    onError = Color(0xFFFFFFFF)
)

private val NebulaLightScheme = lightColorScheme(
    primary = NebulaColors.DeepViolet,
    onPrimary = Color(0xFFFFFFFF),
    secondary = NebulaColors.NovaRose,
    onSecondary = Color(0xFFFFFFFF),
    tertiary = Color(0xFF0284C7),
    background = NebulaColors.LightCanvas,
    onBackground = NebulaColors.LightText,
    surface = NebulaColors.LightSurface,
    onSurface = NebulaColors.LightText,
    surfaceVariant = NebulaColors.LightSurfaceAlt,
    onSurfaceVariant = NebulaColors.LightMuted,
    outline = Color(0x2E7C3AED),
    error = NebulaColors.Danger,
    onError = Color(0xFFFFFFFF)
)

private val ChatAvenTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.6).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 27.sp,
        letterSpacing = (-0.3).sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp
    )
)

@Composable
fun ChatAvenTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val scheme = if (themeMode == AppThemeMode.DARK) NebulaDarkScheme else NebulaLightScheme
    MaterialTheme(
        colorScheme = scheme,
        typography = ChatAvenTypography
    ) {
        CompositionLocalProvider(LocalContentColor provides scheme.onBackground) {
            content()
        }
    }
}

@Composable
fun NebulaBackdrop(
    themeMode: AppThemeMode,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val bgColor = MaterialTheme.colorScheme.background
    val contentColor = MaterialTheme.colorScheme.onBackground
    val isDark = themeMode == AppThemeMode.DARK
    CompositionLocalProvider(LocalContentColor provides contentColor) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(bgColor)
                .drawBehind {
                    if (isDark) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0x4A7C3AED), Color.Transparent),
                                center = Offset(size.width * 0.2f, size.height * 0.92f),
                                radius = size.maxDimension * 0.65f
                            ),
                            radius = size.maxDimension * 0.65f,
                            center = Offset(size.width * 0.2f, size.height * 0.92f)
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0x33EC4899), Color.Transparent),
                                center = Offset(size.width * 0.88f, size.height * 0.12f),
                                radius = size.maxDimension * 0.55f
                            ),
                            radius = size.maxDimension * 0.55f,
                            center = Offset(size.width * 0.88f, size.height * 0.12f)
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0x1E38BDF8), Color.Transparent),
                                center = Offset(size.width * 0.5f, size.height * 0.45f),
                                radius = size.maxDimension * 0.48f
                            ),
                            radius = size.maxDimension * 0.48f,
                            center = Offset(size.width * 0.5f, size.height * 0.45f)
                        )
                    }
                },
            content = content
        )
    }
}
