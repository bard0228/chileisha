package com.chileisha.diet.ui.theme

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chileisha.diet.R

val PlusJakartaFamily = FontFamily(
    Font(R.font.plus_jakarta_sans_regular, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans_medium, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans_bold, FontWeight.Bold)
)

data class LiquidGlassPalette(
    val isDark: Boolean,
    val bgBase: Color,
    val bgGlowA: Color,
    val bgGlowB: Color,
    val glassSurface: Color,
    val glassCard: Color,
    val glassBorder: Color,
    val glassHighlight: Color,
    val primarySlate: Color,
    val sageGreen: Color,
    val dustyRose: Color,
    val textPrimary: Color,
    val textSecondary: Color
)

private val LightPalette = LiquidGlassPalette(
    isDark = false,
    bgBase = Color(0xFFEEF2F7),
    bgGlowA = Color(0x55DCE6F2),
    bgGlowB = Color(0x44D9E6DF),
    glassSurface = Color(0xE8F7F9FC),
    glassCard = Color(0xCCFFFFFF),
    glassBorder = Color(0x99CBD5E1),
    glassHighlight = Color(0xCCFFFFFF),
    primarySlate = Color(0xFF5C738C),
    sageGreen = Color(0xFF5B8270),
    dustyRose = Color(0xFFA86C72),
    textPrimary = Color(0xFF1E293B),
    textSecondary = Color(0xFF64748B)
)

private val DarkPalette = LiquidGlassPalette(
    isDark = true,
    bgBase = Color(0xFF121720),
    bgGlowA = Color(0x441E2B3C),
    bgGlowB = Color(0x331D2D29),
    glassSurface = Color(0xEB171E2B),
    glassCard = Color(0xBF1E2736),
    glassBorder = Color(0x2EFFFFFF),
    glassHighlight = Color(0x40FFFFFF),
    primarySlate = Color(0xFF7FA1C3),
    sageGreen = Color(0xFF6F9A86),
    dustyRose = Color(0xFFC4838A),
    textPrimary = Color(0xFFE2E8F0),
    textSecondary = Color(0xFF94A3B8)
)

val LocalLiquidGlassPalette = staticCompositionLocalOf { LightPalette }

object LiquidGlassRadii {
    val Sheet = 26.dp
    val Card = 20.dp
    val Control = 16.dp
    val Pill = 999.dp
}

private val LiquidTypography = Typography(
    titleLarge = TextStyle(
        fontFamily = PlusJakartaFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        letterSpacing = (-0.005).sp,
        fontFeatureSettings = "tnum"
    ),
    titleMedium = TextStyle(
        fontFamily = PlusJakartaFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        letterSpacing = (-0.005).sp,
        fontFeatureSettings = "tnum"
    ),
    bodyLarge = TextStyle(
        fontFamily = PlusJakartaFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        letterSpacing = (-0.005).sp,
        fontFeatureSettings = "tnum"
    ),
    bodyMedium = TextStyle(
        fontFamily = PlusJakartaFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        letterSpacing = (-0.005).sp,
        fontFeatureSettings = "tnum"
    ),
    labelMedium = TextStyle(
        fontFamily = PlusJakartaFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        letterSpacing = (-0.005).sp,
        fontFeatureSettings = "tnum"
    ),
    labelSmall = TextStyle(
        fontFamily = PlusJakartaFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        letterSpacing = (-0.005).sp,
        fontFeatureSettings = "tnum"
    )
)

@Composable
fun ChileishaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val palette = if (darkTheme) DarkPalette else LightPalette
    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = palette.primarySlate,
            onPrimary = Color(0xFF0F172A),
            secondary = palette.sageGreen,
            background = palette.bgBase,
            surface = palette.glassSurface,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
            error = palette.dustyRose
        )
    } else {
        lightColorScheme(
            primary = palette.primarySlate,
            onPrimary = Color.White,
            secondary = palette.sageGreen,
            background = palette.bgBase,
            surface = palette.glassSurface,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
            error = palette.dustyRose
        )
    }

    CompositionLocalProvider(LocalLiquidGlassPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = LiquidTypography,
            content = content
        )
    }
}

@Composable
fun LiquidGlassBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val p = LocalLiquidGlassPalette.current
    Box(
        modifier = modifier
            .background(p.bgBase)
            .background(
                Brush.radialGradient(
                    colors = listOf(p.bgGlowA, Color.Transparent),
                    center = Offset(180f, 220f),
                    radius = 900f
                )
            )
            .background(
                Brush.radialGradient(
                    colors = listOf(p.bgGlowB, Color.Transparent),
                    center = Offset(900f, 1400f),
                    radius = 1000f
                )
            ),
        content = content
    )
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = LiquidGlassRadii.Card,
    containerColor: Color? = null,
    borderColor: Color? = null,
    content: @Composable () -> Unit
) {
    val p = LocalLiquidGlassPalette.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(cornerRadius),
        color = containerColor ?: p.glassCard,
        border = BorderStroke(1.dp, borderColor ?: p.glassBorder),
        tonalElevation = 0.dp,
        shadowElevation = if (p.isDark) 10.dp else 4.dp,
        content = content
    )
}

/**
 * iOS 26 水滴阻尼彈簧按壓物理（Swell +7% 膨脹 + 果凍回彈）
 */
fun Modifier.dropletPress(swellScale: Float = 1.06f): Modifier = composed {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) swellScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "droplet_swell"
    )

    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    waitForUpOrCancellation()
                    pressed = false
                }
            }
        }
}
