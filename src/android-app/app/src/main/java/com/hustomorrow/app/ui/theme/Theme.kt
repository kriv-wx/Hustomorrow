package com.hustomorrow.app.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
private data class HustomorrowPalette(
    val cream: Color,
    val welcomeCream: Color,
    val paper: Color,
    val gold: Color,
    val onGold: Color,
    val heroGold: Color,
    val softGold: Color,
    val paleGold: Color,
    val ink: Color,
    val muted: Color,
    val brown: Color,
    val edge: Color,
    val peach: Color,
)

private val LightPalette = HustomorrowPalette(
    cream = Color(0xFFFFFBF2),
    welcomeCream = Color(0xFFFFF5D8),
    paper = Color.White,
    gold = Color(0xFFFFD34E),
    onGold = Color(0xFF2B2114),
    heroGold = Color(0xFFFFDE82),
    softGold = Color(0xFFFFE7A2),
    paleGold = Color(0xFFFFF1CC),
    ink = Color(0xFF2B2114),
    muted = Color(0xFF665745),
    brown = Color(0xFF77521B),
    edge = Color(0xFFEDE1C9),
    peach = Color(0xFFFAE7D3),
)

private val DarkPalette = HustomorrowPalette(
    cream = Color(0xFF11100D),
    welcomeCream = Color(0xFF18150F),
    paper = Color(0xFF1D1A15),
    gold = Color(0xFFB8841C),
    onGold = Color(0xFF20170B),
    heroGold = Color(0xFF493514),
    softGold = Color(0xFF332810),
    paleGold = Color(0xFF251F12),
    ink = Color(0xFFF7EFE2),
    muted = Color(0xFFC2B4A1),
    brown = Color(0xFFF0C466),
    edge = Color(0xFF3C352B),
    peach = Color(0xFF38231B),
)

private val LocalHustomorrowPalette = staticCompositionLocalOf { LightPalette }

val Cream: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalHustomorrowPalette.current.cream

val WelcomeCream: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalHustomorrowPalette.current.welcomeCream

val Paper: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalHustomorrowPalette.current.paper

val Gold: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalHustomorrowPalette.current.gold

val OnGold: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalHustomorrowPalette.current.onGold

val HeroGold: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalHustomorrowPalette.current.heroGold

val SoftGold: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalHustomorrowPalette.current.softGold

val PaleGold: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalHustomorrowPalette.current.paleGold

val Ink: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalHustomorrowPalette.current.ink

val Muted: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalHustomorrowPalette.current.muted

val Brown: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalHustomorrowPalette.current.brown

val Edge: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalHustomorrowPalette.current.edge

val Peach: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalHustomorrowPalette.current.peach

@Composable
fun HustomorrowTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    val palette = if (darkTheme) DarkPalette else LightPalette
    val colors = if (darkTheme) {
        darkColorScheme(
            primary = palette.brown,
            onPrimary = palette.onGold,
            primaryContainer = palette.gold,
            onPrimaryContainer = palette.onGold,
            secondaryContainer = palette.paleGold,
            onSecondaryContainer = palette.ink,
            background = palette.cream,
            onBackground = palette.ink,
            surface = palette.paper,
            onSurface = palette.ink,
            onSurfaceVariant = palette.muted,
            outline = palette.edge,
            outlineVariant = palette.edge,
            surfaceVariant = palette.cream,
        )
    } else {
        lightColorScheme(
            primary = palette.brown,
            onPrimary = Color.White,
            primaryContainer = palette.gold,
            onPrimaryContainer = palette.onGold,
            secondaryContainer = palette.paleGold,
            onSecondaryContainer = palette.ink,
            background = palette.cream,
            onBackground = palette.ink,
            surface = palette.paper,
            onSurface = palette.ink,
            onSurfaceVariant = palette.muted,
            outline = palette.edge,
            outlineVariant = palette.edge,
            surfaceVariant = palette.cream,
        )
    }
    CompositionLocalProvider(LocalHustomorrowPalette provides palette) {
        MaterialTheme(colorScheme = colors, content = content)
    }
}
