package com.hustomorrow.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Cream = Color(0xFFFFFBF2)
val WelcomeCream = Color(0xFFFFF5D8)
val Gold = Color(0xFFFFD34E)
val HeroGold = Color(0xFFFFDE82)
val SoftGold = Color(0xFFFFE7A2)
val PaleGold = Color(0xFFFFF1CC)
val Ink = Color(0xFF2B2114)
val Muted = Color(0xFF665745)
val Brown = Color(0xFF77521B)
val Edge = Color(0xFFEDE1C9)
val Peach = Color(0xFFFAE7D3)

private val Colors = lightColorScheme(
    primary = Brown, onPrimary = Color.White, primaryContainer = Gold,
    onPrimaryContainer = Ink, secondaryContainer = PaleGold,
    onSecondaryContainer = Ink, background = Cream, onBackground = Ink,
    surface = Color.White, onSurface = Ink, onSurfaceVariant = Muted,
    outline = Edge, outlineVariant = Edge, surfaceVariant = Cream,
)

@Composable
fun HustomorrowTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, content = content)
}
