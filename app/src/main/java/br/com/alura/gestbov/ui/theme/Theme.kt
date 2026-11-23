
package br.com.alura.gestbov.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val DarkColorScheme = darkColorScheme(
    primary = LightGreen,
    onPrimary = ForestGreen,

    secondary = PrimaryGreen,
    onSecondary = androidx.compose.ui.graphics.Color.White,

    tertiary = LightGreen,
    onTertiary = ForestGreen,

    background = ForestGreen,
    onBackground = androidx.compose.ui.graphics.Color.White,

    surface = DarkGreen,
    onSurface = androidx.compose.ui.graphics.Color.White,

    outline = Border
)

private val LightColorScheme = lightColorScheme(
    primary = PrimaryGreen,
    onPrimary = androidx.compose.ui.graphics.Color.White,

    secondary = DarkGreen,
    onSecondary = androidx.compose.ui.graphics.Color.White,

    tertiary = LightGreen,
    onTertiary = DarkGreen,

    background = Background,
    onBackground = TextPrimary,

    surface = Surface,
    onSurface = TextPrimary,

    outline = Border
)

@Composable
fun GestBovTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) {
        DarkColorScheme
    } else {
        LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
