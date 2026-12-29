package com.notifybridge.app.ui.theme

import android.app.Activity
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

/** Bottom inset reserving space behind the floating capsule navigation bar. */
val FloatingNavBottomPadding: Dp = 104.dp

@Immutable
data class NotifyBridgeColors(
    val isDark: Boolean,
    val canvas: Color,
    val cardSurface: Color,
    val innerSurface: Color,
    val dialogSurface: Color,
    val dialogInputSurface: Color,
    val cardBorder: Color,
    val subtleDivider: Color,
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val accentCyan: Color,
    val accentCyanContainer: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val mutedText: Color,
    val success: Color,
    val successText: Color,
    val successContainer: Color,
    val warning: Color,
    val warningText: Color,
    val warningContainer: Color,
    val error: Color,
    val errorText: Color,
    val errorContainer: Color,
    val navBarSurface: Color,
    val navActivePill: Color,
    val navActiveContent: Color,
    val heroGlowPrimary: Color,
    val heroGlowSecondary: Color,
    val heroActionContainer: Color,
    val heroActionContent: Color,
)

// Liquid Glass Light Mode: 液态瓷白玻璃 (matching Scheme C bell-wave icon)
val LightBridgeColors = NotifyBridgeColors(
    isDark = false,
    canvas = Color(0xFFF1F5FD),
    cardSurface = Color(0xB8FFFFFF),
    innerSurface = Color(0x96FFFFFF),
    dialogSurface = Color(0xFFF6F9FF),
    dialogInputSurface = Color(0xFFEAF0FB),
    cardBorder = Color(0xE6FFFFFF),
    subtleDivider = Color(0x183B5BDB),
    primary = Color(0xFF4353E8),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xC2E6ECFF),
    onPrimaryContainer = Color(0xFF2D3BC9),
    accentCyan = Color(0xFF0284C7),
    accentCyanContainer = Color(0xBDE0F4FF),
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF475569),
    mutedText = Color(0xFF8392A7),
    success = Color(0xFF10B981),
    successText = Color(0xFF047857),
    successContainer = Color(0xCCF0FDF7),
    warning = Color(0xFFD97706),
    warningText = Color(0xFFB45309),
    warningContainer = Color(0xCCFFF8E6),
    error = Color(0xFFE11D48),
    errorText = Color(0xFFE11D48),
    errorContainer = Color(0xCCFFF0F3),
    navBarSurface = Color(0xBAFFFFFF),
    navActivePill = Color(0xCCECEFFF),
    navActiveContent = Color(0xFF3F51E5),
    heroGlowPrimary = Color(0x366366F1),
    heroGlowSecondary = Color(0x2E38BDF8),
    heroActionContainer = Color(0xFF3F51E5),
    heroActionContent = Color(0xFFFFFFFF),
)

// Liquid Glass Dark Mode: 液态曜石玻璃
val DarkBridgeColors = NotifyBridgeColors(
    isDark = true,
    canvas = Color(0xFF080B14),
    cardSurface = Color(0x94161D30),
    innerSurface = Color(0x8A1F2842),
    dialogSurface = Color(0xFF131A2C),
    dialogInputSurface = Color(0xFF1D2640),
    cardBorder = Color.White.copy(alpha = 0.18f),
    subtleDivider = Color.White.copy(alpha = 0.10f),
    primary = Color(0xFF7075FF),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0x66303B78),
    onPrimaryContainer = Color(0xFFD8DFFF),
    accentCyan = Color(0xFF38BDF8),
    accentCyanContainer = Color(0x520C3B5C),
    textPrimary = Color(0xFFF8FAFC),
    textSecondary = Color(0xFFA2B0C6),
    mutedText = Color(0xFF6B7B95),
    success = Color(0xFF34D399),
    successText = Color(0xFF6EE7B7),
    successContainer = Color(0x520B3B2E),
    warning = Color(0xFFFBBF24),
    warningText = Color(0xFFFDE68A),
    warningContainer = Color(0x52422E08),
    error = Color(0xFFFB7185),
    errorText = Color(0xFFFDA4AF),
    errorContainer = Color(0x52451220),
    navBarSurface = Color(0xAD151C2F),
    navActivePill = Color(0x476366F1),
    navActiveContent = Color(0xFF7DD3FC),
    heroGlowPrimary = Color(0x4A6366F1),
    heroGlowSecondary = Color(0x3638BDF8),
    heroActionContainer = Color(0xEBFFFFFF),
    heroActionContent = Color(0xFF0B1020),
)

val LocalNotifyBridgeColors = staticCompositionLocalOf { LightBridgeColors }

val bridgeColors: NotifyBridgeColors
    @Composable
    @ReadOnlyComposable
    get() = LocalNotifyBridgeColors.current

/** Tactile spring press scale for liquid buttons and interactive pills. */
fun Modifier.liquidScaleOnPress(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.96f,
): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = 0.62f,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "liquidPressScale",
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

private val LightColorScheme: ColorScheme = lightColorScheme(
    primary = LightBridgeColors.primary,
    onPrimary = LightBridgeColors.onPrimary,
    primaryContainer = LightBridgeColors.primaryContainer,
    onPrimaryContainer = LightBridgeColors.onPrimaryContainer,
    secondary = LightBridgeColors.accentCyan,
    onSecondary = Color.White,
    secondaryContainer = LightBridgeColors.accentCyanContainer,
    onSecondaryContainer = Color(0xFF0369A1),
    tertiary = Color(0xFF4F46E5),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFEEF2FF),
    onTertiaryContainer = Color(0xFF3730A3),
    error = LightBridgeColors.error,
    onError = Color.White,
    errorContainer = LightBridgeColors.errorContainer,
    onErrorContainer = LightBridgeColors.errorText,
    background = LightBridgeColors.canvas,
    onBackground = LightBridgeColors.textPrimary,
    surface = LightBridgeColors.canvas,
    onSurface = LightBridgeColors.textPrimary,
    surfaceVariant = LightBridgeColors.innerSurface,
    onSurfaceVariant = LightBridgeColors.textSecondary,
    outline = Color(0xFFCBD5E1),
    outlineVariant = LightBridgeColors.subtleDivider,
    surfaceContainerLowest = LightBridgeColors.cardSurface,
    surfaceContainerLow = LightBridgeColors.innerSurface,
    surfaceContainer = Color(0xFFF1F3F9),
    surfaceContainerHigh = Color(0xFFE9ECF5),
    surfaceContainerHighest = Color(0xFFE2E6F0),
)

private val DarkColorScheme: ColorScheme = darkColorScheme(
    primary = DarkBridgeColors.primary,
    onPrimary = DarkBridgeColors.onPrimary,
    primaryContainer = DarkBridgeColors.primaryContainer,
    onPrimaryContainer = DarkBridgeColors.onPrimaryContainer,
    secondary = DarkBridgeColors.accentCyan,
    onSecondary = Color(0xFF082F49),
    secondaryContainer = DarkBridgeColors.accentCyanContainer,
    onSecondaryContainer = Color(0xFFBAE6FD),
    tertiary = Color(0xFF818CF8),
    onTertiary = Color(0xFF1E1B4B),
    tertiaryContainer = Color(0xFF1E2440),
    onTertiaryContainer = Color(0xFFC7D2FE),
    error = DarkBridgeColors.error,
    onError = Color(0xFF4C0519),
    errorContainer = DarkBridgeColors.errorContainer,
    onErrorContainer = DarkBridgeColors.errorText,
    background = DarkBridgeColors.canvas,
    onBackground = DarkBridgeColors.textPrimary,
    surface = DarkBridgeColors.canvas,
    onSurface = DarkBridgeColors.textPrimary,
    surfaceVariant = DarkBridgeColors.innerSurface,
    onSurfaceVariant = DarkBridgeColors.textSecondary,
    outline = Color(0xFF334155),
    outlineVariant = DarkBridgeColors.subtleDivider,
    surfaceContainerLowest = DarkBridgeColors.cardSurface,
    surfaceContainerLow = DarkBridgeColors.innerSurface,
    surfaceContainer = Color(0xFF171B27),
    surfaceContainerHigh = Color(0xFF1E2333),
    surfaceContainerHighest = Color(0xFF262C3F),
)

private val NotifyBridgeTypography = Typography(
    displaySmall = TextStyle(
        fontSize = 30.sp,
        lineHeight = 36.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp,
    ),
    headlineMedium = TextStyle(
        fontSize = 24.sp,
        lineHeight = 31.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp,
    ),
    titleLarge = TextStyle(
        fontSize = 19.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp,
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 23.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    titleSmall = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    bodyLarge = TextStyle(
        fontSize = 15.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodyMedium = TextStyle(
        fontSize = 13.sp,
        lineHeight = 19.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 17.sp,
        fontWeight = FontWeight.Normal,
    ),
    labelLarge = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Medium,
    ),
)

@Composable
fun NotifyBridgeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val palette = if (darkTheme) DarkBridgeColors else LightBridgeColors
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    CompositionLocalProvider(LocalNotifyBridgeColors provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = NotifyBridgeTypography,
            content = content,
        )
    }
}

/** Specular diagonal border simulating light catching a curved liquid glass edge. */
fun liquidGlassBorder(isDark: Boolean, width: Dp = 1.dp): BorderStroke = BorderStroke(
    width = width,
    brush = if (isDark) {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.28f),
                Color.White.copy(alpha = 0.08f),
                Color(0xFF38BDF8).copy(alpha = 0.16f),
            ),
            start = Offset.Zero,
            end = Offset(600f, 600f),
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.96f),
                Color.White.copy(alpha = 0.55f),
                Color(0xFFBAC8FF).copy(alpha = 0.42f),
            ),
            start = Offset.Zero,
            end = Offset(600f, 600f),
        )
    },
)

@Composable
fun BentoCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    containerColor: Color = bridgeColors.cardSurface,
    shadowElevation: Dp = 0.dp,
    border: BorderStroke? = liquidGlassBorder(bridgeColors.isDark),
    content: @Composable ColumnScope.() -> Unit,
) {
    val isDark = bridgeColors.isDark
    val sheenBrush = Brush.verticalGradient(
        colors = if (isDark) {
            listOf(Color.White.copy(alpha = 0.10f), Color.Transparent)
        } else {
            listOf(Color.White.copy(alpha = 0.50f), Color.Transparent)
        },
    )
    // Lightweight translucent glass over the soft aurora mesh: avoids running 12+ concurrent
    // GPU blur/refraction shaders during tab switches while keeping LiquidBottomTabs full AGSL refraction.
    val resolvedColor = if (containerColor == bridgeColors.cardSurface) {
        if (isDark) Color(0xFF141B2E).copy(alpha = 0.68f) else Color.White.copy(alpha = 0.72f)
    } else {
        containerColor
    }
    Surface(
        modifier = modifier,
        shape = shape,
        color = resolvedColor,
        tonalElevation = 0.dp,
        shadowElevation = if (resolvedColor.alpha >= 0.98f) shadowElevation else 0.dp,
        border = border,
    ) {
        Column(
            modifier = Modifier.background(sheenBrush),
            content = content,
        )
    }
}

@Composable
fun LiquidDialogSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(30.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = bridgeColors
    val isDark = c.isDark
    val baseColor = if (isDark) Color(0xFF0E1324) else Color(0xFFF0F4FF)
    val outerGlow = if (isDark) Color(0xFF000000) else Color(0xFF3B5BDB)

    Surface(
        modifier = modifier,
        shape = shape,
        color = baseColor,
        tonalElevation = 0.dp,
        shadowElevation = if (isDark) 0.dp else 18.dp,
        border = liquidGlassBorder(isDark, width = 1.2.dp),
    ) {
        Box(modifier = Modifier.clip(shape)) {
            // Opaque internal aurora mesh: matches the main screens' Liquid Glass palette
            // while completely blocking distracting background text bleed-through.
            Canvas(modifier = Modifier.matchParentSize()) {
                val w = size.width
                val h = size.height
                if (isDark) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0x754F46E5), Color.Transparent),
                            center = Offset(w * 0.12f, h * 0.06f),
                            radius = w * 0.88f,
                        ),
                        radius = w * 0.88f,
                        center = Offset(w * 0.12f, h * 0.06f),
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0x5E0EA5E9), Color.Transparent),
                            center = Offset(w * 0.92f, h * 0.24f),
                            radius = w * 0.82f,
                        ),
                        radius = w * 0.82f,
                        center = Offset(w * 0.92f, h * 0.24f),
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0x527C3AED), Color.Transparent),
                            center = Offset(w * 0.20f, h * 0.88f),
                            radius = w * 0.92f,
                        ),
                        radius = w * 0.92f,
                        center = Offset(w * 0.20f, h * 0.88f),
                    )
                } else {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFFC2D3FF), Color.Transparent),
                            center = Offset(w * 0.10f, h * 0.05f),
                            radius = w * 0.90f,
                        ),
                        radius = w * 0.90f,
                        center = Offset(w * 0.10f, h * 0.05f),
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFFB3E8FF), Color.Transparent),
                            center = Offset(w * 0.94f, h * 0.22f),
                            radius = w * 0.86f,
                        ),
                        radius = w * 0.86f,
                        center = Offset(w * 0.94f, h * 0.22f),
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFFE0CEFF), Color.Transparent),
                            center = Offset(w * 0.18f, h * 0.86f),
                            radius = w * 0.94f,
                        ),
                        radius = w * 0.94f,
                        center = Offset(w * 0.18f, h * 0.86f),
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFFB7F4E6), Color.Transparent),
                            center = Offset(w * 0.86f, h * 0.94f),
                            radius = w * 0.72f,
                        ),
                        radius = w * 0.72f,
                        center = Offset(w * 0.86f, h * 0.94f),
                    )
                }
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = if (isDark) {
                            listOf(Color.White.copy(alpha = 0.09f), Color.Transparent, outerGlow.copy(alpha = 0.16f))
                        } else {
                            listOf(Color.White.copy(alpha = 0.42f), Color.Transparent, outerGlow.copy(alpha = 0.04f))
                        },
                    ),
                )
            }
            Column(content = content)
        }
    }
}

@Composable
fun BentoDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier,
        thickness = 1.dp,
        color = bridgeColors.subtleDivider,
    )
}

@Composable
fun StatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    dotColor: Color? = null,
) {
    val isDark = bridgeColors.isDark
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = containerColor,
        border = BorderStroke(
            width = 0.75.dp,
            color = if (isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.85f),
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (dotColor != null) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .background(dotColor, RoundedCornerShape(999.dp)),
                )
                Spacer(modifier = Modifier.width(6.dp))
            } else if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(13.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun bentoSwitchColors(): SwitchColors {
    val c = bridgeColors
    return SwitchDefaults.colors(
        checkedThumbColor = Color.White,
        checkedTrackColor = c.primary,
        checkedBorderColor = Color.Transparent,
        uncheckedThumbColor = if (c.isDark) Color(0xFFCBD5E1) else Color.White,
        uncheckedTrackColor = if (c.isDark) Color(0xFF283044) else Color(0xFFDCE2EE),
        uncheckedBorderColor = Color.Transparent,
    )
}

@Composable
fun bentoTextFieldColors(): TextFieldColors {
    val c = bridgeColors
    return OutlinedTextFieldDefaults.colors(
        focusedContainerColor = c.innerSurface,
        unfocusedContainerColor = c.innerSurface,
        disabledContainerColor = c.innerSurface.copy(alpha = 0.6f),
        errorContainerColor = c.errorContainer.copy(alpha = 0.35f),
        focusedBorderColor = c.primary,
        unfocusedBorderColor = if (c.isDark) Color.White.copy(alpha = 0.08f) else Color.Transparent,
        disabledBorderColor = Color.Transparent,
        errorBorderColor = c.error,
        focusedTextColor = c.textPrimary,
        unfocusedTextColor = c.textPrimary,
        focusedLabelColor = c.primary,
        unfocusedLabelColor = c.textSecondary,
        focusedPlaceholderColor = c.mutedText,
        unfocusedPlaceholderColor = c.mutedText,
        cursorColor = c.primary,
    )
}

@Composable
fun bentoDialogTextFieldColors(): TextFieldColors {
    val c = bridgeColors
    val fill = if (c.isDark) Color(0x991C2540) else Color(0xCCFFFFFF)
    return OutlinedTextFieldDefaults.colors(
        focusedContainerColor = if (c.isDark) Color(0xBD212C4B) else Color(0xEAFFFFFF),
        unfocusedContainerColor = fill,
        disabledContainerColor = fill.copy(alpha = 0.55f),
        errorContainerColor = c.errorContainer.copy(alpha = 0.55f),
        focusedBorderColor = if (c.isDark) c.accentCyan else c.primary,
        unfocusedBorderColor = if (c.isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.90f),
        disabledBorderColor = Color.Transparent,
        errorBorderColor = c.error,
        focusedTextColor = c.textPrimary,
        unfocusedTextColor = c.textPrimary,
        focusedLabelColor = if (c.isDark) c.accentCyan else c.primary,
        unfocusedLabelColor = c.textSecondary,
        focusedPlaceholderColor = c.mutedText,
        unfocusedPlaceholderColor = c.mutedText,
        cursorColor = if (c.isDark) c.accentCyan else c.primary,
    )
}
