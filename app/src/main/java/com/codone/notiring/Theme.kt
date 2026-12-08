package com.codone.notiring

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object C {
    val Bg = Color(0xFF000000)
    val Card = Color(0xFF120B1F)
    val Card2 = Color(0xFF1B1030)
    val Violet = Color(0xFF8B5CF6)
    val VioletLight = Color(0xFFB794FF)
    val VioletDark = Color(0xFF5B21B6)
    val Text = Color(0xFFF3EEFF)
    val Dim = Color(0xFF9B8FB8)
    val Ok = Color(0xFF34D399)
    val Bad = Color(0xFFF87171)
}

private val scheme = darkColorScheme(
    primary = C.Violet, onPrimary = Color.White, secondary = C.VioletLight,
    background = C.Bg, onBackground = C.Text,
    surface = C.Card, onSurface = C.Text,
    surfaceVariant = C.Card2, onSurfaceVariant = C.Dim,
    outline = C.VioletDark, error = C.Bad
)

@Composable
fun NotiTheme(content: @Composable () -> Unit) = MaterialTheme(colorScheme = scheme, content = content)
